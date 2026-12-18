package com.example.model

import androidx.compose.runtime.Immutable

enum class MainTab(val title: String) {
  ONLINE("Online"),
  PLAYLISTS("Playlists"),
  SONGS("Songs"),
  ARTISTS("Artists"),
  FOLDERS("Folders"),
  SETTINGS("Settings")
}

enum class PlaylistSubTab(val title: String) {
  LAST_ADDED("Last added"),
  FAVORITES("Favorite ❤️"),
  CUSTOM("Playlists")
}

enum class PlayerSheetTab(val title: String) {
  NOW_PLAYING("Playing"),
  LYRICS("Lyrics"),
  SHUFFLE("Shuffle")
}

enum class PlaybackSource(val label: String) {
  AUDIO("Audio"),
  MIDI("MIDI")
}

enum class SortOrder(val label: String) {
  ADDED_DESC("Added Order (Newest)"),
  ADDED_ASC("Added Order (Oldest)"),
  TITLE("Title A-Z"),
  ARTIST("Artist A-Z"),
  DURATION("Duration")
}

enum class RepeatMode {
  OFF,
  ALL,
  ONE;

  fun next(): RepeatMode =
    when (this) {
      OFF -> ALL
      ALL -> ONE
      ONE -> OFF
    }
}

enum class LyricsAnimStyle(val label: String) {
  SWIPE("Karaoke Swipe (1-by-1)"),
  GLOW("Karaoke Glow + Swipe"),
  POP("Character Pop"),
  KINETIC_SPOTLIGHT("Kinetic Word Spotlight"),
  CLASSIC("Classic Line Highlight");

  val usesKaraokeDuetStyle: Boolean
    get() = this == SWIPE || this == GLOW || this == POP
}

enum class ClassicLineEffect(val label: String) {
  SPOTLIGHT_SCALE("Center Spotlight (Scale + Glow)"),
  SMOOTH_FADE("Smooth Scroll & Fade"),
  PILL_BAR("Highlight Pill Card"),
  DEPTH_BLUR("Depth Blur Focus")
}

enum class LyricsFontOption(val label: String) {
  INTER("Inter (Modern)"),
  POPPINS("Poppins (Rounded)"),
  MONTSERRAT("Montserrat (Bold)"),
  BEBAS_NEUE("Bebas Neue (Condensed)"),
  OSWALD("Oswald (Tall Impact)"),
  SPACE_GROTESK("Space Grotesk (Tech)"),
  PLUS_JAKARTA("Jakarta Sans (Soft)"),
  PLAYFAIR("Playfair (Editorial)"),
  CINZEL("Cinzel (Cinematic)"),
  BODONI_MODA("Bodoni Moda (Video Didone)"),
  INSTRUMENT_SERIF("Instrument Serif (Tall)"),
  SERIF("Georgia (Classic Serif)"),
  MONO("JetBrains Mono")
}

enum class CoverAnimStyle(val label: String) {
  SPIN("Vinyl Rotation (Spin)"),
  PULSE("Heartbeat Pulse"),
  FLOAT("Gentle Hover Float"),
  SWING("Pendulum Swing"),
  TILT_3D("3D Hologram Tilt"),
  NONE("Static (No Motion)")
}

enum class NowPlayingLayout(val label: String) {
  DEFAULT("Default"),
  VINYL_TURNTABLE("Vinyl"),
  CURVED_COVER("Poster")
}

enum class VinylAppearance(val label: String) {
  CLASSIC_WAX("Classic Wax"),
  SHIMMER("Shimmer"),
  METALLIC("Metallic"),
  GLITTER("Glitter"),
  PICTURE_DISC("Picture disc"),
  PINWHEEL("Pinwheel"),
  TRI_COLOR("Tri-Color")
}

enum class TabTransitionStyle(val label: String) {
  CUBE("3D Cube Rotate (Best)"),
  FLIP("3D Card Flip (180°)"),
  COVER_FLOW("3D Cover Flow"),
  HINGE("3D Book Hinge"),
  CAROUSEL("3D Hologram Carousel"),
  VAULT("3D Vertical Vault"),
  NONE("None (Instant)")
}

enum class DuetPart {
  CENTER,
  V1,
  V2,
  BOTH
}

enum class VoiceTalkBackPreset(val label: String, val pitch: Float, val speed: Float) {
  STUDIO_NATURAL("Studio Natural", 1.0f, 1.0f),
  COOL_DEEP("Cool Deep", 0.76f, 0.94f),
  BRIGHT_POP("Bright Pop", 1.32f, 1.08f),
  WARM_RADIO("Warm Radio", 0.86f, 0.96f),
  CRISP_FAST("Crisp Fast", 1.04f, 1.24f),
  CUSTOM("Custom", 1.0f, 1.0f)
}

