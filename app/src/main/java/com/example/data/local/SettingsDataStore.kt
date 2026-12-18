package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.ClassicLineEffect
import com.example.model.CoverAnimStyle
import com.example.model.CustomLyricsFont
import com.example.model.EqSettings
import com.example.model.FastScrollMode
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsFontOption
import com.example.model.LyricsSettings
import com.example.model.MainTab
import com.example.model.NowPlayingLayout
import com.example.model.PlayerSheetTab
import com.example.model.PlaylistSubTab
import com.example.model.RepeatMode
import com.example.model.ReplayGainMode
import com.example.model.SortOrder
import com.example.model.YouTubeAudioQuality
import com.example.model.TabTransitionStyle
import com.example.model.ThemeConfig
import com.example.model.VinylAppearance
import com.example.model.VoiceDuckingBehavior
import com.example.model.VoiceTalkBackPreset
import com.example.model.YouTubeTrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class PersistedSessionState(
  val sortOrder: SortOrder = SortOrder.ADDED_DESC,
  val volume: Float = 1.0f,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.OFF,
  val activeTab: MainTab = MainTab.ONLINE,
  val playlistSubTab: PlaylistSubTab = PlaylistSubTab.LAST_ADDED,
  val activePlayerTab: PlayerSheetTab = PlayerSheetTab.NOW_PLAYING,
  val isLibraryPaneHidden: Boolean = false,
  val lastTrackId: String = "",
  val lastPositionMs: Long = 0L
)

private val Context.musicDataStore by preferencesDataStore(name = "music_player_pro_prefs")

class SettingsDataStore(private val context: Context) {

  private object Keys {
    // Theme
    val THEME_NAME = stringPreferencesKey("theme_name")
    val BG_HEX = longPreferencesKey("bg_hex")
    val CARD_HEX = longPreferencesKey("card_hex")
    val TEXT_HEX = longPreferencesKey("text_hex")
    val ACCENT_HEX = longPreferencesKey("accent_hex")
    val TEAL_HEX = longPreferencesKey("teal_hex")
    val USE_COVER_BG = booleanPreferencesKey("use_cover_bg")
    val SHOW_BG_IN_LANDSCAPE = booleanPreferencesKey("show_bg_in_landscape")
    val CUSTOM_BG_PATH = stringPreferencesKey("custom_bg_path")
    val CUSTOM_BG_VIDEO_PATH = stringPreferencesKey("custom_bg_video_path")
    val CUSTOM_FALLBACK_COVER = stringPreferencesKey("custom_fallback_cover")
    val BG_BLUR = floatPreferencesKey("bg_blur")
    val BG_DIM = floatPreferencesKey("bg_dim")
    val THEME_V13_DEFAULT_MIGRATED = booleanPreferencesKey("theme_v13_default_migrated")

    // Audio & EQ
    val APP_MODE_ONLINE = booleanPreferencesKey("app_mode_online_enabled")
    val CROSSFADE = booleanPreferencesKey("crossfade")
    val CROSSFADE_DURATION_SEC = floatPreferencesKey("crossfade_duration_sec")
    val PLAY_PAUSE_FADE_MS = intPreferencesKey("play_pause_fade_ms")
    val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
    val SLEEP_TIMER_FADE_OUT = booleanPreferencesKey("sleep_timer_fade_out")
    val LOUDNESS_NORMALIZATION = booleanPreferencesKey("loudness_normalization_enabled")
    val REPLAY_GAIN_MODE = stringPreferencesKey("replay_gain_mode")
    val PLAY_RESETS_SHUFFLE = booleanPreferencesKey("play_resets_shuffle")
    val CONTINUE_TO_NEXT_ALBUM = booleanPreferencesKey("continue_to_next_album")
    val DONT_REPEAT_IN_SESSION = booleanPreferencesKey("dont_repeat_in_session")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val BIT_PERFECT_USB_ENABLED = booleanPreferencesKey("bit_perfect_usb_enabled")
    val EQ_BASS = floatPreferencesKey("eq_bass")
    val EQ_MID = floatPreferencesKey("eq_mid")
    val EQ_TREBLE = floatPreferencesKey("eq_treble")
    val EQ_BAND_LEVELS_JSON = stringPreferencesKey("eq_band_levels_json")
    val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
    val STUDIO_CLARITY = booleanPreferencesKey("studio_clarity")
    val BASS_BOOST = intPreferencesKey("bass_boost")
    val LOUDNESS_MB = intPreferencesKey("loudness_mb")
    val STEREO_BALANCE = floatPreferencesKey("stereo_balance")
    val SPATIAL_AUDIO_ENABLED = booleanPreferencesKey("spatial_audio_enabled")
    val SPATIAL_AUDIO_STRENGTH = intPreferencesKey("spatial_audio_strength")

    // Lyrics
    val LYRICS_STYLE = stringPreferencesKey("lyrics_style")
    val LYRICS_FONT = stringPreferencesKey("lyrics_font")
    val LYRICS_CUSTOM_FONTS_JSON = stringPreferencesKey("lyrics_custom_fonts_json")
    val LYRICS_ACTIVE_CUSTOM_FONT_ID = stringPreferencesKey("lyrics_active_custom_font_id")
    val LYRICS_SIZE = floatPreferencesKey("lyrics_size")
    val LYRICS_V1_HEX = longPreferencesKey("lyrics_v1_hex")
    val LYRICS_V2_HEX = longPreferencesKey("lyrics_v2_hex")
    val LYRICS_DUET_HEX = longPreferencesKey("lyrics_duet_hex")
    val LYRICS_BASE_HEX = longPreferencesKey("lyrics_base_hex")
    val LYRICS_STROKE_EN = booleanPreferencesKey("lyrics_stroke_en")
    val LYRICS_STROKE_WIDTH = floatPreferencesKey("lyrics_stroke_width")
    val LYRICS_BASE_STROKE_HEX = longPreferencesKey("lyrics_base_stroke_hex")
    val LYRICS_HIGHLIGHT_STROKE_HEX = longPreferencesKey("lyrics_highlight_stroke_hex")
    val LYRICS_SHADOW_EN = booleanPreferencesKey("lyrics_shadow_en")
    val LYRICS_SHADOW_HEX = longPreferencesKey("lyrics_shadow_hex")
    val LYRICS_SHADOW_BLUR = floatPreferencesKey("lyrics_shadow_blur")
    val LYRICS_SHADOW_OPACITY = floatPreferencesKey("lyrics_shadow_opacity")
    val LYRICS_SHADOW_OFFSET_Y = floatPreferencesKey("lyrics_shadow_offset_y")
    val LYRICS_CLASSIC_EFFECT = stringPreferencesKey("lyrics_classic_effect")
    val LYRICS_CLASSIC_HIGHLIGHT_HEX = longPreferencesKey("lyrics_classic_highlight_hex")
    val LYRICS_CLASSIC_INACTIVE_HEX = longPreferencesKey("lyrics_classic_inactive_hex")
    val LYRICS_CLASSIC_INACTIVE_OPACITY = floatPreferencesKey("lyrics_classic_inactive_opacity")
    val LYRICS_CLASSIC_CENTER_ALIGN = booleanPreferencesKey("lyrics_classic_center_align")
    val LYRICS_KINETIC_ALL_CAPS = booleanPreferencesKey("lyrics_kinetic_all_caps")
    val LYRICS_KINETIC_TEXT_HEX = longPreferencesKey("lyrics_kinetic_text_hex")
    val LYRICS_KINETIC_GLOW_HEX = longPreferencesKey("lyrics_kinetic_glow_hex")
    val LYRICS_KINETIC_GLOW_INTENSITY = floatPreferencesKey("lyrics_kinetic_glow_intensity")
    val LYRICS_KINETIC_CLEAR_AREA = floatPreferencesKey("lyrics_kinetic_clear_area")
    val LYRICS_KINETIC_SMALL_SIZE_SP = floatPreferencesKey("lyrics_kinetic_small_size_sp")
    val LYRICS_KINETIC_MEDIUM_SCALE = floatPreferencesKey("lyrics_kinetic_medium_scale")
    val LYRICS_KINETIC_LARGE_SCALE = floatPreferencesKey("lyrics_kinetic_large_scale")
    val LYRICS_KINETIC_STROKE_EN = booleanPreferencesKey("lyrics_kinetic_stroke_en")
    val KINETIC_CLEAR_V13_MIGRATED = booleanPreferencesKey("kinetic_clear_v13_migrated")
    val LYRICS_STYLE_KINETIC_V13_MIGRATED = booleanPreferencesKey("lyrics_style_kinetic_v13_migrated")
    val LYRICS_SIZE_BASE_DEFAULT_MIGRATED = booleanPreferencesKey("lyrics_size_base_default_migrated")
    val LYRICS_TAB_DEFAULT_V2_MIGRATED = booleanPreferencesKey("lyrics_tab_default_v2_migrated")

