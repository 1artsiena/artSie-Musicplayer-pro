package com.example.data.local

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaObserverMonitor(
  context: Context,
  private val scope: CoroutineScope,
  private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
  private val onScanCompleted: (SyncResult) -> Unit
) {
  companion object {
    const val DEFAULT_DEBOUNCE_MS = 1_500L
  }

  private val appContext = context.applicationContext
  private var observer: ContentObserver? = null
  private var debounceJob: Job? = null
  private var activeWatchMediaStore: Boolean = false
  private var activeTreeUris: Set<String> = emptySet()

  fun updateConfig(
    watchMediaStore: Boolean,
    linkedTreeUris: Set<String>,
    isForeground: Boolean
  ) {
    if (!isForeground || (!watchMediaStore && linkedTreeUris.isEmpty())) {
      stop()
      return
    }
    if (observer != null &&
      activeWatchMediaStore == watchMediaStore &&
      activeTreeUris == linkedTreeUris
    ) {
      return
    }
    unregisterObserverOnly()
    activeWatchMediaStore = watchMediaStore
    activeTreeUris = linkedTreeUris

    val newObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) {
        scheduleDebouncedScan()
      }

      override fun onChange(selfChange: Boolean, uri: Uri?) {
        scheduleDebouncedScan()
      }
    }

    val resolver = appContext.contentResolver
    var registeredAny = false
    if (watchMediaStore) {
      runCatching {
        resolver.registerContentObserver(
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          true,
          newObserver
        )
        registeredAny = true
      }
    }
    linkedTreeUris.forEach { rawUri ->
      runCatching {
        resolver.registerContentObserver(
          Uri.parse(rawUri),
          true,
          newObserver
        )
        registeredAny = true
      }
    }
    if (registeredAny) {
      observer = newObserver
    } else {
      activeWatchMediaStore = false
      activeTreeUris = emptySet()
    }
  }

  private fun scheduleDebouncedScan() {
    debounceJob?.cancel()
    debounceJob = scope.launch(Dispatchers.IO) {
      delay(debounceMs)
      val result = LibrarySyncCoordinator.runAutoMonitorScan(
        context = appContext,
        triggerSource = "LiveObserver",
        emitForegroundNotice = false
      )
      if (result.added > 0 || result.updated > 0 || result.removed > 0) {
        withContext(Dispatchers.Main) {
          onScanCompleted(result)
        }
      }
    }
  }

  private fun unregisterObserverOnly() {
    observer?.let { existing ->
      runCatching {
        appContext.contentResolver.unregisterContentObserver(existing)
      }
    }
    observer = null
  }

  fun stop() {
    debounceJob?.cancel()
    debounceJob = null
    unregisterObserverOnly()
    activeWatchMediaStore = false
    activeTreeUris = emptySet()
  }
}
