package com.example.data.local

import android.content.Context
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object BackgroundMediaScannerScheduler {
  const val CONTENT_TRIGGER_WORK_NAME = "music_folder_content_trigger_scan"
  const val PERIODIC_FALLBACK_WORK_NAME = "music_folder_periodic_fallback_scan"

  private val scheduleMutex = Mutex()
  @Volatile private var lastAppliedSchedule: Pair<Boolean, Boolean>? = null

  fun shouldScheduleMediaStoreTrigger(
    mediaStoreAutoScanEnabled: Boolean,
    hasAudioPermission: Boolean
  ): Boolean = mediaStoreAutoScanEnabled && hasAudioPermission

  fun shouldSchedulePeriodicFallback(
    mediaStoreAutoScanEnabled: Boolean,
    hasAudioPermission: Boolean,
    hasLinkedFolders: Boolean
  ): Boolean = (mediaStoreAutoScanEnabled && hasAudioPermission) || hasLinkedFolders

  suspend fun syncSchedule(
    context: Context,
    knownAutoScanEnabled: Boolean? = null,
    knownHasLinkedFolders: Boolean? = null
  ) = withContext(Dispatchers.IO) {
    scheduleMutex.withLock {
      val appContext = context.applicationContext
      val autoScanEnabled = knownAutoScanEnabled
        ?: SettingsDataStore(appContext).appSettingsFlow.first().mediaStoreAutoScanEnabled
      val hasPerm = LocalLibraryRepository.hasAudioReadPermission(appContext)
      val hasFolders = knownHasLinkedFolders ?: run {
        val db = MusicDatabase.getInstance(appContext)
        LocalLibraryRepository(appContext, db.musicDao()).hasLinkedFolders()
      }

      val scheduleMediaStore = shouldScheduleMediaStoreTrigger(autoScanEnabled, hasPerm)
      val schedulePeriodic = shouldSchedulePeriodicFallback(
        mediaStoreAutoScanEnabled = autoScanEnabled,
        hasAudioPermission = hasPerm,
        hasLinkedFolders = hasFolders
      )
      val nextSchedule = scheduleMediaStore to schedulePeriodic
      if (lastAppliedSchedule == nextSchedule) {
        return@withLock
      }

      runCatching {
        val wm = WorkManager.getInstance(appContext)
        if (scheduleMediaStore) {
          scheduleContentTrigger(appContext, ExistingWorkPolicy.KEEP)
        } else {
          wm.cancelUniqueWork(CONTENT_TRIGGER_WORK_NAME)
        }

        if (schedulePeriodic) {
          schedulePeriodicFallback(appContext)
        } else {
          wm.cancelUniqueWork(PERIODIC_FALLBACK_WORK_NAME)
        }
        lastAppliedSchedule = nextSchedule
      }
    }
  }

  fun scheduleContentTrigger(
    context: Context,
    policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP
  ) {
    val appContext = context.applicationContext
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
      .addContentUriTrigger(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true)
      .setTriggerContentUpdateDelay(2, TimeUnit.SECONDS)
      .setTriggerContentMaxDelay(10, TimeUnit.SECONDS)
      .build()

    val request = OneTimeWorkRequestBuilder<MusicScanWorker>()
      .setConstraints(constraints)
      .setInputData(workDataOf(MusicScanWorker.KEY_REARM_CONTENT_TRIGGER to true))
      .build()

    runCatching {
      WorkManager.getInstance(appContext).enqueueUniqueWork(
        CONTENT_TRIGGER_WORK_NAME,
        policy,
        request
      )
    }
  }

  fun schedulePeriodicFallback(context: Context) {
    val appContext = context.applicationContext
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
      .build()

    val periodicRequest = PeriodicWorkRequestBuilder<MusicScanWorker>(15, TimeUnit.MINUTES)
      .setInitialDelay(15, TimeUnit.MINUTES)
      .setConstraints(constraints)
      .setInputData(workDataOf(MusicScanWorker.KEY_REARM_CONTENT_TRIGGER to false))
      .build()

    runCatching {
      WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
        PERIODIC_FALLBACK_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        periodicRequest
      )
    }
  }

  fun cancelAll(context: Context) {
    val appContext = context.applicationContext
    runCatching {
      val wm = WorkManager.getInstance(appContext)
      wm.cancelUniqueWork(CONTENT_TRIGGER_WORK_NAME)
      wm.cancelUniqueWork(PERIODIC_FALLBACK_WORK_NAME)
    }
  }
}
