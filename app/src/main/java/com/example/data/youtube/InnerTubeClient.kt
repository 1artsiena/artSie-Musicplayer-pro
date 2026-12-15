package com.example.data.youtube

import android.content.Context
import android.webkit.CookieManager
import com.example.data.lyrics.OnlineLyricsParsers
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeHomeFeed
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubeResolvedAudioStream
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeSearchResults
import com.example.model.YouTubeTrackItem
import com.example.model.YouTubeUrlTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

object InnerTubeClient {

  private const val YTM_ORIGIN = "https://music.youtube.com"
  private const val YT_ORIGIN = "https://www.youtube.com"
  private const val PREFS_NAME = "yt_auth_prefs"
  private const val KEY_AUTH_COOKIE = "yt_cookie"

  private const val WEB_REMIX_CLIENT_ID = "67"
  private const val WEB_REMIX_VERSION = "1.20250421.01.00"
  private const val WEB_CLIENT_ID = "1"
  private const val WEB_VERSION = "2.20250421.01.00"
  private const val WEB_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
  private const val MWEB_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36"
  private const val DEFAULT_STS = 20200

  private const val MWEB_ORIGIN = "https://m.youtube.com"

  private data class PlayerClientProfile(
    val clientName: String,
    val clientHeaderId: String,
    val clientVersion: String,
    val userAgent: String,
    val sendOriginReferer: Boolean = false,
    val requestOrigin: String = YT_ORIGIN,
    val supportsCookieAuth: Boolean = false,
    val needsSignatureTimestamp: Boolean = false,
    val androidSdkVersion: Int? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val clientScreen: String? = null,
    val embedUrl: String? = null,
    val requiresProbe: Boolean = false
  )

  private data class PostResult(
    val json: JSONObject? = null,
    val httpCode: Int = 0,
    val errorSummary: String? = null
  )

