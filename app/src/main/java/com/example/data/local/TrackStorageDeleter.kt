package com.example.data.local

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.model.Track
import com.example.util.DiagnosticLogBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class TrackStorageDeleteResult {
  data object Deleted : TrackStorageDeleteResult()
  data class NeedsUserConfirmation(val intentSender: IntentSender) : TrackStorageDeleteResult()
  data object OnlineStreamNotLocal : TrackStorageDeleteResult()
  data class Failed(val reason: String) : TrackStorageDeleteResult()
}

object TrackStorageDeleter {
  suspend fun deleteFromDevice(context: Context, track: Track): TrackStorageDeleteResult =
    withContext(Dispatchers.IO) {
      val uriStr = track.uriString.trim()
      if (uriStr.startsWith("yt://")) {
        return@withContext TrackStorageDeleteResult.OnlineStreamNotLocal
      }

      if (uriStr.startsWith("file://") || uriStr.startsWith("/")) {
        val rawPath = if (uriStr.startsWith("file://")) Uri.parse(uriStr).path.orEmpty() else uriStr
        val file = File(rawPath)
        val deleted = if (!file.exists()) true else runCatching { file.delete() }.getOrDefault(false)
        return@withContext if (deleted) {
          DiagnosticLogBuffer.log("StorageDelete", "Deleted local file: $rawPath")
          TrackStorageDeleteResult.Deleted
        } else {
          DiagnosticLogBuffer.log("StorageDelete", "Failed deleting local file: $rawPath")
          TrackStorageDeleteResult.Failed("Could not delete file on device storage")
        }
      }

      val uri = runCatching { Uri.parse(uriStr) }.getOrNull()
        ?: return@withContext TrackStorageDeleteResult.Failed("Invalid audio URI")
      val resolver = context.contentResolver

      // SAF Document URI (from linked folders or file picker)
      val isDocumentUri = runCatching { DocumentsContract.isDocumentUri(context, uri) }.getOrDefault(false)
      if (isDocumentUri && uri.authority != MediaStore.AUTHORITY) {
        val deletedDoc = runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
        if (deletedDoc) {
          DiagnosticLogBuffer.log("StorageDelete", "Deleted SAF document: $uriStr")
          return@withContext TrackStorageDeleteResult.Deleted
        }
      }

      // Direct ContentResolver delete (works for app-owned media or writable providers)
      try {
        val rows = resolver.delete(uri, null, null)
        if (rows > 0) {
          DiagnosticLogBuffer.log("StorageDelete", "Deleted MediaStore item ($rows rows): $uriStr")
          return@withContext TrackStorageDeleteResult.Deleted
        }
      } catch (rse: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && rse is RecoverableSecurityException) {
          DiagnosticLogBuffer.log("StorageDelete", "RecoverableSecurityException requesting user confirm: $uriStr")
          return@withContext TrackStorageDeleteResult.NeedsUserConfirmation(
            rse.userAction.actionIntent.intentSender
          )
        }
      } catch (_: Throwable) {
      }

      // Android 11+ (API 30+): request system confirmation dialog via MediaStore.createDeleteRequest
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY) {
        val pendingIntent = runCatching {
          MediaStore.createDeleteRequest(resolver, listOf(uri))
        }.getOrNull()
        if (pendingIntent != null) {
          DiagnosticLogBuffer.log("StorageDelete", "Launching MediaStore.createDeleteRequest for $uriStr")
          return@withContext TrackStorageDeleteResult.NeedsUserConfirmation(pendingIntent.intentSender)
        }
      }

      DiagnosticLogBuffer.log("StorageDelete", "Storage provider rejected delete for $uriStr")
      TrackStorageDeleteResult.Failed("Android storage provider prevented deleting this file")
    }
}
