package com.example.ui.theme

import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.MEDIASTORE_THUMB_PREFIX
import com.example.ui.components.decodeSampledArgbPixels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class ArtworkAmbientPaletteArgb(
  val primaryArgb: Int,
  val secondaryArgb: Int,
  val deepBaseArgb: Int,
  val onAmbientPrimaryArgb: Int = 0xFFEDE7E7.toInt(),
  val onAmbientSecondaryArgb: Int = 0xFFB09E9E.toInt()
)

@Immutable
data class ArtworkAmbientPalette(
  val primary: Color,
  val secondary: Color,
  val deepBase: Color,
  val onAmbientPrimary: Color = Color(0xFFEDE7E7),
  val onAmbientSecondary: Color = Color(0xFFB09E9E)
)

fun computeOnAmbientTextColorsArgb(seedArgb: Int): Pair<Int, Int> {
  val hsl = rgbToHsl(seedArgb)
  val chromatic = hsl[1] >= 0.08f
  val primarySat = if (chromatic) (hsl[1] * 0.52f).coerceIn(0.22f, 0.48f) else 0.04f
  val secondarySat = if (chromatic) (hsl[1] * 0.36f).coerceIn(0.14f, 0.34f) else 0.04f
  val onPrimary = hslToArgb(
    hueDeg = hsl[0],
    saturation = primarySat,
    lightness = if (chromatic) 0.85f else 0.91f
  )
  val onSecondary = hslToArgb(
    hueDeg = hsl[0],
    saturation = secondarySat,
    lightness = 0.62f
  )
  return onPrimary to onSecondary
}

private fun rgbToHsl(argb: Int): FloatArray {
  val r = ((argb ushr 16) and 0xFF) / 255f
  val g = ((argb ushr 8) and 0xFF) / 255f
  val b = (argb and 0xFF) / 255f
  val maxC = maxOf(r, g, b)
  val minC = minOf(r, g, b)
  val delta = maxC - minC
  val l = (maxC + minC) * 0.5f
  val s = if (delta <= 0.001f) 0f else delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.001f)
  var hue = when {
    delta <= 0.001f -> 0f
    maxC == r -> 60f * (((g - b) / delta) % 6f)
    maxC == g -> 60f * (((b - r) / delta) + 2f)
    else -> 60f * (((r - g) / delta) + 4f)
  }
  if (hue < 0f) hue += 360f
  return floatArrayOf(hue, s, l)
}

private fun hslToArgb(hueDeg: Float, saturation: Float, lightness: Float): Int {
  val hue = ((hueDeg % 360f) + 360f) % 360f
  val s = saturation.coerceIn(0f, 1f)
  val l = lightness.coerceIn(0f, 1f)
  val c = (1f - abs(2f * l - 1f)) * s
  val x = c * (1f - abs((hue / 60f) % 2f - 1f))
  val m = l - c * 0.5f
  val (rf, gf, bf) = when {
    hue < 60f -> Triple(c, x, 0f)
    hue < 120f -> Triple(x, c, 0f)
    hue < 180f -> Triple(0f, c, x)
    hue < 240f -> Triple(0f, x, c)
    hue < 300f -> Triple(x, 0f, c)
    else -> Triple(c, 0f, x)
  }
  return (0xFF shl 24) or
    (((rf + m) * 255f).roundToInt().coerceIn(0, 255) shl 16) or
    (((gf + m) * 255f).roundToInt().coerceIn(0, 255) shl 8) or
    ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
}

/**
 * Computes a dominant, aesthetically vibrant ARGB accent color from sampled ARGB pixels.
 * Skips near-white/near-black and low-saturation pixels when chromatic regions exist.
 */
