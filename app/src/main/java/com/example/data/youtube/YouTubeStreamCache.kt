package com.example.data.youtube

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeResolvedAudioStream
import com.example.model.YouTubeTrackItem
import com.example.ui.components.LocalBitmapCache
import com.example.ui.theme.ArtworkAmbientColorCache
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class YouTubeTrackHint(
  val title: String,
  val artist: String
)

data class CachedSongEntry(
  val cacheKey: String,
  val videoId: String,
  val title: String,
  val artist: String,
  val cachedBytes: Long
)

@OptIn(UnstableApi::class)
object YouTubeStreamCache {

  private const val CACHE_DIR_NAME = "yt_audio_stream_cache"
  const val PREBUFFER_HEAD_BYTES = 160L * 1024L

  @Volatile private var simpleCache: SimpleCache? = null
  @Volatile private var activeQuality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST
  @Volatile private var cacheLimitMb: Int = 512

  private val trackHints = ConcurrentHashMap<String, YouTubeTrackHint>()
  private val sessionHeadCodecByKey = ConcurrentHashMap<String, String>()

  fun setActiveQuality(quality: YouTubeAudioQuality) {
    activeQuality = quality
  }

  fun getActiveQuality(): YouTubeAudioQuality = activeQuality

  fun setCacheLimitMb(mb: Int) {
    val clamped = mb.coerceIn(128, 2048)
    cacheLimitMb = clamped
    val cache = simpleCache ?: return
    val maxBytes = clamped.toLong() * 1024L * 1024L
    runCatching {
      var total = cache.cacheSpace
      if (total > maxBytes) {
        for (key in cache.keys.toList()) {
          if (total <= maxBytes) break
          val sz = cache.getCachedBytes(key, 0L, Long.MAX_VALUE)
          cache.removeResource(key)
          sessionHeadCodecByKey.remove(key)
          total = (total - sz).coerceAtLeast(0L)
        }
      }
    }
  }

  fun getCacheLimitMb(): Int = cacheLimitMb

  fun cacheKeyFor(
    videoId: String,
    quality: YouTubeAudioQuality = activeQuality
  ): String = "yt_audio_${videoId}_${quality.name}"

  fun registerTrackHint(videoId: String, title: String, artist: String) {
    val cleanId = videoId.trim()
    if (cleanId.isBlank() || title.isBlank()) return
    trackHints[cleanId] = YouTubeTrackHint(title = title.trim(), artist = artist.trim())
    if (trackHints.size > 400) {
      val toDrop = trackHints.keys.take(100)
      toDrop.forEach { trackHints.remove(it) }
    }
  }

  fun registerTrackHints(items: List<YouTubeTrackItem>) {
    for (item in items) {
      registerTrackHint(item.videoId, item.title, item.artist)
    }
  }

  fun getTrackHint(videoId: String): YouTubeTrackHint? = trackHints[videoId.trim()]

  fun getCache(context: Context): SimpleCache {
    simpleCache?.let { return it }
    synchronized(this) {
      simpleCache?.let { return it }
      val appCtx = context.applicationContext
      val cacheDir = File(appCtx.cacheDir, CACHE_DIR_NAME).apply {
        if (!exists()) mkdirs()
      }
      val maxBytes = cacheLimitMb.toLong() * 1024L * 1024L
      val evictor = LeastRecentlyUsedCacheEvictor(maxBytes)
      val dbProvider = StandaloneDatabaseProvider(appCtx)
      return SimpleCache(cacheDir, evictor, dbProvider).also { created ->
        // Remove incomplete/stale partial head chunks left over from previous app processes whose signed URLs expired.
        runCatching {
          for (key in created.keys.toList()) {
            val totalLen = ContentMetadata.getContentLength(created.getContentMetadata(key))
            val cached = created.getCachedBytes(key, 0L, if (totalLen > 0L) totalLen else Long.MAX_VALUE)
            if (totalLen <= 0L || cached < totalLen) {
              created.removeResource(key)
            }
          }
        }
        simpleCache = created
      }
    }
  }

  fun computeSongCacheUsageBytes(context: Context): Long {
    val active = simpleCache
    if (active != null) {
      return runCatching { active.cacheSpace }.getOrDefault(0L)
    }
    val cacheDir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
    return folderSizeBytes(cacheDir)
  }

  fun clearSongCache(context: Context) {
    sessionHeadCodecByKey.clear()
    val active = simpleCache
    if (active != null) {
      runCatching {
        for (key in active.keys.toList()) {
          active.removeResource(key)
        }
      }
    } else {
      val cacheDir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
      runCatching {
        cacheDir.listFiles()?.forEach { child ->
          if (child.isDirectory) child.deleteRecursively() else child.delete()
        }
      }
    }
  }

  fun listCachedSongs(context: Context): List<CachedSongEntry> {
    val cache = runCatching { getCache(context) }.getOrNull() ?: return emptyList()
    return runCatching {
      cache.keys.mapNotNull { key ->
        val bytes = cache.getCachedBytes(key, 0L, Long.MAX_VALUE)
        if (bytes <= 0L) return@mapNotNull null
        val vid = extractVideoIdFromCacheKey(key)
        val hint = trackHints[vid]
        CachedSongEntry(
          cacheKey = key,
          videoId = vid,
          title = hint?.title ?: "Stream ($vid)",
          artist = hint?.artist ?: "Cached Online Audio",
          cachedBytes = bytes
        )
      }.sortedByDescending { it.cachedBytes }
    }.getOrDefault(emptyList())
  }

