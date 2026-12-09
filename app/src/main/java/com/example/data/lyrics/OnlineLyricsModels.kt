package com.example.data.lyrics

import androidx.compose.runtime.Immutable

enum class LyricsProvider(
  val displayName: String,
  val shortLabel: String,
  val supportsWordSync: Boolean,
  val autoRaceDefault: Boolean
) {
  YOULY_PLUS(
    displayName = "YouLyPlus (LyricsPlus)",
    shortLabel = "YouLyPlus",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  BETTER_LYRICS(
    displayName = "BetterLyrics",
    shortLabel = "BetterLyrics",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  SIMP_MUSIC(
    displayName = "SimpMusic",
    shortLabel = "SimpMusic",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  LRCLIB(
    displayName = "LRCLIB",
    shortLabel = "LRCLIB",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  YOUTUBE_MUSIC(
    displayName = "YouTube Music",
    shortLabel = "YT Music",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  NETEASE(
    displayName = "NetEase",
    shortLabel = "NetEase",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  YOUTUBE_SUBTITLES(
    displayName = "YouTube Subtitles",
    shortLabel = "YT Subtitles",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  YOUTUBE_AUTO_CAPTIONS(
    displayName = "YouTube Auto Captions",
    shortLabel = "YT Captions",
    supportsWordSync = true,
    autoRaceDefault = false
  )
}

enum class ProviderFetchState {
  NOT_FETCHED,
  FETCHING,
  FOUND,
  NOT_FOUND
}

@Immutable
data class ParsedOnlineLyrics(
  val rawLrc: String,
  val isSynced: Boolean,
  val isWordSynced: Boolean
)

@Immutable
data class ProviderLyricsEntry(
  val provider: LyricsProvider,
  val state: ProviderFetchState = ProviderFetchState.NOT_FETCHED,
  val lyrics: ParsedOnlineLyrics? = null
)

@Immutable
data class TrackOnlineLyricsState(
  val trackSignature: String,
  val activeProvider: LyricsProvider? = null,
  val manualOverride: Boolean = false,
  val isAutoSearching: Boolean = false,
  val entries: Map<LyricsProvider, ProviderLyricsEntry> = emptyMap()
) {
  val activeLyrics: ParsedOnlineLyrics?
    get() = activeProvider?.let { entries[it]?.lyrics }
}
