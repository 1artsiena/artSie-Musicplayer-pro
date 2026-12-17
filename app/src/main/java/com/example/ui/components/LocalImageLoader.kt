package com.example.ui.components

import android.content.ComponentCallbacks2
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.roundToInt

internal const val MEDIASTORE_THUMB_PREFIX = "msthumb://"

internal fun calculatePowerOfTwoSampleSize(
  srcWidth: Int,
  srcHeight: Int,
  targetPx: Int
): Int {
  if (srcWidth <= 0 || srcHeight <= 0 || targetPx <= 0) return 1
  var inSampleSize = 1
  val maxDim = maxOf(srcWidth, srcHeight)
  val maxAllowed = (targetPx * 1.45f).roundToInt().coerceAtLeast(targetPx)
  while ((maxDim / inSampleSize) > maxAllowed) {
    inSampleSize *= 2
  }
  return inSampleSize.coerceAtLeast(1)
}

internal fun normalizeImageCacheKey(
  source: Any,
  targetPx: Int,
  allowRgb565: Boolean
): String {
  val prefix = when (source) {
    is Int -> "res:$source"
    is File -> "file:${source.absolutePath}:${source.lastModified()}:${source.length()}"
    is Uri -> "uri:$source"
    else -> "any:$source"
  }
  return "$prefix|px=$targetPx|565=$allowRgb565"
}

/**
 * Main-thread-safe cache key that avoids synchronous File.lastModified()/length() stat() syscalls
 * during Compose LazyColumn scrolling.
 */
internal fun fastUiImageCacheKey(
  source: Any,
  targetPx: Int,
  allowRgb565: Boolean
): String {
  val prefix = when (source) {
    is Int -> "res:$source"
    is File -> "file:${source.absolutePath}"
    is Uri -> "uri:$source"
    else -> "any:$source"
  }
  return "$prefix|px=$targetPx|565=$allowRgb565"
}

object LocalBitmapCache {
  private val maxCacheKb: Int =
    ((Runtime.getRuntime().maxMemory() / 1024L) / 7L)
      .toInt()
      .coerceIn(12 * 1024, 48 * 1024)

  private val prefixIndex = java.util.concurrent.ConcurrentHashMap<String, String>(256)

  private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
    override fun sizeOf(key: String, value: ImageBitmap): Int {
      val bytes = value.width.toLong() * value.height.toLong() * 4L
      return (bytes / 1024L).toInt().coerceAtLeast(1)
    }

    override fun entryRemoved(
      evicted: Boolean,
      key: String,
      oldValue: ImageBitmap,
      newValue: ImageBitmap?
    ) {
      if (newValue == null) {
        val prefix = key.substringBefore("|px=")
        prefixIndex.remove(prefix, key)
      }
    }
  }

  private val missingThumbCache = LruCache<String, Boolean>(2048)

  fun get(key: String): ImageBitmap? = cache.get(key)

  fun findAnyForSourcePrefix(sourcePrefix: String): ImageBitmap? {
    val indexedKey = prefixIndex[sourcePrefix] ?: return null
    val bmp = cache.get(indexedKey)
    if (bmp == null) {
      prefixIndex.remove(sourcePrefix, indexedKey)
    }
    return bmp
  }

  fun put(key: String, bitmap: ImageBitmap) {
    missingThumbCache.remove(key)
    val prefix = key.substringBefore("|px=")
    val existingKey = prefixIndex[prefix]
    val existingBmp = existingKey?.let { cache.get(it) }
    if (existingBmp == null || bitmap.width >= existingBmp.width) {
      prefixIndex[prefix] = key
    }
    cache.put(key, bitmap)
  }

  fun isKnownMissing(key: String): Boolean = missingThumbCache.get(key) == true

  fun markMissing(key: String) {
    missingThumbCache.put(key, true)
  }

  fun evictSource(rawSource: String?) {
    val clean = rawSource?.trim()?.takeIf { it.isNotEmpty() } ?: return
    val prefixes = listOf("any:$clean", "file:$clean", "uri:$clean")
    val snapshotKeys = cache.snapshot().keys.toList()
    for (key in snapshotKeys) {
      val keyPrefix = key.substringBefore("|px=")
      if (prefixes.any { p -> keyPrefix == p || keyPrefix.startsWith("$p:") }) {
        cache.remove(key)
        prefixIndex.remove(keyPrefix, key)
      }
    }
    prefixes.forEach { prefixIndex.remove(it) }
    val missingKeys = missingThumbCache.snapshot().keys.toList()
    for (key in missingKeys) {
      val keyPrefix = key.substringBefore("|px=")
      if (prefixes.any { p -> keyPrefix == p || keyPrefix.startsWith("$p:") }) {
        missingThumbCache.remove(key)
      }
    }
  }

  @Suppress("DEPRECATION")
  fun onTrimMemory(level: Int) {
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
        cache.evictAll()
        prefixIndex.clear()
        missingThumbCache.evictAll()
      }
      level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.trimToSize(maxCacheKb / 2)
    }
  }

  fun clear() {
    cache.evictAll()
    prefixIndex.clear()
    missingThumbCache.evictAll()
  }
}