  fun evictByCacheKey(context: Context, cacheKey: String) {
    sessionHeadCodecByKey.remove(cacheKey)
    val cache = simpleCache ?: runCatching { getCache(context) }.getOrNull() ?: return
    runCatching { cache.removeResource(cacheKey) }
  }

  fun computeImageCacheUsageBytes(context: Context): Long {
    val appCtx = context.applicationContext
    val dirs = listOf(
      File(appCtx.filesDir, "artworks"),
      File(appCtx.cacheDir, "image_cache"),
      File(appCtx.cacheDir, "coil3_disk_cache")
    )
    return dirs.sumOf { folderSizeBytes(it) }
  }

  fun clearImageCache(context: Context) {
    LocalBitmapCache.clear()
    ArtworkAmbientColorCache.clear()
    val appCtx = context.applicationContext
    val dirs = listOf(
      File(appCtx.filesDir, "artworks"),
      File(appCtx.cacheDir, "image_cache"),
      File(appCtx.cacheDir, "coil3_disk_cache")
    )
    dirs.forEach { dir ->
      if (dir.exists()) {
        runCatching {
          dir.listFiles()?.forEach { child ->
            if (child.isDirectory) child.deleteRecursively() else child.delete()
          }
        }
      }
    }
  }

  private fun extractVideoIdFromCacheKey(cacheKey: String): String {
    if (!cacheKey.startsWith("yt_audio_")) return cacheKey
    val stripped = cacheKey.removePrefix("yt_audio_")
    for (q in YouTubeAudioQuality.entries) {
      val suffix = "_${q.name}"
      if (stripped.endsWith(suffix)) {
        return stripped.removeSuffix(suffix)
      }
    }
    return stripped
  }

  private fun folderSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length().coerceAtLeast(0L)
    var total = 0L
    dir.listFiles()?.forEach { child ->
      total += if (child.isDirectory) folderSizeBytes(child) else child.length().coerceAtLeast(0L)
    }
    return total
  }

  fun recordSessionHeadCodec(
    videoId: String,
    quality: YouTubeAudioQuality,
    stream: YouTubeResolvedAudioStream
  ) {
    sessionHeadCodecByKey[cacheKeyFor(videoId, quality)] = codecSignature(stream)
  }

  fun ensureCacheStreamCompatibility(
    context: Context,
    videoId: String,
    quality: YouTubeAudioQuality,
    stream: YouTubeResolvedAudioStream
  ): Boolean {
    val cacheKey = cacheKeyFor(videoId, quality)
    val expectedSig = sessionHeadCodecByKey[cacheKey]
    val newSig = codecSignature(stream)
    if (expectedSig != null && expectedSig != newSig) {
      sessionHeadCodecByKey.remove(cacheKey)
      runCatching { getCache(context).removeResource(cacheKey) }
      return false
    }
    return true
  }

  private fun codecSignature(stream: YouTubeResolvedAudioStream): String =
    "${stream.codecLabel}|${stream.fileExtension}|${stream.contentLength}"

  fun extractVideoIdFromYtUri(uriString: String): String {
    return uriString
      .removePrefix("yt://")
      .substringBefore("?")
      .substringBefore("/")
      .trim()
  }

  fun buildCacheDataSourceFactory(
    context: Context,
    upstreamFactory: DataSource.Factory
  ): CacheDataSource.Factory {
    val cache = getCache(context)
    val keyFactory = CacheKeyFactory { dataSpec ->
      val explicit = dataSpec.key
      if (!explicit.isNullOrBlank()) {
        explicit
      } else {
        val raw = dataSpec.uri.toString()
        if (raw.startsWith("yt://")) {
          val vid = extractVideoIdFromYtUri(raw).ifBlank { dataSpec.uri.host.orEmpty().trim() }
          if (vid.isNotBlank()) cacheKeyFor(vid) else raw
        } else {
          raw
        }
      }
    }
    return CacheDataSource.Factory()
      .setCache(cache)
      .setUpstreamDataSourceFactory(upstreamFactory)
      .setCacheKeyFactory(keyFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }

  fun isHeadCached(
    context: Context,
    videoId: String,
    quality: YouTubeAudioQuality = activeQuality,
    minBytes: Long = 112L * 1024L
  ): Boolean {
    return runCatching {
      val cache = getCache(context)
      val key = cacheKeyFor(videoId, quality)
      cache.getCachedBytes(key, 0L, PREBUFFER_HEAD_BYTES) >= minBytes
    }.getOrDefault(false)
  }

  fun evict(context: Context, videoId: String) {
    val cache = simpleCache ?: runCatching { getCache(context) }.getOrNull() ?: return
    for (q in YouTubeAudioQuality.entries) {
      val key = cacheKeyFor(videoId, q)
      sessionHeadCodecByKey.remove(key)
      runCatching {
        cache.removeResource(key)
      }
    }
  }
}
