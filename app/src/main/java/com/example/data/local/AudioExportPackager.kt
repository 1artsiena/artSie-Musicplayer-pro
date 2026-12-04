package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.model.AttachedMidi
import com.example.model.Track
import com.example.player.midi.MidiParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min

enum class ExportContainerKind {
  EMBEDDED_MP3,
  EMBEDDED_FLAC,
  EMBEDDED_WAV,
  ZIP_BUNDLE
}

data class ExportSuggestion(
  val kind: ExportContainerKind,
  val suggestedFileName: String,
  val mimeType: String,
  val summaryLabel: String
)

data class TrackExportDraft(
  val track: Track,
  val title: String,
  val artist: String,
  val album: String,
  val lyrics: String,
  val midi: AttachedMidi?
)

data class EmbeddedExtras(
  val lyrics: String = "",
  val midiBytes: ByteArray? = null,
  val midiFileName: String? = null
)

object AudioExportPackager {

  private const val MIDI_GEOB_DESCRIPTION = "ArtMusicCompanionMIDI"
  private const val MIDI_MIME_PRIMARY = "audio/midi"
  private const val FLAC_MIDI_B64_KEY = "ARTMUSIC_MIDI_B64"
  private const val FLAC_MIDI_NAME_KEY = "ARTMUSIC_MIDI_NAME"
  private const val MAX_ID3_TAG_SCAN_BYTES = 8 * 1024 * 1024

  fun buildSuggestion(draft: TrackExportDraft): ExportSuggestion {
    val ext = draft.track.fileName.substringAfterLast('.', "").lowercase()
    val cleanTitle = sanitizeFileComponent(draft.title.ifBlank { draft.track.title }.ifBlank { "Track" })
    val rawArtist = draft.artist.ifBlank { draft.track.artist }.trim()
    val cleanArtist = if (rawArtist.isNotBlank() && !rawArtist.equals("Unknown Artist", ignoreCase = true)) {
      sanitizeFileComponent(rawArtist)
    } else {
      ""
    }
    val baseName = if (cleanArtist.isNotEmpty()) "$cleanTitle - $cleanArtist" else cleanTitle

    return when (ext) {
      "mp3" -> ExportSuggestion(
        kind = ExportContainerKind.EMBEDDED_MP3,
        suggestedFileName = "$baseName.mp3",
        mimeType = "audio/mpeg",
        summaryLabel = "MP3 copy with embedded tags, lyrics & MIDI"
      )
      "flac" -> ExportSuggestion(
        kind = ExportContainerKind.EMBEDDED_FLAC,
        suggestedFileName = "$baseName.flac",
        mimeType = "audio/flac",
        summaryLabel = "FLAC copy with embedded tags, lyrics & MIDI"
      )
      "wav" -> ExportSuggestion(
        kind = ExportContainerKind.EMBEDDED_WAV,
        suggestedFileName = "$baseName.wav",
        mimeType = "audio/wav",
        summaryLabel = "WAV copy with embedded tags, lyrics & MIDI"
      )
      else -> ExportSuggestion(
        kind = ExportContainerKind.ZIP_BUNDLE,
        suggestedFileName = "$baseName.zip",
        mimeType = "application/zip",
        summaryLabel = "ZIP bundle keeping original ${ext.uppercase().ifBlank { "audio" }} + .LRC + .MID safe"
      )
    }
  }

  private fun sanitizeFileComponent(value: String): String {
    return value
      .replace(Regex("""[\\/:*?"<>|\r\n\t]+"""), "_")
      .trim()
      .trim('.')
      .take(90)
      .ifBlank { "Track" }
  }

  fun exportToStream(
    draft: TrackExportDraft,
    midiBytes: ByteArray?,
    openSourceStream: () -> InputStream?,
    output: OutputStream,
    stagingDir: File
  ): ExportSuggestion {
    val suggestion = buildSuggestion(draft)
    val validMidi = midiBytes?.takeIf { MidiParser.isValidMidiHeader(it) }
    val midiName = draft.midi?.displayName
      ?.takeIf { it.isNotBlank() }
      ?.let { sanitizeFileComponent(it) }
      ?.let { if (it.endsWith(".mid", true) || it.endsWith(".midi", true)) it else "$it.mid" }
      ?: "companion.mid"

    val cleanTitle = draft.title.ifBlank { draft.track.title }
    val cleanArtist = draft.artist.ifBlank { "Unknown Artist" }
    val cleanAlbum = draft.album.ifBlank { "Single / Unknown Album" }
    val cleanLyrics = draft.lyrics.trim()

    return when (suggestion.kind) {
      ExportContainerKind.EMBEDDED_MP3 -> {
        val tempFile = File.createTempFile("export_src_", ".mp3", stagingDir)
        try {
          openSourceStream()?.use { input ->
            tempFile.outputStream().use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
          } ?: error("Source audio stream unavailable")
          writeMp3File(tempFile, output, cleanTitle, cleanArtist, cleanAlbum, cleanLyrics, validMidi, midiName)
          suggestion
        } finally {
          tempFile.delete()
        }
      }

      ExportContainerKind.EMBEDDED_FLAC -> {
        val tempFile = File.createTempFile("export_src_", ".flac", stagingDir)
        try {
          openSourceStream()?.use { input ->
            tempFile.outputStream().use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
          } ?: error("Source audio stream unavailable")
          if (!tryWriteFlacFile(tempFile, output, cleanTitle, cleanArtist, cleanAlbum, cleanLyrics, validMidi, midiName)) {
            writeZipBundleFromFile(tempFile, draft.track.fileName, output, cleanTitle, cleanArtist, cleanAlbum, cleanLyrics, validMidi, midiName)
          }
          suggestion
        } finally {
          tempFile.delete()
        }
      }

      ExportContainerKind.EMBEDDED_WAV -> {
        val tempFile = File.createTempFile("export_src_", ".wav", stagingDir)
        try {
          openSourceStream()?.use { input ->
            tempFile.outputStream().use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
          } ?: error("Source audio stream unavailable")
          if (!tryWriteWavFile(tempFile, output, cleanTitle, cleanArtist, cleanAlbum, cleanLyrics, validMidi, midiName)) {
            writeZipBundleFromFile(tempFile, draft.track.fileName, output, cleanTitle, cleanArtist, cleanAlbum, cleanLyrics, validMidi, midiName)
          }
          suggestion
        } finally {
          tempFile.delete()
        }
      }

      ExportContainerKind.ZIP_BUNDLE -> {
        openSourceStream()?.use { input ->
          writeZipBundleFromStream(
            audioInput = input,
            audioFileName = draft.track.fileName.ifBlank { "audio.bin" },
            output = output,
            title = cleanTitle,
            artist = cleanArtist,
            album = cleanAlbum,
            lyrics = cleanLyrics,
            midiBytes = validMidi,
            midiFileName = midiName
          )
        } ?: error("Source audio stream unavailable")
        suggestion
      }
    }
  }