const val DEFAULT_TALKBACK_VOICE_NAME = "fil-PH-language"
const val DEFAULT_TALKBACK_VOICE_LABEL = "fil-PH • LANGUAGE (HQ • Offline)"

enum class VoiceDuckingBehavior(val label: String) {
  LOWER_VOLUME("Lower Volume (Duck)"),
  PAUSE_AND_RESUME("Pause & Resume"),
  OFF("Off")
}

enum class PolicyDocument(val title: String, val subtitle: String) {
  PRIVACY_POLICY(
    title = "Privacy Policy",
    subtitle = "Local storage, USB audio, YT music beta, Cover Art, lyrics & Voice"
  ),
  TERMS_OF_SERVICE(
    title = "Terms of Service",
    subtitle = "Media rights, Bit-Perfect USB safety, third-party services & licenses"
  ),
  OFFICIAL_POLICY_HOME(
    title = "Official Policy Home",
    subtitle = "Zero-ad privacy posture, network usage & permissions summary"
  )
}

enum class ReplayGainMode(val label: String) {
  OFF("Off"),
  TRACK("Track"),
  ALBUM("Album"),
  SMART("Smart")
}

enum class FastScrollMode(val label: String) {
  ALPHABET("Alphabet (A-Z)"),
  SCROLLBAR("Scroll bar")
}

enum class AppLanguageOption(val code: String, val label: String, val nativeLabel: String) {
  SYSTEM("", "System Default", "System Default"),
  ENGLISH("en", "English", "English"),
  SPANISH("es", "Spanish", "Español"),
  FRENCH("fr", "French", "Français"),
  GERMAN("de", "German", "Deutsch"),
  POLISH("pl", "Polish", "Polski"),
  PORTUGUESE("pt", "Portuguese", "Português"),
  INDONESIAN("id", "Indonesian", "Bahasa Indonesia"),
  HINDI("hi", "Hindi", "हिन्दी");

  companion object {
    fun fromCode(code: String): AppLanguageOption =
      entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: SYSTEM
  }
}

enum class NetworkTransportType {
  WIFI_UNMETERED,
  MOBILE_METERED,
  OFFLINE
}

@Immutable
data class WordTiming(
  val startSec: Float,
  val endSec: Float,
  val text: String
)

@Immutable
data class LyricLine(
  val timeSec: Float,
  val endSec: Float,
  val text: String,
  val part: DuetPart,
  val label: String = "",
  val wordTimings: List<WordTiming> = emptyList()
)

@Immutable
data class Track(
  val id: String,
  val signature: String,
  val uriString: String,
  val fileName: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val artworkPath: String? = null,
  val rawLyrics: String = "",
  val addedAt: Long,
  val fileSize: Long = 0L,
  val folderId: String? = null,
  val folderPath: String = ""
)

@Immutable
data class AttachedMidi(
  val trackSignature: String,
  val filePath: String,
  val displayName: String,
  val durationMs: Long,
  val updatedAt: Long = 0L
)

