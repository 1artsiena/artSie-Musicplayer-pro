package com.example.data.youtube

import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeResolvedAudioStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

internal object OnlineMusicFallbackResolver {

  private const val FALLBACK_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"

  val pipedMirrorBases = listOf(
    "https://api.piped.private.coffee",
    "https://pipedapi.adminforge.de",
    "https://pipedapi.leptons.xyz",
    "https://api.piped.yt",
    "https://pipedapi.nosebs.ru",
    "https://pipedapi.kavin.rocks"
  )

  val fallbackInvidiousBases = listOf(
    "https://yewtu.be",
    "https://inv.nadeko.net",
    "https://invidious.nerdvpn.de",
    "https://invidious.privacydev.net",
    "https://inv.tux.pizza",
    "https://invidious.fdn.fr",
    "https://iv.datura.network"
  )

  @Volatile private var cachedDynamicInvidious: List<String> = emptyList()
  @Volatile private var cachedInvidiousFetchedAtMs: Long = 0L

  fun warmHealthyHostsAsync() {
    runCatching { getHealthyInvidiousHosts() }
  }

  fun getHealthyInvidiousHosts(): List<String> {
    val now = System.currentTimeMillis()
    val cached = cachedDynamicInvidious
    if (cached.isNotEmpty() && now - cachedInvidiousFetchedAtMs < 15 * 60_000L) {
      return (cached + fallbackInvidiousBases).distinct()
    }

    val text = getText("https://api.invidious.io/instances.json?sort_by=health", timeoutMs = 2_400)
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

  fun resolveFromPipedHost(
    base: String,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet(),
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val json = getJson("$base/streams/$videoId", timeoutMs = 2_400) ?: return null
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
      userAgent = FALLBACK_UA,
      quality = quality,
      approxDurationMs = approxDurMs
    )
    for (candidate in candidates.filter { it.url !in excludedUrls }.take(2)) {
      if (probeFn(candidate)) {
        return candidate
      }
    }
    return null
  }