  // ---------------------------------------------------------------------------
  // MP3 (ID3v2.3) Writer
  // ---------------------------------------------------------------------------

  internal fun writeMp3File(
    sourceFile: File,
    output: OutputStream,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String
  ) {
    val fileLen = sourceFile.length()
    var audioStart = 0L
    val preservedFrames = mutableListOf<Pair<String, ByteArray>>()

    sourceFile.inputStream().use { ins ->
      val hdr = ByteArray(10)
      if (ins.read(hdr) == 10 &&
        hdr[0] == 'I'.code.toByte() &&
        hdr[1] == 'D'.code.toByte() &&
        hdr[2] == '3'.code.toByte()
      ) {
        val major = hdr[3].toInt() and 0xFF
        val flags = hdr[5].toInt() and 0xFF
        val tagSize = readSynchsafeInt(hdr, 6)
        val hasFooter = (major == 4) && ((flags and 0x10) != 0)
        audioStart = (10L + tagSize + (if (hasFooter) 10L else 0L)).coerceAtMost(fileLen)
        val scanLen = min(tagSize, MAX_ID3_TAG_SCAN_BYTES)
        if (scanLen > 0 && (flags and 0x80) == 0) {
          val tagBody = ByteArray(scanLen)
          val read = readFully(ins, tagBody, scanLen)
          if (read > 0) {
            preservedFrames.addAll(extractPreservedId3v2Frames(tagBody, read, major, flags))
          }
        }
      }
    }

    // Check trailing ID3v1 (128 bytes starting with "TAG") so stale tags aren't left behind
    var audioEnd = fileLen
    if (fileLen - audioStart >= 128L) {
      val tail = ByteArray(3)
      sourceFile.inputStream().use { ins ->
        skipFully(ins, fileLen - 128L)
        if (readFully(ins, tail, 3) == 3 &&
          tail[0] == 'T'.code.toByte() &&
          tail[1] == 'A'.code.toByte() &&
          tail[2] == 'G'.code.toByte()
        ) {
          audioEnd = fileLen - 128L
        }
      }
    }

    val newTag = buildId3v23Tag(
      title = title,
      artist = artist,
      album = album,
      lyrics = lyrics,
      midiBytes = midiBytes,
      midiFileName = midiFileName,
      preservedFrames = preservedFrames
    )
    output.write(newTag)

    sourceFile.inputStream().use { ins ->
      skipFully(ins, audioStart)
      copyExactBytes(ins, output, (audioEnd - audioStart).coerceAtLeast(0L))
    }
  }

  private fun extractPreservedId3v2Frames(
    tagBody: ByteArray,
    bodyLen: Int,
    majorVersion: Int,
    flags: Int
  ): List<Pair<String, ByteArray>> {
    if (majorVersion !in 3..4) return emptyList()
    var pos = 0
    // Skip extended header if present (bit 6)
    if ((flags and 0x40) != 0 && bodyLen >= 4) {
      val extSize = if (majorVersion == 4) {
        readSynchsafeInt(tagBody, 0)
      } else {
        readInt32Be(tagBody, 0) + 4
      }
      if (extSize in 4..bodyLen) pos = extSize
    }

    val result = mutableListOf<Pair<String, ByteArray>>()
    val replacedIds = setOf("TIT2", "TPE1", "TALB", "USLT", "SYLT")

    while (pos + 10 <= bodyLen) {
      val frameId = String(tagBody, pos, 4, Charsets.ISO_8859_1)
      if (frameId.all { it == '\u0000' }) break
      val frameSize = if (majorVersion == 4) {
        readSynchsafeInt(tagBody, pos + 4)
      } else {
        readInt32Be(tagBody, pos + 4)
      }
      if (frameSize <= 0 || pos + 10 + frameSize > bodyLen) break
      val frameFlags = ((tagBody[pos + 8].toInt() and 0xFF) shl 8) or (tagBody[pos + 9].toInt() and 0xFF)
      val payload = tagBody.copyOfRange(pos + 10, pos + 10 + frameSize)
      pos += 10 + frameSize

      // Skip compressed/encrypted/unsynced v2.4 individual frames to avoid corrupting headers
      val hasUnsupportedFlag = (frameFlags and 0x000E) != 0
      if (hasUnsupportedFlag) continue
      if (frameId in replacedIds) continue

      if (frameId == "GEOB") {
        val parsed = parseGeobPayload(payload)
        if (parsed != null && isMidiGeob(parsed)) {
          continue // replace with our new MIDI GEOB
        }
      }

      val normalizedPayload = if (majorVersion == 4 && frameId == "APIC") {
        normalizeApicForId3v23(payload)
      } else {
        payload
      }
      if (frameId.all { it in 'A'..'Z' || it in '0'..'9' }) {
        result.add(frameId to normalizedPayload)
      }
    }
    return result
  }

