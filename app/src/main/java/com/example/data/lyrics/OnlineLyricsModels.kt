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
    autoRaceDefault = false
  ),
  BETTER_LYRICS(
    displayName = "BetterLyrics",
    shortLabel = "BetterLyrics",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  LRC_RED(
    displayName = "lrc.red",
    shortLabel = "lrc.red",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  SIMP_MUSIC(
    displayName = "SimpMusic",
    shortLabel = "SimpMusic",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  LRCLIB(
    displayName = "LRCLIB",
    shortLabel = "LRCLIB",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  DEEZER(
    displayName = "Deezer",
    shortLabel = "Deezer",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  YOUTUBE_SUBTITLES(
    displayName = "YouTube Subtitles",
    shortLabel = "YouTube Subtitles",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  YOUTUBE_MUSIC(
    displayName = "YouTube Music",
    shortLabel = "YouTube Music",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  NETEASE(
    displayName = "NetEase",
    shortLabel = "NetEase",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  QQ_MUSIC(
    displayName = "QQ Music",
    shortLabel = "QQ Music",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  KUGOU(
    displayName = "KuGou",
    shortLabel = "KuGou",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  YOUTUBE_AUTO_CAPTIONS(
    displayName = "YouTube Auto Captions",
    shortLabel = "YouTube Auto Captions",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  BINI_LYRICS(
    displayName = "BiniLyrics",
    shortLabel = "BiniLyrics",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  BETTER_LYRICS_PORTATO(
    displayName = "BetterLyrics Portato",
    shortLabel = "BetterLyrics Portato",
    supportsWordSync = true,
    autoRaceDefault = false
  ),
  UNISON(
    displayName = "Unison",
    shortLabel = "Unison",
    supportsWordSync = false,
    autoRaceDefault = false
  ),
  GENIUS(
    displayName = "Genius",
    shortLabel = "Genius",
    supportsWordSync = false,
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
