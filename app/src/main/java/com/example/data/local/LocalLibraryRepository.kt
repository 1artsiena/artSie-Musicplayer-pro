package com.example.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.example.model.AttachedMidi
import com.example.model.CustomLyricsFont
import com.example.model.LinkedFolder
import com.example.model.Playlist
import com.example.model.Track
import com.example.player.midi.MidiParser
import com.example.player.midi.SoundFontBank
import com.example.ui.components.MEDIASTORE_THUMB_PREFIX
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class SyncResult(
  val added: Int,
  val updated: Int,
  val removed: Int,
  val pendingEnrichmentIds: List<String> = emptyList()
)

data class FolderRemovalResult(
  val removedTrackIds: List<String>,
  val unlinkedFolderIds: List<String>
)

private data class MediaStoreCandidate(
  val id: Long,
  val uri: Uri,
  val fileName: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val size: Long,
  val albumId: Long,
  val folderPath: String
)

private data class DiscoveredFolderAudio(
  val doc: DocumentFile,
  val fileName: String,
  val folderId: String,
  val folderPath: String
)

class LocalLibraryRepository(
  private val context: Context,
  private val dao: MusicDao
) {
  companion object {
    const val MEDIASTORE_SOURCE_ID = "__mediastore__"
    const val MIN_AUTO_SCAN_DURATION_MS = 15_000L

    private val AUDIO_EXT_REGEX = Regex("""\.(mp3|wav|ogg|flac|m4a|aac|opus|webm)$""", RegexOption.IGNORE_CASE)
    private val LRC_EXT_REGEX = Regex("""\.(lrc|txt)$""", RegexOption.IGNORE_CASE)
    private val STORAGE_ROOT_PREFIX_REGEX = Regex("""^/(?:storage/emulated/\d+|storage/[^/]+|sdcard)(?:/|$)""", RegexOption.IGNORE_CASE)

    fun requiredAudioPermission(): String =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
      } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
      }

    fun hasAudioReadPermission(context: Context): Boolean =
      ContextCompat.checkSelfPermission(context, requiredAudioPermission()) == PackageManager.PERMISSION_GRANTED

    fun shouldIncludeAudioDuration(durationMs: Long, skipShortClipsUnder15s: Boolean): Boolean =
      shouldIncludeAudioDurationSec(durationMs, if (skipShortClipsUnder15s) 15 else 0)

    fun shouldIncludeAudioDurationSec(durationMs: Long, minDurationSec: Int): Boolean =
      minDurationSec <= 0 || durationMs >= minDurationSec.toLong() * 1000L

    fun shouldFilterNonMusicAudio(fileName: String, folderPath: String, title: String): Boolean {
      val pathLower = folderPath.lowercase()
      val nameLower = fileName.lowercase()
      val titleLower = title.lowercase()
      if (pathLower.contains("whatsapp/media/whatsapp audio") ||
        pathLower.contains("whatsapp voice notes") ||
        pathLower.contains("telegram audio") ||
        pathLower.contains("telegram/telegram") ||
        pathLower.contains("/alarms") || pathLower == "alarms" ||
        pathLower.contains("/notifications") || pathLower == "notifications" ||
        pathLower.contains("/ringtones") || pathLower == "ringtones" ||
        pathLower.contains("call recording") ||
        pathLower.contains("call_rec") ||
        pathLower.contains("soundrecorder") ||
        pathLower.contains("voice recorder") ||
        pathLower.contains("/recordings") || pathLower == "recordings"
      ) {
        return true
      }
      if (nameLower.startsWith("ptt-") ||
        nameLower.startsWith("aud-") ||
        nameLower.startsWith("call_") ||
        nameLower.contains("_ringtone") ||
        titleLower.startsWith("ptt-")
      ) {
        return true
      }
      return false
    }

    fun hasNomediaInPath(dataPath: String?): Boolean {
      if (dataPath.isNullOrBlank()) return false
      var dir = File(dataPath).parentFile ?: return false
      var depth = 0
      while (depth < 4) {
        val marker = File(dir, ".nomedia")
        if (marker.exists()) return true
        dir = dir.parentFile ?: break
        depth++
      }
      return false
    }

    private fun hasNomediaInDocumentDir(dir: DocumentFile): Boolean {
      return runCatching { dir.findFile(".nomedia")?.exists() == true }.getOrDefault(false)
    }

    fun isInDeviceMusicFolder(relativePath: String?, legacyDataPath: String?): Boolean {
      if (!relativePath.isNullOrBlank()) {
        val normalized = relativePath.replace('\\', '/').trimStart('/')
        return normalized.equals("Music", ignoreCase = true) ||
          normalized.startsWith("Music/", ignoreCase = true)
      }
      if (!legacyDataPath.isNullOrBlank()) {
        val normalized = legacyDataPath.replace('\\', '/')
        return normalized.contains("/Music/", ignoreCase = true)
      }
      return false
    }

    fun normalizeMediaStoreFolderPath(relativePath: String?, legacyDataPath: String?): String {
      if (!relativePath.isNullOrBlank()) {
        val clean = relativePath.replace('\\', '/').trim().trim('/')
        if (clean.isNotEmpty()) return clean
      }
      if (!legacyDataPath.isNullOrBlank()) {
        val normalized = legacyDataPath.replace('\\', '/').trim()
        val parent = normalized.substringBeforeLast('/', "").trim()
        if (parent.isNotEmpty()) {
          val stripped = parent.replace(STORAGE_ROOT_PREFIX_REGEX, "").trim('/')
          return stripped.ifBlank { "Internal Storage" }
        }
      }
      return "Internal Storage"
    }

    fun extractDocumentFolderPath(documentIdOrSegment: String?): String {
      if (documentIdOrSegment.isNullOrBlank()) return ""
      val decoded = runCatching { Uri.decode(documentIdOrSegment) }.getOrDefault(documentIdOrSegment)
      val afterColon = decoded.substringAfter(':', "")
      if (afterColon.isBlank()) return ""
      val normalized = afterColon.replace('\\', '/').trim().trim('/')
      val parent = normalized.substringBeforeLast('/', "").trim('/')
      return parent
    }

    fun buildMediaStoreThumbToken(mediaId: Long, albumId: Long): String? =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || albumId > 0L) {
        "$MEDIASTORE_THUMB_PREFIX$mediaId/$albumId"
      } else {
        null
      }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val enrichmentDispatcher = Dispatchers.IO.limitedParallelism(2)

  val tracksFlow: Flow<List<Track>> = dao.observeTracks().map { list ->
    list.map { it.toDomain() }
  }.flowOn(Dispatchers.Default)

  val playlistsFlow: Flow<List<Playlist>> = dao.observePlaylists().map { list ->
    list.map {
      Playlist(
        id = it.id,
        name = it.name,
        trackSignatures = it.trackSignaturesJoined.split("\n").filter { s -> s.isNotBlank() },
        createdAt = it.createdAt
      )
    }
  }.flowOn(Dispatchers.Default)

  val favoritesFlow: Flow<Set<String>> = dao.observeFavoriteSignatures()
    .map { it.toSet() }
    .flowOn(Dispatchers.Default)

  val customLyricsFlow: Flow<Map<String, String>> = dao.observeCustomLyrics().map { list ->
    list.associate { it.trackSignature to it.rawLyrics }
  }.flowOn(Dispatchers.Default)

  val cachedLrcFlow: Flow<Map<String, String>> = dao.observeCachedLrc().map { list ->
    list.associate { it.baseFileNameLower to it.rawLyrics }
  }.flowOn(Dispatchers.Default)

  val customMidiFlow: Flow<Map<String, AttachedMidi>> = dao.observeCustomMidi().map { list ->
    list.associate {
      it.trackSignature to AttachedMidi(
        trackSignature = it.trackSignature,
        filePath = it.midiPath,
        displayName = it.displayName,
        durationMs = it.durationMs,
        updatedAt = it.updatedAt
      )
    }
  }.flowOn(Dispatchers.Default)

  val linkedFoldersFlow: Flow<List<LinkedFolder>> = dao.observeLinkedFolders().map { list ->
    val persisted = context.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
    list.map {
      LinkedFolder(
        id = it.id,
        name = it.name,
        treeUri = it.treeUri,
        addedAt = it.addedAt,
        hasPermission = persisted.contains(it.treeUri)
      )
    }
  }.flowOn(Dispatchers.IO)

  suspend fun importPickedAudioUris(uris: List<Uri>, onProgress: (Int, Int) -> Unit = { _, _ -> }): SyncResult =
    withContext(Dispatchers.IO) {
      if (uris.isEmpty()) return@withContext SyncResult(0, 0, 0)
      val existingTracks = dao.getAllTracksOnce()
      val existingSignatures = existingTracks.map { it.signature }.toMutableSet()
      val toUpsert = mutableListOf<TrackEntity>()
      val lrcEntities = mutableListOf<CachedLrcEntity>()
      val baseTs = System.currentTimeMillis()

      uris.forEachIndexed { idx, uri ->
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
          )
        }
        val fileName = resolveDisplayName(uri) ?: "track_$idx.mp3"
        if (fileName.endsWith(".lrc", ignoreCase = true)) {
          val text = readTextFromUri(uri)
          if (text.isNotBlank()) {
            val baseKey = fileName.substringBeforeLast('.').lowercase()
            lrcEntities.add(CachedLrcEntity(baseKey, text))
          }
        } else if (isAudioFileName(fileName, context.contentResolver.getType(uri))) {
          val localOfflineUri = copyAudioToOfflineCacheIfNeeded(uri, fileName) ?: uri.toString()
          val meta = MetadataExtractor.extractAudioMetadata(context, Uri.parse(localOfflineUri), fileName)
          val sig = buildSignature(meta.title, meta.artist, fileName)
          if (!existingSignatures.contains(sig)) {
            existingSignatures.add(sig)
            val fileSize = resolveFileSize(uri)
            val resolvedFolder = resolveDocumentUriFolderPath(uri).ifBlank { "Imported Audio" }
            toUpsert.add(
              TrackEntity(
                id = "trk_${baseTs + idx}_${UUID.randomUUID().toString().take(5)}",
                signature = sig,
                uriString = localOfflineUri,
                fileName = fileName,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                genre = meta.genre,
                durationMs = meta.durationMs,
                artworkPath = meta.artworkPath,
                rawLyrics = meta.rawLyrics,
                addedAt = baseTs + idx,
                fileSize = fileSize,
                folderId = null,
                folderPath = resolvedFolder
              )
            )
            persistEmbeddedMidiIfMissing(sig, meta)
          }
        }
        onProgress(idx + 1, uris.size)
      }

      if (lrcEntities.isNotEmpty()) dao.upsertCachedLrc(lrcEntities)
      if (toUpsert.isNotEmpty()) dao.upsertTracks(toUpsert)
      SyncResult(added = toUpsert.size, updated = 0, removed = 0)
    }

  suspend fun resolveOrImportExternalAudioUri(uri: Uri): Track? = withContext(Dispatchers.IO) {
    val uriStr = uri.toString()
    val existingTracks = dao.getAllTracksOnce()

    existingTracks.find { it.uriString == uriStr }?.let { match ->
      if (isUriReadable(Uri.parse(match.uriString))) {
        return@withContext match.toDomain()
      }
    }

    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    val rawName = resolveDisplayName(uri).orEmpty().trim()
    val extFromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
      ?.takeIf { it.isNotBlank() }
    val fileName = when {
      rawName.isBlank() -> "opened_audio_${System.currentTimeMillis()}.${extFromMime ?: "mp3"}"
      !rawName.contains('.') && extFromMime != null -> "$rawName.$extFromMime"
      else -> rawName
    }
    if (fileName.endsWith(".mid", true) || fileName.endsWith(".midi", true) || fileName.endsWith(".kar", true)) {
      return@withContext null
    }
    if (!isAudioFileName(fileName, mime) && !isUriReadable(uri)) {
      return@withContext null
    }

    val fileSize = resolveFileSize(uri).let { size ->
      if (size > 0L) size else if (uri.scheme == "file") runCatching { File(uri.path.orEmpty()).length() }.getOrDefault(0L) else 0L
    }

    val existingByNameAndSize = existingTracks.find {
      it.fileName.equals(fileName, ignoreCase = true) &&
        (fileSize <= 0L || it.fileSize <= 0L || it.fileSize == fileSize)
    }
    if (existingByNameAndSize != null && isUriReadable(Uri.parse(existingByNameAndSize.uriString))) {
      return@withContext existingByNameAndSize.toDomain()
    }

    val localOfflineUri = copyAudioToOfflineCacheIfNeeded(uri, fileName) ?: uriStr
    if (localOfflineUri == uriStr && !isUriReadable(uri)) {
      return@withContext null
    }

    val parsedOfflineUri = Uri.parse(localOfflineUri)
    val meta = MetadataExtractor.extractAudioMetadata(context, parsedOfflineUri, fileName)
    if (!isAudioFileName(fileName, mime) && meta.durationMs <= 0L) {
      if (localOfflineUri != uriStr && parsedOfflineUri.scheme == "file") {
        runCatching { parsedOfflineUri.path?.let { File(it).delete() } }
      }
      return@withContext null
    }

    val sig = buildSignature(meta.title, meta.artist, fileName)
    val existingBySig = existingTracks.find { it.signature == sig }
    if (existingBySig != null) {
      if (isUriReadable(Uri.parse(existingBySig.uriString))) {
        if (localOfflineUri != uriStr && parsedOfflineUri.scheme == "file") {
          runCatching { parsedOfflineUri.path?.let { File(it).delete() } }
        }
        return@withContext existingBySig.toDomain()
      }
      val refreshed = existingBySig.copy(
        uriString = localOfflineUri,
        durationMs = if (meta.durationMs > 0) meta.durationMs else existingBySig.durationMs,
        artworkPath = meta.artworkPath ?: existingBySig.artworkPath,
        rawLyrics = meta.rawLyrics.ifBlank { existingBySig.rawLyrics },
        fileSize = if (fileSize > 0L) fileSize else existingBySig.fileSize
      )
      dao.upsertTracks(listOf(refreshed))
      persistEmbeddedMidiIfMissing(sig, meta)
      return@withContext refreshed.toDomain()
    }

    val now = System.currentTimeMillis()
    val entity = TrackEntity(
      id = "trk_${now}_${UUID.randomUUID().toString().take(5)}",
      signature = sig,
      uriString = localOfflineUri,
      fileName = fileName,
      title = meta.title,
      artist = meta.artist,
      album = meta.album,
      genre = meta.genre,
      durationMs = meta.durationMs,
      artworkPath = meta.artworkPath,
      rawLyrics = meta.rawLyrics,
      addedAt = now,
      fileSize = fileSize,
      folderId = null,
      folderPath = resolveDocumentUriFolderPath(uri).ifBlank { "Opened Audio" }
    )
    dao.upsertTracks(listOf(entity))
    persistEmbeddedMidiIfMissing(sig, meta)
    entity.toDomain()
  }

  private fun isUriReadable(uri: Uri): Boolean {
    return runCatching {
      if (uri.scheme == "file") {
        val file = uri.path?.let { File(it) } ?: return@runCatching false
        file.exists() && file.canRead()
      } else {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
      }
    }.getOrDefault(false)
  }

  suspend fun linkFolderAndSync(
    treeUri: Uri,
    pruneMissing: Boolean,
    filterNonMusicAudio: Boolean = true,
    skipNomediaFolders: Boolean = true,
    onProgress: (Int, Int) -> Unit = { _, _ -> }
  ): SyncResult =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          treeUri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      val docTree = DocumentFile.fromTreeUri(context, treeUri)
      val folderName = docTree?.name ?: treeUri.lastPathSegment ?: "Music Folder"
      val existingFolders = dao.getLinkedFoldersOnce()
      val existingFolder = existingFolders.find { it.treeUri == treeUri.toString() }
      val folderId = existingFolder?.id ?: "dir_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
      dao.upsertLinkedFolder(
        LinkedFolderEntity(
          id = folderId,
          name = folderName,
          treeUri = treeUri.toString(),
          addedAt = existingFolder?.addedAt ?: System.currentTimeMillis()
        )
      )
      syncAllLinkedFolders(
        pruneMissing = pruneMissing,
        filterNonMusicAudio = filterNonMusicAudio,
        skipNomediaFolders = skipNomediaFolders,
        onProgress = onProgress
      )
    }

  suspend fun unlinkFolder(folderId: String) = withContext(Dispatchers.IO) {
    dao.deleteLinkedFolder(folderId)
  }

  suspend fun syncAllLinkedFolders(
    pruneMissing: Boolean,
    filterNonMusicAudio: Boolean = true,
    skipNomediaFolders: Boolean = true,
    onProgress: (Int, Int) -> Unit = { _, _ -> }
  ): SyncResult =
    withContext(Dispatchers.IO) {
      val folders = dao.getLinkedFoldersOnce()
      if (folders.isEmpty()) return@withContext SyncResult(0, 0, 0)

      val discoveredAudio = mutableListOf<DiscoveredFolderAudio>()
      val lrcEntities = mutableListOf<CachedLrcEntity>()

      for (folder in folders) {
        val treeUri = Uri.parse(folder.treeUri)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
        if (!rootDoc.canRead()) continue
        val rootLabel = folder.name.ifBlank { rootDoc.name ?: "Music Folder" }
        collectDocumentFilesRecursive(
          dir = rootDoc,
          folderId = folder.id,
          currentFolderPath = rootLabel,
          depth = 0,
          filterNonMusicAudio = filterNonMusicAudio,
          skipNomediaFolders = skipNomediaFolders,
          outAudio = discoveredAudio,
          outLrc = lrcEntities
        )
      }

      if (lrcEntities.isNotEmpty()) dao.upsertCachedLrc(lrcEntities)

      val existingTracks = dao.getAllTracksOnce()
      val existingByFileName = existingTracks.associateBy { it.fileName.lowercase() }
      val existingSignatures = existingTracks.map { it.signature }.toMutableSet()

      val seenFileNames = mutableSetOf<String>()
      val toUpsert = mutableListOf<TrackEntity>()
      val pendingEnrichmentIds = mutableListOf<String>()
      var addedCount = 0
      var updatedCount = 0
      val baseTs = System.currentTimeMillis()
      val totalDiscovered = discoveredAudio.size.coerceAtLeast(1)

      discoveredAudio.forEachIndexed { idx, item ->
        val doc = item.doc
        val fileName = item.fileName
        val folderId = item.folderId
        val folderPath = item.folderPath
        val fnLower = fileName.lowercase()
        seenFileNames.add(fnLower)
        val existing = existingByFileName[fnLower]
        val size = doc.length()

        if (existing != null) {
          if (existing.fileSize > 0L && size > 0L && existing.fileSize != size) {
            toUpsert.add(
              existing.copy(
                uriString = doc.uri.toString(),
                fileSize = size,
                folderId = folderId,
                folderPath = folderPath
              )
            )
            pendingEnrichmentIds.add(existing.id)
            updatedCount++
          } else if (existing.uriString != doc.uri.toString() || existing.folderPath != folderPath) {
            toUpsert.add(
              existing.copy(
                uriString = doc.uri.toString(),
                folderId = folderId,
                folderPath = folderPath
              )
            )
          }
        } else {
          val (fallbackTitle, fallbackArtist) = MetadataExtractor.parseFilenameMetadata(fileName)
          val sig = buildSignature(fallbackTitle, fallbackArtist, fileName)
          if (!existingSignatures.contains(sig)) {
            existingSignatures.add(sig)
            val newId = "trk_${baseTs + idx}_${UUID.randomUUID().toString().take(5)}"
            toUpsert.add(
              TrackEntity(
                id = newId,
                signature = sig,
                uriString = doc.uri.toString(),
                fileName = fileName,
                title = fallbackTitle,
                artist = fallbackArtist,
                album = folderPath.substringAfterLast('/').ifBlank { "Single / Unknown Album" },
                genre = "Unclassified",
                durationMs = 0L,
                artworkPath = null,
                rawLyrics = "",
                addedAt = baseTs + idx,
                fileSize = size,
                folderId = folderId,
                folderPath = folderPath
              )
            )
            pendingEnrichmentIds.add(newId)
            addedCount++
          }
        }
      }

      upsertTracksChunked(toUpsert)
      onProgress(totalDiscovered, totalDiscovered)

      var removedCount = 0
      if (pruneMissing && discoveredAudio.isNotEmpty()) {
        val staleIds = existingTracks
          .filter {
            it.folderId != null &&
              it.folderId != MEDIASTORE_SOURCE_ID &&
              !seenFileNames.contains(it.fileName.lowercase())
          }
          .map { it.id }
        if (staleIds.isNotEmpty()) {
          dao.deleteTracksByIds(staleIds)
          removedCount = staleIds.size
        }
      }

      SyncResult(
        added = addedCount,
        updated = updatedCount,
        removed = removedCount,
        pendingEnrichmentIds = pendingEnrichmentIds
      )
    }

  suspend fun hasLinkedFolders(): Boolean = withContext(Dispatchers.IO) {
    dao.getLinkedFoldersOnce().isNotEmpty()
  }

  suspend fun syncMediaStoreAudio(
    skipShortClipsUnder15s: Boolean,
    pruneMissing: Boolean,
    musicFolderOnly: Boolean = false,
    excludedFolderPaths: Set<String> = emptySet(),
    ignoreShortAudioSec: Int = if (skipShortClipsUnder15s) 15 else 0,
    filterNonMusicAudio: Boolean = true,
    skipNomediaFolders: Boolean = true,
    onProgress: (Int, Int) -> Unit = { _, _ -> }
  ): SyncResult = withContext(Dispatchers.IO) {
    if (!hasAudioReadPermission(context)) {
      return@withContext SyncResult(0, 0, 0)
    }

    val effectiveMinSec = if (ignoreShortAudioSec > 0) ignoreShortAudioSec else if (skipShortClipsUnder15s) 15 else 0
    val minDurationMs = effectiveMinSec.toLong() * 1000L

    @Suppress("DEPRECATION")
    val projectionList = mutableListOf(
      MediaStore.Audio.Media._ID,
      MediaStore.Audio.Media.DISPLAY_NAME,
      MediaStore.Audio.Media.TITLE,
      MediaStore.Audio.Media.ARTIST,
      MediaStore.Audio.Media.ALBUM,
      MediaStore.Audio.AudioColumns.DURATION,
      MediaStore.Audio.Media.SIZE,
      MediaStore.Audio.Media.ALBUM_ID,
      MediaStore.Audio.Media.MIME_TYPE,
      MediaStore.Audio.Media.IS_RINGTONE,
      MediaStore.Audio.Media.IS_ALARM,
      MediaStore.Audio.Media.IS_NOTIFICATION,
      MediaStore.Audio.Media.DATA
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
    }
    val projection = projectionList.toTypedArray()

    val candidates = mutableListOf<MediaStoreCandidate>()
    var queriedTotalRows = 0

    runCatching {
      context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Audio.Media.DATE_ADDED} DESC"
      )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
        val durationCol = cursor.getColumnIndex(MediaStore.Audio.AudioColumns.DURATION)
        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
        val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
        val ringCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
        val alarmCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
        val notifCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)
        @Suppress("DEPRECATION")
        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
        val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
          -1
        }

        while (cursor.moveToNext()) {
          queriedTotalRows++
          val isRingtone = if (ringCol >= 0) cursor.getInt(ringCol) == 1 else false
          val isAlarm = if (alarmCol >= 0) cursor.getInt(alarmCol) == 1 else false
          val isNotif = if (notifCol >= 0) cursor.getInt(notifCol) == 1 else false
          if (filterNonMusicAudio && (isRingtone || isAlarm || isNotif)) continue

          val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
          @Suppress("DEPRECATION")
          val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
          if (musicFolderOnly && !isInDeviceMusicFolder(relPath, dataPath)) continue
          if (skipNomediaFolders && hasNomediaInPath(dataPath)) continue

          val id = cursor.getLong(idCol)
          val msTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty().trim() else ""
          val rawName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
          val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null
          val fileName = rawName.ifBlank { if (msTitle.isNotBlank()) "$msTitle.mp3" else "track_$id.mp3" }
          if (!isAudioFileName(fileName, mimeType)) continue

          val msDuration = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
          if (minDurationMs > 0L && msDuration in 1L until minDurationMs) {
            continue
          }

          val msArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty().trim() else ""
          val msAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty().trim() else ""
          val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
          val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol).coerceAtLeast(0L) else 0L
          val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
          val folderPath = normalizeMediaStoreFolderPath(relPath, dataPath)
          if (excludedFolderPaths.contains(folderPath)) continue
          if (filterNonMusicAudio && shouldFilterNonMusicAudio(fileName, folderPath, msTitle)) continue

          candidates.add(
            MediaStoreCandidate(
              id = id,
              uri = contentUri,
              fileName = fileName,
              title = msTitle,
              artist = msArtist,
              album = msAlbum,
              durationMs = msDuration,
              size = size,
              albumId = albumId,
              folderPath = folderPath
            )
          )
        }
      }
    }

    val existingTracks = dao.getAllTracksOnce()
    val existingByFileName = existingTracks.associateBy { it.fileName.lowercase() }
    val existingSignatures = existingTracks.map { it.signature }.toMutableSet()

    val seenMediaStoreFileNames = mutableSetOf<String>()
    val toUpsert = mutableListOf<TrackEntity>()
    val pendingEnrichmentIds = mutableListOf<String>()
    var addedCount = 0
    var updatedCount = 0
    val baseTs = System.currentTimeMillis()
    val totalCandidates = candidates.size.coerceAtLeast(1)

    candidates.forEachIndexed { idx, candidate ->
      val fnLower = candidate.fileName.lowercase()
      val existing = existingByFileName[fnLower]
      val uriStr = candidate.uri.toString()
      val lazyThumb = buildMediaStoreThumbToken(candidate.id, candidate.albumId)

      if (existing != null) {
        if (existing.folderId == MEDIASTORE_SOURCE_ID) {
          val resolvedDur = if (existing.durationMs > 0L) existing.durationMs else candidate.durationMs
          if (shouldIncludeAudioDurationSec(resolvedDur, effectiveMinSec)) {
            seenMediaStoreFileNames.add(fnLower)
          }
          val changed = (existing.fileSize > 0L && candidate.size > 0L && existing.fileSize != candidate.size) ||
            existing.uriString != uriStr
          if (changed) {
            val (fallbackTitle, fallbackArtist) = MetadataExtractor.parseFilenameMetadata(candidate.fileName)
            val title = candidate.title.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
              ?: existing.title.ifBlank { fallbackTitle }
            val artist = candidate.artist.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
              ?: existing.artist.ifBlank { fallbackArtist }
            val album = candidate.album.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
              ?: existing.album.ifBlank { "Single / Unknown Album" }
            val art = existing.artworkPath?.takeIf { it.isNotBlank() } ?: lazyThumb

            toUpsert.add(
              existing.copy(
                uriString = uriStr,
                title = title,
                artist = artist,
                album = album,
                durationMs = if (candidate.durationMs > 0L) candidate.durationMs else existing.durationMs,
                artworkPath = art,
                fileSize = candidate.size,
                folderPath = candidate.folderPath.ifBlank { existing.folderPath }
              )
            )
            pendingEnrichmentIds.add(existing.id)
            updatedCount++
          } else {
            val needFolder = existing.folderPath.isBlank() && candidate.folderPath.isNotBlank()
            val needThumb = existing.artworkPath.isNullOrBlank() && lazyThumb != null
            if (needFolder || needThumb) {
              toUpsert.add(
                existing.copy(
                  folderPath = if (needFolder) candidate.folderPath else existing.folderPath,
                  artworkPath = if (needThumb) lazyThumb else existing.artworkPath
                )
              )
            }
          }
        }
        // If owned by SAF linked folder or manual import, leave ownership untouched to prevent duplicates.
      } else {
        val isDefinitelyShort = minDurationMs > 0L && candidate.durationMs in 1L until minDurationMs
        val isLikelyTinyClip = candidate.durationMs == 0L && minDurationMs > 0L && candidate.size in 1L until 96_000L
        val includeInInstantPhase = when {
          minDurationMs <= 0L -> true
          candidate.durationMs >= minDurationMs -> true
          isDefinitelyShort || isLikelyTinyClip -> false
          else -> true // 0ms duration >= 96KB: show instantly and verify exact duration in Phase 2
        }
        if (includeInInstantPhase) {
          val (fallbackTitle, fallbackArtist) = MetadataExtractor.parseFilenameMetadata(candidate.fileName)
          val title = candidate.title.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) } ?: fallbackTitle
          val artist = candidate.artist.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) } ?: fallbackArtist
          val album = candidate.album.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) } ?: "Single / Unknown Album"
          val sig = buildSignature(title, artist, candidate.fileName)
          if (!existingSignatures.contains(sig)) {
            existingSignatures.add(sig)
            seenMediaStoreFileNames.add(fnLower)
            val newId = "trk_${baseTs + idx}_${UUID.randomUUID().toString().take(5)}"

            toUpsert.add(
              TrackEntity(
                id = newId,
                signature = sig,
                uriString = uriStr,
                fileName = candidate.fileName,
                title = title,
                artist = artist,
                album = album,
                genre = "Unclassified",
                durationMs = candidate.durationMs,
                artworkPath = lazyThumb,
                rawLyrics = "",
                addedAt = baseTs + idx,
                fileSize = candidate.size,
                folderId = MEDIASTORE_SOURCE_ID,
                folderPath = candidate.folderPath
              )
            )
            pendingEnrichmentIds.add(newId)
            addedCount++
          }
        }
      }
    }

    // Single fast chunked Room commit makes the entire library immediately playable in ~100ms
    upsertTracksChunked(toUpsert)
    onProgress(totalCandidates, totalCandidates)

    var removedCount = 0
    if (!musicFolderOnly && pruneMissing && queriedTotalRows > 0) {
      val staleIds = existingTracks
        .filter { it.folderId == MEDIASTORE_SOURCE_ID && !seenMediaStoreFileNames.contains(it.fileName.lowercase()) }
        .map { it.id }
      if (staleIds.isNotEmpty()) {
        dao.deleteTracksByIds(staleIds)
        removedCount = staleIds.size
      }
    }

    SyncResult(
      added = addedCount,
      updated = updatedCount,
      removed = removedCount,
      pendingEnrichmentIds = pendingEnrichmentIds
    )
  }

  private suspend fun upsertTracksChunked(tracks: List<TrackEntity>, chunkSize: Int = 250) {
    if (tracks.isEmpty()) return
    if (tracks.size <= chunkSize) {
      dao.upsertTracks(tracks)
      return
    }
    tracks.chunked(chunkSize).forEach { chunk ->
      dao.upsertTracks(chunk)
    }
  }

  /**
   * Silent Phase 2 background enrichment: extracts genres, embedded lyrics/MIDI, missing durations,
   * and SAF artworks in throttled Room batches so UI scrolling remains zero-lag.
   */
  suspend fun enrichTracksInBackground(
    trackIds: List<String>,
    skipShortClipsUnder15s: Boolean,
    ignoreShortAudioSec: Int = if (skipShortClipsUnder15s) 15 else 0
  ) = withContext(enrichmentDispatcher) {
    if (trackIds.isEmpty()) return@withContext
    val effectiveMinMs = (if (ignoreShortAudioSec > 0) ignoreShortAudioSec else if (skipShortClipsUnder15s) 15 else 0).toLong() * 1000L
    val targetIds = trackIds.toSet()
    val allById = dao.getAllTracksOnce().associateBy { it.id }
    val pendingTracks = trackIds.mapNotNull { id ->
      val entity = allById[id] ?: return@mapNotNull null
      val needsSafMeta = entity.folderId != MEDIASTORE_SOURCE_ID && (entity.artworkPath.isNullOrBlank() || entity.durationMs <= 0L)
      val needsGenreOrExtras = entity.genre == "Unclassified" || entity.durationMs <= 0L
      if (id in targetIds && (needsSafMeta || needsGenreOrExtras)) entity else null
    }
    if (pendingTracks.isEmpty()) return@withContext

    val updatedBatch = ArrayList<TrackEntity>(32)
    val shortClipIdsToPrune = ArrayList<String>()

    for (track in pendingTracks) {
      yield()
      val uri = runCatching { Uri.parse(track.uriString) }.getOrNull() ?: continue
      val needsPictureExtraction = track.artworkPath.isNullOrBlank()
      val meta = runCatching {
        MetadataExtractor.extractAudioMetadata(
          context = context,
          uri = uri,
          fileName = track.fileName,
          existingArtworkPath = track.artworkPath,
          extractPicture = needsPictureExtraction
        )
      }.getOrNull() ?: continue

      val finalDur = if (meta.durationMs > 0L) meta.durationMs else track.durationMs
      if (effectiveMinMs > 0L &&
        track.folderId == MEDIASTORE_SOURCE_ID &&
        track.durationMs == 0L &&
        finalDur in 1L until effectiveMinMs
      ) {
        shortClipIdsToPrune.add(track.id)
        continue
      }

      val cleanBase = track.fileName.substringBeforeLast('.')
      val resolvedTitle = if (track.title == cleanBase && meta.title != cleanBase) meta.title else track.title
      val resolvedArtist = if (track.artist == "Unknown Artist" && meta.artist != "Unknown Artist") meta.artist else track.artist
      val resolvedAlbum = if (track.album == "Single / Unknown Album" && meta.album != "Single / Unknown Album") meta.album else track.album
      val resolvedGenre = if (track.genre == "Unclassified" && meta.genre != "Unclassified") meta.genre else track.genre
      val resolvedLyrics = meta.rawLyrics.ifBlank { track.rawLyrics }
      val resolvedArt = meta.artworkPath?.takeIf { it.isNotBlank() } ?: track.artworkPath

      persistEmbeddedMidiIfMissing(track.signature, meta)

      val changed = resolvedTitle != track.title ||
        resolvedArtist != track.artist ||
        resolvedAlbum != track.album ||
        resolvedGenre != track.genre ||
        finalDur != track.durationMs ||
        resolvedLyrics != track.rawLyrics ||
        resolvedArt != track.artworkPath

      if (changed) {
        updatedBatch.add(
          track.copy(
            title = resolvedTitle,
            artist = resolvedArtist,
            album = resolvedAlbum,
            genre = resolvedGenre,
            durationMs = finalDur,
            artworkPath = resolvedArt,
            rawLyrics = resolvedLyrics
          )
        )
      }

      if (updatedBatch.size >= 36) {
        dao.upsertTracks(updatedBatch.toList())
        updatedBatch.clear()
      }
    }

    if (updatedBatch.isNotEmpty()) {
      dao.upsertTracks(updatedBatch.toList())
    }
    if (shortClipIdsToPrune.isNotEmpty()) {
      dao.deleteTracksByIds(shortClipIdsToPrune)
    }
  }

  private fun collectDocumentFilesRecursive(
    dir: DocumentFile,
    folderId: String,
    currentFolderPath: String,
    depth: Int,
    filterNonMusicAudio: Boolean,
    skipNomediaFolders: Boolean,
    outAudio: MutableList<DiscoveredFolderAudio>,
    outLrc: MutableList<CachedLrcEntity>
  ) {
    if (depth > 6) return
    if (skipNomediaFolders && hasNomediaInDocumentDir(dir)) return
    val children = runCatching { dir.listFiles() }.getOrNull() ?: return
    for (entry in children) {
      val name = entry.name ?: continue
      if (name.startsWith(".")) continue
      if (entry.isDirectory) {
        val childPath = if (currentFolderPath.isBlank()) name else "$currentFolderPath/$name"
        collectDocumentFilesRecursive(
          dir = entry,
          folderId = folderId,
          currentFolderPath = childPath,
          depth = depth + 1,
          filterNonMusicAudio = filterNonMusicAudio,
          skipNomediaFolders = skipNomediaFolders,
          outAudio = outAudio,
          outLrc = outLrc
        )
      } else if (entry.isFile) {
        if (name.endsWith(".lrc", ignoreCase = true)) {
          val txt = readTextFromUri(entry.uri)
          if (txt.isNotBlank()) {
            outLrc.add(CachedLrcEntity(name.substringBeforeLast('.').lowercase(), txt))
          }
        } else if (isAudioFileName(name, entry.type)) {
          if (!filterNonMusicAudio || !shouldFilterNonMusicAudio(name, currentFolderPath, name.substringBeforeLast('.'))) {
            outAudio.add(DiscoveredFolderAudio(entry, name, folderId, currentFolderPath))
          }
        }
      }
    }
  }

  suspend fun backfillMissingFolderPathsIfNeeded() = withContext(Dispatchers.IO) {
    val allTracks = dao.getAllTracksOnce()
    val missing = allTracks.filter { it.folderPath.isBlank() }
    if (missing.isEmpty()) return@withContext

    val mediaStoreFolders = HashMap<Long, String>()
    if (hasAudioReadPermission(context) && missing.any { it.folderId == MEDIASTORE_SOURCE_ID }) {
      @Suppress("DEPRECATION")
      val proj = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
      }.toTypedArray()
      runCatching {
        context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, null, null, null)?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
          @Suppress("DEPRECATION")
          val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
          val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
          } else -1
          while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val rel = if (relCol >= 0) cursor.getString(relCol) else null
            val data = if (dataCol >= 0) cursor.getString(dataCol) else null
            mediaStoreFolders[id] = normalizeMediaStoreFolderPath(rel, data)
          }
        }
      }
    }

    val linkedFolderNames = dao.getLinkedFoldersOnce().associate { it.id to it.name }
    val updated = ArrayList<TrackEntity>(missing.size)

    for (track in missing) {
      val resolved = when {
        track.folderId == MEDIASTORE_SOURCE_ID -> {
          val mediaId = runCatching { ContentUris.parseId(Uri.parse(track.uriString)) }.getOrNull()
          (mediaId?.let { mediaStoreFolders[it] })?.ifBlank { "Device Audio" } ?: "Device Audio"
        }
        track.folderId != null -> {
          val docFolder = resolveDocumentUriFolderPath(Uri.parse(track.uriString))
          docFolder.ifBlank { linkedFolderNames[track.folderId]?.ifBlank { "Linked Folder" } ?: "Linked Folder" }
        }
        else -> {
          resolveDocumentUriFolderPath(Uri.parse(track.uriString)).ifBlank { "Imported Audio" }
        }
      }
      if (resolved.isNotBlank()) {
        updated.add(track.copy(folderPath = resolved))
      }
    }

    if (updated.isNotEmpty()) {
      dao.upsertTracks(updated)
    }
  }

  private fun resolveDocumentUriFolderPath(uri: Uri): String {
    val docId = runCatching {
      if (DocumentsContract.isDocumentUri(context, uri)) DocumentsContract.getDocumentId(uri) else null
    }.getOrNull()
    val fromDocId = extractDocumentFolderPath(docId)
    if (fromDocId.isNotBlank()) return fromDocId
    return extractDocumentFolderPath(uri.lastPathSegment)
  }

  suspend fun saveTrackMetadata(
    track: Track,
    newTitle: String,
    newArtist: String,
    newAlbum: String,
    newLyrics: String
  ) = withContext(Dispatchers.IO) {
    val updated = TrackEntity(
      id = track.id,
      signature = track.signature,
      uriString = track.uriString,
      fileName = track.fileName,
      title = newTitle.ifBlank { track.title },
      artist = newArtist.ifBlank { "Unknown Artist" },
      album = newAlbum.ifBlank { "Single / Unknown Album" },
      genre = track.genre,
      durationMs = track.durationMs,
      artworkPath = track.artworkPath,
      rawLyrics = newLyrics.trim(),
      addedAt = track.addedAt,
      fileSize = track.fileSize,
      folderId = track.folderId,
      folderPath = track.folderPath
    )
    dao.upsertTrack(updated)
    if (newLyrics.isNotBlank()) {
      dao.upsertCustomLyrics(CustomLyricsEntity(track.signature, newLyrics.trim(), System.currentTimeMillis()))
    } else {
      dao.deleteCustomLyrics(track.signature)
      val baseKey = track.fileName.substringBeforeLast('.').lowercase()
      dao.deleteCachedLrcByBaseKey(baseKey)
    }
  }

  suspend fun saveTrackCoverArtBytes(track: Track, imageBytes: ByteArray): String? = withContext(Dispatchers.IO) {
    val coversDir = File(context.filesDir, "custom_covers").apply { if (!exists()) mkdirs() }
    val safeKey = track.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48).ifBlank { "track" }
    val outFile = File(coversDir, "${safeKey}_${System.currentTimeMillis()}.jpg")
    val ok = runCatching {
      outFile.outputStream().use { it.write(imageBytes) }
      outFile.exists() && outFile.length() > 0L
    }.getOrDefault(false)
    if (!ok) {
      runCatching { outFile.delete() }
      return@withContext null
    }
    coversDir.listFiles()?.forEach { existing ->
      if (existing.name != outFile.name && existing.name.startsWith("${safeKey}_")) {
        runCatching { existing.delete() }
      }
    }
    val oldPath = track.artworkPath
    if (!oldPath.isNullOrBlank() && oldPath.startsWith(coversDir.absolutePath) && oldPath != outFile.absolutePath) {
      runCatching { File(oldPath).delete() }
    }
    val savedPath = outFile.absolutePath
    dao.updateTrackArtwork(track.id, savedPath)
    savedPath
  }

  suspend fun removeTrackLyrics(track: Track) = withContext(Dispatchers.IO) {
    dao.deleteCustomLyrics(track.signature)
    val baseKey = track.fileName.substringBeforeLast('.').lowercase()
    dao.deleteCachedLrcByBaseKey(baseKey)
    if (track.rawLyrics.isNotBlank()) {
      dao.upsertTrack(
        TrackEntity(
          id = track.id,
          signature = track.signature,
          uriString = track.uriString,
          fileName = track.fileName,
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = track.genre,
          durationMs = track.durationMs,
          artworkPath = track.artworkPath,
          rawLyrics = "",
          addedAt = track.addedAt,
          fileSize = track.fileSize,
          folderId = track.folderId,
          folderPath = track.folderPath
        )
      )
    }
  }

  suspend fun removeFolderAndContents(folderPathKey: String): FolderRemovalResult = withContext(Dispatchers.IO) {
    val allTracks = dao.getAllTracksOnce()
    val linkedFolders = dao.getLinkedFoldersOnce()
    val folderNamesById = linkedFolders.associate { it.id to it.name }

    val matching = allTracks.filter {
      com.example.viewmodel.resolveTrackFolderKey(it.toDomain(), folderNamesById) == folderPathKey
    }
    val matchingIdSet = matching.map { it.id }.toHashSet()
    val remaining = allTracks.filterNot { it.id in matchingIdSet }
    val remainingSignatures = remaining.map { it.signature }.toHashSet()
    val removedSignatures = matching.map { it.signature }.filterNot { it in remainingSignatures }.toHashSet()

    if (removedSignatures.isNotEmpty()) {
      val playlists = dao.getPlaylistsOnce()
      playlists.forEach { pl ->
        val existingSigs = pl.trackSignaturesJoined.split("\n").filter { it.isNotBlank() }
        val filteredSigs = existingSigs.filterNot { it in removedSignatures }
        if (filteredSigs.size != existingSigs.size) {
          dao.upsertPlaylist(
            pl.copy(trackSignaturesJoined = filteredSigs.joinToString("\n"))
          )
        }
      }

      val customMidiBySig = dao.getCustomMidiOnce().associateBy { it.trackSignature }
      for (sig in removedSignatures) {
        dao.removeFavorite(sig)
        dao.deleteCustomLyrics(sig)
        dao.deleteCustomMidi(sig)
        customMidiBySig[sig]?.let { runCatching { File(it.midiPath).delete() } }
      }
    }

    for (entity in matching) {
      if (entity.uriString.startsWith("file://")) {
        runCatching {
          val file = File(Uri.parse(entity.uriString).path ?: "")
          val parentName = file.parentFile?.name
          if (file.exists() && (parentName == "offline_audio" || parentName == "YouTube")) {
            file.delete()
          }
        }
      }
    }

    if (matching.isNotEmpty()) {
      matching.map { it.id }.chunked(400).forEach { chunk ->
        dao.deleteTracksByIds(chunk)
      }
    }

    val matchingFolderIds = matching.mapNotNull { it.folderId }.filter { it != MEDIASTORE_SOURCE_ID }.toSet()
    val remainingFolderIds = remaining.mapNotNull { it.folderId }.toSet()
    val foldersToUnlink = linkedFolders.filter { folder ->
      val folderRootMatch = folder.name == folderPathKey || folderPathKey == "Linked Folder"
      val hadTracksInFolder = folder.id in matchingFolderIds || folderRootMatch
      hadTracksInFolder && folder.id !in remainingFolderIds
    }
    val remainingTreeUris = linkedFolders
      .filter { candidate -> foldersToUnlink.none { it.id == candidate.id } }
      .map { it.treeUri }
      .toSet()

    foldersToUnlink.forEach { folder ->
      dao.deleteLinkedFolder(folder.id)
      if (folder.treeUri !in remainingTreeUris) {
        runCatching {
          context.contentResolver.releasePersistableUriPermission(
            Uri.parse(folder.treeUri),
            Intent.FLAG_GRANT_READ_URI_PERMISSION
          )
        }
      }
    }

    FolderRemovalResult(
      removedTrackIds = matching.map { it.id },
      unlinkedFolderIds = foldersToUnlink.map { it.id }
    )
  }

  suspend fun deleteTrack(track: Track) = withContext(Dispatchers.IO) {
    val existingMidi = dao.getCustomMidiOnce().find { it.trackSignature == track.signature }
    dao.deleteTrackById(track.id)
    dao.removeFavorite(track.signature)
    dao.deleteCustomLyrics(track.signature)
    dao.deleteCustomMidi(track.signature)
    existingMidi?.let { runCatching { File(it.midiPath).delete() } }
    // Remove from local offline audio cache if copied there
    if (track.uriString.startsWith("file://")) {
      runCatching {
        val file = File(Uri.parse(track.uriString).path ?: "")
        if (file.exists() && file.parentFile?.name == "offline_audio") {
          file.delete()
        }
      }
    }
  }

  suspend fun clearLibrary() = withContext(Dispatchers.IO) {
    dao.clearAllTracks()
    dao.clearAllCustomMidi()
    val audioDir = File(context.filesDir, "offline_audio")
    if (audioDir.exists()) audioDir.deleteRecursively()
    val midiDir = File(context.filesDir, "midi_attachments")
    if (midiDir.exists()) midiDir.deleteRecursively()
  }

  suspend fun toggleFavorite(trackSignature: String, currentlyFav: Boolean) = withContext(Dispatchers.IO) {
    if (currentlyFav) dao.removeFavorite(trackSignature)
    else dao.addFavorite(FavoriteEntity(trackSignature, System.currentTimeMillis()))
  }

  suspend fun createPlaylist(name: String, initialSignature: String? = null) = withContext(Dispatchers.IO) {
    val clean = name.trim()
    if (clean.isEmpty()) return@withContext
    val sigs = if (initialSignature != null) initialSignature else ""
    dao.upsertPlaylist(
      PlaylistEntity(
        id = "pl_${System.currentTimeMillis()}",
        name = clean,
        trackSignaturesJoined = sigs,
        createdAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun addTrackToPlaylist(playlist: Playlist, signature: String) = withContext(Dispatchers.IO) {
    if (playlist.trackSignatures.contains(signature)) return@withContext
    val next = (playlist.trackSignatures + signature).joinToString("\n")
    dao.upsertPlaylist(
      PlaylistEntity(playlist.id, playlist.name, next, playlist.createdAt)
    )
  }

  suspend fun removeTrackFromPlaylist(playlist: Playlist, signature: String) = withContext(Dispatchers.IO) {
    val next = playlist.trackSignatures.filterNot { it == signature }.joinToString("\n")
    dao.upsertPlaylist(
      PlaylistEntity(playlist.id, playlist.name, next, playlist.createdAt)
    )
  }

  suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
    dao.deletePlaylistById(playlistId)
  }

  suspend fun replacePlaylistsAndFavorites(
    playlists: List<Playlist>,
    favoriteSignatures: Set<String>
  ) = withContext(Dispatchers.IO) {
    dao.deleteAllPlaylists()
    playlists.forEach { pl ->
      dao.upsertPlaylist(
        PlaylistEntity(
          id = pl.id,
          name = pl.name,
          trackSignaturesJoined = pl.trackSignatures.joinToString("\n"),
          createdAt = pl.createdAt
        )
      )
    }
    dao.clearAllFavorites()
    val now = System.currentTimeMillis()
    favoriteSignatures.forEach { sig ->
      if (sig.isNotBlank()) {
        dao.addFavorite(FavoriteEntity(sig, now))
      }
    }
  }

  suspend fun saveCustomLyrics(trackSignature: String, rawLyrics: String) = withContext(Dispatchers.IO) {
    val trimmed = rawLyrics.trim()
    if (trimmed.isEmpty()) dao.deleteCustomLyrics(trackSignature)
    else dao.upsertCustomLyrics(CustomLyricsEntity(trackSignature, trimmed, System.currentTimeMillis()))
  }

  suspend fun readLrcFileFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
    readTextFromUri(uri)
  }

  suspend fun prepareMidiAttachment(uri: Uri, trackSignature: String): AttachedMidi? = withContext(Dispatchers.IO) {
    try {
      val displayName = resolveDisplayName(uri)?.takeIf { it.isNotBlank() } ?: "companion.mid"
      val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
      val parsed = MidiParser.parse(bytes) ?: return@withContext null
      val dir = File(context.filesDir, "midi_attachments").apply { if (!exists()) mkdirs() }
      val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      val outFile = File(dir, "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}_$safeName")
      FileOutputStream(outFile).use { it.write(bytes) }
      AttachedMidi(
        trackSignature = trackSignature,
        filePath = outFile.absolutePath,
        displayName = displayName,
        durationMs = parsed.durationMs,
        updatedAt = System.currentTimeMillis()
      )
    } catch (_: Exception) {
      null
    }
  }

  suspend fun applyMidiAttachment(trackSignature: String, pendingMidi: AttachedMidi?) = withContext(Dispatchers.IO) {
    val existing = dao.getCustomMidiOnce().find { it.trackSignature == trackSignature }
    if (pendingMidi == null) {
      dao.deleteCustomMidi(trackSignature)
      existing?.let { runCatching { File(it.midiPath).delete() } }
      return@withContext
    }
    if (existing != null && existing.midiPath != pendingMidi.filePath) {
      runCatching { File(existing.midiPath).delete() }
    }
    dao.upsertCustomMidi(
      CustomMidiEntity(
        trackSignature = trackSignature,
        midiPath = pendingMidi.filePath,
        displayName = pendingMidi.displayName,
        durationMs = pendingMidi.durationMs,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun deleteOrphanedMidiFile(filePath: String?) = withContext(Dispatchers.IO) {
    if (filePath.isNullOrBlank()) return@withContext
    runCatching {
      val file = File(filePath)
      if (file.exists() && file.parentFile?.name == "midi_attachments") {
        file.delete()
      }
    }
  }

  suspend fun importSoundFontToInternalStorage(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
    try {
      val size = resolveFileSize(uri)
      if (size > 128L * 1024L * 1024L) return@withContext null
      val displayName = resolveDisplayName(uri)?.takeIf { it.isNotBlank() } ?: "custom_soundfont.sf2"
      val dir = File(context.filesDir, "soundfonts").apply { if (!exists()) mkdirs() }
      val fileName = "sf2_${System.currentTimeMillis()}.sf2"
      val outFile = File(dir, fileName)
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output ->
          input.copyTo(output, bufferSize = 64 * 1024)
        }
      } ?: return@withContext null

      val header = ByteArray(12)
      val validHeader = outFile.inputStream().use { it.read(header) == 12 } &&
        SoundFontBank.isValidSoundFontHeader(header) &&
        outFile.length() <= 128L * 1024L * 1024L
      if (!validHeader) {
        outFile.delete()
        return@withContext null
      }
      deleteSoundFontsInternal(exceptFileName = fileName)
      outFile.absolutePath to displayName
    } catch (_: Exception) {
      null
    }
  }

  suspend fun deleteCustomSoundFont() = withContext(Dispatchers.IO) {
    deleteSoundFontsInternal(exceptFileName = null)
  }

  private fun deleteSoundFontsInternal(exceptFileName: String?) {
    val dir = File(context.filesDir, "soundfonts")
    if (!dir.exists()) return
    dir.listFiles()?.forEach { file ->
      if (file.name != exceptFileName) {
        runCatching { file.delete() }
      }
    }
  }

  suspend fun importLyricsFontToInternalStorage(uri: Uri): CustomLyricsFont? = withContext(Dispatchers.IO) {
    try {
      val size = resolveFileSize(uri)
      if (size > 24L * 1024L * 1024L) return@withContext null
      val rawName = resolveDisplayName(uri)?.takeIf { it.isNotBlank() } ?: "custom_font.ttf"
      val ext = rawName.substringAfterLast('.', "").lowercase()
      val safeExt = when (ext) {
        "otf" -> "otf"
        "ttc" -> "ttc"
        else -> "ttf"
      }
      val dir = File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }
      val id = "font_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
      val outFile = File(dir, "$id.$safeExt")
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output ->
          input.copyTo(output, bufferSize = 32 * 1024)
        }
      } ?: return@withContext null

      if (outFile.length() <= 12L || outFile.length() > 24L * 1024L * 1024L) {
        outFile.delete()
        return@withContext null
      }

      val header = ByteArray(4)
      val hasHeader = outFile.inputStream().use { it.read(header) == 4 }
      val validMagic = hasHeader && (
        (header[0] == 0x00.toByte() && header[1] == 0x01.toByte() && header[2] == 0x00.toByte() && header[3] == 0x00.toByte()) ||
          (header[0] == 'O'.code.toByte() && header[1] == 'T'.code.toByte() && header[2] == 'T'.code.toByte() && header[3] == 'O'.code.toByte()) ||
          (header[0] == 't'.code.toByte() && header[1] == 'r'.code.toByte() && header[2] == 'u'.code.toByte() && header[3] == 'e'.code.toByte()) ||
          (header[0] == 't'.code.toByte() && header[1] == 't'.code.toByte() && header[2] == 'c'.code.toByte() && header[3] == 'f'.code.toByte())
        )
      val typefaceValid = validMagic && runCatching {
        Typeface.createFromFile(outFile) != null
      }.getOrDefault(false)

      if (!typefaceValid) {
        outFile.delete()
        return@withContext null
      }

      val cleanDisplay = rawName
        .substringBeforeLast('.')
        .replace('_', ' ')
        .replace('-', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { "Custom Font" }

      CustomLyricsFont(
        id = id,
        name = cleanDisplay,
        filePath = outFile.absolutePath
      )
    } catch (_: Exception) {
      null
    }
  }

  suspend fun deleteLyricsFontFile(filePath: String) = withContext(Dispatchers.IO) {
    if (filePath.isBlank()) return@withContext
    runCatching {
      val fontsDir = File(context.filesDir, "fonts").canonicalFile
      val target = File(filePath).canonicalFile
      if (target.parentFile == fontsDir && target.exists()) {
        target.delete()
      }
    }
  }

  private suspend fun persistEmbeddedMidiIfMissing(trackSignature: String, meta: ExtractedMetadata) {
    val bytes = meta.embeddedMidiBytes ?: return
    if (!MidiParser.isValidMidiHeader(bytes)) return
    val alreadyAttached = dao.getCustomMidiOnce().any { it.trackSignature == trackSignature }
    if (alreadyAttached) return
    val parsed = MidiParser.parse(bytes) ?: return
    val displayName = meta.embeddedMidiName?.takeIf { it.isNotBlank() } ?: "companion.mid"
    val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val dir = File(context.filesDir, "midi_attachments").apply { if (!exists()) mkdirs() }
    val outFile = File(dir, "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}_$safeName")
    runCatching {
      FileOutputStream(outFile).use { it.write(bytes) }
      dao.upsertCustomMidi(
        CustomMidiEntity(
          trackSignature = trackSignature,
          midiPath = outFile.absolutePath,
          displayName = displayName,
          durationMs = parsed.durationMs,
          updatedAt = System.currentTimeMillis()
        )
      )
    }.onFailure {
      outFile.delete()
    }
  }

  suspend fun exportTrackCopy(
    draft: TrackExportDraft,
    destinationUri: Uri
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val midiBytes = draft.midi?.filePath
        ?.takeIf { it.isNotBlank() }
        ?.let { path -> File(path).takeIf { it.exists() && it.isFile }?.readBytes() }

      val sourceUri = Uri.parse(draft.track.uriString)
      val outStream = context.contentResolver.openOutputStream(destinationUri, "w")
        ?: context.contentResolver.openOutputStream(destinationUri)
        ?: error("Unable to open destination file for writing")

      val suggestion = outStream.use { output ->
        AudioExportPackager.exportToStream(
          draft = draft,
          midiBytes = midiBytes,
          openSourceStream = { context.contentResolver.openInputStream(sourceUri) },
          output = output,
          stagingDir = context.cacheDir
        )
      }
      resolveDisplayName(destinationUri)?.takeIf { it.isNotBlank() } ?: suggestion.suggestedFileName
    }
  }

  suspend fun copyImageToInternalStorage(uri: Uri, targetName: String): String? = withContext(Dispatchers.IO) {
    try {
      val dir = File(context.filesDir, "user_visuals").apply { if (!exists()) mkdirs() }
      val outFile = File(dir, targetName)
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output ->
          input.copyTo(output)
        }
      } ?: return@withContext null
      outFile.absolutePath
    } catch (_: Exception) {
      null
    }
  }

  suspend fun copyVideoToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
      val dir = File(context.filesDir, "user_visuals").apply { if (!exists()) mkdirs() }
      val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
      val displayName = resolveDisplayName(uri).orEmpty()
      val ext = when {
        mime.contains("webm") || displayName.endsWith(".webm", true) -> "webm"
        mime.contains("matroska") || displayName.endsWith(".mkv", true) -> "mkv"
        mime.contains("quicktime") || displayName.endsWith(".mov", true) -> "mov"
        mime.contains("3gpp") || displayName.endsWith(".3gp", true) -> "3gp"
        else -> "mp4"
      }
      val fileName = "custom_bg_video_${System.currentTimeMillis()}.$ext"
      val outFile = File(dir, fileName)
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { output ->
          input.copyTo(output, bufferSize = 64 * 1024)
        }
      } ?: return@withContext null
      deleteCustomBgVideosInternal(exceptFileName = fileName)
      outFile.absolutePath
    } catch (_: Exception) {
      null
    }
  }

  suspend fun deleteCustomBgVideos() = withContext(Dispatchers.IO) {
    deleteCustomBgVideosInternal(exceptFileName = null)
  }

  private fun deleteCustomBgVideosInternal(exceptFileName: String?) {
    val dir = File(context.filesDir, "user_visuals")
    if (!dir.exists()) return
    dir.listFiles()?.forEach { file ->
      if (file.name.startsWith("custom_bg_video_") && file.name != exceptFileName) {
        runCatching { file.delete() }
      }
    }
  }

  private fun copyAudioToOfflineCacheIfNeeded(uri: Uri, fileName: String): String? {
    // If persistable URI permission succeeds, we can play directly; if it's a transient picker URI, copy locally for guaranteed offline playback!
    val hasPersistable = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
    if (hasPersistable) return uri.toString()
    return try {
      val dir = File(context.filesDir, "offline_audio").apply { if (!exists()) mkdirs() }
      val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
      val target = File(dir, "${System.currentTimeMillis()}_$safeName")
      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(target).use { output ->
          input.copyTo(output)
        }
      } ?: return uri.toString()
      Uri.fromFile(target).toString()
    } catch (_: Exception) {
      uri.toString()
    }
  }

  private fun readTextFromUri(uri: Uri): String {
    return try {
      context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    } catch (_: Exception) {
      ""
    }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      } ?: uri.lastPathSegment?.substringAfterLast('/')
    } catch (_: Exception) {
      uri.lastPathSegment?.substringAfterLast('/')
    }
  }

  private fun resolveFileSize(uri: Uri): Long {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getLong(0) else 0L
      } ?: 0L
    } catch (_: Exception) {
      0L
    }
  }

  private fun isAudioFileName(name: String, mime: String?): Boolean {
    if (name.endsWith(".mid", true) || name.endsWith(".midi", true) || name.endsWith(".kar", true)) {
      return false
    }
    return (mime != null && mime.startsWith("audio/") && !mime.contains("midi", ignoreCase = true)) ||
      AUDIO_EXT_REGEX.containsMatchIn(name)
  }

  private fun buildSignature(title: String, artist: String, fileName: String): String =
    "${title.lowercase()}|${artist.lowercase()}|${fileName.lowercase()}"

  suspend fun upsertDownloadedYouTubeTrack(
    videoId: String,
    title: String,
    artist: String,
    album: String,
    durationMs: Long,
    uriString: String,
    fileName: String,
    fileSize: Long,
    artworkPath: String?,
    folderPath: String = "Music/artSie/music"
  ): Track = withContext(Dispatchers.IO) {
    val cleanTitle = title.ifBlank { fileName.substringBeforeLast('.') }
    val cleanArtist = artist.ifBlank { "YouTube Music" }
    val cleanAlbum = album.ifBlank { "artSie Music" }
    val sig = buildSignature(cleanTitle, cleanArtist, fileName)
    val now = System.currentTimeMillis()
    val entity = TrackEntity(
      id = "ytdl_$videoId",
      signature = sig,
      uriString = uriString,
      fileName = fileName,
      title = cleanTitle,
      artist = cleanArtist,
      album = cleanAlbum,
      genre = "YouTube",
      durationMs = durationMs.coerceAtLeast(0L),
      artworkPath = artworkPath,
      rawLyrics = "",
      addedAt = now,
      fileSize = fileSize.coerceAtLeast(0L),
      folderId = null,
      folderPath = folderPath
    )
    dao.upsertTracks(listOf(entity))
    entity.toDomain()
  }

  private fun TrackEntity.toDomain() = Track(
    id = id,
    signature = signature,
    uriString = uriString,
    fileName = fileName,
    title = title,
    artist = artist,
    album = album,
    genre = genre,
    durationMs = durationMs,
    artworkPath = artworkPath,
    rawLyrics = rawLyrics,
    addedAt = addedAt,
    fileSize = fileSize,
    folderId = folderId,
    folderPath = folderPath
  )
}
