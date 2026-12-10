package com.example

import com.example.data.youtube.InnerTubeParsers
import com.example.model.Track
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.model.YouTubeUrlTarget
import com.example.model.isYouTubeStream
import com.example.model.youTubeVideoId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeInnerTubeParserTest {

  @Test
  fun parseYouTubeUrlsHandlesWatchShortsMusicAndPlaylists() {
    assertEquals(
      YouTubeUrlTarget.Video("dQw4w9WgXcQ", null),
      InnerTubeParsers.parseYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
    )
    assertEquals(
      YouTubeUrlTarget.Video("abc123XYZ90", "PL998877"),
      InnerTubeParsers.parseYouTubeUrl("https://music.youtube.com/watch?v=abc123XYZ90&list=PL998877")
    )
    assertEquals(
      YouTubeUrlTarget.Video("9bZkp7q19f0", null),
      InnerTubeParsers.parseYouTubeUrl("youtu.be/9bZkp7q19f0?si=share")
    )
    assertEquals(
      YouTubeUrlTarget.Video("shortsId123", null),
      InnerTubeParsers.parseYouTubeUrl("https://youtube.com/shorts/shortsId123")
    )
    assertEquals(
      YouTubeUrlTarget.Video("embedVid_01", null),
      InnerTubeParsers.parseYouTubeUrl("https://www.youtube.com/embed/embedVid_01")
    )
    assertEquals(
      YouTubeUrlTarget.Playlist("RDCLAK5uy_kset"),
      InnerTubeParsers.parseYouTubeUrl("https://music.youtube.com/playlist?list=RDCLAK5uy_kset")
    )
    assertNull(InnerTubeParsers.parseYouTubeUrl("midnight lo-fi beats"))
    assertNull(InnerTubeParsers.parseYouTubeUrl("https://example.com/watch?v=dQw4w9WgXcQ"))
  }

  @Test
  fun parseDurationAndStreamTrackMapping() {
    assertEquals(215_000L, InnerTubeParsers.parseDurationMs("3:35"))
    assertEquals(3_665_000L, InnerTubeParsers.parseDurationMs("1:01:05"))
    assertEquals(0L, InnerTubeParsers.parseDurationMs("live"))
    assertEquals(0L, InnerTubeParsers.parseDurationMs(""))

    val item = YouTubeTrackItem(
      videoId = "vidXYZ12345",
      title = "Night Drive",
      artist = "Synthwave Collective",
      album = "After Hours",
      durationText = "3:35",
      durationMs = 215_000L,
      thumbnailUrl = ""
    )
    val track = item.toStreamTrack()
    assertEquals("yt_vidXYZ12345", track.id)
    assertEquals("yt://vidXYZ12345", track.uriString)
    assertTrue(track.isYouTubeStream)
    assertEquals("vidXYZ12345", track.youTubeVideoId)
    assertEquals("https://i.ytimg.com/vi/vidXYZ12345/hqdefault.jpg", track.artworkPath)
    assertEquals("YouTube Stream", track.folderPath)

    val localTrack = Track(
      id = "local_1",
      signature = "sig_1",
      uriString = "file:///storage/emulated/0/Music/song.mp3",
      fileName = "song.mp3",
      title = "Song",
      artist = "Artist",
      album = "Album",
      genre = "Pop",
      durationMs = 120_000L,
      artworkPath = null,
      rawLyrics = "",
      addedAt = 1L,
      fileSize = 1024L
    )
    assertFalse(localTrack.isYouTubeStream)
    assertNull(localTrack.youTubeVideoId)
  }

  @Test
  fun enumConfigurationsCoverExpectedCategoriesAndFilters() {
    assertEquals(4, YouTubeAudioQuality.entries.size)
    assertEquals(4, YouTubeSearchFilter.entries.size)
    assertTrue(YouTubeMoodCategory.entries.all { it.fallbackQuery.isNotBlank() && it.label.isNotBlank() })
  }

  @Test
  fun resolvedStreamHeadersArePreservedAndDefaultEmpty() {
    val defaultStream = com.example.model.YouTubeResolvedAudioStream(
      videoId = "abc123XYZ90",
      url = "https://rr1---sn.googlevideo.com/videoplayback?itag=140",
      userAgent = "com.google.android.apps.youtube.vr.oculus/1.71.26",
      mimeType = "audio/mp4",
      bitrateBps = 128_000,
      codecLabel = "M4A",
      fileExtension = "m4a",
      contentLength = 4_000_000L,
      approxDurationMs = 200_000L,
      expiresAtMs = 2_000_000_000_000L
    )
    assertTrue(defaultStream.headers.isEmpty())

    val webStream = defaultStream.copy(
      userAgent = "Mozilla/5.0",
      headers = mapOf("Origin" to "https://www.youtube.com", "Referer" to "https://www.youtube.com/")
    )
    assertEquals("https://www.youtube.com", webStream.headers["Origin"])
    assertEquals("https://www.youtube.com/", webStream.headers["Referer"])
  }

  @Test
  fun streamCacheKeyAndUriExtractionWorkCorrectly() {
    assertEquals(
      "dQw4w9WgXcQ",
      com.example.data.youtube.YouTubeStreamCache.extractVideoIdFromYtUri("yt://dQw4w9WgXcQ")
    )
    assertEquals(
      "abc123XYZ90",
      com.example.data.youtube.YouTubeStreamCache.extractVideoIdFromYtUri("yt://abc123XYZ90?foo=bar")
    )
    assertEquals(
      "yt_audio_dQw4w9WgXcQ_M4A_HIGH",
      com.example.data.youtube.YouTubeStreamCache.cacheKeyFor("dQw4w9WgXcQ", YouTubeAudioQuality.M4A_HIGH)
    )
    assertEquals(
      "yt_audio_dQw4w9WgXcQ_OPUS_MAX",
      com.example.data.youtube.YouTubeStreamCache.cacheKeyFor("dQw4w9WgXcQ", YouTubeAudioQuality.OPUS_MAX)
    )

    com.example.data.youtube.YouTubeStreamCache.registerTrackHint("vid_hint_1", "Ako Ang Bagyo", "SHEAN")
    val hint = com.example.data.youtube.YouTubeStreamCache.getTrackHint("vid_hint_1")
    assertEquals("Ako Ang Bagyo", hint?.title)
    assertEquals("SHEAN", hint?.artist)
  }

  @Test
  fun instantPlayRankingPrioritizesHeadBufferedThenLowestLatency() {
    val now = System.currentTimeMillis()
    val tCold = YouTubeTrackItem(videoId = "cold", title = "Cold", artist = "A")
    val tResolvedSlow = YouTubeTrackItem(videoId = "slow", title = "Slow", artist = "B")
    val tBuffered = YouTubeTrackItem(videoId = "buf", title = "Buffered", artist = "C")
    val warmed = mapOf(
      "slow" to com.example.data.youtube.WarmedStreamInfo("slow", now, resolveLatencyMs = 450L, isHeadBuffered = false),
      "buf" to com.example.data.youtube.WarmedStreamInfo("buf", now, resolveLatencyMs = 210L, isHeadBuffered = true)
    )
    val ranked = com.example.data.youtube.YouTubeStreamPrewarmer.rankTracksForInstantPlay(
      tracks = listOf(tCold, tResolvedSlow, tBuffered),
      warmedMap = warmed
    )
    assertEquals(listOf("buf", "slow", "cold"), ranked.map { it.videoId })
  }
}
