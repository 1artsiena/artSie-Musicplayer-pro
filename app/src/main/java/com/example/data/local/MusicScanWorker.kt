package com.example.data.local

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first

class MusicScanWorker(
  appContext: Context,
  params: WorkerParameters
) : CoroutineWorker(appContext, params) {

  companion object {
    const val KEY_REARM_CONTENT_TRIGGER = "rearm_content_trigger"
  }

  override suspend fun doWork(): Result {
    return runCatching {
      LibrarySyncCoordinator.runAutoMonitorScan(
        context = applicationContext,
        triggerSource = "WorkManager",
        emitForegroundNotice = true
      )

      val shouldRearm = inputData.getBoolean(KEY_REARM_CONTENT_TRIGGER, false)
      if (shouldRearm) {
        val settings = SettingsDataStore(applicationContext).appSettingsFlow.first()
        val hasPerm = LocalLibraryRepository.hasAudioReadPermission(applicationContext)
        if (BackgroundMediaScannerScheduler.shouldScheduleMediaStoreTrigger(
            mediaStoreAutoScanEnabled = settings.mediaStoreAutoScanEnabled,
            hasAudioPermission = hasPerm
          )
        ) {
          BackgroundMediaScannerScheduler.scheduleContentTrigger(
            context = applicationContext,
            policy = ExistingWorkPolicy.REPLACE
          )
        }
      }
      Result.success()
    }.getOrElse {
      Result.retry()
    }
  }
}
