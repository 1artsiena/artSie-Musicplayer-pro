package com.example.data.youtube

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.LocalLibraryRepository
import com.example.model.Track
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadStatus
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubeTrackItem
import com.example.util.NetworkTransportMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class YouTubeDownloadManager(
  private val context: Context,
  private val repository: LocalLibraryRepository,
  private val onTrackImported: (Track) -> Unit = {}
) {
  @OptIn(ExperimentalCoroutinesApi::class)
  private val downloadDispatcher = Dispatchers.IO.limitedParallelism(2)
  private val scope = CoroutineScope(SupervisorJob() + downloadDispatcher)

  private val _tasks = MutableStateFlow<Map<String, YouTubeDownloadTask>>(emptyMap())
  val tasks: StateFlow<Map<String, YouTubeDownloadTask>> = _tasks.asStateFlow()

  private data class PublishedAudioTarget(
    val uriString: String,
    val displayPath: String,
    val folderPath: String,
    val fileSize: Long
  )

  fun getDownloadFolderDisplayPath(): String = "Music/artSie/music"

  fun getDownloadsDirectory(): File {
    @Suppress("DEPRECATION")
    val publicMusic = runCatching {
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
    }.getOrNull()
    if (publicMusic != null) {
      val artSieMusic = File(publicMusic, "artSie/music")
      val created = artSieMusic.exists() || artSieMusic.mkdirs()
      if (created && artSieMusic.canWrite()) {
        return artSieMusic
      }
    }
    val appMusic = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
    return File(appMusic, "artSie/music").apply { if (!exists()) mkdirs() }
  }

  private fun getStagingDirectory(): File =
    File(context.cacheDir, "yt_dl_staging").apply { if (!exists()) mkdirs() }

  fun enqueueDownload(
    item: YouTubeTrackItem,
    quality: YouTubeAudioQuality,
    requireWifi: Boolean = false
  ): Boolean {
    if (requireWifi) {
      val monitor = NetworkTransportMonitor(context)
      val onWifi = monitor.isWifiConnected()
      monitor.unregister()
      if (!onWifi) {
        _tasks.update { map ->
          map + (
            item.videoId to YouTubeDownloadTask(
              videoId = item.videoId,
              title = item.title,
              artist = item.artist,
              thumbnailUrl = item.thumbnailUrl,
              quality = quality,
              status = YouTubeDownloadStatus.FAILED,
              errorMessage = "Wi-Fi required (Download over Wi-Fi only is enabled)"
            )
          )
        }
        return false
      }
    }
    val current = _tasks.value[item.videoId]
    if (current?.status == YouTubeDownloadStatus.QUEUED || current?.status == YouTubeDownloadStatus.DOWNLOADING) {
      return true
    }
    _tasks.update { map ->
      map + (
        item.videoId to YouTubeDownloadTask(
          videoId = item.videoId,
          title = item.title,
          artist = item.artist,
          thumbnailUrl = item.thumbnailUrl,
          quality = quality,
          status = YouTubeDownloadStatus.QUEUED
        )
      )
    }

    scope.launch {
      performDownload(item, quality)
    }
    return true
  }

  fun enqueueAll(
    items: List<YouTubeTrackItem>,
    quality: YouTubeAudioQuality,
    requireWifi: Boolean = false
  ): Int {
    var enqueued = 0
    for (item in items) {
      if (enqueueDownload(item, quality, requireWifi)) {
        enqueued++
      }
    }
    return enqueued
  }

  fun clearFinished() {
    _tasks.update { map ->
      map.filterValues {
        it.status == YouTubeDownloadStatus.QUEUED || it.status == YouTubeDownloadStatus.DOWNLOADING
      }
    }
  }

  private suspend fun performDownload(item: YouTubeTrackItem, quality: YouTubeAudioQuality) {
    updateTask(item.videoId) {
      it.copy(status = YouTubeDownloadStatus.DOWNLOADING, progressFraction = 0f, errorMessage = null)
    }

    var resolved = InnerTubeClient.resolveAudioStreamBlocking(
      videoId = item.videoId,
      quality = quality,
      fallbackTitle = item.title,
      fallbackArtist = item.artist
    )
    if (resolved == null) {
      updateTask(item.videoId) {
        it.copy(
          status = YouTubeDownloadStatus.FAILED,
          errorMessage = InnerTubeClient.getLastFailureReason(item.videoId) ?: "Unable to resolve audio stream"
        )
      }
      return
    }

    val safeStem = sanitizeFileStem(item.title.ifBlank { item.videoId })
    val fileName = "${safeStem}_${item.videoId}.${resolved.fileExtension}"
    val partFile = File(getStagingDirectory(), "$fileName.part")
    runCatching { if (partFile.exists()) partFile.delete() }

    val formatLabel = if (resolved.bitrateBps > 0) {
      "${resolved.codecLabel} ${resolved.bitrateBps / 1000}k"
    } else {
      resolved.codecLabel
    }

    updateTask(item.videoId) { it.copy(formatLabel = formatLabel) }

    var downloadedOk = downloadStreamWithProgress(
      url = resolved.url,
      userAgent = resolved.userAgent,
      headers = resolved.headers,
      expectedBytes = resolved.contentLength,
      targetPartFile = partFile,
      onProgress = { bytesDone, totalBytes ->
        val frac = if (totalBytes > 0L) (bytesDone.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
        updateTask(item.videoId) {
          it.copy(
            progressFraction = frac,
            bytesDownloaded = bytesDone,
            totalBytes = totalBytes
          )
        }
      }
    )

    if (!downloadedOk) {
      val failedUrl = resolved.url
      InnerTubeClient.reportStreamFailure(item.videoId, resolved)
      val retried = InnerTubeClient.resolveAudioStreamBlocking(
        videoId = item.videoId,
        quality = quality,
        excludedUrls = setOf(failedUrl),
        fallbackTitle = item.title,
        fallbackArtist = item.artist
      )
      if (retried != null) {
        resolved = retried
        runCatching { partFile.delete() }
        downloadedOk = downloadStreamWithProgress(
          url = retried.url,
          userAgent = retried.userAgent,
          headers = retried.headers,
          expectedBytes = retried.contentLength,
          targetPartFile = partFile,
          onProgress = { bytesDone, totalBytes ->
            val frac = if (totalBytes > 0L) (bytesDone.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            updateTask(item.videoId) {
              it.copy(
                progressFraction = frac,
                bytesDownloaded = bytesDone,
                totalBytes = totalBytes
              )
            }
          }
        )
      }
    }

    if (!downloadedOk || !partFile.exists() || partFile.length() <= 0L) {
      runCatching { partFile.delete() }
      updateTask(item.videoId) {
        it.copy(status = YouTubeDownloadStatus.FAILED, errorMessage = "Download interrupted")
      }
      return
    }

    val measuredDurationMs = extractDurationMs(partFile).takeIf { it > 0L }
      ?: resolved.approxDurationMs.takeIf { it > 0L }
      ?: item.durationMs

    val published = publishToArtSieMusicFolder(
      stagedFile = partFile,
      fileName = fileName,
      title = item.title,
      artist = item.artist,
      album = item.album.ifBlank { "artSie Music" },
      mimeType = resolveAudioMimeType(resolved.mimeType, resolved.fileExtension),
      durationMs = measuredDurationMs
    )
    runCatching { partFile.delete() }

    if (published == null) {
      updateTask(item.videoId) {
        it.copy(status = YouTubeDownloadStatus.FAILED, errorMessage = "Could not save to artSie/music folder")
      }
      return
    }

    val localArtPath = downloadThumbnailToInternal(item.videoId, item.thumbnailUrl)

    val importedTrack = repository.upsertDownloadedYouTubeTrack(
      videoId = item.videoId,
      title = item.title,
      artist = item.artist,
      album = item.album.ifBlank { "artSie Music" },
      durationMs = measuredDurationMs,
      uriString = published.uriString,
      fileName = fileName,
      fileSize = published.fileSize,
      artworkPath = localArtPath,
      folderPath = published.folderPath
    )

    updateTask(item.videoId) {
      it.copy(
        status = YouTubeDownloadStatus.COMPLETED,
        progressFraction = 1f,
        bytesDownloaded = published.fileSize,
        totalBytes = published.fileSize,
        savedFilePath = published.displayPath
      )
    }

    onTrackImported(importedTrack)
  }

  private fun publishToArtSieMusicFolder(
    stagedFile: File,
    fileName: String,
    title: String,
    artist: String,
    album: String,
    mimeType: String,
    durationMs: Long
  ): PublishedAudioTarget? {
    val fileSize = stagedFile.length().coerceAtLeast(0L)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val relativeFolder = "${Environment.DIRECTORY_MUSIC}/artSie/music"
      val mimeCandidates = listOf(mimeType, "audio/mp4").distinct()
      for (candidateMime in mimeCandidates) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
          put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
          put(MediaStore.Audio.Media.MIME_TYPE, candidateMime)
          put(MediaStore.Audio.Media.TITLE, title.ifBlank { fileName.substringBeforeLast('.') })
          put(MediaStore.Audio.Media.ARTIST, artist.ifBlank { "YouTube Music" })
          put(MediaStore.Audio.Media.ALBUM, album)
          if (durationMs > 0L) {
            put(MediaStore.Audio.Media.DURATION, durationMs)
          }
          put(MediaStore.Audio.Media.IS_MUSIC, 1)
          put(MediaStore.Audio.Media.RELATIVE_PATH, relativeFolder)
          put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val insertedUri = runCatching {
          resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: continue

        val copied = runCatching {
          FileInputStream(stagedFile).use { input ->
            resolver.openOutputStream(insertedUri)?.use { output ->
              input.copyTo(output)
            } ?: error("Null MediaStore output stream")
          }
          val publishValues = ContentValues().apply {
            put(MediaStore.Audio.Media.IS_PENDING, 0)
          }
          resolver.update(insertedUri, publishValues, null, null)
          true
        }.getOrElse {
          runCatching { resolver.delete(insertedUri, null, null) }
          false
        }

        if (copied) {
          return PublishedAudioTarget(
            uriString = insertedUri.toString(),
            displayPath = "$relativeFolder/$fileName",
            folderPath = relativeFolder,
            fileSize = fileSize
          )
        }
      }
    }

    return runCatching {
      val targetDir = getDownloadsDirectory()
      val finalFile = File(targetDir, fileName)
      if (finalFile.exists()) {
        finalFile.delete()
      }
      stagedFile.copyTo(finalFile, overwrite = true)
      PublishedAudioTarget(
        uriString = Uri.fromFile(finalFile).toString(),
        displayPath = finalFile.absolutePath,
        folderPath = "Music/artSie/music",
        fileSize = finalFile.length()
      )
    }.getOrNull()
  }

  private fun resolveAudioMimeType(rawMime: String, ext: String): String {
    val clean = rawMime.substringBefore(';').trim().lowercase()
    if (clean.startsWith("audio/")) return clean
    return when (ext.lowercase()) {
      "m4a", "mp4" -> "audio/mp4"
      "webm" -> "audio/webm"
      "opus", "ogg" -> "audio/ogg"
      "mp3" -> "audio/mpeg"
      else -> "audio/mp4"
    }
  }

  private fun downloadStreamWithProgress(
    url: String,
    userAgent: String,
    headers: Map<String, String>,
    expectedBytes: Long,
    targetPartFile: File,
    onProgress: (Long, Long) -> Unit
  ): Boolean {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", userAgent)
        for ((k, v) in headers) {
          setRequestProperty(k, v)
        }
      }
      val code = conn.responseCode
      if (code !in 200..299) return false

      val contentLen = conn.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
      var copied = 0L
      var lastEmitMs = 0L
      val buffer = ByteArray(16 * 1024)

      conn.inputStream.use { input ->
        FileOutputStream(targetPartFile).use { output ->
          while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            copied += read
            val now = System.currentTimeMillis()
            if (now - lastEmitMs >= 150L) {
              lastEmitMs = now
              onProgress(copied, contentLen)
            }
          }
          output.flush()
        }
      }
      onProgress(copied, if (contentLen > 0L) contentLen else copied)
      true
    } catch (_: Throwable) {
      false
    } finally {
      conn?.disconnect()
    }
  }

  private fun downloadThumbnailToInternal(videoId: String, thumbUrl: String): String? {
    if (thumbUrl.isBlank()) return null
    val artDir = File(context.filesDir, "yt_artwork").apply { if (!exists()) mkdirs() }
    val target = File(artDir, "$videoId.jpg")
    if (target.exists() && target.length() > 0L) return target.absolutePath

    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(thumbUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 10_000
        instanceFollowRedirects = true
      }
      if (conn.responseCode !in 200..299) return null
      conn.inputStream.use { input ->
        FileOutputStream(target).use { output ->
          input.copyTo(output)
        }
      }
      if (target.exists() && target.length() > 0L) target.absolutePath else null
    } catch (_: Throwable) {
      runCatching { target.delete() }
      null
    } finally {
      conn?.disconnect()
    }
  }

  private fun extractDurationMs(file: File): Long {
    val mmr = MediaMetadataRetriever()
    return try {
      mmr.setDataSource(file.absolutePath)
      mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Throwable) {
      0L
    } finally {
      runCatching { mmr.release() }
    }
  }

  private fun updateTask(videoId: String, transform: (YouTubeDownloadTask) -> YouTubeDownloadTask) {
    _tasks.update { map ->
      val current = map[videoId] ?: return@update map
      map + (videoId to transform(current))
    }
  }

  private fun sanitizeFileStem(raw: String): String {
    val clean = raw
      .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
      .replace(Regex("\\s+"), "_")
      .trim('_')
    return clean.take(48).ifBlank { "youtube_audio" }
  }
}
