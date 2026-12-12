package com.example

import com.example.model.BitPerfectStatus
import com.example.model.PlaybackSource
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.util.DiagnosticLogBuffer
import com.example.util.DiagnosticLogFormatter
import com.example.util.DiagnosticReportSnapshot
import com.example.util.LyricsOffsetMath
import com.example.viewmodel.ActiveLyricsSourceMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMoreActionsAndOffsetTest {

  private fun sampleTrack(
    id: String,
    title: String,
    artist: String,
    album: String,
    uriString: String = "content://media/external/audio/media/$id"
  ) = Track(
    id = id,
    signature = "sig_$id",
    uriString = uriString,
    fileName = "$title.flac",
    title = title,
    artist = artist,
    album = album,
    genre = "Pop",
    durationMs = 215_000L,
    addedAt = 1_000L
  )

  @Test
  fun lyrics_offset_math_clamps_shifts_clock_and_compensates_line_seek() {
    assertEquals(LyricsOffsetMath.MIN_OFFSET_MS, LyricsOffsetMath.clampOffsetMs(-25_000L))
    assertEquals(LyricsOffsetMath.MAX_OFFSET_MS, LyricsOffsetMath.clampOffsetMs(25_000L))
    assertEquals(750L, LyricsOffsetMath.clampOffsetMs(750L))

    // +500ms offset makes lyrics evaluate 0.5s earlier
    assertEquals(12.5f, LyricsOffsetMath.applyOffsetSec(12.0f, 500L), 0.001f)
    // -1500ms offset delays lyrics evaluation by 1.5s, clamped >= 0
    assertEquals(10.5f, LyricsOffsetMath.applyOffsetSec(12.0f, -1500L), 0.001f)
    assertEquals(0f, LyricsOffsetMath.applyOffsetSec(1.0f, -2500L), 0.001f)

    // Tapping a lyric timestamp at 20.0s with +500ms offset seeks playback to 19_500ms
    assertEquals(19_500L, LyricsOffsetMath.computeLineSeekTargetMs(20.0f, 500L))
    // Tapping a lyric timestamp at 1.0s with +2500ms offset clamps to 0ms
    assertEquals(0L, LyricsOffsetMath.computeLineSeekTargetMs(1.0f, 2500L))

    assertEquals("0.0s", LyricsOffsetMath.formatOffsetShort(0L))
    assertEquals("+0.5s", LyricsOffsetMath.formatOffsetShort(500L))
    assertEquals("-1.2s", LyricsOffsetMath.formatOffsetShort(-1200L))
  }

  @Test
  fun subfilter_matches_album_and_artist_case_insensitively_with_unknown_fallbacks() {
    val tracks = listOf(
      sampleTrack("1", "Storm", "Reeve Marlow", "Ako Ang Bagyo"),
      sampleTrack("2", "Rain", "reeve marlow", "ako ang bagyo"),
      sampleTrack("3", "Untitled", "", "")
    )

    val albumMatches = LyricsOffsetMath.filterTracksForSubFilter(tracks, "album", "Ako Ang Bagyo")
    assertEquals(listOf("1", "2"), albumMatches.map { it.id })

    val artistMatches = LyricsOffsetMath.filterTracksForSubFilter(tracks, "artist", "REEVE MARLOW")
    assertEquals(listOf("1", "2"), artistMatches.map { it.id })

    val unknownAlbum = LyricsOffsetMath.filterTracksForSubFilter(tracks, "album", "Unknown Album")
    assertEquals(listOf("3"), unknownAlbum.map { it.id })

    val unknownArtist = LyricsOffsetMath.filterTracksForSubFilter(tracks, "artist", "Unknown Artist")
    assertEquals(listOf("3"), unknownArtist.map { it.id })
  }

  @Test
  fun diagnostic_log_buffer_evicts_oldest_entries_and_formats_report() {
    DiagnosticLogBuffer.clearForTest()
    repeat(210) { idx ->
      DiagnosticLogBuffer.log("Player", "Event #$idx", timestampMs = 1_700_000_000_000L + idx)
    }

    val snapshot = DiagnosticLogBuffer.snapshot()
    assertEquals(180, snapshot.size)
    assertEquals("Event #30", snapshot.first().message)
    assertEquals("Event #209", snapshot.last().message)

    val track = sampleTrack("99", "Die With A Smile", "Lady Gaga & Bruno Mars", "Mayhem")
    val report = DiagnosticLogFormatter.buildReport(
      DiagnosticReportSnapshot(
        appName = "artSie Music pro",
        appVersion = "1.0 (1)",
        packageId = "com.asrtsie.music.pro",
        androidRelease = "15",
        sdkInt = 35,
        deviceModel = "Pixel",
        libraryTrackCount = 42,
        playlistCount = 3,
        favoriteCount = 12,
        track = track,
        playbackState = PlaybackUiState(
          currentTrackId = track.id,
          isPlaying = true,
          currentPositionMs = 45_000L,
          durationMs = 215_000L,
          volume = 0.85f,
          activeSource = PlaybackSource.AUDIO,
          repeatMode = RepeatMode.ALL
        ),
        bitPerfectStatus = BitPerfectStatus(preferenceEnabled = false, isBitPerfectActive = false),
        lyricsMeta = ActiveLyricsSourceMeta(sourceLabel = "LRCLIB", isSynced = true, isWordSynced = true),
        lyricsOffsetMs = 500L,
        lyricsLineCount = 38,
        logs = snapshot
      )
    )

    assertTrue(report.contains("=== artSie Music pro Diagnostic Log ==="))
    assertTrue(report.contains("Title: Die With A Smile"))
    assertTrue(report.contains("offset=+0.5s (500ms)"))
    assertTrue(report.contains("[Player] Event #209"))
    assertFalse(report.contains("[Player] Event #0\n"))
  }
}
