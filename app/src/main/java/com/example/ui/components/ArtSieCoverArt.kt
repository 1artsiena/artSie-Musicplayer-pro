package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.example.R
import com.example.ui.theme.LocalThemeConfig
import java.io.File

@Composable
fun CoverArtImage(
  artworkPath: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  showTextInEmblem: Boolean = true,
  thumbnailSizeDp: Dp? = null,
  cacheOnly: Boolean = false,
  highQuality: Boolean = false,
  disableCrossfade: Boolean = false
) {
  val themeConfig = LocalThemeConfig.current
  val density = LocalDensity.current

  val rawPath = remember(artworkPath, themeConfig.customFallbackCoverPath) {
    artworkPath?.takeIf { it.isNotBlank() } ?: themeConfig.customFallbackCoverPath.takeIf { it.isNotBlank() }
  }

  val targetPx = remember(thumbnailSizeDp, density.density, highQuality) {
    thumbnailSizeDp?.let { dp ->
      if (dp.value <= 64f && !highQuality) {
        120
      } else {
        val maxCap = if (highQuality) 1440 else 560
        with(density) { dp.roundToPx().coerceIn(120, maxCap) }
      }
    }
  }

  val imageSource = remember(rawPath) {
    when {
      rawPath == null -> null
      rawPath.startsWith(MEDIASTORE_THUMB_PREFIX) -> rawPath
      rawPath.startsWith("http://", true) || rawPath.startsWith("https://", true) -> rawPath
      rawPath.startsWith("content://") || rawPath.startsWith("file://") || rawPath.startsWith("android.resource://") ->
        android.net.Uri.parse(rawPath)
      else -> File(rawPath)
    }
  }

  if (imageSource != null) {
    LocalAsyncImage(
      model = imageSource,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      targetSizePx = targetPx ?: if (highQuality) 1440 else 640,
      allowRgb565 = !highQuality,
      filterQuality = if (highQuality) FilterQuality.High else FilterQuality.Low,
      crossfade = if (disableCrossfade) false else (targetPx == null),
      cacheOnly = cacheOnly,
      fallbackResId = R.drawable.artsie_cover_art,
      modifier = modifier
    )
  } else if (targetPx != null && !highQuality) {
    LocalAsyncImage(
      model = R.drawable.artsie_cover_art,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      targetSizePx = targetPx,
      allowRgb565 = true,
      crossfade = false,
      modifier = modifier
    )
  } else {
    ArtSieEmblem(
      modifier = modifier,
      showSubtitle = showTextInEmblem
    )
  }
}

/**
 * Displays the user's attached artSie Music artwork as the default cover art.
 */
@Composable
fun ArtSieEmblem(
  modifier: Modifier = Modifier,
  showSubtitle: Boolean = true
) {
  Image(
    painter = painterResource(id = R.drawable.artsie_cover_art),
    contentDescription = "artSie Music cover art",
    contentScale = ContentScale.Crop,
    modifier = modifier
  )
}
