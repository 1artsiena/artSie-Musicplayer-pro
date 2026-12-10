package com.example

import com.example.data.local.MetadataExtractor
import com.example.data.lyrics.LyricsProvider
import com.example.data.lyrics.OnlineLyricsParsers
import com.example.data.lyrics.OnlineLyricsRepository
import com.example.data.lyrics.TimedLyricCue
import com.example.model.DuetPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineLyricsParserTest {

  @Test
  fun cleanTrackQueryStripsYouTubeNoiseAndExtractsArtist() {
    val q1 = OnlineLyricsParsers.cleanTrackQuery(
      rawTitle = "Ako Ang Bagyo (Official Music Video) [Lyrics] feat. Guest",
      rawArtist = "SHEAN - Topic",
      rawAlbum = "YouTube",
      durationMs = 215_400L
    )
    assertEquals("Ako Ang Bagyo", q1.title)
    assertEquals("SHEAN", q1.artist)
    assertEquals("", q1.album)
    assertEquals(215, q1.durationSec)

    val q2 = OnlineLyricsParsers.cleanTrackQuery(
      rawTitle = "Artist Name - Sample Track (Official Audio)",
      rawArtist = "YouTube",
      durationMs = 180_000L
    )
    assertEquals("Sample Track", q2.title)
    assertEquals("Artist Name", q2.artist)
  }

  @Test
  fun ttmlToEnhancedLrcProducesWordSyncedDuetLinesCompatibleWithMetadataExtractor() {
    val ttml = """
      <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
        <body>
          <div>
            <p begin="00:12.500" end="00:15.200" ttm:agent="v1">
              <span begin="00:12.500" end="00:13.400">Hello</span> <span begin="00:13.500" end="00:15.000">world</span>
            </p>
            <p begin="00:16.000" end="00:18.500" ttm:agent="v2">
              <span begin="00:16.000" end="00:17.100">Second</span> <span begin="00:17.200" end="00:18.400">verse</span>
            </p>
          </div>
        </body>
      </tt>
    """.trimIndent()

    val parsed = OnlineLyricsParsers.ttmlToEnhancedLrc(ttml)
    assertNotNull(parsed)
    assertTrue(parsed!!.isSynced)
    assertTrue(parsed.isWordSynced)
    assertTrue(parsed.rawLrc.contains("[v1:]"))
    assertTrue(parsed.rawLrc.contains("[v2:]"))

    val lines = MetadataExtractor.parseLyricsLines(parsed.rawLrc, 180f)
    assertEquals(2, lines.size)
    assertEquals(DuetPart.V1, lines[0].part)
    assertEquals("Hello world", lines[0].text)
    assertEquals(2, lines[0].wordTimings.size)
    assertEquals(12.5f, lines[0].wordTimings[0].startSec, 0.02f)
    assertEquals(13.5f, lines[0].wordTimings[1].startSec, 0.02f)
    assertEquals(DuetPart.V2, lines[1].part)
    assertEquals("Second verse", lines[1].text)
  }

  @Test
  fun yrcToEnhancedLrcParsesWordTimingsCorrectly() {
    val yrc = """
      {"t":0,"c":[{"tx":"Credit header"}]}
      [10000,2500](10000,600,0)Keep (10600,700,0)singing (11300,900,0)now
    """.trimIndent()

    val parsed = OnlineLyricsParsers.yrcToEnhancedLrc(yrc)
    assertNotNull(parsed)
    assertTrue(parsed!!.isSynced)
    assertTrue(parsed.isWordSynced)

    val lines = MetadataExtractor.parseLyricsLines(parsed.rawLrc, 120f)
    assertEquals(1, lines.size)
    assertEquals("Keep singing now", lines[0].text)
    assertEquals(3, lines[0].wordTimings.size)
    assertEquals(10.0f, lines[0].wordTimings[0].startSec, 0.02f)
    assertEquals(10.6f, lines[0].wordTimings[1].startSec, 0.02f)
    assertEquals(11.3f, lines[0].wordTimings[2].startSec, 0.02f)
  }

  @Test
  fun timedCuesToLrcAndTimestampChecksWorkAccurately() {
    val cues = listOf(
      TimedLyricCue(startMs = 5_200L, endMs = 8_000L, text = "First line"),
      TimedLyricCue(startMs = 9_500L, endMs = 12_000L, text = "Second line")
    )
    val parsed = OnlineLyricsParsers.timedCuesToLrc(cues, isWordSynced = false)
    assertNotNull(parsed)
    assertTrue(parsed!!.isSynced)
    assertFalse(parsed.isWordSynced)
    assertTrue(OnlineLyricsParsers.hasSyncedTimestamps(parsed.rawLrc))
    assertFalse(OnlineLyricsParsers.hasWordTimestamps(parsed.rawLrc))

    val lines = MetadataExtractor.parseLyricsLines(parsed.rawLrc, 60f)
    assertEquals(2, lines.size)
    assertEquals(5.2f, lines[0].timeSec, 0.02f)
    assertEquals(9.5f, lines[1].timeSec, 0.02f)
  }

  @Test
  fun lyricsProvidersListMatchesExactOrderAndOnlyLrclibAutoQueries() {
    val expected = listOf(
      "YouLyPlus (LyricsPlus)",
      "BetterLyrics",
      "lrc.red",
      "SimpMusic",
      "LRCLIB",
      "Deezer",
      "YouTube Subtitles",
      "YouTube Music",
      "NetEase",
      "QQ Music",
      "KuGou",
      "YouTube Auto Captions",
      "BiniLyrics",
      "BetterLyrics Portato",
      "Unison",
      "Genius"
    )
    assertEquals(expected, LyricsProvider.entries.map { it.displayName })
    assertEquals(listOf(LyricsProvider.LRCLIB), LyricsProvider.entries.filter { it.autoRaceDefault })
  }

  @Test
  fun lrclibEndpointUrlAndUserAgentAreBuiltCorrectly() {
    val url = OnlineLyricsRepository.buildLrclibGetUrl(
      title = "Ako Ang Bagyo",
      artist = "SHEAN",
      album = "Single",
      durationSec = 215
    )
    assertTrue(url.startsWith("https://lrclib.net/api/get?"))
    assertTrue(url.contains("track_name=Ako+Ang+Bagyo"))
    assertTrue(url.contains("artist_name=SHEAN"))
    assertTrue(url.contains("album_name=Single"))
    assertTrue(url.contains("duration=215"))
    assertTrue(OnlineLyricsRepository.APP_USER_AGENT.contains("artSie"))

    val urlNoAlbum = OnlineLyricsRepository.buildLrclibGetUrl(
      title = "Song",
      artist = "Artist",
      album = "",
      durationSec = 0
    )
    assertFalse(urlNoAlbum.contains("album_name="))
    assertFalse(urlNoAlbum.contains("duration="))
  }
}
