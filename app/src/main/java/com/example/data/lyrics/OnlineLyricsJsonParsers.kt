package com.example.data.lyrics

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

object OnlineLyricsJsonParsers {

  fun parseYouLyPlusPayload(jsonText: String): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val type = root.optString("type").trim()
    val lyricsArr = root.optJSONArray("lyrics") ?: return null
    if (lyricsArr.length() == 0) return null

    val singers = mutableListOf<String>()
    for (i in 0 until lyricsArr.length()) {
      val item = lyricsArr.optJSONObject(i) ?: continue
      val singer = item.optJSONObject("element")?.optString("singer")?.trim().orEmpty()
      if (singer.isNotBlank() && !singers.contains(singer)) {
        singers.add(singer)
      }
    }
    val useDuet = singers.size >= 2
    val lines = ArrayList<String>(lyricsArr.length())
    var anyWordSynced = false

    for (i in 0 until lyricsArr.length()) {
      val item = lyricsArr.optJSONObject(i) ?: continue
      val lineStartMs = item.optLong("time", -1L)
      val lineDurMs = item.optLong("duration", 0L).coerceAtLeast(0L)
      if (lineStartMs < 0L) continue

      val singer = item.optJSONObject("element")?.optString("singer")?.trim().orEmpty()
      val duetTag = if (useDuet && singer.isNotBlank()) {
        val idx = singers.indexOf(singer)
        if (idx % 2 == 0) "v1" else "v2"
      } else ""

      val syllabus = item.optJSONArray("syllabus")
      if (syllabus != null && syllabus.length() > 0) {
        val tokens = ArrayList<TimedWordToken>(syllabus.length())
        for (j in 0 until syllabus.length()) {
          val syl = syllabus.optJSONObject(j) ?: continue
          val wStart = syl.optLong("time", -1L)
          val wDur = syl.optLong("duration", 0L).coerceAtLeast(0L)
          val wText = syl.optString("text")
          if (wStart >= 0L && wText.isNotEmpty()) {
            tokens.add(
              TimedWordToken(
                startMs = wStart,
                endMs = wStart + wDur.coerceAtLeast(80L),
                text = wText
              )
            )
          }
        }
        if (tokens.isNotEmpty()) {
          if (tokens.size >= 2 || type.equals("Word", ignoreCase = true) || type.equals("Syllable", ignoreCase = true)) {
            anyWordSynced = true
          }
          val endMs = if (lineDurMs > 0L) lineStartMs + lineDurMs else tokens.last().endMs
          val built = OnlineLyricsParsers.buildEnhancedLrcLine(
            lineStartMs = lineStartMs,
            lineEndMs = endMs,
            words = tokens,
            duetTag = duetTag
          )
          if (built.isNotBlank()) {
            lines.add(built)
            continue
          }
        }
      }

      val lineText = item.optString("text").replace('\n', ' ').trim()
      if (lineText.isNotEmpty()) {
        val duetPrefix = if (duetTag.isNotBlank()) "[$duetTag:]" else ""
        lines.add("${OnlineLyricsParsers.formatLrcTag(lineStartMs, wordTag = false)}$duetPrefix$lineText")
      }
    }