  fun resolveFromInvidiousHost(
    base: String,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet(),
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val json = getJson("$base/api/v1/videos/$videoId?local=true", timeoutMs = 2_400)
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
          if (!mime.lowercase(Locale.US).startsWith("audio/")) continue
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
          userAgent = FALLBACK_UA,
          quality = quality,
          approxDurationMs = approxDurMs
        )
      )
    }

    val proxyFallbackItags = when {
      json == null -> listOf(140)
      quality == YouTubeAudioQuality.OPUS_MAX -> listOf(251, 140)
      else -> listOf(140, 251)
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
          userAgent = FALLBACK_UA,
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

    val maxProbes = if (json == null) 1 else 3
    for (candidate in candidates.distinctBy { it.url }.filter { it.url !in excludedUrls }.take(maxProbes)) {
      if (probeFn(candidate)) {
        return candidate
      }
    }
    return null
  }

  fun resolveViaPublicMirrors(
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet(),
    maxHostsPerType: Int = 3,
    timeoutMs: Long = 3_600L,
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val invidiousHosts = getHealthyInvidiousHosts().take(maxHostsPerType)
    val pipedHosts = pipedMirrorBases.take(maxHostsPerType)
    val tasks = ArrayList<() -> YouTubeResolvedAudioStream?>(invidiousHosts.size + pipedHosts.size)

    for (base in pipedHosts) {
      tasks.add { resolveFromPipedHost(base, videoId, quality, excludedUrls, probeFn) }
    }
    for (base in invidiousHosts) {
      tasks.add { resolveFromInvidiousHost(base, videoId, quality, excludedUrls, probeFn) }
    }
    return raceTasks(tasks, timeoutMs)
  }

  /**
   * Last-mile open music fallback when a specific YouTube videoId is geo-blocked, 403-locked,
   * or LOGIN_REQUIRED: searches open direct music APIs (JioSaavn public search & Audius)
   * matching [title] + [artist] and races for the fastest verified direct audio stream.
   */
  fun resolveOpenSongFallback(
    videoId: String,
    title: String,
    artist: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet(),
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val cleanTitle = cleanTrackSearchTerm(title)
    if (cleanTitle.isBlank()) return null
    val cleanArtist = artist.trim().takeUnless {
      it.equals("YouTube", true) || it.equals("YouTube Music", true) || it.equals("Unknown Artist", true)
    }.orEmpty()
    val query = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")

    val tasks = listOf<() -> YouTubeResolvedAudioStream?>(
      { resolveFromJioSaavn(videoId, query, cleanTitle, quality, excludedUrls, probeFn) },
      { resolveFromAudius(videoId, query, cleanTitle, excludedUrls, probeFn) }
    )
    return raceTasks(tasks, timeoutMs = 4_200L)
  }

  internal fun parseJioSaavnSearchStream(
    json: JSONObject,
    videoId: String,
    expectedTitle: String,
    quality: YouTubeAudioQuality
  ): YouTubeResolvedAudioStream? {
    val results = json.optJSONObject("data")?.optJSONArray("results")
      ?: json.optJSONArray("results")
      ?: return null
    if (results.length() == 0) return null

    var pickedSong: JSONObject? = null
    val targetNorm = normalizeMatchText(expectedTitle)
    for (i in 0 until results.length().coerceAtMost(5)) {
      val item = results.optJSONObject(i) ?: continue
      val itemName = normalizeMatchText(item.optString("name").ifBlank { item.optString("title") })
      if (itemName.isNotBlank() && (itemName.contains(targetNorm) || targetNorm.contains(itemName))) {
        pickedSong = item
        break
      }
    }
    if (pickedSong == null) {
      pickedSong = results.optJSONObject(0) ?: return null
    }

    val downloads = pickedSong.optJSONArray("downloadUrl") ?: return null
    val options = ArrayList<Pair<Int, String>>()
    for (i in 0 until downloads.length()) {
      val entry = downloads.optJSONObject(i) ?: continue
      val url = entry.optString("url").ifBlank { entry.optString("link") }.trim()
      if (!url.startsWith("http")) continue
      val kbps = entry.optString("quality").filter { it.isDigit() }.toIntOrNull() ?: 128
      options.add(kbps to url)
    }
    if (options.isEmpty()) return null

    val chosen = when (quality) {
      YouTubeAudioQuality.DATA_SAVER -> options.filter { it.first <= 96 }.maxByOrNull { it.first }
        ?: options.minByOrNull { it.first }
      else -> options.maxByOrNull { it.first }
    } ?: return null

    val durSec = pickedSong.optString("duration").toLongOrNull() ?: pickedSong.optLong("duration", 0L)
    return YouTubeResolvedAudioStream(
      videoId = videoId,
      url = chosen.second,
      userAgent = FALLBACK_UA,
      mimeType = "audio/mp4",
      bitrateBps = chosen.first * 1000,
      codecLabel = "AAC",
      fileExtension = "m4a",
      contentLength = -1L,
      approxDurationMs = (durSec.coerceAtLeast(0L)) * 1000L,
      expiresAtMs = System.currentTimeMillis() + 2L * 3600L * 1000L
    )
  }

  internal fun parseAudiusSearchStream(
    json: JSONObject,
    videoId: String,
    expectedTitle: String
  ): YouTubeResolvedAudioStream? {
    val data = json.optJSONArray("data") ?: return null
    if (data.length() == 0) return null

    var picked: JSONObject? = null
    val targetNorm = normalizeMatchText(expectedTitle)
    for (i in 0 until data.length().coerceAtMost(6)) {
      val item = data.optJSONObject(i) ?: continue
      if (!item.optBoolean("is_streamable", true)) continue
      val titleNorm = normalizeMatchText(item.optString("title"))
      if (titleNorm.isNotBlank() && (titleNorm.contains(targetNorm) || targetNorm.contains(titleNorm))) {
        picked = item
        break
      }
    }
    if (picked == null) return null

    val trackId = picked.optString("id").trim()
    val directStream = picked.optJSONObject("stream")?.optString("url")?.trim().orEmpty()
    val streamUrl = when {
      directStream.startsWith("http") -> directStream
      trackId.isNotBlank() -> "https://api.audius.co/v1/tracks/$trackId/stream?app_name=artSieMusicPro"
      else -> return null
    }
    val durSec = picked.optLong("duration", 0L).coerceAtLeast(0L)
    return YouTubeResolvedAudioStream(
      videoId = videoId,
      url = streamUrl,
      userAgent = FALLBACK_UA,
      mimeType = "audio/mpeg",
      bitrateBps = 320_000,
      codecLabel = "MP3",
      fileExtension = "mp3",
      contentLength = -1L,
      approxDurationMs = durSec * 1000L,
      expiresAtMs = System.currentTimeMillis() + 2L * 3600L * 1000L
    )
  }

  private fun resolveFromJioSaavn(
    videoId: String,
    query: String,
    expectedTitle: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String>,
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val hosts = listOf(
      "https://saavn.dev/api/search/songs?query=$encoded&limit=5",
      "https://saavn.sumit.co/api/search/songs?query=$encoded&limit=5",
      "https://jiosaavn-api-privatecvc2.vercel.app/search/songs?query=$encoded&limit=5"
    )
    for (url in hosts) {
      val json = getJson(url, timeoutMs = 2_800) ?: continue
      val candidate = parseJioSaavnSearchStream(json, videoId, expectedTitle, quality) ?: continue
      if (candidate.url !in excludedUrls && probeFn(candidate)) {
        return candidate
      }
    }
    return null
  }

  private fun resolveFromAudius(
    videoId: String,
    query: String,
    expectedTitle: String,
    excludedUrls: Set<String>,
    probeFn: (YouTubeResolvedAudioStream) -> Boolean
  ): YouTubeResolvedAudioStream? {
    val encoded = URLEncoder.encode(query, "UTF-8")
    val json = getJson(
      "https://api.audius.co/v1/tracks/search?query=$encoded&app_name=artSieMusicPro",
      timeoutMs = 2_500
    ) ?: return null
    val candidate = parseAudiusSearchStream(json, videoId, expectedTitle) ?: return null
    if (candidate.url !in excludedUrls && probeFn(candidate)) {
      return candidate
    }
    return null
  }

  internal fun cleanTrackSearchTerm(rawTitle: String): String {
    return rawTitle
      .replace(Regex("\\((official|music video|lyric video|lyrics|audio|hd|4k|visualizer)[^)]*\\)", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\[(official|music video|lyric video|lyrics|audio|hd|4k|visualizer)[^]]*]", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  private fun normalizeMatchText(raw: String): String =
    raw.lowercase(Locale.US).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

  private fun <T> raceTasks(
    tasks: List<() -> T?>,
    timeoutMs: Long
  ): T? {
    if (tasks.isEmpty()) return null
    val pool = Executors.newFixedThreadPool(tasks.size.coerceAtMost(6))
    val winner = AtomicReference<T?>(null)
    val latch = CountDownLatch(tasks.size)
    try {
      for (task in tasks) {
        pool.execute {
          try {
            if (winner.get() == null) {
              val res = runCatching { task() }.getOrNull()
              if (res != null) {
                winner.compareAndSet(null, res)
              }
            }
          } finally {
            latch.countDown()
          }
        }
      }
      val deadlineMs = System.currentTimeMillis() + timeoutMs
      while (winner.get() == null && latch.count > 0 && System.currentTimeMillis() < deadlineMs) {
        latch.await(90L, TimeUnit.MILLISECONDS)
      }
    } finally {
      pool.shutdownNow()
    }
    return winner.get()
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

  private fun getJson(url: String, timeoutMs: Int = 2_400): JSONObject? {
    val text = getText(url, timeoutMs = timeoutMs) ?: return null
    return runCatching { JSONObject(text) }.getOrNull()
  }

  private fun getText(url: String, timeoutMs: Int = 2_400): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = timeoutMs
        readTimeout = timeoutMs + 500
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", FALLBACK_UA)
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
