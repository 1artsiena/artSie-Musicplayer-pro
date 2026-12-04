package com.example.player.midi

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

sealed interface MidiCommand {
  data class NoteOn(val channel: Int, val note: Int, val velocity: Int) : MidiCommand
  data class NoteOff(val channel: Int, val note: Int) : MidiCommand
  data class ProgramChange(val channel: Int, val program: Int) : MidiCommand
  data class ControlChange(val channel: Int, val controller: Int, val value: Int) : MidiCommand
  data class PitchBend(val channel: Int, val value14Bit: Int) : MidiCommand
}

data class MidiEvent(
  val timeMs: Long,
  val command: MidiCommand
)

data class MidiSong(
  val durationMs: Long,
  val events: List<MidiEvent>
)

object MidiParser {

  private data class RawTrackEvent(
    val tick: Long,
    val seqOrder: Int,
    val tempoUsPerQuarter: Long? = null,
    val command: MidiCommand? = null,
    val metaType: Int = -1,
    val metaBytes: ByteArray? = null
  )

  private data class TempoPoint(
    val tick: Long,
    val cumulativeUs: Long,
    val usPerQuarter: Long
  )

  private data class ParsedRawSequence(
    val isSmpte: Boolean,
    val ticksPerQuarter: Int,
    val smpteUsPerTick: Double,
    val maxTick: Long,
    val rawEvents: List<RawTrackEvent>,
    val tempoMap: List<TempoPoint>
  ) {
    fun tickToMs(tick: Long): Long {
      if (isSmpte) {
        return ((tick * smpteUsPerTick) / 1000.0).toLong().coerceAtLeast(0L)
      }
      var lo = 0
      var hi = tempoMap.lastIndex
      var idx = 0
      while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (tempoMap[mid].tick <= tick) {
          idx = mid
          lo = mid + 1
        } else {
          hi = mid - 1
        }
      }
      val tp = tempoMap[idx]
      val totalUs = tp.cumulativeUs + ((tick - tp.tick).coerceAtLeast(0L) * tp.usPerQuarter) / ticksPerQuarter
      return (totalUs / 1000L).coerceAtLeast(0L)
    }
  }

  fun isValidMidiHeader(bytes: ByteArray): Boolean {
    return bytes.size >= 14 &&
      bytes[0] == 'M'.code.toByte() &&
      bytes[1] == 'T'.code.toByte() &&
      bytes[2] == 'h'.code.toByte() &&
      bytes[3] == 'd'.code.toByte()
  }

  fun parseFile(file: File): MidiSong? {
    if (!file.exists() || !file.isFile) return null
    return runCatching {
      parse(file.readBytes())
    }.getOrNull()
  }

  fun extractSyncedLyricsAsLrc(file: File): String {
    if (!file.exists() || !file.isFile) return ""
    return runCatching {
      extractSyncedLyricsAsLrc(file.readBytes())
    }.getOrDefault("")
  }

  fun extractSyncedLyricsAsLrc(bytes: ByteArray): String {
    val parsed = parseRawSequence(bytes, collectChannelEvents = false, collectTextEvents = true) ?: return ""
    val decodedAll = parsed.rawEvents.mapNotNull { ev ->
      val raw = ev.metaBytes ?: return@mapNotNull null
      val text = decodeMidiText(raw)
      if (text.isEmpty()) return@mapNotNull null
      Triple(parsed.tickToMs(ev.tick), ev.metaType, text)
    }
    if (decodedAll.isEmpty()) return ""

    val lyricEvents = decodedAll.filter { it.second == 0x05 && it.third.replace("\u0000", "").isNotEmpty() }
    val selectedTokens: List<Pair<Long, String>> = if (lyricEvents.any { it.third.trim().isNotEmpty() }) {
      lyricEvents.map { it.first to it.third }
    } else {
      val textEvents = decodedAll.filter { it.second == 0x01 }
      val hasKarHeader = textEvents.any {
        val t = it.third.trimStart()
        t.startsWith("@K", ignoreCase = true) ||
          t.startsWith("@L", ignoreCase = true) ||
          t.startsWith("@T", ignoreCase = true)
      }
      val nonHeader = textEvents.filter { (_, _, rawText) ->
        val trimmed = rawText.trim()
        trimmed.isNotEmpty() &&
          !trimmed.startsWith("@") &&
          !(trimmed.length > 10 && NON_LYRIC_HEADER_REGEX.containsMatchIn(trimmed))
      }
      val hasDelimiters = nonHeader.any { (_, _, txt) ->
        txt.contains('/') || txt.contains('\\') || txt.contains('\n') || txt.contains('\r')
      }
      val hasTimedSpread = nonHeader.count { it.first > 0L } >= 4
      if (nonHeader.isNotEmpty() && (hasKarHeader || hasDelimiters || hasTimedSpread)) {
        nonHeader.map { it.first to it.third }
      } else {
        emptyList()
      }
    }

    if (selectedTokens.isEmpty()) return ""
    return buildLrcFromTimedTokens(selectedTokens)
  }

  fun parse(bytes: ByteArray): MidiSong? {
    val parsed = parseRawSequence(bytes, collectChannelEvents = true, collectTextEvents = false) ?: return null
    val timedEvents = ArrayList<MidiEvent>(parsed.rawEvents.size)
    for (raw in parsed.rawEvents) {
      val cmd = raw.command ?: continue
      timedEvents.add(MidiEvent(timeMs = parsed.tickToMs(raw.tick), command = cmd))
    }
    val lastNoteMs = timedEvents.lastOrNull()?.timeMs ?: 0L
    val totalDurationMs = maxOf(lastNoteMs, parsed.tickToMs(parsed.maxTick)).coerceAtLeast(0L)
    return MidiSong(durationMs = totalDurationMs, events = timedEvents)
  }

  private fun parseRawSequence(
    bytes: ByteArray,
    collectChannelEvents: Boolean,
    collectTextEvents: Boolean
  ): ParsedRawSequence? {
    if (!isValidMidiHeader(bytes)) return null
    val reader = ByteReader(bytes)
    reader.skip(4) // MThd
    val headerLen = reader.readInt32().coerceAtLeast(6)
    val format = reader.readUInt16()
    val trackCount = reader.readUInt16()
    val division = reader.readUInt16()
    if (headerLen > 6) {
      reader.skip(headerLen - 6)
    }

    val isSmpte = (division and 0x8000) != 0
    val ticksPerQuarter = if (!isSmpte) (division and 0x7FFF).coerceAtLeast(1) else 480
    val smpteUsPerTick = if (isSmpte) {
      val rawFrames = -(((division ushr 8) and 0xFF).toByte().toInt())
      val fps = when (rawFrames) {
        29 -> 29.97
        24, 25, 30 -> rawFrames.toDouble()
        else -> 25.0
      }
      val ticksPerFrame = (division and 0xFF).coerceAtLeast(1)
      1_000_000.0 / (fps * ticksPerFrame)
    } else {
      0.0
    }

    val allRawEvents = ArrayList<RawTrackEvent>(if (collectChannelEvents) 2048 else 256)
    var maxTick = 0L
    var seqCounter = 0

    for (t in 0 until trackCount) {
      if (reader.remaining() < 8) break
      val tag = reader.readAscii(4)
      val chunkLen = reader.readInt32().coerceAtLeast(0)
      val chunkEnd = (reader.pos + chunkLen).coerceAtMost(bytes.size)
      if (tag != "MTrk") {
        reader.pos = chunkEnd
        continue
      }

      var tick = 0L
      var runningStatus = 0
      val trackTickOffset = if (format == 2 && t > 0) maxTick + ticksPerQuarter else 0L

      while (reader.pos < chunkEnd) {
        val delta = reader.readVlq(chunkEnd)
        tick += delta
        val absTick = trackTickOffset + tick
        if (absTick > maxTick) maxTick = absTick
        if (reader.pos >= chunkEnd) break

        var status = reader.peekUInt8()
        if (status < 0x80) {
          if (runningStatus < 0x80) {
            reader.pos = chunkEnd
            break
          }
          status = runningStatus
        } else {
          reader.readUInt8()
          runningStatus = if (status < 0xF0) status else 0
        }

        when {
          status == 0xFF -> {
            if (reader.pos >= chunkEnd) break
            val metaType = reader.readUInt8()
            val len = reader.readVlq(chunkEnd).toInt().coerceAtLeast(0)
            val dataEnd = (reader.pos + len).coerceAtMost(chunkEnd)
            val payloadLen = (dataEnd - reader.pos).coerceAtLeast(0)
            if (metaType == 0x51 && payloadLen >= 3) {
              val b0 = reader.readUInt8()
              val b1 = reader.readUInt8()
              val b2 = reader.readUInt8()
              val tempoUs = ((b0 shl 16) or (b1 shl 8) or b2).toLong().coerceIn(50_000L, 4_000_000L)
              allRawEvents.add(
                RawTrackEvent(
                  tick = absTick,
                  seqOrder = seqCounter++,
                  tempoUsPerQuarter = tempoUs
                )
              )
            } else if (collectTextEvents && (metaType == 0x05 || metaType == 0x01) && payloadLen > 0) {
              val metaBytes = bytes.copyOfRange(reader.pos, dataEnd)
              allRawEvents.add(
                RawTrackEvent(
                  tick = absTick,
                  seqOrder = seqCounter++,
                  metaType = metaType,
                  metaBytes = metaBytes
                )
              )
            }
            reader.pos = dataEnd
            if (metaType == 0x2F) break
          }

          status == 0xF0 || status == 0xF7 -> {
            val len = reader.readVlq(chunkEnd).toInt().coerceAtLeast(0)
            reader.pos = (reader.pos + len).coerceAtMost(chunkEnd)
          }

          status >= 0xF0 -> {
            val skipBytes = when (status) {
              0xF1, 0xF3 -> 1
              0xF2 -> 2
              else -> 0
            }
            reader.pos = (reader.pos + skipBytes).coerceAtMost(chunkEnd)
          }

          else -> {
            val type = status and 0xF0
            val channel = status and 0x0F
            when (type) {
              0x80 -> {
                if (reader.pos + 2 > chunkEnd) break
                val note = reader.readUInt8() and 0x7F
                reader.readUInt8()
                if (collectChannelEvents) {
                  allRawEvents.add(RawTrackEvent(absTick, seqCounter++, command = MidiCommand.NoteOff(channel, note)))
                }
              }
              0x90 -> {
                if (reader.pos + 2 > chunkEnd) break
                val note = reader.readUInt8() and 0x7F
                val vel = reader.readUInt8() and 0x7F
                if (collectChannelEvents) {
                  val cmd = if (vel == 0) MidiCommand.NoteOff(channel, note) else MidiCommand.NoteOn(channel, note, vel)
                  allRawEvents.add(RawTrackEvent(absTick, seqCounter++, command = cmd))
                }
              }
              0xA0 -> {
                if (reader.pos + 2 > chunkEnd) break
                reader.skip(2)
              }
              0xB0 -> {
                if (reader.pos + 2 > chunkEnd) break
                val cc = reader.readUInt8() and 0x7F
                val value = reader.readUInt8() and 0x7F
                if (collectChannelEvents) {
                  allRawEvents.add(RawTrackEvent(absTick, seqCounter++, command = MidiCommand.ControlChange(channel, cc, value)))
                }
              }
              0xC0 -> {
                if (reader.pos + 1 > chunkEnd) break
                val program = reader.readUInt8() and 0x7F
                if (collectChannelEvents) {
                  allRawEvents.add(RawTrackEvent(absTick, seqCounter++, command = MidiCommand.ProgramChange(channel, program)))
                }
              }
              0xD0 -> {
                if (reader.pos + 1 > chunkEnd) break
                reader.skip(1)
              }
              0xE0 -> {
                if (reader.pos + 2 > chunkEnd) break
                val lsb = reader.readUInt8() and 0x7F
                val msb = reader.readUInt8() and 0x7F
                if (collectChannelEvents) {
                  val bend14 = (msb shl 7) or lsb
                  allRawEvents.add(RawTrackEvent(absTick, seqCounter++, command = MidiCommand.PitchBend(channel, bend14)))
                }
              }
            }
          }
        }
      }
      reader.pos = chunkEnd
    }

    if (allRawEvents.isEmpty() && maxTick == 0L) return null

    allRawEvents.sortWith(compareBy<RawTrackEvent> { it.tick }.thenBy { it.seqOrder })

    val tempoMap = ArrayList<TempoPoint>()
    var curTick = 0L
    var curUs = 0L
    var curTempoUs = 500_000L
    tempoMap.add(TempoPoint(tick = 0L, cumulativeUs = 0L, usPerQuarter = curTempoUs))

    if (!isSmpte) {
      for (ev in allRawEvents) {
        val newTempo = ev.tempoUsPerQuarter ?: continue
        val deltaTicks = (ev.tick - curTick).coerceAtLeast(0L)
        curUs += (deltaTicks * curTempoUs) / ticksPerQuarter
        curTick = ev.tick
        curTempoUs = newTempo
        tempoMap.add(TempoPoint(tick = curTick, cumulativeUs = curUs, usPerQuarter = curTempoUs))
      }
    }

    return ParsedRawSequence(
      isSmpte = isSmpte,
      ticksPerQuarter = ticksPerQuarter,
      smpteUsPerTick = smpteUsPerTick,
      maxTick = maxTick,
      rawEvents = allRawEvents,
      tempoMap = tempoMap
    )
  }

  private fun decodeMidiText(raw: ByteArray): String {
    if (raw.isEmpty()) return ""
    val zeroIdx = raw.indexOf(0.toByte())
    val slice = if (zeroIdx >= 0) raw.copyOf(zeroIdx) else raw
    if (slice.isEmpty()) return ""
    val utf8 = runCatching {
      Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(slice))
        .toString()
    }.getOrNull()
    if (utf8 != null) return utf8
    val fallbackCharset = runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)
    return String(slice, fallbackCharset)
  }

  private fun buildLrcFromTimedTokens(tokens: List<Pair<Long, String>>): String {
    val linesOut = ArrayList<String>()
    val currentLine = ArrayList<Pair<Long, String>>()

    fun flushLine() {
      if (currentLine.isEmpty()) return
      val cleaned = currentLine.mapIndexed { idx, (ms, txt) ->
        var s = txt
        if (idx == 0) s = s.trimStart()
        if (idx == currentLine.lastIndex) s = s.trimEnd()
        ms to s
      }.filter { it.second.isNotEmpty() }
      currentLine.clear()
      if (cleaned.isEmpty() || cleaned.all { it.second.isBlank() }) return

      val joinedText = cleaned.joinToString("") { it.second }.trim()
      val withoutDuetTag = joinedText.replace(LEADING_DUET_TAG_STRIP_REGEX, "").trim()
      val startMs = cleaned.first().first
      if (isMidiMetadataOrHeaderLine(withoutDuetTag, startMs)) return

      val sb = StringBuilder()
      sb.append('[').append(formatLrcTime(startMs)).append(']')
      var lastTaggedMs = startMs
      cleaned.forEachIndexed { idx, (ms, txt) ->
        if (idx == 0) {
          sb.append(txt)
        } else {
          val leadingSpaces = txt.takeWhile { it == ' ' || it == '\t' }
          val body = txt.substring(leadingSpaces.length)
          if (leadingSpaces.isNotEmpty()) sb.append(leadingSpaces)
          if (body.isNotEmpty()) {
            if (ms > lastTaggedMs) {
              sb.append('<').append(formatLrcTime(ms)).append('>')
              lastTaggedMs = ms
            }
            sb.append(body)
          }
        }
      }
      val lineStr = sb.toString().trim()
      if (lineStr.isNotEmpty()) linesOut.add(lineStr)
    }

    for ((timeMs, rawText) in tokens) {
      val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
      var segmentStart = 0
      for (i in normalized.indices) {
        val ch = normalized[i]
        if (ch == '\n' || ch == '/' || ch == '\\') {
          val part = normalized.substring(segmentStart, i)
          if (part.isNotEmpty()) {
            currentLine.add(timeMs to part)
          }
          flushLine()
          segmentStart = i + 1
        }
      }
      val tail = normalized.substring(segmentStart)
      if (tail.isNotEmpty()) {
        if (currentLine.isNotEmpty()) {
          val prev = currentLine.last()
          val gapMs = (timeMs - prev.first).coerceAtLeast(0L)
          val lineLen = currentLine.sumOf { it.second.length }
          val prevMultiWord = prev.second.trim().contains(' ')
          val prevEndsSpace = prev.second.endsWith(' ') || prev.second.endsWith('\t')
          val tailStartsSpace = tail.startsWith(' ') || tail.startsWith('\t')
          val currentOnlyDuetTag = currentLine.size == 1 &&
            STANDALONE_DUET_TAG_REGEX.matches(currentLine[0].second.trim())
          val shouldSplit = !currentOnlyDuetTag && (
            gapMs >= 2500L ||
            (prevMultiWord && !prevEndsSpace && gapMs >= 900L) ||
            (lineLen >= 56 && (prevEndsSpace || tailStartsSpace))
          )
          if (shouldSplit) {
            flushLine()
          }
        }
        currentLine.add(timeMs to tail)
      }
    }
    flushLine()
    return linesOut.joinToString("\n")
  }

  private fun formatLrcTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val centis = (safeMs % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
  }

  private fun isMidiMetadataOrHeaderLine(text: String, timeMs: Long): Boolean {
    if (text.isBlank()) return true
    if (KAR_HEADER_TAG_REGEX.containsMatchIn(text)) return true
    if (LRC_INLINE_META_REGEX.containsMatchIn(text)) return true
    if (NON_LYRIC_HEADER_REGEX.containsMatchIn(text)) return true
    if (timeMs <= 20_000L && EARLY_CREDIT_LINE_REGEX.containsMatchIn(text)) return true
    return false
  }

  private val STANDALONE_DUET_TAG_REGEX = Regex(
    """^(?:\[(?:v1|v2|both|duet|all|p1|p2|p3|p4):?]|(?:v1|v2|both|duet|all|p1|p2|p3|p4):)$""",
    RegexOption.IGNORE_CASE
  )

  private val LEADING_DUET_TAG_STRIP_REGEX = Regex(
    """^(?:\[(?:v1|v2|both|duet|all|p1|p2|p3|p4):?]|(?:v1|v2|both|duet|all|p1|p2|p3|p4):)\s*""",
    RegexOption.IGNORE_CASE
  )

  private val KAR_HEADER_TAG_REGEX = Regex(
    """^@(?:KMIDI|[KLTVIWP](?=[A-Z0-9\s:_\-]|$))"""
  )

  private val LRC_INLINE_META_REGEX = Regex(
    """^\[(?:ti|ar|al|by|offset|length|re|ve|title|artist|singer|singers|album|au|author|composer|lyricist|karaoke|la|lang|total|version|tool):.*]$""",
    RegexOption.IGNORE_CASE
  )

  private val EARLY_CREDIT_LINE_REGEX = Regex(
    """^(?:\(?by\s+[^,]+|\w+\s+by\s*[:\-]\s*.+)$""",
    RegexOption.IGNORE_CASE
  )

  private val NON_LYRIC_HEADER_REGEX = Regex(
    """^(?:copyright|\(c\)|sequenced\s+by|created\s+by|made\s+by|karaoke\s+by|performed\s+by|sung\s+by|arranged\s+by|composed\s+by|lyrics\s+by|music\s+by|http://|https://|midi\s+file|track\s+\d+|(?:song\s*title|title|song|artist|artists|singer|singers|vocalist|performer|original\s+artist|original\s+singer|album|composer|lyricist)\s*[:=\-])""",
    RegexOption.IGNORE_CASE
  )

  private class ByteReader(private val data: ByteArray) {
    var pos: Int = 0

    fun remaining(): Int = (data.size - pos).coerceAtLeast(0)

    fun skip(count: Int) {
      pos = (pos + count).coerceAtMost(data.size)
    }

    fun peekUInt8(): Int = if (pos < data.size) (data[pos].toInt() and 0xFF) else 0

    fun readUInt8(): Int = if (pos < data.size) (data[pos++].toInt() and 0xFF) else 0

    fun readUInt16(): Int {
      val hi = readUInt8()
      val lo = readUInt8()
      return (hi shl 8) or lo
    }

    fun readInt32(): Int {
      val b0 = readUInt8()
      val b1 = readUInt8()
      val b2 = readUInt8()
      val b3 = readUInt8()
      return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
    }

    fun readAscii(len: Int): String {
      val actual = len.coerceAtMost(remaining())
      val str = String(data, pos, actual, Charsets.US_ASCII)
      pos += actual
      return str
    }

    fun readVlq(limit: Int): Long {
      var value = 0L
      var count = 0
      while (pos < limit && count < 4) {
        val b = readUInt8()
        value = (value shl 7) or (b and 0x7F).toLong()
        count++
        if ((b and 0x80) == 0) break
      }
      return value
    }
  }
}