    if (lines.isEmpty()) return null
    val rawLrc = lines.joinToString("\n")
    return ParsedOnlineLyrics(
      rawLrc = rawLrc,
      isSynced = OnlineLyricsParsers.hasSyncedTimestamps(rawLrc),
      isWordSynced = anyWordSynced || OnlineLyricsParsers.hasWordTimestamps(rawLrc)
    )
  }

  fun parseBetterLyricsPayload(rawResponse: String): ParsedOnlineLyrics? {
    val trimmed = rawResponse.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("<")) {
      return OnlineLyricsParsers.ttmlToEnhancedLrc(trimmed)
    }
    val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
    val ttml = json.optString("ttml").takeIf { it.isNotBlank() }
      ?: json.optString("lyrics").takeIf { it.contains("<p", ignoreCase = true) }
    if (!ttml.isNullOrBlank()) {
      return OnlineLyricsParsers.ttmlToEnhancedLrc(ttml)
    }
    val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() }
      ?: json.optString("lrc").takeIf { OnlineLyricsParsers.hasSyncedTimestamps(it) }
    if (!synced.isNullOrBlank()) {
      return ParsedOnlineLyrics(
        rawLrc = synced,
        isSynced = OnlineLyricsParsers.hasSyncedTimestamps(synced),
        isWordSynced = OnlineLyricsParsers.hasWordTimestamps(synced)
      )
    }
    return null
  }

  fun parseLrclibPayload(rawResponse: String, targetDurationSec: Int): ParsedOnlineLyrics? {
    val trimmed = rawResponse.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("[")) {
      val arr = runCatching { JSONArray(trimmed) }.getOrNull() ?: return null
      var bestObj: JSONObject? = null
      var bestScore = Int.MIN_VALUE
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val synced = optJsonString(obj, "syncedLyrics")
        val plain = optJsonString(obj, "plainLyrics")
        if (synced.isEmpty() && plain.isEmpty()) continue
        val dur = obj.optDouble("duration", 0.0).toInt()
        val diff = if (targetDurationSec > 0 && dur > 0) abs(targetDurationSec - dur) else 5
        val score = (if (synced.isNotEmpty()) 10_000 else 0) - diff * 50
        if (score > bestScore) {
          bestScore = score
          bestObj = obj
        }
      }
      return bestObj?.let(::lrclibObjectToLyrics)
    }
    val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
    return lrclibObjectToLyrics(obj)
  }

  private fun optJsonString(obj: JSONObject, key: String): String {
    if (obj.isNull(key)) return ""
    return obj.optString(key, "").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
  }

  private fun lrclibObjectToLyrics(obj: JSONObject): ParsedOnlineLyrics? {
    if (obj.optBoolean("instrumental", false)) return null
    val synced = optJsonString(obj, "syncedLyrics")
    if (synced.isNotEmpty()) {
      return ParsedOnlineLyrics(
        rawLrc = synced,
        isSynced = OnlineLyricsParsers.hasSyncedTimestamps(synced),
        isWordSynced = OnlineLyricsParsers.hasWordTimestamps(synced)
      )
    }
    val plain = optJsonString(obj, "plainLyrics")
    if (plain.isNotEmpty()) {
      return ParsedOnlineLyrics(
        rawLrc = plain,
        isSynced = false,
        isWordSynced = false
      )
    }
    return null
  }

  fun parseSimpMusicPayload(rawResponse: String, targetDurationSec: Int): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(rawResponse) }.getOrNull() ?: return null
    if (root.optBoolean("error", false)) return null

    val candidates = ArrayList<JSONObject>()
    root.optJSONObject("data")?.let { candidates.add(it) }
    root.optJSONArray("data")?.let { arr ->
      for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let { candidates.add(it) }
      }
    }
    if (candidates.isEmpty() && (root.has("syncedLyrics") || root.has("richSyncLyrics") || root.has("plainLyric"))) {
      candidates.add(root)
    }
    if (candidates.isEmpty()) return null

    var bestParsed: ParsedOnlineLyrics? = null
    var bestScore = Int.MIN_VALUE

    for (item in candidates) {
      val dur = item.optInt("durationSeconds", item.optInt("duration", 0))
      val diff = if (targetDurationSec > 0 && dur > 0) abs(targetDurationSec - dur) else 4

      val rich = item.optString("richSyncLyrics").trim()
      val synced = item.optString("syncedLyrics").ifBlank { item.optString("syncedLyric") }.trim()
      val plain = item.optString("plainLyrics").ifBlank { item.optString("plainLyric") }.trim()

      val candidateLyrics = when {
        rich.isNotEmpty() && OnlineLyricsParsers.hasSyncedTimestamps(rich) -> ParsedOnlineLyrics(
          rawLrc = rich,
          isSynced = true,
          isWordSynced = OnlineLyricsParsers.hasWordTimestamps(rich)
        )
        synced.isNotEmpty() && OnlineLyricsParsers.hasSyncedTimestamps(synced) -> ParsedOnlineLyrics(
          rawLrc = synced,
          isSynced = true,
          isWordSynced = OnlineLyricsParsers.hasWordTimestamps(synced)
        )
        plain.isNotEmpty() -> ParsedOnlineLyrics(rawLrc = plain, isSynced = false, isWordSynced = false)
        else -> null
      } ?: continue

      val score = when {
        candidateLyrics.isWordSynced -> 20_000
        candidateLyrics.isSynced -> 10_000
        else -> 100
      } - diff * 40
      if (score > bestScore) {
        bestScore = score
        bestParsed = candidateLyrics
      }
    }
    return bestParsed
  }

  fun parseNetEaseSearchBestSongId(jsonText: String, targetDurationMs: Long): Long? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return null
    if (songs.length() == 0) return null
    var bestId: Long? = null
    var bestDiff = Long.MAX_VALUE
    for (i in 0 until songs.length()) {
      val s = songs.optJSONObject(i) ?: continue
      val id = s.optLong("id", -1L)
      if (id <= 0L) continue
      val durMs = s.optLong("duration", 0L)
      val diff = if (targetDurationMs > 0L && durMs > 0L) abs(targetDurationMs - durMs) else i * 2000L
      if (diff < bestDiff) {
        bestDiff = diff
        bestId = id
      }
    }
    return bestId
  }

  fun parseNetEaseLyricPayload(jsonText: String): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val yrcText = root.optJSONObject("yrc")?.optString("lyric")?.trim().orEmpty()
    if (yrcText.isNotEmpty()) {
      val parsedYrc = OnlineLyricsParsers.yrcToEnhancedLrc(yrcText)
      if (parsedYrc != null) return parsedYrc
    }
    val krcText = root.optJSONObject("klyric")?.optString("lyric")?.trim().orEmpty()
    if (krcText.isNotEmpty() && OnlineLyricsParsers.hasSyncedTimestamps(krcText)) {
      return ParsedOnlineLyrics(
        rawLrc = krcText,
        isSynced = true,
        isWordSynced = OnlineLyricsParsers.hasWordTimestamps(krcText)
      )
    }
    val lrcText = root.optJSONObject("lrc")?.optString("lyric")?.trim().orEmpty()
    if (lrcText.isNotEmpty()) {
      val synced = OnlineLyricsParsers.hasSyncedTimestamps(lrcText)
      return ParsedOnlineLyrics(
        rawLrc = lrcText,
        isSynced = synced,
        isWordSynced = OnlineLyricsParsers.hasWordTimestamps(lrcText)
      )
    }
    return null
  }

  fun parseCaptionJson3(jsonText: String): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val events = root.optJSONArray("events") ?: return null
    if (events.length() == 0) return null

    val builtLines = ArrayList<String>(events.length())
    var anyWordSynced = false

    for (i in 0 until events.length()) {
      val ev = events.optJSONObject(i) ?: continue
      val tStartMs = ev.optLong("tStartMs", -1L)
      val durMs = ev.optLong("dDurationMs", 0L).coerceAtLeast(0L)
      if (tStartMs < 0L) continue
      val segs = ev.optJSONArray("segs") ?: continue
      if (segs.length() == 0) continue

      val lineTextBuilder = StringBuilder()
      val tokens = mutableListOf<TimedWordToken>()
      var hasWordOffsets = false

      for (j in 0 until segs.length()) {
        val seg = segs.optJSONObject(j) ?: continue
        val utf8 = OnlineLyricsParsers.decodeHtmlEntities(seg.optString("utf8"))
          .replace('\n', ' ')
        if (utf8.isEmpty()) continue
        lineTextBuilder.append(utf8)
        val offset = if (seg.has("tOffsetMs")) seg.optLong("tOffsetMs", 0L) else -1L
        if (offset >= 0L) hasWordOffsets = true
        val tokenStart = tStartMs + offset.coerceAtLeast(0L)
        tokens.add(TimedWordToken(startMs = tokenStart, endMs = tokenStart + 220L, text = utf8))
      }

      val cleanText = lineTextBuilder.toString().trim()
      if (cleanText.isEmpty() || cleanText == "[Music]" || cleanText == "[Applause]") continue

      if (hasWordOffsets && tokens.size >= 2) {
        anyWordSynced = true
        val fixedTokens = tokens.mapIndexed { idx, tok ->
          val nextStart = tokens.getOrNull(idx + 1)?.startMs ?: (if (durMs > 0L) tStartMs + durMs else tok.startMs + 280L)
          tok.copy(endMs = maxOf(tok.startMs + 60L, nextStart))
        }
        val built = OnlineLyricsParsers.buildEnhancedLrcLine(
          lineStartMs = tStartMs,
          lineEndMs = if (durMs > 0L) tStartMs + durMs else fixedTokens.last().endMs,
          words = fixedTokens
        )
        if (built.isNotBlank()) builtLines.add(built)
      } else {
        builtLines.add("${OnlineLyricsParsers.formatLrcTag(tStartMs, wordTag = false)}$cleanText")
      }
    }

    if (builtLines.isEmpty()) return null
    val joined = builtLines.joinToString("\n")
    return ParsedOnlineLyrics(
      rawLrc = joined,
      isSynced = true,
      isWordSynced = anyWordSynced
    )
  }

  fun parseLrcRedPayload(raw: String): ParsedOnlineLyrics? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if ((!trimmed.startsWith("{") && !trimmed.startsWith("[")) || OnlineLyricsParsers.hasSyncedTimestamps(trimmed)) {
      return OnlineLyricsParsers.parseGenericLyricsText(trimmed)
    }
    val json = runCatching { JSONObject(trimmed) }.getOrNull()
    if (json != null) {
      val candidates = listOf(
        optJsonString(json, "lrc"),
        optJsonString(json, "syncedLyrics"),
        optJsonString(json, "lyrics"),
        json.optJSONObject("data")?.let { optJsonString(it, "lrc") }.orEmpty(),
        json.optJSONObject("data")?.let { optJsonString(it, "lyrics") }.orEmpty(),
        optJsonString(json, "plainLyrics")
      )
      for (c in candidates) {
        if (c.isNotEmpty()) {
          OnlineLyricsParsers.parseGenericLyricsText(c)?.let { return it }
        }
      }
    }
    val arr = runCatching { JSONArray(trimmed) }.getOrNull()
    if (arr != null && arr.length() > 0) {
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val lrc = optJsonString(obj, "lrc").ifEmpty { optJsonString(obj, "syncedLyrics") }
          .ifEmpty { optJsonString(obj, "lyrics") }
        if (lrc.isNotEmpty()) {
          OnlineLyricsParsers.parseGenericLyricsText(lrc)?.let { return it }
        }
      }
    }
    return null
  }

  fun parseKuGouSearchCandidate(jsonText: String, targetDurationMs: Long): Pair<String, String>? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val candidates = root.optJSONArray("candidates") ?: return null
    if (candidates.length() == 0) return null
    var bestPair: Pair<String, String>? = null
    var bestDiff = Long.MAX_VALUE
    for (i in 0 until candidates.length()) {
      val item = candidates.optJSONObject(i) ?: continue
      val id = optJsonString(item, "id")
      val accessKey = optJsonString(item, "accesskey")
      if (id.isEmpty() || accessKey.isEmpty()) continue
      val durMs = item.optLong("duration", 0L)
      val diff = if (targetDurationMs > 0L && durMs > 0L) abs(targetDurationMs - durMs) else i * 1_500L
      if (diff < bestDiff) {
        bestDiff = diff
        bestPair = id to accessKey
      }
    }
    return bestPair
  }

  fun parseKuGouDownloadPayload(jsonText: String): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val encoded = optJsonString(root, "content")
    if (encoded.isEmpty()) return null
    val decoded = OnlineLyricsParsers.decodeBase64Utf8(encoded) ?: return null
    return OnlineLyricsParsers.parseGenericLyricsText(decoded)
  }

  fun parseQqMusicSearchBestSongMid(jsonText: String): String? {
    val cleaned = unwrapJsonp(jsonText) ?: return null
    val root = runCatching { JSONObject(cleaned) }.getOrNull() ?: return null
    val list = root.optJSONObject("data")?.optJSONObject("song")?.optJSONArray("list") ?: return null
    for (i in 0 until list.length()) {
      val item = list.optJSONObject(i) ?: continue
      val mid = optJsonString(item, "songmid").ifEmpty { optJsonString(item, "mid") }
      if (mid.isNotEmpty()) return mid
    }
    return null
  }

  fun parseQqMusicLyricPayload(rawResponse: String): ParsedOnlineLyrics? {
    val cleaned = unwrapJsonp(rawResponse) ?: return null
    val root = runCatching { JSONObject(cleaned) }.getOrNull() ?: return null
    val rawLyric = optJsonString(root, "lyric")
    if (rawLyric.isEmpty()) return null
    val decodedText = if (OnlineLyricsParsers.hasSyncedTimestamps(rawLyric)) {
      OnlineLyricsParsers.decodeHtmlEntities(rawLyric)
    } else {
      val b64 = OnlineLyricsParsers.decodeBase64Utf8(rawLyric)
      OnlineLyricsParsers.decodeHtmlEntities(b64 ?: rawLyric)
    }
    return OnlineLyricsParsers.parseGenericLyricsText(decodedText)
  }

  fun parseTextylLyricsPayload(jsonText: String): ParsedOnlineLyrics? {
    val trimmed = jsonText.trim()
    if (!trimmed.startsWith("[")) return null
    val arr = runCatching { JSONArray(trimmed) }.getOrNull() ?: return null
    if (arr.length() == 0) return null
    val cues = ArrayList<TimedLyricCue>(arr.length())
    for (i in 0 until arr.length()) {
      val item = arr.optJSONObject(i) ?: continue
      val seconds = item.optDouble("seconds", -1.0)
      val text = OnlineLyricsParsers.decodeHtmlEntities(optJsonString(item, "lyrics")).trim()
      if (seconds >= 0.0 && text.isNotEmpty()) {
        val startMs = (seconds * 1000.0).toLong()
        cues.add(TimedLyricCue(startMs = startMs, endMs = startMs + 2_500L, text = text))
      }
    }
    return OnlineLyricsParsers.timedCuesToLrc(cues, isWordSynced = false)
  }

  fun parseDeezerSearchBestMeta(jsonText: String): CleanTrackQuery? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val data = root.optJSONArray("data") ?: return null
    if (data.length() == 0) return null
    val first = data.optJSONObject(0) ?: return null
    val title = optJsonString(first, "title")
    val artist = first.optJSONObject("artist")?.let { optJsonString(it, "name") }.orEmpty()
    val album = first.optJSONObject("album")?.let { optJsonString(it, "title") }.orEmpty()
    val duration = first.optInt("duration", 0).coerceAtLeast(0)
    if (title.isBlank()) return null
    return CleanTrackQuery(
      title = title,
      artist = artist,
      album = album,
      durationSec = duration
    )
  }

  fun parseLyricsOvhPayload(jsonText: String): ParsedOnlineLyrics? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val raw = optJsonString(root, "lyrics")
    if (raw.isEmpty()) return null
    return OnlineLyricsParsers.parseGenericLyricsText(raw)
  }

  fun parseGeniusSearchUrl(jsonText: String, targetTitle: String, targetArtist: String): String? {
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val sections = root.optJSONObject("response")?.optJSONArray("sections") ?: return null
    val normalizedTargetTitle = targetTitle.lowercase().trim()
    val normalizedTargetArtist = targetArtist.lowercase().trim()
    var bestUrl: String? = null
    var bestScore = Int.MIN_VALUE

    for (s in 0 until sections.length()) {
      val section = sections.optJSONObject(s) ?: continue
      val hits = section.optJSONArray("hits") ?: continue
      for (i in 0 until hits.length()) {
        val hit = hits.optJSONObject(i) ?: continue
        val type = optJsonString(hit, "type")
        if (type.isNotEmpty() && !type.equals("song", ignoreCase = true)) continue
        val result = hit.optJSONObject("result") ?: continue
        val url = optJsonString(result, "url")
        if (!url.startsWith("http")) continue
        val hitTitle = optJsonString(result, "title").lowercase()
        val hitArtist = optJsonString(result, "artist_names").lowercase()
        var score = 0
        if (normalizedTargetTitle.isNotEmpty() && hitTitle.contains(normalizedTargetTitle)) score += 100
        if (normalizedTargetArtist.isNotEmpty() && hitArtist.contains(normalizedTargetArtist)) score += 80
        score -= i * 5
        if (score > bestScore) {
          bestScore = score
          bestUrl = url
        }
      }
    }
    return bestUrl
  }

  private val GENIUS_CONTAINER_REGEX = Regex(
    """<div\b[^>]*data-lyrics-container="true"[^>]*>(.*?)</div>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
  )
  private val GENIUS_BR_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
  private val GENIUS_BLOCK_HEADER_REGEX = Regex("""<div\b[^>]*data-exclude-from-selection="true"[^>]*>.*?</div>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val HTML_TAG_REGEX = Regex("""<[^>]+>""")

  fun extractGeniusLyricsFromHtml(html: String): ParsedOnlineLyrics? {
    if (html.isBlank()) return null
    val chunks = GENIUS_CONTAINER_REGEX.findAll(html).map { m ->
      val body = m.groupValues[1]
        .replace(GENIUS_BLOCK_HEADER_REGEX, "")
        .replace(GENIUS_BR_REGEX, "\n")
        .replace(HTML_TAG_REGEX, "")
      OnlineLyricsParsers.decodeHtmlEntities(body).trim()
    }.filter { it.isNotEmpty() }.toList()
    if (chunks.isEmpty()) return null
    val joined = chunks.joinToString("\n\n")
      .replace(Regex("""\n{3,}"""), "\n\n")
      .trim()
    return OnlineLyricsParsers.parseGenericLyricsText(joined)
  }

  private fun unwrapJsonp(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
    val open = trimmed.indexOf('(')
    val close = trimmed.lastIndexOf(')')
    if (open >= 0 && close > open) {
      return trimmed.substring(open + 1, close).trim()
    }
    return null
  }
}
