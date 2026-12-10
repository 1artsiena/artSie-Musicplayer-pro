package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import kotlin.math.abs

/**
 * Coordinates the shared-element-style morph between a library track row or mini-player thumbnail
 * and the spinning vinyl turntable's circular center label on the Now Playing screen.
 */
@Stable
class SharedArtworkTransitionState {
  var miniPlayerBoundsInRoot by mutableStateOf<Rect?>(null)
  var miniPlayerCornerRadiusPx by mutableFloatStateOf(0f)

  var tappedTrackBoundsInRoot by mutableStateOf<Rect?>(null)
  var tappedTrackCornerRadiusPx by mutableFloatStateOf(0f)
  var tappedTrackArtworkPath by mutableStateOf<String?>(null)
  var preferTappedTrackOrigin by mutableStateOf(false)

  var vinylCenterLabelBoundsInRoot by mutableStateOf<Rect?>(null)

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
    artworkPath: String?
  ) {
    if (boundsInRoot != null && boundsInRoot.width > 1f && boundsInRoot.height > 1f) {
      tappedTrackBoundsInRoot = boundsInRoot
      tappedTrackCornerRadiusPx = cornerRadiusPx
      tappedTrackArtworkPath = artworkPath
      preferTappedTrackOrigin = true
    } else {
      preferTappedTrackOrigin = false
    }
  }

  fun markMiniPlayerExpand() {
    preferTappedTrackOrigin = false
  }

  fun updateVinylCenterLabelBounds(coords: LayoutCoordinates) {
    if (!coords.isAttached) return
    val rect = coords.boundsInRoot()
    if (rect.width <= 1f || rect.height <= 1f) return
    if (!rectAlmostEquals(vinylCenterLabelBoundsInRoot, rect)) {
      vinylCenterLabelBoundsInRoot = rect
    }
  }

  fun clearTappedOriginAfterCollapse() {
    preferTappedTrackOrigin = false
    tappedTrackBoundsInRoot = null
    tappedTrackArtworkPath = null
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
