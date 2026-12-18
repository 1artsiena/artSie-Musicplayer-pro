package com.example.viewmodel

import android.app.Application
import android.content.IntentSender
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppBackupBundle
import com.example.data.local.AppBackupManager
import com.example.data.local.AudioExportPackager
import com.example.data.local.BackgroundMediaScannerScheduler
import com.example.data.local.ExportSuggestion
import com.example.data.local.LibrarySyncCoordinator
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.MediaObserverMonitor
import com.example.data.local.MetadataExtractor
import com.example.data.local.MusicDatabase
import com.example.data.local.ReplayStatsSnapshot
import com.example.data.local.ReplayStatsStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.SyncResult
import com.example.data.local.TrackExportDraft
import com.example.data.local.TrackStorageDeleteResult
import com.example.data.local.TrackStorageDeleter
import com.example.util.DiagnosticLogBuffer
import com.example.util.DiagnosticLogFormatter
import com.example.util.LyricsOffsetMath
import com.example.util.LyricsSearchPlaybackCoordinator
import com.example.util.NetworkTransportMonitor
import com.example.data.lyrics.LyricsProvider
import com.example.data.lyrics.OnlineLyricsRepository
import com.example.data.lyrics.TrackOnlineLyricsState
import com.example.data.youtube.CachedSongEntry
import com.example.data.youtube.InnerTubeClient
import com.example.data.youtube.YouTubeDownloadManager
import com.example.data.youtube.YouTubeStreamCache
import com.example.data.youtube.YouTubeStreamPrewarmer
import com.example.model.AppSettings
import com.example.model.AttachedMidi
import com.example.model.CustomLyricsFont
import com.example.model.LinkedFolder
import com.example.model.LyricLine
import com.example.ui.components.LocalBitmapCache
import com.example.ui.theme.ArtworkAmbientColorCache
import com.example.ui.theme.evictCachedCustomFont
import com.example.model.MainTab
import com.example.model.NetworkTransportType
import com.example.model.PlaybackSource
import com.example.model.Playlist
import com.example.model.PlaylistSubTab
import com.example.model.PlayerSheetTab
import com.example.model.PolicyDocument
import com.example.model.RepeatMode
import com.example.model.ReplayGainMode
import com.example.model.SortOrder
import com.example.model.SubFilter
import com.example.model.THEME_PRESETS
import com.example.model.ThemeConfig
import com.example.model.ThemePreset
import com.example.model.Track
import com.example.model.BitPerfectStatus
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.model.buildYouTubeArtworkCandidateUrls
import com.example.model.isYouTubeStream
import com.example.model.upgradeYouTubeArtworkUrl
import com.example.model.youTubeVideoId
import com.example.player.AudioDspHardwareRegistry
import com.example.player.BitPerfectAudioCoordinator
import com.example.player.EqBandMeta
import com.example.player.PlaybackUiState
import com.example.player.PlayerController
import com.example.player.SpectrumAudioSink
import com.example.player.SpectrumFrame
import com.example.player.midi.MidiParser
import com.example.voice.ArtCVoiceCoordinator
import com.example.voice.SystemTalkBackMonitor
import com.example.voice.TtsVoiceOption
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceLibraryMatch
import com.example.voice.VoiceLibraryMatcher
import com.example.voice.VoiceTalkBackSpeaker
import com.example.voice.VoiceUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.compose.runtime.Immutable
import com.example.model.DateTrackGroup
import com.example.model.FolderGroupSummary
import com.example.model.MediaGroupSummary
import com.example.model.PlaylistCardSummary
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

@Immutable
data class StorageStatsUiState(
  val songCacheBytes: Long = 0L,
  val imageCacheBytes: Long = 0L,
  val cachedSongs: List<CachedSongEntry> = emptyList()
)

@Immutable
data class MusicUiState(
  val activeTab: MainTab = MainTab.ONLINE,
  val tabDirection: Int = 1,
  val playlistSubTab: PlaylistSubTab = PlaylistSubTab.LAST_ADDED,
  val subFilter: SubFilter? = null,
  val searchQuery: String = "",
  val sortOrder: SortOrder = SortOrder.ADDED_DESC,
  val isFullScreenOpen: Boolean = false,
  val isNowPlayingLandscape: Boolean = false,
  val activePlayerTab: PlayerSheetTab = PlayerSheetTab.NOW_PLAYING,
  val isLibraryPaneHidden: Boolean = false,
  val showThemeModal: Boolean = false,
  val showSettingsModal: Boolean = false,
  val settingsCategoryIndex: Int = 0, // 0=Audio & EQ, 1=Voice, 2=Lyrics, 3=Motion & UI
  val showPolicyModal: Boolean = false,
  val activePolicyDoc: PolicyDocument? = null,
  val showDonationModal: Boolean = false,
  val showSyncModal: Boolean = false,
  val showWelcomeSyncModal: Boolean = false,
  val showQuickTutorialModal: Boolean = false,
  val showLyricsProviderModal: Boolean = false,
  val showEqStudioModal: Boolean = false,
  val showReplayStatsModal: Boolean = false,
  val showDiagnosticsModal: Boolean = false,
  val showLanguagePickerModal: Boolean = false,
  val showCachedSongsModal: Boolean = false,
  val qualityPickerMode: String? = null, // "wifi", "mobile", "download"
  val syncPermissionDenied: Boolean = false,
  val showSleepTimerModal: Boolean = false,
  val sleepTimerRemainingSec: Long? = null,
  val sleepTimerEndOfTrack: Boolean = false,
  val editingTrack: Track? = null,
  val coverSearchTrack: Track? = null,
  val lyricsEditorTrack: Track? = null,
  val playlistPickerTrack: Track? = null,
  val songInfoTrack: Track? = null,
  val lyricsOffsetTrack: Track? = null,
  val confirmRemoveLibraryTrack: Track? = null,
  val confirmDeleteMobileTrack: Track? = null,
  val isImporting: Boolean = false,
  val importDone: Int = 0,
  val importTotal: Int = 0,
  val importLabel: String = "",
  val isRefreshing: Boolean = false,
  val isExportingCopy: Boolean = false,
  val toastMessage: String? = null,
  val isSplashVisible: Boolean = true,
  val isInitialDataReady: Boolean = false
)

@Immutable
data class CoverSearchUiState(
  val query: String = "",
  val filter: YouTubeSearchFilter = YouTubeSearchFilter.SONGS,
  val results: List<YouTubeTrackItem> = emptyList(),
  val isSearching: Boolean = false,
  val isSaving: Boolean = false,
  val errorMessage: String? = null
)

