package com.example.data.lyrics

import java.util.Locale
import kotlin.math.max

data class CleanTrackQuery(
  val title: String,
  val artist: String,
  val album: String,
  val durationSec: Int
)

data class TimedLyricCue(
  val startMs: Long,
  val endMs: Long,
  val text: String,
  val duetTag: String = ""
)

data class TimedWordToken(
  val startMs: Long,
  val endMs: Long,
  val text: String
)

object OnlineLyricsParsers {

  private val BRACKET_NOISE_REGEX = Regex(
    """\s*[\(\[]\s*(?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video|visualizer|mv|hd|4k)|lyrics?|audio|Explicit|Clean|Remastered(?:\s*\d{4})?|(?:feat|ft|with)\.?\s+[^\)\]]+)\s*[\)\]]""",
    RegexOption.IGNORE_CASE
  )
  private val FEAT_SUFFIX_REGEX = Regex("""\s+(?:feat|ft)\.?\s+.+$""", RegexOption.IGNORE_CASE)
  private val ARTIST_NOISE_REGEX = Regex("""\s*(?:-\s*Topic|VEVO)$""", RegexOption.IGNORE_CASE)
  private val LINE_TIMESTAMP_REGEX = Regex("""\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?]""")
  private val WORD_TIMESTAMP_REGEX = Regex("""<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>""")
  private val TTML_P_REGEX = Regex("""<p\b([^>]*)>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val TTML_SPAN_REGEX = Regex("""<span\b([^>]*)>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val XML_ATTR_REGEX = Regex("""([\w:-]+)\s*=\s*"([^"]*)"""")
  private val XML_TAG_STRIP_REGEX = Regex("""<[^>]+>""")
  private val YRC_WORD_REGEX = Regex("""\((\d+),(\d+),\d+\)([^(\r\n]*)""")
  private val YRC_LINE_HEAD_REGEX = Regex("""^\[(\d+),(\d+)]""")

  fun cleanTrackQuery(
    rawTitle: String,
    rawArtist: String,
    rawAlbum: String = "",
    durationMs: Long = 0L
  ): CleanTrackQuery {
    var title = rawTitle.trim()
      .replace(BRACKET_NOISE_REGEX, " ")
      .replace(FEAT_SUFFIX_REGEX, "")
      .replace(Regex("""\s+"""), " ")
      .trim()
    var artist = rawArtist.trim()
      .replace(ARTIST_NOISE_REGEX, "")
      .replace(Regex("""\s+"""), " ")
      .trim()

    if ((artist.isBlank() || artist.equals("YouTube", ignoreCase = true) || artist.equals("Unknown Artist", ignoreCase = true)) &&
      title.contains(" - ")
    ) {
      val split = title.split(" - ", limit = 2)
      if (split.size == 2 && split[0].trim().isNotEmpty() && split[1].trim().isNotEmpty()) {
        artist = split[0].trim()
        title = split[1].trim()
      }
    } else if (artist.isNotBlank() && title.startsWith("$artist - ", ignoreCase = true)) {
      title = title.substring(artist.length + 3).trim()
    }

    val album = rawAlbum.trim()
      .takeUnless { it.equals("YouTube", ignoreCase = true) || it.equals("Single / Unknown", ignoreCase = true) }
      .orEmpty()

    return CleanTrackQuery(
      title = title.ifBlank { rawTitle.trim() },
      artist = artist,
      album = album,
      durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
    )
  }

  fun formatLrcTag(ms: Long, wordTag: Boolean = false): String {
    val safeMs = max(0L, ms)
    val totalSeconds = safeMs / 1000L
    val mins = (totalSeconds / 60L).coerceAtMost(99L)
    val secs = totalSeconds % 60L
    val millis = safeMs % 1000L
    val core = String.format(Locale.US, "%02d:%02d.%03d", mins, secs, millis)
    return if (wordTag) "<$core>" else "[$core]"
  }

  fun hasSyncedTimestamps(rawLrc: String): Boolean {
    return LINE_TIMESTAMP_REGEX.containsMatchIn(rawLrc)
  }

  fun hasWordTimestamps(rawLrc: String): Boolean {
    return WORD_TIMESTAMP_REGEX.containsMatchIn(rawLrc)
  }

  fun buildEnhancedLrcLine(
    lineStartMs: Long,
    lineEndMs: Long?,
    words: List<TimedWordToken>,
    duetTag: String = ""
  ): String {
    if (words.isEmpty()) return ""
    val sb = StringBuilder()
    sb.append(formatLrcTag(lineStartMs, wordTag = false))
    if (duetTag.isNotBlank()) {
      sb.append("[$duetTag:]")
    }
    for (w in words) {
      if (w.text.isEmpty()) continue
      sb.append(formatLrcTag(w.startMs, wordTag = true))
      sb.append(w.text)
    }
    val tailEnd = lineEndMs ?: words.lastOrNull()?.endMs
    if (tailEnd != null && tailEnd > words.last().startMs) {
      sb.append(formatLrcTag(tailEnd, wordTag = true))
    }
    return sb.toString()
  }

  fun timedCuesToLrc(cues: List<TimedLyricCue>, isWordSynced: Boolean = false): ParsedOnlineLyrics? {
    val lines = cues.mapNotNull { cue ->
      val clean = cue.text.replace('\n', ' ').trim()
      if (clean.isEmpty()) return@mapNotNull null
      val duetPrefix = if (cue.duetTag.isNotBlank()) "[${cue.duetTag}:]" else ""
      "${formatLrcTag(cue.startMs, wordTag = false)}$duetPrefix$clean"
    }
    if (lines.isEmpty()) return null
    val joined = lines.joinToString("\n")
    return ParsedOnlineLyrics(
      rawLrc = joined,
      isSynced = true,
      isWordSynced = isWordSynced
    )
  }

  fun ttmlToEnhancedLrc(ttmlXml: String): ParsedOnlineLyrics? {
    if (ttmlXml.isBlank() || !ttmlXml.contains("<p", ignoreCase = true)) return null
    val pMatches = TTML_P_REGEX.findAll(ttmlXml).toList()
    if (pMatches.isEmpty()) return null

    val agentOrder = mutableListOf<String>()
    val rawLines = mutableListOf<Pair<String?, List<TimedWordToken>>>()
    val lineBounds = mutableListOf<Pair<Long, Long?>>()
    val plainFallbacks = mutableListOf<Triple<Long, Long?, Pair<String?, String>>>()
    var anyWordSynced = false

    for (pMatch in pMatches) {
      val pAttrs = parseXmlAttributes(pMatch.groupValues[1])
      val pBody = pMatch.groupValues[2]
      val beginAttr = pAttrs["begin"]
      val lineStartMs = parseTtmlTimeMs(beginAttr) ?: continue
      val endAttr = pAttrs["end"]
      val durAttr = pAttrs["dur"]
      val lineEndMs = parseTtmlTimeMs(endAttr)
        ?: parseTtmlTimeMs(durAttr)?.let { lineStartMs + it }

      val agent = pAttrs["ttm:agent"]?.trim()?.takeIf { it.isNotEmpty() }
      if (agent != null && !agentOrder.contains(agent)) {
        agentOrder.add(agent)
      }

      val spanMatches = TTML_SPAN_REGEX.findAll(pBody).toList()
      if (spanMatches.isNotEmpty()) {
        val tokens = mutableListOf<TimedWordToken>()
        var cursor = 0
        for (sm in spanMatches) {
          val between = decodeHtmlEntities(pBody.substring(cursor, sm.range.first).replace(XML_TAG_STRIP_REGEX, ""))
          if (between.isNotEmpty() && tokens.isNotEmpty()) {
            val prev = tokens.removeAt(tokens.lastIndex)
            tokens.add(prev.copy(text = prev.text + between))
          }
          val sAttrs = parseXmlAttributes(sm.groupValues[1])
          val role = sAttrs["ttm:role"]
          if (role.equals("x-roman", ignoreCase = true) || role.equals("x-translation", ignoreCase = true)) {
            cursor = sm.range.last + 1
            continue
          }
          val spanText = decodeHtmlEntities(sm.groupValues[2].replace(XML_TAG_STRIP_REGEX, ""))
          val wBegin = parseTtmlTimeMs(sAttrs["begin"])
          val wEnd = parseTtmlTimeMs(sAttrs["end"]) ?: parseTtmlTimeMs(sAttrs["dur"])?.let { (wBegin ?: lineStartMs) + it }
          if (spanText.isNotEmpty()) {
            val start = wBegin ?: tokens.lastOrNull()?.endMs ?: lineStartMs
            val end = wEnd ?: (start + 250L)
            tokens.add(TimedWordToken(startMs = start, endMs = end, text = spanText))
          }
          cursor = sm.range.last + 1
        }
        val tail = decodeHtmlEntities(pBody.substring(cursor).replace(XML_TAG_STRIP_REGEX, ""))
        if (tail.isNotEmpty() && tokens.isNotEmpty()) {
          val prev = tokens.removeAt(tokens.lastIndex)
          tokens.add(prev.copy(text = prev.text + tail))
        }
        if (tokens.isNotEmpty()) {
          if (tokens.size >= 2) anyWordSynced = true
          rawLines.add(agent to tokens)
          lineBounds.add(lineStartMs to lineEndMs)
          continue
        }
      }

      val plainText = decodeHtmlEntities(pBody.replace(XML_TAG_STRIP_REGEX, ""))
        .replace(Regex("""\s+"""), " ")
        .trim()
      if (plainText.isNotEmpty()) {
        plainFallbacks.add(Triple(lineStartMs, lineEndMs, agent to plainText))
        rawLines.add(agent to emptyList())
        lineBounds.add(lineStartMs to lineEndMs)
      }
    }

    val useDuetTags = agentOrder.size >= 2
    val duetMap = if (useDuetTags) {
      agentOrder.mapIndexed { index, id -> id to if (index % 2 == 0) "v1" else "v2" }.toMap()
    } else emptyMap()

    val formattedLines = ArrayList<String>(rawLines.size)
    var fallbackIdx = 0
    for (i in rawLines.indices) {
      val (agent, words) = rawLines[i]
      val (startMs, endMs) = lineBounds[i]
      val duetTag = if (useDuetTags && agent != null) duetMap[agent].orEmpty() else ""
      if (words.isNotEmpty()) {
        val built = buildEnhancedLrcLine(
          lineStartMs = startMs,
          lineEndMs = endMs,
          words = words,
          duetTag = duetTag
        )
        if (built.isNotBlank()) formattedLines.add(built)
      } else if (fallbackIdx < plainFallbacks.size) {
        val fb = plainFallbacks[fallbackIdx++]
        val prefix = if (duetTag.isNotBlank()) "[$duetTag:]" else ""
        formattedLines.add("${formatLrcTag(fb.first, wordTag = false)}$prefix${fb.third.second}")
      }
    }

    if (formattedLines.isEmpty()) return null
    val joined = formattedLines.joinToString("\n")
    return ParsedOnlineLyrics(
      rawLrc = joined,
      isSynced = hasSyncedTimestamps(joined),
      isWordSynced = anyWordSynced || hasWordTimestamps(joined)
    )
  }

  fun yrcToEnhancedLrc(yrcText: String): ParsedOnlineLyrics? {
    if (yrcText.isBlank()) return null
    val outputLines = mutableListOf<String>()
    var anyWordSynced = false

    for (rawLine in yrcText.lines()) {
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("{")) continue
      val headMatch = YRC_LINE_HEAD_REGEX.find(trimmed) ?: continue
      val lineStartMs = headMatch.groupValues[1].toLongOrNull() ?: continue
      val lineDurMs = headMatch.groupValues[2].toLongOrNull() ?: 0L
      val body = trimmed.substring(headMatch.range.last + 1)

      val wordMatches = YRC_WORD_REGEX.findAll(body).toList()
      if (wordMatches.isEmpty()) continue
      val tokens = mutableListOf<TimedWordToken>()
      for (wm in wordMatches) {
        val wStart = wm.groupValues[1].toLongOrNull() ?: continue
        val wDur = wm.groupValues[2].toLongOrNull() ?: 0L
        val wText = wm.groupValues[3]
        if (wText.isNotEmpty()) {
          tokens.add(TimedWordToken(startMs = wStart, endMs = wStart + max(50L, wDur), text = wText))
        }
      }
      if (tokens.isNotEmpty()) {
        if (tokens.size >= 2) anyWordSynced = true
        val built = buildEnhancedLrcLine(
          lineStartMs = lineStartMs,
          lineEndMs = if (lineDurMs > 0L) lineStartMs + lineDurMs else tokens.last().endMs,
          words = tokens
        )
        if (built.isNotBlank()) outputLines.add(built)
      }
    }

    if (outputLines.isEmpty()) return null
    val joined = outputLines.joinToString("\n")
    return ParsedOnlineLyrics(
      rawLrc = joined,
      isSynced = true,
      isWordSynced = anyWordSynced
    )
  }

  fun parseTtmlTimeMs(raw: String?): Long? {
    val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (s.endsWith("ms", ignoreCase = true)) {
      return s.dropLast(2).toDoubleOrNull()?.toLong()
    }
    if (s.endsWith("s", ignoreCase = true)) {
      return s.dropLast(1).toDoubleOrNull()?.times(1000.0)?.toLong()
    }
    val parts = s.split(':')
    return when (parts.size) {
      3 -> {
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val sec = parts[2].toDoubleOrNull() ?: return null
        ((h * 3600L + m * 60L) * 1000L) + (sec * 1000.0).toLong()
      }
      2 -> {
        val m = parts[0].toLongOrNull() ?: return null
        val sec = parts[1].toDoubleOrNull() ?: return null
        (m * 60L * 1000L) + (sec * 1000.0).toLong()
      }
      1 -> parts[0].toDoubleOrNull()?.times(1000.0)?.toLong()
      else -> null
    }
  }

  private fun parseXmlAttributes(rawAttrs: String): Map<String, String> {
    val out = HashMap<String, String>()
    for (m in XML_ATTR_REGEX.findAll(rawAttrs)) {
      out[m.groupValues[1]] = m.groupValues[2]
    }
    return out
  }

  fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    return input
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&#x27;", "'")
      .replace("&apos;", "'")
      .replace("&nbsp;", " ")
  }
}