  private fun normalizeApicForId3v23(payload: ByteArray): ByteArray {
    if (payload.isEmpty()) return payload
    val encoding = payload[0].toInt() and 0xFF
    if (encoding != 3) return payload
    var cursor = 1
    while (cursor < payload.size && payload[cursor] != 0.toByte()) cursor++
    if (cursor >= payload.size - 1) return payload
    val mimeEnd = cursor
    val picTypeIdx = mimeEnd + 1
    if (picTypeIdx >= payload.size) return payload
    var descStart = picTypeIdx + 1
    var descEnd = descStart
    while (descEnd < payload.size && payload[descEnd] != 0.toByte()) descEnd++
    if (descEnd >= payload.size) return payload
    val descUtf8 = String(payload, descStart, descEnd - descStart, Charsets.UTF_8)
    val picDataStart = descEnd + 1

    val out = ByteArrayOutputStream()
    out.write(1) // UTF-16 with BOM for ID3v2.3
    out.write(payload, 1, mimeEnd - 1)
    out.write(0) // mime null
    out.write(payload[picTypeIdx].toInt() and 0xFF)
    out.write(0xFF)
    out.write(0xFE)
    out.write(descUtf8.toByteArray(Charsets.UTF_16LE))
    out.write(0)
    out.write(0)
    out.write(payload, picDataStart, payload.size - picDataStart)
    return out.toByteArray()
  }

  internal fun buildId3v23Tag(
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String,
    preservedFrames: List<Pair<String, ByteArray>> = emptyList()
  ): ByteArray {
    val framesOut = ByteArrayOutputStream()

    if (title.isNotBlank()) writeId3v23Frame(framesOut, "TIT2", encodeUtf16FrameText(title))
    if (artist.isNotBlank()) writeId3v23Frame(framesOut, "TPE1", encodeUtf16FrameText(artist))
    if (album.isNotBlank()) writeId3v23Frame(framesOut, "TALB", encodeUtf16FrameText(album))
    if (lyrics.isNotBlank()) writeId3v23Frame(framesOut, "USLT", encodeUsltUtf16Payload(lyrics))
    if (midiBytes != null && midiBytes.isNotEmpty()) {
      writeId3v23Frame(framesOut, "GEOB", encodeGeobMidiPayload(midiFileName, midiBytes))
    }
    for ((id, payload) in preservedFrames) {
      writeId3v23Frame(framesOut, id, payload)
    }

    val body = framesOut.toByteArray()
    val header = ByteArray(10)
    header[0] = 'I'.code.toByte()
    header[1] = 'D'.code.toByte()
    header[2] = '3'.code.toByte()
    header[3] = 3 // ID3v2.3
    header[4] = 0
    header[5] = 0
    writeSynchsafeInt(header, 6, body.size)

    return ByteArray(10 + body.size).apply {
      header.copyInto(this, 0)
      body.copyInto(this, 10)
    }
  }

  private fun writeId3v23Frame(out: ByteArrayOutputStream, id: String, payload: ByteArray) {
    val idBytes = id.padEnd(4, ' ').take(4).toByteArray(Charsets.ISO_8859_1)
    out.write(idBytes)
    out.write((payload.size ushr 24) and 0xFF)
    out.write((payload.size ushr 16) and 0xFF)
    out.write((payload.size ushr 8) and 0xFF)
    out.write(payload.size and 0xFF)
    out.write(0)
    out.write(0)
    out.write(payload)
  }

  private fun encodeUtf16FrameText(text: String): ByteArray {
    val utf16 = text.toByteArray(Charsets.UTF_16LE)
    return ByteArray(3 + utf16.size).apply {
      this[0] = 1 // UTF-16 with BOM
      this[1] = 0xFF.toByte()
      this[2] = 0xFE.toByte()
      utf16.copyInto(this, 3)
    }
  }

  private fun encodeUsltUtf16Payload(lyrics: String): ByteArray {
    val utf16 = lyrics.toByteArray(Charsets.UTF_16LE)
    // encoding (1) + "eng" (3) + BOM + empty descriptor null (2) + BOM + lyrics
    val out = ByteArrayOutputStream(8 + utf16.size)
    out.write(1)
    out.write('e'.code)
    out.write('n'.code)
    out.write('g'.code)
    out.write(0xFF)
    out.write(0xFE)
    out.write(0)
    out.write(0)
    out.write(0xFF)
    out.write(0xFE)
    out.write(utf16)
    return out.toByteArray()
  }

  private fun encodeGeobMidiPayload(fileName: String, midiBytes: ByteArray): ByteArray {
    val safeName = fileName.replace(Regex("""[^\x20-\x7E]"""), "_").ifBlank { "companion.mid" }
    val out = ByteArrayOutputStream(40 + safeName.length + midiBytes.size)
    out.write(0) // ISO-8859-1
    out.write(MIDI_MIME_PRIMARY.toByteArray(Charsets.ISO_8859_1))
    out.write(0)
    out.write(safeName.toByteArray(Charsets.ISO_8859_1))
    out.write(0)
    out.write(MIDI_GEOB_DESCRIPTION.toByteArray(Charsets.ISO_8859_1))
    out.write(0)
    out.write(midiBytes)
    return out.toByteArray()
  }

  // ---------------------------------------------------------------------------
  // FLAC Metadata Block Writer
  // ---------------------------------------------------------------------------

