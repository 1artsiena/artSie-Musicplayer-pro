package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private fun applyHeroCoverRubberBand(
  rawProgress: Float,
  canPrev: Boolean,
  canNext: Boolean
): Float {
  if (rawProgress < 0f && !canNext) {
    val d = abs(rawProgress)
    return -((1f - 1f / (1f + d * 1.45f)) * 0.20f)
  }
  if (rawProgress > 0f && !canPrev) {
    val d = abs(rawProgress)
    return (1f - 1f / (1f + d * 1.45f)) * 0.20f
  }
  return rawProgress.coerceIn(-1f, 1f)
}

/**
 * Interactive two-slot horizontal cover-art carousel for Default and Poster Now Playing layouts.
 * Supports 1:1 finger-following slide-in/slide-out transitions with velocity fling commit,
 * as well as directional slide animations when Next/Prev or queue track changes occur.
 */
@Composable
fun CoverArtSlideCarousel(
  track: Track?,
  prevTrack: Track?,
  nextTrack: Track?,
  deferUncachedRemoteArtwork: Boolean,
  isStageVisible: Boolean,
  onSwipeNext: () -> Unit,
  onSwipePrev: () -> Unit,
  modifier: Modifier = Modifier,
  centerLabelAlpha: Float = 1f,
  canStartHorizontalDrag: (Offset) -> Boolean = { true }
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val latestTrack by rememberUpdatedState(track)
  val latestPrevTrack by rememberUpdatedState(prevTrack)
  val latestNextTrack by rememberUpdatedState(nextTrack)
  val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
  val latestOnSwipePrev by rememberUpdatedState(onSwipePrev)
  val latestCanStartDrag by rememberUpdatedState(canStartHorizontalDrag)

  val slotTracks = remember { mutableStateListOf<Track?>(track, null) }
  var activeSlot by remember { mutableIntStateOf(0) }
  var lockedIncomingSlot by remember { mutableIntStateOf(-1) }
  var pendingTrackId by remember { mutableStateOf<String?>(null) }
  var pendingSetAtMs by remember { mutableLongStateOf(0L) }
  var lastKnownPrevTrack by remember { mutableStateOf<Track?>(prevTrack) }
  var lastKnownNextTrack by remember { mutableStateOf<Track?>(nextTrack) }
  val progressAnim = remember { Animatable(0f) }
  var swipeAnimJob by remember { mutableStateOf<Job?>(null) }

  // Keep adjacent track snapshots fresh whenever settled on the active track
  LaunchedEffect(track, prevTrack, nextTrack) {
    val activeTrack = slotTracks[activeSlot]
    if (track != null && activeTrack?.id == track.id) {
      if (activeTrack != track) {
        slotTracks[activeSlot] = track
      }
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
    }
  }

  // Handle button Next/Prev, queue jumps, and auto-advance track transitions cleanly
  LaunchedEffect(track?.id) {
    val incomingTrack = track
    val activeTrack = slotTracks[activeSlot]
    if (incomingTrack == null) {
      slotTracks[activeSlot] = null
      slotTracks[1 - activeSlot] = null
      lockedIncomingSlot = -1
      pendingTrackId = null
      progressAnim.snapTo(0f)
      return@LaunchedEffect
    }

    if (activeTrack == null) {
      slotTracks[activeSlot] = incomingTrack
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      return@LaunchedEffect
    }

    if (pendingTrackId != null && incomingTrack.id == pendingTrackId) {
      if (lockedIncomingSlot in 0..1) {
        slotTracks[lockedIncomingSlot] = incomingTrack
      } else {
        slotTracks[activeSlot] = incomingTrack
      }
      pendingTrackId = null
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      return@LaunchedEffect
    }

    if (incomingTrack.id == activeTrack.id) {
      slotTracks[activeSlot] = incomingTrack
      return@LaunchedEffect
    }

    if (pendingTrackId != null && (SystemClock.uptimeMillis() - pendingSetAtMs) < 900L) {
      return@LaunchedEffect
    }
    pendingTrackId = null

    if (!isStageVisible) {
      slotTracks[activeSlot] = incomingTrack
      slotTracks[1 - activeSlot] = null
      lockedIncomingSlot = -1
      progressAnim.snapTo(0f)
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      return@LaunchedEffect
    }

    if (lockedIncomingSlot in 0..1 && abs(progressAnim.value) > 0.001f) {
      activeSlot = lockedIncomingSlot
      slotTracks[1 - activeSlot] = null
      lockedIncomingSlot = -1
      progressAnim.snapTo(0f)
    }

    val isPrevJump = lastKnownPrevTrack?.id == incomingTrack.id
    val slideTarget = if (isPrevJump) 1f else -1f
    val incomingSlot = 1 - activeSlot
    slotTracks[incomingSlot] = incomingTrack
    lockedIncomingSlot = incomingSlot

    try {
      progressAnim.animateTo(
        targetValue = slideTarget,
        animationSpec = spring(
          dampingRatio = 0.88f,
          stiffness = 340f,
          visibilityThreshold = 0.002f
        )
      )
      activeSlot = incomingSlot
      slotTracks[1 - incomingSlot] = null
      lockedIncomingSlot = -1
      progressAnim.snapTo(0f)
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
    } catch (ce: CancellationException) {
      if (lockedIncomingSlot in 0..1) {
        activeSlot = lockedIncomingSlot
        slotTracks[1 - activeSlot] = null
        lockedIncomingSlot = -1
      }
      progressAnim.snapTo(0f)
      throw ce
    }
  }

  BoxWithConstraints(
    modifier = modifier.clipToBounds()
  ) {
    val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val slideSpanPx = widthPx.coerceAtLeast(with(density) { 160.dp.toPx() })

    val swipeModifier = Modifier.pointerInput(slideSpanPx) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!latestCanStartDrag(down.position)) {
          return@awaitEachGesture
        }

        var rawVirtualProgress = progressAnim.value
        var started = false
        val velocityTracker = VelocityTracker()

        val dragChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
          change.consume()
          started = true
          swipeAnimJob?.cancel()
          swipeAnimJob = null
          if (lockedIncomingSlot in 0..1) {
            activeSlot = lockedIncomingSlot
            slotTracks[1 - activeSlot] = null
            lockedIncomingSlot = -1
            rawVirtualProgress = 0f
          }
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          rawVirtualProgress += overSlop / slideSpanPx
          val canPrev = latestPrevTrack?.let { it.id != latestTrack?.id } == true
          val canNext = latestNextTrack?.let { it.id != latestTrack?.id } == true
          val clamped = applyHeroCoverRubberBand(rawVirtualProgress, canPrev = canPrev, canNext = canNext)
          scope.launch { progressAnim.snapTo(clamped) }
        }

        if (dragChange != null && started) {
          horizontalDrag(dragChange.id) { change ->
            val dx = change.positionChange().x
            if (dx != 0f) {
              change.consume()
              velocityTracker.addPosition(change.uptimeMillis, change.position)
              rawVirtualProgress += dx / slideSpanPx
              val canPrev = latestPrevTrack?.let { it.id != latestTrack?.id } == true
              val canNext = latestNextTrack?.let { it.id != latestTrack?.id } == true
              val clamped = applyHeroCoverRubberBand(rawVirtualProgress, canPrev = canPrev, canNext = canNext)
              scope.launch { progressAnim.snapTo(clamped) }
            }
          }

          val vxNorm = (velocityTracker.calculateVelocity().x / slideSpanPx).coerceIn(-6f, 6f)
          val curP = progressAnim.value
          val targetNextTrack = latestNextTrack?.takeIf { it.id != latestTrack?.id }
          val targetPrevTrack = latestPrevTrack?.takeIf { it.id != latestTrack?.id }

          val commitNext = targetNextTrack != null &&
            (curP < -0.22f || (curP < -0.04f && vxNorm < -0.80f) || vxNorm < -1.65f)
          val commitPrev = !commitNext && targetPrevTrack != null &&
            (curP > 0.22f || (curP > 0.04f && vxNorm > 0.80f) || vxNorm > 1.65f)

          swipeAnimJob = scope.launch {
            if (commitNext) {
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = targetNextTrack
              lockedIncomingSlot = incomingSlot
              pendingTrackId = targetNextTrack.id
              pendingSetAtMs = SystemClock.uptimeMillis()
              latestOnSwipeNext()
              progressAnim.animateTo(
                targetValue = -1f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.88f,
                  stiffness = 380f,
                  visibilityThreshold = 0.002f
                )
              )
              activeSlot = incomingSlot
              slotTracks[1 - incomingSlot] = null
              lockedIncomingSlot = -1
              progressAnim.snapTo(0f)
            } else if (commitPrev) {
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = targetPrevTrack
              lockedIncomingSlot = incomingSlot
              pendingTrackId = targetPrevTrack.id
              pendingSetAtMs = SystemClock.uptimeMillis()
              latestOnSwipePrev()
              progressAnim.animateTo(
                targetValue = 1f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.88f,
                  stiffness = 380f,
                  visibilityThreshold = 0.002f
                )
              )
              activeSlot = incomingSlot
              slotTracks[1 - incomingSlot] = null
              lockedIncomingSlot = -1
              progressAnim.snapTo(0f)
            } else {
              progressAnim.animateTo(
                targetValue = 0f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.82f,
                  stiffness = 420f,
                  visibilityThreshold = 0.001f
                )
              )
            }
          }
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(swipeModifier)
    ) {
      val curProgress = progressAnim.value
      val previewTrack = when {
        lockedIncomingSlot in 0..1 -> slotTracks[lockedIncomingSlot]
        curProgress < -0.001f -> nextTrack?.takeIf { it.id != slotTracks[activeSlot]?.id }
        curProgress > 0.001f -> prevTrack?.takeIf { it.id != slotTracks[activeSlot]?.id }
        else -> null
      }

      for (slotIdx in 0..1) {
        val isActive = slotIdx == activeSlot
        val slotTrack = if (isActive) slotTracks[activeSlot] else previewTrack
        val normalizedU = when {
          isActive -> curProgress
          curProgress < -0.001f -> 1f + curProgress
          curProgress > 0.001f -> curProgress - 1f
          else -> 2f
        }

        if ((slotTrack != null || isActive) && abs(normalizedU) <= 1.05f) {
          val tx = normalizedU * widthPx
          val slotAlpha = if (isActive) centerLabelAlpha else 1f
          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                translationX = tx
                alpha = slotAlpha
              }
          ) {
            CoverArtImage(
              artworkPath = slotTrack?.artworkPath,
              contentDescription = slotTrack?.title ?: "Album art",
              cacheOnly = deferUncachedRemoteArtwork,
              highQuality = true,
              disableCrossfade = true,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
      }

      // Subtle seam vignette along the moving boundary between outgoing and incoming covers
      if (abs(curProgress) > 0.004f && previewTrack != null) {
        val seamFraction = if (curProgress < 0f) 1f + curProgress else curProgress
        val seamX = seamFraction * widthPx
        val seamFade = (1f - abs(abs(curProgress) - 0.5f) * 1.4f).coerceIn(0.2f, 1f)
        Box(
          modifier = Modifier
            .fillMaxHeight()
            .width(12.dp)
            .graphicsLayer {
              translationX = seamX - (6.dp.toPx() * (-curProgress.sign))
              alpha = seamFade * 0.45f
            }
            .background(
              Brush.horizontalGradient(
                colors = if (curProgress < 0f) {
                  listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                } else {
                  listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                }
              )
            )
        )
      }
    }
  }
}
