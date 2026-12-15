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
import com.example.model.YouTubeTrackItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class WarmedStreamInfo(
  val videoId: String,
  val resolvedAtMs: Long,
  val resolveLatencyMs: Long,
  val isHeadBuffered: Boolean,
  val codecLabel: String = ""
)

@OptIn(UnstableApi::class)
object YouTubeStreamPrewarmer {

  @kotlin.OptIn(ExperimentalCoroutinesApi::class)
  private val prewarmDispatcher = Dispatchers.IO.limitedParallelism(4)
  private val scope = CoroutineScope(SupervisorJob() + prewarmDispatcher)

  private val recentlyWarmedAt = ConcurrentHashMap<String, Long>()
  private val failedPrefetchUntilMs = ConcurrentHashMap<String, Long>()
  private val activeWriters = ConcurrentHashMap<String, CacheWriter>()
  private val _warmedTracks = MutableStateFlow<Map<String, WarmedStreamInfo>>(emptyMap())
  val warmedTracks: StateFlow<Map<String, WarmedStreamInfo>> = _warmedTracks.asStateFlow()

  @Volatile private var appContext: Context? = null
  @Volatile private var browseWarmJob: Job? = null
  @Volatile private var queueWarmJob: Job? = null

  private const val WARM_COOLDOWN_MS = 10 * 60_000L
  private const val FAILED_PREFETCH_COOLDOWN_MS = 90_000L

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

  fun clearFailedPrefetch(videoId: String) {
    failedPrefetchUntilMs.remove(videoId.trim())
  }

  private fun isRecentlyFailedPrefetch(videoId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
    val until = failedPrefetchUntilMs[videoId] ?: return false
    if (nowMs >= until) {
      failedPrefetchUntilMs.remove(videoId, until)
      return false
    }
    return true
  }

  private fun markFailedPrefetch(videoId: String) {
    failedPrefetchUntilMs[videoId] = System.currentTimeMillis() + FAILED_PREFETCH_COOLDOWN_MS
  }

  fun isInstantReady(videoId: String): Boolean {
    val info = _warmedTracks.value[videoId] ?: return false
    return (System.currentTimeMillis() - info.resolvedAtMs) < WARM_COOLDOWN_MS
  }

  fun rankTracksForInstantPlay(
    tracks: List<YouTubeTrackItem>,
    warmedMap: Map<String, WarmedStreamInfo> = _warmedTracks.value
  ): List<YouTubeTrackItem> {
    if (tracks.size <= 1 || warmedMap.isEmpty()) return tracks
    val now = System.currentTimeMillis()
    return tracks.withIndex().sortedWith(
      compareByDescending<IndexedValue<YouTubeTrackItem>> {
        val w = warmedMap[it.value.videoId]
        val fresh = w != null && (now - w.resolvedAtMs) < WARM_COOLDOWN_MS
        if (fresh && w.isHeadBuffered) 2 else if (fresh) 1 else 0
      }.thenBy {
        val w = warmedMap[it.value.videoId]
        if (w != null && (now - w.resolvedAtMs) < WARM_COOLDOWN_MS) w.resolveLatencyMs else Long.MAX_VALUE
      }.thenBy { it.index }
    ).map { it.value }
  }