@Immutable
data class Playlist(
  val id: String,
  val name: String,
  val trackSignatures: List<String> = emptyList(),
  val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class LinkedFolder(
  val id: String,
  val name: String,
  val treeUri: String,
  val addedAt: Long,
  val hasPermission: Boolean = true
)

@Immutable
data class SubFilter(
  val type: String, // "playlist", "artist", "album", "genre"
  val value: String
)

@Immutable
data class DateTrackGroup(
  val label: String,
  val tracks: List<Track>
)

@Immutable
data class MediaGroupSummary(
  val name: String,
  val count: Int,
  val artworkPath: String?
)

@Immutable
data class PlaylistCardSummary(
  val playlist: Playlist,
  val songCount: Int,
  val artworkPath: String?
)

@Immutable
data class FolderGroupSummary(
  val pathKey: String,
  val displayName: String,
  val parentPath: String,
  val count: Int,
  val artworkPath: String?
)

@Immutable
data class ThemePreset(
  val name: String,
  val bgHex: Long,
  val cardHex: Long,
  val textHex: Long,
  val accentHex: Long,
  val tealHex: Long
)

val THEME_PRESETS = listOf(
  ThemePreset("Light", 0xFFF3F4F6, 0xFFFFFFFF, 0xFF111827, 0xFFF500D6, 0xFF00D8FF),
  ThemePreset("Rose", 0xFFFFF1F2, 0xFFFFFFFF, 0xFF881337, 0xFFE11D48, 0xFF00D8FF),
  ThemePreset("Sunset UI", 0xFFFFF7ED, 0xFFFFFFFF, 0xFF431407, 0xFFF97316, 0xFF06B6D4),
  ThemePreset("Midnight", 0xFF0F172A, 0xFF1E293B, 0xFFF8FAFC, 0xFF38BDF8, 0xFF2DD4BF),
  ThemePreset("Deep Space", 0xFF090A0F, 0xFF131622, 0xFFE2E8F0, 0xFF818CF8, 0xFF34D399),
  ThemePreset("Aurora", 0xFF0B132B, 0xFF1C2541, 0xFFE0FBFC, 0xFF00F5D4, 0xFF9B5DE5)
)

@Immutable
data class ThemeConfig(
  val name: String = "Deep Space",
  val bgHex: Long = 0xFF090A0F,
  val cardHex: Long = 0xFF131622,
  val textHex: Long = 0xFFE2E8F0,
  val accentHex: Long = 0xFF818CF8,
  val tealHex: Long = 0xFF34D399,
  val useCoverBg: Boolean = false,
  val showBgInLandscape: Boolean = true,
  val customBgPath: String = "",
  val customBgVideoPath: String = "",
  val customFallbackCoverPath: String = "",
  val bgBlurDp: Float = 0f,
  val bgDimAlpha: Float = 0f
)

@Immutable
data class EqSettings(
  val bassDb: Float = 0f,
  val midDb: Float = 0f,
  val trebleDb: Float = 0f,
  val bandLevelsMb: List<Int> = emptyList(),
  val eqPresetName: String = "Flat",
  val studioClarityEnabled: Boolean = true,
  val bassBoostStrength: Int = 350, // 0..1000
  val loudnessGainMb: Int = 250,    // 0..1000 mB
  val stereoBalance: Float = 0f,    // -1f (Left) .. +1f (Right)
  val spatialAudioEnabled: Boolean = false,
  val spatialAudioStrength: Int = 550 // 0..1000 Virtualizer strength
)

@Immutable
data class CustomLyricsFont(
  val id: String,
  val name: String,
  val filePath: String
)

@Immutable
data class LyricsSettings(
  val style: LyricsAnimStyle = LyricsAnimStyle.KINETIC_SPOTLIGHT,
  val font: LyricsFontOption = LyricsFontOption.SERIF,
  val customFonts: List<CustomLyricsFont> = emptyList(),
  val activeCustomFontId: String = "",
  val textSizeSp: Float = 30f,
  val v1ColorHex: Long = 0xFFFF5CE1,
  val v2ColorHex: Long = 0xFF00E5FF,
  val duetColorHex: Long = 0xFFFFD166,
  val baseColorHex: Long = 0xFFFFFFFF,
  val strokeEnabled: Boolean = true,
  val strokeWidthPx: Float = 12f,
  val baseStrokeColorHex: Long = 0xFF000000,
  val highlightStrokeColorHex: Long = 0xFFFFFFFF,
  val shadowEnabled: Boolean = false,
  val shadowColorHex: Long = 0xFF000000,
  val shadowBlurDp: Float = 6f,
  val shadowOpacity: Float = 0.85f,
  val shadowOffsetYDp: Float = 2f,
  val classicEffect: ClassicLineEffect = ClassicLineEffect.SPOTLIGHT_SCALE,
  val classicHighlightColorHex: Long = 0xFFFFFFFF,
  val classicInactiveColorHex: Long = 0xFFCBD5E1,
  val classicInactiveOpacity: Float = 0.42f,
  val classicCenterAlign: Boolean = true,
  val kineticAllCaps: Boolean = true,
  val kineticTextColorHex: Long = 0xFFFFFFFF,
  val kineticGlowColorHex: Long = 0xFFFFEA8A,
  val kineticGlowIntensity: Float = 0.90f,
  val kineticSpotlightClearScale: Float = 0.55f,
  val kineticSmallSizeSp: Float = 16f,
  val kineticMediumScale: Float = 2.0f,
  val kineticLargeScale: Float = 3.0f,
  val kineticStrokeEnabled: Boolean = false
)

enum class KineticWordSizeTier {
  SMALL,
  MEDIUM,
  LARGE
}

@Immutable
data class BitPerfectStatus(
  val preferenceEnabled: Boolean = false,
  val isOsSupported: Boolean = false,
  val usbDeviceConnected: Boolean = false,
  val usbDeviceName: String = "",
  val isBitPerfectActive: Boolean = false,
  val sampleRateHz: Int = 0,
  val bitDepthLabel: String = "",
  val channelCount: Int = 0,
  val statusDetail: String = "Off"
) {
  val compactFormatLabel: String
    get() {
      val khz = if (sampleRateHz > 0) {
        if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}k" else "${"%.1f".format(sampleRateHz / 1000f)}k"
      } else ""
      val bits = when {
        bitDepthLabel.contains("24") -> "24b"
        bitDepthLabel.contains("32") -> "32b"
        bitDepthLabel.contains("16") -> "16b"
        bitDepthLabel.contains("Float", ignoreCase = true) -> "32f"
        else -> ""
      }
      return listOf(khz, bits).filter { it.isNotEmpty() }.joinToString("/")
    }

  val nowPlayingBadgeText: String
    get() = when {
      isBitPerfectActive -> {
        val fmt = compactFormatLabel
        if (fmt.isNotEmpty()) "BIT-PERFECT • $fmt" else "BIT-PERFECT"
      }
      preferenceEnabled && usbDeviceConnected -> "USB • STANDARD"
      preferenceEnabled -> "BIT-PERFECT • NO DAC"
      usbDeviceConnected -> "USB DAC"
      else -> ""
    }
}

