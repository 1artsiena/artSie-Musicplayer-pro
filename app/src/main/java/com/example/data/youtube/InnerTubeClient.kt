package com.example.data.youtube

import android.content.Context
import android.webkit.CookieManager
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
    val embedUrl: String? = null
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
      deviceModel = "Quest 3"
    ),
    PlayerClientProfile(
      clientName = "TVHTML5",
      clientHeaderId = "7",
      clientVersion = "7.20250421.19.00",
      userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
      sendOriginReferer = true,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true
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
      deviceModel = "iPhone16,2"
    ),
    PlayerClientProfile(
      clientName = "ANDROID_VR",
      clientHeaderId = "28",
      clientVersion = "1.65.10",
      userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
      sendOriginReferer = false,
      supportsCookieAuth = false,
      androidSdkVersion = 32,
      osName = "Android",
      osVersion = "12L",
      deviceMake = "Oculus",
      deviceModel = "Quest 3"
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
      embedUrl = "https://www.youtube.com/"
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
      embedUrl = "https://www.youtube.com/"
    ),
    PlayerClientProfile(
      clientName = "MWEB",
      clientHeaderId = "2",
      clientVersion = "2.20250421.01.00",
      userAgent = MWEB_UA,
      sendOriginReferer = true,
      requestOrigin = MWEB_ORIGIN,
      supportsCookieAuth = true,
      needsSignatureTimestamp = true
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
      deviceModel = "Pixel 8"
    )
  )

  private val pipedMirrorBases = listOf(
    "https://api.piped.private.coffee",
    "https://pipedapi.adminforge.de",
    "https://pipedapi.leptons.xyz",
    "https://api.piped.yt",
    "https://pipedapi.nosebs.ru",
    "https://pipedapi.kavin.rocks"
  )

  private val fallbackInvidiousBases = listOf(
    "https://yewtu.be",
    "https://inv.nadeko.net",
    "https://invidious.nerdvpn.de",
    "https://invidious.privacydev.net",
    "https://inv.tux.pizza",
    "https://invidious.fdn.fr",
    "https://iv.datura.network"
  )

  private val streamCache = ConcurrentHashMap<String, YouTubeResolvedAudioStream>()
  private val inFlightResolves = ConcurrentHashMap<String, CompletableFuture<YouTubeResolvedAudioStream?>>()
  private val homeCache = ConcurrentHashMap<YouTubeMoodCategory, YouTubeHomeFeed>()
  private val lastFailureByVideoId = ConcurrentHashMap<String, String>()
  private val configWarmupExecutor = Executors.newSingleThreadExecutor()
  private val configWarmupStarted = AtomicBoolean(false)

  @Volatile private var appContext: Context? = null
  @Volatile private var cachedVisitorData: String = ""
  @Volatile private var cachedApiKey: String = ""
  @Volatile private var cachedSts: Int = 0
  @Volatile private var cachedAuthCookie: String = ""
  @Volatile private var cachedDynamicInvidious: List<String> = emptyList()
  @Volatile private var cachedInvidiousFetchedAtMs: Long = 0L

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
        runCatching { getHealthyInvidiousHosts() }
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

  fun confirmWorkingStream(
    videoId: String,
    quality: YouTubeAudioQuality,
    stream: YouTubeResolvedAudioStream
  ) {
    val cacheKey = "${videoId}_${quality.name}"
    streamCache[cacheKey] = stream
    lastFailureByVideoId.remove(videoId)
  }

  fun getLastFailureReason(videoId: String): String? = lastFailureByVideoId[videoId]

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

  suspend fun fetchPlaylistDetail(rawPlaylistId: String): Result<YouTubePlaylistDetail> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanId = rawPlaylistId.removePrefix("VL").trim()
      require(cleanId.isNotEmpty()) { "Invalid playlist ID" }

      val browseBody = buildWebRemixContext().apply {
        put("browseId", "VL$cleanId")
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

      if (detail == null || detail.tracks.isEmpty()) {
        val nextBody = buildWebRemixContext().apply {
          put("playlistId", cleanId)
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
    verifyPlayback: Boolean = true
  ): YouTubeResolvedAudioStream? {
    val cacheKey = "${videoId}_${quality.name}"
    val now = System.currentTimeMillis()
    streamCache[cacheKey]?.let { cached ->
      if (cached.url !in excludedUrls && cached.expiresAtMs > now + 180_000L) {
        lastFailureByVideoId.remove(videoId)
        return cached
      }
      streamCache.remove(cacheKey)
    }

    if (excludedUrls.isEmpty()) {
      val existingFuture = inFlightResolves[cacheKey]
      if (existingFuture != null) {
        return runCatching { existingFuture.get(12_000L, TimeUnit.MILLISECONDS) }.getOrNull()
      }
      val ownFuture = CompletableFuture<YouTubeResolvedAudioStream?>()
      val race = inFlightResolves.putIfAbsent(cacheKey, ownFuture)
      if (race != null) {
        return runCatching { race.get(12_000L, TimeUnit.MILLISECONDS) }.getOrNull()
      }
      return try {
        val result = resolveAudioStreamInternal(
          videoId = videoId,
          quality = quality,
          cacheKey = cacheKey,
          excludedUrls = emptySet(),
          verifyPlayback = verifyPlayback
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
      excludedUrls = excludedUrls,
      verifyPlayback = verifyPlayback
    )
  }

  private fun resolveAudioStreamInternal(
    videoId: String,
    quality: YouTubeAudioQuality,
    cacheKey: String,
    excludedUrls: Set<String>,
    verifyPlayback: Boolean
  ): YouTubeResolvedAudioStream? {
    warmUpConfigAsync()

    var lastFailureReason: String? = null
    var ensuredWebConfig = false

    for ((profileIdx, profile) in orderedPlayerProfiles().withIndex()) {
      if (!ensuredWebConfig && (profile.supportsCookieAuth || profile.needsSignatureTimestamp)) {
        ensuredWebConfig = true
        ensureYouTubeConfig(videoId)
      }
      val body = buildPlayerContext(profile).apply {
        put("videoId", videoId)
        put("racyCheckOk", true)
        put("contentCheckOk", true)
      }
      val res = postJsonWithStatus(
        url = buildPlayerUrl(profile.supportsCookieAuth),
        body = body,
        userAgent = profile.userAgent,
        origin = if (profile.sendOriginReferer) profile.requestOrigin else null,
        clientHeaderId = profile.clientHeaderId,
        clientVersion = profile.clientVersion,
        useCookieAuth = profile.supportsCookieAuth
      )
      val response = res.json
      if (response == null) {
        lastFailureReason = res.errorSummary ?: "Network error reaching YouTube"
        continue
      }

      val playability = response.optJSONObject("playabilityStatus")
      val status = playability?.optString("status").orEmpty()
      val reason = playability?.optString("reason").orEmpty()
      if (status.isNotBlank() && status != "OK") {
        lastFailureReason = when (status) {
          "LOGIN_REQUIRED" -> if (isSignedIn()) {
            "Session expired — please re-sign in to YouTube"
          } else {
            "Sign-in / bot check (LOGIN_REQUIRED)"
          }
          "UNPLAYABLE", "ERROR" -> reason.ifBlank { "Video unavailable ($status)" }
          else -> reason.ifBlank { status }
        }
      }

      val streamingData = response.optJSONObject("streamingData") ?: continue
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
        ).map { it.copy(headers = streamHeaders) }
      )
      candidates.addAll(
        InnerTubeParsers.selectAudioCandidates(
          formatsArray = fallbackFormats,
          videoId = videoId,
          userAgent = profile.userAgent,
          quality = quality,
          approxDurationMs = approxDurationMs,
          allowMuxedFallback = true
        ).map { it.copy(headers = streamHeaders) }
      )

      if (candidates.isEmpty()) {
        if (lastFailureReason == null) {
          lastFailureReason = "No direct audio URL returned"
        }
        continue
      }

      val distinctCandidates = candidates
        .distinctBy { it.url }
        .filter { it.url !in excludedUrls }
        .take(5)
      if (!verifyPlayback && profileIdx == 0 && excludedUrls.isEmpty() && distinctCandidates.isNotEmpty()) {
        // Fast path: let ExoPlayer connect directly on attempt 0 instead of doing 2 throwaway HTTP probes first.
        lastFailureByVideoId.remove(videoId)
        return distinctCandidates.first()
      }
      for (candidate in distinctCandidates) {
        val (reachable, probeCode) = probeStreamUrl(candidate)
        if (reachable) {
          streamCache[cacheKey] = candidate
          lastFailureByVideoId.remove(videoId)
          return candidate
        }
        lastFailureReason = if (probeCode > 0) {
          "Stream blocked (HTTP $probeCode)"
        } else {
          "Stream connection failed"
        }
      }
    }

    appContext?.let { ctx ->
      val (wvStream, wvBotCheck) = YouTubeWebViewExtractor.extractStreamBlocking(
        context = ctx,
        videoId = videoId,
        quality = quality,
        excludedUrls = excludedUrls
      )
      if (wvStream != null && wvStream.url !in excludedUrls && probeStreamUrl(wvStream).first) {
        streamCache[cacheKey] = wvStream
        lastFailureByVideoId.remove(videoId)
        return wvStream
      }
      if (wvBotCheck && !isSignedIn()) {
        lastFailureReason = "Sign-in / bot check (LOGIN_REQUIRED)"
      }
    }

    val mirrorStream = resolveViaPublicMirrors(videoId, quality, excludedUrls)
    if (mirrorStream != null) {
      streamCache[cacheKey] = mirrorStream
      lastFailureByVideoId.remove(videoId)
      return mirrorStream
    }

    lastFailureByVideoId[videoId] = lastFailureReason ?: "Unable to resolve playable audio stream"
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
    homeCache.clear()
    lastFailureByVideoId.clear()
  }

  private fun orderedPlayerProfiles(): List<PlayerClientProfile> {
    return if (isSignedIn()) {
      playerProfiles.sortedByDescending { it.supportsCookieAuth }
    } else {
      playerProfiles
    }
  }

  private fun buildPlayerUrl(includeWebApiKey: Boolean = true): String {
    val key = if (includeWebApiKey) cachedApiKey else ""
    return if (key.isNotBlank()) {
      "$YT_ORIGIN/youtubei/v1/player?prettyPrint=false&key=$key"
    } else {
      "$YT_ORIGIN/youtubei/v1/player?prettyPrint=false"
    }
  }

  private fun ensureYouTubeConfig(sampleVideoId: String?) {
    if (cachedVisitorData.isBlank()) {
      val swText = getText("$YT_ORIGIN/sw.js_data", WEB_UA, timeoutMs = 4_000)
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
      val embedHtml = getText("$YT_ORIGIN/embed/$id", WEB_UA, timeoutMs = 4_500)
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
          Regex("\"sts\"\\s*:\\s*(\\d+)").find(embedHtml)?.groupValues?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it > 10_000 }
            ?.let { cachedSts = it }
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
    val openGet = probeSingleAttempt(
      url = stream.url,
      userAgent = stream.userAgent,
      headers = stream.headers,
      rangeHeader = null
    )
    if (!openGet.first) return openGet
    if (stream.url.contains("googlevideo.com") && (stream.contentLength < 0L || stream.contentLength > 262_144L)) {
      val midProbe = probeSingleAttempt(
        url = stream.url,
        userAgent = stream.userAgent,
        headers = stream.headers,
        rangeHeader = "bytes=131072-135167"
      )
      if (!midProbe.first && midProbe.second != 416) {
        return midProbe
      }
    }
    return openGet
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
        connectTimeout = 3_000
        readTimeout = 3_500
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
      val buf = ByteArray(4096)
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

  private fun resolveViaPublicMirrors(
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet()
  ): YouTubeResolvedAudioStream? {
    val invidiousHosts = getHealthyInvidiousHosts().take(3)
    val pipedHosts = pipedMirrorBases.take(3)
    val tasks = ArrayList<() -> YouTubeResolvedAudioStream?>(invidiousHosts.size + pipedHosts.size)

    for (base in invidiousHosts) {
      tasks.add { resolveFromInvidiousHost(base, videoId, quality, excludedUrls) }
    }
    for (base in pipedHosts) {
      tasks.add { resolveFromPipedHost(base, videoId, quality, excludedUrls) }
    }
    if (tasks.isEmpty()) return null

    val pool = Executors.newFixedThreadPool(tasks.size.coerceAtMost(4))
    val winner = AtomicReference<YouTubeResolvedAudioStream?>(null)
    val latch = CountDownLatch(tasks.size)
    try {
      for (task in tasks) {
        pool.execute {
          try {
            if (winner.get() == null) {
              val res = task()
              if (res != null) {
                winner.compareAndSet(null, res)
              }
            }
          } finally {
            latch.countDown()
          }
        }
      }
      val deadlineMs = System.currentTimeMillis() + 5_500L
      while (winner.get() == null && latch.count > 0 && System.currentTimeMillis() < deadlineMs) {
        latch.await(150L, TimeUnit.MILLISECONDS)
      }
    } finally {
      pool.shutdownNow()
    }
    return winner.get()
  }

  private fun resolveFromInvidiousHost(
    base: String,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet()
  ): YouTubeResolvedAudioStream? {
    val json = getJson("$base/api/v1/videos/$videoId?local=true", timeoutMs = 3_000)
    val approxDurMs = json?.optLong("lengthSeconds", 0L)?.coerceAtLeast(0L)?.times(1000L) ?: 0L
    val normalized = JSONArray()

    if (json != null) {
      val rawFormats = json.optJSONArray("adaptiveFormats")
      if (rawFormats != null) {
        for (i in 0 until rawFormats.length()) {
          val item = rawFormats.optJSONObject(i) ?: continue
          val rawUrl = item.optString("url").takeIf { it.isNotBlank() } ?: continue
          val resolvedUrl = resolveRelativeUrl(base, rawUrl) ?: continue
          val mime = item.optString("type")
          if (!mime.lowercase().startsWith("audio/")) continue
          val bitrate = item.optString("bitrate").toIntOrNull() ?: item.optInt("bitrate", 0)
          val contentLength = item.optString("clen").toLongOrNull() ?: -1L
          normalized.put(
            JSONObject().apply {
              put("url", resolvedUrl)
              put("mimeType", mime)
              put("bitrate", bitrate)
              if (contentLength > 0L) put("contentLength", contentLength)
            }
          )
        }
      }
    }

    val candidates = ArrayList<YouTubeResolvedAudioStream>()
    if (normalized.length() > 0) {
      candidates.addAll(
        InnerTubeParsers.selectAudioCandidates(
          formatsArray = normalized,
          videoId = videoId,
          userAgent = WEB_UA,
          quality = quality,
          approxDurationMs = approxDurMs
        )
      )
    }

    val proxyFallbackItags = when (quality) {
      YouTubeAudioQuality.OPUS_MAX -> listOf(251, 140, 18)
      else -> listOf(140, 251, 18)
    }
    for (itag in proxyFallbackItags) {
      val (mime, codec, ext) = when (itag) {
        251 -> Triple("audio/webm", "OPUS", "webm")
        18 -> Triple("video/mp4", "MP4", "mp4")
        else -> Triple("audio/mp4", "M4A", "m4a")
      }
      candidates.add(
        YouTubeResolvedAudioStream(
          videoId = videoId,
          url = "$base/latest_version?id=$videoId&itag=$itag&local=true",
          userAgent = WEB_UA,
          mimeType = mime,
          bitrateBps = if (itag == 251) 160_000 else 128_000,
          codecLabel = codec,
          fileExtension = ext,
          contentLength = -1L,
          approxDurationMs = approxDurMs,
          expiresAtMs = System.currentTimeMillis() + 3L * 3600L * 1000L
        )
      )
    }

    for (candidate in candidates.distinctBy { it.url }.filter { it.url !in excludedUrls }.take(3)) {
      if (probeStreamUrl(candidate).first) {
        return candidate
      }
    }
    return null
  }

  private fun resolveFromPipedHost(
    base: String,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet()
  ): YouTubeResolvedAudioStream? {
    val json = getJson("$base/streams/$videoId", timeoutMs = 3_000) ?: return null
    val approxDurMs = json.optLong("duration", 0L).coerceAtLeast(0L) * 1000L
    val rawStreams = json.optJSONArray("audioStreams") ?: return null
    val normalized = JSONArray()
    for (i in 0 until rawStreams.length()) {
      val item = rawStreams.optJSONObject(i) ?: continue
      val rawUrl = item.optString("url").takeIf { it.isNotBlank() } ?: continue
      val resolvedUrl = resolveRelativeUrl(base, rawUrl) ?: continue
      val mime = item.optString("mimeType").ifBlank { "audio/mp4" }
      val bitrate = item.optInt("bitrate", 0)
      val contentLength = item.optLong("contentLength", -1L)
      normalized.put(
        JSONObject().apply {
          put("url", resolvedUrl)
          put("mimeType", mime)
          put("bitrate", bitrate)
          if (contentLength > 0L) put("contentLength", contentLength)
        }
      )
    }
    val candidates = InnerTubeParsers.selectAudioCandidates(
      formatsArray = normalized,
      videoId = videoId,
      userAgent = WEB_UA,
      quality = quality,
      approxDurationMs = approxDurMs
    )
    for (candidate in candidates.filter { it.url !in excludedUrls }.take(2)) {
      if (probeStreamUrl(candidate).first) {
        return candidate
      }
    }
    return null
  }

  private fun getHealthyInvidiousHosts(): List<String> {
    val now = System.currentTimeMillis()
    val cached = cachedDynamicInvidious
    if (cached.isNotEmpty() && now - cachedInvidiousFetchedAtMs < 15 * 60_000L) {
      return (cached + fallbackInvidiousBases).distinct()
    }

    val text = getText("https://api.invidious.io/instances.json?sort_by=health", WEB_UA, timeoutMs = 3_500)
    if (!text.isNullOrBlank()) {
      val discovered = ArrayList<String>()
      runCatching {
        val arr = JSONArray(text)
        for (i in 0 until arr.length()) {
          val pair = arr.optJSONArray(i) ?: continue
          val meta = pair.optJSONObject(1) ?: continue
          if (meta.optString("type") != "https") continue
          if (!meta.optBoolean("api", false)) continue
          val monitorDown = meta.optJSONObject("monitor")?.optBoolean("down", false) ?: false
          if (monitorDown) continue
          val uri = meta.optString("uri").trim().trimEnd('/')
          if (uri.startsWith("https://")) {
            discovered.add(uri)
          }
          if (discovered.size >= 8) break
        }
      }
      if (discovered.isNotEmpty()) {
        cachedDynamicInvidious = discovered
        cachedInvidiousFetchedAtMs = now
        return (discovered + fallbackInvidiousBases).distinct()
      }
    }
    return fallbackInvidiousBases
  }

  private fun resolveRelativeUrl(base: String, url: String): String? {
    val trimmed = url.trim()
    return when {
      trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
      trimmed.startsWith("//") -> "https:$trimmed"
      trimmed.startsWith("/") -> "${base.trimEnd('/')}$trimmed"
      else -> null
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
              if (profile.supportsCookieAuth && vd.isNotBlank()) put("visitorData", vd)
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
    useCookieAuth: Boolean = false
  ): PostResult {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 9_000
        readTimeout = 11_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("X-YouTube-Client-Name", clientHeaderId)
        setRequestProperty("X-YouTube-Client-Version", clientVersion)
        val vd = cachedVisitorData
        if (useCookieAuth && vd.isNotBlank()) {
          setRequestProperty("X-Goog-Visitor-Id", vd)
        }
        val apiKey = cachedApiKey
        if (useCookieAuth && apiKey.isNotBlank()) {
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
