package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.model.NowPlayingLayout
import kotlin.math.abs

/**
 * Coordinates the shared-element-style morph between a library track row or mini-player thumbnail
 * and the spinning vinyl turntable's circular center label (or curved cover hero) on the Now Playing screen.
 */
@Stable
class SharedArtworkTransitionState {
  var miniPlayerBoundsInRoot by mutableStateOf<Rect?>(null)
  var miniPlayerCornerRadiusPx by mutableFloatStateOf(0f)

  var tappedTrackBoundsInRoot by mutableStateOf<Rect?>(null)
  var tappedTrackCornerRadiusPx by mutableFloatStateOf(0f)
  var tappedTrackArtworkPath by mutableStateOf<String?>(null)
  var tappedTrackId by mutableStateOf<String?>(null)
  var preferTappedTrackOrigin by mutableStateOf(false)

  var vinylCenterLabelBoundsInRoot by mutableStateOf<Rect?>(null)
  var targetBoundsLayout by mutableStateOf<NowPlayingLayout?>(null)
  var targetBoundsLandscape by mutableStateOf<Boolean?>(null)

  var isMorphInFlight by mutableStateOf(false)

  fun updateMiniPlayerBounds(coords: LayoutCoordinates, cornerRadiusPx: Float) {
    if (!coords.isAttached) return
    val rect = coords.boundsInRoot()
    if (rect.width <= 1f || rect.height <= 1f) return
    if (!rectAlmostEquals(miniPlayerBoundsInRoot, rect)) {
      miniPlayerBoundsInRoot = rect
    }
    miniPlayerCornerRadiusPx = cornerRadiusPx
  }

  fun captureTrackRowTap(
    boundsInRoot: Rect?,
    cornerRadiusPx: Float,
    artworkPath: String?,
    trackId: String? = null
  ) {
    if (boundsInRoot != null && boundsInRoot.width > 1f && boundsInRoot.height > 1f) {
      tappedTrackBoundsInRoot = boundsInRoot
      tappedTrackCornerRadiusPx = cornerRadiusPx
      tappedTrackArtworkPath = artworkPath
      tappedTrackId = trackId
      preferTappedTrackOrigin = true
    } else {
      preferTappedTrackOrigin = false
      tappedTrackId = null
    }
  }

  fun markMiniPlayerExpand() {
    preferTappedTrackOrigin = false
    tappedTrackId = null
  }

  fun resetTargetBoundsIfLayoutChanged(layout: NowPlayingLayout, isLandscape: Boolean) {
    if (targetBoundsLayout != layout || targetBoundsLandscape != isLandscape) {
      vinylCenterLabelBoundsInRoot = null
      targetBoundsLayout = layout
      targetBoundsLandscape = isLandscape
    }
  }

  fun updateVinylCenterLabelBounds(
    coords: LayoutCoordinates,
    layout: NowPlayingLayout? = targetBoundsLayout,
    isLandscape: Boolean? = targetBoundsLandscape
  ) {
    if (!coords.isAttached) return
    val topLeft = coords.localToRoot(Offset.Zero)
    val w = coords.size.width.toFloat()
    val h = coords.size.height.toFloat()
    if (w <= 1f || h <= 1f) return
    val rect = Rect(
      left = topLeft.x,
      top = topLeft.y,
      right = topLeft.x + w,
      bottom = topLeft.y + h
    )
    if (!rectAlmostEquals(vinylCenterLabelBoundsInRoot, rect)) {
      vinylCenterLabelBoundsInRoot = rect
    }
    if (layout != null) targetBoundsLayout = layout
    if (isLandscape != null) targetBoundsLandscape = isLandscape
  }

  fun clearTappedOriginAfterCollapse() {
    preferTappedTrackOrigin = false
    tappedTrackBoundsInRoot = null
    tappedTrackArtworkPath = null
    tappedTrackId = null
    isMorphInFlight = false
  }

  fun resolveStartBounds(isExpanding: Boolean): Pair<Rect?, Float> {
    if (isExpanding && preferTappedTrackOrigin && tappedTrackBoundsInRoot != null) {
      return tappedTrackBoundsInRoot to tappedTrackCornerRadiusPx
    }
    val mini = miniPlayerBoundsInRoot
    if (mini != null) {
      return mini to miniPlayerCornerRadiusPx
    }
    return tappedTrackBoundsInRoot to tappedTrackCornerRadiusPx
  }

  fun shouldHideTrackOrigin(trackId: String?): Boolean {
    if (!isMorphInFlight || !preferTappedTrackOrigin) return false
    if (trackId == null || tappedTrackId == null) return false
    return trackId == tappedTrackId
  }

  fun shouldHideMiniPlayerOrigin(): Boolean {
    return isMorphInFlight && !preferTappedTrackOrigin
  }

