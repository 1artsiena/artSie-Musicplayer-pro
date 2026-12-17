package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.WordTiming
import com.example.player.midi.MidiParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min

data class ExtractedMetadata(
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val artworkPath: String?,
  val rawLyrics: String,
  val embeddedMidiBytes: ByteArray? = null,
  val embeddedMidiName: String? = null
)

object MetadataExtractor {

  fun parseFilenameMetadata(fileName: String): Pair<String, String> {
    val cleanName = fileName.substringBeforeLast('.')
    val parts = cleanName.split(" - ")
    val fallbackArtist = if (parts.size > 1) parts[0].trim().ifEmpty { "Unknown Artist" } else "Unknown Artist"
    val fallbackTitle = if (parts.size > 1) parts.drop(1).joinToString(" - ").trim().ifEmpty { cleanName } else cleanName
    return fallbackTitle to fallbackArtist
  }

  fun extractAudioMetadata(
    context: Context,
    uri: Uri,
    fileName: String,
    existingArtworkPath: String? = null,
    extractPicture: Boolean = true
  ): ExtractedMetadata {
    val (fallbackTitle, fallbackArtist) = parseFilenameMetadata(fileName)

    var title = fallbackTitle
    var artist = fallbackArtist
    var album = "Single / Unknown Album"
    var genre = "Unclassified"
    var durationMs = 0L
    var artworkPath = existingArtworkPath

    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, uri)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        title = it
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        artist = it
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        album = it
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim()?.takeIf { it.isNotEmpty() }?.let {
        genre = it
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
        durationMs = max(0L, it)
      }
      if (extractPicture) {
        val embeddedPicture = retriever.embeddedPicture
        if (embeddedPicture != null && embeddedPicture.isNotEmpty()) {
          artworkPath = saveArtworkToCache(context, embeddedPicture)
        }
      }
    } catch (_: Exception) {
      // Fall back to filename metadata cleanly
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }

    val extras = AudioExportPackager.readEmbeddedExtras(context, uri, fileName)
    val effectiveLyrics = extras.lyrics.ifBlank {
      extras.midiBytes?.let { MidiParser.extractSyncedLyricsAsLrc(it) }.orEmpty()
    }
    return ExtractedMetadata(
      title = title,
      artist = artist,
      album = album,
      genre = genre,
      durationMs = durationMs,
      artworkPath = artworkPath,
      rawLyrics = effectiveLyrics,
      embeddedMidiBytes = extras.midiBytes,
      embeddedMidiName = extras.midiFileName
    )
  }

  fun extractMediaStoreAlbumArt(context: Context, audioUri: Uri, albumId: Long): String? {
    val embeddedSaved = runCatching {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context, audioUri)
        val pic = retriever.embeddedPicture
        if (pic != null && pic.isNotEmpty()) saveArtworkToCache(context, pic) else null
      } finally {
        runCatching { retriever.release() }
      }
    }.getOrNull()
    if (embeddedSaved != null) return embeddedSaved

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val qSaved = runCatching {
        val bmp = context.contentResolver.loadThumbnail(audioUri, Size(512, 512), null)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
        bmp.recycle()
        val bytes = out.toByteArray()
        if (bytes.isNotEmpty()) saveArtworkToCache(context, bytes) else null
      }.getOrNull()
      if (qSaved != null) return qSaved
    }
    if (albumId > 0L) {
      return runCatching {
        val artUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
        val bytes = context.contentResolver.openInputStream(artUri)?.use { it.readBytes() }
        if (bytes != null && bytes.isNotEmpty()) saveArtworkToCache(context, bytes) else null
      }.getOrNull()
    }
    return null
  }

  private fun saveArtworkToCache(context: Context, bytes: ByteArray): String? {
    return try {
      val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
      val hash = digest.joinToString("") { "%02x".format(it) }
      val dir = File(context.filesDir, "artworks").apply { if (!exists()) mkdirs() }
      val target = File(dir, "$hash.jpg")
      if (!target.exists()) {
        FileOutputStream(target).use { it.write(bytes) }
      }
      target.absolutePath
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Reads embedded lyrics from ID3v2 / FLAC / WAV metadata via AudioExportPackager.
   */
  private fun extractID3v2UsltLyrics(context: Context, uri: Uri): String {
    return AudioExportPackager.readEmbeddedExtras(context, uri, "").lyrics
  }

  private val LINE_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val WORD_TAG_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")
  private val META_TAG_REGEX = Regex(
    """^\[(?:ti|ar|al|by|offset|length|re|ve|title|artist|singer|singers|album|au|author|composer|lyricist|karaoke|la|lang|total|version|tool|editor|source|id):""",
    RegexOption.IGNORE_CASE
  )
  private val KAR_META_REGEX = Regex("""^@(?:KMIDI|[KLTVIWP](?=[A-Z0-9\s:_\-]|$))""")
  private val HEADER_CREDIT_REGEX = Regex(
    """^(?:copyright|\(c\)|sequenced\s+by|created\s+by|made\s+by|edited\s+by|karaoke\s+by|synch?(?:ed|ronized)?\s+by|performed\s+by|sung\s+by|arranged\s+by|composed\s+by|lyrics\s+by|music\s+by|http://|https://|(?:song\s*title|title|song|artist|artists|singer|singers|vocalist|performer|original\s+artist|original\s+singer|album|composer|lyricist|by)\s*[:=\-])""",
    RegexOption.IGNORE_CASE
  )

  private fun parseTimestampSec(minStr: String, secStr: String, msStr: String?): Float {
    val mins = minStr.toIntOrNull() ?: 0
    val secs = secStr.toIntOrNull() ?: 0
    val ms = if (!msStr.isNullOrEmpty()) {
      msStr.padEnd(3, '0').take(3).toIntOrNull()?.div(1000f) ?: 0f
    } else 0f
    return mins * 60f + secs + ms
  }

  private fun parseDuetPrefix(rawLine: String): Triple<DuetPart, String, String> {
    val trimmed = rawLine.trim()
    val v1Regex = Regex(
      """^(?:\[(?:v1|p1|vocal\s*1|singer\s*1|part\s*1|m|male|1):?]|<(?:v1|p1|vocal\s*1|singer\s*1|m|1)>|(?:v1|p1|vocal\s*1|singer\s*1|part\s*1|m|male)\s*:)\s*""",
      RegexOption.IGNORE_CASE
    )
    val v2Regex = Regex(
      """^(?:\[(?:v2|p2|vocal\s*2|singer\s*2|part\s*2|f|female|2):?]|<(?:v2|p2|vocal\s*2|singer\s*2|f|2)>|(?:v2|p2|vocal\s*2|singer\s*2|part\s*2|f|female)\s*:)\s*""",
      RegexOption.IGNORE_CASE
    )
    val bothRegex = Regex(
      """^(?:\[(?:both|duet|all|p3|p4|v1\s*\+\s*v2|1\s*\+\s*2):?]|<(?:both|duet|all|p3|p4)>|(?:both|duet|all|p3|p4|v1\s*\+\s*v2|1\s*\+\s*2)\s*:)\s*""",
      RegexOption.IGNORE_CASE
    )
    return when {
      v1Regex.containsMatchIn(trimmed) ->
        Triple(DuetPart.V1, "Vocal 1", trimmed.replaceFirst(v1Regex, "").trim())
      v2Regex.containsMatchIn(trimmed) ->
        Triple(DuetPart.V2, "Vocal 2", trimmed.replaceFirst(v2Regex, "").trim())
      bothRegex.containsMatchIn(trimmed) ->
        Triple(DuetPart.BOTH, "Duet", trimmed.replaceFirst(bothRegex, "").trim())
      else ->
        Triple(DuetPart.CENTER, "", trimmed)
    }
  }

  private data class InlineWordParseResult(
    val cleanText: String,
    val wordTimings: List<WordTiming>,
    val explicitEndSec: Float?
  )

  private fun parseInlineWordTimings(rawContent: String, defaultStartSec: Float): InlineWordParseResult {
    val trimmed = rawContent.trim()
    val matches = WORD_TAG_REGEX.findAll(trimmed).toList()
    if (matches.isEmpty()) return InlineWordParseResult(trimmed, emptyList(), null)
    val tokens = mutableListOf<Pair<Float, String>>()
    var lastIndex = 0
    var currentTime = defaultStartSec
    for (m in matches) {
      val chunk = trimmed.substring(lastIndex, m.range.first)
      if (chunk.isNotEmpty()) tokens.add(currentTime to chunk)
      currentTime = parseTimestampSec(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3))
      lastIndex = m.range.last + 1
    }
    val tail = trimmed.substring(lastIndex)
    val explicitEndSec = if (tail.isBlank()) currentTime else null
    if (tail.isNotEmpty()) tokens.add(currentTime to tail)

    val nonEmpty = tokens.filter { it.second.isNotEmpty() }.toMutableList()
    if (nonEmpty.isEmpty()) return InlineWordParseResult("", emptyList(), explicitEndSec)
    // Trim leading whitespace on first token and trailing whitespace on last token so
    // nonEmpty.joinToString("") { it.second } matches cleanText character-for-character.
    nonEmpty[0] = nonEmpty[0].first to nonEmpty[0].second.trimStart()
    val lastIdx = nonEmpty.lastIndex
    nonEmpty[lastIdx] = nonEmpty[lastIdx].first to nonEmpty[lastIdx].second.trimEnd()
    val exactTokens = nonEmpty.filter { it.second.isNotEmpty() }
    val cleanText = exactTokens.joinToString("") { it.second }

    val wordTimings = exactTokens.mapIndexed { idx, pair ->
      val nextT = if (idx + 1 < exactTokens.size) {
        exactTokens[idx + 1].first
      } else {
        explicitEndSec ?: (pair.first + naturalWordDurationSec(pair.second))
      }
      WordTiming(
        startSec = pair.first,
        endSec = max(pair.first + 0.08f, nextT),
        text = pair.second
      )
    }
    return InlineWordParseResult(cleanText, wordTimings, explicitEndSec)
  }

  private fun naturalWordDurationSec(wordText: String): Float {
    val core = wordText.trim()
    val vowels = VOWEL_GROUP_REGEX.findAll(core).count().coerceAtLeast(1)
    val pauseBonus = when {
      core.endsWith(".") || core.endsWith("!") || core.endsWith("?") || core.endsWith("—") -> 0.28f
      core.endsWith(",") || core.endsWith(";") || core.endsWith(":") -> 0.16f
      else -> 0f
    }
    return (0.24f + vowels * 0.24f + core.length * 0.03f + pauseBonus).coerceIn(0.38f, 1.40f)
  }

  /**
   * Splits interleaved bracketed word tags (e.g. "[00:12.0]One [00:12.5]by [00:13.0]one")
   * vs leading chorus prefix tags (e.g. "[00:12.0][01:04.0]Chorus text").
   */
  private fun extractLeadingTagsAndWordBody(rawLine: String): Pair<List<Float>, String> {
    val matches = LINE_TAG_REGEX.findAll(rawLine).toList()
    if (matches.isEmpty()) return emptyList<Float>() to rawLine.trim()

    // Collect contiguous leading [mm:ss] timestamps
    val leadingTimes = mutableListOf<Float>()
    var pos = 0
    for (m in matches) {
      val gap = rawLine.substring(pos, m.range.first)
      if (gap.isBlank()) {
        leadingTimes.add(parseTimestampSec(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3)))
        pos = m.range.last + 1
      } else {
        break
      }
    }

    val remainder = rawLine.substring(pos).trim()
    // If there are additional [mm:ss] tags inside remainder, convert them to <mm:ss> word tags
    val hasInterleavedWordTags = LINE_TAG_REGEX.containsMatchIn(remainder)
    val normalizedBody = if (hasInterleavedWordTags) {
      LINE_TAG_REGEX.replace(remainder) { mr ->
        val min = mr.groupValues[1]
        val sec = mr.groupValues[2]
        val ms = mr.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }?.let { ".$it" } ?: ""
        "<$min:$sec$ms>"
      }
    } else {
      remainder
    }
    return leadingTimes to normalizedBody
  }

  private fun generateSyllableWeightedWordTimings(
    text: String,
    startSec: Float,
    endSec: Float
  ): List<WordTiming> {
    if (text.isBlank()) return emptyList()
    // Split keeping trailing spaces attached to each word so joinToString("") == text exactly
    val rawTokens = Regex("""\S+\s*""").findAll(text).map { it.value }.toList()
    if (rawTokens.isEmpty()) return emptyList()

    val weights = FloatArray(rawTokens.size)
    var totalSyllables = 0
    var totalPauseBonus = 0f
    var totalWeight = 0f

    for (i in rawTokens.indices) {
      val token = rawTokens[i]
      val core = token.trim()
      val vowels = VOWEL_GROUP_REGEX.findAll(core).count().coerceAtLeast(1)
      totalSyllables += vowels
      val pauseBonus = when {
        core.endsWith(".") || core.endsWith("!") || core.endsWith("?") || core.endsWith("—") -> 0.75f
        core.endsWith(",") || core.endsWith(";") || core.endsWith(":") -> 0.45f
        else -> 0f
      }
      totalPauseBonus += pauseBonus
      val w = (0.55f + vowels * 0.52f + core.length * 0.06f + pauseBonus).coerceAtLeast(0.4f)
      weights[i] = w
      totalWeight += w
    }

    val availableSpan = (endSec - startSec).coerceAtLeast(0.4f)
    // Always swipe at natural vocal pace and pause cleanly instead of stretching short lines across long gaps
    val naturalVocalSpan = (0.35f + totalSyllables * 0.28f + totalPauseBonus * 0.35f).coerceAtLeast(0.75f)
    val maxAllowedSpan = (availableSpan * 0.92f).coerceAtLeast(0.4f)
    val activeSpan = min(naturalVocalSpan, maxAllowedSpan)

    var cursor = startSec
    val denom = totalWeight.coerceAtLeast(0.01f)
    return rawTokens.mapIndexed { idx, tok ->
      val dur = activeSpan * (weights[idx] / denom)
      val wStart = cursor
      val wEnd = max(wStart + 0.08f, cursor + dur)
      cursor = wEnd
      WordTiming(
        startSec = wStart,
        endSec = wEnd,
        text = tok
      )
    }
  }

  private data class ParsedLyricCandidate(
    val line: LyricLine,
    val explicitEndSec: Float? = null
  )

  fun parseLyricsLines(
    rawText: String,
    durationSec: Float,
    trackTitle: String = "",
    trackArtist: String = ""
  ): List<LyricLine> {
    val clean = rawText.trim()
    if (clean.isEmpty()) return emptyList()
    val rawLines = clean.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val timed = mutableListOf<ParsedLyricCandidate>()
    val plain = mutableListOf<Triple<DuetPart, String, String>>()

    for (line in rawLines) {
      if (META_TAG_REGEX.containsMatchIn(line)) continue
      val (prePart, preLabel, afterPreDuet) = parseDuetPrefix(line)
      val (leadingTimes, bodyAfterLeading) = extractLeadingTagsAndWordBody(afterPreDuet)
      val inlineMatches = WORD_TAG_REGEX.findAll(bodyAfterLeading).toList()

      if (leadingTimes.isNotEmpty() && bodyAfterLeading.isNotEmpty()) {
        val (postPart, postLabel, duetText) = parseDuetPrefix(bodyAfterLeading)
        val part = if (postPart != DuetPart.CENTER) postPart else prePart
        val label = if (postPart != DuetPart.CENTER) postLabel else preLabel
        for ((tagIdx, startSec) in leadingTimes.withIndex()) {
          if (inlineMatches.isNotEmpty() && (leadingTimes.size == 1 || tagIdx == 0)) {
            val parsedWords = parseInlineWordTimings(duetText, startSec)
            if (parsedWords.cleanText.isNotEmpty()) {
              val firstWordTime = parsedWords.wordTimings.firstOrNull()?.startSec ?: startSec
              timed.add(
                ParsedLyricCandidate(
                  line = LyricLine(
                    timeSec = min(startSec, firstWordTime),
                    endSec = startSec + 1f,
                    text = parsedWords.cleanText,
                    part = part,
                    label = label,
                    wordTimings = parsedWords.wordTimings
                  ),
                  explicitEndSec = parsedWords.explicitEndSec
                )
              )
            }
          } else {
            val stripped = duetText.replace(WORD_TAG_REGEX, "").trim()
            if (stripped.isNotEmpty()) {
              timed.add(ParsedLyricCandidate(LyricLine(startSec, startSec + 1f, stripped, part, label)))
            }
          }
        }
      } else if (inlineMatches.isNotEmpty()) {
        val (postPart, postLabel, duetText) = parseDuetPrefix(bodyAfterLeading)
        val part = if (postPart != DuetPart.CENTER) postPart else prePart
        val label = if (postPart != DuetPart.CENTER) postLabel else preLabel
        val firstMatch = inlineMatches.first()
        val firstSec = parseTimestampSec(firstMatch.groupValues[1], firstMatch.groupValues[2], firstMatch.groupValues.getOrNull(3))
        val parsedWords = parseInlineWordTimings(duetText, firstSec)
        if (parsedWords.cleanText.isNotEmpty()) {
          timed.add(
            ParsedLyricCandidate(
              line = LyricLine(firstSec, firstSec + 1f, parsedWords.cleanText, part, label, parsedWords.wordTimings),
              explicitEndSec = parsedWords.explicitEndSec
            )
          )
        }
      } else if (bodyAfterLeading.isNotEmpty()) {
        val stripped = bodyAfterLeading.replace(WORD_TAG_REGEX, "").trim()
        if (stripped.isNotEmpty()) {
          val (postPart, postLabel, postText) = parseDuetPrefix(stripped)
          val part = if (postPart != DuetPart.CENTER) postPart else prePart
          val label = if (postPart != DuetPart.CENTER) postLabel else preLabel
          plain.add(Triple(part, label, postText))
        }
      }
    }

    val dur = if (durationSec > 5f) durationSec else 180f
    val ordered = if (timed.isNotEmpty()) {
      timed.sortedBy { it.line.timeSec }
    } else {
      plain.mapIndexed { idx, p ->
        val t = 2f + (idx.toFloat() / max(1, plain.size)) * (dur - 4f)
        ParsedLyricCandidate(LyricLine(t, t + 1f, p.third, p.first, p.second))
      }
    }.filterIndexed { idx, candidate ->
      !isNonLyricTitleOrSingerLine(
        text = candidate.line.text,
        timeSec = candidate.line.timeSec,
        lineIndex = idx,
        trackTitle = trackTitle,
        trackArtist = trackArtist
      )
    }

    return ordered.mapIndexed { idx, candidate ->
      val line = candidate.line
      val nextTime = if (idx + 1 < ordered.size) ordered[idx + 1].line.timeSec else dur
      val maxSpanEnd = max(line.timeSec + 0.6f, nextTime)
      val patchedWords = if (line.wordTimings.isNotEmpty()) {
        line.wordTimings.mapIndexed { wIdx, w ->
          val rawEnd = if (wIdx + 1 < line.wordTimings.size) {
            line.wordTimings[wIdx + 1].startSec
          } else {
            val naturalStop = candidate.explicitEndSec
              ?: (w.startSec + naturalWordDurationSec(w.text))
            min(maxSpanEnd, naturalStop)
          }
          w.copy(endSec = max(w.startSec + 0.08f, rawEnd))
        }
      } else {
        generateSyllableWeightedWordTimings(line.text, line.timeSec, maxSpanEnd)
      }
      val boundedEndSec = patchedWords.lastOrNull()?.endSec?.coerceIn(line.timeSec + 0.4f, maxSpanEnd) ?: maxSpanEnd
      line.copy(endSec = boundedEndSec, wordTimings = patchedWords)
    }
  }

  private fun isNonLyricTitleOrSingerLine(
    text: String,
    timeSec: Float,
    lineIndex: Int,
    trackTitle: String,
    trackArtist: String
  ): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return true
    if (META_TAG_REGEX.containsMatchIn(trimmed)) return true
    if (KAR_META_REGEX.containsMatchIn(trimmed)) return true
    if (HEADER_CREDIT_REGEX.containsMatchIn(trimmed)) return true
    if (timeSec <= 20f && Regex("""^\(?by\s+.+$""", RegexOption.IGNORE_CASE).matches(trimmed)) {
      return true
    }

    if (lineIndex < 4 && timeSec <= 15f) {
      val normLine = normalizeForTitleMatch(trimmed)
      val normTitle = normalizeForTitleMatch(trackTitle)
      val normArtist = normalizeForTitleMatch(trackArtist)
        .takeIf { it !in setOf("unknown", "unknown artist", "various artists") }
        .orEmpty()
      if (normLine.isNotEmpty()) {
        if (normArtist.isNotEmpty()) {
          if (normLine == normArtist) return true
          if (normTitle.isNotEmpty() &&
            (normLine == "$normTitle - $normArtist" ||
              normLine == "$normArtist - $normTitle" ||
              (normLine.contains(normTitle) && normLine.contains(normArtist)))
          ) {
            return true
          }
        }
        if (normTitle.length >= 3 && lineIndex < 2 && timeSec <= 10f && normLine == normTitle) {
          return true
        }
      }
    }
    return false
  }

  private fun normalizeForTitleMatch(raw: String): String {
    return raw
      .replace(Regex("""\([^)]*\)"""), " ")
      .replace(Regex("""\[[^\]]*]"""), " ")
      .lowercase()
      .replace(Regex("""[^\p{L}\p{N}\s\-&]"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
  }

  private val VOWEL_GROUP_REGEX = Regex("""[aeiouyáéíóúàèìòùâêîôûäëïöü]+""", RegexOption.IGNORE_CASE)
}