private fun resolveImageModel(rawPath: String?): Any? {
  val clean = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  return when {
    clean.startsWith(MEDIASTORE_THUMB_PREFIX) -> clean
    clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
    clean.startsWith("content://") || clean.startsWith("file://") || clean.startsWith("android.resource://") ->
      Uri.parse(clean)
    else -> File(clean)
  }
}

suspend fun prewarmCoverArtBitmap(
  context: Context,
  artworkPath: String?,
  targetSizePx: Int = 1440,
  highQuality: Boolean = true,
  allowNetworkFetch: Boolean = false
) {
  val model = resolveImageModel(artworkPath) ?: return
  val allowRgb565 = !highQuality
  val cacheKey = fastUiImageCacheKey(model, targetSizePx, allowRgb565)
  if (LocalBitmapCache.get(cacheKey) != null) return
  if (model is File && LocalBitmapCache.isKnownMissing(cacheKey)) return
  withContext(localImageDecodeDispatcher) {
    val exactKey = if (model is File) {
      normalizeImageCacheKey(model, targetSizePx, allowRgb565)
    } else {
      cacheKey
    }
    val hit = LocalBitmapCache.get(cacheKey) ?: if (exactKey != cacheKey) LocalBitmapCache.get(exactKey) else null
    if (hit != null) return@withContext
    val decoded = decodeSampledImageBitmap(
      context = context,
      source = model,
      targetPx = targetSizePx,
      allowRgb565 = allowRgb565,
      allowNetworkFetch = allowNetworkFetch
    )
    if (decoded != null) {
      LocalBitmapCache.put(cacheKey, decoded)
      if (exactKey != cacheKey) LocalBitmapCache.put(exactKey, decoded)
    } else if (model is File && !model.exists()) {
      LocalBitmapCache.markMissing(cacheKey)
    }
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
private val localImageDecodeDispatcher = Dispatchers.IO.limitedParallelism(4)

@Composable
fun LocalAsyncImage(
  model: Any?,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  contentScale: ContentScale = ContentScale.Crop,
  targetSizePx: Int = 640,
  allowRgb565: Boolean = true,
  filterQuality: FilterQuality = if (allowRgb565) FilterQuality.Low else FilterQuality.High,
  crossfade: Boolean = false,
  cacheOnly: Boolean = false,
  @DrawableRes fallbackResId: Int? = null
) {
  val context = LocalContext.current

  if (model == null) {
    if (fallbackResId != null) {
      Image(
        painter = painterResource(id = fallbackResId),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
      )
    }
    return
  }

  val cacheKey = remember(model, targetSizePx, allowRgb565) {
    fastUiImageCacheKey(model, targetSizePx, allowRgb565)
  }
  val sourcePrefix = remember(cacheKey) { cacheKey.substringBefore("|px=") }
  val immediateBitmap = remember(cacheKey, sourcePrefix) {
    LocalBitmapCache.get(cacheKey) ?: LocalBitmapCache.findAnyForSourcePrefix(sourcePrefix)
  }
  var asyncDecodedState by remember(cacheKey) {
    mutableStateOf<Pair<ImageBitmap?, Boolean>?>(null)
  }

  LaunchedEffect(cacheKey, cacheOnly) {
    val exactImmediate = LocalBitmapCache.get(cacheKey)
    if (exactImmediate != null) {
      asyncDecodedState = exactImmediate to false
      return@LaunchedEffect
    }
    if (model is File && LocalBitmapCache.isKnownMissing(cacheKey)) {
      asyncDecodedState = null to false
      return@LaunchedEffect
    }
    val bmp = withContext(localImageDecodeDispatcher) {
      val exactKey = if (model is File) {
        normalizeImageCacheKey(model, targetSizePx, allowRgb565)
      } else {
        cacheKey
      }
      val hit = LocalBitmapCache.get(cacheKey) ?: if (exactKey != cacheKey) LocalBitmapCache.get(exactKey) else null
      hit ?: decodeSampledImageBitmap(
        context = context,
        source = model,
        targetPx = targetSizePx,
        allowRgb565 = allowRgb565,
        allowNetworkFetch = !cacheOnly
      )?.also { decoded ->
        LocalBitmapCache.put(cacheKey, decoded)
        if (exactKey != cacheKey) LocalBitmapCache.put(exactKey, decoded)
      } ?: run {
        if (model is File && !model.exists()) {
          LocalBitmapCache.markMissing(cacheKey)
        }
        LocalBitmapCache.findAnyForSourcePrefix(sourcePrefix)
      }
    }
    asyncDecodedState = bmp to (bmp != null && immediateBitmap == null)
  }

  val activeBitmap = asyncDecodedState?.first ?: immediateBitmap
  val loadedAsync = asyncDecodedState?.second == true

  if (activeBitmap != null) {
    val alphaModifier = if (crossfade && loadedAsync) {
      val fadeAlpha = remember(cacheKey) { Animatable(0f) }
      LaunchedEffect(cacheKey) {
        fadeAlpha.animateTo(1f, tween(durationMillis = 160))
      }
      Modifier.graphicsLayer { alpha = fadeAlpha.value }
    } else {
      Modifier
    }
    Image(
      bitmap = activeBitmap,
      contentDescription = contentDescription,
      contentScale = contentScale,
      filterQuality = filterQuality,
      modifier = modifier.then(alphaModifier)
    )
  } else if (fallbackResId != null) {
    // Render fallback immediately while async decode runs so scrolling has zero blank-frame flicker
    Image(
      painter = painterResource(id = fallbackResId),
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier
    )
  }
}

internal fun decodeSampledArgbPixels(
  context: Context,
  source: Any,
  targetPx: Int = 36
): IntArray? {
  val bmp = decodeSampledAndroidBitmap(
    context = context,
    source = source,
    targetPx = targetPx,
    allowRgb565 = false,
    allowNetworkFetch = false
  ) ?: return null
  return try {
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return null
    val pixels = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    pixels
  } finally {
    bmp.recycle()
  }
}

private fun decodeSampledImageBitmap(
  context: Context,
  source: Any,
  targetPx: Int,
  allowRgb565: Boolean,
  allowNetworkFetch: Boolean = true
): ImageBitmap? = decodeSampledAndroidBitmap(
  context = context,
  source = source,
  targetPx = targetPx,
  allowRgb565 = allowRgb565,
  allowNetworkFetch = allowNetworkFetch
)?.asImageBitmap()

private fun decodeSampledAndroidBitmap(
  context: Context,
  source: Any,
  targetPx: Int,
  allowRgb565: Boolean,
  allowNetworkFetch: Boolean
): Bitmap? {
  val rawStr = source as? String
  if (rawStr != null && rawStr.startsWith(MEDIASTORE_THUMB_PREFIX)) {
    return decodeMediaStoreThumbnailBitmap(context, rawStr, targetPx, allowRgb565)
  }
  val uriStr = (source as? Uri)?.toString()
  if (uriStr != null && uriStr.startsWith(MEDIASTORE_THUMB_PREFIX)) {
    return decodeMediaStoreThumbnailBitmap(context, uriStr, targetPx, allowRgb565)
  }

  return runCatching {
    val resolvedSource: Any = when {
      source is String && (source.startsWith("http://", true) || source.startsWith("https://", true)) ->
        if (allowNetworkFetch) {
          fetchOrGetCachedHttpImageFile(context, source) ?: return null
        } else {
          getCachedHttpImageFileIfPresent(context, source) ?: return null
        }
      source is Uri && (source.scheme.equals("http", true) || source.scheme.equals("https", true)) ->
        if (allowNetworkFetch) {
          fetchOrGetCachedHttpImageFile(context, source.toString()) ?: return null
        } else {
          getCachedHttpImageFileIfPresent(context, source.toString()) ?: return null
        }
      else -> source
    }

    val openStream: () -> InputStream? = {
      when (resolvedSource) {
        is Int -> context.resources.openRawResource(resolvedSource)
        is File -> if (resolvedSource.exists() && resolvedSource.canRead()) FileInputStream(resolvedSource) else null
        is Uri -> openUriStream(context, resolvedSource)
        is String -> {
          if (resolvedSource.startsWith("content://") || resolvedSource.startsWith("file://") || resolvedSource.startsWith("android.resource://")) {
            openUriStream(context, Uri.parse(resolvedSource))
          } else {
            val f = File(resolvedSource)
            if (f.exists() && f.canRead()) FileInputStream(f) else null
          }
        }
        else -> null
      }
    }

    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = openStream() ?: return null
    boundsStream.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

    val exifRotation = if (resolvedSource !is Int && !(source is String && source.startsWith("http", true))) {
      runCatching {
        openStream()?.use { stream ->
          val exif = ExifInterface(stream)
          when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
          }
        } ?: 0f
      }.getOrDefault(0f)
    } else 0f

    val sampleSize = calculatePowerOfTwoSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetPx)
    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = if (allowRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
    }
    var bitmap = openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) } ?: return null

    if (exifRotation != 0f) {
      val matrix = Matrix().apply { postRotate(exifRotation) }
      val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
      if (rotated !== bitmap) {
        bitmap.recycle()
        bitmap = rotated
      }
    }

    val maxDim = maxOf(bitmap.width, bitmap.height)
    if (targetPx > 0 && maxDim > (targetPx * 1.35f).roundToInt()) {
      val scale = targetPx.toFloat() / maxDim.toFloat()
      val scaledW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
      val scaledH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
      val scaled = Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
      if (scaled !== bitmap) {
        bitmap.recycle()
        bitmap = scaled
      }
    }

    bitmap
  }.getOrNull()
}

