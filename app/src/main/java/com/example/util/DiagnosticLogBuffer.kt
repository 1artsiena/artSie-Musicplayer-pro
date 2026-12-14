package com.example.util

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.BuildConfig
import com.example.model.AttachedMidi
import com.example.model.BitPerfectStatus
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.viewmodel.ActiveLyricsSourceMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

data class DiagnosticLogEntry(
  val timestampMs: Long,
  val tag: String,
  val message: String
)

object DiagnosticLogBuffer {
  private const val MAX_ENTRIES = 180
  private val lock = Any()
  private val entries = ArrayDeque<DiagnosticLogEntry>(MAX_ENTRIES)

  fun log(tag: String, message: String, timestampMs: Long = System.currentTimeMillis()) {
    val cleanTag = tag.trim().ifEmpty { "App" }
    val cleanMsg = message.trim()
    if (cleanMsg.isEmpty()) return
    synchronized(lock) {
      if (entries.size >= MAX_ENTRIES) {
        entries.removeFirst()
      }
      entries.addLast(DiagnosticLogEntry(timestampMs, cleanTag, cleanMsg))
    }
  }

  fun snapshot(): List<DiagnosticLogEntry> = synchronized(lock) {
    entries.toList()
  }

  fun clearForTest() = synchronized(lock) {
    entries.clear()
  }
}

data class DiagnosticReportSnapshot(
  val appName: String,
  val appVersion: String,
  val packageId: String,
  val androidRelease: String,
  val sdkInt: Int,
  val deviceModel: String,
  val libraryTrackCount: Int,
  val playlistCount: Int,
  val favoriteCount: Int,
  val track: Track?,
  val playbackState: PlaybackUiState,
  val bitPerfectStatus: BitPerfectStatus,
  val lyricsMeta: ActiveLyricsSourceMeta,
  val lyricsOffsetMs: Long,
  val lyricsLineCount: Int,
  val logs: List<DiagnosticLogEntry>,
  val generatedAtMs: Long = System.currentTimeMillis()
)