  /**
   * Picks the fastest instant-ready track from [candidates], or races up to 5 candidates in parallel
   * and immediately returns whichever track resolves a verified playable stream FIRST.
   */
  suspend fun findFastestPlayableTrackFirst(
    candidates: List<YouTubeTrackItem>,
    quality: YouTubeAudioQuality = YouTubeStreamCache.getActiveQuality()
  ): YouTubeTrackItem? = withContext(Dispatchers.IO) {
    if (candidates.isEmpty()) return@withContext null
    val ranked = rankTracksForInstantPlay(candidates)
    val firstRanked = ranked.first()
    val firstWarm = _warmedTracks.value[firstRanked.videoId]
    if (firstWarm != null && (System.currentTimeMillis() - firstWarm.resolvedAtMs) < WARM_COOLDOWN_MS) {
      return@withContext firstRanked
    }

    val raceSlice = candidates.take(5)
    val pool = Executors.newFixedThreadPool(raceSlice.size.coerceAtMost(5))
    val winner = AtomicReference<YouTubeTrackItem?>(null)
    val latch = CountDownLatch(raceSlice.size)
    try {
      for (candidate in raceSlice) {
        pool.execute {
          try {
            if (winner.get() == null) {
              val startNs = System.nanoTime()
              val resolved = InnerTubeClient.resolveAudioStreamBlocking(
                videoId = candidate.videoId,
                quality = quality,
                verifyPlayback = true,
                fallbackTitle = candidate.title,
                fallbackArtist = candidate.artist,
                allowWebViewFallback = false
              )
              if (resolved != null) {
                val latMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(10L)
                recordWarmedTrack(
                  videoId = candidate.videoId,
                  latencyMs = latMs,
                  headBuffered = false,
                  codecLabel = resolved.codecLabel
                )
                winner.compareAndSet(null, candidate)
              }
            }
          } finally {
            latch.countDown()
          }
        }
      }
      val deadline = System.currentTimeMillis() + 4_200L
      while (winner.get() == null && latch.count > 0 && System.currentTimeMillis() < deadline) {
        latch.await(70L, TimeUnit.MILLISECONDS)
      }
    } finally {
      pool.shutdownNow()
    }
    winner.get() ?: firstRanked
  }