private fun decodeMediaStoreThumbnailBitmap(
  context: Context,
  thumbToken: String,
  targetPx: Int,
  allowRgb565: Boolean
): Bitmap? {
  val payload = thumbToken.removePrefix(MEDIASTORE_THUMB_PREFIX)
  val parts = payload.split('/')
  val mediaId = parts.getOrNull(0)?.toLongOrNull() ?: return null
  val albumId = parts.getOrNull(1)?.toLongOrNull() ?: 0L
  val preferFullResolution = targetPx > 512
  val clampedPx = targetPx.coerceIn(36, if (preferFullResolution) 1600 else 512)
  val audioUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)

  fun loadPlatformThumbnail(): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
      var bmp = context.contentResolver.loadThumbnail(audioUri, Size(clampedPx, clampedPx), null)
      if (allowRgb565 && bmp.config != Bitmap.Config.RGB_565) {
        val converted = bmp.copy(Bitmap.Config.RGB_565, false)
        if (converted != null) {
          bmp.recycle()
          bmp = converted
        }
      }
      bmp
    }.getOrNull()
  }

  fun loadAlbumArtUri(): Bitmap? {
    if (albumId <= 0L) return null
    return runCatching {
      val artUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(artUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
      if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = calculatePowerOfTwoSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, clampedPx)
        inPreferredConfig = if (allowRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
      }
      context.contentResolver.openInputStream(artUri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOpts)
      }
    }.getOrNull()
  }

  fun loadEmbeddedPicture(): Bitmap? = runCatching {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, audioUri)
      val picBytes = retriever.embeddedPicture
      if (picBytes == null || picBytes.isEmpty()) return@runCatching null
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size, boundsOpts)
      if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = calculatePowerOfTwoSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, clampedPx)
        inPreferredConfig = if (allowRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
      }
      BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size, decodeOpts)
    } finally {
      runCatching { retriever.release() }
    }
  }.getOrNull()

  // Always extract embedded artwork from the audio file first so shared MediaStore albumIds
  // (e.g., "Download" or "Unknown Album") never leak another song's cover into Mini Player or lists.
  return loadEmbeddedPicture() ?: loadPlatformThumbnail() ?: loadAlbumArtUri()
}