  internal fun tryWriteFlacFile(
    sourceFile: File,
    output: OutputStream,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String
  ): Boolean {
    val fileLen = sourceFile.length()
    if (fileLen < 42L) return false

    sourceFile.inputStream().use { ins ->
      val magic = ByteArray(4)
      if (readFully(ins, magic, 4) != 4 || String(magic, Charsets.US_ASCII) != "fLaC") {
        return false
      }

      val preservedBlocks = mutableListOf<Pair<Int, ByteArray>>()
      val existingComments = linkedMapOf<String, String>()
      var vendor = "ArtMusic"
      var cursor = 4L

      while (cursor + 4L <= fileLen) {
        val hdr = ByteArray(4)
        if (readFully(ins, hdr, 4) != 4) return false
        cursor += 4L
        val isLast = (hdr[0].toInt() and 0x80) != 0
        val blockType = hdr[0].toInt() and 0x7F
        val blockLen = ((hdr[1].toInt() and 0xFF) shl 16) or
          ((hdr[2].toInt() and 0xFF) shl 8) or
          (hdr[3].toInt() and 0xFF)
        if (cursor + blockLen > fileLen) return false
        val blockData = ByteArray(blockLen)
        if (blockLen > 0 && readFully(ins, blockData, blockLen) != blockLen) return false
        cursor += blockLen

        when (blockType) {
          4 -> { // VORBIS_COMMENT
            val parsed = parseVorbisComments(blockData)
            if (parsed.first.isNotBlank()) vendor = parsed.first
            for ((k, v) in parsed.second) {
              existingComments[k.uppercase()] = v
            }
          }
          1 -> { /* drop padding */ }
          else -> preservedBlocks.add(blockType to blockData)
        }
        if (isLast) break
      }

      if (preservedBlocks.none { it.first == 0 }) return false // must have STREAMINFO

      existingComments.remove("TITLE")
      existingComments.remove("ARTIST")
      existingComments.remove("ALBUM")
      existingComments.remove("LYRICS")
      existingComments.remove("UNSYNCEDLYRICS")
      existingComments.remove(FLAC_MIDI_B64_KEY)
      existingComments.remove(FLAC_MIDI_NAME_KEY)

      val orderedComments = mutableListOf<Pair<String, String>>()
      if (title.isNotBlank()) orderedComments.add("TITLE" to title)
      if (artist.isNotBlank()) orderedComments.add("ARTIST" to artist)
      if (album.isNotBlank()) orderedComments.add("ALBUM" to album)
      if (lyrics.isNotBlank()) orderedComments.add("LYRICS" to lyrics)
      if (midiBytes != null && midiBytes.isNotEmpty()) {
        val b64 = encodeBase64(midiBytes)
        orderedComments.add(FLAC_MIDI_NAME_KEY to midiFileName)
        orderedComments.add(FLAC_MIDI_B64_KEY to b64)
      }
      for ((k, v) in existingComments) {
        orderedComments.add(k to v)
      }

      val vorbisBlock = buildVorbisCommentBlock(vendor, orderedComments)
      val allBlocks = preservedBlocks + (4 to vorbisBlock)

      output.write("fLaC".toByteArray(Charsets.US_ASCII))
      allBlocks.forEachIndexed { index, (type, data) ->
        val isLast = index == allBlocks.lastIndex
        val b0 = (type and 0x7F) or (if (isLast) 0x80 else 0)
        output.write(b0)
        output.write((data.size ushr 16) and 0xFF)
        output.write((data.size ushr 8) and 0xFF)
        output.write(data.size and 0xFF)
        output.write(data)
      }

      copyExactBytes(ins, output, (fileLen - cursor).coerceAtLeast(0L))
      return true
    }
  }

  private fun parseVorbisComments(block: ByteArray): Pair<String, List<Pair<String, String>>> {
    if (block.size < 8) return "" to emptyList()
    var pos = 0
    val vendorLen = readInt32Le(block, pos)
    pos += 4
    if (vendorLen < 0 || pos + vendorLen + 4 > block.size) return "" to emptyList()
    val vendor = String(block, pos, vendorLen, Charsets.UTF_8)
    pos += vendorLen
    val count = readInt32Le(block, pos).coerceIn(0, 4096)
    pos += 4
    val list = mutableListOf<Pair<String, String>>()
    repeat(count) {
      if (pos + 4 > block.size) return@repeat
      val len = readInt32Le(block, pos)
      pos += 4
      if (len < 0 || pos + len > block.size) return@repeat
      val entry = String(block, pos, len, Charsets.UTF_8)
      pos += len
      val eqIdx = entry.indexOf('=')
      if (eqIdx > 0) {
        list.add(entry.substring(0, eqIdx) to entry.substring(eqIdx + 1))
      }
    }
    return vendor to list
  }

  private fun buildVorbisCommentBlock(vendor: String, comments: List<Pair<String, String>>): ByteArray {
    val vendorBytes = vendor.toByteArray(Charsets.UTF_8)
    val out = ByteArrayOutputStream()
    writeInt32Le(out, vendorBytes.size)
    out.write(vendorBytes)
    writeInt32Le(out, comments.size)
    for ((key, value) in comments) {
      val entryBytes = "$key=$value".toByteArray(Charsets.UTF_8)
      writeInt32Le(out, entryBytes.size)
      out.write(entryBytes)
    }
    return out.toByteArray()
  }

  // ---------------------------------------------------------------------------
  // WAV (RIFF LIST/INFO + id3 ) Writer
  // ---------------------------------------------------------------------------

