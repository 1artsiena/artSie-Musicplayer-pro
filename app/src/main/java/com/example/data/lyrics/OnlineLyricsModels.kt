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
  LRC_RED(
    displayName = "lrc.red",
    shortLabel = "lrc.red",
    supportsWordSync = false,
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
  DEEZER(
    displayName = "Deezer",
    shortLabel = "Deezer",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  YOUTUBE_SUBTITLES(
    displayName = "YouTube Subtitles",
    shortLabel = "YouTube Subtitles",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  YOUTUBE_MUSIC(
    displayName = "YouTube Music",
    shortLabel = "YouTube Music",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  NETEASE(
    displayName = "NetEase",
    shortLabel = "NetEase",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  QQ_MUSIC(
    displayName = "QQ Music",
    shortLabel = "QQ Music",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  KUGOU(
    displayName = "KuGou",
    shortLabel = "KuGou",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  YOUTUBE_AUTO_CAPTIONS(
    displayName = "YouTube Auto Captions",
    shortLabel = "YouTube Auto Captions",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  BINI_LYRICS(
    displayName = "BiniLyrics",
    shortLabel = "BiniLyrics",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  BETTER_LYRICS_PORTATO(
    displayName = "BetterLyrics Portato",
    shortLabel = "BetterLyrics Portato",
    supportsWordSync = true,
    autoRaceDefault = true
  ),
  UNISON(
    displayName = "Unison",
    shortLabel = "Unison",
    supportsWordSync = false,
    autoRaceDefault = true
  ),
  GENIUS(
    displayName = "Genius",
    shortLabel = "Genius",
    supportsWordSync = false,
    autoRaceDefault = true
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

object LyricsQualityRanker {
  fun score(lyrics: ParsedOnlineLyrics, provider: LyricsProvider): Int {
    val tier = when {
      lyrics.isWordSynced -> 30_000
      lyrics.isSynced -> 20_000
      else -> 1_000
    }
    val priorityBoost = (LyricsProvider.entries.size - provider.ordinal) * 10
    val lineBonus = lyrics.rawLrc.count { it == '\n' }.coerceAtMost(9)
    return tier + priorityBoost + lineBonus
  }

  fun pickBestProvider(
    entries: Map<LyricsProvider, ProviderLyricsEntry>
  ): LyricsProvider? {
    var bestProvider: LyricsProvider? = null
    var bestScore = Int.MIN_VALUE
    for ((provider, entry) in entries) {
      val lyrics = entry.lyrics ?: continue
      if (entry.state != ProviderFetchState.FOUND || lyrics.rawLrc.isBlank()) continue
      val candidateScore = score(lyrics, provider)
      if (candidateScore > bestScore) {
        bestScore = candidateScore
        bestProvider = provider
      }
    }
    return bestProvider
  }
}
