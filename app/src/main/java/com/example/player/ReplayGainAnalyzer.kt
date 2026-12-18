package com.example.player

import android.content.Context
import android.net.Uri
import com.example.model.ReplayGainMode
import com.example.model.Track
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

data class ReplayGainTags(
  val trackGainDb: Float? = null,
  val albumGainDb: Float? = null
)

/**
 * Parses ReplayGain metadata tags (ID3v2 TXXX and FLAC Vorbis comments) from local audio files
 * and resolves safe linear volume multipliers for Track, Album, and Smart ReplayGain + Loudness
 * Normalization modes.
 */
object ReplayGainAnalyzer {

  private val cache = ConcurrentHashMap<String, ReplayGainTags>()
  private val GAIN_VALUE_REGEX = Regex("""([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)

  fun resolveMultiplier(
    context: Context,
    track: Track?,
    mode: ReplayGainMode,
    loudnessNormalizationEnabled: Boolean,
    isBitPerfectActive: Boolean
  ): Float {
    if (track == null || isBitPerfectActive) return 1.0f
    if (mode == ReplayGainMode.OFF && !loudnessNormalizationEnabled) return 1.0f

    val uriStr = track.uriString.trim()
    val tags = if (uriStr.startsWith("yt://") || uriStr.startsWith("http")) {
      ReplayGainTags()
    } else {
      cache.getOrPut(track.id + "|" + uriStr) {
        readReplayGainTags(context, uriStr)
      }
    }

    val chosenDb = selectGainDb(
      tags = tags,
      mode = mode,
      loudnessNormalizationEnabled = loudnessNormalizationEnabled,
      isTrackModePreferAlbum = false
    )
    return dbToLinearMultiplier(chosenDb)
  }

  internal fun selectGainDb(
    tags: ReplayGainTags,
    mode: ReplayGainMode,
    loudnessNormalizationEnabled: Boolean,
    isTrackModePreferAlbum: Boolean = false
  ): Float {
    val taggedDb = when (mode) {
      ReplayGainMode.OFF -> null
      ReplayGainMode.TRACK -> tags.trackGainDb ?: tags.albumGainDb
      ReplayGainMode.ALBUM -> tags.albumGainDb ?: tags.trackGainDb
      ReplayGainMode.SMART -> if (isTrackModePreferAlbum) {
        tags.albumGainDb ?: tags.trackGainDb
      } else {
        tags.trackGainDb ?: tags.albumGainDb
      }
    }
    return when {
      taggedDb != null -> taggedDb
      loudnessNormalizationEnabled -> -1.5f // Subtle gentle leveling when no explicit RG tag exists
      else -> 0f
    }
  }

  internal fun dbToLinearMultiplier(gainDb: Float): Float {
    if (gainDb == 0f) return 1.0f
    val clampedDb = gainDb.coerceIn(-12f, 5f)
    return 10.0.pow(clampedDb / 20.0).toFloat().coerceIn(0.25f, 1.78f)
  }

  internal fun parseGainDbValue(raw: String?): Float? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = GAIN_VALUE_REGEX.find(text) ?: return null
    return match.groupValues[1].toFloatOrNull()?.coerceIn(-24f, 24f)
  }

  private fun readReplayGainTags(context: Context, uriStr: String): ReplayGainTags {
    return runCatching {
      val uri = Uri.parse(uriStr)
      context.contentResolver.openInputStream(uri)?.use { stream ->
        parseFromHeaderBytes(readUpTo(stream, 256 * 1024))
      } ?: ReplayGainTags()
    }.getOrDefault(ReplayGainTags())
  }

  internal fun parseFromHeaderBytes(bytes: ByteArray): ReplayGainTags {
    if (bytes.size < 12) return ReplayGainTags()
    // Check ID3v2 header ("ID3")
    if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
      return parseId3v2ReplayGain(bytes)
    }
    // Check FLAC signature ("fLaC")
    if (bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() && bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte()) {
      return parseFlacReplayGain(bytes)
    }
    // Fallback heuristic scan in header/metadata atom regions (e.g. MP4 iTunNORM / replaygain keys)
    return parseAsciiTagFallback(bytes)
  }

  private fun parseId3v2ReplayGain(bytes: ByteArray): ReplayGainTags {
    if (bytes.size < 10) return ReplayGainTags()
    val major = bytes[3].toInt() and 0xFF
    val flags = bytes[5].toInt() and 0xFF
    val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
      ((bytes[7].toInt() and 0x7F) shl 14) or
      ((bytes[8].toInt() and 0x7F) shl 7) or
      (bytes[9].toInt() and 0x7F)
    val maxEnd = minOf(bytes.size, 10 + tagSize)
    var pos = 10
    // Skip extended header if present
    if ((flags and 0x40) != 0 && pos + 4 <= maxEnd) {
      val extSize = if (major >= 4) {
        ((bytes[pos].toInt() and 0x7F) shl 21) or
          ((bytes[pos + 1].toInt() and 0x7F) shl 14) or
          ((bytes[pos + 2].toInt() and 0x7F) shl 7) or
          (bytes[pos + 3].toInt() and 0x7F)
      } else {
        ((bytes[pos].toInt() and 0xFF) shl 24) or
          ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
          ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
          (bytes[pos + 3].toInt() and 0xFF)
      }
      pos += if (major >= 4) extSize else (4 + extSize)
    }

    var trackGain: Float? = null
    var albumGain: Float? = null

    while (pos + 10 <= maxEnd && major >= 3) {
      val frameId = String(bytes, pos, 4, StandardCharsets.ISO_8859_1)
      if (frameId.all { it == '\u0000' }) break
      val frameSize = if (major >= 4) {
        ((bytes[pos + 4].toInt() and 0x7F) shl 21) or
          ((bytes[pos + 5].toInt() and 0x7F) shl 14) or
          ((bytes[pos + 6].toInt() and 0x7F) shl 7) or
          (bytes[pos + 7].toInt() and 0x7F)
      } else {
        ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
          ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
          ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
          (bytes[pos + 7].toInt() and 0xFF)
      }
      pos += 10
      if (frameSize <= 0 || pos + frameSize > maxEnd) break
      if (frameId == "TXXX" && frameSize > 2) {
        val encoding = bytes[pos].toInt() and 0xFF
        val payload = decodeTextPayload(bytes, pos + 1, frameSize - 1, encoding)
        val parts = payload.split('\u0000', limit = 2)
        if (parts.size == 2) {
          val key = parts[0].trim().lowercase()
          val value = parts[1].trim()
          when (key) {
            "replaygain_track_gain" -> trackGain = parseGainDbValue(value) ?: trackGain
            "replaygain_album_gain" -> albumGain = parseGainDbValue(value) ?: albumGain
          }
        }
      }
      pos += frameSize
      if (trackGain != null && albumGain != null) break
    }
    return ReplayGainTags(trackGainDb = trackGain, albumGainDb = albumGain)
  }

  private fun parseFlacReplayGain(bytes: ByteArray): ReplayGainTags {
    var pos = 4
    var trackGain: Float? = null
    var albumGain: Float? = null
    while (pos + 4 <= bytes.size) {
      val header = bytes[pos].toInt() and 0xFF
      val isLast = (header and 0x80) != 0
      val blockType = header and 0x7F
      val length = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
        ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
        (bytes[pos + 3].toInt() and 0xFF)
      pos += 4
      if (pos + length > bytes.size) break
      if (blockType == 4 && length >= 8) {
        var cPos = pos
        val vendorLen = readIntLe(bytes, cPos)
        cPos += 4 + vendorLen.coerceAtLeast(0)
        if (cPos + 4 <= pos + length) {
          val commentCount = readIntLe(bytes, cPos).coerceIn(0, 512)
          cPos += 4
          for (i in 0 until commentCount) {
            if (cPos + 4 > pos + length) break
            val commentLen = readIntLe(bytes, cPos)
            cPos += 4
            if (commentLen <= 0 || cPos + commentLen > pos + length) break
            val comment = String(bytes, cPos, commentLen, StandardCharsets.UTF_8)
            cPos += commentLen
            val eqIdx = comment.indexOf('=')
            if (eqIdx > 0) {
              val k = comment.substring(0, eqIdx).trim().lowercase()
              val v = comment.substring(eqIdx + 1).trim()
              when (k) {
                "replaygain_track_gain" -> trackGain = parseGainDbValue(v) ?: trackGain
                "replaygain_album_gain" -> albumGain = parseGainDbValue(v) ?: albumGain
              }
            }
          }
        }
        break
      }
      pos += length
      if (isLast) break
    }
    return ReplayGainTags(trackGainDb = trackGain, albumGainDb = albumGain)
  }

  private fun parseAsciiTagFallback(bytes: ByteArray): ReplayGainTags {
    val text = String(bytes, StandardCharsets.ISO_8859_1)
    val trackRegex = Regex("""replaygain_track_gain[\u0000=:\s]+([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
    val albumRegex = Regex("""replaygain_album_gain[\u0000=:\s]+([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
    val track = trackRegex.find(text)?.groupValues?.getOrNull(1)?.toFloatOrNull()
    val album = albumRegex.find(text)?.groupValues?.getOrNull(1)?.toFloatOrNull()
    return ReplayGainTags(trackGainDb = track, albumGainDb = album)
  }

  private fun decodeTextPayload(bytes: ByteArray, offset: Int, len: Int, encoding: Int): String {
    if (len <= 0) return ""
    return when (encoding) {
      0 -> String(bytes, offset, len, StandardCharsets.ISO_8859_1)
      1 -> String(bytes, offset, len, StandardCharsets.UTF_16)
      2 -> String(bytes, offset, len, StandardCharsets.UTF_16BE)
      else -> String(bytes, offset, len, StandardCharsets.UTF_8)
    }
  }

  private fun readIntLe(bytes: ByteArray, pos: Int): Int {
    if (pos + 4 > bytes.size) return 0
    return (bytes[pos].toInt() and 0xFF) or
      ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
      ((bytes[pos + 2].toInt() and 0xFF) shl 16) or
      ((bytes[pos + 3].toInt() and 0xFF) shl 24)
  }

  private fun readUpTo(stream: InputStream, maxBytes: Int): ByteArray {
    val buf = ByteArray(maxBytes)
    var total = 0
    while (total < maxBytes) {
      val read = stream.read(buf, total, maxBytes - total)
      if (read <= 0) break
      total += read
    }
    return if (total == maxBytes) buf else buf.copyOf(total)
  }
}