  internal fun tryWriteWavFile(
    sourceFile: File,
    output: OutputStream,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String
  ): Boolean {
    val fileLen = sourceFile.length()
    if (fileLen < 12L) return false

    val chunksToKeep = mutableListOf<Triple<String, Long, Long>>() // id, dataOffset, dataLen
    var preservedId3Frames = emptyList<Pair<String, ByteArray>>()

    sourceFile.inputStream().use { ins ->
      val riffHdr = ByteArray(12)
      if (readFully(ins, riffHdr, 12) != 12) return false
      if (String(riffHdr, 0, 4, Charsets.US_ASCII) != "RIFF" ||
        String(riffHdr, 8, 4, Charsets.US_ASCII) != "WAVE"
      ) {
        return false
      }

      var cursor = 12L
      while (cursor + 8L <= fileLen) {
        val cHdr = ByteArray(8)
        if (readFully(ins, cHdr, 8) != 8) break
        val chunkId = String(cHdr, 0, 4, Charsets.US_ASCII)
        val chunkLen = readUInt32Le(cHdr, 4)
        val dataOffset = cursor + 8L
        val safeLen = min(chunkLen, (fileLen - dataOffset).coerceAtLeast(0L))
        val pad = safeLen and 1L

        if (chunkId.equals("id3 ", ignoreCase = true)) {
          val readLen = min(safeLen, MAX_ID3_TAG_SCAN_BYTES.toLong()).toInt()
          if (readLen >= 10) {
            val tagBytes = ByteArray(readLen)
            readFully(ins, tagBytes, readLen)
            val skipRem = safeLen - readLen + pad
            if (skipRem > 0L) skipFully(ins, skipRem)
            if (tagBytes[0] == 'I'.code.toByte() && tagBytes[1] == 'D'.code.toByte() && tagBytes[2] == '3'.code.toByte()) {
              val major = tagBytes[3].toInt() and 0xFF
              val flags = tagBytes[5].toInt() and 0xFF
              val tSize = min(readSynchsafeInt(tagBytes, 6), readLen - 10)
              if (tSize > 0 && (flags and 0x80) == 0) {
                preservedId3Frames = extractPreservedId3v2Frames(tagBytes.copyOfRange(10, 10 + tSize), tSize, major, flags)
              }
            }
          } else {
            skipFully(ins, safeLen + pad)
          }
        } else if (chunkId == "LIST" && safeLen >= 4L && safeLen <= 256 * 1024L) {
          val listType = ByteArray(4)
          readFully(ins, listType, 4)
          skipFully(ins, safeLen - 4L + pad)
          if (String(listType, Charsets.US_ASCII) != "INFO") {
            chunksToKeep.add(Triple(chunkId, dataOffset, safeLen))
          }
        } else {
          chunksToKeep.add(Triple(chunkId, dataOffset, safeLen))
          skipFully(ins, safeLen + pad)
        }
        cursor = dataOffset + safeLen + pad
      }
    }

    if (chunksToKeep.none { it.first == "fmt " } || chunksToKeep.none { it.first == "data" }) {
      return false
    }

    val infoChunkPayload = buildWavInfoListPayload(title, artist, album)
    val id3ChunkPayload = buildId3v23Tag(
      title = title,
      artist = artist,
      album = album,
      lyrics = lyrics,
      midiBytes = midiBytes,
      midiFileName = midiFileName,
      preservedFrames = preservedId3Frames
    )

    var totalRiffPayload = 4L // "WAVE"
    for ((_, _, len) in chunksToKeep) {
      totalRiffPayload += 8L + len + (len and 1L)
    }
    totalRiffPayload += 8L + infoChunkPayload.size + (infoChunkPayload.size and 1)
    totalRiffPayload += 8L + id3ChunkPayload.size + (id3ChunkPayload.size and 1)

    output.write("RIFF".toByteArray(Charsets.US_ASCII))
    writeInt32Le(output, totalRiffPayload.toInt())
    output.write("WAVE".toByteArray(Charsets.US_ASCII))

    for ((id, dataOffset, dataLen) in chunksToKeep) {
      output.write(id.toByteArray(Charsets.US_ASCII))
      writeInt32Le(output, dataLen.toInt())
      sourceFile.inputStream().use { ins ->
        skipFully(ins, dataOffset)
        copyExactBytes(ins, output, dataLen)
      }
      if ((dataLen and 1L) != 0L) output.write(0)
    }

    output.write("LIST".toByteArray(Charsets.US_ASCII))
    writeInt32Le(output, infoChunkPayload.size)
    output.write(infoChunkPayload)
    if ((infoChunkPayload.size and 1) != 0) output.write(0)

    output.write("id3 ".toByteArray(Charsets.US_ASCII))
    writeInt32Le(output, id3ChunkPayload.size)
    output.write(id3ChunkPayload)
    if ((id3ChunkPayload.size and 1) != 0) output.write(0)

    return true
  }

  private fun buildWavInfoListPayload(title: String, artist: String, album: String): ByteArray {
    val out = ByteArrayOutputStream()
    out.write("INFO".toByteArray(Charsets.US_ASCII))
    fun addInfoTag(fourCc: String, value: String) {
      if (value.isBlank()) return
      val bytes = (value + "\u0000").toByteArray(Charsets.UTF_8)
      out.write(fourCc.toByteArray(Charsets.US_ASCII))
      writeInt32Le(out, bytes.size)
      out.write(bytes)
      if ((bytes.size and 1) != 0) out.write(0)
    }
    addInfoTag("INAM", title)
    addInfoTag("IART", artist)
    addInfoTag("IPRD", album)
    return out.toByteArray()
  }

  // ---------------------------------------------------------------------------
  // ZIP Bundle Writer (M4A / OGG / OPUS / WEBM & fallback)
  // ---------------------------------------------------------------------------

  private fun writeZipBundleFromFile(
    sourceFile: File,
    audioFileName: String,
    output: OutputStream,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String
  ) {
    sourceFile.inputStream().use { ins ->
      writeZipBundleFromStream(ins, audioFileName, output, title, artist, album, lyrics, midiBytes, midiFileName)
    }
  }

  internal fun writeZipBundleFromStream(
    audioInput: InputStream,
    audioFileName: String,
    output: OutputStream,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    midiBytes: ByteArray?,
    midiFileName: String
  ) {
    val safeAudioName = sanitizeFileComponent(audioFileName.substringBeforeLast('.', audioFileName)) +
      (audioFileName.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ".$it" } ?: "")
    val baseName = safeAudioName.substringBeforeLast('.')