object DiagnosticLogFormatter {
  private val timeFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
      SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
  }
  private val fullDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
      SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
  }

  fun formatOffsetSeconds(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    val sign = if (offsetMs > 0L) "+" else if (offsetMs < 0L) "-" else ""
    val absSec = kotlin.math.abs(sec)
    return String.format(Locale.US, "%s%.1fs", sign, absSec)
  }

  fun buildReport(snapshot: DiagnosticReportSnapshot): String {
    val sb = StringBuilder(1024)
    val generatedStr = fullDateFormat.get()!!.format(Date(snapshot.generatedAtMs))
    sb.appendLine("=== ${snapshot.appName} Diagnostic Log ===")
    sb.appendLine("Generated: $generatedStr")
    sb.appendLine("App: ${snapshot.appVersion} (${snapshot.packageId})")
    sb.appendLine("Device: ${snapshot.deviceModel} | Android ${snapshot.androidRelease} (API ${snapshot.sdkInt})")
    sb.appendLine("Library: ${snapshot.libraryTrackCount} tracks | ${snapshot.playlistCount} playlists | ${snapshot.favoriteCount} favorites")
    sb.appendLine()
    sb.appendLine("--- Playback & Audio ---")
    val pb = snapshot.playbackState
    val bp = snapshot.bitPerfectStatus
    sb.appendLine("Playing: ${pb.isPlaying} | Buffering: ${pb.isBuffering} | Source: ${pb.activeSource.name}")
    sb.appendLine("Position: ${pb.currentPositionMs}ms / ${pb.durationMs}ms | Speed: ${pb.playbackSpeed}x | Volume: ${(pb.volume * 100).toInt()}%")
    sb.appendLine("Queue: ${pb.queueTrackIds.size} total | UpNext: ${pb.upNextTrackIds.size} | Shuffle: ${pb.shuffleEnabled} | Repeat: ${pb.repeatMode.name}")
    sb.appendLine("Bit-Perfect USB: enabled=${bp.preferenceEnabled}, active=${bp.isBitPerfectActive}, device=${bp.usbDeviceName.ifBlank { "None" }}, rate=${bp.sampleRateHz}Hz/${bp.bitDepthLabel.ifBlank { "?" }}")
    sb.appendLine()
    sb.appendLine("--- Current Track ---")
    val t = snapshot.track
    if (t == null) {
      sb.appendLine("Track: <none>")
    } else {
      sb.appendLine("Title: ${t.title}")
      sb.appendLine("Artist: ${t.artist}")
      sb.appendLine("Album: ${t.album.ifBlank { "—" }}")
      sb.appendLine("File: ${t.fileName} (${t.id})")
      sb.appendLine("URI: ${t.uriString}")
      sb.appendLine("Folder: ${t.folderPath.ifBlank { t.folderId ?: "—" }}")
      sb.appendLine("Lyrics: source=${snapshot.lyricsMeta.sourceLabel.ifBlank { "None" }}, lines=${snapshot.lyricsLineCount}, synced=${snapshot.lyricsMeta.isSynced}, wordSynced=${snapshot.lyricsMeta.isWordSynced}, offset=${formatOffsetSeconds(snapshot.lyricsOffsetMs)} (${snapshot.lyricsOffsetMs}ms)")
      sb.appendLine("MIDI Attached: ${pb.hasMidiAttachment} (${pb.attachedMidiName.ifBlank { "None" }})")
    }
    sb.appendLine()
    sb.appendLine("--- Recent Events (${snapshot.logs.size}) ---")
    if (snapshot.logs.isEmpty()) {
      sb.appendLine("(No events recorded yet)")
    } else {
      val fmt = timeFormat.get()!!
      snapshot.logs.forEach { entry ->
        val ts = fmt.format(Date(entry.timestampMs))
        sb.appendLine("[$ts] [${entry.tag}] ${entry.message}")
      }
    }
    return sb.toString().trimEnd()
  }

  fun buildDefaultSnapshot(
    libraryTrackCount: Int,
    playlistCount: Int,
    favoriteCount: Int,
    track: Track?,
    playbackState: PlaybackUiState,
    bitPerfectStatus: BitPerfectStatus,
    lyricsMeta: ActiveLyricsSourceMeta,
    lyricsOffsetMs: Long,
    lyricsLineCount: Int
  ): DiagnosticReportSnapshot {
    val model = listOfNotNull(
      Build.MANUFACTURER?.takeIf { it.isNotBlank() },
      Build.MODEL?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { "Android Device" }
    return DiagnosticReportSnapshot(
      appName = "artSie Music pro",
      appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
      packageId = BuildConfig.APPLICATION_ID,
      androidRelease = Build.VERSION.RELEASE ?: "?",
      sdkInt = Build.VERSION.SDK_INT,
      deviceModel = model,
      libraryTrackCount = libraryTrackCount,
      playlistCount = playlistCount,
      favoriteCount = favoriteCount,
      track = track,
      playbackState = playbackState,
      bitPerfectStatus = bitPerfectStatus,
      lyricsMeta = lyricsMeta,
      lyricsOffsetMs = lyricsOffsetMs,
      lyricsLineCount = lyricsLineCount,
      logs = DiagnosticLogBuffer.snapshot()
    )
  }
}

data class AudioFileTechInfo(
  val formatLabel: String = "",
  val codecLabel: String = "",
  val sampleRateHz: Int = 0,
  val channelCount: Int = 0,
  val bitrateBps: Int = 0,
  val fileSizeBytes: Long = -1L,
  val localDisplayPath: String = ""
)

