package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AutoScanNotice(
  val addedCount: Int,
  val updatedCount: Int,
  val triggerSource: String
)

object LibrarySyncCoordinator {
  val syncMutex = Mutex()

  private val _isForegroundActive = MutableStateFlow(false)
  val isForegroundActive: StateFlow<Boolean> = _isForegroundActive.asStateFlow()

  private val _autoScanNotices = MutableSharedFlow<AutoScanNotice>(extraBufferCapacity = 8)
  val autoScanNotices: SharedFlow<AutoScanNotice> = _autoScanNotices.asSharedFlow()

  fun setForegroundActive(active: Boolean) {
    _isForegroundActive.value = active
  }

  suspend fun runAutoMonitorScan(
    context: Context,
    triggerSource: String,
    emitForegroundNotice: Boolean = true
  ): SyncResult {
    val appContext = context.applicationContext
    var pendingEnrichmentIds: List<String> = emptyList()
    var skipShortClips = true
    var repositoryRef: LocalLibraryRepository? = null

    val result = syncMutex.withLock {
      val db = MusicDatabase.getInstance(appContext)
      val repository = LocalLibraryRepository(appContext, db.musicDao())
      val settingsStore = SettingsDataStore(appContext)
      val settings = settingsStore.appSettingsFlow.first()

      val hasAudioPerm = LocalLibraryRepository.hasAudioReadPermission(appContext)
      val canScanMusicFolder = settings.mediaStoreAutoScanEnabled && hasAudioPerm
      val hasLinkedFolders = repository.hasLinkedFolders()

      if (!canScanMusicFolder && !hasLinkedFolders) {
        return@withLock SyncResult(0, 0, 0)
      }

      val mediaRes = if (canScanMusicFolder) {
        repository.syncMediaStoreAudio(
          skipShortClipsUnder15s = settings.skipShortClipsUnder15s,
          pruneMissing = false,
          musicFolderOnly = true,
          excludedFolderPaths = settings.excludedFolderPaths
        )
      } else {
        SyncResult(0, 0, 0)
      }

      val folderRes = if (hasLinkedFolders) {
        repository.syncAllLinkedFolders(
          pruneMissing = settings.pruneDeletedOnSync
        )
      } else {
        SyncResult(0, 0, 0)
      }

      val totalAdded = mediaRes.added + folderRes.added
      val totalUpdated = mediaRes.updated + folderRes.updated
      val totalRemoved = mediaRes.removed + folderRes.removed

      val diffText = if (totalAdded > 0 || totalUpdated > 0 || totalRemoved > 0) {
        "+$totalAdded / -$totalRemoved"
      } else {
        settings.lastSyncDiff.ifBlank { "+0 / -0" }
      }
      settingsStore.saveSyncStats(
        lastSyncAt = System.currentTimeMillis(),
        lastSyncDiff = diffText
      )

      if (emitForegroundNotice && _isForegroundActive.value && totalAdded > 0) {
        _autoScanNotices.tryEmit(
          AutoScanNotice(
            addedCount = totalAdded,
            updatedCount = totalUpdated,
            triggerSource = triggerSource
          )
        )
      }

      pendingEnrichmentIds = mediaRes.pendingEnrichmentIds + folderRes.pendingEnrichmentIds
      skipShortClips = settings.skipShortClipsUnder15s
      repositoryRef = repository

      SyncResult(
        added = totalAdded,
        updated = totalUpdated,
        removed = totalRemoved,
        pendingEnrichmentIds = pendingEnrichmentIds
      )
    }

    if (pendingEnrichmentIds.isNotEmpty()) {
      runCatching {
        repositoryRef?.enrichTracksInBackground(
          trackIds = pendingEnrichmentIds,
          skipShortClipsUnder15s = skipShortClips
        )
      }
    }

    return result
  }
}