    // Motion & UI & Sync
    val COVER_ANIM = stringPreferencesKey("cover_anim")
    val COVER_SPEED = floatPreferencesKey("cover_speed")
    val COVER_BEAT_BOUNCE = booleanPreferencesKey("cover_beat_bounce")
    val COVER_BOUNCE_INTENSITY = floatPreferencesKey("cover_bounce_intensity")
    val COVER_DISC_SIZE_PERCENT = floatPreferencesKey("cover_disc_size_percent")
    val NOW_PLAYING_LAYOUT = stringPreferencesKey("now_playing_layout")
    val VINYL_APPEARANCE = stringPreferencesKey("vinyl_appearance")
    val SPIN_COVER_ART = booleanPreferencesKey("spin_cover_art")
    val TAB_TRANSITION = stringPreferencesKey("tab_transition")
    val INFINITE_SWIPE = booleanPreferencesKey("infinite_swipe")
    val CORNER_RADIUS = floatPreferencesKey("corner_radius")
    val MOTION_UI_DEFAULT_MIGRATED = booleanPreferencesKey("motion_ui_default_migrated")
    val COVER_BOUNCE_OFF_V2_MIGRATED = booleanPreferencesKey("cover_bounce_off_v2_migrated")
    val AUTO_SYNC = booleanPreferencesKey("auto_sync")
    val PRUNE_DELETED = booleanPreferencesKey("prune_deleted")
    val HAS_COMPLETED_SYNC_ONBOARDING = booleanPreferencesKey("has_completed_sync_onboarding")
    val HAS_COMPLETED_QUICK_TUTORIAL = booleanPreferencesKey("has_completed_quick_tutorial")
    val MEDIASTORE_AUTO_SCAN = booleanPreferencesKey("mediastore_auto_scan")
    val SKIP_SHORT_CLIPS_15S = booleanPreferencesKey("skip_short_clips_15s")
    val IGNORE_SHORT_AUDIO_SEC = intPreferencesKey("ignore_short_audio_sec")
    val FILTER_NON_MUSIC_AUDIO = booleanPreferencesKey("filter_non_music_audio")
    val SKIP_NOMEDIA_FOLDERS = booleanPreferencesKey("skip_nomedia_folders")
    val LIBRARY_FAST_SCROLL_MODE = stringPreferencesKey("library_fast_scroll_mode")
    val TALKBACK_ENABLED = booleanPreferencesKey("talkback_enabled")
    val TALKBACK_ANNOUNCE_TRACKS = booleanPreferencesKey("talkback_announce_tracks")
    val TALKBACK_VOLUME = floatPreferencesKey("talkback_volume")
    val TALKBACK_PRESET = stringPreferencesKey("talkback_preset")
    val TALKBACK_VOICE_NAME = stringPreferencesKey("talkback_voice_name")
    val TALKBACK_PITCH = floatPreferencesKey("talkback_pitch")
    val TALKBACK_SPEED = floatPreferencesKey("talkback_speed")
    val TALKBACK_FIL_DEFAULT_MIGRATED = booleanPreferencesKey("talkback_fil_default_migrated")
    val TALKBACK_DUCKING_BEHAVIOR = stringPreferencesKey("talkback_ducking_behavior")
    val TALKBACK_DUCK_LEVEL = floatPreferencesKey("talkback_duck_level")
    val OFF_DEFAULTS_V1_MIGRATED = booleanPreferencesKey("off_defaults_v1_migrated")
    val CUSTOM_SOUNDFONT_PATH = stringPreferencesKey("custom_soundfont_path")
    val CUSTOM_SOUNDFONT_NAME = stringPreferencesKey("custom_soundfont_name")
    val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    val LAST_SYNC_DIFF = stringPreferencesKey("last_sync_diff")
    val EXCLUDED_FOLDER_PATHS = stringSetPreferencesKey("excluded_folder_paths")
    val YT_AUDIO_QUALITY = stringPreferencesKey("yt_audio_quality")
    val YT_WIFI_AUDIO_QUALITY = stringPreferencesKey("yt_wifi_audio_quality")
    val YT_MOBILE_AUDIO_QUALITY = stringPreferencesKey("yt_mobile_audio_quality")
    val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
    val DOWNLOAD_OVER_WIFI_ONLY = booleanPreferencesKey("download_over_wifi_only")
    val YT_RADIO_AUTO_QUEUE = booleanPreferencesKey("yt_radio_auto_queue")
    val HIDE_VIDEOS_FROM_HOME = booleanPreferencesKey("hide_videos_from_home")
    val SQUARE_VIDEO_THUMBNAILS = booleanPreferencesKey("square_video_thumbnails")
    val HIGH_PERFORMANCE_MODE = booleanPreferencesKey("high_performance_mode")
    val SONG_CACHE_LIMIT_MB = intPreferencesKey("song_cache_limit_mb")
    val SHOW_CACHED_SONGS_FOLDER = booleanPreferencesKey("show_cached_songs_folder")
    val STOP_MUSIC_ON_CLOSE_FROM_RECENTS = booleanPreferencesKey("stop_music_on_close_from_recents")
    val HIDE_STATUS_BAR_IN_PLAYER = booleanPreferencesKey("hide_status_bar_in_player")
    val SHOW_QUEUE_HISTORY = booleanPreferencesKey("show_queue_history")
    val HIDE_SONG_STATUS = booleanPreferencesKey("hide_song_status")
    val SHOW_STATS_FOR_NERDS = booleanPreferencesKey("show_stats_for_nerds")
    val APP_LANGUAGE_CODE = stringPreferencesKey("app_language_code")

