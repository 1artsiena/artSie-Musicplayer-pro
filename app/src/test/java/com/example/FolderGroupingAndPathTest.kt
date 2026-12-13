package com.example

import com.example.data.local.LocalLibraryRepository
import com.example.model.LinkedFolder
import com.example.model.MainTab
import com.example.model.PlaylistSubTab
import com.example.model.Track
import com.example.viewmodel.computeFolderGroups
import com.example.viewmodel.resolveTrackFolderKey
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderGroupingAndPathTest {

  private fun sampleTrack(
    id: String,
    folderId: String? = null,
    folderPath: String = "",
    artworkPath: String? = null
  ) = Track(
    id = id,
    signature = "sig_$id",
    uriString = "content://media/external/audio/media/$id",
    fileName = "song_$id.mp3",
    title = "Song $id",
    artist = "Artist",
    album = "Album",
    genre = "Pop",
    durationMs = 180_000L,
    artworkPath = artworkPath,
    addedAt = 1000L,
    folderId = folderId,
    folderPath = folderPath
  )

  @Test
  fun mainTabs_includeFoldersAndOnlineInPlaceOfAlbumsAndGenres() {
    assertEquals(
      listOf("Online", "Playlists", "Songs", "Artists", "Folders", "Settings"),
      MainTab.entries.map { it.title }
    )
    assertEquals(
      listOf("Last added", "Favorite ❤️", "Playlists"),
      PlaylistSubTab.entries.map { it.title }
    )
  }

  @Test
  fun normalizeMediaStoreFolderPath_handlesRelativeAndLegacyPaths() {
    assertEquals("Music/OPM/90s", LocalLibraryRepository.normalizeMediaStoreFolderPath("Music/OPM/90s/", null))
    assertEquals("Music/Karaoke", LocalLibraryRepository.normalizeMediaStoreFolderPath("\\Music\\Karaoke\\", null))
    assertEquals(
      "Download/MySongs",
      LocalLibraryRepository.normalizeMediaStoreFolderPath(null, "/storage/emulated/0/Download/MySongs/track.mp3")
    )
    assertEquals(
      "Music",
      LocalLibraryRepository.normalizeMediaStoreFolderPath("", "/sdcard/Music/song.flac")
    )
    assertEquals("Internal Storage", LocalLibraryRepository.normalizeMediaStoreFolderPath(null, null))
  }

  @Test
  fun extractDocumentFolderPath_extractsParentRelativeFolderFromSafDocId() {
    assertEquals("Music/Acoustic", LocalLibraryRepository.extractDocumentFolderPath("primary:Music/Acoustic/track.mp3"))
    assertEquals("SDCardAudio", LocalLibraryRepository.extractDocumentFolderPath("1234-5678:SDCardAudio/song.wav"))
    assertEquals("", LocalLibraryRepository.extractDocumentFolderPath("primary:song.mp3"))
    assertEquals("", LocalLibraryRepository.extractDocumentFolderPath(null))
  }

  @Test
  fun resolveTrackFolderKey_prefersExplicitPathThenLinkedFolderFallback() {
    val linkedNames = mapOf("folder_1" to "Karaoke Hits")
    assertEquals(
      "Music/Pop",
      resolveTrackFolderKey(sampleTrack("1", folderId = LocalLibraryRepository.MEDIASTORE_SOURCE_ID, folderPath = "/Music/Pop/"), linkedNames)
    )
    assertEquals(
      "Device Audio",
      resolveTrackFolderKey(sampleTrack("2", folderId = LocalLibraryRepository.MEDIASTORE_SOURCE_ID, folderPath = ""), linkedNames)
    )
    assertEquals(
      "Karaoke Hits",
      resolveTrackFolderKey(sampleTrack("3", folderId = "folder_1", folderPath = ""), linkedNames)
    )
    assertEquals(
      "Imported Audio",
      resolveTrackFolderKey(sampleTrack("4", folderId = null, folderPath = ""), linkedNames)
    )
  }

  @Test
  fun computeFolderGroups_aggregatesCountsArtworkParentAndSortsAlphabetically() {
    val linked = listOf(
      LinkedFolder(id = "f_saf", name = "External Mix", treeUri = "content://tree", addedAt = 1L)
    )
    val tracks = listOf(
      sampleTrack("1", folderPath = "Music/Rock", artworkPath = null),
      sampleTrack("2", folderPath = "Music/Rock", artworkPath = "/cache/rock.jpg"),
      sampleTrack("3", folderPath = "Download/Acoustic"),
      sampleTrack("4", folderId = "f_saf", folderPath = "")
    )

    val groups = computeFolderGroups(tracks, linked)
    assertEquals(3, groups.size)

    // Sorted alphabetically by displayName: Acoustic, External Mix, Rock
    assertEquals("Acoustic", groups[0].displayName)
    assertEquals("Download/Acoustic", groups[0].pathKey)
    assertEquals("Download", groups[0].parentPath)
    assertEquals(1, groups[0].count)

    assertEquals("External Mix", groups[1].displayName)
    assertEquals("", groups[1].parentPath)
    assertEquals(1, groups[1].count)

    assertEquals("Rock", groups[2].displayName)
    assertEquals("Music/Rock", groups[2].pathKey)
    assertEquals("Music", groups[2].parentPath)
    assertEquals(2, groups[2].count)
    assertEquals("/cache/rock.jpg", groups[2].artworkPath)
  }
}