@Immutable
data class ActiveLyricsSourceMeta(
  val sourceLabel: String = "",
  val activeProvider: LyricsProvider? = null,
  val isSynced: Boolean = false,
  val isWordSynced: Boolean = false,
  val isAutoSearching: Boolean = false,
  val isFallbackHint: Boolean = false,
  val trackOnlineState: TrackOnlineLyricsState? = null
)

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

  private val db = MusicDatabase.getInstance(application)
  private val repository = LocalLibraryRepository(application, db.musicDao())
  private val settingsStore = SettingsDataStore(application)
  private val playerController = PlayerController(application)
  private val voiceCoordinator = ArtCVoiceCoordinator.getInstance(application)
  private val talkBackSpeaker = VoiceTalkBackSpeaker(application)
  private val systemTalkBackMonitor = SystemTalkBackMonitor(application)
  private val bitPerfectCoordinator = BitPerfectAudioCoordinator.getInstance(application)
  private val onlineLyricsRepository = OnlineLyricsRepository.getInstance(application)
  private val networkMonitor = NetworkTransportMonitor(application)
  private val replayStatsStore = ReplayStatsStore(application)
  private val youtubeDownloadManager = YouTubeDownloadManager(application, repository) { savedTrack ->
    showToast("Saved \"${savedTrack.title}\" to artSie/music")
  }

  private val _uiState = MutableStateFlow(MusicUiState(isSplashVisible = !hasShownSplashThisProcess))
  val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()
  val voiceState: StateFlow<VoiceUiState> = voiceCoordinator.voiceState
  val availableTtsVoices: StateFlow<List<TtsVoiceOption>> = talkBackSpeaker.availableVoices
  val bitPerfectStatus: StateFlow<BitPerfectStatus> = bitPerfectCoordinator.status
  val networkTransport: StateFlow<NetworkTransportType> = networkMonitor.transportType
  val replayStats: StateFlow<ReplayStatsSnapshot> = replayStatsStore.statsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReplayStatsSnapshot())
  private val _storageStats = MutableStateFlow(StorageStatsUiState())
  val storageStats: StateFlow<StorageStatsUiState> = _storageStats.asStateFlow()
  val eqBandMetadata: StateFlow<List<EqBandMeta>> = AudioDspHardwareRegistry.bandsMeta
  val eqHardwareAttached: StateFlow<Boolean> = AudioDspHardwareRegistry.isHardwareAttached
  private var pendingAssistantCommand: VoiceCommand? = null
  private var lastAnnouncedTrackId: String? = null
  private var suppressTrackAnnounceUntilMs: Long = 0L
  private var initializedTrackAnnouncer: Boolean = false
  private var lastNonZeroVolume: Float = 0.75f
  private var lastAutoSyncCheckAtMs: Long = 0L
  private var lastLockedVolumeNoticeAtMs: Long = 0L
  @Volatile private var openedExternalUriThisLaunch: Boolean = false
  private var backgroundEnrichmentJob: Job? = null
  private val pendingEnrichmentLock = Any()
  private val pendingEnrichmentQueue = LinkedHashSet<String>()
  private val _coverSearchState = MutableStateFlow(CoverSearchUiState())
  val coverSearchState: StateFlow<CoverSearchUiState> = _coverSearchState.asStateFlow()
  private var coverSearchJob: Job? = null

  private companion object {
    const val AUTO_SYNC_COOLDOWN_MS = 5 * 60 * 1000L
    @Volatile var hasShownSplashThisProcess: Boolean = false
  }

  val tracks: StateFlow<List<Track>> = repository.tracksFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val playlists: StateFlow<List<Playlist>> = repository.playlistsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favorites: StateFlow<Set<String>> = repository.favoritesFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val customLyrics: StateFlow<Map<String, String>> = repository.customLyricsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val cachedLrc: StateFlow<Map<String, String>> = repository.cachedLrcFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val customMidiMap: StateFlow<Map<String, AttachedMidi>> = repository.customMidiFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val linkedFolders: StateFlow<List<LinkedFolder>> = repository.linkedFoldersFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _themeConfig = MutableStateFlow(ThemeConfig())
  val themeConfig: StateFlow<ThemeConfig> = _themeConfig.asStateFlow()

  private val _appSettings = MutableStateFlow(AppSettings())
  val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

  val activeYtQuality: StateFlow<YouTubeAudioQuality> = combine(
    appSettings,
    networkTransport
  ) { settings, transport ->
    when (transport) {
      NetworkTransportType.WIFI_UNMETERED -> settings.ytWifiAudioQuality
      NetworkTransportType.MOBILE_METERED -> settings.ytMobileAudioQuality
      NetworkTransportType.OFFLINE -> settings.ytWifiAudioQuality
    }
  }.distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), YouTubeAudioQuality.AUTO_BEST)

  val lyricsOffsetsMs: StateFlow<Map<String, Long>> = settingsStore.lyricsOffsetsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val playbackState: StateFlow<PlaybackUiState> = playerController.playbackState
  val spectrumFrame: StateFlow<SpectrumFrame> = SpectrumAudioSink.spectrumFlow

  private val youtubeStreamTracksFlow = MutableStateFlow<Map<String, Track>>(emptyMap())
  private val youtubeController = YouTubeHubController(
    scope = viewModelScope,
    downloadManager = youtubeDownloadManager,
    onToast = ::showToast,
    onPlayQueue = { target, queue -> playTrack(target, queue) },
    onPlayNext = { target, pool ->
      playerController.playTrackNextInQueue(target.id, pool)
    },
    onAddTracksToQueue = { extra ->
      playerController.addTracksToQueue(extra)
    },
    getCurrentQueueIds = {
      val pb = playbackState.value
      (pb.upNextTrackIds + listOfNotNull(pb.currentTrackId)).toSet()
    },
    onRecentlyPlayedChanged = { updated ->
      viewModelScope.launch {
        settingsStore.saveYouTubeRecentlyPlayed(updated)
      }
    }
  )

  val currentTrack: StateFlow<Track?> = combine(
    tracks,
    youtubeStreamTracksFlow,
    playbackState.map { it.currentTrackId }.distinctUntilChanged()
  ) { list, ytMap, trackId ->
    if (trackId == null) null else list.find { it.id == trackId } ?: ytMap[trackId]
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val upNextTracks: StateFlow<List<Track>> = combine(
    tracks,
    youtubeStreamTracksFlow,
    playbackState.map { it.upNextTrackIds }.distinctUntilChanged()
  ) { list, ytMap, upNextIds ->
    if (upNextIds.isEmpty()) return@combine emptyList()
    val byId = list.associateBy { it.id }
    upNextIds.mapNotNull { byId[it] ?: ytMap[it] }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val historyTracks: StateFlow<List<Track>> = combine(
    tracks,
    youtubeStreamTracksFlow,
    playbackState.map { it.historyTrackIds }.distinctUntilChanged()
  ) { list, ytMap, historyIds ->
    if (historyIds.isEmpty()) return@combine emptyList()
    val byId = list.associateBy { it.id }
    historyIds.mapNotNull { byId[it] ?: ytMap[it] }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val adjacentQueueTracks: StateFlow<Pair<Track?, Track?>> = combine(
    tracks,
    youtubeStreamTracksFlow,
    playbackState.map { it.queueTrackIds to it.currentTrackId }.distinctUntilChanged()
  ) { list, ytMap, (queueIds, currentId) ->
    if (currentId == null || queueIds.size <= 1) return@combine (null to null)
    val byId = list.associateBy { it.id }
    val resolvedQueue = queueIds.mapNotNull { byId[it] ?: ytMap[it] }
    if (resolvedQueue.size <= 1) return@combine (null to null)
    val idx = resolvedQueue.indexOfFirst { it.id == currentId }
    if (idx < 0) return@combine (null to null)
    val prev = resolvedQueue[if (idx - 1 >= 0) idx - 1 else resolvedQueue.lastIndex]
      .takeIf { it.id != currentId }
    val next = resolvedQueue[if (idx + 1 < resolvedQueue.size) idx + 1 else 0]
      .takeIf { it.id != currentId }
    prev to next
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null to null)

  val prevTrackInQueue: StateFlow<Track?> = adjacentQueueTracks
    .map { it.first }
    .distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val nextTrackInQueue: StateFlow<Track?> = adjacentQueueTracks
    .map { it.second }
    .distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  private val tracksBySignature: StateFlow<Map<String, Track>> = tracks
    .map { list -> list.associateBy { it.signature } }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val recentTracks: StateFlow<List<Track>> = tracks
    .map { list ->
      var alreadyDesc = true
      for (i in 1 until list.size) {
        if (list[i].addedAt > list[i - 1].addedAt) {
          alreadyDesc = false
          break
        }
      }
      if (alreadyDesc) list else list.sortedByDescending { it.addedAt }
    }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recentDateGroups: StateFlow<List<DateTrackGroup>> = recentTracks
    .map { list -> computeDateTrackGroups(list) }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favoriteTracks: StateFlow<List<Track>> = combine(tracks, favorites) { list, favSet ->
    if (favSet.isEmpty()) emptyList() else list.filter { favSet.contains(it.signature) }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val playlistCards: StateFlow<List<PlaylistCardSummary>> = combine(
    playlists,
    tracksBySignature
  ) { list, bySig ->
    list.map { pl ->
      var count = 0
      var firstArt: String? = null
      for (sig in pl.trackSignatures) {
        val tr = bySig[sig] ?: continue
        count++
        if (firstArt == null && !tr.artworkPath.isNullOrBlank()) {
          firstArt = tr.artworkPath
        }
      }
      PlaylistCardSummary(
        playlist = pl,
        songCount = count,
        artworkPath = firstArt
      )
    }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredSongs: StateFlow<List<Track>> = combine(
    tracks,
    uiState.map { it.searchQuery to it.sortOrder }.distinctUntilChanged()
  ) { list, (query, order) ->
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) list else list.filter {
      it.title.lowercase().contains(q) ||
        it.artist.lowercase().contains(q) ||
        it.album.lowercase().contains(q) ||
        it.genre.lowercase().contains(q)
    }
    when (order) {
      SortOrder.ADDED_DESC -> filtered.sortedByDescending { it.addedAt }
      SortOrder.ADDED_ASC -> filtered.sortedBy { it.addedAt }
      SortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
      SortOrder.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
      SortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
    }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val artistGroups: StateFlow<List<MediaGroupSummary>> = tracks
    .map { list -> computeMediaGroups(list) { it.artist.ifBlank { "Unknown Artist" } } }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val folderGroups: StateFlow<List<FolderGroupSummary>> = combine(
    tracks,
    linkedFolders
  ) { list, folders ->
    computeFolderGroups(list, folders)
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val subFilterTracks: StateFlow<List<Track>> = combine(
    tracks,
    tracksBySignature,
    playlists,
    linkedFolders,
    uiState.map { it.subFilter }.distinctUntilChanged()
  ) { list, bySig, allPlaylists, folders, sub ->
    if (sub == null) return@combine emptyList()
    when (sub.type) {
      "playlist" -> {
        val pl = allPlaylists.find { it.id == sub.value } ?: return@combine emptyList()
        pl.trackSignatures.mapNotNull { bySig[it] }
      }
      "folder" -> {
        val folderNamesById = folders.associate { it.id to it.name }
        list.filter { resolveTrackFolderKey(it, folderNamesById) == sub.value }
      }
      "artist", "album" -> LyricsOffsetMath.filterTracksForSubFilter(list, sub.type, sub.value)
      else -> emptyList()
    }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val extractedMidiLyricsCache = ConcurrentHashMap<String, Pair<String, String>>()

  @OptIn(ExperimentalCoroutinesApi::class)
  val midiSyncedLyrics: StateFlow<Map<String, String>> = customMidiMap
    .mapLatest { midiMap ->
      withContext(Dispatchers.IO) {
        midiMap.mapValues { (sig, attached) ->
          val cacheKey = "${attached.filePath}|${attached.updatedAt}"
          val cached = extractedMidiLyricsCache[sig]
          if (cached != null && cached.first == cacheKey) {
            cached.second
          } else {
            val extracted = MidiParser.extractSyncedLyricsAsLrc(File(attached.filePath))
            extractedMidiLyricsCache[sig] = cacheKey to extracted
            extracted
          }
        }.filterValues { it.isNotBlank() }
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val activeTrackLyrics: StateFlow<List<LyricLine>> = combine(
    currentTrack,
    customLyrics,
    cachedLrc,
    midiSyncedLyrics,
    onlineLyricsRepository.states
  ) { track, customMap, lrcMap, midiLrcMap, onlineMap ->
    if (track == null) return@combine emptyList()
    val baseKey = track.fileName.substringBeforeLast('.').lowercase()
    val onlineResult = onlineMap[track.signature]
    val manualSrc = customMap[track.signature]
      ?: lrcMap[baseKey]
      ?: track.rawLyrics.takeIf { it.isNotBlank() }
      ?: midiLrcMap[track.signature]
    val src = manualSrc
      ?: onlineResult?.activeLyrics?.rawLrc
      ?: ""
    val durSec = if (track.durationMs > 5000L) track.durationMs / 1000f else 180f
    if (src.isNotBlank()) {
      MetadataExtractor.parseLyricsLines(
        rawText = src,
        durationSec = durSec,
        trackTitle = track.title,
        trackArtist = track.artist
      )
    } else if (onlineResult?.isAutoSearching == true) {
      emptyList()
    } else {
      MetadataExtractor.parseLyricsLines(
        listOf(
          "both: ♪ ${track.title} — ${track.artist}",
          "v1: No embedded or online lyrics found yet",
          "v2: Tap Choose lyrics provider below or ••• to edit",
          "both: Supports word-by-word Enhanced LRC & Duet karaoke wipe",
          "v1: Tap any lyric line to jump straight to that moment"
        ).joinToString("\n"),
        durSec
      )
    }
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeTrackLyricsMeta: StateFlow<ActiveLyricsSourceMeta> = combine(
    currentTrack,
    customLyrics,
    cachedLrc,
    midiSyncedLyrics,
    onlineLyricsRepository.states
  ) { track, customMap, lrcMap, midiLrcMap, onlineMap ->
    if (track == null) return@combine ActiveLyricsSourceMeta()
    val baseKey = track.fileName.substringBeforeLast('.').lowercase()
    val onlineState = onlineMap[track.signature]
    when {
      !customMap[track.signature].isNullOrBlank() -> ActiveLyricsSourceMeta(
        sourceLabel = "Custom Lyrics",
        isSynced = true,
        trackOnlineState = onlineState
      )
      !lrcMap[baseKey].isNullOrBlank() -> ActiveLyricsSourceMeta(
        sourceLabel = "Local .LRC",
        isSynced = true,
        trackOnlineState = onlineState
      )
      track.rawLyrics.isNotBlank() -> ActiveLyricsSourceMeta(
        sourceLabel = "Embedded Lyrics",
        isSynced = true,
        trackOnlineState = onlineState
      )
      !midiLrcMap[track.signature].isNullOrBlank() -> ActiveLyricsSourceMeta(
        sourceLabel = "MIDI Karaoke",
        isSynced = true,
        trackOnlineState = onlineState
      )
      onlineState?.activeLyrics != null -> {
        val activeLrc = onlineState.activeLyrics!!
        ActiveLyricsSourceMeta(
          sourceLabel = onlineState.activeProvider?.displayName ?: "Online Sync",
          activeProvider = onlineState.activeProvider,
          isSynced = activeLrc.isSynced,
          isWordSynced = activeLrc.isWordSynced,
          isAutoSearching = onlineState.isAutoSearching,
          trackOnlineState = onlineState
        )
      }
      else -> ActiveLyricsSourceMeta(
        sourceLabel = if (onlineState?.isAutoSearching == true) "Syncing lyrics..." else "Choose lyrics provider",
        isAutoSearching = onlineState?.isAutoSearching == true,
        isFallbackHint = onlineState?.isAutoSearching != true,
        trackOnlineState = onlineState
      )
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveLyricsSourceMeta())

  val activeTrackLyricsOffsetMs: StateFlow<Long> = combine(
    currentTrack,
    lyricsOffsetsMs
  ) { track, offsets ->
    if (track == null) 0L else offsets[track.signature] ?: 0L
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

  private var isAppInForeground = false
  private var latestAutoScanEnabled = AppSettings().mediaStoreAutoScanEnabled
  private var latestLinkedFolders: List<LinkedFolder> = emptyList()

  private val mediaObserverMonitor = MediaObserverMonitor(
    context = application,
    scope = viewModelScope
  ) { res ->
    if (res.added > 0) {
      showToast("Added ${res.added} new ${if (res.added == 1) "song" else "songs"} to library")
    }
  }

  private var volumeSaveJob: Job? = null
  private var themeSaveJob: Job? = null
  private var settingsSaveJob: Job? = null
  @Volatile private var hasPendingThemeSave = false
  @Volatile private var hasPendingSettingsSave = false
  private val lyricsSearchPlaybackCoordinator = LyricsSearchPlaybackCoordinator()
  private val _isYouTubeSignedIn = MutableStateFlow(false)
  val isYouTubeSignedIn: StateFlow<Boolean> = _isYouTubeSignedIn.asStateFlow()

  init {
    InnerTubeClient.init(application)
    YouTubeStreamPrewarmer.init(application)
    _isYouTubeSignedIn.value = InnerTubeClient.isSignedIn()
    bitPerfectCoordinator.initialize()
    playerController.connect()
    viewModelScope.launch {
      settingsStore.themeConfigFlow.collect { stored ->
        if (!hasPendingThemeSave) {
          _themeConfig.value = stored
        }
      }
    }
    viewModelScope.launch {
      settingsStore.appSettingsFlow.collect { stored ->
        if (!hasPendingSettingsSave) {
          _appSettings.value = stored
        }
      }
    }
    viewModelScope.launch {
      activeYtQuality.collect { quality ->
        YouTubeStreamPrewarmer.setQuality(quality)
        YouTubeStreamCache.setActiveQuality(quality)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.songCacheLimitMb }.distinctUntilChanged().collect { limitMb ->
        YouTubeStreamCache.setCacheLimitMb(limitMb)
        refreshStorageStats()
      }
    }
    viewModelScope.launch {
      appSettings.map { it.bitPerfectUsbEnabled }.distinctUntilChanged().collect { enabled ->
        bitPerfectCoordinator.setPreferenceEnabled(enabled)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.crossfade to it.crossfadeDurationSec }.distinctUntilChanged().collect { (enabled, sec) ->
        playerController.setCrossfadeEnabled(enabled)
        playerController.setCrossfadeDurationSec(sec)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.playPauseFadeMs }.distinctUntilChanged().collect { fadeMs ->
        playerController.setPlayPauseFadeMs(fadeMs)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.replayGainMode to it.loudnessNormalizationEnabled }.distinctUntilChanged().collect { (mode, norm) ->
        playerController.setReplayGainSettings(mode, norm)
      }
    }
    viewModelScope.launch {
      appSettings.map {
        Triple(it.playResetsShuffle, it.continueToNextAlbum, it.dontRepeatInSession)
      }.distinctUntilChanged().collect { (resetShuffle, contAlbum, noRepeat) ->
        playerController.setPlayResetsShuffle(resetShuffle)
        playerController.setContinueToNextAlbum(contAlbum)
        playerController.setDontRepeatInSession(noRepeat)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.appModeOnlineEnabled }.distinctUntilChanged().collect { onlineEnabled ->
        if (!onlineEnabled && _uiState.value.activeTab == MainTab.ONLINE) {
          _uiState.update { it.copy(activeTab = MainTab.SONGS, subFilter = null) }
          persistNavigationState()
        }
      }
    }
    viewModelScope.launch {
      appSettings.map { it.playbackSpeed }.distinctUntilChanged().collect { speed ->
        playerController.setPlaybackSpeed(speed)
      }
    }
    viewModelScope.launch {
      appSettings.collect { s ->
        talkBackSpeaker.updateConfig(s)
      }
    }
    viewModelScope.launch {
      appSettings.map { it.customSoundFontPath }.distinctUntilChanged().collect { path ->
        playerController.loadSoundFont(path)
      }
    }
    viewModelScope.launch {
      var trackedId: String? = null
      var accumulatedMs = 0L
      var countedPlay = false
      var lastTickMs = System.currentTimeMillis()
      while (isActive) {
        delay(2000L)
        val now = System.currentTimeMillis()
        val delta = (now - lastTickMs).coerceIn(0L, 4000L)
        lastTickMs = now
        val pb = playbackState.value
        val track = currentTrack.value
        if (pb.isPlaying && track != null) {
          if (track.id != trackedId) {
            trackedId = track.id
            accumulatedMs = 0L
            countedPlay = false
          }
          accumulatedMs += delta
          val shouldCountPlay = !countedPlay && accumulatedMs >= 6_000L
          if (shouldCountPlay) {
            countedPlay = true
          }
          runCatching {
            replayStatsStore.recordTrackListen(
              track = track,
              listenDeltaMs = delta,
              countAsNewPlay = shouldCountPlay
            )
          }
        }
      }
    }
    viewModelScope.launch {
      combine(customMidiMap, tracks) { midiMap, trackList ->
        midiMap to trackList
      }.collect { (midiMap, trackList) ->
        playerController.updateMidiAttachments(midiMap, trackList)
      }
    }
    viewModelScope.launch {
      combine(
        currentTrack,
        upNextTracks
      ) { cur, upNext ->
        cur to upNext
      }.distinctUntilChanged().collect { (cur, upNext) ->
        onlineLyricsRepository.prefetchForQueue(
          currentTrack = cur,
          upNextTracks = upNext,
          hasLocalLyricsFor = ::hasBuiltInOrCustomLyrics
        )
      }
    }
    viewModelScope.launch {
      combine(
        currentTrack,
        onlineLyricsRepository.states,
        customLyrics,
        cachedLrc,
        midiSyncedLyrics
      ) { cur, onlineMap, _, _, _ ->
        val sig = cur?.signature
        val searching = cur != null &&
          !hasBuiltInOrCustomLyrics(cur) &&
          (onlineMap[cur.signature]?.isAutoSearching == true)
        sig to searching
      }.distinctUntilChanged().collect { (sig, isSearching) ->
        when (
          lyricsSearchPlaybackCoordinator.onSearchStateChanged(
            trackSignature = sig,
            isAutoSearching = isSearching,
            isPlaybackActiveOrPending = playerController.isPlaybackActiveOrPending()
          )
        ) {
          LyricsSearchPlaybackCoordinator.Action.PAUSE -> playerController.pause()
          LyricsSearchPlaybackCoordinator.Action.RESUME -> playerController.play()
          LyricsSearchPlaybackCoordinator.Action.NONE -> Unit
        }
      }
    }
    viewModelScope.launch {
      combine(
        voiceCoordinator.duckPlayback,
        talkBackSpeaker.isSpeaking,
        systemTalkBackMonitor.isSpeaking,
        appSettings.map { it.talkBackDuckingBehavior to it.talkBackDuckLevel }.distinctUntilChanged()
      ) { voiceDucked, inAppTtsSpeaking, systemTalkBackSpeaking, duckConfig ->
        val shouldDuck = voiceDucked || inAppTtsSpeaking || systemTalkBackSpeaking
        Triple(shouldDuck, duckConfig.first, duckConfig.second)
      }.distinctUntilChanged().collect { (ducked, behavior, level) ->
        playerController.setVoiceDucking(
          ducked = ducked,
          behavior = behavior,
          duckLevel = level
        )
      }
    }
    viewModelScope.launch {
      combine(
        currentTrack,
        playbackState.map { it.isPlaying }.distinctUntilChanged()
      ) { track, playing ->
        track to playing
      }.collect { (track, playing) ->
        if (!initializedTrackAnnouncer) {
          if (_uiState.value.isInitialDataReady || track != null) {
            lastAnnouncedTrackId = track?.id
            initializedTrackAnnouncer = true
          }
          return@collect
        }
        if (track != null && playing && track.id != lastAnnouncedTrackId) {
          lastAnnouncedTrackId = track.id
          val s = appSettings.value
          if (s.talkBackEnabled && s.talkBackAnnounceTracks && System.currentTimeMillis() > suppressTrackAnnounceUntilMs) {
            talkBackSpeaker.speak("Now playing ${track.title} by ${track.artist}")
          }
        }
      }
    }
    viewModelScope.launch {
      voiceCoordinator.commands.collect { dispatched ->
        executeVoiceCommand(dispatched.command, dispatched.rawText)
      }
    }
    viewModelScope.launch {
      LibrarySyncCoordinator.autoScanNotices.collect { notice ->
        if (notice.addedCount > 0) {
          showToast("Added ${notice.addedCount} new ${if (notice.addedCount == 1) "song" else "songs"} to library")
        }
      }
    }
    viewModelScope.launch {
      combine(
        settingsStore.appSettingsFlow.map { it.mediaStoreAutoScanEnabled }.distinctUntilChanged(),
        repository.linkedFoldersFlow
      ) { autoScanEnabled, folders ->
        autoScanEnabled to folders
      }.collect { (autoScanEnabled, folders) ->
        latestAutoScanEnabled = autoScanEnabled
        latestLinkedFolders = folders
        refreshBackgroundMonitoringState()
        BackgroundMediaScannerScheduler.syncSchedule(
          context = getApplication(),
          knownAutoScanEnabled = autoScanEnabled,
          knownHasLinkedFolders = folders.isNotEmpty()
        )
      }
    }
    viewModelScope.launch {
      val s = settingsStore.appSettingsFlow.first()
      val session = settingsStore.sessionStateFlow.first()
      if (session.volume > 0.02f) {
        lastNonZeroVolume = session.volume.coerceIn(0f, 1f)
      }
      val safeActiveTab = if (!s.appModeOnlineEnabled && session.activeTab == MainTab.ONLINE) {
        MainTab.SONGS
      } else {
        session.activeTab
      }
      _uiState.update {
        it.copy(
          activeTab = safeActiveTab,
          playlistSubTab = session.playlistSubTab,
          activePlayerTab = if (openedExternalUriThisLaunch) it.activePlayerTab else session.activePlayerTab,
          sortOrder = session.sortOrder,
          isLibraryPaneHidden = session.isLibraryPaneHidden
        )
      }
      playerController.restoreSessionState(
        volume = session.volume,
        shuffleEnabled = session.shuffleEnabled,
        repeatMode = session.repeatMode,
        lastTrackId = session.lastTrackId.takeIf { it.isNotBlank() },
        lastPositionMs = session.lastPositionMs
      )

      playerController.onPlaybackError = { errMsg -> showToast(errMsg) }
      playerController.onQueueEndedNeedsNextAlbum = { endedTrack ->
        handleContinueToNextAlbum(endedTrack)
      }
      playerController.onYouTubeBotCheckRequired = { failedTrack ->
        _isYouTubeSignedIn.value = InnerTubeClient.isSignedIn()
        youtubeController.onBotCheckRequired(failedTrack)
        val fallbackTab = if (appSettings.value.appModeOnlineEnabled) MainTab.ONLINE else MainTab.SONGS
        _uiState.update {
          it.copy(
            activeTab = fallbackTab,
            subFilter = null,
            isFullScreenOpen = false,
            isNowPlayingLandscape = false
          )
        }
        persistNavigationState()
      }
      refreshStorageStats()
      launch {
        val restoredRecent = settingsStore.youtubeRecentlyPlayedFlow.first()
        youtubeController.restoreRecentlyPlayed(restoredRecent)
      }
      launch {
        youtubeController.streamTracks.collect { map ->
          youtubeStreamTracksFlow.value = map
        }
      }
      launch {
        currentTrack
          .map { it?.takeIf { track -> track.isYouTubeStream } }
          .distinctUntilChanged { old, new -> old?.id == new?.id }
          .collect { ytTrack ->
            if (ytTrack != null) {
              youtubeController.recordRecentlyPlayedTrack(ytTrack)
            }
          }
      }
      launch {
        combine(
          currentTrack,
          playbackState.map { it.upNextTrackIds }.distinctUntilChanged(),
          playbackState.map { it.repeatMode }.distinctUntilChanged(),
          appSettings.map { it.ytRadioAutoQueue }.distinctUntilChanged()
        ) { curr, upNextIds, repeat, radioOn ->
          youtubeController.maybeAutoExtendRadio(curr, upNextIds, repeat, radioOn)
        }.collect {}
      }
      launch {
        combine(tracks, youtubeStreamTracksFlow) { localList, ytMap ->
          val localIds = localList.mapTo(HashSet(localList.size)) { it.id }
          localList + ytMap.values.filter { it.id !in localIds }
        }.collect { list ->
          playerController.updateQueueMetadata(list)
        }
      }
      launch {
        playbackState
          .map { Triple(it.currentTrackId.orEmpty(), it.currentPositionMs / 3000L, it.isPlaying) }
          .distinctUntilChanged()
          .collect { (trackId, _, _) ->
            if (trackId.isNotBlank()) {
              settingsStore.saveLastPlaybackPosition(trackId, playbackState.value.currentPositionMs)
            }
          }
      }

      latestAutoScanEnabled = s.mediaStoreAutoScanEnabled
      repository.tracksFlow.first()
      launch(Dispatchers.IO) {
        runCatching { repository.backfillMissingFolderPathsIfNeeded() }
      }
      val hasPerm = LocalLibraryRepository.hasAudioReadPermission(getApplication())
      _uiState.update { it.copy(isInitialDataReady = true) }
      if (!_uiState.value.isSplashVisible) {
        hasShownSplashThisProcess = true
      }
      pendingAssistantCommand?.let { cmd ->
        pendingAssistantCommand = null
        executeVoiceCommand(cmd, "")
      }
      val needsAutoSync = s.lastSyncAt == 0L || (System.currentTimeMillis() - s.lastSyncAt) >= AUTO_SYNC_COOLDOWN_MS
      if (!s.hasCompletedSyncOnboarding) {
        if (hasPerm) {
          val updated = s.copy(
            hasCompletedSyncOnboarding = true,
            mediaStoreAutoScanEnabled = true
          )
          saveAppSettingsImmediate(updated)
          if (!s.hasCompletedQuickTutorial && !openedExternalUriThisLaunch) {
            _uiState.update { it.copy(showQuickTutorialModal = true) }
          }
          if (updated.autoSyncOnStart && needsAutoSync) {
            delay(600L)
            syncLibrary(silentIfEmpty = true, force = false)
          }
        } else {
          if (!openedExternalUriThisLaunch) {
            _uiState.update { it.copy(showWelcomeSyncModal = true) }
          }
          if (s.autoSyncOnStart && needsAutoSync && repository.hasLinkedFolders()) {
            delay(600L)
            syncLibrary(silentIfEmpty = true, force = false)
          }
        }
      } else if (s.autoSyncOnStart && needsAutoSync) {
        delay(600L)
        syncLibrary(silentIfEmpty = true, force = false)
      }
    }
  }

  private fun persistNavigationState() {
    val state = _uiState.value
    viewModelScope.launch {
      settingsStore.saveNavigationState(
        activeTab = state.activeTab,
        playlistSubTab = state.playlistSubTab,
        activePlayerTab = state.activePlayerTab,
        isLibraryPaneHidden = state.isLibraryPaneHidden
      )
    }
  }

  private fun persistPlaybackSnapshot() {
    val pb = playbackState.value
    viewModelScope.launch {
      settingsStore.saveVolume(pb.volume)
      settingsStore.savePlaybackMode(pb.shuffleEnabled, pb.repeatMode)
      pb.currentTrackId?.takeIf { it.isNotBlank() }?.let { id ->
        settingsStore.saveLastPlaybackPosition(id, pb.currentPositionMs)
      }
    }
  }

  private fun refreshBackgroundMonitoringState() {
    val appCtx = getApplication<Application>()
    val hasPerm = LocalLibraryRepository.hasAudioReadPermission(appCtx)
    val watchMediaStore = latestAutoScanEnabled && hasPerm
    val activeTreeUris = latestLinkedFolders.filter { it.hasPermission }.map { it.treeUri }.toSet()
    mediaObserverMonitor.updateConfig(
      watchMediaStore = watchMediaStore,
      linkedTreeUris = activeTreeUris,
      isForeground = isAppInForeground
    )
  }

  fun setAppForeground(active: Boolean) {
    isAppInForeground = active
    LibrarySyncCoordinator.setForegroundActive(active)
    refreshBackgroundMonitoringState()
    if (active) {
      viewModelScope.launch {
        BackgroundMediaScannerScheduler.syncSchedule(
          context = getApplication(),
          knownAutoScanEnabled = latestAutoScanEnabled,
          knownHasLinkedFolders = latestLinkedFolders.isNotEmpty()
        )
      }
    } else {
      persistPlaybackSnapshot()
      persistNavigationState()
      flushPendingSettingsSaves()
    }
  }

  fun dismissSplash() {
    hasShownSplashThisProcess = true
    _uiState.update { it.copy(isSplashVisible = false) }
  }

  // Navigation & Tabs
  fun selectTab(tab: MainTab, forcedDir: Int? = null) {
    val entries = if (appSettings.value.appModeOnlineEnabled) {
      MainTab.entries
    } else {
      MainTab.entries.filterNot { it == MainTab.ONLINE }
    }
    val safeTab = if (tab !in entries) MainTab.SONGS else tab
    val oldIdx = entries.indexOf(_uiState.value.activeTab)
    val newIdx = entries.indexOf(safeTab)
    val dir = forcedDir ?: if (newIdx >= oldIdx) 1 else -1
    _uiState.update { it.copy(activeTab = safeTab, tabDirection = dir, subFilter = null) }
    persistNavigationState()
  }

  fun stepTab(delta: Int) {
    val entries = if (appSettings.value.appModeOnlineEnabled) {
      MainTab.entries
    } else {
      MainTab.entries.filterNot { it == MainTab.ONLINE }
    }
    val currIdx = entries.indexOf(_uiState.value.activeTab).coerceAtLeast(0)
    val nextIdx = (currIdx + delta).coerceIn(0, entries.lastIndex)
    if (nextIdx != currIdx) {
      selectTab(entries[nextIdx], forcedDir = delta)
    }
  }

  fun selectPlaylistSubTab(sub: PlaylistSubTab) {
    _uiState.update { it.copy(playlistSubTab = sub, subFilter = null) }
    persistNavigationState()
  }

  fun openSubFilter(type: String, value: String) {
    _uiState.update { it.copy(subFilter = SubFilter(type, value)) }
  }

  fun clearSubFilter() {
    _uiState.update { it.copy(subFilter = null) }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun updateSortOrder(order: SortOrder) {
    _uiState.update { it.copy(sortOrder = order) }
    viewModelScope.launch {
      settingsStore.saveSortOrder(order)
    }
  }

  fun toggleLibraryPaneHidden() {
    _uiState.update { it.copy(isLibraryPaneHidden = !it.isLibraryPaneHidden) }
    persistNavigationState()
  }

  // Player Drawer & Sheet Tabs
  fun openFullScreen(tab: PlayerSheetTab? = null) {
    _uiState.update {
      it.copy(
        isFullScreenOpen = true,
        activePlayerTab = tab ?: it.activePlayerTab
      )
    }
    if (tab != null) persistNavigationState()
  }

  fun closeFullScreen() {
    _uiState.update {
      it.copy(
        isFullScreenOpen = false,
        isNowPlayingLandscape = false
      )
    }
  }

  fun toggleNowPlayingOrientation() {
    _uiState.update {
      if (it.isFullScreenOpen) {
        it.copy(isNowPlayingLandscape = !it.isNowPlayingLandscape)
      } else {
        it.copy(isNowPlayingLandscape = false)
      }
    }
  }

  fun selectPlayerTab(tab: PlayerSheetTab) {
    _uiState.update { it.copy(activePlayerTab = tab) }
    persistNavigationState()
  }

  // Modals
  fun setShowThemeModal(show: Boolean) {
    setShowSettingsModal(show)
  }
  fun setShowSettingsModal(show: Boolean, categoryIdx: Int? = null) {
    if (!show) flushPendingSettingsSaves()
    _uiState.update {
      it.copy(
        showSettingsModal = show,
        settingsCategoryIndex = categoryIdx ?: it.settingsCategoryIndex
      )
    }
  }
  fun setSettingsCategory(idx: Int) { _uiState.update { it.copy(settingsCategoryIndex = idx) } }
  fun setShowPolicyModal(show: Boolean, doc: PolicyDocument? = null) {
    _uiState.update {
      it.copy(
        showPolicyModal = show,
        activePolicyDoc = if (show) doc else null
      )
    }
  }
  fun selectPolicyDocument(doc: PolicyDocument?) {
    _uiState.update { it.copy(activePolicyDoc = doc) }
  }
  fun setShowDonationModal(show: Boolean) { _uiState.update { it.copy(showDonationModal = show) } }
  fun setShowSyncModal(show: Boolean) {
    setShowSettingsModal(show)
  }
  fun setShowSleepTimerModal(show: Boolean) { _uiState.update { it.copy(showSleepTimerModal = show) } }
  fun onOnlineTabVisible() {
    youtubeController.onModalOpened()
  }

  fun refreshOnlineTab() {
    youtubeController.refreshActiveView()
  }

  val youtubeState: StateFlow<YouTubeHubUiState>
    get() = youtubeController.uiState

  val youtubeDownloads: StateFlow<Map<String, YouTubeDownloadTask>>
    get() = youtubeDownloadManager.tasks

  fun selectYouTubeMood(category: YouTubeMoodCategory, forceRefresh: Boolean = false) {
    youtubeController.selectMood(category, forceRefresh)
  }

  fun updateYouTubeQuery(query: String) {
    youtubeController.updateQuery(query)
  }

  fun submitYouTubeQueryOrUrl(rawInput: String? = null) {
    if (rawInput != null) youtubeController.submitQueryOrUrl(rawInput)
    else youtubeController.submitQueryOrUrl()
  }

  fun setYouTubeSearchFilter(filter: YouTubeSearchFilter) {
    youtubeController.setFilter(filter)
  }

  fun openYouTubePlaylist(playlistId: String) {
    youtubeController.openPlaylist(playlistId)
  }

  fun closeYouTubePlaylist() {
    youtubeController.closePlaylist()
  }

  fun setYouTubeDownloadsTab(show: Boolean) {
    youtubeController.setShowDownloadsTab(show)
  }

  fun playYouTubeTrack(item: YouTubeTrackItem, contextItems: List<YouTubeTrackItem>) {
    youtubeController.playTrack(item, contextItems, appSettings.value.ytRadioAutoQueue)
  }

  fun playYouTubeNext(item: YouTubeTrackItem) {
    youtubeController.playNext(item)
  }

  fun addYouTubeToQueue(item: YouTubeTrackItem) {
    youtubeController.addToQueue(item)
  }

  fun startYouTubeRadio(item: YouTubeTrackItem) {
    youtubeController.startRadio(item)
  }

  fun playYouTubePlaylist(detail: YouTubePlaylistDetail) {
    youtubeController.playPlaylist(detail)
  }

  fun queueYouTubePlaylist(detail: YouTubePlaylistDetail) {
    youtubeController.queuePlaylist(detail)
  }

  fun downloadYouTubeTrack(item: YouTubeTrackItem) {
    youtubeController.downloadTrack(
      item = item,
      quality = appSettings.value.downloadQuality,
      requireWifi = appSettings.value.downloadOverWifiOnly
    )
  }

  fun downloadYouTubePlaylist(detail: YouTubePlaylistDetail) {
    youtubeController.downloadPlaylist(
      detail = detail,
      quality = appSettings.value.downloadQuality,
      requireWifi = appSettings.value.downloadOverWifiOnly
    )
  }

  fun clearFinishedYouTubeDownloads() {
    youtubeController.clearFinishedDownloads()
  }

  fun removeYouTubeRecentlyPlayed(videoId: String) {
    youtubeController.removeRecentlyPlayed(videoId)
  }

  fun clearYouTubeRecentlyPlayed() {
    youtubeController.clearRecentlyPlayed()
  }

  fun setYouTubeSessionCookie(cookie: String) {
    InnerTubeClient.setSessionCookie(cookie)
    _isYouTubeSignedIn.value = InnerTubeClient.isSignedIn()
    if (_isYouTubeSignedIn.value) {
      showToast("YouTube signed in • retrying stream")
      youtubeController.onSignInCompleted()
    }
  }

  fun dismissYouTubeBotCheckPrompt() {
    youtubeController.dismissBotCheckPrompt()
  }

  fun signOutYouTube() {
    InnerTubeClient.signOut(getApplication())
    _isYouTubeSignedIn.value = false
    showToast("Signed out of YouTube")
  }

  fun setYouTubeAudioQuality(quality: YouTubeAudioQuality) {
    updateSettings { it.copy(ytAudioQuality = quality, ytWifiAudioQuality = quality) }
  }

  fun setYouTubeRadioAutoQueue(enabled: Boolean) {
    updateSettings { it.copy(ytRadioAutoQueue = enabled) }
  }

  private var sleepTimerJob: Job? = null

  fun startSleepTimer(minutes: Int) {
    sleepTimerJob?.cancel()
    playerController.setSleepFadeMultiplier(1f)
    val totalSec = (minutes.coerceIn(1, 360)) * 60L
    _uiState.update {
      it.copy(
        showSleepTimerModal = false,
        sleepTimerRemainingSec = totalSec,
        sleepTimerEndOfTrack = false
      )
    }
    showToast("Sleep timer set for $minutes min")
    sleepTimerJob = viewModelScope.launch {
      var remaining = totalSec
      val fadeWindowSec = minOf(totalSec, 30L).coerceAtLeast(1L)
      while (remaining > 0 && isActive) {
        delay(1000L)
        remaining -= 1L
        val shouldFadeOut = appSettings.value.sleepTimerFadeOut
        if (shouldFadeOut && remaining in 1L..fadeWindowSec) {
          playerController.setSleepFadeMultiplier(remaining.toFloat() / fadeWindowSec.toFloat())
        } else if (!shouldFadeOut && remaining in 1L..5L) {
          playerController.setSleepFadeMultiplier(remaining / 5f)
        }
        _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
      }
      if (isActive) {
        playerController.pause()
        playerController.setSleepFadeMultiplier(1f)
        _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepTimerEndOfTrack = false) }
        showToast("Sleep timer paused playback")
      }
    }
  }

  fun startSleepTimerEndOfTrack() {
    sleepTimerJob?.cancel()
    playerController.setSleepFadeMultiplier(1f)
    val anchorTrackId = playbackState.value.currentTrackId
    if (anchorTrackId == null) {
      showToast("Play a track first to stop at end of song")
      return
    }
    _uiState.update {
      it.copy(
        showSleepTimerModal = false,
        sleepTimerRemainingSec = null,
        sleepTimerEndOfTrack = true
      )
    }
    showToast("Playback will stop after this song")
    sleepTimerJob = viewModelScope.launch {
      playbackState.collect { pb ->
        if (pb.currentTrackId != null && pb.currentTrackId != anchorTrackId) {
          playerController.pause()
          playerController.setSleepFadeMultiplier(1f)
          _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepTimerEndOfTrack = false) }
          showToast("Stopped at end of track")
          sleepTimerJob?.cancel()
        } else if (pb.durationMs > 2000L && pb.currentTrackId == anchorTrackId &&
          pb.isPlaying && (pb.durationMs - pb.currentPositionMs) <= 350L
        ) {
          delay(400L)
          playerController.pause()
          playerController.setSleepFadeMultiplier(1f)
          _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepTimerEndOfTrack = false) }
          showToast("Stopped at end of track")
          sleepTimerJob?.cancel()
        }
      }
    }
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    playerController.setSleepFadeMultiplier(1f)
    _uiState.update {
      it.copy(
        showSleepTimerModal = false,
        sleepTimerRemainingSec = null,
        sleepTimerEndOfTrack = false
      )
    }
    showToast("Sleep timer cancelled")
  }

  fun openEditTrackModal(track: Track?) { _uiState.update { it.copy(editingTrack = track) } }
  fun openCoverSearchModal(track: Track?) {
    coverSearchJob?.cancel()
    if (track == null) {
      _uiState.update { it.copy(coverSearchTrack = null) }
      return
    }
    val cleanArtist = track.artist.trim().takeUnless {
      it.isBlank() ||
        it.equals("Unknown Artist", ignoreCase = true) ||
        it.equals("YouTube Music", ignoreCase = true) ||
        it.equals("YouTube", ignoreCase = true)
    }.orEmpty()
    val defaultQuery = listOf(track.title.trim(), cleanArtist)
      .filter { it.isNotEmpty() }
      .joinToString(" ")
      .ifBlank { track.fileName.substringBeforeLast('.').trim() }
    _coverSearchState.value = CoverSearchUiState(
      query = defaultQuery,
      filter = YouTubeSearchFilter.SONGS,
      results = emptyList(),
      isSearching = defaultQuery.isNotBlank(),
      isSaving = false,
      errorMessage = null
    )
    _uiState.update { it.copy(coverSearchTrack = track) }
    if (defaultQuery.isNotBlank()) {
      executeCoverArtSearch(defaultQuery, YouTubeSearchFilter.SONGS)
    }
  }
  fun updateCoverSearchQuery(query: String) {
    _coverSearchState.update { it.copy(query = query) }
  }
  fun setCoverSearchFilter(filter: YouTubeSearchFilter) {
    _coverSearchState.update { it.copy(filter = filter) }
    val q = _coverSearchState.value.query.trim()
    if (q.isNotEmpty()) {
      executeCoverArtSearch(q, filter)
    }
  }
  fun executeCoverArtSearch(
    overrideQuery: String? = null,
    overrideFilter: YouTubeSearchFilter? = null
  ) {
    val activeQuery = (overrideQuery ?: _coverSearchState.value.query).trim()
    val activeFilter = overrideFilter ?: _coverSearchState.value.filter
    if (activeQuery.isBlank()) {
      _coverSearchState.update {
        it.copy(isSearching = false, errorMessage = "Enter a song or artist name to search")
      }
      return
    }
    coverSearchJob?.cancel()
    coverSearchJob = viewModelScope.launch {
      _coverSearchState.update {
        it.copy(
          query = activeQuery,
          filter = activeFilter,
          isSearching = true,
          errorMessage = null
        )
      }
      val primaryRes = InnerTubeClient.search(activeQuery, activeFilter)
      val tracksList = primaryRes.getOrNull()?.tracks.orEmpty()
      val finalRes = if (tracksList.isEmpty() && activeFilter != YouTubeSearchFilter.ALL) {
        InnerTubeClient.search(activeQuery, YouTubeSearchFilter.ALL)
      } else {
        primaryRes
      }
      finalRes
        .onSuccess { results ->
          val upgraded = results.tracks.map { item ->
            item.copy(thumbnailUrl = upgradeYouTubeArtworkUrl(item.thumbnailUrl, item.videoId))
          }
          _coverSearchState.update {
            it.copy(
              results = upgraded,
              isSearching = false,
              errorMessage = if (upgraded.isEmpty()) "No cover art found on YT Music for \"$activeQuery\"" else null
            )
          }
        }
        .onFailure { err ->
          _coverSearchState.update {
            it.copy(
              isSearching = false,
              errorMessage = err.message?.takeIf { m -> m.isNotBlank() } ?: "Could not reach YT Music Online"
            )
          }
        }
    }
  }
  fun saveCoverArtFromYouTube(track: Track, candidate: YouTubeTrackItem) {
    if (_coverSearchState.value.isSaving) return
    viewModelScope.launch {
      _coverSearchState.update { it.copy(isSaving = true, errorMessage = null) }
      val imageBytes = withContext(Dispatchers.IO) {
        downloadBestCoverImageBytes(candidate)
      }
      if (imageBytes == null) {
        _coverSearchState.update {
          it.copy(isSaving = false, errorMessage = "Failed to download cover image. Try another result.")
        }
        return@launch
      }
      val savedPath = repository.saveTrackCoverArtBytes(track, imageBytes)
      if (savedPath.isNullOrBlank()) {
        _coverSearchState.update {
          it.copy(isSaving = false, errorMessage = "Could not save cover image to storage.")
        }
        return@launch
      }
      LocalBitmapCache.evictSource(track.artworkPath)
      LocalBitmapCache.evictSource(savedPath)
      ArtworkAmbientColorCache.evict(track.artworkPath)
      ArtworkAmbientColorCache.evict(savedPath)
      youtubeController.updateStreamTrackArtwork(track.id, savedPath)
      playerController.updateTrackArtworkInQueue(track.id, savedPath)
      _coverSearchState.update { it.copy(isSaving = false) }
      _uiState.update { st ->
        st.copy(
          coverSearchTrack = null,
          editingTrack = st.editingTrack?.let { if (it.id == track.id) it.copy(artworkPath = savedPath) else it },
          songInfoTrack = st.songInfoTrack?.let { if (it.id == track.id) it.copy(artworkPath = savedPath) else it }
        )
      }
      showToast("Cover art saved to \"${track.title}\"")
    }
  }
  private fun downloadBestCoverImageBytes(candidate: YouTubeTrackItem): ByteArray? {
    val urls = buildYouTubeArtworkCandidateUrls(candidate.thumbnailUrl, candidate.videoId)
    for (url in urls) {
      var conn: HttpURLConnection? = null
      try {
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 8_000
          readTimeout = 10_000
          instanceFollowRedirects = true
          setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
        }
        if (conn.responseCode in 200..299) {
          val bytes = conn.inputStream.use { it.readBytes() }
          if (bytes.size > 1024) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) {
              return bytes
            }
          }
        }
      } catch (_: Throwable) {
        // Try next candidate URL
      } finally {
        conn?.disconnect()
      }
    }
    return null
  }
  fun openLyricsEditor(track: Track?) { _uiState.update { it.copy(lyricsEditorTrack = track) } }
  fun openPlaylistPicker(track: Track?) { _uiState.update { it.copy(playlistPickerTrack = track) } }
  fun openSongInfoModal(track: Track?) { _uiState.update { it.copy(songInfoTrack = track) } }
  fun openLyricsOffsetModal(track: Track?) { _uiState.update { it.copy(lyricsOffsetTrack = track) } }
  fun openConfirmRemoveLibraryModal(track: Track?) { _uiState.update { it.copy(confirmRemoveLibraryTrack = track) } }
  fun openConfirmDeleteMobileModal(track: Track?) { _uiState.update { it.copy(confirmDeleteMobileTrack = track) } }
  fun setShowLyricsProviderModal(show: Boolean) { _uiState.update { it.copy(showLyricsProviderModal = show) } }

  fun openAlbumForTrack(track: Track) {
    val albumName = track.album.ifBlank { "Unknown Album" }
    DiagnosticLogBuffer.log("Navigation", "Open album: $albumName")
    _uiState.update {
      it.copy(
        isFullScreenOpen = false,
        isNowPlayingLandscape = false,
        isLibraryPaneHidden = false,
        activeTab = MainTab.SONGS,
        searchQuery = "",
        subFilter = SubFilter("album", albumName)
      )
    }
    persistNavigationState()
  }

  fun openArtistForTrack(track: Track) {
    val artistName = track.artist.ifBlank { "Unknown Artist" }
    DiagnosticLogBuffer.log("Navigation", "Open artist: $artistName")
    _uiState.update {
      it.copy(
        isFullScreenOpen = false,
        isNowPlayingLandscape = false,
        isLibraryPaneHidden = false,
        activeTab = MainTab.ARTISTS,
        subFilter = SubFilter("artist", artistName)
      )
    }
    persistNavigationState()
  }

  fun setLyricsOffsetMs(track: Track, offsetMs: Long) {
    val clamped = LyricsOffsetMath.clampOffsetMs(offsetMs)
    DiagnosticLogBuffer.log("LyricsOffset", "${track.title}: ${LyricsOffsetMath.formatOffsetShort(clamped)}")
    viewModelScope.launch {
      settingsStore.saveTrackLyricsOffset(track.signature, clamped)
    }
  }

  fun shiftLyricsOffsetMs(track: Track, deltaMs: Long) {
    val current = lyricsOffsetsMs.value[track.signature] ?: 0L
    setLyricsOffsetMs(track, current + deltaMs)
  }

  fun buildDiagnosticLogReport(): String {
    val track = currentTrack.value
    val offsetMs = track?.let { lyricsOffsetsMs.value[it.signature] ?: 0L } ?: 0L
    val snapshot = DiagnosticLogFormatter.buildDefaultSnapshot(
      libraryTrackCount = tracks.value.size,
      playlistCount = playlists.value.size,
      favoriteCount = favorites.value.size,
      track = track,
      playbackState = playbackState.value,
      bitPerfectStatus = bitPerfectStatus.value,
      lyricsMeta = activeTrackLyricsMeta.value,
      lyricsOffsetMs = offsetMs,
      lyricsLineCount = activeTrackLyrics.value.size
    )
    return DiagnosticLogFormatter.buildReport(snapshot)
  }

  fun selectOrFetchLyricsProvider(provider: LyricsProvider) {
    val track = currentTrack.value ?: return
    DiagnosticLogBuffer.log("Lyrics", "Selected provider ${provider.displayName} for ${track.title}")
    onlineLyricsRepository.selectOrFetchProvider(track, provider)
  }

  fun refreshOnlineLyricsForCurrentTrack() {
    val track = currentTrack.value ?: return
    onlineLyricsRepository.ensureAutoLyrics(track, forceRefresh = true)
  }

  private fun hasBuiltInOrCustomLyrics(track: Track): Boolean {
    val baseKey = track.fileName.substringBeforeLast('.').lowercase()
    return !customLyrics.value[track.signature].isNullOrBlank() ||
      !cachedLrc.value[baseKey].isNullOrBlank() ||
      track.rawLyrics.isNotBlank() ||
      !midiSyncedLyrics.value[track.signature].isNullOrBlank()
  }

  fun showToast(msg: String) {
    _uiState.update { it.copy(toastMessage = msg) }
  }

  fun clearToast() {
    _uiState.update { it.copy(toastMessage = null) }
  }

  // Playback controls
  fun playTrack(track: Track, queue: List<Track> = tracks.value) {
    lyricsSearchPlaybackCoordinator.resetForExplicitTrackSwitch()
    playerController.playTrackById(track.id, queue.ifEmpty { listOf(track) }, autoPlay = true)
  }

  fun togglePlayPause() {
    val all = tracks.value
    val pb = playbackState.value
    if (all.isEmpty() && pb.currentTrackId == null && pb.queueTrackIds.isEmpty()) {
      showToast("Import local audio files or pick a YouTube song")
      return
    }
    if (pb.currentTrackId == null && all.isNotEmpty()) {
      playTrack(all.first(), all)
      return
    }
    lyricsSearchPlaybackCoordinator.onManualTogglePlay(
      trackSignature = currentTrack.value?.signature,
      currentlyPaused = !playerController.isPlaybackActiveOrPending()
    )
    playerController.togglePlayPause()
  }

  fun playNext() {
    val pb = playbackState.value
    if (tracks.value.isEmpty() && pb.currentTrackId == null && pb.queueTrackIds.isEmpty()) {
      showToast("No tracks in queue")
      return
    }
    lyricsSearchPlaybackCoordinator.resetForExplicitTrackSwitch()
    playerController.next()
  }

  private fun isBitPerfectVolumeLocked(): Boolean =
    bitPerfectStatus.value.isBitPerfectActive && playbackState.value.activeSource == PlaybackSource.AUDIO

  fun notifyBitPerfectVolumeLocked() {
    val now = System.currentTimeMillis()
    if (now - lastLockedVolumeNoticeAtMs > 2200L) {
      lastLockedVolumeNoticeAtMs = now
      showToast("Volume locked at 100% in Bit-Perfect mode — use DAC volume")
    }
  }

  fun setVolume(volume: Float) {
    if (isBitPerfectVolumeLocked()) {
      notifyBitPerfectVolumeLocked()
      return
    }
    val clamped = volume.coerceIn(0f, 1f)
    if (clamped > 0.02f) {
      lastNonZeroVolume = clamped
    }
    playerController.setVolume(clamped)
    volumeSaveJob?.cancel()
    volumeSaveJob = viewModelScope.launch {
      delay(150L)
      settingsStore.saveVolume(clamped)
    }
  }

  fun playPrev(forceSkip: Boolean = false) {
    val pb = playbackState.value
    if (tracks.value.isEmpty() && pb.currentTrackId == null && pb.queueTrackIds.isEmpty()) {
      showToast("No tracks in queue")
      return
    }
    lyricsSearchPlaybackCoordinator.resetForExplicitTrackSwitch()
    playerController.previous(forceSkip = forceSkip)
  }

  fun seekTo(ms: Long) = playerController.seekTo(ms)
  fun seekBy(deltaMs: Long) = playerController.seekBy(deltaMs)

  fun toggleShuffle() {
    playerController.toggleShuffle()
    val next = !playbackState.value.shuffleEnabled
    viewModelScope.launch {
      settingsStore.savePlaybackMode(next, playbackState.value.repeatMode)
    }
    showToast(if (next) "Shuffle On" else "Shuffle Off")
  }

  fun cycleRepeat() {
    val next = playbackState.value.repeatMode.next()
    playerController.cycleRepeat()
    viewModelScope.launch {
      settingsStore.savePlaybackMode(playbackState.value.shuffleEnabled, next)
    }
    showToast("Repeat: ${next.name}")
  }

  // Tap-to-Speak Voice Command & Assistant Integration
  fun onVoicePermissionResult(granted: Boolean) {
    voiceCoordinator.onPermissionResult(granted)
  }

  fun startOneShotVoiceCommand() {
    voiceCoordinator.startOneShotCommand()
  }

  fun cancelVoiceListening() {
    voiceCoordinator.cancelOneShotOrActive()
  }

  fun dismissVoiceBanner() {
    voiceCoordinator.clearBanner()
  }

  fun testTalkBackVoice() {
    talkBackSpeaker.refreshInstalledVoices()
    talkBackSpeaker.speakSamplePreview()
  }

  fun refreshTalkBackVoices() {
    talkBackSpeaker.refreshInstalledVoices()
  }

  private fun confirmVoice(
    message: String,
    isSuccess: Boolean,
    suppressTrackAnnounce: Boolean = false
  ) {
    if (suppressTrackAnnounce) {
      suppressTrackAnnounceUntilMs = System.currentTimeMillis() + 2500L
    }
    voiceCoordinator.showCommandConfirmation(message, isSuccess = isSuccess)
    val spoken = message.replace(" • ", " by ").replace("•", "by")
    talkBackSpeaker.speak(spoken)
  }

  fun handleAssistantMediaSearch(
    mediaFocus: String?,
    query: String?,
    title: String?,
    artist: String?,
    album: String?,
    playlist: String?
  ) {
    val cmd = VoiceCommandParser.parseMediaSearchIntent(
      mediaFocus = mediaFocus,
      query = query,
      title = title,
      artist = artist,
      album = album,
      playlist = playlist
    )
    if (_uiState.value.isInitialDataReady) {
      executeVoiceCommand(cmd, query.orEmpty())
    } else {
      pendingAssistantCommand = cmd
    }
  }

  private fun executeVoiceCommand(command: VoiceCommand, rawText: String) {
    val all = tracks.value
    val allPlaylists = playlists.value
    when (command) {
      VoiceCommand.ShuffleAll -> {
        if (all.isEmpty()) {
          confirmVoice("Import songs first to shuffle", isSuccess = false)
        } else {
          playerController.playShuffled(all, autoPlay = true)
          viewModelScope.launch {
            settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
          }
          confirmVoice("Shuffling all ${all.size} songs", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      VoiceCommand.PlayRandom -> {
        if (all.isEmpty()) {
          confirmVoice("Import songs first to play random tracks", isSuccess = false)
        } else {
          playerController.playShuffled(all, autoPlay = true)
          viewModelScope.launch {
            settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
          }
          confirmVoice("Playing random tracks (${all.size} songs)", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      VoiceCommand.ShuffleFavorites -> {
        val favSet = favorites.value
        val favTracks = all.filter { favSet.contains(it.signature) }
        if (favTracks.isEmpty()) {
          confirmVoice("Favorite some songs first", isSuccess = false)
        } else {
          playerController.playShuffled(favTracks, autoPlay = true)
          viewModelScope.launch {
            settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
          }
          confirmVoice("Shuffling ${favTracks.size} favorite songs", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      is VoiceCommand.ShuffleQuery -> {
        if (all.isEmpty()) {
          confirmVoice("Import songs first", isSuccess = false)
          return
        }
        when (val match = VoiceLibraryMatcher.findBestAny(command.query, all, allPlaylists)) {
          is VoiceLibraryMatch.TrackMatch -> {
            val rest = all.filter { it.id != match.track.id }.shuffled()
            playTrack(match.track, listOf(match.track) + rest)
            playerController.setShuffleEnabled(true)
            viewModelScope.launch {
              settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
            }
            confirmVoice("Playing '${match.track.title}' & shuffling", isSuccess = true, suppressTrackAnnounce = true)
          }
          is VoiceLibraryMatch.ArtistMatch -> {
            playerController.playShuffled(match.tracks, autoPlay = true)
            viewModelScope.launch {
              settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
            }
            confirmVoice("Shuffling ${match.artistName} (${match.tracks.size})", isSuccess = true, suppressTrackAnnounce = true)
          }
          is VoiceLibraryMatch.AlbumMatch -> {
            playerController.playShuffled(match.tracks, autoPlay = true)
            viewModelScope.launch {
              settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
            }
            confirmVoice("Shuffling album '${match.albumName}'", isSuccess = true, suppressTrackAnnounce = true)
          }
          is VoiceLibraryMatch.PlaylistMatch -> {
            playerController.playShuffled(match.tracks, autoPlay = true)
            viewModelScope.launch {
              settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
            }
            confirmVoice("Shuffling '${match.playlist.name}'", isSuccess = true, suppressTrackAnnounce = true)
          }
          null -> confirmVoice("Couldn't find '${command.query}' to shuffle", isSuccess = false)
        }
      }

      VoiceCommand.PlayFavorites -> {
        val favSet = favorites.value
        val favTracks = all.filter { favSet.contains(it.signature) }
        if (favTracks.isEmpty()) {
          confirmVoice("No favorite songs yet", isSuccess = false)
        } else {
          playTrack(favTracks.first(), favTracks)
          confirmVoice("Playing ${favTracks.size} favorite songs", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      is VoiceCommand.PlayTrack -> {
        val match = VoiceLibraryMatcher.findBestTrack(command.query, all)
        if (match != null) {
          playTrack(match.track, match.queue)
          confirmVoice("Playing '${match.track.title}' • ${match.track.artist}", isSuccess = true, suppressTrackAnnounce = true)
        } else {
          confirmVoice("Couldn't find song '${command.query}'", isSuccess = false)
        }
      }

      is VoiceCommand.PlayArtist -> {
        val match = VoiceLibraryMatcher.findBestArtist(command.query, all)
        if (match != null) {
          playTrack(match.tracks.first(), match.tracks)
          confirmVoice("Playing ${match.artistName} (${match.tracks.size} songs)", isSuccess = true, suppressTrackAnnounce = true)
        } else {
          confirmVoice("Couldn't find artist '${command.query}'", isSuccess = false)
        }
      }

      is VoiceCommand.PlayAlbum -> {
        val match = VoiceLibraryMatcher.findBestAlbum(command.query, all)
        if (match != null) {
          playTrack(match.tracks.first(), match.tracks)
          confirmVoice("Playing album '${match.albumName}'", isSuccess = true, suppressTrackAnnounce = true)
        } else {
          confirmVoice("Couldn't find album '${command.query}'", isSuccess = false)
        }
      }

      is VoiceCommand.PlayPlaylist -> {
        val match = VoiceLibraryMatcher.findBestPlaylist(command.query, allPlaylists, all)
        if (match != null) {
          playTrack(match.tracks.first(), match.tracks)
          confirmVoice("Playing playlist '${match.playlist.name}'", isSuccess = true, suppressTrackAnnounce = true)
        } else {
          confirmVoice("Couldn't find playlist '${command.query}'", isSuccess = false)
        }
      }

      is VoiceCommand.PlayAny -> {
        playBestMatchOrNotify(command.query, all, allPlaylists)
      }

      VoiceCommand.Pause -> {
        playerController.pause()
        confirmVoice("Paused playback", isSuccess = true)
      }

      VoiceCommand.Resume -> {
        if (all.isEmpty()) {
          confirmVoice("Import local audio files to begin", isSuccess = false)
        } else if (playbackState.value.currentTrackId == null) {
          playTrack(all.first(), all)
          confirmVoice("Playing '${all.first().title}'", isSuccess = true, suppressTrackAnnounce = true)
        } else {
          playerController.play()
          val title = currentTrack.value?.title
          confirmVoice(
            if (title != null) "Resumed '$title'" else "Resumed playback",
            isSuccess = true,
            suppressTrackAnnounce = true
          )
        }
      }

      VoiceCommand.Next -> {
        if (all.isEmpty()) {
          confirmVoice("No tracks in library", isSuccess = false)
        } else {
          playerController.next()
          confirmVoice("Skipped to next track", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      VoiceCommand.Previous -> {
        if (all.isEmpty()) {
          confirmVoice("No tracks in library", isSuccess = false)
        } else {
          playerController.previous()
          confirmVoice("Previous track", isSuccess = true, suppressTrackAnnounce = true)
        }
      }

      is VoiceCommand.SetShuffle -> {
        playerController.setShuffleEnabled(command.enabled)
        viewModelScope.launch {
          settingsStore.savePlaybackMode(command.enabled, playbackState.value.repeatMode)
        }
        confirmVoice(
          if (command.enabled) "Shuffle On" else "Shuffle Off",
          isSuccess = true
        )
      }

      is VoiceCommand.SetRepeat -> {
        playerController.setRepeatMode(command.mode)
        viewModelScope.launch {
          settingsStore.savePlaybackMode(playbackState.value.shuffleEnabled, command.mode)
        }
        val label = when (command.mode) {
          RepeatMode.OFF -> "Repeat Off"
          RepeatMode.ALL -> "Repeat All"
          RepeatMode.ONE -> "Repeat One"
        }
        confirmVoice(label, isSuccess = true)
      }

      VoiceCommand.FavoriteCurrent -> {
        val track = currentTrack.value
        if (track == null) {
          confirmVoice("No song is playing", isSuccess = false)
        } else {
          val wasFav = favorites.value.contains(track.signature)
          viewModelScope.launch {
            repository.toggleFavorite(track.signature, wasFav)
          }
          confirmVoice(
            if (wasFav) "Removed '${track.title}' from favorites" else "Favorited '${track.title}'",
            isSuccess = true
          )
        }
      }

      is VoiceCommand.AdjustVolume -> {
        if (isBitPerfectVolumeLocked()) {
          confirmVoice("Volume locked at 100% in Bit-Perfect mode", isSuccess = false)
        } else {
          val nextVol = (playbackState.value.volume + command.delta).coerceIn(0f, 1f)
          setVolume(nextVol)
          confirmVoice("Volume ${(nextVol * 100f).roundToInt()}%", isSuccess = true)
        }
      }

      is VoiceCommand.SetVolume -> {
        if (isBitPerfectVolumeLocked()) {
          confirmVoice("Volume locked at 100% in Bit-Perfect mode", isSuccess = false)
        } else {
          val clamped = command.level.coerceIn(0f, 1f)
          setVolume(clamped)
          confirmVoice("Volume ${(clamped * 100f).roundToInt()}%", isSuccess = true)
        }
      }

      VoiceCommand.Mute -> {
        if (isBitPerfectVolumeLocked()) {
          confirmVoice("Volume locked at 100% in Bit-Perfect mode", isSuccess = false)
        } else {
          playbackState.value.volume.takeIf { it > 0.02f }?.let { lastNonZeroVolume = it }
          setVolume(0f)
          confirmVoice("Volume muted", isSuccess = true)
        }
      }

      VoiceCommand.Unmute -> {
        if (isBitPerfectVolumeLocked()) {
          confirmVoice("Volume locked at 100% in Bit-Perfect mode", isSuccess = false)
        } else {
          val restored = lastNonZeroVolume.coerceIn(0.10f, 1f)
          setVolume(restored)
          confirmVoice("Volume ${(restored * 100f).roundToInt()}%", isSuccess = true)
        }
      }

      VoiceCommand.AnnounceVolume -> {
        val pct = (playbackState.value.volume * 100f).roundToInt()
        confirmVoice("Volume $pct%", isSuccess = true)
      }

      is VoiceCommand.Unknown -> {
        val fallback = VoiceLibraryMatcher.findBestAny(rawText, all, allPlaylists)
        if (fallback != null && fallback.score >= 0.72f) {
          applyAnyLibraryMatch(fallback)
        } else {
          val shown = rawText.ifBlank { command.raw }.ifBlank { "that command" }
          confirmVoice("Couldn't match '$shown'", isSuccess = false)
        }
      }
    }
  }

  private fun playBestMatchOrNotify(
    query: String,
    all: List<Track>,
    allPlaylists: List<Playlist>
  ) {
    val match = VoiceLibraryMatcher.findBestAny(query, all, allPlaylists)
    if (match != null) {
      applyAnyLibraryMatch(match)
    } else {
      confirmVoice("Couldn't find '$query' in your library", isSuccess = false)
    }
  }

  private fun applyAnyLibraryMatch(match: VoiceLibraryMatch) {
    when (match) {
      is VoiceLibraryMatch.TrackMatch -> {
        playTrack(match.track, match.queue)
        confirmVoice("Playing '${match.track.title}' • ${match.track.artist}", isSuccess = true, suppressTrackAnnounce = true)
      }
      is VoiceLibraryMatch.ArtistMatch -> {
        playTrack(match.tracks.first(), match.tracks)
        confirmVoice("Playing ${match.artistName} (${match.tracks.size} songs)", isSuccess = true, suppressTrackAnnounce = true)
      }
      is VoiceLibraryMatch.AlbumMatch -> {
        playTrack(match.tracks.first(), match.tracks)
        confirmVoice("Playing album '${match.albumName}'", isSuccess = true, suppressTrackAnnounce = true)
      }
      is VoiceLibraryMatch.PlaylistMatch -> {
        playTrack(match.tracks.first(), match.tracks)
        confirmVoice("Playing playlist '${match.playlist.name}'", isSuccess = true, suppressTrackAnnounce = true)
      }
    }
  }

  // Now Playing Shuffle & Queue Features
  fun shuffleAllTracks() {
    val all = tracks.value
    if (all.isEmpty()) {
      showToast("Import local audio files to shuffle")
      return
    }
    playerController.playShuffled(all, autoPlay = true)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
    }
    showToast("Shuffling all ${all.size} songs")
  }

  fun shuffleFavoriteTracks() {
    val favSet = favorites.value
    val favTracks = tracks.value.filter { favSet.contains(it.signature) }
    if (favTracks.isEmpty()) {
      showToast("Favorite some songs first to shuffle them")
      return
    }
    playerController.playShuffled(favTracks, autoPlay = true)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
    }
    showToast("Shuffling ${favTracks.size} favorite songs")
  }

  fun shuffleTracks(queue: List<Track>) {
    if (queue.isEmpty()) {
      showToast("No songs to shuffle")
      return
    }
    playerController.playShuffled(queue, autoPlay = true)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
    }
    showToast("Shuffling ${queue.size} song${if (queue.size == 1) "" else "s"}")
  }

  fun reshuffleUpNext() {
    val all = tracks.value
    if (all.isEmpty()) {
      showToast("No songs in library")
      return
    }
    playerController.reshuffleUpNext(all)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(true, playbackState.value.repeatMode)
    }
    showToast("Reshuffled upcoming queue")
  }

  fun skipToQueueTrack(track: Track) {
    lyricsSearchPlaybackCoordinator.resetForExplicitTrackSwitch()
    playerController.skipToQueueTrack(track.id)
  }

  fun playTrackNextInQueue(track: Track) {
    val combined = tracks.value + youtubeStreamTracksFlow.value.values
    playerController.playTrackNextInQueue(track.id, combined)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(false, playbackState.value.repeatMode)
    }
    showToast("Playing \"${track.title}\" next")
  }

  fun reorderUpNextQueue(orderedTracks: List<Track>) {
    if (orderedTracks.isEmpty()) return
    val combined = tracks.value + youtubeStreamTracksFlow.value.values
    playerController.reorderUpNextQueue(orderedTracks.map { it.id }, combined)
    viewModelScope.launch {
      settingsStore.savePlaybackMode(false, playbackState.value.repeatMode)
    }
  }

  fun removeTrackFromQueue(track: Track) {
    playerController.removeFromQueue(track.id)
    showToast("Removed \"${track.title}\" from queue")
  }

  fun addRandomTracksToQueue(count: Int = 5) {
    val all = tracks.value
    if (all.isEmpty()) {
      showToast("Import audio files first")
      return
    }
    val exclude = (playbackState.value.upNextTrackIds + listOfNotNull(playbackState.value.currentTrackId)).toSet()
    val pool = all.filter { it.id !in exclude }.ifEmpty { all }
    val picks = pool.shuffled().take(count)
    playerController.addTracksToQueue(picks)
    showToast("Added ${picks.size} random track${if (picks.size == 1) "" else "s"} to queue")
  }

  fun clearUpNextQueue() {
    playerController.clearUpNextQueue()
    showToast("Cleared upcoming queue")
  }

  fun saveQueueAsPlaylist() {
    val current = currentTrack.value
    val upcoming = upNextTracks.value
    val combined = listOfNotNull(current) + upcoming
    if (combined.isEmpty()) {
      showToast("Nothing in the shuffle queue yet")
      return
    }
    val sigs = combined.map { it.signature }.distinct()
    val existingNames = playlists.value.map { it.name }.toSet()
    var idx = 1
    var name = "Shuffle Mix"
    while (name in existingNames) {
      idx++
      name = "Shuffle Mix $idx"
    }
    viewModelScope.launch {
      repository.createPlaylist(name, sigs.firstOrNull())
      val created = repository.playlistsFlow.first().find { it.name == name }
      if (created != null) {
        sigs.drop(1).forEach { sig ->
          repository.addTrackToPlaylist(created, sig)
        }
      }
      showToast("Saved ${sigs.size} tracks to \"$name\"")
    }
  }

  // Library Actions
  fun importAudioUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isImporting = true, importDone = 0, importTotal = uris.size, importLabel = "Importing 0 / ${uris.size}") }
      val result = repository.importPickedAudioUris(uris) { done, total ->
        _uiState.update { it.copy(importDone = done, importTotal = total, importLabel = "Importing $done / $total") }
      }
      _uiState.update { it.copy(isImporting = false) }
      if (result.added > 0) {
        updateSyncStats(result.added, result.removed)
        showToast("Saved ${result.added} song${if (result.added == 1) "" else "s"} offline")
      } else {
        showToast("Import finished")
      }
    }
  }

  fun openExternalAudioUri(uri: Uri) {
    openedExternalUriThisLaunch = true
    hasShownSplashThisProcess = true
    _uiState.update {
      it.copy(
        isSplashVisible = false,
        showWelcomeSyncModal = false,
        showQuickTutorialModal = false
      )
    }
    viewModelScope.launch {
      val track = repository.resolveOrImportExternalAudioUri(uri)
      if (track == null) {
        showToast("Unable to open this audio file")
        return@launch
      }
      val library = tracks.value
      val queue = if (library.any { it.id == track.id }) library else listOf(track) + library
      playTrack(track, queue)
      openFullScreen(PlayerSheetTab.NOW_PLAYING)
      showToast("Playing ${track.title}")
    }
  }

  fun completeSyncOnboarding(enableMediaStore: Boolean) {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      saveAppSettingsImmediate(
        current.copy(
          hasCompletedSyncOnboarding = true,
          mediaStoreAutoScanEnabled = enableMediaStore
        )
      )
      _uiState.update { it.copy(showWelcomeSyncModal = false) }
    }
  }

  fun completeQuickTutorial() {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      if (!current.hasCompletedQuickTutorial) {
        saveAppSettingsImmediate(current.copy(hasCompletedQuickTutorial = true))
      }
      _uiState.update { it.copy(showQuickTutorialModal = false) }
    }
  }

  fun onAudioPermissionResult(granted: Boolean) {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      saveAppSettingsImmediate(
        current.copy(
          hasCompletedSyncOnboarding = true,
          mediaStoreAutoScanEnabled = granted
        )
      )
      _uiState.update {
        it.copy(
          showWelcomeSyncModal = false,
          showQuickTutorialModal = granted && !current.hasCompletedQuickTutorial,
          syncPermissionDenied = !granted
        )
      }
      if (granted) {
        syncLibrary(silentIfEmpty = false)
      } else {
        showToast("Audio permission denied — link a music folder instead")
      }
    }
  }

  fun setMediaStoreAutoScan(enabled: Boolean) {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      val hasPerm = LocalLibraryRepository.hasAudioReadPermission(getApplication())
      if (enabled && hasPerm) {
        saveAppSettingsImmediate(
          current.copy(
            hasCompletedSyncOnboarding = true,
            mediaStoreAutoScanEnabled = true,
            excludedFolderPaths = emptySet()
          )
        )
        _uiState.update { it.copy(syncPermissionDenied = false) }
        syncLibrary(silentIfEmpty = false)
      } else {
        saveAppSettingsImmediate(current.copy(mediaStoreAutoScanEnabled = false))
      }
    }
  }

  fun linkFolderAndSync(treeUri: Uri) {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      val pickedName = androidx.documentfile.provider.DocumentFile
        .fromTreeUri(getApplication(), treeUri)
        ?.name
        ?.trim()
        .orEmpty()
      val nextExcluded = if (pickedName.isNotEmpty()) {
        current.excludedFolderPaths.filterNot { path ->
          path.equals(pickedName, ignoreCase = true) ||
            path.startsWith("$pickedName/", ignoreCase = true)
        }.toSet()
      } else {
        current.excludedFolderPaths
      }
      if (!current.hasCompletedSyncOnboarding || nextExcluded != current.excludedFolderPaths) {
        saveAppSettingsImmediate(
          current.copy(
            hasCompletedSyncOnboarding = true,
            excludedFolderPaths = nextExcluded
          )
        )
      }
      _uiState.update {
        it.copy(
          showWelcomeSyncModal = false,
          syncPermissionDenied = false,
          isRefreshing = true,
          isImporting = true,
          importDone = 0,
          importTotal = 1,
          importLabel = "Scanning linked folder…"
        )
      }
      var lastProgressUiAt = 0L
      val res = repository.linkFolderAndSync(
        treeUri = treeUri,
        pruneMissing = current.pruneDeletedOnSync,
        filterNonMusicAudio = current.filterNonMusicAudio,
        skipNomediaFolders = current.skipNomediaFolders
      ) { done, total ->
        val nowMs = System.currentTimeMillis()
        if (done == total || nowMs - lastProgressUiAt >= 100L) {
          lastProgressUiAt = nowMs
          _uiState.update { it.copy(importDone = done, importTotal = total.coerceAtLeast(1), importLabel = "Syncing $done / $total") }
        }
      }
      _uiState.update { it.copy(isRefreshing = false, isImporting = false) }
      updateSyncStats(res.added, res.removed)
      showToast("Synced: +${res.added} added, ${res.updated} updated, -${res.removed} removed")
      scheduleBackgroundEnrichment(res.pendingEnrichmentIds, current.ignoreShortAudioSec)
    }
  }

  fun unlinkFolder(folderId: String) {
    viewModelScope.launch {
      repository.unlinkFolder(folderId)
      showToast("Unlinked folder")
    }
  }

  fun removeFolderAndContents(group: FolderGroupSummary) {
    viewModelScope.launch {
      val current = settingsStore.appSettingsFlow.first()
      val res = repository.removeFolderAndContents(group.pathKey)
      val nextExcluded = current.excludedFolderPaths + group.pathKey
      if (nextExcluded != current.excludedFolderPaths) {
        saveAppSettingsImmediate(current.copy(excludedFolderPaths = nextExcluded))
      }

      val removedIds = res.removedTrackIds.toSet()
      val activeId = playbackState.value.currentTrackId
      if (activeId != null && activeId in removedIds) {
        playerController.clearPlayback()
        settingsStore.saveLastPlaybackPosition("", 0L)
      }
      for (removedId in res.removedTrackIds) {
        if (removedId != activeId) {
          playerController.removeFromQueue(removedId)
        }
      }

      if (_uiState.value.subFilter?.let { it.type == "folder" && it.value == group.pathKey } == true) {
        _uiState.update { it.copy(subFilter = null) }
      }

      val count = res.removedTrackIds.size
      showToast("Removed \"${group.displayName}\" ($count song${if (count == 1) "" else "s"})")
    }
  }

  fun syncLibrary(silentIfEmpty: Boolean = false, force: Boolean = !silentIfEmpty) {
    viewModelScope.launch {
      LibrarySyncCoordinator.syncMutex.withLock {
        val s = settingsStore.appSettingsFlow.first()
        val now = System.currentTimeMillis()
        if (!force) {
          val latestSyncMs = maxOf(lastAutoSyncCheckAtMs, s.lastSyncAt)
          if (latestSyncMs > 0L && (now - latestSyncMs) < AUTO_SYNC_COOLDOWN_MS) {
            return@withLock
          }
        }

        val hasPerm = LocalLibraryRepository.hasAudioReadPermission(getApplication())
        val canScanMediaStore = s.mediaStoreAutoScanEnabled && hasPerm
        val hasFolders = repository.hasLinkedFolders()

        if (!canScanMediaStore && !hasFolders) {
          if (!silentIfEmpty) {
            if (s.mediaStoreAutoScanEnabled && !hasPerm) {
              _uiState.update { it.copy(syncPermissionDenied = true) }
              showToast("Grant audio access or link a folder to sync")
            } else {
              showToast("Enable device auto-scan or link a music folder")
            }
          }
          return@withLock
        }

        lastAutoSyncCheckAtMs = now
        _uiState.update {
          it.copy(
            isRefreshing = true,
            isImporting = !silentIfEmpty,
            importDone = 0,
            importTotal = 1,
            importLabel = if (canScanMediaStore) "Scanning device audio…" else "Syncing folders…"
          )
        }

        var mediaRes = SyncResult(0, 0, 0)
        if (canScanMediaStore) {
          var lastProgressUiAt = 0L
          mediaRes = repository.syncMediaStoreAudio(
            skipShortClipsUnder15s = s.ignoreShortAudioSec > 0,
            pruneMissing = s.pruneDeletedOnSync,
            excludedFolderPaths = s.excludedFolderPaths,
            ignoreShortAudioSec = s.ignoreShortAudioSec,
            filterNonMusicAudio = s.filterNonMusicAudio,
            skipNomediaFolders = s.skipNomediaFolders
          ) { done, total ->
            if (!silentIfEmpty) {
              val nowMs = System.currentTimeMillis()
              if (done == total || nowMs - lastProgressUiAt >= 100L) {
                lastProgressUiAt = nowMs
                _uiState.update {
                  it.copy(
                    isImporting = true,
                    importDone = done,
                    importTotal = total.coerceAtLeast(1),
                    importLabel = "Scanning device audio $done / $total"
                  )
                }
              }
            }
          }
        }

        var folderRes = SyncResult(0, 0, 0)
        if (hasFolders) {
          var lastFolderProgressUiAt = 0L
          folderRes = repository.syncAllLinkedFolders(
            pruneMissing = s.pruneDeletedOnSync,
            filterNonMusicAudio = s.filterNonMusicAudio,
            skipNomediaFolders = s.skipNomediaFolders
          ) { done, total ->
            if (!silentIfEmpty) {
              val nowMs = System.currentTimeMillis()
              if (done == total || nowMs - lastFolderProgressUiAt >= 100L) {
                lastFolderProgressUiAt = nowMs
                _uiState.update {
                  it.copy(
                    isImporting = true,
                    importDone = done,
                    importTotal = total.coerceAtLeast(1),
                    importLabel = "Syncing folders $done / $total"
                  )
                }
              }
            }
          }
        }

        val totalAdded = mediaRes.added + folderRes.added
        val totalUpdated = mediaRes.updated + folderRes.updated
        val totalRemoved = mediaRes.removed + folderRes.removed

        _uiState.update { it.copy(isRefreshing = false, isImporting = false) }
        val syncCompletedAt = System.currentTimeMillis()
        lastAutoSyncCheckAtMs = syncCompletedAt
        if (totalAdded > 0 || totalUpdated > 0 || totalRemoved > 0 || force) {
          val diff = "+$totalAdded / -$totalRemoved"
          settingsStore.saveSyncStats(syncCompletedAt, diff)
          _appSettings.update { it.copy(lastSyncAt = syncCompletedAt, lastSyncDiff = diff) }
        } else {
          val diff = s.lastSyncDiff.ifBlank { "+0 / -0" }
          settingsStore.saveSyncStats(syncCompletedAt, diff)
          _appSettings.update { it.copy(lastSyncAt = syncCompletedAt, lastSyncDiff = diff) }
        }

        if (!silentIfEmpty || totalAdded > 0) {
          showToast(
            when {
              totalAdded > 0 || totalUpdated > 0 || totalRemoved > 0 ->
                "Synced: +$totalAdded new, $totalUpdated updated, -$totalRemoved removed"
              else -> "All ${tracks.value.size} songs are in sync"
            }
          )
        }

        val pendingIds = mediaRes.pendingEnrichmentIds + folderRes.pendingEnrichmentIds
        scheduleBackgroundEnrichment(pendingIds, s.ignoreShortAudioSec)
      }
    }
  }

  private fun scheduleBackgroundEnrichment(
    trackIds: List<String>,
    ignoreShortAudioSec: Int
  ) {
    if (trackIds.isEmpty()) return
    val snapshot = synchronized(pendingEnrichmentLock) {
      pendingEnrichmentQueue.addAll(trackIds)
      pendingEnrichmentQueue.toList()
    }
    backgroundEnrichmentJob?.cancel()
    backgroundEnrichmentJob = viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        repository.enrichTracksInBackground(
          trackIds = snapshot,
          skipShortClipsUnder15s = ignoreShortAudioSec > 0,
          ignoreShortAudioSec = ignoreShortAudioSec
        )
      }
      synchronized(pendingEnrichmentLock) {
        pendingEnrichmentQueue.removeAll(snapshot.toSet())
      }
    }
  }

  fun syncLinkedFolders(silentIfEmpty: Boolean = false) {
    syncLibrary(silentIfEmpty = silentIfEmpty, force = !silentIfEmpty)
  }

  fun toggleFavorite(track: Track) {
    val isFav = favorites.value.contains(track.signature)
    viewModelScope.launch {
      repository.toggleFavorite(track.signature, isFav)
      showToast(if (isFav) "Removed from Favorite ❤️" else "Added to Favorite ❤️")
    }
  }

  fun createPlaylist(name: String, initialSignature: String? = null) {
    if (name.isBlank()) {
      showToast("Enter a playlist name first")
      return
    }
    viewModelScope.launch {
      repository.createPlaylist(name, initialSignature)
      showToast("Created \"${name.trim()}\"")
    }
  }

  fun addTrackToPlaylist(playlist: Playlist, track: Track) {
    viewModelScope.launch {
      repository.addTrackToPlaylist(playlist, track.signature)
      showToast("Added to \"${playlist.name}\"")
    }
  }

  fun removeTrackFromPlaylist(playlist: Playlist, track: Track) {
    viewModelScope.launch {
      repository.removeTrackFromPlaylist(playlist, track.signature)
      showToast("Removed from playlist")
    }
  }

  fun deletePlaylist(playlistId: String) {
    viewModelScope.launch {
      repository.deletePlaylist(playlistId)
      _uiState.update { it.copy(subFilter = null) }
      showToast("Playlist deleted")
    }
  }

  fun saveEditedTrack(
    track: Track,
    title: String,
    artist: String,
    album: String,
    lyrics: String,
    pendingMidi: AttachedMidi? = customMidiMap.value[track.signature]
  ) {
    viewModelScope.launch {
      repository.saveTrackMetadata(track, title, artist, album, lyrics)
      repository.applyMidiAttachment(track.signature, pendingMidi)
      _uiState.update { it.copy(editingTrack = null) }
      showToast("Saved track changes")
    }
  }

  fun getMidiForTrack(track: Track): AttachedMidi? = customMidiMap.value[track.signature]

  fun prepareMidiForTrack(uri: Uri, track: Track, onPrepared: (AttachedMidi) -> Unit) {
    viewModelScope.launch {
      val prepared = repository.prepareMidiAttachment(uri, track.signature)
      if (prepared != null) {
        val hasMidiLyrics = withContext(Dispatchers.IO) {
          MidiParser.extractSyncedLyricsAsLrc(File(prepared.filePath)).isNotBlank()
        }
        onPrepared(prepared)
        if (hasMidiLyrics) {
          showToast("Attached ${prepared.displayName} • Synced lyrics detected")
        } else {
          showToast("Attached ${prepared.displayName} (tap Save)")
        }
      } else {
        showToast("Invalid or unreadable .MID file")
      }
    }
  }

  fun discardDraftMidiFile(draftPath: String?, trackSignature: String? = null) {
    if (draftPath.isNullOrBlank()) return
    val savedPath = trackSignature?.let { customMidiMap.value[it]?.filePath }
    if (draftPath != savedPath) {
      viewModelScope.launch {
        repository.deleteOrphanedMidiFile(draftPath)
      }
    }
  }

  fun buildExportSuggestion(draft: TrackExportDraft): ExportSuggestion =
    AudioExportPackager.buildSuggestion(draft)

  fun exportTrackCopy(draft: TrackExportDraft, destinationUri: Uri) {
    if (_uiState.value.isExportingCopy) return
    viewModelScope.launch {
      _uiState.update { it.copy(isExportingCopy = true) }
      val result = repository.exportTrackCopy(draft, destinationUri)
      _uiState.update { it.copy(isExportingCopy = false) }
      result
        .onSuccess { savedName ->
          showToast("Saved safe copy: $savedName")
        }
        .onFailure { err ->
          showToast(err.message?.takeIf { it.isNotBlank() } ?: "Could not export track copy")
        }
    }
  }

  fun switchPlaybackSource(target: PlaybackSource) {
    if (tracks.value.isEmpty() || playbackState.value.currentTrackId == null) {
      showToast("Play a track first")
      return
    }
    val switched = playerController.switchPlaybackSource(target)
    if (!switched && target == PlaybackSource.MIDI) {
      showToast("Attach a .MID file in Edit Track first")
    }
  }

  fun importSoundFont(uri: Uri) {
    viewModelScope.launch {
      showToast("Loading SoundFont...")
      val imported = repository.importSoundFontToInternalStorage(uri)
      if (imported == null) {
        showToast("Invalid .SF2 file (or exceeds 128 MB)")
        return@launch
      }
      val (path, displayName) = imported
      playerController.loadSoundFont(path) { loadedName ->
        if (loadedName != null) {
          viewModelScope.launch {
            val current = settingsStore.appSettingsFlow.first()
            saveAppSettingsImmediate(
              current.copy(
                customSoundFontPath = path,
                customSoundFontName = displayName
              )
            )
          }
          showToast("SoundFont loaded: $displayName")
        } else {
          viewModelScope.launch {
            repository.deleteCustomSoundFont()
          }
          showToast("Could not parse .SF2 SoundFont")
        }
      }
    }
  }

  fun resetSoundFont() {
    viewModelScope.launch {
      repository.deleteCustomSoundFont()
      playerController.loadSoundFont("")
      val current = settingsStore.appSettingsFlow.first()
      saveAppSettingsImmediate(
        current.copy(
          customSoundFontPath = "",
          customSoundFontName = ""
        )
      )
      showToast("Using Built-in GM Synth")
    }
  }

  fun importLyricsFont(uri: Uri) {
    viewModelScope.launch {
      val imported = repository.importLyricsFontToInternalStorage(uri)
      if (imported == null) {
        showToast("Invalid .TTF or .OTF font file (max 24 MB)")
        return@launch
      }
      val current = _appSettings.value
      val updatedFonts = current.lyrics.customFonts + imported
      saveAppSettingsImmediate(
        current.copy(
          lyrics = current.lyrics.copy(
            customFonts = updatedFonts,
            activeCustomFontId = imported.id
          )
        )
      )
      showToast("Font added: ${imported.name}")
    }
  }

  fun removeLyricsFont(fontId: String) {
    viewModelScope.launch {
      val current = _appSettings.value
      val target = current.lyrics.customFonts.firstOrNull { it.id == fontId } ?: return@launch
      evictCachedCustomFont(target.filePath)
      repository.deleteLyricsFontFile(target.filePath)
      val remaining = current.lyrics.customFonts.filterNot { it.id == fontId }
      val nextActiveCustomId = if (current.lyrics.activeCustomFontId == fontId) "" else current.lyrics.activeCustomFontId
      saveAppSettingsImmediate(
        current.copy(
          lyrics = current.lyrics.copy(
            customFonts = remaining,
            activeCustomFontId = nextActiveCustomId
          )
        )
      )
      showToast("Removed font: ${target.name}")
    }
  }

  fun deleteTrack(track: Track) {
    removeTrackFromLibrary(track)
  }

  fun removeTrackFromLibrary(track: Track) {
    viewModelScope.launch {
      detachTrackFromPlaybackAndLibrary(track)
      DiagnosticLogBuffer.log("Library", "Removed from library: ${track.title} (${track.id})")
      _uiState.update {
        it.copy(
          editingTrack = if (it.editingTrack?.id == track.id) null else it.editingTrack,
          coverSearchTrack = if (it.coverSearchTrack?.id == track.id) null else it.coverSearchTrack,
          confirmRemoveLibraryTrack = null,
          songInfoTrack = if (it.songInfoTrack?.id == track.id) null else it.songInfoTrack,
          lyricsOffsetTrack = if (it.lyricsOffsetTrack?.id == track.id) null else it.lyricsOffsetTrack
        )
      }
      showToast("Removed \"${track.title}\" from library")
    }
  }

  fun requestDeleteTrackFromDevice(
    track: Track,
    onNeedUserConfirmation: (IntentSender) -> Unit
  ) {
    viewModelScope.launch {
      when (val res = TrackStorageDeleter.deleteFromDevice(getApplication(), track)) {
        TrackStorageDeleteResult.Deleted -> {
          completeDeleteTrackFromDevice(track, deleted = true)
        }
        is TrackStorageDeleteResult.NeedsUserConfirmation -> {
          _uiState.update { it.copy(confirmDeleteMobileTrack = null) }
          onNeedUserConfirmation(res.intentSender)
        }
        TrackStorageDeleteResult.OnlineStreamNotLocal -> {
          _uiState.update { it.copy(confirmDeleteMobileTrack = null) }
          showToast("Online streams are not stored on your device")
        }
        is TrackStorageDeleteResult.Failed -> {
          _uiState.update { it.copy(confirmDeleteMobileTrack = null) }
          showToast(res.reason)
        }
      }
    }
  }

  fun completeDeleteTrackFromDevice(track: Track, deleted: Boolean) {
    viewModelScope.launch {
      if (!deleted) {
        DiagnosticLogBuffer.log("StorageDelete", "User cancelled file delete: ${track.title}")
        _uiState.update { it.copy(confirmDeleteMobileTrack = null) }
        showToast("Cancelled deleting \"${track.title}\"")
        return@launch
      }
      detachTrackFromPlaybackAndLibrary(track)
      DiagnosticLogBuffer.log("StorageDelete", "Deleted from device & library: ${track.title} (${track.uriString})")
      _uiState.update {
        it.copy(
          editingTrack = if (it.editingTrack?.id == track.id) null else it.editingTrack,
          coverSearchTrack = if (it.coverSearchTrack?.id == track.id) null else it.coverSearchTrack,
          confirmDeleteMobileTrack = null,
          confirmRemoveLibraryTrack = null,
          songInfoTrack = if (it.songInfoTrack?.id == track.id) null else it.songInfoTrack,
          lyricsOffsetTrack = if (it.lyricsOffsetTrack?.id == track.id) null else it.lyricsOffsetTrack
        )
      }
      showToast("Deleted \"${track.title}\" from device")
    }
  }

  private suspend fun detachTrackFromPlaybackAndLibrary(track: Track) {
    val pb = playbackState.value
    if (pb.currentTrackId == track.id) {
      val nextId = pb.upNextTrackIds.firstOrNull { it != track.id }
      if (nextId != null) {
        playerController.skipToQueueTrack(nextId)
        playerController.removeFromQueue(track.id)
      } else {
        playerController.clearPlayback()
        settingsStore.saveLastPlaybackPosition("", 0L)
      }
    } else {
      playerController.removeFromQueue(track.id)
    }
    youtubeStreamTracksFlow.update { it - track.id }
    settingsStore.removeTrackLyricsOffset(track.signature)
    repository.deleteTrack(track)
  }

  fun clearLibrary() {
    viewModelScope.launch {
      playerController.clearPlayback()
      settingsStore.saveLastPlaybackPosition("", 0L)
      val current = settingsStore.appSettingsFlow.first()
      if (current.excludedFolderPaths.isNotEmpty()) {
        saveAppSettingsImmediate(current.copy(excludedFolderPaths = emptySet()))
      }
      repository.clearLibrary()
      showToast("Library & offline storage cleared")
    }
  }

  fun saveCustomLyrics(track: Track, rawLyrics: String) {
    viewModelScope.launch {
      repository.saveCustomLyrics(track.signature, rawLyrics)
      _uiState.update { it.copy(lyricsEditorTrack = null, activePlayerTab = PlayerSheetTab.LYRICS) }
      persistNavigationState()
      showToast("Karaoke lyrics saved")
    }
  }

  fun importLrcUriForTrack(uri: Uri, targetTrack: Track?, onLoadedIntoEditor: ((String) -> Unit)? = null) {
    viewModelScope.launch {
      val txt = repository.readLrcFileFromUri(uri)
      if (txt.isBlank()) {
        showToast("Empty or unreadable .LRC file")
        return@launch
      }
      if (onLoadedIntoEditor != null) {
        onLoadedIntoEditor(txt)
        showToast("Loaded .LRC lyrics")
      } else if (targetTrack != null) {
        repository.saveCustomLyrics(targetTrack.signature, txt)
        _uiState.update { it.copy(lyricsEditorTrack = null, activePlayerTab = PlayerSheetTab.LYRICS) }
        persistNavigationState()
        showToast("Loaded .LRC lyrics")
      }
    }
  }

  fun removeTrackLyrics(track: Track) {
    viewModelScope.launch {
      repository.removeTrackLyrics(track)
      showToast("Removed .LRC / lyrics")
    }
  }

  // Theme & Visuals Updates
  fun applyThemePreset(preset: ThemePreset) {
    updateTheme {
      it.copy(
        name = preset.name,
        bgHex = preset.bgHex,
        cardHex = preset.cardHex,
        textHex = preset.textHex,
        accentHex = preset.accentHex,
        tealHex = preset.tealHex
      )
    }
  }

  fun updateTheme(transform: (ThemeConfig) -> ThemeConfig) {
    val next = _themeConfig.updateAndGet(transform)
    hasPendingThemeSave = true
    themeSaveJob?.cancel()
    themeSaveJob = viewModelScope.launch(Dispatchers.IO) {
      delay(220L)
      settingsStore.saveThemeConfig(_themeConfig.value)
      hasPendingThemeSave = false
    }
  }

  fun importWallpaperImage(uri: Uri) {
    viewModelScope.launch {
      val path = repository.copyImageToInternalStorage(uri, "custom_wallpaper.jpg")
      if (path != null) {
        repository.deleteCustomBgVideos()
        updateTheme { it.copy(customBgPath = path, customBgVideoPath = "", useCoverBg = false) }
        showToast("Custom wallpaper applied")
      }
    }
  }

  fun importBgVideo(uri: Uri) {
    viewModelScope.launch {
      val path = repository.copyVideoToInternalStorage(uri)
      if (path != null) {
        updateTheme { it.copy(customBgVideoPath = path, customBgPath = "", useCoverBg = false) }
        showToast("Video background (BGV) applied")
      } else {
        showToast("Could not load selected video")
      }
    }
  }

  fun removeBgVideo() {
    viewModelScope.launch {
      repository.deleteCustomBgVideos()
      updateTheme { it.copy(customBgVideoPath = "") }
      showToast("Video background removed")
    }
  }

  fun importFallbackCoverImage(uri: Uri) {
    viewModelScope.launch {
      val path = repository.copyImageToInternalStorage(uri, "fallback_cover.jpg")
      if (path != null) {
        updateTheme { it.copy(customFallbackCoverPath = path) }
        showToast("Custom default cover applied")
      }
    }
  }

  // App Settings Updates
  fun updateSettings(transform: (AppSettings) -> AppSettings) {
    val next = _appSettings.updateAndGet(transform)
    hasPendingSettingsSave = true
    settingsSaveJob?.cancel()
    settingsSaveJob = viewModelScope.launch(Dispatchers.IO) {
      delay(220L)
      settingsStore.saveAppSettings(_appSettings.value)
      hasPendingSettingsSave = false
    }
  }

  private suspend fun saveAppSettingsImmediate(updated: AppSettings) {
    settingsSaveJob?.cancel()
    hasPendingSettingsSave = false
    _appSettings.value = updated
    settingsStore.saveAppSettings(updated)
  }

  private fun flushPendingSettingsSaves() {
    if (hasPendingThemeSave) {
      themeSaveJob?.cancel()
      val snapshot = _themeConfig.value
      hasPendingThemeSave = false
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        settingsStore.saveThemeConfig(snapshot)
      }
    }
    if (hasPendingSettingsSave) {
      settingsSaveJob?.cancel()
      val snapshot = _appSettings.value
      hasPendingSettingsSave = false
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        settingsStore.saveAppSettings(snapshot)
      }
    }
  }

  private fun updateSyncStats(added: Int, removed: Int) {
    updateSettings {
      it.copy(
        lastSyncAt = System.currentTimeMillis(),
        lastSyncDiff = "+$added / -$removed"
      )
    }
  }

  // Expanded Settings, Equalizer Studio, Storage, Replay & Backup Actions
  fun setShowQuickTutorialModal(show: Boolean) {
    _uiState.update { it.copy(showQuickTutorialModal = show) }
  }

  fun setShowEqStudioModal(show: Boolean) {
    _uiState.update { it.copy(showEqStudioModal = show) }
  }

  fun setShowReplayStatsModal(show: Boolean) {
    _uiState.update { it.copy(showReplayStatsModal = show) }
  }

  fun setShowDiagnosticsModal(show: Boolean) {
    _uiState.update { it.copy(showDiagnosticsModal = show) }
  }

  fun setShowLanguagePickerModal(show: Boolean) {
    _uiState.update { it.copy(showLanguagePickerModal = show) }
  }

  fun setShowCachedSongsModal(show: Boolean) {
    if (show) refreshStorageStats()
    _uiState.update { it.copy(showCachedSongsModal = show) }
  }

  fun openQualityPicker(mode: String?) {
    _uiState.update { it.copy(qualityPickerMode = mode) }
  }

  fun applyEqPreset(presetName: String, bandsMb: List<Int>) {
    val cleanBands = bandsMb.map { it.coerceIn(-1500, 1500) }
    val bassDb = if (cleanBands.isNotEmpty()) (cleanBands.take(3).average().toFloat() / 100f).coerceIn(-12f, 12f) else 0f
    val midStart = (cleanBands.size / 3).coerceAtLeast(0)
    val midEnd = ((cleanBands.size * 2) / 3).coerceAtLeast(midStart + 1).coerceAtMost(cleanBands.size)
    val midDb = if (cleanBands.size > midStart) {
      (cleanBands.subList(midStart, midEnd).average().toFloat() / 100f).coerceIn(-12f, 12f)
    } else 0f
    val trebleDb = if (cleanBands.size >= 3) {
      (cleanBands.takeLast(3).average().toFloat() / 100f).coerceIn(-12f, 12f)
    } else 0f

    updateSettings {
      it.copy(
        eq = it.eq.copy(
          eqPresetName = presetName,
          bandLevelsMb = cleanBands,
          bassDb = bassDb,
          midDb = midDb,
          trebleDb = trebleDb
        )
      )
    }
  }

  fun updateEqBand(index: Int, valueMb: Int) {
    val bandCount = eqBandMetadata.value.size.coerceAtLeast(5)
    val clamped = valueMb.coerceIn(-1500, 1500)
    updateSettings { s ->
      val base = s.eq.bandLevelsMb
      val nextBands = MutableList(bandCount) { i ->
        base.getOrNull(i) ?: 0
      }
      if (index in nextBands.indices) {
        nextBands[index] = clamped
      }
      val bassDb = (nextBands.take(3).average().toFloat() / 100f).coerceIn(-12f, 12f)
      val midStart = (nextBands.size / 3).coerceAtLeast(0)
      val midEnd = ((nextBands.size * 2) / 3).coerceAtLeast(midStart + 1).coerceAtMost(nextBands.size)
      val midDb = (nextBands.subList(midStart, midEnd).average().toFloat() / 100f).coerceIn(-12f, 12f)
      val trebleDb = (nextBands.takeLast(3).average().toFloat() / 100f).coerceIn(-12f, 12f)
      s.copy(
        eq = s.eq.copy(
          eqPresetName = "Custom",
          bandLevelsMb = nextBands,
          bassDb = bassDb,
          midDb = midDb,
          trebleDb = trebleDb
        )
      )
    }
  }

  fun updateStereoBalance(balance: Float) {
    val clamped = balance.coerceIn(-1f, 1f)
    updateSettings {
      it.copy(eq = it.eq.copy(stereoBalance = clamped))
    }
  }

  fun refreshStorageStats() {
    viewModelScope.launch(Dispatchers.IO) {
      val appCtx = getApplication<Application>()
      val songBytes = runCatching { YouTubeStreamCache.computeSongCacheUsageBytes(appCtx) }.getOrDefault(0L)
      val imgBytes = runCatching { YouTubeStreamCache.computeImageCacheUsageBytes(appCtx) }.getOrDefault(0L)
      val cachedList = runCatching { YouTubeStreamCache.listCachedSongs(appCtx) }.getOrDefault(emptyList())
      _storageStats.value = StorageStatsUiState(
        songCacheBytes = songBytes,
        imageCacheBytes = imgBytes,
        cachedSongs = cachedList
      )
    }
  }

  fun clearSongCache() {
    viewModelScope.launch(Dispatchers.IO) {
      YouTubeStreamCache.clearSongCache(getApplication())
      refreshStorageStats()
      withContext(Dispatchers.Main) {
        showToast("Song cache cleared")
      }
    }
  }

  fun evictCachedSong(cacheKey: String) {
    viewModelScope.launch(Dispatchers.IO) {
      YouTubeStreamCache.evictByCacheKey(getApplication(), cacheKey)
      refreshStorageStats()
      withContext(Dispatchers.Main) {
        showToast("Removed cached song")
      }
    }
  }

  fun clearImageCache() {
    viewModelScope.launch(Dispatchers.IO) {
      YouTubeStreamCache.clearImageCache(getApplication())
      refreshStorageStats()
      withContext(Dispatchers.Main) {
        showToast("Image cache cleared")
      }
    }
  }

  fun resetListeningStats() {
    viewModelScope.launch {
      replayStatsStore.reset()
      showToast("Listening stats reset")
    }
  }

  fun exportBackupToUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val bundle = AppBackupBundle(
          settings = settingsStore.appSettingsFlow.first(),
          themeConfig = settingsStore.themeConfigFlow.first(),
          playlists = playlists.value,
          favorites = favorites.value,
          lyricsOffsetsMs = lyricsOffsetsMs.value,
          replayStats = replayStatsStore.exportSnapshot()
        )
        val json = AppBackupManager.encodeBackupJson(bundle)
        val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
          ?: error("Unable to open backup destination")
        stream.bufferedWriter().use { it.write(json) }
      }
      withContext(Dispatchers.Main) {
        result.onSuccess {
          showToast("Backup exported")
        }.onFailure { err ->
          showToast(err.message?.takeIf { it.isNotBlank() } ?: "Backup export failed")
        }
      }
    }
  }

  fun importBackupFromUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val raw = getApplication<Application>().contentResolver.openInputStream(uri)
          ?.bufferedReader()?.use { it.readText() }
          ?: error("Unable to read backup file")
        val bundle = AppBackupManager.decodeBackupJson(raw).getOrThrow()
        settingsStore.saveThemeConfig(bundle.themeConfig)
        saveAppSettingsImmediate(bundle.settings)
        repository.replacePlaylistsAndFavorites(bundle.playlists, bundle.favorites)
        settingsStore.replaceAllLyricsOffsets(bundle.lyricsOffsetsMs)
        replayStatsStore.replaceAll(bundle.replayStats)
        bundle
      }
      withContext(Dispatchers.Main) {
        result.onSuccess { bundle ->
          _themeConfig.value = bundle.themeConfig
          showToast("Backup restored (${bundle.playlists.size} playlists)")
        }.onFailure { err ->
          showToast(err.message?.takeIf { it.isNotBlank() } ?: "Invalid backup file")
        }
      }
    }
  }

  fun downloadLikedYouTubeTracks() {
    val favSigs = favorites.value
    if (favSigs.isEmpty()) {
      showToast("No liked songs yet")
      return
    }
    val ytLiked = (tracks.value + youtubeStreamTracksFlow.value.values)
      .filter { it.signature in favSigs && it.isYouTubeStream }
      .distinctBy { it.youTubeVideoId ?: it.id }
    if (ytLiked.isEmpty()) {
      showToast("No liked online tracks available to download")
      return
    }
    val s = appSettings.value
    if (s.downloadOverWifiOnly && !networkMonitor.isWifiConnected()) {
      showToast("Connect to Wi-Fi or turn off Wi-Fi-only downloads")
      return
    }
    var enqueued = 0
    ytLiked.forEach { track ->
      val vid = track.youTubeVideoId ?: return@forEach
      val item = YouTubeTrackItem(
        videoId = vid,
        title = track.title,
        artist = track.artist,
        album = track.album,
        durationMs = track.durationMs,
        durationText = "",
        thumbnailUrl = track.artworkPath.orEmpty()
      )
      if (youtubeDownloadManager.enqueueDownload(item, s.downloadQuality, s.downloadOverWifiOnly)) {
        enqueued++
      }
    }
    showToast("Queued $enqueued liked track${if (enqueued == 1) "" else "s"} for download")
  }

  fun getDownloadsDirectoryLabel(): String = youtubeDownloadManager.getDownloadFolderDisplayPath()

  private fun handleContinueToNextAlbum(endedTrack: Track?): Boolean {
    val all = tracks.value
    if (all.isEmpty()) return false
    val grouped = all
      .filter { it.album.isNotBlank() }
      .groupBy { it.album.trim() }
      .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    if (grouped.size <= 1) return false
    val albumNames = grouped.keys.toList()
    val currentAlbum = endedTrack?.album?.trim().orEmpty()
    val curIdx = albumNames.indexOfFirst { it.equals(currentAlbum, ignoreCase = true) }
    val nextAlbumName = albumNames.getOrNull(if (curIdx >= 0 && curIdx + 1 < albumNames.size) curIdx + 1 else 0)
      ?: return false
    val nextTracks = grouped[nextAlbumName].orEmpty()
    if (nextTracks.isEmpty()) return false
    playTrack(nextTracks.first(), nextTracks)
    return true
  }

  fun getRawLyricsForTrack(track: Track): String {
    val baseKey = track.fileName.substringBeforeLast('.').lowercase()
    return customLyrics.value[track.signature]
      ?: cachedLrc.value[baseKey]
      ?: track.rawLyrics.takeIf { it.isNotBlank() }
      ?: midiSyncedLyrics.value[track.signature]
      ?: onlineLyricsRepository.getStateSnapshot(track.signature)?.activeLyrics?.rawLrc
      ?: ""
  }

  override fun onCleared() {
    backgroundEnrichmentJob?.cancel()
    flushPendingSettingsSaves()
    networkMonitor.unregister()
    voiceCoordinator.release()
    mediaObserverMonitor.stop()
    sleepTimerJob?.cancel()
    talkBackSpeaker.release()
    systemTalkBackMonitor.release()
    playerController.release()
    super.onCleared()
  }
}

