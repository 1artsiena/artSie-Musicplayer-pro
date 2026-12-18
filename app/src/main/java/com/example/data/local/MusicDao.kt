package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
  @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
  fun observeTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
  suspend fun getAllTracksOnce(): List<TrackEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTracks(tracks: List<TrackEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTrack(track: TrackEntity)

  @Query("UPDATE tracks SET artworkPath = :artworkPath WHERE id = :trackId")
  suspend fun updateTrackArtwork(trackId: String, artworkPath: String?)

  @Query("DELETE FROM tracks WHERE id = :trackId")
  suspend fun deleteTrackById(trackId: String)

  @Query("DELETE FROM tracks WHERE id IN (:ids)")
  suspend fun deleteTracksByIds(ids: List<String>)

  @Query("DELETE FROM tracks")
  suspend fun clearAllTracks()

  @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
  suspend fun getPlaylistsOnce(): List<PlaylistEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(playlist: PlaylistEntity)

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: String)

  @Query("DELETE FROM playlists")
  suspend fun deleteAllPlaylists()

  @Query("SELECT trackSignature FROM favorites ORDER BY addedAt DESC")
  fun observeFavoriteSignatures(): Flow<List<String>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addFavorite(entity: FavoriteEntity)

  @Query("DELETE FROM favorites WHERE trackSignature = :signature")
  suspend fun removeFavorite(signature: String)

  @Query("DELETE FROM favorites")
  suspend fun clearAllFavorites()

  @Query("SELECT * FROM custom_lyrics")
  fun observeCustomLyrics(): Flow<List<CustomLyricsEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomLyrics(entity: CustomLyricsEntity)

  @Query("DELETE FROM custom_lyrics WHERE trackSignature = :signature")
  suspend fun deleteCustomLyrics(signature: String)

  @Query("SELECT * FROM cached_lrc_files")
  fun observeCachedLrc(): Flow<List<CachedLrcEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCachedLrc(items: List<CachedLrcEntity>)

  @Query("DELETE FROM cached_lrc_files WHERE baseFileNameLower = :baseKey")
  suspend fun deleteCachedLrcByBaseKey(baseKey: String)

  @Query("SELECT * FROM custom_midi")
  fun observeCustomMidi(): Flow<List<CustomMidiEntity>>

  @Query("SELECT * FROM custom_midi")
  suspend fun getCustomMidiOnce(): List<CustomMidiEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomMidi(entity: CustomMidiEntity)

  @Query("DELETE FROM custom_midi WHERE trackSignature = :trackSignature")
  suspend fun deleteCustomMidi(trackSignature: String)

  @Query("DELETE FROM custom_midi")
  suspend fun clearAllCustomMidi()

  @Query("SELECT * FROM linked_folders ORDER BY addedAt ASC")
  fun observeLinkedFolders(): Flow<List<LinkedFolderEntity>>

  @Query("SELECT * FROM linked_folders ORDER BY addedAt ASC")
  suspend fun getLinkedFoldersOnce(): List<LinkedFolderEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLinkedFolder(folder: LinkedFolderEntity)

  @Query("DELETE FROM linked_folders WHERE id = :folderId")
  suspend fun deleteLinkedFolder(folderId: String)
}