object AudioTechInspector {
  suspend fun inspect(context: Context, track: Track, attachedMidi: AttachedMidi? = null): AudioFileTechInfo =
    withContext(Dispatchers.IO) {
      val ext = track.fileName.substringAfterLast('.', "").uppercase(Locale.US)
      if (track.uriString.startsWith("yt://")) {
        return@withContext AudioFileTechInfo(
          formatLabel = "Online Stream (YouTube)",
          codecLabel = "Adaptive Audio",
          localDisplayPath = track.uriString
        )
      }

      val uri = runCatching { Uri.parse(track.uriString) }.getOrNull()
      var fileSize = -1L
      var displayPath = track.uriString

      if (track.uriString.startsWith("file://")) {
        val f = File(uri?.path.orEmpty())
        if (f.exists()) {
          fileSize = f.length()
          displayPath = f.absolutePath
        }
      } else if (uri != null) {
        runCatching {
          context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
              val idx = c.getColumnIndex(OpenableColumns.SIZE)
              if (idx >= 0 && !c.isNull(idx)) {
                fileSize = c.getLong(idx)
              }
            }
          }
        }
        if (track.folderPath.isNotBlank()) {
          displayPath = "${track.folderPath}/${track.fileName}"
        }
      }

      var mime = ""
      var sampleRate = 0
      var channels = 0
      var bitrate = 0

      val extractor = MediaExtractor()
      try {
        if (track.uriString.startsWith("file://")) {
          val p = uri?.path.orEmpty()
          if (p.isNotBlank()) extractor.setDataSource(p)
        } else if (uri != null) {
          extractor.setDataSource(context, uri, null)
        }
        for (i in 0 until extractor.trackCount) {
          val format = extractor.getTrackFormat(i)
          val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
          if (trackMime.startsWith("audio/")) {
            mime = trackMime
            if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
              sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            }
            if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
              channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            }
            if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
              bitrate = format.getInteger(MediaFormat.KEY_BIT_RATE)
            }
            break
          }
        }
      } catch (_: Throwable) {
      } finally {
        runCatching { extractor.release() }
      }

      if (bitrate <= 0 || mime.isBlank()) {
        val mmr = MediaMetadataRetriever()
        try {
          if (track.uriString.startsWith("file://")) {
            val p = uri?.path.orEmpty()
            if (p.isNotBlank()) mmr.setDataSource(p)
          } else if (uri != null) {
            mmr.setDataSource(context, uri)
          }
          if (bitrate <= 0) {
            bitrate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
          }
          if (sampleRate <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            sampleRate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
          }
          if (mime.isBlank()) {
            mime = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
          }
        } catch (_: Throwable) {
        } finally {
          runCatching { mmr.release() }
        }
      }

      val cleanFormat = listOfNotNull(
        ext.takeIf { it.isNotBlank() },
        mime.takeIf { it.isNotBlank() }
      ).joinToString(" • ").ifBlank { "Local Audio" }

      AudioFileTechInfo(
        formatLabel = cleanFormat,
        codecLabel = mime.substringAfter('/', "").uppercase(Locale.US),
        sampleRateHz = sampleRate,
        channelCount = channels,
        bitrateBps = bitrate,
        fileSizeBytes = fileSize,
        localDisplayPath = displayPath
      )
    }
}

object AudioTechSummaryCache {
  private val cache = LruCache<String, AudioFileTechInfo>(128)

  fun get(key: String): AudioFileTechInfo? = cache.get(key)

  fun put(key: String, info: AudioFileTechInfo) {
    cache.put(key, info)
  }

  fun formatSpecLine(
    info: AudioFileTechInfo?,
    track: Track?,
    bitPerfectStatus: BitPerfectStatus = BitPerfectStatus()
  ): String {
    if (track == null) return ""
    val parts = mutableListOf<String>()
    val ext = track.fileName.substringAfterLast('.', "").uppercase(Locale.US)
    val formatToken = info?.formatLabel
      ?.substringBefore(" • ")
      ?.trim()
      ?.takeIf { it.isNotBlank() && it != "Local Audio" }
      ?: ext.takeIf { it.isNotBlank() }
      ?: info?.codecLabel?.takeIf { it.isNotBlank() }
    if (!formatToken.isNullOrBlank()) {
      parts += formatToken
    }
    val srHz = when {
      bitPerfectStatus.isBitPerfectActive && bitPerfectStatus.sampleRateHz > 0 -> bitPerfectStatus.sampleRateHz
      (info?.sampleRateHz ?: 0) > 0 -> info!!.sampleRateHz
      else -> 0
    }
    if (srHz > 0) {
      val kHz = srHz / 1000.0
      val formattedSr = if (srHz % 1000 == 0) {
        "${srHz / 1000} kHz"
      } else {
        String.format(Locale.US, "%.1f kHz", kHz)
      }
      parts += formattedSr
    }
    if (bitPerfectStatus.isBitPerfectActive && bitPerfectStatus.bitDepthLabel.isNotBlank()) {
      parts += bitPerfectStatus.bitDepthLabel
    } else if ((info?.bitrateBps ?: 0) > 0) {
      val kbps = (info!!.bitrateBps / 1000).coerceAtLeast(1)
      parts += "$kbps kbps"
    }
    val ch = info?.channelCount ?: 0
    when {
      ch == 1 -> parts += "Mono"
      ch == 2 -> parts += "Stereo"
      ch > 2 -> parts += "${ch}ch"
    }
    return parts.joinToString(" • ")
  }
}