fun computeDominantArtworkColorArgb(
  argbPixels: IntArray,
  fallbackArgb: Int
): Int {
  if (argbPixels.isEmpty()) return fallbackArgb

  val bucketCount = 18
  val bucketWeights = FloatArray(bucketCount)
  val bucketR = FloatArray(bucketCount)
  val bucketG = FloatArray(bucketCount)
  val bucketB = FloatArray(bucketCount)

  val step = if (argbPixels.size > 1600) (argbPixels.size / 1200).coerceAtLeast(1) else 1
  var idx = 0
  while (idx < argbPixels.size) {
    val px = argbPixels[idx]
    idx += step
    val alpha = (px ushr 24) and 0xFF
    if (alpha < 140) continue

    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f

    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    val l = (maxC + minC) * 0.5f

    if (l < 0.08f || l > 0.93f) continue
    val s = if (delta <= 0.001f) 0f else delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.001f)
    if (s < 0.14f) continue

    var hueDeg = when {
      delta <= 0.001f -> 0f
      maxC == r -> 60f * (((g - b) / delta) % 6f)
      maxC == g -> 60f * (((b - r) / delta) + 2f)
      else -> 60f * (((r - g) / delta) + 4f)
    }
    if (hueDeg < 0f) hueDeg += 360f

    val bucket = ((hueDeg / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
    val midLightBonus = 1f - abs(l - 0.50f) * 1.4f
    val weight = (s * 0.78f + midLightBonus.coerceAtLeast(0.05f) * 0.22f).coerceAtLeast(0.02f)

    bucketWeights[bucket] += weight
    bucketR[bucket] += r * weight
    bucketG[bucket] += g * weight
    bucketB[bucket] += b * weight
  }

  var bestBucket = -1
  var bestWeight = 0f
  for (i in 0 until bucketCount) {
    if (bucketWeights[i] > bestWeight) {
      bestWeight = bucketWeights[i]
      bestBucket = i
    }
  }
  if (bestBucket < 0 || bestWeight <= 0.05f) return fallbackArgb

  val avgR = (bucketR[bestBucket] / bestWeight).coerceIn(0f, 1f)
  val avgG = (bucketG[bestBucket] / bestWeight).coerceIn(0f, 1f)
  val avgB = (bucketB[bestBucket] / bestWeight).coerceIn(0f, 1f)
  return (0xFF shl 24) or
    ((avgR * 255f).roundToInt().coerceIn(0, 255) shl 16) or
    ((avgG * 255f).roundToInt().coerceIn(0, 255) shl 8) or
    (avgB * 255f).roundToInt().coerceIn(0, 255)
}

/**
 * Extracts a harmonious 3-stop ambient backdrop palette (primary glow, secondary glow, and deep atmospheric base)
 * from album artwork pixels for the Now Playing blurred ambient backdrop.
 */
fun computeArtworkAmbientPaletteArgb(
  argbPixels: IntArray,
  fallbackPrimaryArgb: Int,
  fallbackSecondaryArgb: Int
): ArtworkAmbientPaletteArgb {
  fun buildDeepBase(primarySeedArgb: Int): Int {
    val hsl = rgbToHsl(primarySeedArgb)
    return hslToArgb(
      hueDeg = hsl[0],
      saturation = hsl[1].coerceIn(0.32f, 0.66f),
      lightness = 0.11f
    )
  }

  if (argbPixels.isEmpty()) {
    val pHsl = rgbToHsl(fallbackPrimaryArgb)
    val sHsl = rgbToHsl(fallbackSecondaryArgb)
    val (onPrimary, onSecondary) = computeOnAmbientTextColorsArgb(fallbackPrimaryArgb)
    return ArtworkAmbientPaletteArgb(
      primaryArgb = hslToArgb(pHsl[0], pHsl[1].coerceIn(0.46f, 0.80f), pHsl[2].coerceIn(0.40f, 0.56f)),
      secondaryArgb = hslToArgb(sHsl[0], sHsl[1].coerceIn(0.42f, 0.78f), sHsl[2].coerceIn(0.36f, 0.52f)),
      deepBaseArgb = buildDeepBase(fallbackPrimaryArgb),
      onAmbientPrimaryArgb = onPrimary,
      onAmbientSecondaryArgb = onSecondary
    )
  }

  val bucketCount = 18
  val bucketWeights = FloatArray(bucketCount)
  val bucketR = FloatArray(bucketCount)
  val bucketG = FloatArray(bucketCount)
  val bucketB = FloatArray(bucketCount)

  val step = if (argbPixels.size > 1600) (argbPixels.size / 1200).coerceAtLeast(1) else 1
  var idx = 0
  while (idx < argbPixels.size) {
    val px = argbPixels[idx]
    idx += step
    val alpha = (px ushr 24) and 0xFF
    if (alpha < 140) continue

    val r = ((px ushr 16) and 0xFF) / 255f
    val g = ((px ushr 8) and 0xFF) / 255f
    val b = (px and 0xFF) / 255f

    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    val l = (maxC + minC) * 0.5f

    if (l < 0.06f || l > 0.94f) continue
    val s = if (delta <= 0.001f) 0f else delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.001f)
    if (s < 0.12f) continue

    var hueDeg = when {
      delta <= 0.001f -> 0f
      maxC == r -> 60f * (((g - b) / delta) % 6f)
      maxC == g -> 60f * (((b - r) / delta) + 2f)
      else -> 60f * (((r - g) / delta) + 4f)
    }
    if (hueDeg < 0f) hueDeg += 360f

    val bucket = ((hueDeg / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
    val midLightBonus = 1f - abs(l - 0.48f) * 1.3f
    val weight = (s * 0.78f + midLightBonus.coerceAtLeast(0.05f) * 0.22f).coerceAtLeast(0.02f)

    bucketWeights[bucket] += weight
    bucketR[bucket] += r * weight
    bucketG[bucket] += g * weight
    bucketB[bucket] += b * weight
  }

  var bestBucket = -1
  var bestWeight = 0f
  for (i in 0 until bucketCount) {
    if (bucketWeights[i] > bestWeight) {
      bestWeight = bucketWeights[i]
      bestBucket = i
    }
  }

  if (bestBucket < 0 || bestWeight <= 0.05f) {
    val pHsl = rgbToHsl(fallbackPrimaryArgb)
    val sHsl = rgbToHsl(fallbackSecondaryArgb)
    val (onPrimary, onSecondary) = computeOnAmbientTextColorsArgb(fallbackPrimaryArgb)
    return ArtworkAmbientPaletteArgb(
      primaryArgb = hslToArgb(pHsl[0], pHsl[1].coerceIn(0.46f, 0.80f), pHsl[2].coerceIn(0.40f, 0.56f)),
      secondaryArgb = hslToArgb(sHsl[0], sHsl[1].coerceIn(0.42f, 0.78f), sHsl[2].coerceIn(0.36f, 0.52f)),
      deepBaseArgb = buildDeepBase(fallbackPrimaryArgb),
      onAmbientPrimaryArgb = onPrimary,
      onAmbientSecondaryArgb = onSecondary
    )
  }

  fun bucketAverageArgb(bucketIdx: Int): Int {
    val w = bucketWeights[bucketIdx].coerceAtLeast(0.001f)
    val avgR = (bucketR[bucketIdx] / w).coerceIn(0f, 1f)
    val avgG = (bucketG[bucketIdx] / w).coerceIn(0f, 1f)
    val avgB = (bucketB[bucketIdx] / w).coerceIn(0f, 1f)
    return (0xFF shl 24) or
      ((avgR * 255f).roundToInt().coerceIn(0, 255) shl 16) or
      ((avgG * 255f).roundToInt().coerceIn(0, 255) shl 8) or
      (avgB * 255f).roundToInt().coerceIn(0, 255)
  }

  val rawPrimary = bucketAverageArgb(bestBucket)
  val primaryHsl = rgbToHsl(rawPrimary)
  val tunedPrimary = hslToArgb(
    hueDeg = primaryHsl[0],
    saturation = primaryHsl[1].coerceIn(0.48f, 0.84f),
    lightness = primaryHsl[2].coerceIn(0.42f, 0.58f)
  )

  // Pick a distinct secondary hue bucket (>= 2 buckets / 40deg apart) for atmospheric depth
  var secondBucket = -1
  var secondWeight = 0f
  for (i in 0 until bucketCount) {
    val rawDiff = abs(i - bestBucket)
    val ringDiff = min(rawDiff, bucketCount - rawDiff)
    if (ringDiff >= 2 && bucketWeights[i] > secondWeight) {
      secondWeight = bucketWeights[i]
      secondBucket = i
    }
  }

  val tunedSecondary = if (secondBucket >= 0 && secondWeight >= bestWeight * 0.12f) {
    val rawSecond = bucketAverageArgb(secondBucket)
    val secondHsl = rgbToHsl(rawSecond)
    hslToArgb(
      hueDeg = secondHsl[0],
      saturation = secondHsl[1].coerceIn(0.44f, 0.80f),
      lightness = secondHsl[2].coerceIn(0.36f, 0.54f)
    )
  } else {
    // Analogous shift for monochrome/single-hue album covers
    hslToArgb(
      hueDeg = primaryHsl[0] + 34f,
      saturation = (primaryHsl[1] * 0.88f).coerceIn(0.38f, 0.72f),
      lightness = (primaryHsl[2] * 0.84f).coerceIn(0.30f, 0.48f)
    )
  }

  val (onPrimary, onSecondary) = computeOnAmbientTextColorsArgb(rawPrimary)
  return ArtworkAmbientPaletteArgb(
    primaryArgb = tunedPrimary,
    secondaryArgb = tunedSecondary,
    deepBaseArgb = buildDeepBase(rawPrimary),
    onAmbientPrimaryArgb = onPrimary,
    onAmbientSecondaryArgb = onSecondary
  )
}

/**
 * Tunes a dominant artwork color into a refined highlight suitable for the active surface polarity
 * (rich yet airy/readable on Light theme cards, luminous without washing out on Dark theme cards).
 */
fun tuneAmbientHighlightArgb(
  seedArgb: Int,
  isDarkSurface: Boolean
): Int {
  val hsl = rgbToHsl(seedArgb)
  val hue = hsl[0]
  val s = hsl[1].coerceIn(0.45f, 0.80f)
  val l = if (isDarkSurface) hsl[2].coerceIn(0.54f, 0.68f) else hsl[2].coerceIn(0.44f, 0.58f)
  return hslToArgb(hue, s, l)
}

object ArtworkAmbientColorCache {
  private val colorCache = LruCache<String, Int>(512)
  private val paletteCache = LruCache<String, ArtworkAmbientPaletteArgb>(256)

  fun get(key: String): Int? = colorCache.get(key)

  fun put(key: String, argb: Int) {
    colorCache.put(key, argb)
  }

  fun getPalette(key: String): ArtworkAmbientPaletteArgb? = paletteCache.get(key)

  fun putPalette(key: String, palette: ArtworkAmbientPaletteArgb) {
    paletteCache.put(key, palette)
  }

  fun evict(artworkPath: String?) {
    val clean = artworkPath?.trim()?.takeIf { it.isNotEmpty() } ?: return
    colorCache.remove("$clean|dark=true")
    colorCache.remove("$clean|dark=false")
    paletteCache.remove(clean)
  }

  fun clear() {
    colorCache.evictAll()
    paletteCache.evictAll()
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
private val paletteExtractDispatcher = Dispatchers.IO.limitedParallelism(2)

@Composable
fun rememberArtworkAmbientColor(
  artworkPath: String?,
  fallbackColor: Color,
  enabled: Boolean = true
): Color {
  val palette = LocalPlayerPalette.current
  val context = LocalContext.current
  val fallbackArgb = remember(fallbackColor) { fallbackColor.toArgb() }
  val normalizedKey = remember(artworkPath, palette.isDark) {
    val clean = artworkPath?.trim().orEmpty()
    if (clean.isEmpty()) null else "$clean|dark=${palette.isDark}"
  }

  val cachedColor = remember(normalizedKey) {
    normalizedKey?.let { ArtworkAmbientColorCache.get(it) }
  }
  var asyncArgb by remember(normalizedKey) { mutableStateOf<Int?>(null) }

  LaunchedEffect(normalizedKey, enabled, fallbackArgb) {
    if (!enabled || normalizedKey == null || artworkPath.isNullOrBlank()) {
      asyncArgb = null
      return@LaunchedEffect
    }
    ArtworkAmbientColorCache.get(normalizedKey)?.let {
      asyncArgb = it
      return@LaunchedEffect
    }

    val model: Any = when {
      artworkPath.startsWith(MEDIASTORE_THUMB_PREFIX) -> artworkPath
      artworkPath.startsWith("http://", true) || artworkPath.startsWith("https://", true) -> artworkPath
      artworkPath.startsWith("content://") || artworkPath.startsWith("file://") || artworkPath.startsWith("android.resource://") ->
        Uri.parse(artworkPath)
      else -> File(artworkPath)
    }

    val isHttp = artworkPath.startsWith("http://", true) || artworkPath.startsWith("https://", true)
    val computed = withContext(paletteExtractDispatcher) {
      var pixels = decodeSampledArgbPixels(context = context, source = model, targetPx = 36)
      // Remote thumbnails are cached to disk by LocalAsyncImage shortly after appearing; retry once if absent
      if (pixels == null && isHttp) {
        delay(320L)
        pixels = decodeSampledArgbPixels(context = context, source = model, targetPx = 36)
      }
      if (pixels != null) {
        val raw = computeDominantArtworkColorArgb(pixels, fallbackArgb)
        val tuned = tuneAmbientHighlightArgb(raw, palette.isDark)
        ArtworkAmbientColorCache.put(normalizedKey, tuned)
        tuned
      } else {
        null
      }
    }
    asyncArgb = computed
  }

  val extractedArgb = asyncArgb ?: cachedColor

  val targetColor = remember(extractedArgb, fallbackColor) {
    extractedArgb?.let(::Color) ?: fallbackColor
  }

  val animated by animateColorAsState(
    targetValue = targetColor,
    animationSpec = tween(durationMillis = 360),
    label = "artworkAmbientColor"
  )
  return animated
}

@Composable
fun rememberNowPlayingAmbientPalette(
  artworkPath: String?,
  fallbackPrimary: Color,
  fallbackSecondary: Color,
  enabled: Boolean = true
): ArtworkAmbientPalette {
  val context = LocalContext.current
  val fallbackPrimaryArgb = remember(fallbackPrimary) { fallbackPrimary.toArgb() }
  val fallbackSecondaryArgb = remember(fallbackSecondary) { fallbackSecondary.toArgb() }
  val defaultDeepBase = remember(fallbackPrimaryArgb) {
    val hsl = rgbToHsl(fallbackPrimaryArgb)
    Color(hslToArgb(hsl[0], hsl[1].coerceIn(0.28f, 0.54f), 0.10f))
  }
  val (defaultOnPrimary, defaultOnSecondary) = remember(fallbackPrimaryArgb) {
    val (p, s) = computeOnAmbientTextColorsArgb(fallbackPrimaryArgb)
    Color(p) to Color(s)
  }
  val cleanKey = remember(artworkPath) {
    artworkPath?.trim()?.takeIf { it.isNotEmpty() }
  }
  val cachedPalette = remember(cleanKey) {
    cleanKey?.let { ArtworkAmbientColorCache.getPalette(it) }
  }
  var asyncPalette by remember(cleanKey) { mutableStateOf<ArtworkAmbientPaletteArgb?>(null) }

  LaunchedEffect(cleanKey, enabled, fallbackPrimaryArgb) {
    if (!enabled || cleanKey == null || artworkPath.isNullOrBlank()) {
      asyncPalette = null
      return@LaunchedEffect
    }
    ArtworkAmbientColorCache.getPalette(cleanKey)?.let {
      asyncPalette = it
      return@LaunchedEffect
    }

    val model: Any = when {
      artworkPath.startsWith(MEDIASTORE_THUMB_PREFIX) -> artworkPath
      artworkPath.startsWith("http://", true) || artworkPath.startsWith("https://", true) -> artworkPath
      artworkPath.startsWith("content://") || artworkPath.startsWith("file://") || artworkPath.startsWith("android.resource://") ->
        Uri.parse(artworkPath)
      else -> File(artworkPath)
    }

    val isHttp = artworkPath.startsWith("http://", true) || artworkPath.startsWith("https://", true)
    val computed = withContext(paletteExtractDispatcher) {
      var pixels = decodeSampledArgbPixels(context = context, source = model, targetPx = 36)
      if (pixels == null && isHttp) {
        delay(320L)
        pixels = decodeSampledArgbPixels(context = context, source = model, targetPx = 36)
      }
      if (pixels != null) {
        val result = computeArtworkAmbientPaletteArgb(
          argbPixels = pixels,
          fallbackPrimaryArgb = fallbackPrimaryArgb,
          fallbackSecondaryArgb = fallbackSecondaryArgb
        )
        ArtworkAmbientColorCache.putPalette(cleanKey, result)
        result
      } else {
        null
      }
    }
    asyncPalette = computed
  }

  val extractedPalette = asyncPalette ?: cachedPalette

  val targetPrimary = remember(extractedPalette, fallbackPrimary) {
    extractedPalette?.let { Color(it.primaryArgb) } ?: fallbackPrimary
  }
  val targetSecondary = remember(extractedPalette, fallbackSecondary) {
    extractedPalette?.let { Color(it.secondaryArgb) } ?: fallbackSecondary
  }
  val targetDeepBase = remember(extractedPalette, defaultDeepBase) {
    extractedPalette?.let { Color(it.deepBaseArgb) } ?: defaultDeepBase
  }
  val targetOnPrimary = remember(extractedPalette, defaultOnPrimary) {
    extractedPalette?.let { Color(it.onAmbientPrimaryArgb) } ?: defaultOnPrimary
  }
  val targetOnSecondary = remember(extractedPalette, defaultOnSecondary) {
    extractedPalette?.let { Color(it.onAmbientSecondaryArgb) } ?: defaultOnSecondary
  }

  val animPrimary by animateColorAsState(
    targetValue = targetPrimary,
    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
    label = "nowPlayingAmbientPrimary"
  )
  val animSecondary by animateColorAsState(
    targetValue = targetSecondary,
    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
    label = "nowPlayingAmbientSecondary"
  )
  val animDeepBase by animateColorAsState(
    targetValue = targetDeepBase,
    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
    label = "nowPlayingAmbientDeepBase"
  )
  val animOnPrimary by animateColorAsState(
    targetValue = targetOnPrimary,
    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
    label = "nowPlayingAmbientOnPrimary"
  )
  val animOnSecondary by animateColorAsState(
    targetValue = targetOnSecondary,
    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
    label = "nowPlayingAmbientOnSecondary"
  )

  return remember(animPrimary, animSecondary, animDeepBase, animOnPrimary, animOnSecondary) {
    ArtworkAmbientPalette(
      primary = animPrimary,
      secondary = animSecondary,
      deepBase = animDeepBase,
      onAmbientPrimary = animOnPrimary,
      onAmbientSecondary = animOnSecondary
    )
  }
}

