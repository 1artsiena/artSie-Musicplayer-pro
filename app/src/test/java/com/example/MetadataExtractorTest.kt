package com.example

import com.example.data.local.LocalLibraryRepository
import com.example.data.local.MetadataExtractor
import com.example.model.DuetPart
import com.example.model.RepeatMode
import com.example.model.THEME_PRESETS
import com.example.ui.modals.formatCountdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataExtractorTest {

  @Test
  fun parseLrcDuetAndWordTimings() {
    val raw = """
      [00:02.00]v1: First verse line
      [00:06.50]v2: Second vocal harmony
      [00:11.00]both: Together now
      [00:16.00]<00:16.2>Word <00:17.0>by <00:17.6>word
    """.trimIndent()

    val lines = MetadataExtractor.parseLyricsLines(raw, durationSec = 30f)
    assertEquals(4, lines.size)

    assertEquals(DuetPart.V1, lines[0].part)
    assertEquals("First verse line", lines[0].text)
    assertEquals(2.0f, lines[0].timeSec, 0.01f)

    assertEquals(DuetPart.V2, lines[1].part)
    assertEquals("Second vocal harmony", lines[1].text)
    assertEquals(6.5f, lines[1].timeSec, 0.01f)

    assertEquals(DuetPart.BOTH, lines[2].part)
    assertEquals("Together now", lines[2].text)

    assertEquals("Word by word", lines[3].text)
    assertEquals(3, lines[3].wordTimings.size)
    assertTrue(lines[3].wordTimings[0].startSec >= 16.2f)
    assertEquals(lines[3].text, lines[3].wordTimings.joinToString("") { it.text })

    // Standard [mm:ss] lines should also receive auto syllable-weighted one-by-one word timings
    assertEquals(3, lines[0].wordTimings.size)
    assertEquals(lines[0].text, lines[0].wordTimings.joinToString("") { it.text })

    val extended = """
      [00:01.00][v1:] First line
      [00:03.00]<v2> Second line
      [00:05.00]v1+v2: Together again
      [P1][00:30.37]Paano na ako,
      [P2][00:59.38]Mahal asahan mo,
      [P3][01:25.79]Ika'y akin,
      [P4][01:40.00]Chorus all together
    """.trimIndent()
    val extLines = MetadataExtractor.parseLyricsLines(extended, durationSec = 120f)
    assertEquals(7, extLines.size)
    assertEquals(DuetPart.V1, extLines[0].part)
    assertEquals("First line", extLines[0].text)
    assertEquals(DuetPart.V2, extLines[1].part)
    assertEquals("Second line", extLines[1].text)
    assertEquals(DuetPart.BOTH, extLines[2].part)
    assertEquals("Together again", extLines[2].text)

    assertEquals(DuetPart.V1, extLines[3].part)
    assertEquals("Paano na ako,", extLines[3].text)
    assertEquals(30.37f, extLines[3].timeSec, 0.01f)

    assertEquals(DuetPart.V2, extLines[4].part)
    assertEquals("Mahal asahan mo,", extLines[4].text)
    assertEquals(59.38f, extLines[4].timeSec, 0.01f)

    assertEquals(DuetPart.BOTH, extLines[5].part)
    assertEquals("Ika'y akin,", extLines[5].text)
    assertEquals(85.79f, extLines[5].timeSec, 0.01f)

    assertEquals(DuetPart.BOTH, extLines[6].part)
    assertEquals("Chorus all together", extLines[6].text)
    assertEquals(100.00f, extLines[6].timeSec, 0.01f)
  }

  @Test
  fun parseInterleavedBracketWordsAndChorusPrefixes() {
    val raw = """
      [00:04.00][00:30.00]Together we sing
      [00:10.00]One [00:10.40]by [00:10.80]one
    """.trimIndent()

    val lines = MetadataExtractor.parseLyricsLines(raw, durationSec = 60f)
    // Expect 3 lines total: 00:04, 00:10 (with 3 word timings), and 00:30
    assertEquals(3, lines.size)
    assertEquals(4.0f, lines[0].timeSec, 0.01f)
    assertEquals("Together we sing", lines[0].text)

    assertEquals(10.0f, lines[1].timeSec, 0.01f)
    assertEquals("One by one", lines[1].text)
    assertEquals(3, lines[1].wordTimings.size)
    assertEquals(10.0f, lines[1].wordTimings[0].startSec, 0.01f)
    assertEquals(10.4f, lines[1].wordTimings[1].startSec, 0.01f)
    assertEquals(10.8f, lines[1].wordTimings[2].startSec, 0.01f)
    assertEquals("One by one", lines[1].wordTimings.joinToString("") { it.text })

    assertEquals(30.0f, lines[2].timeSec, 0.01f)
    assertEquals("Together we sing", lines[2].text)
  }

  @Test
  fun themePresetsAndRepeatCycle() {
    assertEquals(6, THEME_PRESETS.size)
    assertEquals(
      listOf("Light", "Rose", "Sunset UI", "Midnight", "Deep Space", "Aurora"),
      THEME_PRESETS.map { it.name }
    )
    assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
    assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
    assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
  }

  @Test
  fun sleepTimerCountdownFormatting() {
    assertEquals("0:00", formatCountdown(-5L))
    assertEquals("1:30", formatCountdown(90L))
    assertEquals("15:00", formatCountdown(900L))
    assertEquals("1:01:05", formatCountdown(3665L))
  }

  @Test
  fun autoScanDurationFilterThreshold() {
    assertFalse(LocalLibraryRepository.shouldIncludeAudioDuration(0L, skipShortClipsUnder15s = true))
    assertFalse(LocalLibraryRepository.shouldIncludeAudioDuration(14_999L, skipShortClipsUnder15s = true))
    assertTrue(LocalLibraryRepository.shouldIncludeAudioDuration(15_000L, skipShortClipsUnder15s = true))
    assertTrue(LocalLibraryRepository.shouldIncludeAudioDuration(210_000L, skipShortClipsUnder15s = true))

    assertTrue(LocalLibraryRepository.shouldIncludeAudioDuration(3_500L, skipShortClipsUnder15s = false))
    assertTrue(LocalLibraryRepository.shouldIncludeAudioDuration(0L, skipShortClipsUnder15s = false))
  }

  @Test
  fun longGapBeforeNextLineStopsAtNaturalVocalPace() {
    val raw = """
      [00:05.00]Oh yeah
      [00:25.00]Next verse starts here
      [00:29.50]<00:29.5>Wait <00:30.0>here
      [00:50.00]<00:50.0>Hold <00:50.4>on<00:51.1>
      [00:55.00]Done
    """.trimIndent()

    val lines = MetadataExtractor.parseLyricsLines(raw, durationSec = 70f)
    assertEquals(5, lines.size)

    // Standard short 2-word line with a 20s gap should finish naturally (~1s), not crawl to 25s
    val shortLine = lines[0]
    assertEquals(5.0f, shortLine.timeSec, 0.01f)
    assertTrue("Short line should finish well before next line", shortLine.endSec < 7.0f)
    assertEquals(shortLine.endSec, shortLine.wordTimings.last().endSec, 0.01f)

    // Word-timed line with 20.5s gap should cap its final word naturally instead of stretching to 50s
    val wordTimedGapLine = lines[2]
    assertTrue("Final word should finish naturally before 32s", wordTimedGapLine.wordTimings.last().endSec < 32.0f)
    assertEquals(wordTimedGapLine.wordTimings.last().endSec, wordTimedGapLine.endSec, 0.01f)

    // Explicit trailing end tag <00:51.1> should stop the final word exactly on 51.1s
    val explicitStopLine = lines[3]
    assertEquals(51.1f, explicitStopLine.wordTimings.last().endSec, 0.02f)
    assertEquals(51.1f, explicitStopLine.endSec, 0.02f)
  }

  @Test
  fun hidesTitleAndSingerMetadataLinesFromLrc() {
    val raw = """
      [ti:Ikaw Lang at Ako - Cher & Peter]
      [ar:Cher & Peter]
      [singer:Cher & Peter]
      [00:00.50]Title: Ikaw Lang at Ako
      [00:01.00]Singer: Cher & Peter
      [00:02.00]Ikaw Lang at Ako - Cher & Peter
      [00:04.00]By artSie
      [P1][00:30.37]Paano na ako,
      [P3][01:35.66]ikaw lang at ako
    """.trimIndent()

    val lines = MetadataExtractor.parseLyricsLines(
      rawText = raw,
      durationSec = 180f,
      trackTitle = "Ikaw Lang at Ako",
      trackArtist = "Cher & Peter"
    )

    assertEquals(2, lines.size)
    assertEquals("Paano na ako,", lines[0].text)
    assertEquals(DuetPart.V1, lines[0].part)
    assertEquals("ikaw lang at ako", lines[1].text)
    assertEquals(DuetPart.BOTH, lines[1].part)
  }

  @Test
  fun parseFilenameMetadata_extractsArtistAndTitle() {
    val (title1, artist1) = MetadataExtractor.parseFilenameMetadata("Ben&Ben - Kathang Isip.mp3")
    assertEquals("Kathang Isip", title1)
    assertEquals("Ben&Ben", artist1)

    val (title2, artist2) = MetadataExtractor.parseFilenameMetadata("Solo_Track_Master.flac")
    assertEquals("Solo_Track_Master", title2)
    assertEquals("Unknown Artist", artist2)
  }
}
