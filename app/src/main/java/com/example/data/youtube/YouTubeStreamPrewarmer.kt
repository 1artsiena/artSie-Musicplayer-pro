package com.example.data.youtube

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import com.example.model.YouTubeAudioQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

@OptIn(UnstableApi::class)
object YouTubeStreamPrewarmer {

  @kotlin.OptIn(ExperimentalCoroutinesApi::class)
  private val prewarmDispatcher = Dispatchers.IO.limitedParallelism(2)
  private val scope = CoroutineScope(SupervisorJob() + prewarmDispatcher)

  private val recentlyWarmedAt = ConcurrentHashMap<String, Long>()
  private val activeWriters = ConcurrentHashMap<String, CacheWriter>()

  @Volatile private var appContext: Context? = null
  @Volatile private var browseWarmJob: Job? = null
  @Volatile private var queueWarmJob: Job? = null

  private const val WARM_COOLDOWN_MS = 12 * 60_000L

  fun init(context: Context) {
    appContext = context.applicationContext
    InnerTubeClient.init(context)
    InnerTubeClient.warmUpConfigAsync()
  }

  fun setQuality(quality: YouTubeAudioQuality) {
    YouTubeStreamCache.setActiveQuality(quality)
  }

  fun cancelPrebufferForActivePlay(videoId: String) {
    activeWriters.remove(videoId)?.cancel()
    browseWarmJob?.cancel()
  }

  fun warmBrowseList(
    videoIds: List<String>,
    resolveCount: Int = 5,
    prebufferCount: Int = 2
  ) {
    val ctx = appContext ?: return
    val cleanIds = videoIds.asSequence().map { it.trim() }.filter { it.isNotBlank() }.distinct().take(resolveCount).toList()
    if (cleanIds.isEmpty()) return

    browseWarmJob?.cancel()
    browseWarmJob = scope.launch {
      InnerTubeClient.warmUpConfigAsync()
      val quality = YouTubeStreamCache.getActiveQuality()
      for ((index, vid) in cleanIds.withIndex()) {
        val now = System.currentTimeMillis()
        val last = recentlyWarmedAt[vid] ?: 0L
        if (now - last < WARM_COOLDOWN_MS && index >= prebufferCount) continue

        val shouldPrebuffer = index < prebufferCount
        if (shouldPrebuffer && YouTubeStreamCache.isHeadCached(ctx, vid, quality)) {
          InnerTubeClient.resolveAudioStreamBlocking(vid, quality, verifyPlayback = false)
          recentlyWarmedAt[vid] = System.currentTimeMillis()
          continue
        }

        val resolved = InnerTubeClient.resolveAudioStreamBlocking(
          videoId = vid,
          quality = quality,
          verifyPlayback = true
        )
        if (resolved != null) {
          recentlyWarmedAt[vid] = System.currentTimeMillis()
          if (shouldPrebuffer) {
            prebufferHeadBlocking(ctx, vid, resolved.url, resolved.userAgent, resolved.headers, quality)
          }
        }
      }
    }
  }

  fun prioritizeForQueue(
    activeVideoId: String?,
    upcomingVideoIds: List<String>
  ) {
    val ctx = appContext ?: return
    if (!activeVideoId.isNullOrBlank()) {
      cancelPrebufferForActivePlay(activeVideoId)
    }
    val nextTargets = upcomingVideoIds
      .asSequence()
      .map { it.trim() }
      .filter { it.isNotBlank() && it != activeVideoId }
      .distinct()
      .take(3)
      .toList()
    if (nextTargets.isEmpty()) return

    queueWarmJob?.cancel()
    queueWarmJob = scope.launch {
      // Give the newly started active track ~650ms of uncontested network bandwidth first.
      delay(650L)
      val quality = YouTubeStreamCache.getActiveQuality()
      for ((index, vid) in nextTargets.withIndex()) {
        val resolved = InnerTubeClient.resolveAudioStreamBlocking(
          videoId = vid,
          quality = quality,
          verifyPlayback = true
        ) ?: continue
        recentlyWarmedAt[vid] = System.currentTimeMillis()
        if (index < 2 && !YouTubeStreamCache.isHeadCached(ctx, vid, quality)) {
          prebufferHeadBlocking(ctx, vid, resolved.url, resolved.userAgent, resolved.headers, quality)
        }
      }
    }
  }

  private fun prebufferHeadBlocking(
    context: Context,
    videoId: String,
    url: String,
    userAgent: String,
    headers: Map<String, String>,
    quality: YouTubeAudioQuality
  ) {
    if (YouTubeStreamCache.isHeadCached(context, videoId, quality)) return

    val cache = YouTubeStreamCache.getCache(context)
    val cacheKey = YouTubeStreamCache.cacheKeyFor(videoId, quality)
    val requestHeaders = HashMap<String, String>(headers).apply {
      put("User-Agent", userAgent)
    }
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(8_000)
      .setReadTimeoutMs(10_000)

    val cacheDataSource = CacheDataSource.Factory()
      .setCache(cache)
      .setUpstreamDataSourceFactory(httpFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
      .createDataSource()

    val dataSpec = DataSpec.Builder()
      .setUri(Uri.parse(url))
      .setPosition(0L)
      .setLength(YouTubeStreamCache.PREBUFFER_HEAD_BYTES)
      .setKey(cacheKey)
      .setHttpRequestHeaders(requestHeaders)
      .build()

    val writer = CacheWriter(cacheDataSource, dataSpec, null, null)
    activeWriters.put(videoId, writer)?.cancel()
    try {
      writer.cache()
    } catch (_: CancellationException) {
      // Interrupted safely because playback started for this track.
    } catch (_: Throwable) {
      // Best-effort prefetch; playback will resolve normally on demand.
    } finally {
      activeWriters.remove(videoId, writer)
    }
  }
}