    ZipOutputStream(output).use { zip ->
      zip.putNextEntry(ZipEntry(safeAudioName))
      audioInput.copyTo(zip, bufferSize = 64 * 1024)
      zip.closeEntry()

      if (lyrics.isNotBlank()) {
        zip.putNextEntry(ZipEntry("$baseName.lrc"))
        zip.write(lyrics.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
      }

      if (midiBytes != null && midiBytes.isNotEmpty()) {
        val midEntryName = if (midiFileName.equals(safeAudioName, ignoreCase = true)) {
          "$baseName.mid"
        } else {
          midiFileName
        }
        zip.putNextEntry(ZipEntry(midEntryName))
        zip.write(midiBytes)
        zip.closeEntry()
      }

      zip.putNextEntry(ZipEntry("${baseName}_metadata.txt"))
      val metaText = buildString {
        appendLine("Title: $title")
        appendLine("Artist: $artist")
        appendLine("Album: $album")
      }
      zip.write(metaText.toByteArray(Charsets.UTF_8))
      zip.closeEntry()
    }
  }

  // ---------------------------------------------------------------------------
  // Embedded Extras Reader (MP3 ID3v2 / FLAC Vorbis Comments / WAV id3 )
  // ---------------------------------------------------------------------------

  fun readEmbeddedExtras(context: Context, uri: Uri, fileName: String): EmbeddedExtras {
    return try {
      context.contentResolver.openInputStream(uri)?.use { ins ->
        readEmbeddedExtrasFromStream(ins, fileName)
      } ?: EmbeddedExtras()
    } catch (_: Exception) {
      EmbeddedExtras()
    }
  }

  internal fun readEmbeddedExtrasFromStream(ins: InputStream, fileName: String): EmbeddedExtras {
    val head = ByteArray(12)
    val headRead = readFully(ins, head, 12)
    if (headRead < 4) return EmbeddedExtras()

    // 1. ID3v2 at start (MP3)
    if (headRead >= 10 &&
      head[0] == 'I'.code.toByte() &&
      head[1] == 'D'.code.toByte() &&
      head[2] == '3'.code.toByte()
    ) {
      val major = head[3].toInt() and 0xFF
      val flags = head[5].toInt() and 0xFF
      val tagSize = readSynchsafeInt(head, 6)
      val toRead = min(tagSize, MAX_ID3_TAG_SCAN_BYTES)
      if (toRead <= 0) return EmbeddedExtras()
      val buf = ByteArray(toRead)
      // head already consumed 2 bytes beyond the 10-byte ID3 header if headRead == 12
      val already = (headRead - 10).coerceAtLeast(0).coerceAtMost(toRead)
      if (already > 0) head.copyInto(buf, 0, 10, 10 + already)
      val rest = if (toRead > already) readFully(ins, buf, toRead - already, already) else 0
      val total = already + rest
      return parseId3v2Extras(buf, total, major, flags)
    }

    // 2. FLAC metadata blocks
    if (String(head, 0, 4, Charsets.US_ASCII) == "fLaC") {
      val firstBlocks = ByteArrayOutputStream()
      firstBlocks.write(head, 4, headRead - 4)
      // Read block headers sequentially without buffering audio frames
      val combined = SequenceInputStreamHelper(firstBlocks.toByteArray(), ins)
      return parseFlacExtras(combined)
    }

    // 3. WAV RIFF chunks -> locate trailing "id3 " chunk skipping over audio "data"
    if (headRead == 12 &&
      String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
      String(head, 8, 4, Charsets.US_ASCII) == "WAVE"
    ) {
      return parseWavId3Extras(ins)
    }

    return EmbeddedExtras()
  }

  private fun parseFlacExtras(ins: InputStream): EmbeddedExtras {
    var lyrics = ""
    var midiBytes: ByteArray? = null
    var midiName: String? = null

    while (true) {
      val hdr = ByteArray(4)
      if (readFully(ins, hdr, 4) != 4) break
      val isLast = (hdr[0].toInt() and 0x80) != 0
      val blockType = hdr[0].toInt() and 0x7F
      val blockLen = ((hdr[1].toInt() and 0xFF) shl 16) or
        ((hdr[2].toInt() and 0xFF) shl 8) or
        (hdr[3].toInt() and 0xFF)
      if (blockLen < 0 || blockLen > MAX_ID3_TAG_SCAN_BYTES) break

      if (blockType == 4) { // VORBIS_COMMENT
        val data = ByteArray(blockLen)
        val read = readFully(ins, data, blockLen)
        val (_, comments) = parseVorbisComments(data.copyOf(read))
        for ((key, value) in comments) {
          when (key.uppercase()) {
            "LYRICS", "UNSYNCEDLYRICS" -> if (lyrics.isBlank()) lyrics = value.trim()
            FLAC_MIDI_NAME_KEY -> if (midiName.isNullOrBlank()) midiName = value.trim()
            FLAC_MIDI_B64_KEY -> {
              if (midiBytes == null) {
                val decoded = decodeBase64(value.trim())
                if (decoded != null && MidiParser.isValidMidiHeader(decoded)) {
                  midiBytes = decoded
                }
              }
            }
          }
        }
      } else {
        skipFully(ins, blockLen.toLong())
      }

      if (isLast) break
    }
    return EmbeddedExtras(lyrics = lyrics, midiBytes = midiBytes, midiFileName = midiName)
  }

  private fun parseWavId3Extras(ins: InputStream): EmbeddedExtras {
    while (true) {
      val hdr = ByteArray(8)
      if (readFully(ins, hdr, 8) != 8) break
      val id = String(hdr, 0, 4, Charsets.US_ASCII)
      val len = readUInt32Le(hdr, 4)
      val pad = len and 1L
      if (id.equals("id3 ", ignoreCase = true) && len >= 10L && len <= MAX_ID3_TAG_SCAN_BYTES) {
        val tagBytes = ByteArray(len.toInt())
        val read = readFully(ins, tagBytes, len.toInt())
        if (read >= 10 &&
          tagBytes[0] == 'I'.code.toByte() &&
          tagBytes[1] == 'D'.code.toByte() &&
          tagBytes[2] == '3'.code.toByte()
        ) {
          val major = tagBytes[3].toInt() and 0xFF
          val flags = tagBytes[5].toInt() and 0xFF
          val tagSize = min(readSynchsafeInt(tagBytes, 6), read - 10)
          if (tagSize > 0) {
            return parseId3v2Extras(tagBytes.copyOfRange(10, 10 + tagSize), tagSize, major, flags)
          }
        }
        if (pad > 0L) skipFully(ins, pad)
      } else {
        skipFully(ins, len + pad)
      }
    }
    return EmbeddedExtras()
  }

