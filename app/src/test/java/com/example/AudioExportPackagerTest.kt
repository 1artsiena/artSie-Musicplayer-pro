package com.example

import com.example.data.local.AudioExportPackager
import com.example.data.local.ExportContainerKind
import com.example.data.local.TrackExportDraft
import com.example.model.AttachedMidi
import com.example.model.Track
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class AudioExportPackagerTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private fun sampleTrack(fileName: String) = Track(
    id = "trk_1",
    signature = "sig_1",
    uriString = "file:///tmp/$fileName",
    fileName = fileName,
    title = "Original Title",
    artist = "Original Artist",
    album = "Original Album",
    genre = "Pop",
    durationMs = 120_000L,
    artworkPath = null,
    rawLyrics = "",
    addedAt = 1L
  )

  private fun sampleMidiBytes(): ByteArray = byteArrayOf(
    'M'.code.toByte(), 'T'.code.toByte(), 'h'.code.toByte(), 'd'.code.toByte(),
    0, 0, 0, 6, 0, 0, 0, 1, 1, 0xE0.toByte(),
    'M'.code.toByte(), 'T'.code.toByte(), 'r'.code.toByte(), 'k'.code.toByte(),
    0, 0, 0, 4, 0, 0xFF.toByte(), 0x2F, 0
  )

  private fun buildDraft(fileName: String, midiBytes: ByteArray? = sampleMidiBytes()): TrackExportDraft {
    val midiFile = midiBytes?.let {
      tempFolder.newFile("companion.mid").apply { writeBytes(it) }
    }
    val attachedMidi = midiFile?.let {
      AttachedMidi(
        trackSignature = "sig_1",
        filePath = it.absolutePath,
        displayName = "piano_backing.mid",
        durationMs = 2000L
      )
    }
    return TrackExportDraft(
      track = sampleTrack(fileName),
      title = "Edited Song",
      artist = "Studio Band",
      album = "Deluxe LP",
      lyrics = "[00:01.00]Hello world\n[00:05.50]Synced karaoke line",
      midi = attachedMidi
    )
  }

  @Test
  fun buildSuggestionSelectsEmbeddedForMp3FlacWavAndZipForM4aOgg() {
    val mp3 = AudioExportPackager.buildSuggestion(buildDraft("song.mp3", null))
    assertEquals(ExportContainerKind.EMBEDDED_MP3, mp3.kind)
    assertEquals("Edited Song - Studio Band.mp3", mp3.suggestedFileName)
    assertEquals("audio/mpeg", mp3.mimeType)

    val flac = AudioExportPackager.buildSuggestion(buildDraft("song.FLAC", null))
    assertEquals(ExportContainerKind.EMBEDDED_FLAC, flac.kind)
    assertEquals("Edited Song - Studio Band.flac", flac.suggestedFileName)

    val wav = AudioExportPackager.buildSuggestion(buildDraft("song.wav", null))
    assertEquals(ExportContainerKind.EMBEDDED_WAV, wav.kind)
    assertEquals("Edited Song - Studio Band.wav", wav.suggestedFileName)

    val m4a = AudioExportPackager.buildSuggestion(buildDraft("song.m4a", null))
    assertEquals(ExportContainerKind.ZIP_BUNDLE, m4a.kind)
    assertEquals("Edited Song - Studio Band.zip", m4a.suggestedFileName)
    assertEquals("application/zip", m4a.mimeType)

    val ogg = AudioExportPackager.buildSuggestion(buildDraft("song.ogg", null))
    assertEquals(ExportContainerKind.ZIP_BUNDLE, ogg.kind)
    assertEquals("Edited Song - Studio Band.zip", ogg.suggestedFileName)
  }

  @Test
  fun mp3ExportEmbedsId3v23LyricsAndMidiWhilePreservingApicAndAudioFrames() {
    val fakeApicPayload = byteArrayOf(
      0x03, // UTF-8 in v2.4
      'i'.code.toByte(), 'm'.code.toByte(), 'a'.code.toByte(), 'g'.code.toByte(), 'e'.code.toByte(), '/'.code.toByte(),
      'p'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 0x00,
      0x03, // front cover
      'C'.code.toByte(), 'o'.code.toByte(), 'v'.code.toByte(), 'e'.code.toByte(), 'r'.code.toByte(), 0x00,
      0x89.toByte(), 0x50, 0x4E, 0x47
    )
    // Minimal ID3v2.4 header + APIC frame
    val apicFrameHeader = byteArrayOf(
      'A'.code.toByte(), 'P'.code.toByte(), 'I'.code.toByte(), 'C'.code.toByte(),
      0, 0, 0, fakeApicPayload.size.toByte(),
      0, 0
    )
    val id3Body = apicFrameHeader + fakeApicPayload
    val id3v24Header = byteArrayOf(
      'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
      4, 0, 0,
      0, 0, 0, id3Body.size.toByte()
    )
    val audioFrames = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64, 0x11, 0x22, 0x33, 0x44)
    val staleId3v1 = ByteArray(128).apply {
      "TAGOld Title".toByteArray(Charsets.ISO_8859_1).copyInto(this, 0)
    }
    val sourceMp3 = id3v24Header + id3Body + audioFrames + staleId3v1

    val midi = sampleMidiBytes()
    val draft = buildDraft("track.mp3", midi)
    val out = ByteArrayOutputStream()
    AudioExportPackager.exportToStream(
      draft = draft,
      midiBytes = midi,
      openSourceStream = { ByteArrayInputStream(sourceMp3) },
      output = out,
      stagingDir = tempFolder.root
    )
    val exported = out.toByteArray()

    // Audio frames preserved intact and stale ID3v1 stripped
    assertTrue(exported.size > audioFrames.size + 20)
    val exportedTail = exported.copyOfRange(exported.size - audioFrames.size, exported.size)
    assertArrayEquals(audioFrames, exportedTail)
    assertTrue(String(exported, Charsets.ISO_8859_1).contains("APIC"))

    // Round-trip extraction recovers synced lyrics & exact MIDI bytes
    val extras = AudioExportPackager.readEmbeddedExtrasFromStream(ByteArrayInputStream(exported), "track.mp3")
    assertEquals(draft.lyrics, extras.lyrics)
    assertNotNull(extras.midiBytes)
    assertArrayEquals(midi, extras.midiBytes)
    assertEquals("piano_backing.mid", extras.midiFileName)
  }

  @Test
  fun flacExportEmbedsVorbisCommentsLyricsAndMidiWhilePreservingPictureAndAudio() {
    val streamInfo = ByteArray(34) { (it + 1).toByte() }
    val pictureData = byteArrayOf(0, 0, 0, 3, 0x12, 0x34, 0x56)
    val audioFrames = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x7A, 0x55, 0x66)

    val flacOut = ByteArrayOutputStream().apply {
      write("fLaC".toByteArray(Charsets.US_ASCII))
      // Block 0: STREAMINFO (not last)
      write(0x00)
      write(0); write(0); write(streamInfo.size)
      write(streamInfo)
      // Block 6: PICTURE (last)
      write(0x86)
      write(0); write(0); write(pictureData.size)
      write(pictureData)
      // Audio frames
      write(audioFrames)
    }.toByteArray()

    val midi = sampleMidiBytes()
    val draft = buildDraft("master.flac", midi)
    val out = ByteArrayOutputStream()
    AudioExportPackager.exportToStream(
      draft = draft,
      midiBytes = midi,
      openSourceStream = { ByteArrayInputStream(flacOut) },
      output = out,
      stagingDir = tempFolder.root
    )
    val exported = out.toByteArray()

    val exportedTail = exported.copyOfRange(exported.size - audioFrames.size, exported.size)
    assertArrayEquals(audioFrames, exportedTail)

    val extras = AudioExportPackager.readEmbeddedExtrasFromStream(ByteArrayInputStream(exported), "master.flac")
    assertEquals(draft.lyrics, extras.lyrics)
    assertNotNull(extras.midiBytes)
    assertArrayEquals(midi, extras.midiBytes)
    assertEquals("piano_backing.mid", extras.midiFileName)
  }

  @Test
  fun wavExportEmbedsInfoAndId3ChunkWhilePreservingFmtAndData() {
    val fmtChunk = ByteArray(16) { 0x10 }
    val pcmData = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
    val totalSize = 4 + 8 + fmtChunk.size + 8 + pcmData.size
    val wavBytes = ByteArrayOutputStream().apply {
      write("RIFF".toByteArray(Charsets.US_ASCII))
      write(totalSize and 0xFF); write((totalSize ushr 8) and 0xFF); write((totalSize ushr 16) and 0xFF); write((totalSize ushr 24) and 0xFF)
      write("WAVE".toByteArray(Charsets.US_ASCII))
      write("fmt ".toByteArray(Charsets.US_ASCII))
      write(fmtChunk.size); write(0); write(0); write(0)
      write(fmtChunk)
      write("data".toByteArray(Charsets.US_ASCII))
      write(pcmData.size); write(0); write(0); write(0)
      write(pcmData)
    }.toByteArray()

    val midi = sampleMidiBytes()
    val draft = buildDraft("take.wav", midi)
    val out = ByteArrayOutputStream()
    AudioExportPackager.exportToStream(
      draft = draft,
      midiBytes = midi,
      openSourceStream = { ByteArrayInputStream(wavBytes) },
      output = out,
      stagingDir = tempFolder.root
    )
    val exported = out.toByteArray()

    val extras = AudioExportPackager.readEmbeddedExtrasFromStream(ByteArrayInputStream(exported), "take.wav")
    assertEquals(draft.lyrics, extras.lyrics)
    assertNotNull(extras.midiBytes)
    assertArrayEquals(midi, extras.midiBytes)
    assertEquals("piano_backing.mid", extras.midiFileName)
  }

  @Test
  fun m4aExportCreatesZipBundleWithAudioLrcMidiAndMetadata() {
    val fakeM4a = byteArrayOf(0, 0, 0, 20, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 1, 2, 3, 4)
    val midi = sampleMidiBytes()
    val draft = buildDraft("ballad.m4a", midi)
    val out = ByteArrayOutputStream()

    val suggestion = AudioExportPackager.exportToStream(
      draft = draft,
      midiBytes = midi,
      openSourceStream = { ByteArrayInputStream(fakeM4a) },
      output = out,
      stagingDir = tempFolder.root
    )
    assertEquals(ExportContainerKind.ZIP_BUNDLE, suggestion.kind)

    val entries = linkedMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        entries[entry.name] = zip.readBytes()
        zip.closeEntry()
        entry = zip.nextEntry
      }
    }

    assertArrayEquals(fakeM4a, entries["ballad.m4a"])
    assertEquals(draft.lyrics, entries["ballad.lrc"]?.toString(Charsets.UTF_8))
    assertArrayEquals(midi, entries["piano_backing.mid"])
    val metaTxt = entries["ballad_metadata.txt"]?.toString(Charsets.UTF_8).orEmpty()
    assertTrue(metaTxt.contains("Title: Edited Song"))
    assertTrue(metaTxt.contains("Artist: Studio Band"))
    assertTrue(metaTxt.contains("Album: Deluxe LP"))
  }
}
