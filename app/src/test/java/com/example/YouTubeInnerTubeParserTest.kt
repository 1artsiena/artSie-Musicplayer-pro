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

  @Test
  fun failedProfilePurgesSiblingBackupsWhileKeepingAlternateSources() {
    val base = com.example.model.YouTubeResolvedAudioStream(
      videoId = "alice_vid",
      url = "https://rr1.googlevideo.com/videoplayback?itag=140",
      userAgent = "ua",
      mimeType = "audio/mp4",
      bitrateBps = 128_000,
      codecLabel = "M4A",
      fileExtension = "m4a",
      contentLength = 3_000_000L,
      approxDurationMs = 180_000L,
      expiresAtMs = 2_000_000_000_000L,
      sourceProfileKey = "IOS:20.11.6"
    )
    val siblingSameProfile = base.copy(url = "https://rr1.googlevideo.com/videoplayback?itag=251")
    val alternateProfile = base.copy(
      url = "https://rr2.googlevideo.com/videoplayback?itag=140",
      sourceProfileKey = "ANDROID_VR:1.71.26"
    )
    val mirror = base.copy(
      url = "https://mirror.example/stream/alice",
      sourceProfileKey = "MIRROR"
    )

    val filtered = com.example.data.youtube.InnerTubeClient.filterBackupCandidatesAfterFailure(
      candidates = listOf(base, siblingSameProfile, alternateProfile, mirror),
      failedUrl = base.url,
      failedProfileKey = "IOS:20.11.6"
    )
    assertEquals(listOf("ANDROID_VR:1.71.26", "MIRROR"), filtered.map { it.sourceProfileKey })
  }

  @Test
  fun webViewUrlCleanupPreservesSignatureAndPoTokenEncoding() {
    val rawUrl =
      "https://rr3.googlevideo.com/videoplayback?expire=1800000000&sparams=aitags%2Cclen%2Cdur&sig=AbC%2B123%2Fxyz%3D&range=0-131071&rn=1&rbuf=0"
    val stripped = com.example.data.youtube.YouTubeWebViewExtractor.stripRangeQueryParamsPreserveEncoding(rawUrl)
    assertEquals(
      "https://rr3.googlevideo.com/videoplayback?expire=1800000000&sparams=aitags%2Cclen%2Cdur&sig=AbC%2B123%2Fxyz%3D",
      stripped
    )

    val withPot = com.example.data.youtube.YouTubeWebViewExtractor.appendQueryParamRawIfMissing(
      url = stripped,
      key = "pot",
      rawValue = "Mln%2BAbC%2F123%3D%3D"
    )
    assertEquals("$stripped&pot=Mln%2BAbC%2F123%3D%3D", withPot)
    assertEquals("Mln%2BAbC%2F123%3D%3D", com.example.data.youtube.YouTubeWebViewExtractor.extractRawQueryParam(withPot, "pot"))
  }

  @Test
  fun webViewRenderCrashCircuitBreakerCooldownAndReset() {
    val extractor = com.example.data.youtube.YouTubeWebViewExtractor
    extractor.resetRenderCrashCircuitBreaker()
    try {
      val t0 = 1_000_000L
      assertFalse(extractor.shouldSkipWebViewDueToRecentCrash(t0))

      // First renderer crash backs off for 3 minutes
      extractor.recordRenderProcessCrash(t0)
      assertTrue(extractor.shouldSkipWebViewDueToRecentCrash(t0 + 60_000L))
      assertFalse(extractor.shouldSkipWebViewDueToRecentCrash(t0 + 185_000L))

      // Second crash within 15 minutes extends cooldown to 15 minutes
      extractor.recordRenderProcessCrash(t0 + 200_000L)
      assertTrue(extractor.shouldSkipWebViewDueToRecentCrash(t0 + 200_000L + 10 * 60_000L))
      assertFalse(extractor.shouldSkipWebViewDueToRecentCrash(t0 + 200_000L + 16 * 60_000L))
    } finally {
      extractor.resetRenderCrashCircuitBreaker()
    }
  }

  @Test
  fun artworkUrlUpgradeAndCandidatesPrioritizeHighResolution() {
    val gUserLowRes = "https://lh3.googleusercontent.com/abc_artwork=w120-h120-l90-rj"
    assertEquals(
      "https://lh3.googleusercontent.com/abc_artwork=w1200-h1200-l90-rj",
      com.example.model.upgradeYouTubeArtworkUrl(gUserLowRes)
    )
    val gCandidates = com.example.model.buildYouTubeArtworkCandidateUrls(gUserLowRes, "vid_1")
    assertEquals(
      listOf(
        "https://lh3.googleusercontent.com/abc_artwork=w1200-h1200-l90-rj",
        "https://lh3.googleusercontent.com/abc_artwork=w720-h720-l90-rj",
        gUserLowRes
      ),
      gCandidates
    )

    val ytCandidates = com.example.model.buildYouTubeArtworkCandidateUrls(
      "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      "dQw4w9WgXcQ"
    )
    assertTrue(ytCandidates.contains("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"))
    assertTrue(ytCandidates.contains("https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg"))
  }

  @Test
  fun normalizePlaylistBrowseIdPreservesAlbumAndChannelPrefixes() {
    assertEquals(
      "MPREb_abc123XYZ",
      com.example.data.youtube.InnerTubeClient.normalizePlaylistBrowseId("MPREb_abc123XYZ")
    )
    assertEquals(
      "MPREb_abc123XYZ",
      com.example.data.youtube.InnerTubeClient.normalizePlaylistBrowseId("VLMPREb_abc123XYZ")
    )
    assertEquals(
      "VLPL99887766",
      com.example.data.youtube.InnerTubeClient.normalizePlaylistBrowseId("PL99887766")
    )
    assertEquals(
      "VLRDCLAK5uy_test",
      com.example.data.youtube.InnerTubeClient.normalizePlaylistBrowseId("VLRDCLAK5uy_test")
    )
    assertEquals(
      "FEmusic_charts",
      com.example.data.youtube.InnerTubeClient.normalizePlaylistBrowseId("FEmusic_charts")
    )
  }

  @Test
  fun mergeRecentlyPlayedDeduplicatesPromotesNewestPreservesMetadataAndCaps() {
    val controllerCompanion = com.example.viewmodel.YouTubeHubController
    val seed = (1..25).map { idx ->
      YouTubeTrackItem(
        videoId = "vid_$idx",
        title = "Song $idx",
        artist = "Artist $idx",
        album = "Album $idx",
        durationText = "3:0$idx",
        durationMs = 180_000L + idx,
        thumbnailUrl = "https://img.example/$idx.jpg",
        watchPlaylistId = "RDAMVMvid_$idx"
      )
    }

    // Replaying an older item with stripped fallback metadata promotes it to index 0
    // while keeping its richer artist/album/duration/watchPlaylistId.
    val replayFromTrack = YouTubeTrackItem(
      videoId = "vid_10",
      title = "Song 10",
      artist = "YouTube Music",
      album = "YouTube Music",
      durationText = "",
      durationMs = 0L,
      thumbnailUrl = ""
    )
    val reordered = controllerCompanion.mergeRecentlyPlayed(seed, replayFromTrack)
    assertEquals(25, reordered.size)
    assertEquals("vid_10", reordered.first().videoId)
    assertEquals("Artist 10", reordered.first().artist)
    assertEquals("Album 10", reordered.first().album)
    assertEquals("3:010", reordered.first().durationText)
    assertEquals("RDAMVMvid_10", reordered.first().watchPlaylistId)
    assertEquals(1, reordered.count { it.videoId == "vid_10" })

    // Adding a brand new 26th item evicts the oldest (vid_25)
    val brandNew = YouTubeTrackItem(
      videoId = "vid_new",
      title = "Fresh Track",
      artist = "New Artist"
    )
    val capped = controllerCompanion.mergeRecentlyPlayed(reordered, brandNew)
    assertEquals(25, capped.size)
    assertEquals("vid_new", capped.first().videoId)
    assertFalse(capped.any { it.videoId == "vid_25" })
  }
}
