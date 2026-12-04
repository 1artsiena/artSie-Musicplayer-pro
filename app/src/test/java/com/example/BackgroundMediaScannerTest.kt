package com.example

import com.example.data.local.AutoScanNotice
import com.example.data.local.BackgroundMediaScannerScheduler
import com.example.data.local.LocalLibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundMediaScannerTest {

  @Test
  fun isInDeviceMusicFolder_matchesMusicDirectoryAndNestedSubfoldersOnly() {
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("Music/", null))
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("Music", null))
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("Music/Pop/2026/", null))
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("/music/Favorites/", null))
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("Music\\Acoustic\\", null))

    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder("Download/", null))
    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder("Download/Music/", null))
    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder("MusicVideos/", null))
    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder("Recordings/", null))

    // Legacy API < 29 fallback when RELATIVE_PATH is absent
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder(null, "/storage/emulated/0/Music/track.mp3"))
    assertTrue(LocalLibraryRepository.isInDeviceMusicFolder("", "/sdcard/Music/Albums/song.flac"))
    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder(null, "/storage/emulated/0/Download/voice.mp3"))
    assertFalse(LocalLibraryRepository.isInDeviceMusicFolder(null, null))
  }

  @Test
  fun schedulerPredicates_reflectMediaStorePermissionAndLinkedFolders() {
    assertFalse(BackgroundMediaScannerScheduler.shouldScheduleMediaStoreTrigger(false, true))
    assertFalse(BackgroundMediaScannerScheduler.shouldScheduleMediaStoreTrigger(true, false))
    assertTrue(BackgroundMediaScannerScheduler.shouldScheduleMediaStoreTrigger(true, true))

    assertFalse(BackgroundMediaScannerScheduler.shouldSchedulePeriodicFallback(false, false, false))
    assertFalse(BackgroundMediaScannerScheduler.shouldSchedulePeriodicFallback(true, false, false))
    assertTrue(BackgroundMediaScannerScheduler.shouldSchedulePeriodicFallback(true, false, true))
    assertTrue(BackgroundMediaScannerScheduler.shouldSchedulePeriodicFallback(false, false, true))
    assertTrue(BackgroundMediaScannerScheduler.shouldSchedulePeriodicFallback(true, true, false))
  }

  @Test
  fun autoScanNotice_carriesAddedAndUpdatedCounts() {
    val notice = AutoScanNotice(addedCount = 3, updatedCount = 1, triggerSource = "LiveObserver")
    assertEquals(3, notice.addedCount)
    assertEquals(1, notice.updatedCount)
    assertEquals("LiveObserver", notice.triggerSource)
  }
}
