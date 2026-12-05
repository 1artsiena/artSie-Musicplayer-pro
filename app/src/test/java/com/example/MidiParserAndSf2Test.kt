package com.example

import com.example.data.local.MetadataExtractor
import com.example.player.midi.MidiCommand
import com.example.player.midi.MidiParser
import com.example.player.midi.MidiSynthEngine
import com.example.player.midi.SoundFontBank
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class MidiParserAndSf2Test {

  private fun vlq(value: Int): ByteArray {
    var v = value
    val buf = ArrayList<Byte>(4)
    buf.add((v and 0x7F).toByte())
    v = v ushr 7
    while (v > 0) {
      buf.add(((v and 0x7F) or 0x80).toByte())
      v = v ushr 7
    }
    return buf.reversed().toByteArray()
  }

  private fun int32Be(value: Int): ByteArray = byteArrayOf(
    ((value ushr 24) and 0xFF).toByte(),
    ((value ushr 16) and 0xFF).toByte(),
    ((value ushr 8) and 0xFF).toByte(),
    (value and 0xFF).toByte()
  )

  private fun int16Be(value: Int): ByteArray = byteArrayOf(
    ((value ushr 8) and 0xFF).toByte(),
    (value and 0xFF).toByte()
  )

  private fun buildTrackChunk(payload: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write("MTrk".toByteArray(Charsets.US_ASCII))
    out.write(int32Be(payload.size))
    out.write(payload)
    return out.toByteArray()
  }

  @Test
  fun validAndInvalidHeadersAreDetectedAccurately() {
    val fakeMidi = ByteArray(14).apply {
      "MThd".toByteArray(Charsets.US_ASCII).copyInto(this, 0)
    }
    assertTrue(MidiParser.isValidMidiHeader(fakeMidi))
    assertFalse(MidiParser.isValidMidiHeader("MThd".toByteArray()))
    assertFalse(MidiParser.isValidMidiHeader("RIFF0000sfbk".toByteArray()))
    assertNull(MidiParser.parse("NOT_A_MIDI_FILE_AT_ALL".toByteArray()))

    assertTrue(SoundFontBank.isValidSoundFontHeader("RIFF1234sfbk".toByteArray(Charsets.US_ASCII)))
    assertFalse(SoundFontBank.isValidSoundFontHeader("RIFF1234WAVE".toByteArray(Charsets.US_ASCII)))
    assertFalse(SoundFontBank.isValidSoundFontHeader("RIFF".toByteArray(Charsets.US_ASCII)))
  }

  @Test
  fun parsesFormat0MidiWithRunningStatusAndDefaultTempo() {
    // Format 0, 1 track, 480 TPQN -> default 120 BPM (500ms per quarter note)
    val trackBytes = ByteArrayOutputStream().apply {
      // Program change channel 0 -> 1 (Bright Piano)
      write(vlq(0))
      write(byteArrayOf(0xC0.toByte(), 0x01))
      // Note On ch 0 note 60 vel 100 at tick 0
      write(vlq(0))
      write(byteArrayOf(0x90.toByte(), 60, 100))
      // Running status Note Off via vel 0 at tick 480 (500ms)
      write(vlq(480))
      write(byteArrayOf(60, 0))
      // Sustain pedal on at tick 480 (delta 0)
      write(vlq(0))
      write(byteArrayOf(0xB0.toByte(), 64, 127))
      // Pitch bend at tick 960 (delta 480 -> 1000ms)
      write(vlq(480))
      write(byteArrayOf(0xE0.toByte(), 0x00, 0x60))
      // End of Track
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(trackBytes))
    }.toByteArray()

    val song = MidiParser.parse(midiBytes)
    assertNotNull(song)
    song!!
    assertEquals(1000L, song.durationMs)
    assertTrue(song.events.any { it.timeMs == 0L && it.command == MidiCommand.ProgramChange(0, 1) })
    assertTrue(song.events.any { it.timeMs == 0L && it.command == MidiCommand.NoteOn(0, 60, 100) })
    assertTrue(song.events.any { it.timeMs == 500L && it.command == MidiCommand.NoteOff(0, 60) })
    assertTrue(song.events.any { it.timeMs == 500L && it.command == MidiCommand.ControlChange(0, 64, 127) })
    assertTrue(song.events.any { it.timeMs == 1000L && it.command is MidiCommand.PitchBend })
  }

  @Test
  fun parsesFormat1MidiWithTempoChangeMapAcrossTracks() {
    // Track 0: tempo starts at 60 BPM (1,000,000 us/quarter), then switches at tick 480 to 120 BPM (500,000 us/quarter)
    val tempoTrack = ByteArrayOutputStream().apply {
      // Tick 0: Set Tempo = 1,000,000 us (0x0F 0x42 0x40)
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x51, 0x03, 0x0F, 0x42, 0x40))
      // Tick 480: Set Tempo = 500,000 us (0x07 0xA1 0x20)
      write(vlq(480))
      write(byteArrayOf(0xFF.toByte(), 0x51, 0x03, 0x07, 0xA1.toByte(), 0x20))
      // End of track
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    // Track 1: note starts at tick 480 (1000ms), ends at tick 960 (1000ms + 500ms = 1500ms)
    val noteTrack = ByteArrayOutputStream().apply {
      write(vlq(480))
      write(byteArrayOf(0x90.toByte(), 64, 96))
      write(vlq(480))
      write(byteArrayOf(0x80.toByte(), 64, 64))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(1))
      write(int16Be(2))
      write(int16Be(480))
      write(buildTrackChunk(tempoTrack))
      write(buildTrackChunk(noteTrack))
    }.toByteArray()

    val song = MidiParser.parse(midiBytes)
    assertNotNull(song)
    song!!
    assertEquals(1500L, song.durationMs)
    assertEquals(2, song.events.size)
    assertEquals(1000L, song.events[0].timeMs)
    assertEquals(MidiCommand.NoteOn(0, 64, 96), song.events[0].command)
    assertEquals(1500L, song.events[1].timeMs)
    assertEquals(MidiCommand.NoteOff(0, 64), song.events[1].command)
  }

  private fun metaEvent(metaType: Int, payload: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(0xFF)
    out.write(metaType and 0x7F)
    out.write(vlq(payload.size))
    out.write(payload)
    return out.toByteArray()
  }

  @Test
  fun extractsSyncedLyricsFromMidiMeta05AndParsesIntoKaraokeLines() {
    // 480 TPQN, tempo 120 BPM (500ms / quarter).
    // Tick 480 = 500ms, 720 = 750ms, 960 = 1000ms, 1440 = 1500ms, 1920 = 2000ms
    val track = ByteArrayOutputStream().apply {
      write(vlq(480))
      write(metaEvent(0x05, "Hel".toByteArray(Charsets.UTF_8)))
      write(vlq(240))
      write(metaEvent(0x05, "lo ".toByteArray(Charsets.UTF_8)))
      write(vlq(240))
      write(metaEvent(0x05, "world\r\n".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(metaEvent(0x05, "/Second ".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(metaEvent(0x05, "line".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(track))
    }.toByteArray()

    val lrc = MidiParser.extractSyncedLyricsAsLrc(midiBytes)
    assertEquals(
      "[00:00.50]Hel<00:00.75>lo <00:01.00>world\n[00:01.50]Second <00:02.00>line",
      lrc
    )

    val parsedLines = MetadataExtractor.parseLyricsLines(lrc, 30f)
    assertEquals(2, parsedLines.size)
    assertEquals("Hello world", parsedLines[0].text)
    assertEquals(0.50f, parsedLines[0].timeSec, 0.02f)
    assertEquals(3, parsedLines[0].wordTimings.size)
    assertEquals("Second line", parsedLines[1].text)
    assertEquals(1.50f, parsedLines[1].timeSec, 0.02f)
  }

  @Test
  fun extractsKarStyleTextEventsAndIgnoresPlainCopyrightMetadata() {
    val karTrack = ByteArrayOutputStream().apply {
      write(vlq(0))
      write(metaEvent(0x01, "@KMIDI KARAOKE FILE".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(metaEvent(0x01, "@TMy Kar Song".toByteArray(Charsets.UTF_8)))
      write(vlq(960)) // 1000ms at 120 BPM
      write(metaEvent(0x01, "\\Sing ".toByteArray(Charsets.UTF_8)))
      write(vlq(480)) // 1500ms
      write(metaEvent(0x01, "along".toByteArray(Charsets.UTF_8)))
      write(vlq(480)) // 2000ms
      write(metaEvent(0x01, "/Now".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val karBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(karTrack))
    }.toByteArray()

    val karLrc = MidiParser.extractSyncedLyricsAsLrc(karBytes)
    assertEquals(
      "[00:01.00]Sing <00:01.50>along\n[00:02.00]Now",
      karLrc
    )

    // Plain MIDI with only a single copyright text event at tick 0 -> should return ""
    val plainTrack = ByteArrayOutputStream().apply {
      write(vlq(0))
      write(metaEvent(0x01, "Copyright 2026 Some Sequencer".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(byteArrayOf(0x90.toByte(), 60, 100))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val plainBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(plainTrack))
    }.toByteArray()

    assertEquals("", MidiParser.extractSyncedLyricsAsLrc(plainBytes))
  }

  @Test
  fun extractsP1ToP4DuetTagsFromMidiLyrics() {
    val track = ByteArrayOutputStream().apply {
      write(vlq(480)) // 500ms
      write(metaEvent(0x05, "[P1]".toByteArray(Charsets.UTF_8)))
      write(vlq(480)) // 1000ms
      write(metaEvent(0x05, "Paano ".toByteArray(Charsets.UTF_8)))
      write(vlq(480)) // 1500ms
      write(metaEvent(0x05, "na\r[P2]Mahal ".toByteArray(Charsets.UTF_8)))
      write(vlq(480)) // 2000ms
      write(metaEvent(0x05, "ko\r[P3]Ikaw\r[P4]At ako".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(track))
    }.toByteArray()

    val lrc = MidiParser.extractSyncedLyricsAsLrc(midiBytes)
    val parsed = MetadataExtractor.parseLyricsLines(lrc, 30f)
    assertEquals(4, parsed.size)
    assertEquals(com.example.model.DuetPart.V1, parsed[0].part)
    assertEquals("Paano na", parsed[0].text)
    assertEquals(com.example.model.DuetPart.V2, parsed[1].part)
    assertEquals("Mahal ko", parsed[1].text)
    assertEquals(com.example.model.DuetPart.BOTH, parsed[2].part)
    assertEquals("Ikaw", parsed[2].text)
    assertEquals(com.example.model.DuetPart.BOTH, parsed[3].part)
    assertEquals("At ako", parsed[3].text)
  }

  @Test
  fun stripsTitleAndSingerEventsFromMidiLyrics() {
    val track = ByteArrayOutputStream().apply {
      write(vlq(0))
      write(metaEvent(0x05, "@KMIDI KARAOKE FILE\r".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(metaEvent(0x05, "@TIkaw Lang at Ako\r".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(metaEvent(0x05, "Title: Ikaw Lang at Ako\r".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(metaEvent(0x05, "Singer: Cher & Peter\r".toByteArray(Charsets.UTF_8)))
      write(vlq(960))
      write(metaEvent(0x05, "Paano ".toByteArray(Charsets.UTF_8)))
      write(vlq(480))
      write(metaEvent(0x05, "na ako".toByteArray(Charsets.UTF_8)))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(track))
    }.toByteArray()

    val lrc = MidiParser.extractSyncedLyricsAsLrc(midiBytes)
    val parsed = MetadataExtractor.parseLyricsLines(lrc, 30f)
    assertEquals(1, parsed.size)
    assertEquals("Paano na ako", parsed[0].text)
  }

  @Test
  fun midiSynthRenderCursorSynchronizesAcrossForwardBackwardAndInFlightSeeks() {
    // 480 TPQN, default 120 BPM (500ms / quarter). Total duration = 4000ms.
    val track = ByteArrayOutputStream().apply {
      write(vlq(0))
      write(byteArrayOf(0xC0.toByte(), 0x05))
      write(vlq(0))
      write(byteArrayOf(0x90.toByte(), 60, 100))
      write(vlq(480)) // 500ms
      write(byteArrayOf(0x80.toByte(), 60, 0))
      write(vlq(1440)) // 2000ms
      write(byteArrayOf(0x90.toByte(), 64, 110))
      write(vlq(1920)) // 4000ms
      write(byteArrayOf(0x80.toByte(), 64, 0))
      write(vlq(0))
      write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
    }.toByteArray()

    val midiBytes = ByteArrayOutputStream().apply {
      write("MThd".toByteArray(Charsets.US_ASCII))
      write(int32Be(6))
      write(int16Be(0))
      write(int16Be(1))
      write(int16Be(480))
      write(buildTrackChunk(track))
    }.toByteArray()

    val tmpFile = File.createTempFile("seek_test_", ".mid")
    try {
      tmpFile.writeBytes(midiBytes)
      val parsedSong = MidiParser.parseFile(tmpFile)!!
      val reportedPositions = ArrayList<Long>()
      val engine = MidiSynthEngine(
        onPositionChanged = { pos, _ -> reportedPositions.add(pos) },
        onIsPlayingChanged = {},
        onCompleted = {},
        mainDispatcher = Dispatchers.Unconfined
      )

      val duration = engine.loadMidi(tmpFile.absolutePath)
      assertEquals(4000L, duration)

      val cursor = engine.createCursorStateForTest()
      val mixL = FloatArray(512)
      val mixR = FloatArray(512)

      // Advance one block from 0ms
      val (seek0, rev0) = engine.renderMixedBlockLocked(cursor, parsedSong, mixL, mixR, 512)
      assertFalse(seek0)
      assertEquals(rev0, engine.currentSeekRevisionForTest())
      engine.advanceCursorAfterBlock(cursor, parsedSong, 12.0)
      assertEquals(12L, cursor.posFractionMs.toLong())

      // Seek forward to 2500ms while render loop cursor is at ~12ms
      engine.seekTo(2500L)
      assertEquals(2500L, engine.currentPositionMs())
      val (seek1, rev1) = engine.renderMixedBlockLocked(cursor, parsedSong, mixL, mixR, 512)
      assertTrue(seek1)
      assertEquals(2500L, engine.currentPositionMs())
      assertEquals(2500L, cursor.posFractionMs.toLong())
      engine.advanceCursorAfterBlock(cursor, parsedSong, 12.0)
      assertEquals(2512L, cursor.posFractionMs.toLong())
      assertEquals(2512L, reportedPositions.last())

      // Simulate an in-flight block rendered at 2512ms before a backward seek to 600ms
      val (_, staleRev) = engine.renderMixedBlockLocked(cursor, parsedSong, mixL, mixR, 512)
      engine.seekTo(600L)
      assertTrue(engine.currentSeekRevisionForTest() != staleRev)
      // Stale block is discarded; next iteration detects seekRevision mismatch and syncs to 600ms
      val (seek2, _) = engine.renderMixedBlockLocked(cursor, parsedSong, mixL, mixR, 512)
      assertTrue(seek2)
      assertEquals(600L, engine.currentPositionMs())
      assertEquals(600L, cursor.posFractionMs.toLong())

      engine.release()
    } finally {
      tmpFile.delete()
    }
  }
}