private val vmGroupDateFormat = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
}

private fun computeDateTrackGroups(tracks: List<Track>): List<DateTrackGroup> {
  if (tracks.isEmpty()) return emptyList()
  val todayCal = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }
  val todayStartMs = todayCal.timeInMillis
  val tomorrowStartMs = Calendar.getInstance().apply {
    timeInMillis = todayStartMs
    add(Calendar.DAY_OF_YEAR, 1)
  }.timeInMillis
  val yesterdayStartMs = Calendar.getInstance().apply {
    timeInMillis = todayStartMs
    add(Calendar.DAY_OF_YEAR, -1)
  }.timeInMillis
  val fmt = vmGroupDateFormat.get()!!

  val map = linkedMapOf<String, MutableList<Track>>()
  for (t in tracks) {
    val addedAt = t.addedAt
    val key = when {
      addedAt in todayStartMs until tomorrowStartMs -> "Today"
      addedAt in yesterdayStartMs until todayStartMs -> "Yesterday"
      else -> fmt.format(Date(addedAt))
    }
    map.getOrPut(key) { mutableListOf() }.add(t)
  }
  return map.entries.map { DateTrackGroup(it.key, it.value) }
}

private inline fun computeMediaGroups(
  tracks: List<Track>,
  keySelector: (Track) -> String
): List<MediaGroupSummary> {
  if (tracks.isEmpty()) return emptyList()
  val counts = HashMap<String, Int>()
  val arts = HashMap<String, String?>()
  for (t in tracks) {
    val k = keySelector(t)
    counts[k] = (counts[k] ?: 0) + 1
    if (arts[k] == null && !t.artworkPath.isNullOrBlank()) {
      arts[k] = t.artworkPath
    }
  }
  return counts.keys
    .sortedBy { it.lowercase() }
    .map { name ->
      MediaGroupSummary(
        name = name,
        count = counts[name] ?: 0,
        artworkPath = arts[name]
      )
    }
}

