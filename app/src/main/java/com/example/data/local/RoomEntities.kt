package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "tracks",
  indices = [
    Index(value = ["addedAt"]),
    Index(value = ["signature"]),
    Index(value = ["artist"]),
    Index(value = ["album"]),
    Index(value = ["genre"])
  ]
)
data class TrackEntity(
  @PrimaryKey val id: String,
  val signature: String,
  val uriString: String,
  val fileName: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val artworkPath: String?,
  val rawLyrics: String,
  val addedAt: Long,
  val fileSize: Long,
  val folderId: String?,
  val folderPath: String = ""
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey val id: String,
  val name: String,
  val trackSignaturesJoined: String, // newline-separated signatures preserving order
  val createdAt: Long
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
  @PrimaryKey val trackSignature: String,
  val addedAt: Long
)

@Entity(tableName = "custom_lyrics")
data class CustomLyricsEntity(
  @PrimaryKey val trackSignature: String,
  val rawLyrics: String,
  val updatedAt: Long
)

@Entity(tableName = "cached_lrc_files")
data class CachedLrcEntity(
  @PrimaryKey val baseFileNameLower: String,
  val rawLyrics: String
)

@Entity(tableName = "custom_midi")
data class CustomMidiEntity(
  @PrimaryKey val trackSignature: String,
  val midiPath: String,
  val displayName: String,
  val durationMs: Long,
  val updatedAt: Long
)

@Entity(tableName = "linked_folders")
data class LinkedFolderEntity(
  @PrimaryKey val id: String,
  val name: String,
  val treeUri: String,
  val addedAt: Long
)
