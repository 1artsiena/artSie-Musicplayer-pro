package com.example.data.youtube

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
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object InnerTubeClient {

  private const val YTM_ORIGIN = "https://music.youtube.com"
  private const val YT_ORIGIN = "https://www.youtube.com"
  private const val WEB_REMIX_VERSION = "1.20250421.01.00"
  private const val WEB_VERSION = "2.20250421.01.00"
  private const val WEB_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"

  private data class PlayerClientProfile(
    val clientName: String,
    val clientVersion: String,
    val userAgent: String,
    val androidSdkVersion: Int? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceModel: String? = null
  )

  private val playerProfiles = listOf(
    PlayerClientProfile(
      clientName = "ANDROID_VR",
      clientVersion = "1.60.19",
      userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip",
      androidSdkVersion = 32,
      osName = "Android",
      osVersion = "12L",
      deviceModel = "Quest 3"
    ),
    PlayerClientProfile(
      clientName = "IOS",
      clientVersion = "20.03.02",
      userAgent = "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2_1 like Mac OS X;)",
      osName = "iOS",
      osVersion = "18.2.1",
      deviceModel = "iPhone16,2"
    ),
    PlayerClientProfile(
      clientName = "ANDROID_TESTSUITE",
      clientVersion = "1.9",
      userAgent = "com.google.android.youtube/1.9 (Linux; U; Android 11) gzip",
      androidSdkVersion = 30,
      osName = "Android",
      osVersion = "11"
    ),
    PlayerClientProfile(
      clientName = "ANDROID",
      clientVersion = "19.44.38",
      userAgent = "com.google.android.youtube/19.44.38 (Linux; U; Android 14; Pixel 8) gzip",
      androidSdkVersion = 34,
      osName = "Android",
      osVersion = "14",
      deviceModel = "Pixel 8"
    )
  )

  private val streamCache = ConcurrentHashMap<String, YouTubeResolvedAudioStream>()
  private val homeCache = ConcurrentHashMap<YouTubeMoodCategory, YouTubeHomeFeed>()

  fun parseUrl(input: String): YouTubeUrlTarget? = InnerTubeParsers.parseYouTubeUrl(input)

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
      origin = YTM_ORIGIN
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
        origin = YTM_ORIGIN
      )
      var parsed = ytmResponse?.let { InnerTubeParsers.parseWebRemixSearch(it) } ?: YouTubeSearchResults()

      if (parsed.tracks.isEmpty() && parsed.playlists.isEmpty()) {
        val webBody = buildWebContext().apply { put("query", clean) }
        val webResponse = postJson(
          url = "$YT_ORIGIN/youtubei/v1/search?prettyPrint=false",
          body = webBody,
          userAgent = WEB_UA,
          origin = YT_ORIGIN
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
          origin = YTM_ORIGIN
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
        origin = YTM_ORIGIN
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
          origin = YTM_ORIGIN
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
      val profile = playerProfiles.first()
      val body = buildPlayerContext(profile).apply {
        put("videoId", videoId)
        put("racyCheckOk", true)
        put("contentCheckOk", true)
      }
      val json = postJson(
        url = "$YT_ORIGIN/youtubei/v1/player?prettyPrint=false",
        body = body,
        userAgent = profile.userAgent,
        origin = YT_ORIGIN
      ) ?: error("Unable to reach YouTube for video metadata")

      val details = json.optJSONObject("videoDetails")
      val title = details?.optString("title")?.takeIf { it.isNotBlank() } ?: "YouTube Audio"
      val author = details?.optString("author")?.takeIf { it.isNotBlank() } ?: "YouTube"
      val lenSec = details?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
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
        origin = YTM_ORIGIN
      ) ?: error("Unable to fetch YouTube Radio queue")
      InnerTubeParsers.parseNextRadioTracks(resp, seedVideoId)
    }
  }

  fun resolveAudioStreamBlocking(
    videoId: String,
    quality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST
  ): YouTubeResolvedAudioStream? {
    val cacheKey = "${videoId}_${quality.name}"
    val now = System.currentTimeMillis()
    streamCache[cacheKey]?.let { cached ->
      if (cached.expiresAtMs > now + 180_000L) {
        return cached
      }
      streamCache.remove(cacheKey)
    }

    for (profile in playerProfiles) {
      val body = buildPlayerContext(profile).apply {
        put("videoId", videoId)
        put("racyCheckOk", true)
        put("contentCheckOk", true)
      }
      val response = postJson(
        url = "$YT_ORIGIN/youtubei/v1/player?prettyPrint=false",
        body = body,
        userAgent = profile.userAgent,
        origin = YT_ORIGIN
      ) ?: continue

      val status = response.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
      val streamingData = response.optJSONObject("streamingData") ?: continue
      val adaptive = streamingData.optJSONArray("adaptiveFormats")
      val fallbackFormats = streamingData.optJSONArray("formats")
      val lenSec = response.optJSONObject("videoDetails")?.optString("lengthSeconds")?.toLongOrNull() ?: 0L

      val selected = InnerTubeParsers.selectBestAudioFormat(
        formatsArray = adaptive,
        videoId = videoId,
        userAgent = profile.userAgent,
        quality = quality,
        approxDurationMs = lenSec * 1000L
      ) ?: InnerTubeParsers.selectBestAudioFormat(
        formatsArray = fallbackFormats,
        videoId = videoId,
        userAgent = profile.userAgent,
        quality = quality,
        approxDurationMs = lenSec * 1000L
      )

      if (selected != null && (status.isBlank() || status == "OK")) {
        streamCache[cacheKey] = selected
        return selected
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
    homeCache.clear()
  }

  private fun buildWebRemixContext(): JSONObject {
    val loc = Locale.getDefault()
    val hl = loc.language.ifBlank { "en" }
    val gl = loc.country.ifBlank { "US" }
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
    return JSONObject().apply {
      put(
        "context",
        JSONObject().apply {
          put(
            "client",
            JSONObject().apply {
              put("clientName", profile.clientName)
              put("clientVersion", profile.clientVersion)
              put("hl", hl)
              put("gl", gl)
              profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
              profile.osName?.let { put("osName", it) }
              profile.osVersion?.let { put("osVersion", it) }
              profile.deviceModel?.let { put("deviceModel", it) }
            }
          )
        }
      )
    }
  }

  private fun postJson(
    url: String,
    body: JSONObject,
    userAgent: String,
    origin: String
  ): JSONObject? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10_000
        readTimeout = 12_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Origin", origin)
        setRequestProperty("Referer", "$origin/")
      }
      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
        writer.write(body.toString())
        writer.flush()
      }
      val code = conn.responseCode
      if (code !in 200..299) return null
      val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
      if (text.isBlank()) null else JSONObject(text)
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }
}