  internal fun parseId3v2Extras(
    buf: ByteArray,
    totalRead: Int,
    majorVersion: Int,
    flags: Int
  ): EmbeddedExtras {
    if (majorVersion !in 3..4 || (flags and 0x80) != 0) return EmbeddedExtras()
    var pos = 0
    if ((flags and 0x40) != 0 && totalRead >= 4) {
      val extSize = if (majorVersion == 4) readSynchsafeInt(buf, 0) else readInt32Be(buf, 0) + 4
      if (extSize in 4..totalRead) pos = extSize
    }

    var lyrics = ""
    var midiBytes: ByteArray? = null
    var midiName: String? = null

    while (pos + 10 <= totalRead) {
      val frameId = String(buf, pos, 4, Charsets.ISO_8859_1)
      if (frameId.all { it == '\u0000' }) break
      val frameSize = if (majorVersion == 4) {
        readSynchsafeInt(buf, pos + 4)
      } else {
        readInt32Be(buf, pos + 4)
      }
      if (frameSize <= 0 || pos + 10 + frameSize > totalRead) break
      val payloadStart = pos + 10
      val payload = buf.copyOfRange(payloadStart, payloadStart + frameSize)
      pos += 10 + frameSize

      if (frameId == "USLT" && frameSize > 5 && lyrics.isBlank()) {
        lyrics = decodeUsltPayload(payload).trim()
      } else if (frameId == "GEOB" && midiBytes == null) {
        val geob = parseGeobPayload(payload)
        if (geob != null && isMidiGeob(geob) && MidiParser.isValidMidiHeader(geob.data)) {
          midiBytes = geob.data
          midiName = geob.fileName.ifBlank { "companion.mid" }
        }
      }
    }
    return EmbeddedExtras(lyrics = lyrics, midiBytes = midiBytes, midiFileName = midiName)
  }

  private data class GeobEntry(
    val mime: String,
    val fileName: String,
    val description: String,
    val data: ByteArray
  )

  private fun parseGeobPayload(payload: ByteArray): GeobEntry? {
    if (payload.size < 5) return null
    val encoding = payload[0].toInt() and 0xFF
    var cursor = 1

    // 1. MIME type (always 1-byte null-terminated ISO-8859-1)
    val mimeStart = cursor
    while (cursor < payload.size && payload[cursor] != 0.toByte()) cursor++
    if (cursor >= payload.size) return null
    val mime = String(payload, mimeStart, cursor - mimeStart, Charsets.ISO_8859_1)
    cursor++

    // 2. Filename & 3. Content description (encoding-dependent null termination)
    val (fileName, afterName) = readEncodedStringToNull(payload, cursor, encoding) ?: return null
    val (description, afterDesc) = readEncodedStringToNull(payload, afterName, encoding) ?: return null
    if (afterDesc >= payload.size) return null
    val data = payload.copyOfRange(afterDesc, payload.size)
    return GeobEntry(mime = mime, fileName = fileName, description = description, data = data)
  }

  private fun isMidiGeob(geob: GeobEntry): Boolean {
    return geob.description.equals(MIDI_GEOB_DESCRIPTION, ignoreCase = true) ||
      geob.mime.equals("audio/midi", ignoreCase = true) ||
      geob.mime.equals("audio/x-midi", ignoreCase = true) ||
      geob.fileName.endsWith(".mid", ignoreCase = true) ||
      geob.fileName.endsWith(".midi", ignoreCase = true)
  }

  private fun readEncodedStringToNull(buf: ByteArray, start: Int, encoding: Int): Pair<String, Int>? {
    if (start >= buf.size) return null
    return when (encoding) {
      1, 2 -> {
        var pos = start
        while (pos + 1 < buf.size) {
          if (buf[pos] == 0.toByte() && buf[pos + 1] == 0.toByte()) {
            val charset = if (encoding == 1) Charsets.UTF_16 else Charsets.UTF_16BE
            val str = String(buf, start, pos - start, charset).trim('\u0000')
            return str to (pos + 2)
          }
          pos += 2
        }
        null
      }
      else -> {
        var pos = start
        while (pos < buf.size && buf[pos] != 0.toByte()) pos++
        if (pos >= buf.size) return null
        val charset: Charset = if (encoding == 3) Charsets.UTF_8 else Charsets.ISO_8859_1
        val str = String(buf, start, pos - start, charset).trim('\u0000')
        str to (pos + 1)
      }
    }
  }

  internal fun decodeUsltPayload(buf: ByteArray): String {
    if (buf.size < 5) return ""
    val encoding = buf[0].toInt() and 0xFF
    var cursor = 4 // skip encoding (1) + language (3)
    return when (encoding) {
      1, 2 -> {
        while (cursor + 1 < buf.size) {
          if (buf[cursor] == 0.toByte() && buf[cursor + 1] == 0.toByte()) {
            cursor += 2
            break
          }
          cursor += 2
        }
        if (cursor >= buf.size) return ""
        val charset = if (encoding == 1) Charsets.UTF_16 else Charsets.UTF_16BE
        String(buf, cursor, buf.size - cursor, charset).trim('\u0000')
      }
      else -> {
        while (cursor < buf.size) {
          if (buf[cursor] == 0.toByte()) {
            cursor++
            break
          }
          cursor++
        }
        if (cursor >= buf.size) return ""
        val charset: Charset = if (encoding == 3) Charsets.UTF_8 else Charsets.ISO_8859_1
        String(buf, cursor, buf.size - cursor, charset).trim('\u0000')
      }
    }
  }

