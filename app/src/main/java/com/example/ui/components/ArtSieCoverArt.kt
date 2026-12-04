package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.ui.theme.LocalThemeConfig
import java.io.File

@Composable
fun CoverArtImage(
  artworkPath: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  showTextInEmblem: Boolean = true,
  thumbnailSizeDp: Dp? = null
) {
  val themeConfig = LocalThemeConfig.current
  val context = LocalContext.current
  val density = LocalDensity.current

  val rawPath = remember(artworkPath, themeConfig.customFallbackCoverPath) {
    artworkPath?.takeIf { it.isNotBlank() } ?: themeConfig.customFallbackCoverPath.takeIf { it.isNotBlank() }
  }

  val targetPx = remember(thumbnailSizeDp, density.density) {
    thumbnailSizeDp?.let { dp ->
      if (dp.value <= 64f) {
        120
      } else {
        with(density) { dp.roundToPx().coerceIn(120, 560) }
      }
    }
  }

  val coilData = remember(rawPath) {
    when {
      rawPath == null -> null
      rawPath.startsWith("content://") || rawPath.startsWith("file://") || rawPath.startsWith("android.resource://") ->
        android.net.Uri.parse(rawPath)
      else -> File(rawPath)
    }
  }

  if (coilData != null) {
    val request = remember(context, coilData, targetPx) {
      ImageRequest.Builder(context)
        .data(coilData)
        .error(R.drawable.artsie_cover_art)
        .fallback(R.drawable.artsie_cover_art)
        .allowRgb565(true)
        .apply {
          if (targetPx != null) {
            size(targetPx)
            precision(Precision.INEXACT)
            crossfade(false)
          } else {
            size(640)
            precision(Precision.INEXACT)
            crossfade(true)
          }
        }
        .build()
    }
    AsyncImage(
      model = request,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier
    )
  } else if (targetPx != null) {
    val fallbackRequest = remember(context, targetPx) {
      ImageRequest.Builder(context)
        .data(R.drawable.artsie_cover_art)
        .size(targetPx)
        .precision(Precision.INEXACT)
        .allowRgb565(true)
        .crossfade(false)
        .build()
    }
    AsyncImage(
      model = fallbackRequest,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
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
