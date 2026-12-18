package com.example

import com.example.data.local.AppBackupBundle
import com.example.data.local.AppBackupManager
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.ReplaySongStat
import com.example.data.local.ReplayStatsSnapshot
import com.example.data.local.ReplayStatsStore
import com.example.model.AppLanguageOption
import com.example.model.AppSettings
import com.example.model.EqSettings
import com.example.model.FastScrollMode
import com.example.model.Playlist
import com.example.model.ReplayGainMode
import com.example.model.ThemeConfig
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeTrackItem
import com.example.model.isLikelyVideoItem
import com.example.player.ReplayGainAnalyzer
import com.example.player.ReplayGainTags
import com.example.player.StereoBalanceAudioProcessor
import com.example.ui.i18n.resolveAppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ExpandedFeaturesUnitTest {

  @Test
  fun backupBundlePreservesSettingsThemePlaylistsFavoritesOffsetsAndStats() {
    val stats = ReplayStatsSnapshot(
      totalPlays = 14L,
      totalListenMs = 420_000L,
      songStats = mapOf(
        "sig_1" to ReplaySongStat(
          signature = "sig_1",
          title = "Midnight Echo",
          artist = "Aurora Synth",
          album = "Neon Skyline",
          genre = "Synthwave",
          artworkPath = "/tmp/cover1.jpg",
          playCount = 9,
          totalMs = 270_000L,
          lastPlayedAt = 1_700_000_000_000L
        )
      )
    )
    val settings = AppSettings(
      appModeOnlineEnabled = false,
      crossfade = true,
      crossfadeDurationSec = 6.5f,
      playPauseFadeMs = 420,
      skipSilenceEnabled = true,
      sleepTimerFadeOut = false,
      loudnessNormalizationEnabled = true,
      replayGainMode = ReplayGainMode.ALBUM,
      playResetsShuffle = true,
      continueToNextAlbum = true,
      dontRepeatInSession = true,
      ignoreShortAudioSec = 25,
      filterNonMusicAudio = true,
      skipNomediaFolders = true,
      libraryFastScrollMode = FastScrollMode.SCROLLBAR,
      ytWifiAudioQuality = YouTubeAudioQuality.OPUS_MAX,
      ytMobileAudioQuality = YouTubeAudioQuality.DATA_SAVER,
      downloadOverWifiOnly = false,
      hideVideosFromHome = true,
      squareVideoThumbnails = true,
      highPerformanceMode = false,
      songCacheLimitMb = 1024,
      showCachedSongsFolder = true,
      stopMusicOnCloseFromRecents = false,
      hideStatusBarInPlayer = true,
      showQueueHistory = true,
      hideSongStatus = true,
      showStatsForNerds = false,
      appLanguageCode = "es",
      eq = EqSettings(
        bassDb = 2.5f,
        midDb = -1.0f,
        trebleDb = 3.0f,
        bandLevelsMb = listOf(200, 100, 0, -150, 300),
        eqPresetName = "Custom",
        stereoBalance = -0.35f,
        spatialAudioEnabled = true,
        spatialAudioStrength = 720
      )
    )
    val theme = ThemeConfig(
      name = "Midnight",
      bgHex = 0xFF0F172A,
      cardHex = 0xFF1E293B,
      textHex = 0xFFF8FAFC,
      accentHex = 0xFF38BDF8,
      tealHex = 0xFF2DD4BF,
      useCoverBg = true,
      showBgInLandscape = false,
      bgBlurDp = 18f,
      bgDimAlpha = 0.45f
    )
    val bundle = AppBackupBundle(
      exportedAtMs = 1_700_000_123_000L,
      settings = settings,
      themeConfig = theme,
      playlists = listOf(
        Playlist(
          id = "pl_night",
          name = "Night Drive",
          trackSignatures = listOf("sig_1", "sig_2"),
          createdAt = 1_700_000_000_100L
        )
      ),
      favorites = setOf("sig_1", "yt|abc123"),
      lyricsOffsetsMs = mapOf("sig_1" to -350L, "sig_2" to 500L),
      replayStats = stats
    )

    assertEquals(AppBackupBundle.CURRENT_VERSION, bundle.version)
    assertEquals(1_700_000_123_000L, bundle.exportedAtMs)
    assertFalse(bundle.settings.appModeOnlineEnabled)
    assertEquals(6.5f, bundle.settings.crossfadeDurationSec, 0.01f)
    assertEquals(ReplayGainMode.ALBUM, bundle.settings.replayGainMode)
    assertEquals(FastScrollMode.SCROLLBAR, bundle.settings.libraryFastScrollMode)
    assertEquals(YouTubeAudioQuality.OPUS_MAX, bundle.settings.ytWifiAudioQuality)
    assertEquals(YouTubeAudioQuality.DATA_SAVER, bundle.settings.ytMobileAudioQuality)
    assertEquals("es", bundle.settings.appLanguageCode)
    assertEquals(-0.35f, bundle.settings.eq.stereoBalance, 0.001f)
    assertTrue(bundle.settings.eq.spatialAudioEnabled)
    assertEquals("Night Drive", bundle.playlists.first().name)
    assertEquals(setOf("sig_1", "yt|abc123"), bundle.favorites)
    assertEquals(-350L, bundle.lyricsOffsetsMs["sig_1"])
    assertEquals("Midnight Echo", bundle.replayStats.songStats["sig_1"]?.title)
    assertTrue(AppBackupManager.decodeBackupJson("invalid-json").isFailure)
  }

  @Test
  fun replayStatsSnapshotAggregatesTopGroupsAndTrimsOverflow() {
    val snapshot = ReplayStatsSnapshot(
      totalPlays = 22L,
      totalListenMs = 950_000L,
      songStats = mapOf(
        "s1" to ReplaySongStat("s1", "Track A", "Artist One", "Album X", "Rock", null, playCount = 10, totalMs = 400_000L, lastPlayedAt = 100L),
        "s2" to ReplaySongStat("s2", "Track B", "Artist One", "Album Y", "Rock", null, playCount = 5, totalMs = 250_000L, lastPlayedAt = 200L),
        "s3" to ReplaySongStat("s3", "Track C", "Artist Two", "Album X", "Jazz", null, playCount = 7, totalMs = 300_000L, lastPlayedAt = 300L),
        "s4" to ReplaySongStat("s4", "Track D", "Unknown Artist", "Single / Unknown Album", "Unclassified", null, playCount = 20, totalMs = 50_000L, lastPlayedAt = 400L)
      )
    )

    assertEquals(listOf("s4", "s1", "s3", "s2"), snapshot.topSongs.map { it.signature })
    assertEquals("Artist One", snapshot.topArtists.first().name)
    assertEquals(15, snapshot.topArtists.first().playCount)
    assertFalse(snapshot.topArtists.any { it.name == "Unknown Artist" })
    assertEquals("Album X", snapshot.topAlbums.first().name)
    assertEquals(17, snapshot.topAlbums.first().playCount)
    assertFalse(snapshot.topAlbums.any { it.name == "Single / Unknown Album" })
    assertEquals("Rock", snapshot.topGenres.first().name)
    assertEquals(15, snapshot.topGenres.first().playCount)
    assertFalse(snapshot.topGenres.any { it.name == "Unclassified" })

    val trimmed = ReplayStatsStore.trimStatsMap(snapshot.songStats, maxEntries = 2)
    assertEquals(2, trimmed.size)
    assertTrue(trimmed.containsKey("s4"))
    assertTrue(trimmed.containsKey("s1"))
  }

  @Test
  fun replayGainAnalyzerSelectsModeNormalizesAndParsesTags() {
    assertEquals(1.0f, ReplayGainAnalyzer.dbToLinearMultiplier(0f), 0.0001f)
    assertEquals(0.5012f, ReplayGainAnalyzer.dbToLinearMultiplier(-6.0f), 0.005f)
    assertEquals(1.4125f, ReplayGainAnalyzer.dbToLinearMultiplier(3.0f), 0.005f)

    val tags = ReplayGainTags(trackGainDb = -4.5f, albumGainDb = -2.0f)
    assertEquals(0f, ReplayGainAnalyzer.selectGainDb(tags, ReplayGainMode.OFF, false), 0.001f)
    assertEquals(-4.5f, ReplayGainAnalyzer.selectGainDb(tags, ReplayGainMode.TRACK, false), 0.001f)
    assertEquals(-2.0f, ReplayGainAnalyzer.selectGainDb(tags, ReplayGainMode.ALBUM, false), 0.001f)
    assertEquals(-4.5f, ReplayGainAnalyzer.selectGainDb(tags, ReplayGainMode.SMART, false, isTrackModePreferAlbum = false), 0.001f)
    assertEquals(-2.0f, ReplayGainAnalyzer.selectGainDb(tags, ReplayGainMode.SMART, false, isTrackModePreferAlbum = true), 0.001f)
    assertEquals(-1.5f, ReplayGainAnalyzer.selectGainDb(ReplayGainTags(), ReplayGainMode.TRACK, true), 0.001f)

    val asciiHeader = "....replaygain_track_gain=-5.25 dB....replaygain_album_gain=+1.10 dB...."
      .toByteArray(StandardCharsets.ISO_8859_1)
    val parsed = ReplayGainAnalyzer.parseFromHeaderBytes(asciiHeader)
    assertEquals(-5.25f, parsed.trackGainDb ?: 0f, 0.01f)
    assertEquals(1.10f, parsed.albumGainDb ?: 0f, 0.01f)
  }

  @Test
  fun stereoBalanceComputesExpectedChannelGains() {
    assertEquals(1.0f to 1.0f, StereoBalanceAudioProcessor.computeChannelGains(0f))
    assertEquals(1.0f to 0.0f, StereoBalanceAudioProcessor.computeChannelGains(-1f))
    assertEquals(0.0f to 1.0f, StereoBalanceAudioProcessor.computeChannelGains(1f))

    val leftHeavy = StereoBalanceAudioProcessor.computeChannelGains(-0.5f)
    assertEquals(1.0f, leftHeavy.first, 0.001f)
    assertEquals(0.5f, leftHeavy.second, 0.001f)

    val rightHeavy = StereoBalanceAudioProcessor.computeChannelGains(0.4f)
    assertEquals(0.6f, rightHeavy.first, 0.001f)
    assertEquals(1.0f, rightHeavy.second, 0.001f)
  }

  @Test
  fun localLibraryFiltersRespectDurationAndNonMusicPaths() {
    assertTrue(LocalLibraryRepository.shouldIncludeAudioDurationSec(12_000L, 0))
    assertFalse(LocalLibraryRepository.shouldIncludeAudioDurationSec(14_000L, 15))
    assertTrue(LocalLibraryRepository.shouldIncludeAudioDurationSec(15_000L, 15))
    assertFalse(LocalLibraryRepository.shouldIncludeAudioDurationSec(29_000L, 30))

    assertTrue(
      LocalLibraryRepository.shouldFilterNonMusicAudio(
        fileName = "PTT-20260101-WA0001.opus",
        folderPath = "WhatsApp/Media/WhatsApp Voice Notes",
        title = "PTT-20260101-WA0001"
      )
    )
    assertTrue(
      LocalLibraryRepository.shouldFilterNonMusicAudio(
        fileName = "chime.ogg",
        folderPath = "Notifications",
        title = "Chime"
      )
    )
    assertFalse(
      LocalLibraryRepository.shouldFilterNonMusicAudio(
        fileName = "01 - Horizon.flac",
        folderPath = "Music/Albums/Horizon",
        title = "Horizon"
      )
    )
  }

  @Test
  fun appStringsResolveAcrossAllNineLanguageOptions() {
    assertEquals(9, AppLanguageOption.entries.size)

    val systemFallback = resolveAppStrings(selectedLanguageCode = "", systemLanguageCode = "en")
    assertEquals("Settings", systemFallback.settingsTitle)
    assertEquals("Songs", systemFallback.tabSongs)

    val systemFrench = resolveAppStrings(selectedLanguageCode = "", systemLanguageCode = "fr")
    assertEquals("Paramètres", systemFrench.settingsTitle)

    val resolvedTitles = AppLanguageOption.entries
      .filter { it != AppLanguageOption.SYSTEM }
      .map { resolveAppStrings(selectedLanguageCode = it.code, systemLanguageCode = "en") }

    assertEquals(8, resolvedTitles.size)
    assertTrue(resolvedTitles.all { it.settingsTitle.isNotBlank() && it.tabSongs.isNotBlank() && it.playerTabPlaying.isNotBlank() })
    assertEquals("Ajustes", resolveAppStrings("es").settingsTitle)
    assertEquals("Einstellungen", resolveAppStrings("de").settingsTitle)
    assertEquals("Ustawienia", resolveAppStrings("pl").settingsTitle)
    assertEquals("Configurações", resolveAppStrings("pt").settingsTitle)
    assertEquals("Pengaturan", resolveAppStrings("id").settingsTitle)
    assertEquals("सेटिंग्स", resolveAppStrings("hi").settingsTitle)
  }

  @Test
  fun youtubeTrackItemVideoDetectionFlagsMusicVideosAndRawYtThumbnails() {
    val officialMv = YouTubeTrackItem(
      videoId = "vid_mv_1",
      title = "Starlight (Official Music Video)",
      artist = "Artist",
      album = "Single",
      thumbnailUrl = "https://lh3.googleusercontent.com/art=w544-h544-l90-rj"
    )
    assertTrue(officialMv.isLikelyVideoItem())

    val rawYtThumb = YouTubeTrackItem(
      videoId = "vid_raw_2",
      title = "Live Session",
      artist = "Band",
      album = "YouTube",
      thumbnailUrl = "https://i.ytimg.com/vi/vid_raw_2/hqdefault.jpg"
    )
    assertTrue(rawYtThumb.isLikelyVideoItem())

    val audioTrack = YouTubeTrackItem(
      videoId = "vid_aud_3",
      title = "Midnight City",
      artist = "M83",
      album = "Hurry Up, We're Dreaming",
      thumbnailUrl = "https://lh3.googleusercontent.com/albumcover=w544-h544-l90-rj"
    )
    assertFalse(audioTrack.isLikelyVideoItem())
  }
}