  // ---------------------------------------------------------------------------
  // Binary Helpers
  // ---------------------------------------------------------------------------

  private fun readSynchsafeInt(buf: ByteArray, offset: Int): Int {
    return ((buf[offset].toInt() and 0x7F) shl 21) or
      ((buf[offset + 1].toInt() and 0x7F) shl 14) or
      ((buf[offset + 2].toInt() and 0x7F) shl 7) or
      (buf[offset + 3].toInt() and 0x7F)
  }

  private fun writeSynchsafeInt(buf: ByteArray, offset: Int, value: Int) {
    buf[offset] = ((value ushr 21) and 0x7F).toByte()
    buf[offset + 1] = ((value ushr 14) and 0x7F).toByte()
    buf[offset + 2] = ((value ushr 7) and 0x7F).toByte()
    buf[offset + 3] = (value and 0x7F).toByte()
  }

  private fun readInt32Be(buf: ByteArray, offset: Int): Int {
    return ((buf[offset].toInt() and 0xFF) shl 24) or
      ((buf[offset + 1].toInt() and 0xFF) shl 16) or
      ((buf[offset + 2].toInt() and 0xFF) shl 8) or
      (buf[offset + 3].toInt() and 0xFF)
  }

  private fun readInt32Le(buf: ByteArray, offset: Int): Int {
    return (buf[offset].toInt() and 0xFF) or
      ((buf[offset + 1].toInt() and 0xFF) shl 8) or
      ((buf[offset + 2].toInt() and 0xFF) shl 16) or
      ((buf[offset + 3].toInt() and 0xFF) shl 24)
  }

  private fun readUInt32Le(buf: ByteArray, offset: Int): Long {
    return (buf[offset].toLong() and 0xFFL) or
      ((buf[offset + 1].toLong() and 0xFFL) shl 8) or
      ((buf[offset + 2].toLong() and 0xFFL) shl 16) or
      ((buf[offset + 3].toLong() and 0xFFL) shl 24)
  }

  private fun writeInt32Le(out: OutputStream, value: Int) {
    out.write(value and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 24) and 0xFF)
  }

  private fun readFully(ins: InputStream, dst: ByteArray, len: Int, dstOffset: Int = 0): Int {
    var total = 0
    while (total < len) {
      val n = ins.read(dst, dstOffset + total, len - total)
      if (n <= 0) break
      total += n
    }
    return total
  }

  private fun skipFully(ins: InputStream, bytesToSkip: Long) {
    var rem = bytesToSkip
    val scratch = ByteArray(8192)
    while (rem > 0L) {
      val skipped = ins.skip(rem)
      if (skipped > 0L) {
        rem -= skipped
      } else {
        val n = ins.read(scratch, 0, min(rem, scratch.size.toLong()).toInt())
        if (n <= 0) break
        rem -= n
      }
    }
  }

  private fun copyExactBytes(ins: InputStream, out: OutputStream, totalBytes: Long) {
    var rem = totalBytes
    val buf = ByteArray(64 * 1024)
    while (rem > 0L) {
      val toRead = min(rem, buf.size.toLong()).toInt()
      val n = ins.read(buf, 0, toRead)
      if (n <= 0) break
      out.write(buf, 0, n)
      rem -= n
    }
  }

  private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
  private val B64_DECODE_TABLE = IntArray(256) { -1 }.apply {
    B64_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
  }

  internal fun encodeBase64(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
    var i = 0
    while (i < bytes.size) {
      val b0 = bytes[i].toInt() and 0xFF
      val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
      val triple = (b0 shl 16) or (b1 shl 8) or b2
      sb.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
      sb.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
      sb.append(if (i + 1 < bytes.size) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
      sb.append(if (i + 2 < bytes.size) B64_ALPHABET[triple and 0x3F] else '=')
      i += 3
    }
    return sb.toString()
  }

  internal fun decodeBase64(input: String): ByteArray? {
    val clean = input.filterNot { it.isWhitespace() }
    if (clean.isEmpty()) return ByteArray(0)
    if (clean.length % 4 != 0) return null
    val out = ByteArrayOutputStream((clean.length * 3) / 4)
    var i = 0
    while (i < clean.length) {
      val c0 = clean[i]
      val c1 = clean[i + 1]
      val c2 = clean[i + 2]
      val c3 = clean[i + 3]
      val v0 = if (c0.code < 256) B64_DECODE_TABLE[c0.code] else -1
      val v1 = if (c1.code < 256) B64_DECODE_TABLE[c1.code] else -1
      if (v0 < 0 || v1 < 0) return null
      val v2 = if (c2 == '=') 0 else if (c2.code < 256) B64_DECODE_TABLE[c2.code] else -1
      val v3 = if (c3 == '=') 0 else if (c3.code < 256) B64_DECODE_TABLE[c3.code] else -1
      if (v2 < 0 || v3 < 0) return null
      out.write((v0 shl 2) or (v1 ushr 4))
      if (c2 != '=') out.write(((v1 and 0x0F) shl 4) or (v2 ushr 2))
      if (c3 != '=') out.write(((v2 and 0x03) shl 6) or v3)
      i += 4
    }
    return out.toByteArray()
  }

  private class SequenceInputStreamHelper(
    private val prefix: ByteArray,
    private val rest: InputStream
  ) : InputStream() {
    private var prefixPos = 0

    override fun read(): Int {
      if (prefixPos < prefix.size) {
        return prefix[prefixPos++].toInt() and 0xFF
      }
      return rest.read()
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
      if (prefixPos < prefix.size) {
        val avail = (prefix.size - prefixPos).coerceAtMost(len)
        prefix.copyInto(b, off, prefixPos, prefixPos + avail)
        prefixPos += avail
        return avail
      }
      return rest.read(b, off, len)
    }
  }
}
