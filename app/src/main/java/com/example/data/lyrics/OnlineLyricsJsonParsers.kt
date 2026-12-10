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
}
