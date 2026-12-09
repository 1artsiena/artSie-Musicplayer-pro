package com.example.data.youtube

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import com.example.data.local.LocalLibraryRepository
import com.example.model.Track
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadStatus
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubeTrackItem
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

  fun getDownloadsDirectory(): File {
    val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
    return File(base, "YouTube").apply { if (!exists()) mkdirs() }
  }

  fun enqueueDownload(item: YouTubeTrackItem, quality: YouTubeAudioQuality) {
    val current = _tasks.value[item.videoId]
    if (current?.status == YouTubeDownloadStatus.QUEUED || current?.status == YouTubeDownloadStatus.DOWNLOADING) {
      return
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
  }

  fun enqueueAll(items: List<YouTubeTrackItem>, quality: YouTubeAudioQuality) {
    for (item in items) {
      enqueueDownload(item, quality)
    }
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

    var resolved = InnerTubeClient.resolveAudioStreamBlocking(item.videoId, quality)
    if (resolved == null) {
      updateTask(item.videoId) {
        it.copy(
          status = YouTubeDownloadStatus.FAILED,
          errorMessage = InnerTubeClient.getLastFailureReason(item.videoId) ?: "Unable to resolve audio stream"
        )
      }
      return
    }

    val dir = getDownloadsDirectory()
    val safeStem = sanitizeFileStem(item.title.ifBlank { item.videoId })
    val fileName = "${safeStem}_${item.videoId}.${resolved.fileExtension}"
    val finalFile = File(dir, fileName)
    val partFile = File(dir, "$fileName.part")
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
      InnerTubeClient.invalidateStream(item.videoId)
      val retried = InnerTubeClient.resolveAudioStreamBlocking(
        videoId = item.videoId,
        quality = quality,
        excludedUrls = setOf(failedUrl)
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

    if (finalFile.exists()) {
      runCatching { finalFile.delete() }
    }
    if (!partFile.renameTo(finalFile)) {
      partFile.copyTo(finalFile, overwrite = true)
      runCatching { partFile.delete() }
    }

    val localArtPath = downloadThumbnailToInternal(item.videoId, item.thumbnailUrl)
    val measuredDurationMs = extractDurationMs(finalFile).takeIf { it > 0L }
      ?: resolved.approxDurationMs.takeIf { it > 0L }
      ?: item.durationMs

    val importedTrack = repository.upsertDownloadedYouTubeTrack(
      videoId = item.videoId,
      title = item.title,
      artist = item.artist,
      album = item.album.ifBlank { "YouTube Downloads" },
      durationMs = measuredDurationMs,
      file = finalFile,
      artworkPath = localArtPath
    )

    updateTask(item.videoId) {
      it.copy(
        status = YouTubeDownloadStatus.COMPLETED,
        progressFraction = 1f,
        bytesDownloaded = finalFile.length(),
        totalBytes = finalFile.length(),
        savedFilePath = finalFile.absolutePath
      )
    }

    onTrackImported(importedTrack)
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