internal fun resolveTrackFolderKey(
  track: Track,
  linkedFolderNamesById: Map<String, String>
): String {
  val explicit = track.folderPath.trim().trim('/')
  if (explicit.isNotEmpty()) return explicit
  val fid = track.folderId
  if (!fid.isNullOrBlank()) {
    if (fid == LocalLibraryRepository.MEDIASTORE_SOURCE_ID) return "Device Audio"
    return linkedFolderNamesById[fid]?.takeIf { it.isNotBlank() } ?: "Linked Folder"
  }
  return "Imported Audio"
}

internal fun computeFolderGroups(
  tracks: List<Track>,
  linkedFolders: List<LinkedFolder>
): List<FolderGroupSummary> {
  if (tracks.isEmpty()) return emptyList()
  val folderNamesById = linkedFolders.associate { it.id to it.name }
  val counts = HashMap<String, Int>()
  val arts = HashMap<String, String?>()
  for (t in tracks) {
    val key = resolveTrackFolderKey(t, folderNamesById)
    counts[key] = (counts[key] ?: 0) + 1
    if (arts[key] == null && !t.artworkPath.isNullOrBlank()) {
      arts[key] = t.artworkPath
    }
  }
  return counts.keys
    .map { key ->
      val displayName = key.substringAfterLast('/').ifBlank { key }
      val parentPath = if (key.contains('/')) key.substringBeforeLast('/') else ""
      FolderGroupSummary(
        pathKey = key,
        displayName = displayName,
        parentPath = parentPath,
        count = counts[key] ?: 0,
        artworkPath = arts[key]
      )
    }
    .sortedWith(compareBy<FolderGroupSummary> { it.displayName.lowercase() }.thenBy { it.pathKey.lowercase() })
}

