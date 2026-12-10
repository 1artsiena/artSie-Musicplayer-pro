package com.example.model

import androidx.compose.runtime.Immutable

enum class YouTubeAudioQuality(val label: String, val shortLabel: String) {
  AUTO_BEST("Auto (Best M4A/Opus)", "Auto"),
  M4A_HIGH("M4A / AAC High", "M4A"),
  OPUS_MAX("Opus / WebM Max", "Opus"),
  DATA_SAVER("Data Saver (<= 64 kbps)", "Saver")
}

enum class YouTubeSearchFilter(val label: String, val innertubeParams: String?) {
  ALL("All", null),
  SONGS("Songs", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"),
  VIDEOS("Videos", "EgWKAQIQAWoKEAMQBBAJEAoQBQ%3D%3D"),
  PLAYLISTS("Playlists", "EgWKAQIoAWoKEAMQBBAJEAoQBQ%3D%3D")
}

enum class YouTubeMoodCategory(
  val label: String,
  val browseId: String?,
  val browseParams: String?,
  val fallbackQuery: String
) {
  QUICK_PICKS("Quick Picks", "FEmusic_home", null, "top music hits"),
  CHARTS("Charts", "FEmusic_charts", null, "global top music charts"),
  POP("Pop", "FEmusic_moods_and_genres_category", "ggMPOg1uX1JOQWZFeDByc2Jm", "pop hits music"),
  HIP_HOP("Hip-Hop", "FEmusic_moods_and_genres_category", "ggMPOg1uX0UzRE53b2h6M2hQ", "hip hop rap hits"),
  CHILL("Chill", "FEmusic_moods_and_genres_category", "ggMPOg1uX1lMbVZIdmJ3b1E1", "chill lofi beats music"),
  WORKOUT("Workout", "FEmusic_moods_and_genres_category", "ggMPOg1uX09UazB2RjB5WnJv", "workout gym upbeat music"),
  FOCUS("Focus", "FEmusic_moods_and_genres_category", "ggMPOg1uX2d2Wk1lM0dZNVdQ", "focus instrumental study music"),
  ROCK("Rock", "FEmusic_moods_and_genres_category", "ggMPOg1uX2o2c1RZZzB3YWRz", "classic modern rock hits")
}

@Immutable
data class YouTubeTrackItem(
  val videoId: String,
  val title: String,
  val artist: String,
  val album: String = "YouTube Music",
  val durationText: String = "",
  val durationMs: Long = 0L,
  val thumbnailUrl: String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
  val watchPlaylistId: String? = null
) {
  fun toStreamTrack(addedAt: Long = System.currentTimeMillis()): Track = Track(
    id = "yt_$videoId",
    signature = "yt|$videoId",
    uriString = "yt://$videoId",
    fileName = "${title.ifBlank { videoId }}.m4a",
    title = title.ifBlank { "YouTube Track" },
    artist = artist.ifBlank { "YouTube Music" },
    album = album.ifBlank { "YouTube Music" },
    genre = "YouTube",
    durationMs = durationMs,
    artworkPath = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
    rawLyrics = "",
    addedAt = addedAt,
    fileSize = 0L,
    folderId = null,
    folderPath = "YouTube Stream"
  )
}

@Immutable
data class YouTubePlaylistItem(
  val browseId: String,
  val playlistId: String,
  val title: String,
  val subtitle: String = "",
  val thumbnailUrl: String = ""
)

@Immutable
data class YouTubeHomeFeed(
  val tracks: List<YouTubeTrackItem> = emptyList(),
  val playlists: List<YouTubePlaylistItem> = emptyList()
)

@Immutable
data class YouTubeSearchResults(
  val tracks: List<YouTubeTrackItem> = emptyList(),
  val playlists: List<YouTubePlaylistItem> = emptyList(),
  val continuationToken: String? = null
)

@Immutable
data class YouTubePlaylistDetail(
  val playlistId: String,
  val title: String,
  val subtitle: String = "",
  val thumbnailUrl: String = "",
  val tracks: List<YouTubeTrackItem> = emptyList()
)

data class YouTubeResolvedAudioStream(
  val videoId: String,
  val url: String,
  val userAgent: String,
  val mimeType: String,
  val bitrateBps: Int,
  val codecLabel: String,
  val fileExtension: String,
  val contentLength: Long,
  val approxDurationMs: Long,
  val expiresAtMs: Long,
  val headers: Map<String, String> = emptyMap(),
  val sourceProfileKey: String = ""
)

enum class YouTubeDownloadStatus {
  QUEUED,
  DOWNLOADING,
  COMPLETED,
  FAILED
}

@Immutable
data class YouTubeDownloadTask(
  val videoId: String,
  val title: String,
  val artist: String,
  val thumbnailUrl: String,
  val quality: YouTubeAudioQuality,
  val status: YouTubeDownloadStatus,
  val progressFraction: Float = 0f,
  val bytesDownloaded: Long = 0L,
  val totalBytes: Long = 0L,
  val formatLabel: String = "",
  val errorMessage: String? = null,
  val savedFilePath: String? = null
)

sealed interface YouTubeUrlTarget {
  data class Video(val videoId: String, val playlistId: String? = null) : YouTubeUrlTarget
  data class Playlist(val playlistId: String) : YouTubeUrlTarget
}

val Track.isYouTubeStream: Boolean
  get() = uriString.startsWith("yt://")

val Track.youTubeVideoId: String?
  get() = if (uriString.startsWith("yt://")) {
    uriString.removePrefix("yt://").substringBefore("?").takeIf { it.isNotBlank() }
  } else {
    null
  }