  fun resolveTargetBoundsOrEstimate(
    shellOriginInRoot: Rect,
    density: Density,
    layout: NowPlayingLayout,
    isLandscape: Boolean,
    coverDiscSizePercent: Float
  ): Rect? {
    val exact = vinylCenterLabelBoundsInRoot
    if (exact != null && targetBoundsLayout == layout && targetBoundsLandscape == isLandscape) {
      return exact
    }
    val rootW = shellOriginInRoot.width
    val rootH = shellOriginInRoot.height
    if (rootW <= 1f || rootH <= 1f) return exact
    val widthDp = with(density) { rootW.toDp() }
    val heightDp = with(density) { rootH.toDp() }
    val isCompactHeight = heightDp < 560.dp

    return when (layout) {
      NowPlayingLayout.DEFAULT -> {
        if (isLandscape) {
          val w = rootW * 0.44f
          Rect(
            left = shellOriginInRoot.left,
            top = shellOriginInRoot.top,
            right = shellOriginInRoot.left + w,
            bottom = shellOriginInRoot.top + rootH
          )
        } else {
          val heroFrac = if (isCompactHeight) 0.42f else 0.47f
          Rect(
            left = shellOriginInRoot.left,
            top = shellOriginInRoot.top,
            right = shellOriginInRoot.left + rootW,
            bottom = shellOriginInRoot.top + rootH * heroFrac
          )
        }
      }
      NowPlayingLayout.CURVED_COVER -> {
        if (isLandscape) {
          val w = rootW * 0.48f
          Rect(
            left = shellOriginInRoot.left,
            top = shellOriginInRoot.top,
            right = shellOriginInRoot.left + w,
            bottom = shellOriginInRoot.top + rootH
          )
        } else {
          val leftYFrac = if (isCompactHeight) 0.425f else 0.482f
          val heroH = rootH * leftYFrac + with(density) { 6.dp.toPx() }
          Rect(
            left = shellOriginInRoot.left,
            top = shellOriginInRoot.top,
            right = shellOriginInRoot.left + rootW,
            bottom = shellOriginInRoot.top + heroH
          )
        }
      }
      NowPlayingLayout.VINYL_TURNTABLE -> {
        val sizeScale = (coverDiscSizePercent / 100f).coerceIn(0.60f, 1.30f)
        val discDp = if (isLandscape) {
          val baseLandscapeDiscDp = heightDp * 1.15f
          (baseLandscapeDiscDp * sizeScale).coerceIn(
            (heightDp * 0.78f).coerceAtLeast(140.dp),
            minOf(heightDp * 1.24f, widthDp * 0.62f).coerceAtLeast(140.dp)
          )
        } else {
          val maxSafeDiscByH = (heightDp + 8.dp).coerceAtLeast(180.dp)
          val basePortraitDiscDp = widthDp * 1.48f
          (basePortraitDiscDp * sizeScale).coerceIn(180.dp, minOf(widthDp * 1.64f, maxSafeDiscByH))
        }
        val labelDp = if (isLandscape) {
          (discDp * 0.525f).coerceAtLeast(56.dp)
        } else {
          (discDp * 0.52f).coerceAtLeast(56.dp)
        }
        val discRadiusDp = discDp / 2f
        val discCenterXDp = if (isLandscape) {
          minOf(widthDp * 0.415f, discRadiusDp * 1.45f) - discRadiusDp
        } else {
          widthDp * 0.87f - discRadiusDp
        }
        val discCenterYDp = if (isLandscape) {
          heightDp * 0.50f
        } else {
          val maxCenterY = (heightDp - discRadiusDp - 6.dp).coerceAtLeast(discRadiusDp * 0.42f)
          (discRadiusDp - 14.dp).coerceAtMost(maxCenterY)
        }
        val cx = shellOriginInRoot.left + with(density) { discCenterXDp.toPx() }
        val cy = shellOriginInRoot.top + with(density) { discCenterYDp.toPx() }
        val halfLabelPx = with(density) { (labelDp / 2f).toPx() }
        Rect(
          left = cx - halfLabelPx,
          top = cy - halfLabelPx,
          right = cx + halfLabelPx,
          bottom = cy + halfLabelPx
        )
      }
    }
  }

  private fun rectAlmostEquals(a: Rect?, b: Rect): Boolean {
    if (a == null) return false
    return abs(a.left - b.left) < 0.75f &&
      abs(a.top - b.top) < 0.75f &&
      abs(a.right - b.right) < 0.75f &&
      abs(a.bottom - b.bottom) < 0.75f
  }
}

val LocalSharedArtworkTransition = compositionLocalOf<SharedArtworkTransitionState?> { null }

@Composable
fun rememberSharedArtworkTransitionState(): SharedArtworkTransitionState =
  remember { SharedArtworkTransitionState() }
