package com.example.data.lyrics

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class CleanTrackQuery(
  val title: String,
  val artist: String,
  val album: String,
  val durationSec: Int,
  val artistInferredFromTitle: Boolean = false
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

  private val COMBINING_MARKS_REGEX = Regex("""\p{M}+""")
  private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]+""")
  private val MULTI_SPACE_REGEX = Regex("""\s+""")
  private val ARTIST_SPLIT_REGEX = Regex("""\s*(?:,|&|/|;|\band\b|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\bx\b)\s*""", RegexOption.IGNORE_CASE)
  private val UNKNOWN_ARTIST_SET = setOf(
    "",
    "youtube",
    "unknown artist",
    "<unknown>",
    "unknown",
    "various artists",
    "various",
    "v.a.",
    "va",
    "n/a",
    "none",
    "artist",
    "single / unknown"
  )
  private val FILLER_TITLE_TOKENS = setOf("the", "a", "an", "of", "and", "in", "on", "to", "for")

  fun isUnknownArtistPlaceholder(artist: String): Boolean {
    return artist.trim().lowercase(Locale.US) in UNKNOWN_ARTIST_SET
  }

  fun normalizeMatchText(raw: String): String {
    if (raw.isBlank()) return ""
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFKD)
      .replace(COMBINING_MARKS_REGEX, "")
    return decomposed
      .replace(BRACKET_NOISE_REGEX, " ")
      .replace(FEAT_SUFFIX_REGEX, " ")
      .replace(ARTIST_NOISE_REGEX, " ")
      .lowercase(Locale.US)
      .replace(NON_ALNUM_REGEX, " ")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()
  }

  private fun tokenizeMatchWords(normalized: String): List<String> {
    if (normalized.isEmpty()) return emptyList()
    return normalized.split(' ').filter { it.isNotEmpty() }.distinct()
  }

  private fun significantTokens(tokens: List<String>): List<String> {
    val filtered = tokens.filterNot { it in FILLER_TITLE_TOKENS }
    return if (filtered.isNotEmpty()) filtered else tokens
  }

  fun scoreTitleMatch(targetTitle: String, candidateTitle: String): Int {
    if (targetTitle.isBlank() || candidateTitle.isBlank()) return 0
    val tNorm = normalizeMatchText(targetTitle)
    val cNorm = normalizeMatchText(candidateTitle)
    if (tNorm.isEmpty() || cNorm.isEmpty()) return 0
    if (tNorm == cNorm) return 1_200

    val tTokens = significantTokens(tokenizeMatchWords(tNorm))
    val cTokens = significantTokens(tokenizeMatchWords(cNorm))
    if (tTokens.isEmpty() || cTokens.isEmpty()) return 0

    val cSet = cTokens.toHashSet()
    val overlap = tTokens.count { it in cSet }
    if (overlap == 0) {
      val cleanCompactT = tNorm.replace(" ", "")
      val cleanCompactC = cNorm.replace(" ", "")
      return if (
        cleanCompactT.length >= 5 &&
        cleanCompactC.length >= 5 &&
        (cleanCompactC.contains(cleanCompactT) || cleanCompactT.contains(cleanCompactC)) &&
        minOf(cleanCompactT.length, cleanCompactC.length).toFloat() / maxOf(cleanCompactT.length, cleanCompactC.length) >= 0.60f
      ) {
        650
      } else {
        -1_000
      }
    }

    val recall = overlap.toDouble() / tTokens.size.toDouble()
    val precision = overlap.toDouble() / cTokens.size.toDouble()
    if (tTokens.size >= 2 && recall < 0.50) return -600
    if (tTokens.size == 1 && cTokens.size >= 3 && precision < 0.45) return -400
    if (precision < 0.34 && recall < 0.80) return -400

    val containmentBonus = if (
      minOf(tNorm.length, cNorm.length) >= 5 &&
      (cNorm.contains(tNorm) || tNorm.contains(cNorm)) &&
      overlap == minOf(tTokens.size, cTokens.size)
    ) 180 else 0

    return ((recall * 680.0) + (precision * 300.0)).toInt() + containmentBonus
  }

  fun scoreArtistMatch(targetArtist: String, candidateArtist: String): Int {
    if (isUnknownArtistPlaceholder(targetArtist)) return 0
    if (isUnknownArtistPlaceholder(candidateArtist)) return -150

    val tNorm = normalizeMatchText(targetArtist)
    val cNorm = normalizeMatchText(candidateArtist)
    if (tNorm.isEmpty()) return 0
    if (cNorm.isEmpty()) return -150
    if (tNorm == cNorm) return 900

    val tSegments = targetArtist.split(ARTIST_SPLIT_REGEX)
      .map { normalizeMatchText(it) }
      .filter { it.isNotEmpty() }
    val cSegments = candidateArtist.split(ARTIST_SPLIT_REGEX)
      .map { normalizeMatchText(it) }
      .filter { it.isNotEmpty() }
    if (tSegments.any { ts -> cSegments.any { cs -> ts == cs } }) {
      return 800
    }

    val tTokens = tokenizeMatchWords(tNorm)
    val cTokens = tokenizeMatchWords(cNorm)
    if (tTokens.isEmpty() || cTokens.isEmpty()) return -150
    val cSet = cTokens.toHashSet()
    val overlap = tTokens.count { it in cSet }
    if (overlap == 0) {
      val tCompact = tNorm.replace(" ", "")
      val cCompact = cNorm.replace(" ", "")
      return if (
        tCompact.length >= 4 &&
        cCompact.length >= 4 &&
        (cCompact.contains(tCompact) || tCompact.contains(cCompact))
      ) {
        520
      } else {
        -900
      }
    }

    val recall = overlap.toDouble() / tTokens.size.toDouble()
    val precision = overlap.toDouble() / cTokens.size.toDouble()
    return ((recall * 550.0) + (precision * 200.0)).toInt()
  }

  fun scoreTrackCandidate(
    targetTitle: String,
    targetArtist: String,
    candidateTitle: String,
    candidateArtist: String,
    targetDurationSec: Int = 0,
    candidateDurationSec: Int = 0
  ): Int? {
    val hasTargetTitle = targetTitle.isNotBlank()
    val hasTargetArtist = !isUnknownArtistPlaceholder(targetArtist)

    var titleScore = 0
    if (hasTargetTitle) {
      if (candidateTitle.isBlank()) return null
      titleScore = scoreTitleMatch(targetTitle, candidateTitle)
      if (titleScore <= 0) return null
    }

    var artistScore = 0
    if (hasTargetArtist) {
      artistScore = scoreArtistMatch(targetArtist, candidateArtist)
      if (artistScore <= -400) return null
    }

    var durationAdj = 0
    if (targetDurationSec > 0 && candidateDurationSec > 0) {
      val diff = abs(targetDurationSec - candidateDurationSec)
      if (targetDurationSec >= 30 && diff > 90 && !(titleScore >= 1_150 && artistScore >= 750)) {
        return null
      }
      durationAdj = if (diff <= 4) 120 else -diff * 12
    }

    return titleScore * 10 + artistScore * 8 + durationAdj
  }

  fun buildSwappedQueryIfInferred(cleaned: CleanTrackQuery): CleanTrackQuery? {
    if (!cleaned.artistInferredFromTitle) return null
    if (cleaned.artist.isBlank() || cleaned.title.isBlank()) return null
    return cleaned.copy(
      title = cleaned.artist,
      artist = cleaned.title,
      artistInferredFromTitle = false
    )
  }

  fun cleanTrackQuery(
    rawTitle: String,
    rawArtist: String,
    rawAlbum: String = "",
    durationMs: Long = 0L
  ): CleanTrackQuery {
    var title = rawTitle.trim()
      .replace(BRACKET_NOISE_REGEX, " ")
      .replace(FEAT_SUFFIX_REGEX, "")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()
    var artist = rawArtist.trim()
      .replace(ARTIST_NOISE_REGEX, "")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()
    if (isUnknownArtistPlaceholder(artist)) {
      artist = ""
    }

    var artistInferred = false
    if (artist.isBlank() && title.contains(" - ")) {
      val split = title.split(" - ", limit = 2)
      if (split.size == 2 && split[0].trim().isNotEmpty() && split[1].trim().isNotEmpty()) {
        artist = split[0].trim()
        title = split[1].trim()
        artistInferred = true
      }
    } else if (artist.isNotBlank() && title.startsWith("$artist - ", ignoreCase = true)) {
      title = title.substring(artist.length + 3).trim()
    } else if (artist.isNotBlank() && title.endsWith(" - $artist", ignoreCase = true)) {
      title = title.substring(0, title.length - artist.length - 3).trim()
    }

    val album = rawAlbum.trim()
      .takeUnless { it.equals("YouTube", ignoreCase = true) || it.equals("Single / Unknown", ignoreCase = true) }
      .orEmpty()

    return CleanTrackQuery(
      title = title.ifBlank { rawTitle.trim() },
      artist = artist,
      album = album,
      durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0),
      artistInferredFromTitle = artistInferred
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

  private val NUMERIC_HTML_ENTITY_REGEX = Regex("""&#(x?[0-9a-fA-F]+);""")
  private val KRC_LINE_HEAD_REGEX = Regex("""^\[(\d+),(\d+)]""")
  private val KRC_WORD_REGEX = Regex("""<(\d+),(\d+),\d+>([^<\r\n]*)""")
  private val BASE64_INV = IntArray(128) { -1 }.apply {
    for (i in 0..25) {
      this['A'.code + i] = i
      this['a'.code + i] = 26 + i
    }
    for (i in 0..9) {
      this['0'.code + i] = 52 + i
    }
    this['+'.code] = 62
    this['-'.code] = 62
    this['/'.code] = 63
    this['_'.code] = 63
  }

  fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    val named = input
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&#x27;", "'")
      .replace("&apos;", "'")
      .replace("&nbsp;", " ")
    if (!named.contains("&#")) return named
    return NUMERIC_HTML_ENTITY_REGEX.replace(named) { m ->
      val codeStr = m.groupValues[1]
      val code = if (codeStr.startsWith("x", ignoreCase = true)) {
        codeStr.substring(1).toIntOrNull(16)
      } else {
        codeStr.toIntOrNull(10)
      }
      if (code != null && code in 1..0x10FFFF) {
        String(Character.toChars(code))
      } else {
        m.value
      }
    }
  }

  fun decodeBase64Utf8(raw: String): String? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    val out = ByteArray((clean.length * 3) / 4 + 4)
    var outIdx = 0
    var acc = 0
    var bits = 0
    for (ch in clean) {
      if (ch == '=') break
      if (ch.isWhitespace()) continue
      val code = ch.code
      if (code >= 128) return null
      val v = BASE64_INV[code]
      if (v < 0) return null
      acc = (acc shl 6) or v
      bits += 6
      if (bits >= 8) {
        bits -= 8
        out[outIdx++] = ((acc ushr bits) and 0xFF).toByte()
      }
    }
    if (outIdx == 0) return null
    return String(out, 0, outIdx, Charsets.UTF_8).takeIf { it.isNotBlank() }
  }

  fun krcToEnhancedLrc(krcText: String): ParsedOnlineLyrics? {
    if (krcText.isBlank()) return null
    val outputLines = mutableListOf<String>()
    var anyWordSynced = false
    for (rawLine in krcText.lines()) {
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty()) continue
      val headMatch = KRC_LINE_HEAD_REGEX.find(trimmed) ?: continue
      val lineStartMs = headMatch.groupValues[1].toLongOrNull() ?: continue
      val lineDurMs = headMatch.groupValues[2].toLongOrNull() ?: 0L
      val body = trimmed.substring(headMatch.range.last + 1)
      val wordMatches = KRC_WORD_REGEX.findAll(body).toList()
      if (wordMatches.isEmpty()) {
        val plain = body.replace(Regex("""<[^>]+>"""), "").trim()
        if (plain.isNotEmpty()) {
          outputLines.add("${formatLrcTag(lineStartMs, wordTag = false)}$plain")
        }
        continue
      }
      val tokens = mutableListOf<TimedWordToken>()
      for (wm in wordMatches) {
        val wOffset = wm.groupValues[1].toLongOrNull() ?: continue
        val wDur = wm.groupValues[2].toLongOrNull() ?: 0L
        val wText = wm.groupValues[3]
        if (wText.isNotEmpty()) {
          val absStart = lineStartMs + wOffset
          tokens.add(TimedWordToken(startMs = absStart, endMs = absStart + max(50L, wDur), text = wText))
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

  fun parseGenericLyricsText(rawText: String): ParsedOnlineLyrics? {
    val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return null
    val lower = normalized.lowercase()
    if (lower.contains("纯音乐，请欣赏") ||
      lower == "no lyrics" ||
      lower == "not found" ||
      lower == "lyrics not found"
    ) {
      return null
    }
    if (KRC_LINE_HEAD_REGEX.containsMatchIn(normalized) && KRC_WORD_REGEX.containsMatchIn(normalized)) {
      krcToEnhancedLrc(normalized)?.let { return it }
    }
    if (normalized.contains("<p", ignoreCase = true) && normalized.contains("begin=", ignoreCase = true)) {
      ttmlToEnhancedLrc(normalized)?.let { return it }
    }
    val synced = hasSyncedTimestamps(normalized)
    val wordSynced = hasWordTimestamps(normalized)
    val nonEmptyLines = normalized.lineSequence().count { it.trim().isNotEmpty() }
    if (!synced && nonEmptyLines < 2) return null
    return ParsedOnlineLyrics(
      rawLrc = normalized,
      isSynced = synced,
      isWordSynced = wordSynced
    )
  }
}