private fun openUriStream(context: Context, uri: Uri): InputStream? {
  return if (uri.scheme == "file") {
    val path = uri.path ?: return null
    val f = File(path)
    if (f.exists() && f.canRead()) FileInputStream(f) else null
  } else {
    context.contentResolver.openInputStream(uri)
  }
}

private fun resolveHttpThumbCacheTarget(context: Context, urlString: String): File {
  val cacheDir = File(context.cacheDir, "yt_thumbs").apply { if (!exists()) mkdirs() }
  val hash = MessageDigest.getInstance("SHA-256")
    .digest(urlString.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
    .take(32)
  return File(cacheDir, "$hash.img")
}

private fun getCachedHttpImageFileIfPresent(context: Context, urlString: String): File? {
  val target = resolveHttpThumbCacheTarget(context, urlString)
  return if (target.exists() && target.length() > 0L) target else null
}

private fun fetchOrGetCachedHttpImageFile(context: Context, urlString: String): File? {
  val target = resolveHttpThumbCacheTarget(context, urlString)
  val cacheDir = target.parentFile ?: return null
  val hash = target.nameWithoutExtension
  if (target.exists() && target.length() > 0L) {
    target.setLastModified(System.currentTimeMillis())
    return target
  }

  val part = File(cacheDir, "$hash.part")
  var conn: HttpURLConnection? = null
  return try {
    conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
      connectTimeout = 8_000
      readTimeout = 10_000
      instanceFollowRedirects = true
    }
    if (conn.responseCode !in 200..299) return null
    conn.inputStream.use { input ->
      FileOutputStream(part).use { output ->
        input.copyTo(output)
      }
    }
    if (!part.exists() || part.length() <= 0L) {
      runCatching { part.delete() }
      return null
    }
    if (!part.renameTo(target)) {
      part.copyTo(target, overwrite = true)
      runCatching { part.delete() }
    }
    trimHttpThumbCacheIfNeeded(cacheDir)
    target
  } catch (_: Throwable) {
    runCatching { part.delete() }
    null
  } finally {
    conn?.disconnect()
  }
}

private fun trimHttpThumbCacheIfNeeded(cacheDir: File) {
  val files = cacheDir.listFiles() ?: return
  if (files.size <= 260) return
  files.sortedBy { it.lastModified() }
    .take(files.size - 200)
    .forEach { runCatching { it.delete() } }
}