  private val playerProfiles = listOf(
    PlayerClientProfile(
      clientName = "ANDROID_VR",
      clientHeaderId = "28",
      clientVersion = "1.71.26",
      userAgent = "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
      sendOriginReferer = false,
      supportsCookieAuth = false,
      androidSdkVersion = 32,
      osName = "Android",
      osVersion = "12L",
      deviceMake = "Oculus",
      deviceModel = "Quest 3",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "ANDROID_MUSIC",
      clientHeaderId = "21",
      clientVersion = "7.02.52",
      userAgent = "com.google.android.apps.youtube.music/7.02.52 (Linux; U; Android 14; Pixel 8) gzip",
      sendOriginReferer = false,
      supportsCookieAuth = true,
      androidSdkVersion = 34,
      osName = "Android",
      osVersion = "14",
      deviceMake = "Google",
      deviceModel = "Pixel 8",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "ANDROID_VR",
      clientHeaderId = "28",
      clientVersion = "1.60.19",
      userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
      sendOriginReferer = false,
      supportsCookieAuth = false,
      androidSdkVersion = 32,
      osName = "Android",
      osVersion = "12L",
      deviceMake = "Oculus",
      deviceModel = "Quest 3",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "TVHTML5",
      clientHeaderId = "7",
      clientVersion = "7.20250421.19.00",
      userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
      sendOriginReferer = true,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true,
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
      clientHeaderId = "85",
      clientVersion = "2.0",
      userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
      sendOriginReferer = true,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true,
      clientScreen = "EMBED",
      embedUrl = "https://www.youtube.com/",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "WEB_EMBEDDED_PLAYER",
      clientHeaderId = "56",
      clientVersion = "1.20250421.01.00",
      userAgent = WEB_UA,
      sendOriginReferer = true,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true,
      clientScreen = "EMBED",
      embedUrl = "https://www.youtube.com/",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "MWEB",
      clientHeaderId = "2",
      clientVersion = "2.20250421.01.00",
      userAgent = MWEB_UA,
      sendOriginReferer = true,
      requestOrigin = MWEB_ORIGIN,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true,
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "IOS",
      clientHeaderId = "5",
      clientVersion = "20.11.6",
      userAgent = "com.google.ios.youtube/20.11.6 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
      sendOriginReferer = false,
      supportsCookieAuth = false,
      osName = "iOS",
      osVersion = "18.3.2.22D82",
      deviceMake = "Apple",
      deviceModel = "iPhone16,2",
      requiresProbe = true
    ),
    PlayerClientProfile(
      clientName = "ANDROID",
      clientHeaderId = "3",
      clientVersion = "20.10.38",
      userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14; Pixel 8) gzip",
      sendOriginReferer = false,
      supportsCookieAuth = false,
      androidSdkVersion = 34,
      osName = "Android",
      osVersion = "14",
      deviceMake = "Google",
      deviceModel = "Pixel 8",
      requiresProbe = true
    )
  )

  private val streamCache = ConcurrentHashMap<String, YouTubeResolvedAudioStream>()
  private val backupCandidatesByKey = ConcurrentHashMap<String, List<YouTubeResolvedAudioStream>>()
  private val profileLatencyMs = ConcurrentHashMap<String, Long>()
  private val profileFailureCount = ConcurrentHashMap<String, Int>()
  private val inFlightResolves = ConcurrentHashMap<String, CompletableFuture<YouTubeResolvedAudioStream?>>()
  private val homeCache = ConcurrentHashMap<YouTubeMoodCategory, YouTubeHomeFeed>()
  private val lastFailureByVideoId = ConcurrentHashMap<String, String>()
  private val recentlyFailedUrlsByVideoId = ConcurrentHashMap<String, ConcurrentHashMap<String, Long>>()
  private val configWarmupExecutor = Executors.newSingleThreadExecutor()
  private val tapPrefetchExecutor = Executors.newCachedThreadPool()
  private val configWarmupStarted = AtomicBoolean(false)

  @Volatile private var appContext: Context? = null
  @Volatile private var cachedVisitorData: String = ""
  @Volatile private var cachedApiKey: String = ""
  @Volatile private var cachedSts: Int = 0
  @Volatile private var cachedAuthCookie: String = ""

  fun init(context: Context) {
    val app = context.applicationContext
    appContext = app
    if (cachedAuthCookie.isBlank()) {
      val saved = runCatching {
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .getString(KEY_AUTH_COOKIE, "")
          .orEmpty()
      }.getOrDefault("")
      if (saved.isNotBlank()) {
        cachedAuthCookie = saved
      }
    }
  }

  fun warmUpConfigAsync() {
    if (configWarmupStarted.compareAndSet(false, true)) {
      configWarmupExecutor.execute {
        runCatching { ensureYouTubeConfig(null) }
        OnlineMusicFallbackResolver.warmHealthyHostsAsync()
      }
    }
  }

  fun isSignedIn(): Boolean = extractSapisidCookie(cachedAuthCookie) != null

  fun setSessionCookie(rawCookie: String?) {
    val normalized = rawCookie?.trim().orEmpty()
    cachedAuthCookie = normalized
    appContext?.let { ctx ->
      runCatching {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .edit()
          .putString(KEY_AUTH_COOKIE, normalized)
          .apply()
      }
    }
    streamCache.clear()
    backupCandidatesByKey.clear()
    lastFailureByVideoId.clear()
  }

  fun signOut(context: Context) {
    init(context)
    setSessionCookie(null)
    runCatching {
      CookieManager.getInstance().removeAllCookies(null)
      CookieManager.getInstance().flush()
    }
  }

  fun parseUrl(input: String): YouTubeUrlTarget? = InnerTubeParsers.parseYouTubeUrl(input)

  fun invalidateStream(videoId: String) {
    val prefix = "${videoId}_"
    streamCache.keys.toList().forEach { key ->
      if (key.startsWith(prefix)) {
        streamCache.remove(key)
      }
    }
  }

  fun reportStreamFailure(
    videoId: String,
    failedStream: YouTubeResolvedAudioStream?,
    httpCode: Int? = null
  ) {
    invalidateStream(videoId)
    val failedUrl = failedStream?.url
    if (!failedUrl.isNullOrBlank()) {
      val map = recentlyFailedUrlsByVideoId.computeIfAbsent(videoId) { ConcurrentHashMap() }
      map[failedUrl] = System.currentTimeMillis() + 120_000L
    }
    val failedProfile = failedStream?.sourceProfileKey?.takeIf { it.isNotBlank() }
    if (failedProfile != null && (httpCode == null || httpCode in setOf(401, 403, 404, 410, 429))) {
      penalizeProfile(failedProfile)
    }
    val prefix = "${videoId}_"
    backupCandidatesByKey.keys.toList().forEach { key ->
      if (key.startsWith(prefix)) {
        val current = backupCandidatesByKey[key] ?: return@forEach
        val filtered = filterBackupCandidatesAfterFailure(current, failedUrl, failedProfile)
        if (filtered.isEmpty()) {
          backupCandidatesByKey.remove(key)
        } else {
          backupCandidatesByKey[key] = filtered
        }
      }
    }
  }

  private fun getActiveFailedUrls(videoId: String): Set<String> {
    val map = recentlyFailedUrlsByVideoId[videoId] ?: return emptySet()
    val now = System.currentTimeMillis()
    val out = HashSet<String>()
    val iter = map.entries.iterator()
    while (iter.hasNext()) {
      val entry = iter.next()
      if (entry.value > now) {
        out.add(entry.key)
      } else {
        iter.remove()
      }
    }
    return out
  }

  internal fun filterBackupCandidatesAfterFailure(
    candidates: List<YouTubeResolvedAudioStream>,
    failedUrl: String?,
    failedProfileKey: String?
  ): List<YouTubeResolvedAudioStream> {
    return candidates.filter { candidate ->
      (failedUrl == null || candidate.url != failedUrl) &&
        (failedProfileKey.isNullOrBlank() || candidate.sourceProfileKey != failedProfileKey)
    }
  }

  fun confirmWorkingStream(
    videoId: String,
    quality: YouTubeAudioQuality,
    stream: YouTubeResolvedAudioStream
  ) {
    val cacheKey = "${videoId}_${quality.name}"
    streamCache[cacheKey] = stream
    lastFailureByVideoId.remove(videoId)
    recentlyFailedUrlsByVideoId.remove(videoId)
  }

  fun getLastFailureReason(videoId: String): String? = lastFailureByVideoId[videoId]

  fun prefetchStreamUrlAsync(
    videoId: String,
    quality: YouTubeAudioQuality = YouTubeStreamCache.getActiveQuality(),
    fallbackTitle: String = "",
    fallbackArtist: String = ""
  ) {
    val cleanId = videoId.trim()
    if (cleanId.isBlank()) return
    if (fallbackTitle.isNotBlank()) {
      YouTubeStreamCache.registerTrackHint(cleanId, fallbackTitle, fallbackArtist)
    }
    val cacheKey = "${cleanId}_${quality.name}"
    val now = System.currentTimeMillis()
    val cached = streamCache[cacheKey]
    if (cached != null && cached.expiresAtMs > now + 180_000L) return
    tapPrefetchExecutor.execute {
      runCatching {
        resolveAudioStreamBlocking(
          videoId = cleanId,
          quality = quality,
          verifyPlayback = true,
          fallbackTitle = fallbackTitle,
          fallbackArtist = fallbackArtist,
          allowWebViewFallback = false
        )
      }
    }
  }

  suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
    val clean = query.trim()
    if (clean.length < 2) return@withContext emptyList()
    val payload = buildWebRemixContext().apply {
      put("input", clean)
    }
    val json = postJson(
      url = "$YTM_ORIGIN/youtubei/v1/music/get_search_suggestions?prettyPrint=false",
      body = payload,
      userAgent = WEB_UA,
      origin = YTM_ORIGIN,
      clientHeaderId = WEB_REMIX_CLIENT_ID,
      clientVersion = WEB_REMIX_VERSION,
      useCookieAuth = true
    ) ?: return@withContext emptyList()
    InnerTubeParsers.parseSearchSuggestions(json)
  }

  suspend fun search(
    query: String,
    filter: YouTubeSearchFilter = YouTubeSearchFilter.ALL
  ): Result<YouTubeSearchResults> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = query.trim()
      require(clean.isNotEmpty()) { "Search query is empty" }

      val ytmBody = buildWebRemixContext().apply {
        put("query", clean)
        filter.innertubeParams?.let { put("params", it) }
      }
      val ytmResponse = postJson(
        url = "$YTM_ORIGIN/youtubei/v1/search?prettyPrint=false",
        body = ytmBody,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = true
      )
      var parsed = ytmResponse?.let { InnerTubeParsers.parseWebRemixSearch(it) } ?: YouTubeSearchResults()

      if (parsed.tracks.isEmpty() && parsed.playlists.isEmpty()) {
        val webBody = buildWebContext().apply { put("query", clean) }
        val webResponse = postJson(
          url = "$YT_ORIGIN/youtubei/v1/search?prettyPrint=false",
          body = webBody,
          userAgent = WEB_UA,
          origin = YT_ORIGIN,
          clientHeaderId = WEB_CLIENT_ID,
          clientVersion = WEB_VERSION,
          useCookieAuth = true
        )
        if (webResponse != null) {
          parsed = InnerTubeParsers.parseWebRemixSearch(webResponse)
        }
      }

      if (filter == YouTubeSearchFilter.PLAYLISTS) {
        parsed.copy(tracks = emptyList())
      } else {
        parsed
      }
    }
  }

  suspend fun fetchHomeFeed(
    category: YouTubeMoodCategory,
    forceRefresh: Boolean = false
  ): Result<YouTubeHomeFeed> = withContext(Dispatchers.IO) {
    runCatching {
      if (!forceRefresh) {
        homeCache[category]?.let { cached ->
          if (cached.tracks.isNotEmpty() || cached.playlists.isNotEmpty()) return@runCatching cached
        }
      }

      var feed = YouTubeHomeFeed()
      val browseId = category.browseId
      if (!browseId.isNullOrBlank()) {
        val body = buildWebRemixContext().apply {
          put("browseId", browseId)
          category.browseParams?.let { put("params", it) }
        }
        val response = postJson(
          url = "$YTM_ORIGIN/youtubei/v1/browse?prettyPrint=false",
          body = body,
          userAgent = WEB_UA,
          origin = YTM_ORIGIN,
          clientHeaderId = WEB_REMIX_CLIENT_ID,
          clientVersion = WEB_REMIX_VERSION,
          useCookieAuth = true
        )
        if (response != null) {
          feed = InnerTubeParsers.parseHomeBrowseFeed(response)
        }
      }

      if (feed.tracks.isEmpty() && feed.playlists.isEmpty()) {
        val fallbackSearch = search(category.fallbackQuery, YouTubeSearchFilter.ALL).getOrNull()
        if (fallbackSearch != null) {
          feed = YouTubeHomeFeed(
            tracks = fallbackSearch.tracks,
            playlists = fallbackSearch.playlists
          )
        }
      }

      if (feed.tracks.isNotEmpty() || feed.playlists.isNotEmpty()) {
        homeCache[category] = feed
      }
      feed
    }
  }

  internal fun normalizePlaylistBrowseId(rawPlaylistId: String): String {
    val trimmed = rawPlaylistId.trim()
    val unprefixed = trimmed.removePrefix("VL").trim()
    return when {
      unprefixed.startsWith("MPREb_") ||
        unprefixed.startsWith("FEmusic_") ||
        unprefixed.startsWith("UC") -> unprefixed
      trimmed.startsWith("VL") -> trimmed
      else -> "VL$trimmed"
    }
  }

  suspend fun fetchPlaylistDetail(rawPlaylistId: String): Result<YouTubePlaylistDetail> = withContext(Dispatchers.IO) {
    runCatching {
      val trimmed = rawPlaylistId.trim()
      val cleanId = trimmed.removePrefix("VL").trim()
      require(cleanId.isNotEmpty()) { "Invalid playlist ID" }
      val browseId = normalizePlaylistBrowseId(trimmed)

      val browseBody = buildWebRemixContext().apply {
        put("browseId", browseId)
      }
      val browseResp = postJson(
        url = "$YTM_ORIGIN/youtubei/v1/browse?prettyPrint=false",
        body = browseBody,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = true
      )
      var detail = browseResp?.let { InnerTubeParsers.parsePlaylistDetail(it, cleanId) }

      if (browseResp != null && detail != null && detail.tracks.isNotEmpty()) {
        val contToken = InnerTubeParsers.extractFirstContinuationToken(browseResp)
        if (!contToken.isNullOrBlank() && detail.tracks.size < 100) {
          val contBody = buildWebRemixContext().apply {
            put("continuation", contToken)
          }
          val contResp = postJson(
            url = "$YTM_ORIGIN/youtubei/v1/browse?prettyPrint=false",
            body = contBody,
            userAgent = WEB_UA,
            origin = YTM_ORIGIN,
            clientHeaderId = WEB_REMIX_CLIENT_ID,
            clientVersion = WEB_REMIX_VERSION,
            useCookieAuth = true
          )
          val extra = contResp?.let { InnerTubeParsers.parsePlaylistDetail(it, cleanId).tracks }.orEmpty()
          if (extra.isNotEmpty()) {
            detail = detail.copy(tracks = (detail.tracks + extra).distinctBy { it.videoId })
          }
        }
      }

      if ((detail == null || detail.tracks.isEmpty()) && !cleanId.startsWith("MPREb_")) {
        val nextBody = buildWebRemixContext().apply {
          put("playlistId", cleanId)
          put("isAudioOnly", true)
        }
        val nextResp = postJson(
          url = "$YTM_ORIGIN/youtubei/v1/next?prettyPrint=false",
          body = nextBody,
          userAgent = WEB_UA,
          origin = YTM_ORIGIN,
          clientHeaderId = WEB_REMIX_CLIENT_ID,
          clientVersion = WEB_REMIX_VERSION,
          useCookieAuth = true
        )
        if (nextResp != null) {
          val fallbackTracks = InnerTubeParsers.parseNextRadioTracks(nextResp, null)
          if (fallbackTracks.isNotEmpty()) {
            detail = (detail ?: YouTubePlaylistDetail(playlistId = cleanId, title = "YouTube Playlist"))
              .copy(
                tracks = fallbackTracks,
                thumbnailUrl = detail?.thumbnailUrl?.ifBlank { fallbackTracks.first().thumbnailUrl }
                  ?: fallbackTracks.first().thumbnailUrl
              )
          }
        }
      }

      // Standard YouTube WEB fallback for user/non-YTM playlists (PL..., UU..., RD...)
      if ((detail == null || detail.tracks.isEmpty()) && !cleanId.startsWith("MPREb_")) {
        val webBrowseBody = buildWebContext().apply {
          put("browseId", "VL$cleanId")
        }
        val webBrowseResp = postJson(
          url = "$YT_ORIGIN/youtubei/v1/browse?prettyPrint=false",
          body = webBrowseBody,
          userAgent = WEB_UA,
          origin = YT_ORIGIN,
          clientHeaderId = WEB_CLIENT_ID,
          clientVersion = WEB_VERSION,
          useCookieAuth = true
        )
        val webDetail = webBrowseResp?.let { InnerTubeParsers.parsePlaylistDetail(it, cleanId) }
        if (webDetail != null && webDetail.tracks.isNotEmpty()) {
          detail = if (detail != null && detail.title != "YouTube Playlist") {
            detail.copy(
              tracks = webDetail.tracks,
              thumbnailUrl = detail.thumbnailUrl.ifBlank { webDetail.thumbnailUrl }
            )
          } else {
            webDetail
          }
        }
      }

      if ((detail == null || detail.tracks.isEmpty()) && !cleanId.startsWith("MPREb_")) {
        val webNextBody = buildWebContext().apply {
          put("playlistId", cleanId)
        }
        val webNextResp = postJson(
          url = "$YT_ORIGIN/youtubei/v1/next?prettyPrint=false",
          body = webNextBody,
          userAgent = WEB_UA,
          origin = YT_ORIGIN,
          clientHeaderId = WEB_CLIENT_ID,
          clientVersion = WEB_VERSION,
          useCookieAuth = true
        )
        if (webNextResp != null) {
          val webTracks = InnerTubeParsers.parseNextRadioTracks(webNextResp, null)
          if (webTracks.isNotEmpty()) {
            detail = (detail ?: YouTubePlaylistDetail(playlistId = cleanId, title = "YouTube Playlist"))
              .copy(
                tracks = webTracks,
                thumbnailUrl = detail?.thumbnailUrl?.ifBlank { webTracks.first().thumbnailUrl }
                  ?: webTracks.first().thumbnailUrl
              )
          }
        }
      }

      detail ?: YouTubePlaylistDetail(playlistId = cleanId, title = "YouTube Playlist")
    }
  }

  suspend fun fetchVideoTrackInfo(videoId: String): Result<YouTubeTrackItem> = withContext(Dispatchers.IO) {
    runCatching {
      ensureYouTubeConfig(videoId)
      var details: JSONObject? = null
      for (profile in orderedPlayerProfiles().take(4)) {
        val body = buildPlayerContext(profile).apply {
          put("videoId", videoId)
          put("racyCheckOk", true)
          put("contentCheckOk", true)
        }
        val json = postJson(
          url = buildPlayerUrl(profile.supportsCookieAuth),
          body = body,
          userAgent = profile.userAgent,
          origin = if (profile.sendOriginReferer) profile.requestOrigin else null,
          clientHeaderId = profile.clientHeaderId,
          clientVersion = profile.clientVersion,
          useCookieAuth = profile.supportsCookieAuth
        )
        val candidate = json?.optJSONObject("videoDetails")
        if (candidate != null) {
          details = candidate
          break
        }
      }
      val resolvedDetails = details ?: error("Unable to reach YouTube for video metadata")
      val title = resolvedDetails.optString("title").takeIf { it.isNotBlank() } ?: "YouTube Audio"
      val author = resolvedDetails.optString("author").takeIf { it.isNotBlank() } ?: "YouTube"
      val lenSec = resolvedDetails.optString("lengthSeconds").toLongOrNull() ?: 0L
      val durMs = lenSec * 1000L
      val durText = if (lenSec > 0L) {
        val m = lenSec / 60L
        val s = lenSec % 60L
        String.format(Locale.US, "%d:%02d", m, s)
      } else ""
      YouTubeTrackItem(
        videoId = videoId,
        title = title,
        artist = author,
        album = "YouTube",
        durationText = durText,
        durationMs = durMs,
        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
      )
    }
  }

  suspend fun fetchRadioQueue(
    seedVideoId: String,
    playlistId: String? = null
  ): Result<List<YouTubeTrackItem>> = withContext(Dispatchers.IO) {
    runCatching {
      val body = buildWebRemixContext().apply {
        put("videoId", seedVideoId)
        put("playlistId", playlistId?.takeIf { it.isNotBlank() } ?: "RDAMVM$seedVideoId")
        put("isAudioOnly", true)
      }
      val resp = postJson(
        url = "$YTM_ORIGIN/youtubei/v1/next?prettyPrint=false",
        body = body,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = true
      ) ?: error("Unable to fetch YouTube Radio queue")
      InnerTubeParsers.parseNextRadioTracks(resp, seedVideoId)
    }
  }

  suspend fun searchFirstVideoId(query: String): String? = withContext(Dispatchers.IO) {
    val clean = query.trim()
    if (clean.isEmpty()) return@withContext null
    val res = search(clean, YouTubeSearchFilter.SONGS).getOrNull()
    res?.tracks?.firstOrNull()?.videoId
  }

  suspend fun searchBestVideoId(
    title: String,
    artist: String,
    durationMs: Long = 0L
  ): String? = withContext(Dispatchers.IO) {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
    val query = listOf(cleanTitle, cleanArtist).filter { it.isNotEmpty() }.joinToString(" ").trim()
    if (query.isEmpty()) return@withContext null
    val tracks = search(query, YouTubeSearchFilter.SONGS).getOrNull()?.tracks.orEmpty()
    if (tracks.isEmpty()) return@withContext null
    if (cleanTitle.isEmpty()) return@withContext tracks.firstOrNull()?.videoId

    val targetDurationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
    var bestVideoId: String? = null
    var bestScore = Int.MIN_VALUE
    tracks.forEachIndexed { index, item ->
      val candDurationSec = (item.durationMs / 1000L).toInt().coerceAtLeast(0)
      val matchScore = OnlineLyricsParsers.scoreTrackCandidate(
        targetTitle = cleanTitle,
        targetArtist = cleanArtist,
        candidateTitle = item.title,
        candidateArtist = item.artist,
        targetDurationSec = targetDurationSec,
        candidateDurationSec = candDurationSec
      ) ?: return@forEachIndexed
      val score = matchScore - index * 15
      if (score > bestScore) {
        bestScore = score
        bestVideoId = item.videoId
      }
    }
    bestVideoId
  }

  suspend fun fetchYouTubeMusicLyrics(videoId: String): com.example.data.lyrics.ParsedOnlineLyrics? =
    withContext(Dispatchers.IO) {
      val nextBody = buildWebRemixContext().apply {
        put("videoId", videoId)
        put("isAudioOnly", true)
      }
      val nextResp = postJson(
        url = "$YTM_ORIGIN/youtubei/v1/next?prettyPrint=false",
        body = nextBody,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = true
      ) ?: return@withContext null

      val lyricsBrowseId = findYouTubeMusicLyricsBrowseId(nextResp) ?: return@withContext null
      val browseBody = buildWebRemixContext().apply {
        put("browseId", lyricsBrowseId)
      }
      val browseResp = postJson(
        url = "$YTM_ORIGIN/youtubei/v1/browse?prettyPrint=false",
        body = browseBody,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = true
      ) ?: return@withContext null

      parseYouTubeMusicBrowseLyrics(browseResp)
    }

  suspend fun fetchYouTubeCaptionsLyrics(
    videoId: String,
    autoGenerated: Boolean
  ): com.example.data.lyrics.ParsedOnlineLyrics? = withContext(Dispatchers.IO) {
    var captionTracks: JSONArray? = null
    for (profile in orderedPlayerProfiles().take(3)) {
      if (profile.supportsCookieAuth || profile.needsSignatureTimestamp) {
        ensureYouTubeConfig(videoId)
      }
      val body = buildPlayerContext(profile).apply {
        put("videoId", videoId)
        put("racyCheckOk", true)
        put("contentCheckOk", true)
      }
      val resp = postJson(
        url = buildPlayerUrl(profile.supportsCookieAuth),
        body = body,
        userAgent = profile.userAgent,
        origin = if (profile.sendOriginReferer) profile.requestOrigin else null,
        clientHeaderId = profile.clientHeaderId,
        clientVersion = profile.clientVersion,
        useCookieAuth = profile.supportsCookieAuth
      ) ?: continue
      val arr = resp.optJSONObject("captions")
        ?.optJSONObject("playerCaptionsTracklistRenderer")
        ?.optJSONArray("captionTracks")
      if (arr != null && arr.length() > 0) {
        captionTracks = arr
        break
      }
    }
    val tracks = captionTracks ?: return@withContext null

    val matching = ArrayList<Pair<String, String>>()
    for (i in 0 until tracks.length()) {
      val item = tracks.optJSONObject(i) ?: continue
      val kind = item.optString("kind")
      val isAsr = kind.equals("asr", ignoreCase = true)
      if (isAsr != autoGenerated) continue
      val baseUrl = item.optString("baseUrl").trim()
      if (baseUrl.isEmpty()) continue
      val lang = item.optString("languageCode").lowercase()
      matching.add(lang to baseUrl)
    }
    if (matching.isEmpty()) return@withContext null

    val preferred = matching.firstOrNull { it.first == "en" }
      ?: matching.firstOrNull { it.first.startsWith("en") }
      ?: matching.first()

    val base = preferred.second
    val jsonUrl = if (base.contains("fmt=")) base else if (base.contains("?")) "$base&fmt=json3" else "$base?fmt=json3"
    val jsonText = getText(jsonUrl, WEB_UA, accept = "application/json", timeoutMs = 4_500)
      ?: return@withContext null
    com.example.data.lyrics.OnlineLyricsJsonParsers.parseCaptionJson3(jsonText)
  }

  private fun findYouTubeMusicLyricsBrowseId(root: JSONObject): String? {
    val tabs = root.optJSONObject("contents")
      ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
      ?.optJSONObject("tabbedRenderer")
      ?.optJSONObject("watchNextTabbedResultsRenderer")
      ?.optJSONArray("tabs")
      ?: return null
    for (i in 0 until tabs.length()) {
      val tr = tabs.optJSONObject(i)?.optJSONObject("tabRenderer") ?: continue
      val browseId = tr.optJSONObject("endpoint")
        ?.optJSONObject("browseEndpoint")
        ?.optString("browseId")
        .orEmpty()
      if (browseId.startsWith("MPLYt", ignoreCase = true) ||
        (browseId.isNotBlank() && tr.optString("title").equals("Lyrics", ignoreCase = true))
      ) {
        return browseId
      }
    }
    return null
  }

  private fun parseYouTubeMusicBrowseLyrics(root: JSONObject): com.example.data.lyrics.ParsedOnlineLyrics? {
    val sections = root.optJSONObject("contents")
      ?.optJSONObject("sectionListRenderer")
      ?.optJSONArray("contents")
      ?: return null

    for (i in 0 until sections.length()) {
      val section = sections.optJSONObject(i) ?: continue
      val timedRenderer = section.optJSONObject("musicTimedLyricsRenderer")
      if (timedRenderer != null) {
        val dataArr = timedRenderer.optJSONArray("timedLyricsData")
        if (dataArr != null && dataArr.length() > 0) {
          val cues = ArrayList<com.example.data.lyrics.TimedLyricCue>(dataArr.length())
          for (j in 0 until dataArr.length()) {
            val item = dataArr.optJSONObject(j) ?: continue
            val text = item.optString("lyricLine").trim()
            val cue = item.optJSONObject("cueRange") ?: continue
            val startMs = cue.optString("startTimeMilliseconds").toLongOrNull()
              ?: cue.optLong("startTimeMilliseconds", -1L)
            val endMs = cue.optString("endTimeMilliseconds").toLongOrNull()
              ?: cue.optLong("endTimeMilliseconds", startMs + 2500L)
            if (text.isNotEmpty() && startMs >= 0L) {
              cues.add(com.example.data.lyrics.TimedLyricCue(startMs = startMs, endMs = endMs, text = text))
            }
          }
          val parsed = com.example.data.lyrics.OnlineLyricsParsers.timedCuesToLrc(cues, isWordSynced = false)
          if (parsed != null) return parsed
        }
      }

      val descRenderer = section.optJSONObject("musicDescriptionShelfRenderer")
      if (descRenderer != null) {
        val runs = descRenderer.optJSONObject("description")?.optJSONArray("runs")
        if (runs != null && runs.length() > 0) {
          val sb = StringBuilder()
          for (j in 0 until runs.length()) {
            sb.append(runs.optJSONObject(j)?.optString("text").orEmpty())
          }
          val plain = sb.toString().trim()
          if (plain.isNotEmpty()) {
            return com.example.data.lyrics.ParsedOnlineLyrics(
              rawLrc = plain,
              isSynced = false,
              isWordSynced = false
            )
          }
        }
      }
    }
    return null
  }

  fun resolveAudioStreamBlocking(
    videoId: String,
    quality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST,
    excludedUrls: Set<String> = emptySet(),
    verifyPlayback: Boolean = true,
    fallbackTitle: String = "",
    fallbackArtist: String = "",
    allowWebViewFallback: Boolean = true
  ): YouTubeResolvedAudioStream? {
    val cacheKey = "${videoId}_${quality.name}"
    val effectiveExcludedUrls = excludedUrls + getActiveFailedUrls(videoId)
    val now = System.currentTimeMillis()
    streamCache[cacheKey]?.let { cached ->
      if (cached.url !in effectiveExcludedUrls && cached.expiresAtMs > now + 180_000L) {
        lastFailureByVideoId.remove(videoId)
        return cached
      }
      streamCache.remove(cacheKey)
    }

    // Zero-latency retry recovery: reuse alternate verified URLs from other profiles/mirrors.
    if (effectiveExcludedUrls.isNotEmpty()) {
      val backups = backupCandidatesByKey[cacheKey].orEmpty()
      val remainingBackups = backups.toMutableList()
      for (candidate in backups) {
        if (candidate.url in effectiveExcludedUrls || candidate.expiresAtMs <= now + 180_000L) {
          remainingBackups.remove(candidate)
          continue
        }
        val (reachable, code) = probeStreamUrl(candidate)
        if (reachable) {
          remainingBackups.remove(candidate)
          if (remainingBackups.isEmpty()) {
            backupCandidatesByKey.remove(cacheKey)
          } else {
            backupCandidatesByKey[cacheKey] = remainingBackups
          }
          streamCache[cacheKey] = candidate
          lastFailureByVideoId.remove(videoId)
          return candidate
        }
        if (candidate.sourceProfileKey.isNotBlank() && (code == 0 || code in setOf(401, 403, 404, 410, 429))) {
          penalizeProfile(candidate.sourceProfileKey)
        }
        remainingBackups.removeAll {
          it.url == candidate.url ||
            (candidate.sourceProfileKey.isNotBlank() && it.sourceProfileKey == candidate.sourceProfileKey)
        }
      }
      if (remainingBackups.isEmpty()) {
        backupCandidatesByKey.remove(cacheKey)
      } else {
        backupCandidatesByKey[cacheKey] = remainingBackups
      }
    }

    if (effectiveExcludedUrls.isEmpty()) {
      val existingFuture = inFlightResolves[cacheKey]
      if (existingFuture != null) {
        return runCatching { existingFuture.get(9_000L, TimeUnit.MILLISECONDS) }.getOrNull()
      }
      val ownFuture = CompletableFuture<YouTubeResolvedAudioStream?>()
      val race = inFlightResolves.putIfAbsent(cacheKey, ownFuture)
      if (race != null) {
        return runCatching { race.get(9_000L, TimeUnit.MILLISECONDS) }.getOrNull()
      }
      return try {
        val result = resolveAudioStreamInternal(
          videoId = videoId,
          quality = quality,
          cacheKey = cacheKey,
          excludedUrls = emptySet(),
          verifyPlayback = verifyPlayback,
          fallbackTitle = fallbackTitle,
          fallbackArtist = fallbackArtist,
          allowWebViewFallback = allowWebViewFallback
        )
        ownFuture.complete(result)
        result
      } catch (t: Throwable) {
        ownFuture.complete(null)
        null
      } finally {
        inFlightResolves.remove(cacheKey, ownFuture)
      }
    }

    return resolveAudioStreamInternal(
      videoId = videoId,
      quality = quality,
      cacheKey = cacheKey,
      excludedUrls = effectiveExcludedUrls,
      verifyPlayback = verifyPlayback,
      fallbackTitle = fallbackTitle,
      fallbackArtist = fallbackArtist,
      allowWebViewFallback = allowWebViewFallback
    )
  }

  private fun profileKey(profile: PlayerClientProfile): String =
    "${profile.clientName}:${profile.clientVersion}"

  private fun recordProfileSuccess(key: String, latencyMs: Long) {
    profileFailureCount.remove(key)
    val prev = profileLatencyMs[key]
    val next = if (prev == null) latencyMs else ((prev * 2L) + latencyMs) / 3L
    profileLatencyMs[key] = next.coerceAtLeast(10L)
  }

  private fun penalizeProfile(key: String) {
    profileFailureCount.compute(key) { _, prev -> (prev ?: 0) + 1 }
  }

  private data class ProfileAttemptOutcome(
    val stream: YouTubeResolvedAudioStream? = null,
    val backups: List<YouTubeResolvedAudioStream> = emptyList(),
    val failureReason: String? = null
  )

  private fun attemptPlayerProfile(
    profile: PlayerClientProfile,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String>,
    verifyPlayback: Boolean
  ): ProfileAttemptOutcome {
    val startNs = System.nanoTime()
    val pKey = profileKey(profile)
    if (cachedVisitorData.isBlank() || profile.supportsCookieAuth || profile.needsSignatureTimestamp) {
      ensureYouTubeConfig(videoId)
    }
    val body = buildPlayerContext(profile).apply {
      put("videoId", videoId)
      put("racyCheckOk", true)
      put("contentCheckOk", true)
    }
    val playerOrigin = if (profile.clientName == "ANDROID_MUSIC") YTM_ORIGIN else YT_ORIGIN
    val res = postJsonWithStatus(
      url = buildPlayerUrl(includeWebApiKey = true, origin = playerOrigin),
      body = body,
      userAgent = profile.userAgent,
      origin = if (profile.sendOriginReferer) profile.requestOrigin else null,
      clientHeaderId = profile.clientHeaderId,
      clientVersion = profile.clientVersion,
      useCookieAuth = profile.supportsCookieAuth,
      connectTimeoutMs = 4_500,
      readTimeoutMs = 6_000
    )
    val response = res.json
    if (response == null) {
      penalizeProfile(pKey)
      return ProfileAttemptOutcome(failureReason = res.errorSummary ?: "Network error reaching YouTube")
    }

    val playability = response.optJSONObject("playabilityStatus")
    val status = playability?.optString("status").orEmpty()
    val reason = playability?.optString("reason").orEmpty()
    var failureMsg: String? = null
    if (status.isNotBlank() && status != "OK") {
      failureMsg = when (status) {
        "LOGIN_REQUIRED" -> if (isSignedIn()) {
          "Session expired — please re-sign in to YouTube"
        } else {
          "Sign-in / bot check (LOGIN_REQUIRED)"
        }
        "UNPLAYABLE", "ERROR" -> reason.ifBlank { "Video unavailable ($status)" }
        else -> reason.ifBlank { status }
      }
    }

    val streamingData = response.optJSONObject("streamingData")
    if (streamingData == null) {
      penalizeProfile(pKey)
      return ProfileAttemptOutcome(failureReason = failureMsg ?: "No streaming data returned")
    }

    val adaptive = streamingData.optJSONArray("adaptiveFormats")
    val fallbackFormats = streamingData.optJSONArray("formats")
    val lenSec = response.optJSONObject("videoDetails")?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
    val approxDurationMs = lenSec * 1000L
    val streamHeaders = if (profile.sendOriginReferer) {
      mapOf("Origin" to profile.requestOrigin, "Referer" to "${profile.requestOrigin}/")
    } else {
      emptyMap()
    }

    val candidates = ArrayList<YouTubeResolvedAudioStream>()
    candidates.addAll(
      InnerTubeParsers.selectAudioCandidates(
        formatsArray = adaptive,
        videoId = videoId,
        userAgent = profile.userAgent,
        quality = quality,
        approxDurationMs = approxDurationMs,
        allowMuxedFallback = false
      ).map { it.copy(headers = streamHeaders, sourceProfileKey = pKey) }
    )
    candidates.addAll(
      InnerTubeParsers.selectAudioCandidates(
        formatsArray = fallbackFormats,
        videoId = videoId,
        userAgent = profile.userAgent,
        quality = quality,
        approxDurationMs = approxDurationMs,
        allowMuxedFallback = true
      ).map { it.copy(headers = streamHeaders, sourceProfileKey = pKey) }
    )

    val distinctCandidates = candidates
      .distinctBy { it.url }
      .filter { it.url !in excludedUrls }
      .take(4)

    if (distinctCandidates.isEmpty()) {
      penalizeProfile(pKey)
      return ProfileAttemptOutcome(failureReason = failureMsg ?: "No direct audio URL returned")
    }

    if (!verifyPlayback && !profile.requiresProbe && (profileFailureCount[pKey] ?: 0) == 0 && distinctCandidates.isNotEmpty()) {
      val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
      recordProfileSuccess(pKey, latencyMs)
      return ProfileAttemptOutcome(
        stream = distinctCandidates.first(),
        backups = distinctCandidates.drop(1)
      )
    }

    val probePool = buildList {
      val firstPure = distinctCandidates.firstOrNull { it.fileExtension != "mp4" }
      val firstMuxed = distinctCandidates.firstOrNull { it.fileExtension == "mp4" }
      firstPure?.let { add(it) }
      if (firstMuxed != null && firstMuxed.url != firstPure?.url) add(firstMuxed)
      for (c in distinctCandidates) {
        if (size >= 2) break
        if (none { it.url == c.url }) add(c)
      }
    }

    for (candidate in probePool) {
      val (reachable, probeCode) = probeStreamUrl(candidate)
      if (reachable) {
        val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
        recordProfileSuccess(pKey, latencyMs)
        return ProfileAttemptOutcome(
          stream = candidate,
          backups = distinctCandidates.filter { it.url != candidate.url }
        )
      }
      failureMsg = if (probeCode > 0) "Stream blocked (HTTP $probeCode)" else "Stream connection failed"
    }

    penalizeProfile(pKey)
    return ProfileAttemptOutcome(failureReason = failureMsg)
  }

  private fun resolveAudioStreamInternal(
    videoId: String,
    quality: YouTubeAudioQuality,
    cacheKey: String,
    excludedUrls: Set<String>,
    verifyPlayback: Boolean,
    fallbackTitle: String,
    fallbackArtist: String,
    allowWebViewFallback: Boolean = true
  ): YouTubeResolvedAudioStream? {
    warmUpConfigAsync()
    val rankedProfiles = orderedPlayerProfiles()
    val collectedBackups = java.util.Collections.synchronizedList(ArrayList<YouTubeResolvedAudioStream>())
    val failureRef = AtomicReference<String?>(null)

    fun saveWin(winner: YouTubeResolvedAudioStream): YouTubeResolvedAudioStream {
      streamCache[cacheKey] = winner
      if (collectedBackups.isNotEmpty()) {
        backupCandidatesByKey[cacheKey] = collectedBackups.filter { it.url != winner.url }.distinctBy { it.url }
      }
      lastFailureByVideoId.remove(videoId)
      return winner
    }

    val skipTier1FastProfiles = excludedUrls.isNotEmpty()
    if (!skipTier1FastProfiles) {
      // Tier 1: Parallel fast race across top 3 adaptive-ranked profiles + top fast Piped/Invidious mirrors.
      val tier1Profiles = rankedProfiles.take(3)
      val pipedTop = OnlineMusicFallbackResolver.pipedMirrorBases.take(2)
      val invidiousTop = OnlineMusicFallbackResolver.getHealthyInvidiousHosts().take(1)
      val tier1Total = tier1Profiles.size + pipedTop.size + invidiousTop.size
      val tier1Pool = Executors.newFixedThreadPool(tier1Total.coerceAtMost(6))
      val tier1Winner = AtomicReference<YouTubeResolvedAudioStream?>(null)
      val tier1Latch = CountDownLatch(tier1Total)
      try {
        for (profile in tier1Profiles) {
          tier1Pool.execute {
            try {
              if (tier1Winner.get() == null) {
                val outcome = attemptPlayerProfile(profile, videoId, quality, excludedUrls, verifyPlayback)
                if (outcome.backups.isNotEmpty()) collectedBackups.addAll(outcome.backups)
                val st = outcome.stream
                if (st != null) {
                  if (!tier1Winner.compareAndSet(null, st)) {
                    collectedBackups.add(st)
                  }
                } else if (!outcome.failureReason.isNullOrBlank()) {
                  failureRef.compareAndSet(null, outcome.failureReason)
                }
              }
            } finally {
              tier1Latch.countDown()
            }
          }
        }
        for (host in pipedTop) {
          tier1Pool.execute {
            try {
              if (tier1Winner.get() == null) {
                val st = OnlineMusicFallbackResolver.resolveFromPipedHost(host, videoId, quality, excludedUrls) {
                  probeStreamUrl(it).first
                }
                if (st != null && !tier1Winner.compareAndSet(null, st)) {
                  collectedBackups.add(st)
                }
              }
            } finally {
              tier1Latch.countDown()
            }
          }
        }
        for (host in invidiousTop) {
          tier1Pool.execute {
            try {
              if (tier1Winner.get() == null) {
                val st = OnlineMusicFallbackResolver.resolveFromInvidiousHost(host, videoId, quality, excludedUrls) {
                  probeStreamUrl(it).first
                }
                if (st != null && !tier1Winner.compareAndSet(null, st)) {
                  collectedBackups.add(st)
                }
              }
            } finally {
              tier1Latch.countDown()
            }
          }
        }
        val tier1Deadline = System.currentTimeMillis() + 3_600L
        while (tier1Winner.get() == null && tier1Latch.count > 0 && System.currentTimeMillis() < tier1Deadline) {
          tier1Latch.await(80L, TimeUnit.MILLISECONDS)
        }
      } finally {
        tier1Pool.shutdownNow()
      }

      tier1Winner.get()?.let { return saveWin(it) }
    }

    // Tier 2: Parallel resilient fallback race (remaining/all profiles + mirrors + alternate song sources)
    val hint = YouTubeStreamCache.getTrackHint(videoId)
    val effectiveTitle = fallbackTitle.ifBlank { hint?.title.orEmpty() }
    val effectiveArtist = fallbackArtist.ifBlank { hint?.artist.orEmpty() }
    val remainingProfiles = if (skipTier1FastProfiles) rankedProfiles else rankedProfiles.drop(3)

    val tier2Tasks = ArrayList<() -> YouTubeResolvedAudioStream?>()
    if (effectiveTitle.isNotBlank()) {
      tier2Tasks.add {
        OnlineMusicFallbackResolver.resolveOpenSongFallback(
          videoId = videoId,
          title = effectiveTitle,
          artist = effectiveArtist,
          quality = quality,
          excludedUrls = excludedUrls
        ) { probeStreamUrl(it).first }?.copy(sourceProfileKey = "OPEN_FALLBACK")
      }
      tier2Tasks.add {
        resolveAlternateYouTubeSongStream(
          originalVideoId = videoId,
          title = effectiveTitle,
          artist = effectiveArtist,
          quality = quality,
          excludedUrls = excludedUrls
        )
      }
    }
    tier2Tasks.add {
      OnlineMusicFallbackResolver.resolveViaPublicMirrors(
        videoId = videoId,
        quality = quality,
        excludedUrls = excludedUrls,
        maxHostsPerType = 4,
        timeoutMs = 3_800L
      ) { probeStreamUrl(it).first }?.copy(sourceProfileKey = "MIRROR")
    }
    for (profile in remainingProfiles) {
      tier2Tasks.add {
        val outcome = attemptPlayerProfile(profile, videoId, quality, excludedUrls, verifyPlayback = true)
        if (outcome.backups.isNotEmpty()) collectedBackups.addAll(outcome.backups)
        if (outcome.stream == null && !outcome.failureReason.isNullOrBlank()) {
          failureRef.compareAndSet(null, outcome.failureReason)
        }
        outcome.stream
      }
    }

    val tier2Pool = Executors.newFixedThreadPool(tier2Tasks.size.coerceAtMost(10))
    val tier2Winner = AtomicReference<YouTubeResolvedAudioStream?>(null)
    val tier2Latch = CountDownLatch(tier2Tasks.size)
    try {
      for (task in tier2Tasks) {
        tier2Pool.execute {
          try {
            if (tier2Winner.get() == null) {
              val st = runCatching { task() }.getOrNull()
              if (st != null && !tier2Winner.compareAndSet(null, st)) {
                collectedBackups.add(st)
              }
            }
          } finally {
            tier2Latch.countDown()
          }
        }
      }
      val tier2Deadline = System.currentTimeMillis() + 7_200L
      while (tier2Winner.get() == null && tier2Latch.count > 0 && System.currentTimeMillis() < tier2Deadline) {
        tier2Latch.await(90L, TimeUnit.MILLISECONDS)
      }
    } finally {
      tier2Pool.shutdownNow()
    }

    tier2Winner.get()?.let { return saveWin(it) }

    // Tier 3: Last-resort single-flight headless WebView fallback (never run for background prewarming)
    if (allowWebViewFallback) {
      val ctx = appContext
      if (ctx != null) {
        val (wvStream, wvBotCheck) = YouTubeWebViewExtractor.extractStreamBlocking(
          context = ctx,
          videoId = videoId,
          quality = quality,
          excludedUrls = excludedUrls
        )
        if (wvStream != null && wvStream.url !in excludedUrls && probeStreamUrl(wvStream).first) {
          return saveWin(wvStream.copy(sourceProfileKey = "WEBVIEW"))
        } else if (wvBotCheck && !isSignedIn()) {
          failureRef.set("Sign-in / bot check (LOGIN_REQUIRED)")
        }
      }
    }

    lastFailureByVideoId[videoId] = failureRef.get() ?: "Unable to resolve playable audio stream"
    return null
  }

  private fun resolveAlternateYouTubeSongStream(
    originalVideoId: String,
    title: String,
    artist: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String>
  ): YouTubeResolvedAudioStream? {
    val cleanTitle = OnlineMusicFallbackResolver.cleanTrackSearchTerm(title)
    if (cleanTitle.isBlank()) return null
    val cleanArtist = artist.trim().takeUnless {
      it.equals("YouTube", true) || it.equals("YouTube Music", true) || it.equals("Unknown Artist", true)
    }.orEmpty()
    val query = listOf(cleanTitle, cleanArtist, "audio").filter { it.isNotBlank() }.joinToString(" ")
    val alternateIds = LinkedHashSet<String>()
    for (params in listOf("EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D", null)) {
      val body = buildWebRemixContext().apply {
        put("query", query)
        if (params != null) put("params", params)
      }
      val json = postJsonWithStatus(
        url = "$YTM_ORIGIN/youtubei/v1/search?prettyPrint=false",
        body = body,
        userAgent = WEB_UA,
        origin = YTM_ORIGIN,
        clientHeaderId = WEB_REMIX_CLIENT_ID,
        clientVersion = WEB_REMIX_VERSION,
        useCookieAuth = false,
        connectTimeoutMs = 3_000,
        readTimeoutMs = 4_000
      ).json ?: continue
      val parsed = InnerTubeParsers.parseWebRemixSearch(json)
      parsed.tracks.forEach { t ->
        if (t.videoId.isNotBlank() && t.videoId != originalVideoId && alternateIds.size < 4) {
          alternateIds.add(t.videoId)
        }
      }
      if (alternateIds.size >= 3) break
    }
    if (alternateIds.isEmpty()) return null
    val candidateProfiles = orderedPlayerProfiles().take(4)
    for (altId in alternateIds) {
      for (profile in candidateProfiles) {
        val outcome = attemptPlayerProfile(profile, altId, quality, excludedUrls, verifyPlayback = true)
        if (outcome.stream != null) {
          return outcome.stream.copy(videoId = originalVideoId)
        }
      }
    }
    return null
  }

  suspend fun resolveAudioStream(
    videoId: String,
    quality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST
  ): YouTubeResolvedAudioStream? = withContext(Dispatchers.IO) {
    resolveAudioStreamBlocking(videoId, quality)
  }

  fun clearCaches() {
    streamCache.clear()
    backupCandidatesByKey.clear()
    homeCache.clear()
    lastFailureByVideoId.clear()
  }

  private fun orderedPlayerProfiles(): List<PlayerClientProfile> {
    val signedIn = isSignedIn()
    return playerProfiles.sortedWith(
      compareBy<PlayerClientProfile> { profileFailureCount[profileKey(it)] ?: 0 }
        .thenByDescending { if (signedIn && it.supportsCookieAuth) 1 else 0 }
        .thenBy { profileLatencyMs[profileKey(it)] ?: 2_000L }
    )
  }

  private fun buildPlayerUrl(includeWebApiKey: Boolean = true, origin: String = YT_ORIGIN): String {
    val key = if (includeWebApiKey) cachedApiKey else ""
    return if (key.isNotBlank()) {
      "$origin/youtubei/v1/player?prettyPrint=false&key=$key"
    } else {
      "$origin/youtubei/v1/player?prettyPrint=false"
    }
  }

  private fun ensureYouTubeConfig(sampleVideoId: String?) {
    if (cachedVisitorData.isBlank()) {
      val swText = getText("$YT_ORIGIN/sw.js_data", WEB_UA, timeoutMs = 2_800)
      if (!swText.isNullOrBlank()) {
        val match = Regex("\"(Cg[A-Za-z0-9_\\-=%]{8,})\"").find(swText)
        val vd = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (vd.isNotBlank()) {
          cachedVisitorData = vd
        }
      }
    }

    if (cachedApiKey.isBlank() || cachedSts <= 0 || cachedVisitorData.isBlank()) {
      val id = sampleVideoId?.takeIf { it.isNotBlank() } ?: "dQw4w9WgXcQ"
      val embedHtml = getText("$YT_ORIGIN/embed/$id", WEB_UA, timeoutMs = 3_000)
      if (!embedHtml.isNullOrBlank()) {
        if (cachedVisitorData.isBlank()) {
          Regex("\"VISITOR_DATA\"\\s*:\\s*\"([^\"]+)\"").find(embedHtml)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?.let { cachedVisitorData = it }
        }
        if (cachedApiKey.isBlank()) {
          Regex("\"INNERTUBE_API_KEY\"\\s*:\\s*\"([^\"]+)\"").find(embedHtml)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?.let { cachedApiKey = it }
        }
        if (cachedSts <= 0) {
          val inlineSts = Regex("\"sts\"\\s*:\\s*(\\d+)").find(embedHtml)?.groupValues?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it > 10_000 }
          if (inlineSts != null) {
            cachedSts = inlineSts
          } else {
            val jsPath = Regex("\"jsUrl\"\\s*:\\s*\"([^\"]+base\\.js)\"")
              .find(embedHtml)?.groupValues?.getOrNull(1)
              ?.replace("\\/", "/")
              ?.takeIf { it.isNotBlank() }
            if (jsPath != null) {
              val fullJsUrl = if (jsPath.startsWith("http")) jsPath else "$YT_ORIGIN$jsPath"
              val jsText = getText(fullJsUrl, WEB_UA, timeoutMs = 3_000)
              val jsSts = jsText?.let {
                Regex("signatureTimestamp\\s*[:=]\\s*(\\d{5,6})").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull()
              }
              if (jsSts != null && jsSts > 10_000) {
                cachedSts = jsSts
              }
            }
          }
        }
      }
    }
  }

  private fun captureVisitorData(json: JSONObject?) {
    val vd = json?.optJSONObject("responseContext")?.optString("visitorData")?.trim().orEmpty()
    if (vd.isNotBlank()) {
      cachedVisitorData = vd
    }
  }

  private fun probeStreamUrl(stream: YouTubeResolvedAudioStream): Pair<Boolean, Int> {
    // Probe with ExoPlayer's exact un-ranged open pattern first so googlevideo 403s are caught immediately.
    val unRanged = probeSingleAttempt(
      url = stream.url,
      userAgent = stream.userAgent,
      headers = stream.headers,
      rangeHeader = null
    )
    if (unRanged.first) return unRanged
    if (unRanged.second in setOf(401, 403, 404, 410)) return unRanged
    return probeSingleAttempt(
      url = stream.url,
      userAgent = stream.userAgent,
      headers = stream.headers,
      rangeHeader = "bytes=0-4095"
    )
  }

  private fun probeSingleAttempt(
    url: String,
    userAgent: String,
    headers: Map<String, String>,
    rangeHeader: String?
  ): Pair<Boolean, Int> {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 2_000
        readTimeout = 2_400
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", userAgent)
        for ((k, v) in headers) {
          setRequestProperty(k, v)
        }
        if (!rangeHeader.isNullOrBlank()) {
          setRequestProperty("Range", rangeHeader)
        }
      }
      val code = conn.responseCode
      val contentType = conn.contentType?.lowercase().orEmpty()
      if (code !in 200..299 || contentType.startsWith("text/html")) {
        return false to code
      }
      val buf = ByteArray(2048)
      val read = conn.inputStream.use { input -> input.read(buf) }
      if (read <= 0) {
        return false to code
      }
      true to code
    } catch (_: Throwable) {
      false to 0
    } finally {
      conn?.disconnect()
    }
  }

  private fun buildWebRemixContext(): JSONObject {
    val loc = Locale.getDefault()
    val hl = loc.language.ifBlank { "en" }
    val gl = loc.country.ifBlank { "US" }
    val vd = cachedVisitorData
    return JSONObject().apply {
      put(
        "context",
        JSONObject().apply {
          put(
            "client",
            JSONObject().apply {
              put("clientName", "WEB_REMIX")
              put("clientVersion", WEB_REMIX_VERSION)
              put("hl", hl)
              put("gl", gl)
              if (vd.isNotBlank()) put("visitorData", vd)
            }
          )
        }
      )
    }
  }

  private fun buildWebContext(): JSONObject {
    val loc = Locale.getDefault()
    val hl = loc.language.ifBlank { "en" }
    val gl = loc.country.ifBlank { "US" }
    val vd = cachedVisitorData
    return JSONObject().apply {
      put(
        "context",
        JSONObject().apply {
          put(
            "client",
            JSONObject().apply {
              put("clientName", "WEB")
              put("clientVersion", WEB_VERSION)
              put("hl", hl)
              put("gl", gl)
              if (vd.isNotBlank()) put("visitorData", vd)
            }
          )
        }
      )
    }
  }

  private fun buildPlayerContext(profile: PlayerClientProfile): JSONObject {
    val loc = Locale.getDefault()
    val hl = loc.language.ifBlank { "en" }
    val gl = loc.country.ifBlank { "US" }
    val vd = cachedVisitorData
    val sts = cachedSts.takeIf { it > 0 } ?: DEFAULT_STS
    return JSONObject().apply {
      put(
        "context",
        JSONObject().apply {
          put(
            "client",
            JSONObject().apply {
              put("clientName", profile.clientName)
              put("clientVersion", profile.clientVersion)
              put("userAgent", profile.userAgent)
              put("hl", hl)
              put("gl", gl)
              if (vd.isNotBlank()) put("visitorData", vd)
              profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
              profile.osName?.let { put("osName", it) }
              profile.osVersion?.let { put("osVersion", it) }
              profile.deviceMake?.let { put("deviceMake", it) }
              profile.deviceModel?.let { put("deviceModel", it) }
              profile.clientScreen?.let { put("clientScreen", it) }
            }
          )
          put("user", JSONObject().apply { put("lockedSafetyMode", false) })
          put("request", JSONObject().apply { put("useSsl", true) })
          profile.embedUrl?.let { embed ->
            put(
              "thirdParty",
              JSONObject().apply {
                put("embedUrl", embed)
              }
            )
          }
        }
      )
      if (profile.needsSignatureTimestamp) {
        put(
          "playbackContext",
          JSONObject().apply {
            put(
              "contentPlaybackContext",
              JSONObject().apply {
                put("signatureTimestamp", sts)
                put("html5Preference", "HTML5_PREF_WANTS")
              }
            )
          }
        )
      }
    }
  }

  private fun postJson(
    url: String,
    body: JSONObject,
    userAgent: String,
    origin: String?,
    clientHeaderId: String,
    clientVersion: String,
    useCookieAuth: Boolean = false
  ): JSONObject? = postJsonWithStatus(
    url = url,
    body = body,
    userAgent = userAgent,
    origin = origin,
    clientHeaderId = clientHeaderId,
    clientVersion = clientVersion,
    useCookieAuth = useCookieAuth
  ).json

  private fun postJsonWithStatus(
    url: String,
    body: JSONObject,
    userAgent: String,
    origin: String?,
    clientHeaderId: String,
    clientVersion: String,
    useCookieAuth: Boolean = false,
    connectTimeoutMs: Int = 5_000,
    readTimeoutMs: Int = 7_000
  ): PostResult {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = connectTimeoutMs
        readTimeout = readTimeoutMs
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("X-YouTube-Client-Name", clientHeaderId)
        setRequestProperty("X-YouTube-Client-Version", clientVersion)
        val vd = cachedVisitorData
        if (vd.isNotBlank()) {
          setRequestProperty("X-Goog-Visitor-Id", vd)
        }
        val apiKey = cachedApiKey
        if (apiKey.isNotBlank()) {
          setRequestProperty("X-Goog-Api-Key", apiKey)
        }
        if (origin != null) {
          setRequestProperty("Origin", origin)
          setRequestProperty("Referer", "$origin/")
        }
        if (useCookieAuth) {
          val cookie = cachedAuthCookie
          if (cookie.isNotBlank()) {
            val authOrigin = origin ?: YT_ORIGIN
            setRequestProperty("Cookie", cookie)
            setRequestProperty("X-Origin", authOrigin)
            setRequestProperty("X-Goog-AuthUser", "0")
            buildSapisidAuthHeader(cookie, authOrigin)?.let { auth ->
              setRequestProperty("Authorization", auth)
            }
          }
        }
      }
      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
        writer.write(body.toString())
        writer.flush()
      }
      val code = conn.responseCode
      if (code !in 200..299) {
        return PostResult(httpCode = code, errorSummary = "YouTube returned HTTP $code")
      }
      val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
      if (text.isBlank()) {
        PostResult(httpCode = code, errorSummary = "Empty response from YouTube")
      } else {
        val json = JSONObject(text)
        captureVisitorData(json)
        PostResult(json = json, httpCode = code)
      }
    } catch (t: Throwable) {
      PostResult(errorSummary = t.message ?: t.javaClass.simpleName)
    } finally {
      conn?.disconnect()
    }
  }

  private fun extractCookieValue(cookieHeader: String, name: String): String? {
    val parts = cookieHeader.split(';')
    for (part in parts) {
      val trimmed = part.trim()
      val idx = trimmed.indexOf('=')
      if (idx > 0 && trimmed.substring(0, idx).trim() == name) {
        return trimmed.substring(idx + 1).trim().takeIf { it.isNotBlank() }
      }
    }
    return null
  }

  private fun extractSapisidCookie(cookieHeader: String): String? {
    if (cookieHeader.isBlank()) return null
    return extractCookieValue(cookieHeader, "SAPISID")
      ?: extractCookieValue(cookieHeader, "__Secure-3PAPISID")
      ?: extractCookieValue(cookieHeader, "__Secure-1PAPISID")
  }

  private fun buildSapisidAuthHeader(cookieHeader: String, origin: String): String? {
    val sapisid = extractSapisidCookie(cookieHeader) ?: return null
    val ts = System.currentTimeMillis() / 1000L
    val input = "$ts $sapisid $origin"
    val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
    val hex = bytes.joinToString("") { "%02x".format(it) }
    return "SAPISIDHASH ${ts}_$hex"
  }

  private fun getJson(url: String, timeoutMs: Int = 5_000): JSONObject? {
    val text = getText(url, WEB_UA, accept = "application/json", timeoutMs = timeoutMs) ?: return null
    return runCatching { JSONObject(text) }.getOrNull()
  }

  private fun getText(
    url: String,
    userAgent: String,
    accept: String = "*/*",
    timeoutMs: Int = 4_500
  ): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = timeoutMs
        readTimeout = timeoutMs + 1_000
        instanceFollowRedirects = true
        setRequestProperty("Accept", accept)
        setRequestProperty("User-Agent", userAgent)
        if (url.startsWith(YT_ORIGIN) && cachedAuthCookie.isNotBlank()) {
          setRequestProperty("Cookie", cachedAuthCookie)
        }
      }
      if (conn.responseCode !in 200..299) return null
      val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
      text.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }
}
