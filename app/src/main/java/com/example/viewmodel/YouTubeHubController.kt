package com.example.viewmodel

import androidx.compose.runtime.Immutable
import com.example.data.youtube.InnerTubeClient
import com.example.data.youtube.YouTubeDownloadManager
import com.example.data.youtube.YouTubeStreamCache
import com.example.data.youtube.YouTubeStreamPrewarmer
import com.example.data.youtube.WarmedStreamInfo
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubePlaylistItem
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.model.YouTubeUrlTarget
import com.example.model.isYouTubeStream
import com.example.model.youTubeVideoId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class YouTubeHubUiState(
  val query: String = "",
  val activeFilter: YouTubeSearchFilter = YouTubeSearchFilter.ALL,
  val selectedMood: YouTubeMoodCategory = YouTubeMoodCategory.QUICK_PICKS,
  val suggestions: List<String> = emptyList(),
  val homeTracks: List<YouTubeTrackItem> = emptyList(),
  val homePlaylists: List<YouTubePlaylistItem> = emptyList(),
  val searchTracks: List<YouTubeTrackItem> = emptyList(),
  val searchPlaylists: List<YouTubePlaylistItem> = emptyList(),
  val activePlaylist: YouTubePlaylistDetail? = null,
  val isLoadingHome: Boolean = false,
  val isSearching: Boolean = false,
  val isLoadingPlaylist: Boolean = false,
  val isLoadingRadio: Boolean = false,
  val showDownloadsTab: Boolean = false,
  val errorMessage: String? = null,
  val hasSubmittedSearch: Boolean = false,
  val botCheckRequiredForTitle: String? = null,
  val recentlyPlayed: List<YouTubeTrackItem> = emptyList()
)