@Immutable
data class AppSettings(
  val appModeOnlineEnabled: Boolean = true,
  val crossfade: Boolean = true,
  val crossfadeDurationSec: Float = 3f, // 0..12 seconds
  val playPauseFadeMs: Int = 180,       // 0..1500 ms
  val skipSilenceEnabled: Boolean = false,
  val sleepTimerFadeOut: Boolean = true,
  val loudnessNormalizationEnabled: Boolean = false,
  val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
  val playResetsShuffle: Boolean = false,
  val continueToNextAlbum: Boolean = false,
  val dontRepeatInSession: Boolean = false,
  val playbackSpeed: Float = 1.0f,
  val bitPerfectUsbEnabled: Boolean = false,
  val eq: EqSettings = EqSettings(),
  val lyrics: LyricsSettings = LyricsSettings(),
  val coverAnim: CoverAnimStyle = CoverAnimStyle.SPIN,
  val coverAnimSpeed: Float = 1.0f,
  val coverBeatBounce: Boolean = false,
  val coverBounceIntensity: Float = 1.0f,
  val coverDiscSizePercent: Float = 100f,
  val nowPlayingLayout: NowPlayingLayout = NowPlayingLayout.DEFAULT,
  val vinylAppearance: VinylAppearance = VinylAppearance.CLASSIC_WAX,
  val spinCoverArt: Boolean = true,
  val tabTransition: TabTransitionStyle = TabTransitionStyle.NONE,
  val infiniteSwipe: Boolean = false,
  val cornerRadiusDp: Float = 15f,
  val autoSyncOnStart: Boolean = true,
  val pruneDeletedOnSync: Boolean = false,
  val hasCompletedSyncOnboarding: Boolean = false,
  val hasCompletedQuickTutorial: Boolean = false,
  val mediaStoreAutoScanEnabled: Boolean = false,
  val skipShortClipsUnder15s: Boolean = true,
  val ignoreShortAudioSec: Int = 15,      // 0..60 seconds
  val filterNonMusicAudio: Boolean = true,
  val skipNomediaFolders: Boolean = true,
  val libraryFastScrollMode: FastScrollMode = FastScrollMode.ALPHABET,
  val talkBackEnabled: Boolean = false,
  val talkBackAnnounceTracks: Boolean = false,
  val talkBackVolume: Float = 0.85f,
  val talkBackPreset: VoiceTalkBackPreset = VoiceTalkBackPreset.CUSTOM,
  val talkBackVoiceName: String = DEFAULT_TALKBACK_VOICE_NAME,
  val talkBackPitch: Float = 1.46f,
  val talkBackSpeed: Float = 1.12f,
  val talkBackDuckingBehavior: VoiceDuckingBehavior = VoiceDuckingBehavior.LOWER_VOLUME,
  val talkBackDuckLevel: Float = 0.20f,
  val customSoundFontPath: String = "",
  val customSoundFontName: String = "",
  val lastSyncAt: Long = 0L,
  val lastSyncDiff: String = "+0 / -0",
  val excludedFolderPaths: Set<String> = emptySet(),
  val ytAudioQuality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST,
  val ytWifiAudioQuality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST,
  val ytMobileAudioQuality: YouTubeAudioQuality = YouTubeAudioQuality.M4A_HIGH,
  val downloadQuality: YouTubeAudioQuality = YouTubeAudioQuality.AUTO_BEST,
  val downloadOverWifiOnly: Boolean = true,
  val ytRadioAutoQueue: Boolean = true,
  val hideVideosFromHome: Boolean = false,
  val squareVideoThumbnails: Boolean = false,
  val highPerformanceMode: Boolean = true,
  val songCacheLimitMb: Int = 512,
  val showCachedSongsFolder: Boolean = false,
  val stopMusicOnCloseFromRecents: Boolean = true,
  val hideStatusBarInPlayer: Boolean = false,
  val showQueueHistory: Boolean = false,
  val hideSongStatus: Boolean = false,
  val showStatsForNerds: Boolean = true,
  val appLanguageCode: String = ""
)
