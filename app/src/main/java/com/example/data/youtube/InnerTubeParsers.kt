package com.example.data.youtube

import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeHomeFeed
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubePlaylistItem
import com.example.model.YouTubeResolvedAudioStream
import com.example.model.YouTubeSearchResults
import com.example.model.YouTubeTrackItem
import com.example.model.YouTubeUrlTarget
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

internal object InnerTubeParsers {

  fun parseYouTubeUrl(rawInput: String): YouTubeUrlTarget? {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank() || trimmed.contains(' ')) return null
    val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
      trimmed
    } else if (
      trimmed.contains("youtube.com", true) ||
      trimmed.contains("youtu.be", true)
    ) {
      "https://$trimmed"
    } else {
      return null
    }

    val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    if (!host.contains("youtube.com") && !host.contains("youtu.be")) return null

    val queryParams = parseQueryParams(uri.rawQuery.orEmpty())
    val pathSegments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }

    val listId = queryParams["list"]?.takeIf { it.isNotBlank() }
    val videoIdFromQuery = queryParams["v"]?.takeIf { isValidVideoId(it) }
    val videoIdFromPath = when {
      host.contains("youtu.be") -> pathSegments.firstOrNull()?.takeIf { isValidVideoId(it) }
      pathSegments.size >= 2 && (pathSegments[0] == "shorts" || pathSegments[0] == "embed" || pathSegments[0] == "live") ->
        pathSegments[1].takeIf { isValidVideoId(it) }
      else -> null
    }
    val videoId = videoIdFromQuery ?: videoIdFromPath

    return when {
      pathSegments.firstOrNull() == "playlist" && listId != null -> YouTubeUrlTarget.Playlist(listId)
      videoId != null -> YouTubeUrlTarget.Video(videoId, listId)
      listId != null -> YouTubeUrlTarget.Playlist(listId)
      else -> null
    }
  }

  private fun isValidVideoId(id: String): Boolean =
    id.length in 8..16 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

  private fun parseQueryParams(rawQuery: String): Map<String, String> {
    if (rawQuery.isBlank()) return emptyMap()
    val result = LinkedHashMap<String, String>()
    for (pair in rawQuery.split('&')) {
      val idx = pair.indexOf('=')
      if (idx > 0) {
        val k = pair.substring(0, idx)
        val v = pair.substring(idx + 1)
        result[k] = v
      }
    }
    return result
  }

  fun parseDurationMs(text: String): Long {
    val clean = text.trim()
    if (clean.isEmpty()) return 0L
    val parts = clean.split(':').mapNotNull { it.trim().toLongOrNull() }
    if (parts.isEmpty()) return 0L
    return when (parts.size) {
      2 -> (parts[0] * 60L + parts[1]) * 1000L
      3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
      else -> 0L
    }
  }

  fun selectBestAudioFormat(
    formatsArray: JSONArray?,
    videoId: String,
    userAgent: String,
    quality: YouTubeAudioQuality,
    approxDurationMs: Long = 0L,
    allowMuxedFallback: Boolean = false
  ): YouTubeResolvedAudioStream? = selectAudioCandidates(
    formatsArray = formatsArray,
    videoId = videoId,
    userAgent = userAgent,
    quality = quality,
    approxDurationMs = approxDurationMs,
    allowMuxedFallback = allowMuxedFallback
  ).firstOrNull()

  fun selectAudioCandidates(
    formatsArray: JSONArray?,
    videoId: String,
    userAgent: String,
    quality: YouTubeAudioQuality,
    approxDurationMs: Long = 0L,
    allowMuxedFallback: Boolean = false
  ): List<YouTubeResolvedAudioStream> {
    if (formatsArray == null || formatsArray.length() == 0) return emptyList()

    data class Candidate(
      val url: String,
      val mimeType: String,
      val bitrateBps: Int,
      val isMp4: Boolean,
      val isOpus: Boolean,
      val isMuxedVideo: Boolean,
      val contentLength: Long,
      val durationMs: Long
    )

    val candidates = ArrayList<Candidate>()
    for (i in 0 until formatsArray.length()) {
      val obj = formatsArray.optJSONObject(i) ?: continue
      val url = obj.optString("url").takeIf { it.startsWith("http") } ?: continue
      val mime = obj.optString("mimeType").lowercase()
      val isPureAudio = mime.startsWith("audio/")
      val isMuxedMp4 = allowMuxedFallback &&
        mime.startsWith("video/mp4") &&
        (mime.contains("mp4a") || obj.has("audioQuality") || obj.has("audioSampleRate") || obj.optInt("itag", 0) in setOf(18, 22))
      if (!isPureAudio && !isMuxedMp4) continue

      val bitrate = obj.optInt("bitrate", obj.optInt("averageBitrate", 0))
      val contentLen = obj.optString("contentLength").toLongOrNull() ?: obj.optLong("contentLength", -1L)
      val approxDur = obj.optString("approxDurationMs").toLongOrNull() ?: approxDurationMs
      candidates.add(
        Candidate(
          url = url,
          mimeType = mime,
          bitrateBps = bitrate,
          isMp4 = mime.contains("mp4") || mime.contains("mp4a"),
          isOpus = mime.contains("opus") || mime.contains("webm"),
          isMuxedVideo = !isPureAudio,
          contentLength = contentLen,
          durationMs = approxDur
        )
      )
    }

    if (candidates.isEmpty()) return emptyList()

    val preferredFirst = when (quality) {
      YouTubeAudioQuality.DATA_SAVER -> {
        val reasonable = candidates.filter { !it.isMuxedVideo && it.bitrateBps in 32_000..84_000 }
        (reasonable.firstOrNull { it.isMp4 } ?: reasonable.maxByOrNull { it.bitrateBps })
          ?: candidates.filter { !it.isMuxedVideo }
            .minByOrNull { it.bitrateBps.takeIf { b -> b > 0 } ?: Int.MAX_VALUE }
          ?: candidates.minByOrNull { it.bitrateBps.takeIf { b -> b > 0 } ?: Int.MAX_VALUE }
      }
      YouTubeAudioQuality.M4A_HIGH -> {
        candidates.filter { !it.isMuxedVideo && it.isMp4 }.maxByOrNull { it.bitrateBps }
          ?: candidates.filter { !it.isMuxedVideo }.maxByOrNull { it.bitrateBps }
          ?: candidates.maxByOrNull { it.bitrateBps }
      }
      YouTubeAudioQuality.OPUS_MAX -> {
        candidates.filter { !it.isMuxedVideo && it.isOpus }.maxByOrNull { it.bitrateBps }
          ?: candidates.filter { !it.isMuxedVideo }.maxByOrNull { it.bitrateBps }
          ?: candidates.maxByOrNull { it.bitrateBps }
      }
      YouTubeAudioQuality.AUTO_BEST -> {
        val pureAudio = candidates.filter { !it.isMuxedVideo }
        val bestMp4 = pureAudio.filter { it.isMp4 }.maxByOrNull { it.bitrateBps }
        val bestOpus = pureAudio.filter { it.isOpus }.maxByOrNull { it.bitrateBps }
        when {
          bestMp4 != null && bestOpus != null -> {
            if (bestMp4.bitrateBps >= 110_000 || bestMp4.bitrateBps >= (bestOpus.bitrateBps * 0.78)) {
              bestMp4
            } else {
              bestOpus
            }
          }
          else -> bestMp4 ?: bestOpus ?: pureAudio.maxByOrNull { it.bitrateBps } ?: candidates.maxByOrNull { it.bitrateBps }
        }
      }
    }

    val ordered = ArrayList<Candidate>(candidates.size)
    if (preferredFirst != null) {
      ordered.add(preferredFirst)
    }
    candidates
      .filter { it !== preferredFirst }
      .sortedWith(compareBy<Candidate> { it.isMuxedVideo }.thenByDescending { it.bitrateBps })
      .forEach { ordered.add(it) }

    return ordered.map { chosen ->
      val expiresAtMs = extractExpireTimestampMs(chosen.url)
      val ext = when {
        chosen.isMuxedVideo -> "mp4"
        chosen.isMp4 -> "m4a"
        else -> "webm"
      }
      val codecLabel = when {
        chosen.isMuxedVideo -> "MP4"
        chosen.isMp4 -> "M4A"
        chosen.isOpus -> "OPUS"
        else -> "AUDIO"
      }

      YouTubeResolvedAudioStream(
        videoId = videoId,
        url = chosen.url,
        userAgent = userAgent,
        mimeType = chosen.mimeType.substringBefore(';'),
        bitrateBps = chosen.bitrateBps,
        codecLabel = codecLabel,
        fileExtension = ext,
        contentLength = chosen.contentLength,
        approxDurationMs = chosen.durationMs,
        expiresAtMs = expiresAtMs
      )
    }
  }

  private fun extractExpireTimestampMs(url: String): Long {
    val fallback = System.currentTimeMillis() + 5L * 3600L * 1000L
    val query = runCatching { URI(url).rawQuery }.getOrNull() ?: return fallback
    val expireSec = parseQueryParams(query)["expire"]?.toLongOrNull() ?: return fallback
    return if (expireSec > 1_000_000_000L) expireSec * 1000L else fallback
  }

  fun parseSearchSuggestions(root: JSONObject): List<String> {
    val out = LinkedHashSet<String>()
    val contents = root.optJSONArray("contents") ?: return emptyList()
    for (i in 0 until contents.length()) {
      val section = contents.optJSONObject(i)
        ?.optJSONObject("searchSuggestionsSectionRenderer")
        ?.optJSONArray("contents") ?: continue
      for (j in 0 until section.length()) {
        val renderer = section.optJSONObject(j)?.optJSONObject("searchSuggestionRenderer") ?: continue
        val text = readRunsText(renderer.optJSONObject("suggestion"))
          .ifBlank { renderer.optJSONObject("navigationEndpoint")?.optJSONObject("searchEndpoint")?.optString("query").orEmpty() }
          .trim()
        if (text.isNotEmpty()) out.add(text)
      }
    }
    return out.toList()
  }

  fun parseWebRemixSearch(root: JSONObject): YouTubeSearchResults {
    val tracks = LinkedHashMap<String, YouTubeTrackItem>()
    val playlists = LinkedHashMap<String, YouTubePlaylistItem>()
    var continuation: String? = null

    collectFromAnyJson(root, tracks, playlists) { token ->
      if (continuation == null) continuation = token
    }

    return YouTubeSearchResults(
      tracks = tracks.values.toList(),
      playlists = playlists.values.toList(),
      continuationToken = continuation
    )
  }

  fun parseHomeBrowseFeed(root: JSONObject): YouTubeHomeFeed {
    val tracks = LinkedHashMap<String, YouTubeTrackItem>()
    val playlists = LinkedHashMap<String, YouTubePlaylistItem>()
    collectFromAnyJson(root, tracks, playlists) {}
    return YouTubeHomeFeed(
      tracks = tracks.values.toList(),
      playlists = playlists.values.toList()
    )
  }

  fun parsePlaylistDetail(root: JSONObject, playlistId: String): YouTubePlaylistDetail {
    val tracks = LinkedHashMap<String, YouTubeTrackItem>()
    val dummyPlaylists = LinkedHashMap<String, YouTubePlaylistItem>()
    collectFromAnyJson(root, tracks, dummyPlaylists) {}

    var title = ""
    var subtitle = ""
    var thumb = ""

    val header = root.optJSONObject("header")
    val responsiveHeader = header?.optJSONObject("musicResponsiveHeaderRenderer")
    val detailHeader = header?.optJSONObject("musicDetailHeaderRenderer")
    val twoColHeader = root.optJSONObject("contents")
      ?.optJSONObject("twoColumnBrowseResultsRenderer")
      ?.optJSONArray("tabs")
      ?.optJSONObject(0)
      ?.optJSONObject("tabRenderer")
      ?.optJSONObject("content")
      ?.optJSONObject("sectionListRenderer")
      ?.optJSONArray("contents")
      ?.optJSONObject(0)
      ?.optJSONObject("musicResponsiveHeaderRenderer")

    val headerObj = responsiveHeader ?: twoColHeader ?: detailHeader
    if (headerObj != null) {
      title = readRunsText(headerObj.optJSONObject("title")).trim()
      subtitle = readRunsText(headerObj.optJSONObject("subtitle")).trim()
      thumb = pickBestThumbnail(
        headerObj.optJSONObject("thumbnail")
          ?.optJSONObject("musicThumbnailRenderer")
          ?.optJSONObject("thumbnail")
          ?: headerObj.optJSONObject("thumbnail")
      )
    }

    if (title.isBlank()) {
      title = root.optJSONObject("microformat")
        ?.optJSONObject("microformatDataRenderer")
        ?.optString("title")
        ?.trim()
        .orEmpty()
        .ifBlank { "YouTube Playlist" }
    }
    if (thumb.isBlank()) {
      thumb = tracks.values.firstOrNull()?.thumbnailUrl.orEmpty()
    }

    return YouTubePlaylistDetail(
      playlistId = playlistId,
      title = title,
      subtitle = subtitle,
      thumbnailUrl = thumb,
      tracks = tracks.values.toList()
    )
  }

  fun parseNextRadioTracks(root: JSONObject, seedVideoId: String?): List<YouTubeTrackItem> {
    val tracks = LinkedHashMap<String, YouTubeTrackItem>()
    val dummyPlaylists = LinkedHashMap<String, YouTubePlaylistItem>()
    collectFromAnyJson(root, tracks, dummyPlaylists) {}
    if (!seedVideoId.isNullOrBlank()) {
      tracks.remove(seedVideoId)
    }
    return tracks.values.toList()
  }

  private fun collectFromAnyJson(
    node: Any?,
    tracksOut: MutableMap<String, YouTubeTrackItem>,
    playlistsOut: MutableMap<String, YouTubePlaylistItem>,
    onContinuation: (String) -> Unit
  ) {
    when (node) {
      is JSONObject -> {
        node.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
          parseMusicResponsiveListItem(item, tracksOut, playlistsOut)
        }
        node.optJSONObject("musicTwoRowItemRenderer")?.let { item ->
          parseMusicTwoRowItem(item, tracksOut, playlistsOut)
        }
        node.optJSONObject("playlistPanelVideoRenderer")?.let { item ->
          parsePlaylistPanelVideo(item)?.let { t -> tracksOut.putIfAbsent(t.videoId, t) }
        }
        node.optJSONObject("videoRenderer")?.let { item ->
          parseStandardVideoRenderer(item)?.let { t -> tracksOut.putIfAbsent(t.videoId, t) }
        }
        node.optJSONObject("playlistRenderer")?.let { item ->
          parseStandardPlaylistRenderer(item)?.let { p -> playlistsOut.putIfAbsent(p.playlistId, p) }
        }
        node.optJSONObject("musicCardShelfRenderer")?.let { card ->
          parseMusicCardShelf(card, tracksOut, playlistsOut)
        }
        node.optJSONObject("nextContinuationData")?.optString("continuation")
          ?.takeIf { it.isNotBlank() }
          ?.let(onContinuation)

        val keys = node.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          if (k == "musicResponsiveListItemRenderer" ||
            k == "musicTwoRowItemRenderer" ||
            k == "playlistPanelVideoRenderer" ||
            k == "videoRenderer" ||
            k == "playlistRenderer" ||
            k == "musicCardShelfRenderer"
          ) {
            continue
          }
          collectFromAnyJson(node.opt(k), tracksOut, playlistsOut, onContinuation)
        }
      }
      is JSONArray -> {
        for (i in 0 until node.length()) {
          collectFromAnyJson(node.opt(i), tracksOut, playlistsOut, onContinuation)
        }
      }
    }
  }

  private fun parseMusicResponsiveListItem(
    item: JSONObject,
    tracksOut: MutableMap<String, YouTubeTrackItem>,
    playlistsOut: MutableMap<String, YouTubePlaylistItem>
  ) {
    val flexColumns = item.optJSONArray("flexColumns") ?: return
    val col0Text = readFlexColumnText(flexColumns.optJSONObject(0))
    val col1Text = readFlexColumnText(flexColumns.optJSONObject(1))
    val col2Text = readFlexColumnText(flexColumns.optJSONObject(2))

    val thumb = pickBestThumbnail(
      item.optJSONObject("thumbnail")
        ?.optJSONObject("musicThumbnailRenderer")
        ?.optJSONObject("thumbnail")
    )

    val overlayVideoId = item.optJSONObject("overlay")
      ?.optJSONObject("musicItemThumbnailOverlayRenderer")
      ?.optJSONObject("content")
      ?.optJSONObject("musicPlayButtonRenderer")
      ?.optJSONObject("playNavigationEndpoint")
      ?.optJSONObject("watchEndpoint")
      ?.optString("videoId")
      .orEmpty()

    val playlistData = item.optJSONObject("playlistItemData")
    val dataVideoId = playlistData?.optString("videoId").orEmpty()

    val navEndpoint = item.optJSONObject("navigationEndpoint")
    val watchEndpoint = navEndpoint?.optJSONObject("watchEndpoint")
    val browseEndpoint = navEndpoint?.optJSONObject("browseEndpoint")

    val videoId = overlayVideoId
      .ifBlank { dataVideoId }
      .ifBlank { watchEndpoint?.optString("videoId").orEmpty() }

    if (videoId.isNotBlank()) {
      val (artist, album, durText) = splitMusicSubtitle(col1Text, col2Text)
      val resolvedThumb = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
      tracksOut.putIfAbsent(
        videoId,
        YouTubeTrackItem(
          videoId = videoId,
          title = col0Text.ifBlank { "Untitled Track" },
          artist = artist.ifBlank { "YouTube Music" },
          album = album.ifBlank { "YouTube Music" },
          durationText = durText,
          durationMs = parseDurationMs(durText),
          thumbnailUrl = resolvedThumb,
          watchPlaylistId = watchEndpoint?.optString("playlistId")?.takeIf { it.isNotBlank() }
        )
      )
      return
    }

    val browseId = browseEndpoint?.optString("browseId").orEmpty()
    if (browseId.startsWith("VL") || browseId.startsWith("MPREb_")) {
      val playlistId = browseId.removePrefix("VL")
      if (col0Text.isNotBlank()) {
        playlistsOut.putIfAbsent(
          playlistId,
          YouTubePlaylistItem(
            browseId = browseId,
            playlistId = playlistId,
            title = col0Text,
            subtitle = col1Text,
            thumbnailUrl = thumb
          )
        )
      }
    }
  }

  private fun parseMusicTwoRowItem(
    item: JSONObject,
    tracksOut: MutableMap<String, YouTubeTrackItem>,
    playlistsOut: MutableMap<String, YouTubePlaylistItem>
  ) {
    val title = readRunsText(item.optJSONObject("title")).trim()
    val subtitle = readRunsText(item.optJSONObject("subtitle")).trim()
    if (title.isBlank()) return

    val thumb = pickBestThumbnail(
      item.optJSONObject("thumbnailRenderer")
        ?.optJSONObject("musicThumbnailRenderer")
        ?.optJSONObject("thumbnail")
    )

    val nav = item.optJSONObject("navigationEndpoint")
    val watch = nav?.optJSONObject("watchEndpoint")
    val videoId = watch?.optString("videoId").orEmpty()
    if (videoId.isNotBlank()) {
      val (artist, album, durText) = splitMusicSubtitle(subtitle, "")
      tracksOut.putIfAbsent(
        videoId,
        YouTubeTrackItem(
          videoId = videoId,
          title = title,
          artist = artist.ifBlank { subtitle.ifBlank { "YouTube Music" } },
          album = album.ifBlank { "YouTube Music" },
          durationText = durText,
          durationMs = parseDurationMs(durText),
          thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
          watchPlaylistId = watch?.optString("playlistId")?.takeIf { it.isNotBlank() }
        )
      )
      return
    }

    val browseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
    val overlayPlaylistId = item.optJSONObject("thumbnailOverlay")
      ?.optJSONObject("musicItemThumbnailOverlayRenderer")
      ?.optJSONObject("content")
      ?.optJSONObject("musicPlayButtonRenderer")
      ?.optJSONObject("playNavigationEndpoint")
      ?.optJSONObject("watchPlaylistEndpoint")
      ?.optString("playlistId")
      .orEmpty()

    val playlistId = overlayPlaylistId.ifBlank {
      if (browseId.startsWith("VL")) browseId.removePrefix("VL") else ""
    }
    if (playlistId.isNotBlank() || browseId.startsWith("VL") || browseId.startsWith("MPREb_")) {
      val resolvedBrowse = browseId.ifBlank { "VL$playlistId" }
      val resolvedList = playlistId.ifBlank { resolvedBrowse.removePrefix("VL") }
      playlistsOut.putIfAbsent(
        resolvedList,
        YouTubePlaylistItem(
          browseId = resolvedBrowse,
          playlistId = resolvedList,
          title = title,
          subtitle = subtitle,
          thumbnailUrl = thumb
        )
      )
    }
  }

  private fun parseMusicCardShelf(
    card: JSONObject,
    tracksOut: MutableMap<String, YouTubeTrackItem>,
    playlistsOut: MutableMap<String, YouTubePlaylistItem>
  ) {
    val title = readRunsText(card.optJSONObject("title")).trim()
    val subtitle = readRunsText(card.optJSONObject("subtitle")).trim()
    val thumb = pickBestThumbnail(
      card.optJSONObject("thumbnail")
        ?.optJSONObject("musicThumbnailRenderer")
        ?.optJSONObject("thumbnail")
    )
    val playWatch = card.optJSONObject("onTap")?.optJSONObject("watchEndpoint")
    val videoId = playWatch?.optString("videoId").orEmpty()
    if (videoId.isNotBlank() && title.isNotBlank()) {
      val (artist, album, dur) = splitMusicSubtitle(subtitle, "")
      tracksOut.putIfAbsent(
        videoId,
        YouTubeTrackItem(
          videoId = videoId,
          title = title,
          artist = artist.ifBlank { "YouTube Music" },
          album = album.ifBlank { "YouTube Music" },
          durationText = dur,
          durationMs = parseDurationMs(dur),
          thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
          watchPlaylistId = playWatch?.optString("playlistId")?.takeIf { it.isNotBlank() }
        )
      )
    }
    val contents = card.optJSONArray("contents")
    if (contents != null) {
      collectFromAnyJson(contents, tracksOut, playlistsOut) {}
    }
  }

  private fun parsePlaylistPanelVideo(item: JSONObject): YouTubeTrackItem? {
    val videoId = item.optString("videoId").takeIf { it.isNotBlank() } ?: return null
    val title = readRunsText(item.optJSONObject("title")).trim().ifBlank { return null }
    val byline = readRunsText(item.optJSONObject("longBylineText")).ifBlank {
      readRunsText(item.optJSONObject("shortBylineText"))
    }
    val durText = readRunsText(item.optJSONObject("lengthText")).trim()
    val thumb = pickBestThumbnail(item.optJSONObject("thumbnail"))
      .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
    val (artist, album, parsedDur) = splitMusicSubtitle(byline, durText)
    return YouTubeTrackItem(
      videoId = videoId,
      title = title,
      artist = artist.ifBlank { "YouTube Music" },
      album = album.ifBlank { "YouTube Music" },
      durationText = parsedDur.ifBlank { durText },
      durationMs = parseDurationMs(parsedDur.ifBlank { durText }),
      thumbnailUrl = thumb
    )
  }

  private fun parseStandardVideoRenderer(item: JSONObject): YouTubeTrackItem? {
    val videoId = item.optString("videoId").takeIf { it.isNotBlank() } ?: return null
    val title = readRunsText(item.optJSONObject("title")).trim().ifBlank { return null }
    val channel = readRunsText(item.optJSONObject("ownerText"))
      .ifBlank { readRunsText(item.optJSONObject("longBylineText")) }
      .trim()
      .ifBlank { "YouTube" }
    val durText = readRunsText(item.optJSONObject("lengthText")).trim()
    val thumb = pickBestThumbnail(item.optJSONObject("thumbnail"))
      .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
    return YouTubeTrackItem(
      videoId = videoId,
      title = title,
      artist = channel,
      album = "YouTube",
      durationText = durText,
      durationMs = parseDurationMs(durText),
      thumbnailUrl = thumb
    )
  }

  private fun parseStandardPlaylistRenderer(item: JSONObject): YouTubePlaylistItem? {
    val playlistId = item.optString("playlistId").takeIf { it.isNotBlank() } ?: return null
    val title = readRunsText(item.optJSONObject("title")).trim().ifBlank { return null }
    val owner = readRunsText(item.optJSONObject("shortBylineText")).trim()
    val count = item.optString("videoCount").takeIf { it.isNotBlank() }?.let { "$it tracks" }.orEmpty()
    val subtitle = listOf(owner, count).filter { it.isNotBlank() }.joinToString(" • ")
    val thumb = pickBestThumbnail(
      item.optJSONArray("thumbnails")?.optJSONObject(0) ?: item.optJSONObject("thumbnail")
    )
    return YouTubePlaylistItem(
      browseId = "VL$playlistId",
      playlistId = playlistId,
      title = title,
      subtitle = subtitle,
      thumbnailUrl = thumb
    )
  }

  private fun splitMusicSubtitle(col1: String, col2: String): Triple<String, String, String> {
    val combined = listOf(col1, col2).filter { it.isNotBlank() }.joinToString(" • ")
    val tokens = combined.split("•")
      .map { it.trim() }
      .filter { it.isNotEmpty() }

    val durationRegex = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")
    val typeNoise = setOf("song", "video", "single", "ep", "album", "playlist", "podcast")

    var duration = ""
    val cleanParts = ArrayList<String>()
    for (token in tokens) {
      val lower = token.lowercase()
      when {
        durationRegex.matches(token) -> duration = token
        lower in typeNoise -> Unit
        lower.endsWith("plays") || lower.endsWith("views") -> Unit
        else -> cleanParts.add(token)
      }
    }
    val artist = cleanParts.getOrNull(0).orEmpty()
    val album = cleanParts.getOrNull(1).orEmpty()
    return Triple(artist, album, duration)
  }

  private fun readFlexColumnText(columnObj: JSONObject?): String {
    val textObj = columnObj
      ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
      ?.optJSONObject("text")
    return readRunsText(textObj).trim()
  }

  internal fun readRunsText(obj: JSONObject?): String {
    if (obj == null) return ""
    obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
    val runs = obj.optJSONArray("runs") ?: return ""
    val sb = StringBuilder()
    for (i in 0 until runs.length()) {
      sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
    }
    return sb.toString()
  }

  private fun pickBestThumbnail(thumbObj: JSONObject?): String {
    val arr = thumbObj?.optJSONArray("thumbnails") ?: return ""
    var bestUrl = ""
    var bestWidth = -1
    for (i in 0 until arr.length()) {
      val item = arr.optJSONObject(i) ?: continue
      val url = item.optString("url").takeIf { it.isNotBlank() } ?: continue
      val w = item.optInt("width", 0)
      if (w >= bestWidth) {
        bestWidth = w
        bestUrl = if (url.startsWith("//")) "https:$url" else url
      }
    }
    return bestUrl
  }
}
