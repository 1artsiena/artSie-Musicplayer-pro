package com.example.ui.components

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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

object LocalBitmapCache {
  private val maxCacheKb: Int =
    ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
      .toInt()
      .coerceIn(8 * 1024, 36 * 1024)

  private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
    override fun sizeOf(key: String, value: ImageBitmap): Int {
      val bytes = value.width.toLong() * value.height.toLong() * 4L
      return (bytes / 1024L).toInt().coerceAtLeast(1)
    }
  }

  fun get(key: String): ImageBitmap? = cache.get(key)

  fun put(key: String, bitmap: ImageBitmap) {
    cache.put(key, bitmap)
  }

  @Suppress("DEPRECATION")
  fun onTrimMemory(level: Int) {
    when {
      level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> cache.evictAll()
      level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.trimToSize(maxCacheKb / 2)
    }
  }

  fun clear() {
    cache.evictAll()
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
  crossfade: Boolean = false,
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

  // Fast resource-only path when target size is full-res or matches standard bundled resource decode
  val cacheKey = remember(model, targetSizePx, allowRgb565) {
    normalizeImageCacheKey(model, targetSizePx, allowRgb565)
  }
  val cachedImmediate = remember(cacheKey) { LocalBitmapCache.get(cacheKey) }

  val decodedState by produceState<Pair<ImageBitmap?, Boolean>>(
    initialValue = (cachedImmediate to false),
    key1 = cacheKey
  ) {
    if (cachedImmediate != null) {
      value = cachedImmediate to false
      return@produceState
    }
    val bmp = withContext(localImageDecodeDispatcher) {
      LocalBitmapCache.get(cacheKey) ?: decodeSampledImageBitmap(
        context = context,
        source = model,
        targetPx = targetSizePx,
        allowRgb565 = allowRgb565
      )?.also { decoded ->
        LocalBitmapCache.put(cacheKey, decoded)
      }
    }
    value = bmp to true
  }

  val activeBitmap = decodedState.first
  val loadedAsync = decodedState.second

  if (activeBitmap != null) {
    val alphaModifier = if (crossfade && loadedAsync) {
      val fadeAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 160),
        label = "localImageFade"
      )
      Modifier.graphicsLayer { alpha = fadeAlpha }
    } else {
      Modifier
    }
    Image(
      bitmap = activeBitmap,
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier.then(alphaModifier)
    )
  } else if (fallbackResId != null && loadedAsync) {
    Image(
      painter = painterResource(id = fallbackResId),
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier
    )
  }
}

private fun decodeSampledImageBitmap(
  context: Context,
  source: Any,
  targetPx: Int,
  allowRgb565: Boolean
): ImageBitmap? {
  return runCatching {
    val resolvedSource: Any = when {
      source is String && (source.startsWith("http://", true) || source.startsWith("https://", true)) ->
        fetchOrGetCachedHttpImageFile(context, source) ?: return null
      source is Uri && (source.scheme.equals("http", true) || source.scheme.equals("https", true)) ->
        fetchOrGetCachedHttpImageFile(context, source.toString()) ?: return null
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

    bitmap.asImageBitmap()
  }.getOrNull()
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

private fun fetchOrGetCachedHttpImageFile(context: Context, urlString: String): File? {
  val cacheDir = File(context.cacheDir, "yt_thumbs").apply { if (!exists()) mkdirs() }
  val hash = MessageDigest.getInstance("SHA-256")
    .digest(urlString.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
    .take(32)
  val target = File(cacheDir, "$hash.img")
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