class YouTubeHubController(
  private val scope: CoroutineScope,
  private val downloadManager: YouTubeDownloadManager,
  private val onToast: (String) -> Unit,
  private val onPlayQueue: (Track, List<Track>) -> Unit,
  private val onPlayNext: (Track, List<Track>) -> Unit,
  private val onAddTracksToQueue: (List<Track>) -> Unit,
  private val getCurrentQueueIds: () -> Set<String>,
  private val onRecentlyPlayedChanged: (List<YouTubeTrackItem>) -> Unit = {}
) {
  private val _uiState = MutableStateFlow(YouTubeHubUiState())
  val uiState: StateFlow<YouTubeHubUiState> = _uiState.asStateFlow()

  private val _streamTracks = MutableStateFlow<Map<String, Track>>(emptyMap())
  val streamTracks: StateFlow<Map<String, Track>> = _streamTracks.asStateFlow()
  val warmedStreams: StateFlow<Map<String, WarmedStreamInfo>> = YouTubeStreamPrewarmer.warmedTracks

  private var suggestJob: Job? = null
  private var searchJob: Job? = null
  private var homeJob: Job? = null
  private var playlistJob: Job? = null
  private var radioJob: Job? = null
  private var lastAutoRadioTrackId: String? = null
  private var pendingBotCheckTrack: Track? = null
  private var lastRequestedPlayQueue: List<Track> = emptyList()

  fun onModalOpened() {
    InnerTubeClient.warmUpConfigAsync()
    val st = _uiState.value
    if (st.homeTracks.isEmpty() && st.homePlaylists.isEmpty() && !st.isLoadingHome) {
      selectMood(st.selectedMood, forceRefresh = false)
    } else if (st.homeTracks.isNotEmpty()) {
      YouTubeStreamPrewarmer.warmBrowseList(st.homeTracks.map { it.videoId })
    }
  }

  fun refreshActiveView() {
    val st = _uiState.value
    when {
      st.activePlaylist != null -> openPlaylist(st.activePlaylist.playlistId)
      st.hasSubmittedSearch && st.query.isNotBlank() -> submitQueryOrUrl(st.query)
      !st.showDownloadsTab -> selectMood(st.selectedMood, forceRefresh = true)
    }
  }

  fun selectMood(category: YouTubeMoodCategory, forceRefresh: Boolean = false) {
    homeJob?.cancel()
    _uiState.update {
      it.copy(
        selectedMood = category,
        isLoadingHome = true,
        errorMessage = null,
        showDownloadsTab = false
      )
    }
    homeJob = scope.launch {
      val result = InnerTubeClient.fetchHomeFeed(category, forceRefresh)
      result.fold(
        onSuccess = { feed ->
          _uiState.update {
            it.copy(
              homeTracks = feed.tracks,
              homePlaylists = feed.playlists,
              isLoadingHome = false,
              errorMessage = if (feed.tracks.isEmpty() && feed.playlists.isEmpty()) {
                "No results returned for ${category.label}. Tap Retry to refresh."
              } else null
            )
          }
          if (feed.tracks.isNotEmpty()) {
            YouTubeStreamCache.registerTrackHints(feed.tracks)
            YouTubeStreamPrewarmer.warmBrowseList(feed.tracks.map { it.videoId })
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isLoadingHome = false,
              errorMessage = "Network error loading ${category.label}. Check connection and retry."
            )
          }
        }
      )
    }
  }

  fun updateQuery(query: String) {
    _uiState.update {
      it.copy(
        query = query,
        hasSubmittedSearch = if (query.isBlank()) false else it.hasSubmittedSearch,
        searchTracks = if (query.isBlank()) emptyList() else it.searchTracks,
        searchPlaylists = if (query.isBlank()) emptyList() else it.searchPlaylists,
        suggestions = if (query.isBlank()) emptyList() else it.suggestions,
        errorMessage = null
      )
    }
    suggestJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.length < 2 || InnerTubeClient.parseUrl(trimmed) != null) {
      _uiState.update { it.copy(suggestions = emptyList()) }
      return
    }
    suggestJob = scope.launch {
      delay(240L)
      val list = InnerTubeClient.fetchSearchSuggestions(trimmed)
      if (_uiState.value.query.trim() == trimmed) {
        _uiState.update { it.copy(suggestions = list.take(7)) }
      }
    }
  }

  fun setFilter(filter: YouTubeSearchFilter) {
    _uiState.update { it.copy(activeFilter = filter) }
    val st = _uiState.value
    if (st.hasSubmittedSearch && st.query.isNotBlank() && InnerTubeClient.parseUrl(st.query) == null) {
      submitQueryOrUrl(st.query)
    }
  }

  fun submitQueryOrUrl(rawInput: String = _uiState.value.query) {
    val clean = rawInput.trim()
    if (clean.isBlank()) return
    suggestJob?.cancel()
    _uiState.update {
      it.copy(
        query = clean,
        suggestions = emptyList(),
        showDownloadsTab = false,
        activePlaylist = null,
        errorMessage = null
      )
    }

    when (val parsedUrl = InnerTubeClient.parseUrl(clean)) {
      is YouTubeUrlTarget.Playlist -> {
        openPlaylist(parsedUrl.playlistId)
        return
      }
      is YouTubeUrlTarget.Video -> {
        searchJob?.cancel()
        _uiState.update { it.copy(isSearching = true, hasSubmittedSearch = true) }
        searchJob = scope.launch {
          val videoRes = InnerTubeClient.fetchVideoTrackInfo(parsedUrl.videoId)
          videoRes.fold(
            onSuccess = { trackItem ->
              _uiState.update {
                it.copy(
                  isSearching = false,
                  searchTracks = listOf(trackItem),
                  searchPlaylists = if (parsedUrl.playlistId != null) {
                    listOf(
                      com.example.model.YouTubePlaylistItem(
                        browseId = "VL${parsedUrl.playlistId}",
                        playlistId = parsedUrl.playlistId,
                        title = "Open Linked Playlist",
                        subtitle = "From pasted YouTube URL",
                        thumbnailUrl = trackItem.thumbnailUrl
                      )
                    )
                  } else emptyList(),
                  errorMessage = null
                )
              }
              YouTubeStreamCache.registerTrackHints(listOf(trackItem))
              YouTubeStreamPrewarmer.warmBrowseList(listOf(trackItem.videoId), resolveCount = 1, prebufferCount = 1)
            },
            onFailure = {
              _uiState.update {
                it.copy(
                  isSearching = false,
                  errorMessage = "Could not load video details from this YouTube link."
                )
              }
            }
          )
        }
        return
      }
      null -> Unit
    }

    searchJob?.cancel()
    _uiState.update { it.copy(isSearching = true, hasSubmittedSearch = true) }
    val filter = _uiState.value.activeFilter
    searchJob = scope.launch {
      val result = InnerTubeClient.search(clean, filter)
      result.fold(
        onSuccess = { res ->
          _uiState.update {
            it.copy(
              isSearching = false,
              searchTracks = res.tracks,
              searchPlaylists = res.playlists,
              errorMessage = if (res.tracks.isEmpty() && res.playlists.isEmpty()) {
                "No matches found for \"$clean\"."
              } else null
            )
          }
          if (res.tracks.isNotEmpty()) {
            YouTubeStreamCache.registerTrackHints(res.tracks)
            YouTubeStreamPrewarmer.warmBrowseList(res.tracks.map { it.videoId })
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isSearching = false,
              errorMessage = "Search failed. Check your internet connection and retry."
            )
          }
        }
      )
    }
  }

  fun openPlaylist(playlistId: String) {
    playlistJob?.cancel()
    _uiState.update {
      it.copy(
        isLoadingPlaylist = true,
        showDownloadsTab = false,
        errorMessage = null
      )
    }
    playlistJob = scope.launch {
      val res = InnerTubeClient.fetchPlaylistDetail(playlistId)
      res.fold(
        onSuccess = { detail ->
          _uiState.update {
            it.copy(
              activePlaylist = detail,
              isLoadingPlaylist = false,
              errorMessage = if (detail.tracks.isEmpty()) "This playlist has no playable tracks." else null
            )
          }
          if (detail.tracks.isNotEmpty()) {
            YouTubeStreamCache.registerTrackHints(detail.tracks)
            YouTubeStreamPrewarmer.warmBrowseList(detail.tracks.map { it.videoId })
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isLoadingPlaylist = false,
              errorMessage = "Unable to load YouTube playlist."
            )
          }
        }
      )
    }
  }

  fun closePlaylist() {
    playlistJob?.cancel()
    _uiState.update { it.copy(activePlaylist = null, isLoadingPlaylist = false) }
  }

  fun setShowDownloadsTab(show: Boolean) {
    _uiState.update { it.copy(showDownloadsTab = show) }
  }

  fun playTrack(
    item: YouTubeTrackItem,
    contextItems: List<YouTubeTrackItem>,
    radioAutoQueue: Boolean
  ) {
    YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(item.videoId)
    YouTubeStreamCache.registerTrackHint(item.videoId, item.title, item.artist)
    InnerTubeClient.prefetchStreamUrlAsync(
      videoId = item.videoId,
      quality = YouTubeStreamCache.getActiveQuality(),
      fallbackTitle = item.title,
      fallbackArtist = item.artist
    )
    val queueSource = if (contextItems.any { it.videoId == item.videoId }) {
      contextItems
    } else {
      listOf(item) + contextItems
    }
    YouTubeStreamCache.registerTrackHints(queueSource)
    val domainTracks = queueSource.map { it.toStreamTrack() }
    registerStreamTracks(domainTracks)
    val target = domainTracks.find { it.id == "yt_${item.videoId}" } ?: item.toStreamTrack()
    lastAutoRadioTrackId = target.id
    lastRequestedPlayQueue = domainTracks
    pendingBotCheckTrack = null
    _uiState.update { it.copy(botCheckRequiredForTitle = null) }
    recordRecentlyPlayed(item)
    onPlayQueue(target, domainTracks)

    if (radioAutoQueue && domainTracks.size <= 3) {
      appendRadioTracksAsync(item.videoId, item.watchPlaylistId, showNotice = false)
    }
  }

  fun playNext(item: YouTubeTrackItem) {
    YouTubeStreamCache.registerTrackHint(item.videoId, item.title, item.artist)
    InnerTubeClient.prefetchStreamUrlAsync(
      videoId = item.videoId,
      quality = YouTubeStreamCache.getActiveQuality(),
      fallbackTitle = item.title,
      fallbackArtist = item.artist
    )
    val track = item.toStreamTrack()
    registerStreamTracks(listOf(track))
    onPlayNext(track, listOf(track))
    onToast("Playing \"${track.title}\" next")
  }

  fun addToQueue(item: YouTubeTrackItem) {
    YouTubeStreamCache.registerTrackHint(item.videoId, item.title, item.artist)
    val track = item.toStreamTrack()
    registerStreamTracks(listOf(track))
    onAddTracksToQueue(listOf(track))
    onToast("Added \"${track.title}\" to queue")
  }

  fun startRadio(item: YouTubeTrackItem) {
    YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(item.videoId)
    YouTubeStreamCache.registerTrackHint(item.videoId, item.title, item.artist)
    InnerTubeClient.prefetchStreamUrlAsync(
      videoId = item.videoId,
      quality = YouTubeStreamCache.getActiveQuality(),
      fallbackTitle = item.title,
      fallbackArtist = item.artist
    )
    val seedTrack = item.toStreamTrack()
    registerStreamTracks(listOf(seedTrack))
    lastAutoRadioTrackId = seedTrack.id
    lastRequestedPlayQueue = listOf(seedTrack)
    pendingBotCheckTrack = null
    _uiState.update { it.copy(botCheckRequiredForTitle = null) }
    recordRecentlyPlayed(item)
    onPlayQueue(seedTrack, listOf(seedTrack))
    appendRadioTracksAsync(item.videoId, item.watchPlaylistId, showNotice = true)
  }

  fun playPlaylist(detail: YouTubePlaylistDetail) {
    if (detail.tracks.isEmpty()) return
    YouTubeStreamCache.registerTrackHints(detail.tracks)
    val first = detail.tracks.first()
    YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(first.videoId)
    InnerTubeClient.prefetchStreamUrlAsync(
      videoId = first.videoId,
      quality = YouTubeStreamCache.getActiveQuality(),
      fallbackTitle = first.title,
      fallbackArtist = first.artist
    )
    val domainTracks = detail.tracks.map { it.toStreamTrack() }
    registerStreamTracks(domainTracks)
    lastRequestedPlayQueue = domainTracks
    pendingBotCheckTrack = null
    _uiState.update { it.copy(botCheckRequiredForTitle = null) }
    recordRecentlyPlayed(first)
    onPlayQueue(domainTracks.first(), domainTracks)
  }

  fun onBotCheckRequired(failedTrack: Track?) {
    pendingBotCheckTrack = failedTrack
    val title = failedTrack?.title?.takeIf { it.isNotBlank() } ?: "YouTube stream"
    _uiState.update { it.copy(botCheckRequiredForTitle = title) }
  }

  fun dismissBotCheckPrompt() {
    pendingBotCheckTrack = null
    _uiState.update { it.copy(botCheckRequiredForTitle = null) }
  }

  fun onSignInCompleted() {
    val retryTrack = pendingBotCheckTrack
    pendingBotCheckTrack = null
    _uiState.update { it.copy(botCheckRequiredForTitle = null) }
    if (retryTrack != null) {
      val queue = lastRequestedPlayQueue.takeIf { list -> list.any { it.id == retryTrack.id } }
        ?: listOf(retryTrack)
      onPlayQueue(retryTrack, queue)
    }
  }

  fun queuePlaylist(detail: YouTubePlaylistDetail) {
    if (detail.tracks.isEmpty()) return
    val domainTracks = detail.tracks.map { it.toStreamTrack() }
    registerStreamTracks(domainTracks)
    onAddTracksToQueue(domainTracks)
    onToast("Queued ${domainTracks.size} tracks from \"${detail.title}\"")
  }

  fun downloadTrack(
    item: YouTubeTrackItem,
    quality: YouTubeAudioQuality,
    requireWifi: Boolean = false
  ) {
    val started = downloadManager.enqueueDownload(item, quality, requireWifi)
    if (started) {
      onToast("Downloading \"${item.title}\" (${quality.shortLabel})")
    } else {
      onToast("Wi-Fi required (Download over Wi-Fi only is enabled)")
    }
  }

  fun downloadPlaylist(
    detail: YouTubePlaylistDetail,
    quality: YouTubeAudioQuality,
    requireWifi: Boolean = false
  ) {
    if (detail.tracks.isEmpty()) return
    val count = downloadManager.enqueueAll(detail.tracks, quality, requireWifi)
    if (count > 0) {
      onToast("Queued $count downloads (${quality.shortLabel})")
    } else {
      onToast("Wi-Fi required (Download over Wi-Fi only is enabled)")
    }
  }

  fun clearFinishedDownloads() {
    downloadManager.clearFinished()
  }

  fun maybeAutoExtendRadio(
    currentTrack: Track?,
    upNextTrackIds: List<String>,
    repeatMode: RepeatMode,
    radioEnabled: Boolean
  ) {
    if (!radioEnabled || repeatMode != RepeatMode.OFF) return
    val track = currentTrack ?: return
    if (!track.isYouTubeStream) return
    if (upNextTrackIds.size > 1) return
    if (lastAutoRadioTrackId == track.id) return
    val videoId = track.youTubeVideoId ?: return
    lastAutoRadioTrackId = track.id
    appendRadioTracksAsync(videoId, null, showNotice = false)
  }

  private fun appendRadioTracksAsync(
    seedVideoId: String,
    watchPlaylistId: String?,
    showNotice: Boolean
  ) {
    radioJob?.cancel()
    _uiState.update { it.copy(isLoadingRadio = true) }
    radioJob = scope.launch {
      val res = InnerTubeClient.fetchRadioQueue(seedVideoId, watchPlaylistId)
      res.fold(
        onSuccess = { radioItems ->
          YouTubeStreamCache.registerTrackHints(radioItems)
          val existingIds = getCurrentQueueIds()
          val freshTracks = radioItems
            .map { it.toStreamTrack() }
            .filter { it.id !in existingIds }
            .take(18)
          if (freshTracks.isNotEmpty()) {
            registerStreamTracks(freshTracks)
            onAddTracksToQueue(freshTracks)
            if (showNotice) {
              onToast("Radio started • +${freshTracks.size} similar tracks")
            }
          } else if (showNotice) {
            onToast("Radio queue ready")
          }
        },
        onFailure = {
          if (showNotice) {
            onToast("Could not load YouTube Radio mix")
          }
        }
      )
      _uiState.update { it.copy(isLoadingRadio = false) }
    }
  }

  private fun registerStreamTracks(tracks: List<Track>) {
    if (tracks.isEmpty()) return
    _streamTracks.update { current ->
      val next = LinkedHashMap<String, Track>(current.size + tracks.size)
      next.putAll(current)
      for (t in tracks) {
        next[t.id] = t
      }
      if (next.size > 180) {
        val excess = next.size - 150
        val iter = next.keys.iterator()
        var dropped = 0
        while (iter.hasNext() && dropped < excess) {
          iter.next()
          iter.remove()
          dropped++
        }
      }
      next
    }
  }

  fun updateStreamTrackArtwork(trackId: String, newArtworkPath: String) {
    _streamTracks.update { current ->
      val existing = current[trackId] ?: return@update current
      current + (trackId to existing.copy(artworkPath = newArtworkPath))
    }
  }

  fun restoreRecentlyPlayed(items: List<YouTubeTrackItem>) {
    if (items.isEmpty()) return
    val current = _uiState.value.recentlyPlayed
    val merged = (current + items)
      .filter { it.videoId.isNotBlank() }
      .distinctBy { it.videoId }
      .take(MAX_RECENTLY_PLAYED)
    if (merged == current) return
    _uiState.update { it.copy(recentlyPlayed = merged) }
    YouTubeStreamCache.registerTrackHints(merged)
    registerStreamTracks(merged.map { it.toStreamTrack() })
  }

  fun recordRecentlyPlayed(item: YouTubeTrackItem) {
    val current = _uiState.value.recentlyPlayed
    val next = mergeRecentlyPlayed(current = current, incoming = item)
    if (next == current) return
    _uiState.update { it.copy(recentlyPlayed = next) }
    onRecentlyPlayedChanged(next)
  }

  fun recordRecentlyPlayedTrack(track: Track) {
    val videoId = track.youTubeVideoId ?: return
    val st = _uiState.value
    val existing = st.recentlyPlayed.firstOrNull { it.videoId == videoId }
      ?: st.homeTracks.firstOrNull { it.videoId == videoId }
      ?: st.searchTracks.firstOrNull { it.videoId == videoId }
      ?: st.activePlaylist?.tracks?.firstOrNull { it.videoId == videoId }
    val durationText = existing?.durationText?.takeIf { it.isNotBlank() }
      ?: formatDurationText(track.durationMs)
    val candidate = YouTubeTrackItem(
      videoId = videoId,
      title = track.title.takeIf { it.isNotBlank() && it != "YouTube Track" }
        ?: existing?.title.orEmpty(),
      artist = track.artist.takeIf { it.isNotBlank() && it != "YouTube Music" }
        ?: existing?.artist.orEmpty(),
      album = track.album.takeIf { it.isNotBlank() && it != "YouTube Music" }
        ?: existing?.album.orEmpty(),
      durationText = durationText,
      durationMs = if (track.durationMs > 0L) track.durationMs else (existing?.durationMs ?: 0L),
      thumbnailUrl = track.artworkPath?.takeIf { it.isNotBlank() }
        ?: existing?.thumbnailUrl.orEmpty(),
      watchPlaylistId = existing?.watchPlaylistId
    )
    recordRecentlyPlayed(candidate)
  }

  fun removeRecentlyPlayed(videoId: String) {
    val current = _uiState.value.recentlyPlayed
    val next = current.filterNot { it.videoId == videoId }
    if (next.size == current.size) return
    _uiState.update { it.copy(recentlyPlayed = next) }
    onRecentlyPlayedChanged(next)
  }

  fun clearRecentlyPlayed() {
    if (_uiState.value.recentlyPlayed.isEmpty()) return
    _uiState.update { it.copy(recentlyPlayed = emptyList()) }
    onRecentlyPlayedChanged(emptyList())
  }

  companion object {
    const val MAX_RECENTLY_PLAYED = 25

    internal fun mergeRecentlyPlayed(
      current: List<YouTubeTrackItem>,
      incoming: YouTubeTrackItem,
      maxItems: Int = MAX_RECENTLY_PLAYED
    ): List<YouTubeTrackItem> {
      val cleanId = incoming.videoId.trim()
      if (cleanId.isBlank()) return current
      val existing = current.firstOrNull { it.videoId == cleanId }
      val normalized = YouTubeTrackItem(
        videoId = cleanId,
        title = incoming.title.ifBlank { existing?.title.orEmpty() }.ifBlank { "YouTube Track" },
        artist = incoming.artist.takeIf { it.isNotBlank() && it != "YouTube Music" }
          ?: existing?.artist?.takeIf { it.isNotBlank() }
          ?: incoming.artist.ifBlank { "YouTube Music" },
        album = incoming.album.takeIf { it.isNotBlank() && it != "YouTube Music" }
          ?: existing?.album?.takeIf { it.isNotBlank() }
          ?: incoming.album.ifBlank { "YouTube Music" },
        durationText = incoming.durationText.ifBlank { existing?.durationText.orEmpty() },
        durationMs = if (incoming.durationMs > 0L) incoming.durationMs else (existing?.durationMs ?: 0L),
        thumbnailUrl = incoming.thumbnailUrl.ifBlank {
          existing?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"
        },
        watchPlaylistId = incoming.watchPlaylistId ?: existing?.watchPlaylistId
      )
      return (listOf(normalized) + current.filterNot { it.videoId == cleanId }).take(maxItems)
    }

    private fun formatDurationText(durationMs: Long): String {
      if (durationMs <= 0L) return ""
      val totalSec = durationMs / 1000L
      val hours = totalSec / 3600L
      val minutes = (totalSec % 3600L) / 60L
      val seconds = totalSec % 60L
      return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
      } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
      }
    }
  }
}