  fun warmBrowseList(
    videoIds: List<String>,
    resolveCount: Int = 18,
    prebufferCount: Int = 6
  ) {
    val ctx = appContext ?: return
    val cleanIds = videoIds.asSequence()
      .map { it.trim() }
      .filter { it.isNotBlank() && !isRecentlyFailedPrefetch(it) }
      .distinct()
      .take(resolveCount)
      .toList()
    if (cleanIds.isEmpty()) return

    browseWarmJob?.cancel()
    browseWarmJob = scope.launch {
      InnerTubeClient.warmUpConfigAsync()
      val quality = YouTubeStreamCache.getActiveQuality()
      val limiter = Semaphore(4)
      coroutineScope {
        cleanIds.mapIndexed { index, vid ->
          async {
            limiter.withPermit {
              if (isRecentlyFailedPrefetch(vid)) return@withPermit
              val now = System.currentTimeMillis()
              val last = recentlyWarmedAt[vid] ?: 0L
              val shouldPrebuffer = index < prebufferCount
              if (now - last < WARM_COOLDOWN_MS && !shouldPrebuffer) return@withPermit

              val hint = YouTubeStreamCache.getTrackHint(vid)
              if (shouldPrebuffer && YouTubeStreamCache.isHeadCached(ctx, vid, quality)) {
                val resolved = InnerTubeClient.resolveAudioStreamBlocking(
                  videoId = vid,
                  quality = quality,
                  verifyPlayback = false,
                  fallbackTitle = hint?.title.orEmpty(),
                  fallbackArtist = hint?.artist.orEmpty(),
                  allowWebViewFallback = false
                )
                if (resolved != null) {
                  recentlyWarmedAt[vid] = System.currentTimeMillis()
                  recordWarmedTrack(vid, latencyMs = 20L, headBuffered = true, codecLabel = resolved.codecLabel)
                }
                return@withPermit
              }

              val startNs = System.nanoTime()
              val resolved = InnerTubeClient.resolveAudioStreamBlocking(
                videoId = vid,
                quality = quality,
                verifyPlayback = true,
                fallbackTitle = hint?.title.orEmpty(),
                fallbackArtist = hint?.artist.orEmpty(),
                allowWebViewFallback = false
              )
              if (resolved != null) {
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(10L)
                recentlyWarmedAt[vid] = System.currentTimeMillis()
                var buffered = YouTubeStreamCache.isHeadCached(ctx, vid, quality)
                if (shouldPrebuffer && !buffered) {
                  YouTubeStreamCache.ensureCacheStreamCompatibility(ctx, vid, quality, resolved)
                  buffered = prebufferHeadBlocking(ctx, vid, resolved.url, resolved.userAgent, resolved.headers, quality)
                  if (buffered) {
                    YouTubeStreamCache.recordSessionHeadCodec(vid, quality, resolved)
                  } else {
                    markFailedPrefetch(vid)
                    InnerTubeClient.reportStreamFailure(vid, resolved)
                    YouTubeStreamCache.evict(ctx, vid)
                  }
                }
                recordWarmedTrack(vid, latencyMs = latencyMs, headBuffered = buffered, codecLabel = resolved.codecLabel)
              } else {
                markFailedPrefetch(vid)
              }
            }
          }
        }.awaitAll()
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
      .filter { it.isNotBlank() && it != activeVideoId && !isRecentlyFailedPrefetch(it) }
      .distinct()
      .take(4)
      .toList()
    if (nextTargets.isEmpty()) return

    queueWarmJob?.cancel()
    queueWarmJob = scope.launch {
      // Yield briefly so the active track plays/buffers with uncontested bandwidth first.
      val activeCached = !activeVideoId.isNullOrBlank() && YouTubeStreamCache.isHeadCached(ctx, activeVideoId)
      delay(if (activeCached) 80L else 200L)
      val quality = YouTubeStreamCache.getActiveQuality()
      for ((index, vid) in nextTargets.withIndex()) {
        if (isRecentlyFailedPrefetch(vid)) continue
        val hint = YouTubeStreamCache.getTrackHint(vid)
        val startNs = System.nanoTime()
        val resolved = InnerTubeClient.resolveAudioStreamBlocking(
          videoId = vid,
          quality = quality,
          verifyPlayback = true,
          fallbackTitle = hint?.title.orEmpty(),
          fallbackArtist = hint?.artist.orEmpty(),
          allowWebViewFallback = false
        )
        if (resolved == null) {
          markFailedPrefetch(vid)
          continue
        }
        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(10L)
        recentlyWarmedAt[vid] = System.currentTimeMillis()
        var buffered = YouTubeStreamCache.isHeadCached(ctx, vid, quality)
        if (index < 3 && !buffered) {
          YouTubeStreamCache.ensureCacheStreamCompatibility(ctx, vid, quality, resolved)
          buffered = prebufferHeadBlocking(ctx, vid, resolved.url, resolved.userAgent, resolved.headers, quality)
          if (buffered) {
            YouTubeStreamCache.recordSessionHeadCodec(vid, quality, resolved)
          } else {
            markFailedPrefetch(vid)
            InnerTubeClient.reportStreamFailure(vid, resolved)
            YouTubeStreamCache.evict(ctx, vid)
          }
        }
        recordWarmedTrack(vid, latencyMs = latencyMs, headBuffered = buffered, codecLabel = resolved.codecLabel)
      }
    }
  }

  private fun recordWarmedTrack(
    videoId: String,
    latencyMs: Long,
    headBuffered: Boolean,
    codecLabel: String
  ) {
    _warmedTracks.update { current ->
      val prev = current[videoId]
      val mergedBuffered = headBuffered || (prev?.isHeadBuffered == true)
      val nextInfo = WarmedStreamInfo(
        videoId = videoId,
        resolvedAtMs = System.currentTimeMillis(),
        resolveLatencyMs = latencyMs,
        isHeadBuffered = mergedBuffered,
        codecLabel = codecLabel.ifBlank { prev?.codecLabel.orEmpty() }
      )
      current + (videoId to nextInfo)
    }
  }

  private fun prebufferHeadBlocking(
    context: Context,
    videoId: String,
    url: String,
    userAgent: String,
    headers: Map<String, String>,
    quality: YouTubeAudioQuality
  ): Boolean {
    if (YouTubeStreamCache.isHeadCached(context, videoId, quality)) return true

    val cache = YouTubeStreamCache.getCache(context)
    val cacheKey = YouTubeStreamCache.cacheKeyFor(videoId, quality)
    val requestHeaders = HashMap<String, String>(headers).apply {
      put("User-Agent", userAgent)
    }
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(5_000)
      .setReadTimeoutMs(7_000)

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
    return try {
      writer.cache()
      YouTubeStreamCache.isHeadCached(context, videoId, quality)
    } catch (_: CancellationException) {
      false
    } catch (_: Throwable) {
      false
    } finally {
      activeWriters.remove(videoId, writer)
    }
  }
}