    // Session & Playback State
    val SORT_ORDER = stringPreferencesKey("session_sort_order")
    val PLAYBACK_VOLUME = floatPreferencesKey("session_playback_volume")
    val SHUFFLE_ENABLED = booleanPreferencesKey("session_shuffle_enabled")
    val REPEAT_MODE = stringPreferencesKey("session_repeat_mode")
    val ACTIVE_MAIN_TAB = stringPreferencesKey("session_active_main_tab")
    val PLAYLIST_SUB_TAB = stringPreferencesKey("session_playlist_sub_tab")
    val ACTIVE_PLAYER_TAB = stringPreferencesKey("session_active_player_tab")
    val LIBRARY_PANE_HIDDEN = booleanPreferencesKey("session_library_pane_hidden")
    val LAST_TRACK_ID = stringPreferencesKey("session_last_track_id")
    val LAST_POSITION_MS = longPreferencesKey("session_last_position_ms")
    val LYRICS_OFFSETS_JSON = stringPreferencesKey("lyrics_offsets_json")
    val YOUTUBE_RECENTLY_PLAYED_JSON = stringPreferencesKey("youtube_recently_played_json")
  }

  val lyricsOffsetsFlow: Flow<Map<String, Long>> = context.musicDataStore.data.map { p ->
    decodeLyricsOffsets(p[Keys.LYRICS_OFFSETS_JSON])
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  val youtubeRecentlyPlayedFlow: Flow<List<YouTubeTrackItem>> = context.musicDataStore.data.map { p ->
    decodeYouTubeRecentlyPlayed(p[Keys.YOUTUBE_RECENTLY_PLAYED_JSON])
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  val sessionStateFlow: Flow<PersistedSessionState> = context.musicDataStore.data.map { p ->
    val d = PersistedSessionState()
    PersistedSessionState(
      sortOrder = safeEnum(p[Keys.SORT_ORDER], d.sortOrder),
      volume = (p[Keys.PLAYBACK_VOLUME] ?: d.volume).coerceIn(0f, 1f),
      shuffleEnabled = p[Keys.SHUFFLE_ENABLED] ?: d.shuffleEnabled,
      repeatMode = safeEnum(p[Keys.REPEAT_MODE], d.repeatMode),
      activeTab = when (p[Keys.ACTIVE_MAIN_TAB]) {
        "ALBUMS" -> MainTab.FOLDERS
        "GENRES" -> MainTab.ONLINE
        else -> safeEnum(p[Keys.ACTIVE_MAIN_TAB], d.activeTab)
      },
      playlistSubTab = safeEnum(p[Keys.PLAYLIST_SUB_TAB], d.playlistSubTab),
      activePlayerTab = safeEnum(p[Keys.ACTIVE_PLAYER_TAB], d.activePlayerTab),
      isLibraryPaneHidden = p[Keys.LIBRARY_PANE_HIDDEN] ?: d.isLibraryPaneHidden,
      lastTrackId = p[Keys.LAST_TRACK_ID] ?: d.lastTrackId,
      lastPositionMs = (p[Keys.LAST_POSITION_MS] ?: d.lastPositionMs).coerceAtLeast(0L)
    )
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  val themeConfigFlow: Flow<ThemeConfig> = context.musicDataStore.data.map { p ->
    val d = ThemeConfig()
    ThemeConfig(
      name = p[Keys.THEME_NAME] ?: d.name,
      bgHex = p[Keys.BG_HEX] ?: d.bgHex,
      cardHex = p[Keys.CARD_HEX] ?: d.cardHex,
      textHex = p[Keys.TEXT_HEX] ?: d.textHex,
      accentHex = p[Keys.ACCENT_HEX] ?: d.accentHex,
      tealHex = p[Keys.TEAL_HEX] ?: d.tealHex,
      useCoverBg = p[Keys.USE_COVER_BG] ?: d.useCoverBg,
      showBgInLandscape = p[Keys.SHOW_BG_IN_LANDSCAPE] ?: d.showBgInLandscape,
      customBgPath = p[Keys.CUSTOM_BG_PATH] ?: d.customBgPath,
      customBgVideoPath = p[Keys.CUSTOM_BG_VIDEO_PATH] ?: d.customBgVideoPath,
      customFallbackCoverPath = p[Keys.CUSTOM_FALLBACK_COVER] ?: d.customFallbackCoverPath,
      bgBlurDp = if (p[Keys.THEME_V13_DEFAULT_MIGRATED] != true) d.bgBlurDp else (p[Keys.BG_BLUR] ?: d.bgBlurDp),
      bgDimAlpha = if (p[Keys.THEME_V13_DEFAULT_MIGRATED] != true) d.bgDimAlpha else (p[Keys.BG_DIM] ?: d.bgDimAlpha)
    )
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  val appSettingsFlow: Flow<AppSettings> = context.musicDataStore.data.map { p ->
    val d = AppSettings()
    val legacyCrossfade = p[Keys.CROSSFADE] ?: d.crossfade
    val crossfadeSec = (p[Keys.CROSSFADE_DURATION_SEC] ?: if (legacyCrossfade) d.crossfadeDurationSec else 0f)
      .coerceIn(0f, 12f)
    val legacySkipShort = p[Keys.SKIP_SHORT_CLIPS_15S] ?: d.skipShortClipsUnder15s
    val shortSec = (p[Keys.IGNORE_SHORT_AUDIO_SEC] ?: if (legacySkipShort) 15 else 0).coerceIn(0, 60)
    val legacyYtQuality = safeEnum(p[Keys.YT_AUDIO_QUALITY], d.ytAudioQuality)
    AppSettings(
      appModeOnlineEnabled = p[Keys.APP_MODE_ONLINE] ?: d.appModeOnlineEnabled,
      crossfade = crossfadeSec > 0.05f,
      crossfadeDurationSec = crossfadeSec,
      playPauseFadeMs = (p[Keys.PLAY_PAUSE_FADE_MS] ?: d.playPauseFadeMs).coerceIn(0, 1500),
      skipSilenceEnabled = p[Keys.SKIP_SILENCE] ?: d.skipSilenceEnabled,
      sleepTimerFadeOut = p[Keys.SLEEP_TIMER_FADE_OUT] ?: d.sleepTimerFadeOut,
      loudnessNormalizationEnabled = p[Keys.LOUDNESS_NORMALIZATION] ?: d.loudnessNormalizationEnabled,
      replayGainMode = safeEnum(p[Keys.REPLAY_GAIN_MODE], d.replayGainMode),
      playResetsShuffle = p[Keys.PLAY_RESETS_SHUFFLE] ?: d.playResetsShuffle,
      continueToNextAlbum = p[Keys.CONTINUE_TO_NEXT_ALBUM] ?: d.continueToNextAlbum,
      dontRepeatInSession = p[Keys.DONT_REPEAT_IN_SESSION] ?: d.dontRepeatInSession,
      playbackSpeed = p[Keys.PLAYBACK_SPEED] ?: d.playbackSpeed,
      bitPerfectUsbEnabled = p[Keys.BIT_PERFECT_USB_ENABLED] ?: d.bitPerfectUsbEnabled,
      eq = EqSettings(
        bassDb = p[Keys.EQ_BASS] ?: d.eq.bassDb,
        midDb = p[Keys.EQ_MID] ?: d.eq.midDb,
        trebleDb = p[Keys.EQ_TREBLE] ?: d.eq.trebleDb,
        bandLevelsMb = decodeIntList(p[Keys.EQ_BAND_LEVELS_JSON]),
        eqPresetName = p[Keys.EQ_PRESET_NAME] ?: d.eq.eqPresetName,
        studioClarityEnabled = p[Keys.STUDIO_CLARITY] ?: d.eq.studioClarityEnabled,
        bassBoostStrength = (p[Keys.BASS_BOOST] ?: d.eq.bassBoostStrength).coerceIn(0, 1000),
        loudnessGainMb = (p[Keys.LOUDNESS_MB] ?: d.eq.loudnessGainMb).coerceIn(0, 1200),
        stereoBalance = (p[Keys.STEREO_BALANCE] ?: d.eq.stereoBalance).coerceIn(-1f, 1f),
        spatialAudioEnabled = p[Keys.SPATIAL_AUDIO_ENABLED] ?: d.eq.spatialAudioEnabled,
        spatialAudioStrength = (p[Keys.SPATIAL_AUDIO_STRENGTH] ?: d.eq.spatialAudioStrength).coerceIn(0, 1000)
      ),
      lyrics = LyricsSettings(
        style = if (p[Keys.LYRICS_STYLE_KINETIC_V13_MIGRATED] != true) {
          d.lyrics.style
        } else {
          safeEnum(p[Keys.LYRICS_STYLE], d.lyrics.style)
        },
        font = if (p[Keys.LYRICS_TAB_DEFAULT_V2_MIGRATED] != true) {
          d.lyrics.font
        } else {
          safeEnum(p[Keys.LYRICS_FONT], d.lyrics.font)
        },
        customFonts = decodeCustomFonts(p[Keys.LYRICS_CUSTOM_FONTS_JSON]),
        activeCustomFontId = p[Keys.LYRICS_ACTIVE_CUSTOM_FONT_ID] ?: d.lyrics.activeCustomFontId,
        textSizeSp = if (p[Keys.LYRICS_SIZE_BASE_DEFAULT_MIGRATED] != true) {
          d.lyrics.textSizeSp
        } else {
          (p[Keys.LYRICS_SIZE] ?: d.lyrics.textSizeSp).coerceIn(14f, 60f)
        },
        v1ColorHex = p[Keys.LYRICS_V1_HEX] ?: d.lyrics.v1ColorHex,
        v2ColorHex = p[Keys.LYRICS_V2_HEX] ?: d.lyrics.v2ColorHex,
        duetColorHex = p[Keys.LYRICS_DUET_HEX] ?: d.lyrics.duetColorHex,
        baseColorHex = if (p[Keys.LYRICS_SIZE_BASE_DEFAULT_MIGRATED] != true) {
          d.lyrics.baseColorHex
        } else {
          p[Keys.LYRICS_BASE_HEX] ?: d.lyrics.baseColorHex
        },
        strokeEnabled = p[Keys.LYRICS_STROKE_EN] ?: d.lyrics.strokeEnabled,
        strokeWidthPx = if (p[Keys.LYRICS_TAB_DEFAULT_V2_MIGRATED] != true) {
          d.lyrics.strokeWidthPx
        } else {
          (p[Keys.LYRICS_STROKE_WIDTH] ?: d.lyrics.strokeWidthPx).coerceIn(1f, 12f)
        },
        baseStrokeColorHex = p[Keys.LYRICS_BASE_STROKE_HEX] ?: d.lyrics.baseStrokeColorHex,
        highlightStrokeColorHex = p[Keys.LYRICS_HIGHLIGHT_STROKE_HEX] ?: d.lyrics.highlightStrokeColorHex,
        shadowEnabled = if (p[Keys.LYRICS_TAB_DEFAULT_V2_MIGRATED] != true) {
          d.lyrics.shadowEnabled
        } else {
          p[Keys.LYRICS_SHADOW_EN] ?: d.lyrics.shadowEnabled
        },
        shadowColorHex = p[Keys.LYRICS_SHADOW_HEX] ?: d.lyrics.shadowColorHex,
        shadowBlurDp = p[Keys.LYRICS_SHADOW_BLUR] ?: d.lyrics.shadowBlurDp,
        shadowOpacity = p[Keys.LYRICS_SHADOW_OPACITY] ?: d.lyrics.shadowOpacity,
        shadowOffsetYDp = p[Keys.LYRICS_SHADOW_OFFSET_Y] ?: d.lyrics.shadowOffsetYDp,
        classicEffect = safeEnum(p[Keys.LYRICS_CLASSIC_EFFECT], d.lyrics.classicEffect),
        classicHighlightColorHex = p[Keys.LYRICS_CLASSIC_HIGHLIGHT_HEX] ?: d.lyrics.classicHighlightColorHex,
        classicInactiveColorHex = p[Keys.LYRICS_CLASSIC_INACTIVE_HEX] ?: d.lyrics.classicInactiveColorHex,
        classicInactiveOpacity = (p[Keys.LYRICS_CLASSIC_INACTIVE_OPACITY] ?: d.lyrics.classicInactiveOpacity).coerceIn(0.15f, 0.80f),
        classicCenterAlign = p[Keys.LYRICS_CLASSIC_CENTER_ALIGN] ?: d.lyrics.classicCenterAlign,
        kineticAllCaps = p[Keys.LYRICS_KINETIC_ALL_CAPS] ?: d.lyrics.kineticAllCaps,
        kineticTextColorHex = p[Keys.LYRICS_KINETIC_TEXT_HEX] ?: d.lyrics.kineticTextColorHex,
        kineticGlowColorHex = p[Keys.LYRICS_KINETIC_GLOW_HEX] ?: d.lyrics.kineticGlowColorHex,
        kineticGlowIntensity = (p[Keys.LYRICS_KINETIC_GLOW_INTENSITY] ?: d.lyrics.kineticGlowIntensity).coerceIn(0f, 1f),
        kineticSpotlightClearScale = (
          if (p[Keys.KINETIC_CLEAR_V13_MIGRATED] != true) d.lyrics.kineticSpotlightClearScale
          else (p[Keys.LYRICS_KINETIC_CLEAR_AREA] ?: d.lyrics.kineticSpotlightClearScale)
          ).coerceIn(0.35f, 1.85f),
        kineticSmallSizeSp = (p[Keys.LYRICS_KINETIC_SMALL_SIZE_SP] ?: d.lyrics.kineticSmallSizeSp).coerceIn(12f, 26f),
        kineticMediumScale = (p[Keys.LYRICS_KINETIC_MEDIUM_SCALE] ?: d.lyrics.kineticMediumScale).coerceIn(1.3f, 2.8f),
        kineticLargeScale = (p[Keys.LYRICS_KINETIC_LARGE_SCALE] ?: d.lyrics.kineticLargeScale).coerceIn(2.0f, 4.2f),
        kineticStrokeEnabled = p[Keys.LYRICS_KINETIC_STROKE_EN] ?: d.lyrics.kineticStrokeEnabled
      ),
      coverAnim = if (p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true) {
        d.coverAnim
      } else {
        safeEnum(p[Keys.COVER_ANIM], d.coverAnim)
      },
      coverAnimSpeed = if (p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true) {
        d.coverAnimSpeed
      } else {
        p[Keys.COVER_SPEED] ?: d.coverAnimSpeed
      },
      coverBeatBounce = if (
        p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true ||
        p[Keys.COVER_BOUNCE_OFF_V2_MIGRATED] != true
      ) {
        d.coverBeatBounce
      } else {
        p[Keys.COVER_BEAT_BOUNCE] ?: d.coverBeatBounce
      },
      coverBounceIntensity = (
        if (p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true) d.coverBounceIntensity
        else p[Keys.COVER_BOUNCE_INTENSITY] ?: d.coverBounceIntensity
        ).coerceIn(0f, 2f),
      coverDiscSizePercent = (
        if (p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true) d.coverDiscSizePercent
        else p[Keys.COVER_DISC_SIZE_PERCENT] ?: d.coverDiscSizePercent
        ).coerceIn(60f, 130f),
      nowPlayingLayout = safeEnum(p[Keys.NOW_PLAYING_LAYOUT], d.nowPlayingLayout),
      vinylAppearance = safeEnum(p[Keys.VINYL_APPEARANCE], d.vinylAppearance),
      spinCoverArt = p[Keys.SPIN_COVER_ART] ?: d.spinCoverArt,
      tabTransition = TabTransitionStyle.NONE,
      infiniteSwipe = false,
      cornerRadiusDp = if (p[Keys.MOTION_UI_DEFAULT_MIGRATED] != true) {
        d.cornerRadiusDp
      } else {
        p[Keys.CORNER_RADIUS] ?: d.cornerRadiusDp
      },
      autoSyncOnStart = p[Keys.AUTO_SYNC] ?: d.autoSyncOnStart,
      pruneDeletedOnSync = p[Keys.PRUNE_DELETED] ?: d.pruneDeletedOnSync,
      hasCompletedSyncOnboarding = p[Keys.HAS_COMPLETED_SYNC_ONBOARDING] ?: d.hasCompletedSyncOnboarding,
      hasCompletedQuickTutorial = p[Keys.HAS_COMPLETED_QUICK_TUTORIAL] ?: d.hasCompletedQuickTutorial,
      mediaStoreAutoScanEnabled = p[Keys.MEDIASTORE_AUTO_SCAN] ?: d.mediaStoreAutoScanEnabled,
      skipShortClipsUnder15s = shortSec > 0,
      ignoreShortAudioSec = shortSec,
      filterNonMusicAudio = p[Keys.FILTER_NON_MUSIC_AUDIO] ?: d.filterNonMusicAudio,
      skipNomediaFolders = p[Keys.SKIP_NOMEDIA_FOLDERS] ?: d.skipNomediaFolders,
      libraryFastScrollMode = safeEnum(p[Keys.LIBRARY_FAST_SCROLL_MODE], d.libraryFastScrollMode),
      talkBackEnabled = if (p[Keys.OFF_DEFAULTS_V1_MIGRATED] != true) d.talkBackEnabled else (p[Keys.TALKBACK_ENABLED] ?: d.talkBackEnabled),
      talkBackAnnounceTracks = if (p[Keys.OFF_DEFAULTS_V1_MIGRATED] != true) d.talkBackAnnounceTracks else (p[Keys.TALKBACK_ANNOUNCE_TRACKS] ?: d.talkBackAnnounceTracks),
      talkBackVolume = (p[Keys.TALKBACK_VOLUME] ?: d.talkBackVolume).coerceIn(0f, 1f),
      talkBackPreset = if (p[Keys.TALKBACK_FIL_DEFAULT_MIGRATED] != true) {
        d.talkBackPreset
      } else {
        safeEnum(p[Keys.TALKBACK_PRESET], d.talkBackPreset)
      },
      talkBackVoiceName = if (p[Keys.TALKBACK_FIL_DEFAULT_MIGRATED] != true) {
        d.talkBackVoiceName
      } else {
        p[Keys.TALKBACK_VOICE_NAME] ?: d.talkBackVoiceName
      },
      talkBackPitch = (
        if (p[Keys.TALKBACK_FIL_DEFAULT_MIGRATED] != true) d.talkBackPitch
        else p[Keys.TALKBACK_PITCH] ?: d.talkBackPitch
        ).coerceIn(0.6f, 1.6f),
      talkBackSpeed = (
        if (p[Keys.TALKBACK_FIL_DEFAULT_MIGRATED] != true) d.talkBackSpeed
        else p[Keys.TALKBACK_SPEED] ?: d.talkBackSpeed
        ).coerceIn(0.7f, 1.6f),
      talkBackDuckingBehavior = safeEnum(p[Keys.TALKBACK_DUCKING_BEHAVIOR], d.talkBackDuckingBehavior),
      talkBackDuckLevel = (p[Keys.TALKBACK_DUCK_LEVEL] ?: d.talkBackDuckLevel).coerceIn(0.05f, 0.70f),
      customSoundFontPath = p[Keys.CUSTOM_SOUNDFONT_PATH] ?: d.customSoundFontPath,
      customSoundFontName = p[Keys.CUSTOM_SOUNDFONT_NAME] ?: d.customSoundFontName,
      lastSyncAt = p[Keys.LAST_SYNC_AT] ?: d.lastSyncAt,
      lastSyncDiff = p[Keys.LAST_SYNC_DIFF] ?: d.lastSyncDiff,
      excludedFolderPaths = p[Keys.EXCLUDED_FOLDER_PATHS] ?: d.excludedFolderPaths,
      ytAudioQuality = legacyYtQuality,
      ytWifiAudioQuality = safeEnum(p[Keys.YT_WIFI_AUDIO_QUALITY], legacyYtQuality),
      ytMobileAudioQuality = safeEnum(p[Keys.YT_MOBILE_AUDIO_QUALITY], d.ytMobileAudioQuality),
      downloadQuality = safeEnum(p[Keys.DOWNLOAD_QUALITY], legacyYtQuality),
      downloadOverWifiOnly = p[Keys.DOWNLOAD_OVER_WIFI_ONLY] ?: d.downloadOverWifiOnly,
      ytRadioAutoQueue = p[Keys.YT_RADIO_AUTO_QUEUE] ?: d.ytRadioAutoQueue,
      hideVideosFromHome = p[Keys.HIDE_VIDEOS_FROM_HOME] ?: d.hideVideosFromHome,
      squareVideoThumbnails = p[Keys.SQUARE_VIDEO_THUMBNAILS] ?: d.squareVideoThumbnails,
      highPerformanceMode = p[Keys.HIGH_PERFORMANCE_MODE] ?: d.highPerformanceMode,
      songCacheLimitMb = (p[Keys.SONG_CACHE_LIMIT_MB] ?: d.songCacheLimitMb).coerceIn(128, 2048),
      showCachedSongsFolder = p[Keys.SHOW_CACHED_SONGS_FOLDER] ?: d.showCachedSongsFolder,
      stopMusicOnCloseFromRecents = p[Keys.STOP_MUSIC_ON_CLOSE_FROM_RECENTS] ?: d.stopMusicOnCloseFromRecents,
      hideStatusBarInPlayer = p[Keys.HIDE_STATUS_BAR_IN_PLAYER] ?: d.hideStatusBarInPlayer,
      showQueueHistory = p[Keys.SHOW_QUEUE_HISTORY] ?: d.showQueueHistory,
      hideSongStatus = p[Keys.HIDE_SONG_STATUS] ?: d.hideSongStatus,
      showStatsForNerds = p[Keys.SHOW_STATS_FOR_NERDS] ?: d.showStatsForNerds,
      appLanguageCode = p[Keys.APP_LANGUAGE_CODE] ?: d.appLanguageCode
    )
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  suspend fun saveThemeConfig(t: ThemeConfig) {
    context.musicDataStore.edit { p ->
      p[Keys.THEME_NAME] = t.name
      p[Keys.BG_HEX] = t.bgHex
      p[Keys.CARD_HEX] = t.cardHex
      p[Keys.TEXT_HEX] = t.textHex
      p[Keys.ACCENT_HEX] = t.accentHex
      p[Keys.TEAL_HEX] = t.tealHex
      p[Keys.USE_COVER_BG] = t.useCoverBg
      p[Keys.SHOW_BG_IN_LANDSCAPE] = t.showBgInLandscape
      p[Keys.CUSTOM_BG_PATH] = t.customBgPath
      p[Keys.CUSTOM_BG_VIDEO_PATH] = t.customBgVideoPath
      p[Keys.CUSTOM_FALLBACK_COVER] = t.customFallbackCoverPath
      p[Keys.BG_BLUR] = t.bgBlurDp
      p[Keys.BG_DIM] = t.bgDimAlpha
      p[Keys.THEME_V13_DEFAULT_MIGRATED] = true
    }
  }

  suspend fun saveAppSettings(s: AppSettings) {
    context.musicDataStore.edit { p ->
      val coercedCrossfadeSec = s.crossfadeDurationSec.coerceIn(0f, 12f)
      val coercedShortSec = s.ignoreShortAudioSec.coerceIn(0, 60)
      p[Keys.APP_MODE_ONLINE] = s.appModeOnlineEnabled
      p[Keys.CROSSFADE] = coercedCrossfadeSec > 0.05f
      p[Keys.CROSSFADE_DURATION_SEC] = coercedCrossfadeSec
      p[Keys.PLAY_PAUSE_FADE_MS] = s.playPauseFadeMs.coerceIn(0, 1500)
      p[Keys.SKIP_SILENCE] = s.skipSilenceEnabled
      p[Keys.SLEEP_TIMER_FADE_OUT] = s.sleepTimerFadeOut
      p[Keys.LOUDNESS_NORMALIZATION] = s.loudnessNormalizationEnabled
      p[Keys.REPLAY_GAIN_MODE] = s.replayGainMode.name
      p[Keys.PLAY_RESETS_SHUFFLE] = s.playResetsShuffle
      p[Keys.CONTINUE_TO_NEXT_ALBUM] = s.continueToNextAlbum
      p[Keys.DONT_REPEAT_IN_SESSION] = s.dontRepeatInSession
      p[Keys.PLAYBACK_SPEED] = s.playbackSpeed
      p[Keys.BIT_PERFECT_USB_ENABLED] = s.bitPerfectUsbEnabled
      p[Keys.EQ_BASS] = s.eq.bassDb
      p[Keys.EQ_MID] = s.eq.midDb
      p[Keys.EQ_TREBLE] = s.eq.trebleDb
      p[Keys.EQ_BAND_LEVELS_JSON] = encodeIntList(s.eq.bandLevelsMb)
      p[Keys.EQ_PRESET_NAME] = s.eq.eqPresetName
      p[Keys.STUDIO_CLARITY] = s.eq.studioClarityEnabled
      p[Keys.BASS_BOOST] = s.eq.bassBoostStrength.coerceIn(0, 1000)
      p[Keys.LOUDNESS_MB] = s.eq.loudnessGainMb.coerceIn(0, 1200)
      p[Keys.STEREO_BALANCE] = s.eq.stereoBalance.coerceIn(-1f, 1f)
      p[Keys.SPATIAL_AUDIO_ENABLED] = s.eq.spatialAudioEnabled
      p[Keys.SPATIAL_AUDIO_STRENGTH] = s.eq.spatialAudioStrength.coerceIn(0, 1000)

      p[Keys.LYRICS_STYLE] = s.lyrics.style.name
      p[Keys.LYRICS_FONT] = s.lyrics.font.name
      p[Keys.LYRICS_CUSTOM_FONTS_JSON] = encodeCustomFonts(s.lyrics.customFonts)
      p[Keys.LYRICS_ACTIVE_CUSTOM_FONT_ID] = s.lyrics.activeCustomFontId
      p[Keys.LYRICS_SIZE] = s.lyrics.textSizeSp
      p[Keys.LYRICS_V1_HEX] = s.lyrics.v1ColorHex
      p[Keys.LYRICS_V2_HEX] = s.lyrics.v2ColorHex
      p[Keys.LYRICS_DUET_HEX] = s.lyrics.duetColorHex
      p[Keys.LYRICS_BASE_HEX] = s.lyrics.baseColorHex
      p[Keys.LYRICS_STROKE_EN] = s.lyrics.strokeEnabled
      p[Keys.LYRICS_STROKE_WIDTH] = s.lyrics.strokeWidthPx.coerceIn(1f, 12f)
      p[Keys.LYRICS_BASE_STROKE_HEX] = s.lyrics.baseStrokeColorHex
      p[Keys.LYRICS_HIGHLIGHT_STROKE_HEX] = s.lyrics.highlightStrokeColorHex
      p[Keys.LYRICS_SHADOW_EN] = s.lyrics.shadowEnabled
      p[Keys.LYRICS_SHADOW_HEX] = s.lyrics.shadowColorHex
      p[Keys.LYRICS_SHADOW_BLUR] = s.lyrics.shadowBlurDp
      p[Keys.LYRICS_SHADOW_OPACITY] = s.lyrics.shadowOpacity
      p[Keys.LYRICS_SHADOW_OFFSET_Y] = s.lyrics.shadowOffsetYDp
      p[Keys.LYRICS_CLASSIC_EFFECT] = s.lyrics.classicEffect.name
      p[Keys.LYRICS_CLASSIC_HIGHLIGHT_HEX] = s.lyrics.classicHighlightColorHex
      p[Keys.LYRICS_CLASSIC_INACTIVE_HEX] = s.lyrics.classicInactiveColorHex
      p[Keys.LYRICS_CLASSIC_INACTIVE_OPACITY] = s.lyrics.classicInactiveOpacity.coerceIn(0.15f, 0.80f)
      p[Keys.LYRICS_CLASSIC_CENTER_ALIGN] = s.lyrics.classicCenterAlign
      p[Keys.LYRICS_KINETIC_ALL_CAPS] = s.lyrics.kineticAllCaps
      p[Keys.LYRICS_KINETIC_TEXT_HEX] = s.lyrics.kineticTextColorHex
      p[Keys.LYRICS_KINETIC_GLOW_HEX] = s.lyrics.kineticGlowColorHex
      p[Keys.LYRICS_KINETIC_GLOW_INTENSITY] = s.lyrics.kineticGlowIntensity.coerceIn(0f, 1f)
      p[Keys.LYRICS_KINETIC_CLEAR_AREA] = s.lyrics.kineticSpotlightClearScale.coerceIn(0.35f, 1.85f)
      p[Keys.LYRICS_KINETIC_SMALL_SIZE_SP] = s.lyrics.kineticSmallSizeSp.coerceIn(12f, 26f)
      p[Keys.LYRICS_KINETIC_MEDIUM_SCALE] = s.lyrics.kineticMediumScale.coerceIn(1.3f, 2.8f)
      p[Keys.LYRICS_KINETIC_LARGE_SCALE] = s.lyrics.kineticLargeScale.coerceIn(2.0f, 4.2f)
      p[Keys.LYRICS_KINETIC_STROKE_EN] = s.lyrics.kineticStrokeEnabled
      p[Keys.KINETIC_CLEAR_V13_MIGRATED] = true
      p[Keys.LYRICS_STYLE_KINETIC_V13_MIGRATED] = true
      p[Keys.LYRICS_SIZE_BASE_DEFAULT_MIGRATED] = true
      p[Keys.LYRICS_TAB_DEFAULT_V2_MIGRATED] = true

      p[Keys.COVER_ANIM] = s.coverAnim.name
      p[Keys.COVER_SPEED] = s.coverAnimSpeed
      p[Keys.COVER_BEAT_BOUNCE] = s.coverBeatBounce
      p[Keys.COVER_BOUNCE_INTENSITY] = s.coverBounceIntensity.coerceIn(0f, 2f)
      p[Keys.COVER_DISC_SIZE_PERCENT] = s.coverDiscSizePercent.coerceIn(60f, 130f)
      p[Keys.NOW_PLAYING_LAYOUT] = s.nowPlayingLayout.name
      p[Keys.VINYL_APPEARANCE] = s.vinylAppearance.name
      p[Keys.SPIN_COVER_ART] = s.spinCoverArt
      p[Keys.TAB_TRANSITION] = s.tabTransition.name
      p[Keys.INFINITE_SWIPE] = s.infiniteSwipe
      p[Keys.CORNER_RADIUS] = s.cornerRadiusDp
      p[Keys.MOTION_UI_DEFAULT_MIGRATED] = true
      p[Keys.COVER_BOUNCE_OFF_V2_MIGRATED] = true
      p[Keys.AUTO_SYNC] = s.autoSyncOnStart
      p[Keys.PRUNE_DELETED] = s.pruneDeletedOnSync
      p[Keys.HAS_COMPLETED_SYNC_ONBOARDING] = s.hasCompletedSyncOnboarding
      p[Keys.HAS_COMPLETED_QUICK_TUTORIAL] = s.hasCompletedQuickTutorial
      p[Keys.MEDIASTORE_AUTO_SCAN] = s.mediaStoreAutoScanEnabled
      p[Keys.SKIP_SHORT_CLIPS_15S] = coercedShortSec > 0
      p[Keys.IGNORE_SHORT_AUDIO_SEC] = coercedShortSec
      p[Keys.FILTER_NON_MUSIC_AUDIO] = s.filterNonMusicAudio
      p[Keys.SKIP_NOMEDIA_FOLDERS] = s.skipNomediaFolders
      p[Keys.LIBRARY_FAST_SCROLL_MODE] = s.libraryFastScrollMode.name
      p[Keys.TALKBACK_ENABLED] = s.talkBackEnabled
      p[Keys.TALKBACK_ANNOUNCE_TRACKS] = s.talkBackAnnounceTracks
      p[Keys.TALKBACK_VOLUME] = s.talkBackVolume.coerceIn(0f, 1f)
      p[Keys.TALKBACK_PRESET] = s.talkBackPreset.name
      p[Keys.TALKBACK_VOICE_NAME] = s.talkBackVoiceName
      p[Keys.TALKBACK_PITCH] = s.talkBackPitch.coerceIn(0.6f, 1.6f)
      p[Keys.TALKBACK_SPEED] = s.talkBackSpeed.coerceIn(0.7f, 1.6f)
      p[Keys.TALKBACK_FIL_DEFAULT_MIGRATED] = true
      p[Keys.TALKBACK_DUCKING_BEHAVIOR] = s.talkBackDuckingBehavior.name
      p[Keys.TALKBACK_DUCK_LEVEL] = s.talkBackDuckLevel.coerceIn(0.05f, 0.70f)
      p[Keys.OFF_DEFAULTS_V1_MIGRATED] = true
      p[Keys.CUSTOM_SOUNDFONT_PATH] = s.customSoundFontPath
      p[Keys.CUSTOM_SOUNDFONT_NAME] = s.customSoundFontName
      p[Keys.LAST_SYNC_AT] = s.lastSyncAt
      p[Keys.LAST_SYNC_DIFF] = s.lastSyncDiff
      p[Keys.EXCLUDED_FOLDER_PATHS] = s.excludedFolderPaths
      p[Keys.YT_AUDIO_QUALITY] = s.ytAudioQuality.name
      p[Keys.YT_WIFI_AUDIO_QUALITY] = s.ytWifiAudioQuality.name
      p[Keys.YT_MOBILE_AUDIO_QUALITY] = s.ytMobileAudioQuality.name
      p[Keys.DOWNLOAD_QUALITY] = s.downloadQuality.name
      p[Keys.DOWNLOAD_OVER_WIFI_ONLY] = s.downloadOverWifiOnly
      p[Keys.YT_RADIO_AUTO_QUEUE] = s.ytRadioAutoQueue
      p[Keys.HIDE_VIDEOS_FROM_HOME] = s.hideVideosFromHome
      p[Keys.SQUARE_VIDEO_THUMBNAILS] = s.squareVideoThumbnails
      p[Keys.HIGH_PERFORMANCE_MODE] = s.highPerformanceMode
      p[Keys.SONG_CACHE_LIMIT_MB] = s.songCacheLimitMb.coerceIn(128, 2048)
      p[Keys.SHOW_CACHED_SONGS_FOLDER] = s.showCachedSongsFolder
      p[Keys.STOP_MUSIC_ON_CLOSE_FROM_RECENTS] = s.stopMusicOnCloseFromRecents
      p[Keys.HIDE_STATUS_BAR_IN_PLAYER] = s.hideStatusBarInPlayer
      p[Keys.SHOW_QUEUE_HISTORY] = s.showQueueHistory
      p[Keys.HIDE_SONG_STATUS] = s.hideSongStatus
      p[Keys.SHOW_STATS_FOR_NERDS] = s.showStatsForNerds
      p[Keys.APP_LANGUAGE_CODE] = s.appLanguageCode
    }
  }

  suspend fun saveExcludedFolderPaths(paths: Set<String>) {
    context.musicDataStore.edit { p ->
      p[Keys.EXCLUDED_FOLDER_PATHS] = paths
    }
  }

  suspend fun saveSyncStats(lastSyncAt: Long, lastSyncDiff: String) {
    context.musicDataStore.edit { p ->
      p[Keys.LAST_SYNC_AT] = lastSyncAt
      p[Keys.LAST_SYNC_DIFF] = lastSyncDiff
    }
  }

  suspend fun saveSortOrder(sortOrder: SortOrder) {
    context.musicDataStore.edit { p ->
      p[Keys.SORT_ORDER] = sortOrder.name
    }
  }

  suspend fun saveVolume(volume: Float) {
    context.musicDataStore.edit { p ->
      p[Keys.PLAYBACK_VOLUME] = volume.coerceIn(0f, 1f)
    }
  }

  suspend fun savePlaybackMode(shuffleEnabled: Boolean, repeatMode: RepeatMode) {
    context.musicDataStore.edit { p ->
      p[Keys.SHUFFLE_ENABLED] = shuffleEnabled
      p[Keys.REPEAT_MODE] = repeatMode.name
    }
  }

  suspend fun saveNavigationState(
    activeTab: MainTab,
    playlistSubTab: PlaylistSubTab,
    activePlayerTab: PlayerSheetTab,
    isLibraryPaneHidden: Boolean
  ) {
    context.musicDataStore.edit { p ->
      p[Keys.ACTIVE_MAIN_TAB] = activeTab.name
      p[Keys.PLAYLIST_SUB_TAB] = playlistSubTab.name
      p[Keys.ACTIVE_PLAYER_TAB] = activePlayerTab.name
      p[Keys.LIBRARY_PANE_HIDDEN] = isLibraryPaneHidden
    }
  }

  suspend fun saveLastPlaybackPosition(trackId: String, positionMs: Long) {
    context.musicDataStore.edit { p ->
      p[Keys.LAST_TRACK_ID] = trackId
      p[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
    }
  }

  suspend fun saveTrackLyricsOffset(trackSignature: String, offsetMs: Long) {
    if (trackSignature.isBlank()) return
    val clamped = offsetMs.coerceIn(-10_000L, 10_000L)
    context.musicDataStore.edit { p ->
      val mutable = decodeLyricsOffsets(p[Keys.LYRICS_OFFSETS_JSON]).toMutableMap()
      if (clamped == 0L) {
        mutable.remove(trackSignature)
      } else {
        mutable[trackSignature] = clamped
      }
      p[Keys.LYRICS_OFFSETS_JSON] = encodeLyricsOffsets(mutable)
    }
  }

  suspend fun removeTrackLyricsOffset(trackSignature: String) {
    if (trackSignature.isBlank()) return
    context.musicDataStore.edit { p ->
      val mutable = decodeLyricsOffsets(p[Keys.LYRICS_OFFSETS_JSON]).toMutableMap()
      if (mutable.remove(trackSignature) != null) {
        p[Keys.LYRICS_OFFSETS_JSON] = encodeLyricsOffsets(mutable)
      }
    }
  }

  suspend fun saveYouTubeRecentlyPlayed(items: List<YouTubeTrackItem>) {
    val capped = items
      .filter { it.videoId.isNotBlank() }
      .distinctBy { it.videoId }
      .take(MAX_YT_RECENTLY_PLAYED)
    context.musicDataStore.edit { p ->
      if (capped.isEmpty()) {
        p.remove(Keys.YOUTUBE_RECENTLY_PLAYED_JSON)
      } else {
        p[Keys.YOUTUBE_RECENTLY_PLAYED_JSON] = encodeYouTubeRecentlyPlayed(capped)
      }
    }
  }

  private inline fun <reified T : Enum<T>> safeEnum(name: String?, fallback: T): T {
    if (name.isNullOrBlank()) return fallback
    return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
  }

  private fun encodeLyricsOffsets(map: Map<String, Long>): String {
    if (map.isEmpty()) return ""
    val obj = JSONObject()
    map.forEach { (sig, offset) ->
      if (sig.isNotBlank() && offset != 0L) {
        obj.put(sig, offset)
      }
    }
    return obj.toString()
  }

  private fun decodeLyricsOffsets(raw: String?): Map<String, Long> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      val out = LinkedHashMap<String, Long>(obj.length())
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        if (k.isNotBlank()) {
          val v = obj.optLong(k, 0L).coerceIn(-10_000L, 10_000L)
          if (v != 0L) out[k] = v
        }
      }
      out
    }.getOrDefault(emptyMap())
  }

  private fun encodeCustomFonts(list: List<CustomLyricsFont>): String {
    if (list.isEmpty()) return ""
    val arr = JSONArray()
    list.forEach { font ->
      val obj = JSONObject().apply {
        put("id", font.id)
        put("name", font.name)
        put("filePath", font.filePath)
      }
      arr.put(obj)
    }
    return arr.toString()
  }

  private fun decodeCustomFonts(raw: String?): List<CustomLyricsFont> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList(arr.length()) {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id", "").trim()
          val name = obj.optString("name", "").trim()
          val filePath = obj.optString("filePath", "").trim()
          if (id.isNotEmpty() && name.isNotEmpty() && filePath.isNotEmpty()) {
            add(CustomLyricsFont(id = id, name = name, filePath = filePath))
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun encodeYouTubeRecentlyPlayed(items: List<YouTubeTrackItem>): String {
    if (items.isEmpty()) return ""
    val arr = JSONArray()
    items.take(MAX_YT_RECENTLY_PLAYED).forEach { item ->
      if (item.videoId.isNotBlank()) {
        val obj = JSONObject().apply {
          put("videoId", item.videoId)
          put("title", item.title)
          put("artist", item.artist)
          put("album", item.album)
          put("durationText", item.durationText)
          put("durationMs", item.durationMs)
          put("thumbnailUrl", item.thumbnailUrl)
          if (!item.watchPlaylistId.isNullOrBlank()) {
            put("watchPlaylistId", item.watchPlaylistId)
          }
        }
        arr.put(obj)
      }
    }
    return arr.toString()
  }

  private fun decodeYouTubeRecentlyPlayed(raw: String?): List<YouTubeTrackItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList(arr.length()) {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val videoId = obj.optString("videoId", "").trim()
          if (videoId.isBlank()) continue
          add(
            YouTubeTrackItem(
              videoId = videoId,
              title = obj.optString("title", "").ifBlank { "YouTube Track" },
              artist = obj.optString("artist", "").ifBlank { "YouTube Music" },
              album = obj.optString("album", "").ifBlank { "YouTube Music" },
              durationText = obj.optString("durationText", ""),
              durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
              thumbnailUrl = obj.optString("thumbnailUrl", "").ifBlank {
                "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
              },
              watchPlaylistId = obj.optString("watchPlaylistId", "").takeIf { it.isNotBlank() }
            )
          )
        }
      }.distinctBy { it.videoId }.take(MAX_YT_RECENTLY_PLAYED)
    }.getOrDefault(emptyList())
  }

  suspend fun replaceAllLyricsOffsets(offsets: Map<String, Long>) {
    context.musicDataStore.edit { p ->
      val clean = offsets.filter { it.key.isNotBlank() && it.value != 0L }
      if (clean.isEmpty()) {
        p.remove(Keys.LYRICS_OFFSETS_JSON)
      } else {
        p[Keys.LYRICS_OFFSETS_JSON] = encodeLyricsOffsets(clean)
      }
    }
  }

  private fun encodeIntList(list: List<Int>): String {
    if (list.isEmpty()) return ""
    val arr = JSONArray()
    list.forEach { arr.put(it) }
    return arr.toString()
  }

  private fun decodeIntList(raw: String?): List<Int> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList(arr.length()) {
        for (i in 0 until arr.length()) {
          add(arr.optInt(i, 0))
        }
      }
    }.getOrDefault(emptyList())
  }

  private companion object {
    const val MAX_YT_RECENTLY_PLAYED = 25
  }
}
