package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.CoverAnimStyle
import com.example.model.Track
import com.example.ui.theme.ArtworkAmbientPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

@Composable
fun VinylTurntableStage(
  track: Track?,
  prevTrack: Track?,
  nextTrack: Track?,
  durationMs: Long = track?.durationMs ?: 0L,
  positionMsProvider: () -> Long = { 0L },
  hasAudioStarted: Boolean = true,
  canLoadArtwork: Boolean = true,
  artworkCacheOnly: Boolean = false,
  isPlaying: Boolean,
  bassEnergy: Float = 0f,
  bassEnergyProvider: () -> Float = { bassEnergy },
  isCompactHeight: Boolean,
  fullBleedPortrait: Boolean = false,
  statusBarTopDp: Dp = 0.dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  platterRevealProgress: Float = 1f,
  centerLabelAlpha: Float = 1f,
  reportSharedLabelBounds: Boolean = true,
  isStageVisible: Boolean = true,
  onSwipeNext: () -> Unit = {},
  onSwipePrev: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val speed = settings.coverAnimSpeed.coerceIn(0.4f, 2.5f)
  val cycleMs = (14000f / speed).toInt().coerceAtLeast(2500)

  val infinite = rememberInfiniteTransition(label = "discMotion")
  val phase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(cycleMs, easing = LinearEasing), AnimRepeatMode.Restart),
    label = "discPhase"
  )

  val latestTrack by rememberUpdatedState(track)
  val latestPrevTrack by rememberUpdatedState(prevTrack)
  val latestNextTrack by rememberUpdatedState(nextTrack)
  val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
  val latestOnSwipePrev by rememberUpdatedState(onSwipePrev)

  // Persistent two-slot record carousel so incoming discs promote seamlessly with zero frame flash
  var activeSlot by remember { mutableIntStateOf(0) }
  val slotTracks = remember { mutableStateListOf<Track?>(track, null) }
  val progressAnim = remember { Animatable(0f) }

  var isDragging by remember { mutableStateOf(false) }
  var isTransitionActive by remember { mutableStateOf(false) }
  var lockedIncomingSlot by remember { mutableIntStateOf(-1) }
  var pendingTrackId by remember { mutableStateOf<String?>(null) }
  var pendingSetAtMs by remember { mutableLongStateOf(0L) }
  var lastKnownPrevTrack by remember { mutableStateOf(prevTrack) }
  var lastKnownNextTrack by remember { mutableStateOf(nextTrack) }
  var swipeAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

  // Tonearm vertical lift state: 0f = seated on vinyl groove, 1f = lifted clear off vinyl
  var isTonearmCueLifted by remember { mutableStateOf(false) }

  val currentBassProvider by rememberUpdatedState(bassEnergyProvider)
  val bounceStrength = if (settings.coverBeatBounce) settings.coverBounceIntensity.coerceIn(0f, 2f) else 0f
  var smoothedBass by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying, bounceStrength) {
    if (!isPlaying || bounceStrength <= 0.01f) {
      smoothedBass = 0f
      return@LaunchedEffect
    }
    var prevMs = withInfiniteAnimationFrameMillis { it }
    while (isActive) {
      withInfiniteAnimationFrameMillis { nowMs ->
        val dt = ((nowMs - prevMs).coerceIn(1L, 50L)) / 1000f
        prevMs = nowMs
        val target = currentBassProvider().coerceIn(0f, 1.5f)
        val blend = (dt * 18f).coerceIn(0.12f, 0.65f)
        smoothedBass += (target - smoothedBass) * blend
      }
    }
  }

  // Keep prev/next snapshots synced whenever settled on the active track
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

  // Handle external / button / auto-advance track changes with smooth vinyl slide + tonearm lift/drop
  LaunchedEffect(track?.id) {
    val incomingTrack = track
    val activeTrack = slotTracks[activeSlot]
    if (incomingTrack == null) {
      slotTracks[activeSlot] = null
      slotTracks[1 - activeSlot] = null
      lockedIncomingSlot = -1
      pendingTrackId = null
      isTransitionActive = false
      isTonearmCueLifted = false
      progressAnim.snapTo(0f)
      return@LaunchedEffect
    }

    if (activeTrack == null) {
      slotTracks[activeSlot] = incomingTrack
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      return@LaunchedEffect
    }

    // If this emission matches a transition already triggered by our vinyl swipe, finalize cleanly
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

    // If a swipe just started committing a track and the old track ID briefly re-emitted, ignore it
    if (pendingTrackId != null && (SystemClock.uptimeMillis() - pendingSetAtMs) < 900L) {
      return@LaunchedEffect
    }
    pendingTrackId = null

    if (!isStageVisible) {
      slotTracks[activeSlot] = incomingTrack
      slotTracks[1 - activeSlot] = null
      lockedIncomingSlot = -1
      isTransitionActive = false
      isTonearmCueLifted = false
      progressAnim.snapTo(0f)
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      return@LaunchedEffect
    }

    // If an earlier programmatic slide was interrupted, settle it immediately before sliding to the newest track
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
    isTransitionActive = true
    isTonearmCueLifted = true

    try {
      // Brief mechanical lift of tonearm before record glides out
      delay(65L)
      progressAnim.animateTo(
        targetValue = slideTarget,
        animationSpec = spring(
          dampingRatio = 0.86f,
          stiffness = 215f,
          visibilityThreshold = 0.002f
        )
      )
      activeSlot = incomingSlot
      slotTracks[1 - incomingSlot] = null
      lockedIncomingSlot = -1
      progressAnim.snapTo(0f)
      lastKnownPrevTrack = prevTrack
      lastKnownNextTrack = nextTrack
      isTransitionActive = false
      // Hover briefly over the new groove before gently dropping the needle
      delay(130L)
      isTonearmCueLifted = false
    } catch (ce: kotlinx.coroutines.CancellationException) {
      if (lockedIncomingSlot in 0..1) {
        activeSlot = lockedIncomingSlot
        slotTracks[1 - activeSlot] = null
        lockedIncomingSlot = -1
      }
      progressAnim.snapTo(0f)
      isTransitionActive = false
      isTonearmCueLifted = false
      throw ce
    }
  }

  // Soft motion blur speed monitor (runs ONLY while vinyl is moving or settling; 0 overhead at rest)
  var instSpeedNormPerSec by remember { mutableFloatStateOf(0f) }
  val isMotionActive = isDragging || isTransitionActive || isTonearmCueLifted ||
    abs(progressAnim.value) > 0.0005f || instSpeedNormPerSec > 0.01f

  LaunchedEffect(isMotionActive) {
    if (!isMotionActive) {
      instSpeedNormPerSec = 0f
      return@LaunchedEffect
    }
    var prevVal = progressAnim.value
    var prevTimeNs = withFrameNanos { it }
    while (isActive) {
      withFrameNanos { nowNs ->
        val curVal = progressAnim.value
        val dtSec = ((nowNs - prevTimeNs).coerceIn(1_000_000L, 50_000_000L)) / 1_000_000_000f
        val frameVel = abs(curVal - prevVal) / dtSec
        val targetSpeed = maxOf(frameVel, abs(progressAnim.velocity))
        val blend = if (targetSpeed > instSpeedNormPerSec) 0.55f else 0.28f
        instSpeedNormPerSec += (targetSpeed - instSpeedNormPerSec) * blend
        if (abs(curVal) < 0.0005f && targetSpeed < 0.01f && instSpeedNormPerSec < 0.02f) {
          instSpeedNormPerSec = 0f
        }
        prevVal = curVal
        prevTimeNs = nowNs
      }
    }
  }

  val motionBlurDp = ((instSpeedNormPerSec - 0.25f) * 1.65f).coerceIn(0f, 6.5f)

  // Tonearm swing angle (0f = parked outside vinyl, 1f = positioned over outer groove)
  val targetEngage = when {
    isDragging && abs(progressAnim.value) > 0.02f -> 0.24f
    isTransitionActive -> 0.14f
    isTonearmCueLifted -> 0.92f
    isPlaying -> 1f
    else -> 0f
  }
  val tonearmEngage by animateFloatAsState(
    targetValue = targetEngage,
    animationSpec = if (isTonearmCueLifted || isTransitionActive) {
      spring(dampingRatio = 0.80f, stiffness = 240f)
    } else {
      spring(dampingRatio = 0.78f, stiffness = 175f)
    },
    label = "vinylTonearmEngage"
  )

  // Tonearm vertical cue lift (0f = seated gently on vinyl, 1f = lifted above vinyl)
  val targetLift = when {
    isDragging && abs(progressAnim.value) > 0.015f -> 1f
    isTransitionActive || isTonearmCueLifted -> 1f
    !isPlaying -> 0.30f
    else -> 0f
  }
  val tonearmLift by animateFloatAsState(
    targetValue = targetLift,
    animationSpec = if (targetLift > 0.5f) {
      spring(dampingRatio = 0.74f, stiffness = 390f)
    } else {
      spring(dampingRatio = 0.76f, stiffness = 115f)
    },
    label = "vinylTonearmLift"
  )

  // Track playback progress so the tonearm sweeps from the outer vinyl edge (0f) to the artwork label rim (1f)
  val rawPosMs = positionMsProvider()
  val targetTrackProgress = when {
    track == null || durationMs <= 0L -> 0f
    isTransitionActive || pendingTrackId != null -> 0f
    !hasAudioStarted && rawPosMs <= 0L -> 0f
    else -> (rawPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  }
  val smoothTrackProgress by animateFloatAsState(
    targetValue = targetTrackProgress,
    animationSpec = tween(durationMillis = 260, easing = LinearEasing),
    label = "vinylTonearmTrackProgress"
  )

  val c1 = ambientPalette.primary
  val c2 = ambientPalette.secondary
  val localDensity = LocalDensity.current

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = if (fullBleedPortrait) Alignment.TopStart else Alignment.Center
  ) {
    val sizeScale = (settings.coverDiscSizePercent / 100f).coerceIn(0.60f, 1.30f)
    val discDp: Dp
    val labelDp: Dp
    val discCenterX: Dp
    val discCenterY: Dp

    if (fullBleedPortrait) {
      val maxSafeDiscByH = (maxHeight + 8.dp).coerceAtLeast(180.dp)
      val basePortraitDiscDp = maxWidth * 1.48f
      discDp = (basePortraitDiscDp * sizeScale).coerceIn(180.dp, minOf(maxWidth * 1.64f, maxSafeDiscByH))
      labelDp = (discDp * 0.52f).coerceAtLeast(56.dp)
      val discRadiusDp = discDp / 2f
      val rightEdgeTarget = maxWidth * 0.87f
      discCenterX = rightEdgeTarget - discRadiusDp
      val maxCenterY = (maxHeight - discRadiusDp - 6.dp).coerceAtLeast(discRadiusDp * 0.42f)
      discCenterY = (discRadiusDp - 14.dp).coerceAtMost(maxCenterY)
    } else {
      val availableMin = minOf(maxWidth, maxHeight)
      val baseDiscDp = when {
        isCompactHeight || availableMin < 240.dp -> (availableMin * 0.64f).coerceIn(112.dp, 228.dp)
        else -> (availableMin * 0.73f).coerceIn(170.dp, 296.dp)
      }
      discDp = (baseDiscDp * sizeScale).coerceIn(96.dp, (availableMin * 0.90f).coerceAtLeast(96.dp))
      labelDp = (discDp * 0.44f).coerceAtLeast(44.dp)
      discCenterX = maxWidth / 2f
      discCenterY = maxHeight / 2f
    }

    val stageWidthPx = with(localDensity) { maxWidth.toPx() }
    val discCenterXPx = with(localDensity) { discCenterX.toPx() }
    val discCenterYPx = with(localDensity) { discCenterY.toPx() }
    val discPx = with(localDensity) { discDp.toPx() }
    val discRadiusPx = discPx / 2f
    val statusBarTopPx = with(localDensity) { statusBarTopDp.toPx() }
    val arcDropPx = with(localDensity) { 26.dp.toPx() }

    // Directional exit/enter spans guarantee both edges clear the viewport completely
    val leftSpanPx = max(discCenterXPx + discRadiusPx + with(localDensity) { 32.dp.toPx() }, stageWidthPx * 0.96f)
    val rightSpanPx = max((stageWidthPx - discCenterXPx) + discRadiusPx + with(localDensity) { 32.dp.toPx() }, stageWidthPx * 0.96f)
    val dragReferencePx = max(stageWidthPx * 0.72f, with(localDensity) { 220.dp.toPx() })

    val swipeGestureModifier = Modifier.pointerInput(dragReferencePx) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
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
          isDragging = true
          isTransitionActive = false
          isTonearmCueLifted = true
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          val dProg = overSlop / dragReferencePx
          rawVirtualProgress += dProg
          val canPrev = latestPrevTrack?.let { it.id != latestTrack?.id } == true
          val canNext = latestNextTrack?.let { it.id != latestTrack?.id } == true
          val clamped = applyVinylRubberBand(rawVirtualProgress, canPrev = canPrev, canNext = canNext)
          scope.launch { progressAnim.snapTo(clamped) }
        }

        if (dragChange != null && started) {
          horizontalDrag(dragChange.id) { change ->
            val dx = change.positionChange().x
            if (dx != 0f) {
              change.consume()
              velocityTracker.addPosition(change.uptimeMillis, change.position)
              rawVirtualProgress += dx / dragReferencePx
              val canPrev = latestPrevTrack?.let { it.id != latestTrack?.id } == true
              val canNext = latestNextTrack?.let { it.id != latestTrack?.id } == true
              val clamped = applyVinylRubberBand(rawVirtualProgress, canPrev = canPrev, canNext = canNext)
              scope.launch { progressAnim.snapTo(clamped) }
            }
          }

          val vxNorm = (velocityTracker.calculateVelocity().x / dragReferencePx).coerceIn(-6f, 6f)
          isDragging = false
          val curP = progressAnim.value
          val targetNextTrack = latestNextTrack?.takeIf { it.id != latestTrack?.id }
          val targetPrevTrack = latestPrevTrack?.takeIf { it.id != latestTrack?.id }

          val commitNext = targetNextTrack != null &&
            (curP < -0.26f || (curP < -0.04f && vxNorm < -0.85f) || vxNorm < -1.75f)
          val commitPrev = !commitNext && targetPrevTrack != null &&
            (curP > 0.26f || (curP > 0.04f && vxNorm > 0.85f) || vxNorm > 1.75f)

          swipeAnimJob = scope.launch {
            if (commitNext && targetNextTrack != null) {
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = targetNextTrack
              lockedIncomingSlot = incomingSlot
              pendingTrackId = targetNextTrack.id
              pendingSetAtMs = SystemClock.uptimeMillis()
              isTransitionActive = true
              isTonearmCueLifted = true
              latestOnSwipeNext()
              progressAnim.animateTo(
                targetValue = -1f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.86f,
                  stiffness = 240f,
                  visibilityThreshold = 0.002f
                )
              )
              activeSlot = incomingSlot
              slotTracks[1 - incomingSlot] = null
              lockedIncomingSlot = -1
              progressAnim.snapTo(0f)
              isTransitionActive = false
              delay(120L)
              isTonearmCueLifted = false
            } else if (commitPrev && targetPrevTrack != null) {
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = targetPrevTrack
              lockedIncomingSlot = incomingSlot
              pendingTrackId = targetPrevTrack.id
              pendingSetAtMs = SystemClock.uptimeMillis()
              isTransitionActive = true
              isTonearmCueLifted = true
              latestOnSwipePrev()
              progressAnim.animateTo(
                targetValue = 1f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.86f,
                  stiffness = 240f,
                  visibilityThreshold = 0.002f
                )
              )
              activeSlot = incomingSlot
              slotTracks[1 - incomingSlot] = null
              lockedIncomingSlot = -1
              progressAnim.snapTo(0f)
              isTransitionActive = false
              delay(120L)
              isTonearmCueLifted = false
            } else {
              progressAnim.animateTo(
                targetValue = 0f,
                initialVelocity = vxNorm,
                animationSpec = spring(
                  dampingRatio = 0.78f,
                  stiffness = 340f,
                  visibilityThreshold = 0.001f
                )
              )
              isTonearmCueLifted = false
            }
          }
        } else {
          isDragging = false
          if (abs(progressAnim.value) < 0.002f && !isTransitionActive) {
            isTonearmCueLifted = false
          }
        }
      }
    }

    val platterScale = 0.74f + 0.26f * platterRevealProgress.coerceIn(0f, 1f)

    val discBoxModifier = if (fullBleedPortrait) {
      Modifier
        .wrapContentSize(align = Alignment.TopStart, unbounded = true)
        .offset(
          x = discCenterX - discDp / 2f,
          y = discCenterY - discDp / 2f
        )
        .requiredSize(discDp)
    } else {
      Modifier.size(discDp)
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(swipeGestureModifier),
      contentAlignment = if (fullBleedPortrait) Alignment.TopStart else Alignment.Center
    ) {
      Box(
        modifier = discBoxModifier,
        contentAlignment = Alignment.Center
      ) {
        // Stationary unscaled guide box so shared-element target bounds match the full-size vinyl label cleanly
        Box(
          modifier = Modifier
            .size(labelDp)
            .onGloballyPositioned { coords ->
              if (reportSharedLabelBounds && coords.isAttached) {
                sharedTransition?.updateVinylCenterLabelBounds(coords)
              }
            }
        )

        // Soft ambient bass-reactive halo behind the vinyl platter
        if (platterRevealProgress > 0.05f) {
          var cachedRadius by remember { mutableFloatStateOf(-1f) }
          var cachedHaloBrush by remember(c1, c2) { mutableStateOf<Brush?>(null) }

          Canvas(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                val bass = if (isPlaying && bounceStrength > 0.01f) smoothedBass else 0.08f
                val bounce = 1f + (bass.toDouble().pow(1.25).toFloat() * 0.16f * bounceStrength).coerceIn(0f, 0.28f)
                val haloScale = bounce * (1.14f + bass * 0.14f) * platterScale
                scaleX = haloScale
                scaleY = haloScale
                alpha = platterRevealProgress
              }
          ) {
            val bass = if (isPlaying && bounceStrength > 0.01f) smoothedBass else 0.08f
            val glowAlpha = if (isPlaying && bounceStrength > 0.01f) {
              ((0.28f + bass * 0.42f) * bounceStrength.coerceIn(0.35f, 1.35f)).coerceIn(0f, 0.85f)
            } else {
              0.22f
            }
            val radius = size.minDimension / 2f
            val brush = if (cachedHaloBrush != null && abs(cachedRadius - radius) < 0.5f) {
              cachedHaloBrush!!
            } else {
              Brush.radialGradient(
                colorStops = arrayOf(
                  0.56f to c1.copy(alpha = 0.68f),
                  0.80f to c2.copy(alpha = 0.36f),
                  1.0f to Color.Transparent
                ),
                center = center,
                radius = radius
              ).also {
                cachedRadius = radius
                cachedHaloBrush = it
              }
            }
            drawCircle(
              brush = brush,
              radius = radius,
              center = center,
              alpha = glowAlpha
            )
          }
        }

        val curProgress = progressAnim.value
        val previewTrack = when {
          lockedIncomingSlot in 0..1 -> slotTracks[lockedIncomingSlot]
          curProgress < -0.002f -> nextTrack?.takeIf { it.id != slotTracks[activeSlot]?.id }
          curProgress > 0.002f -> prevTrack?.takeIf { it.id != slotTracks[activeSlot]?.id }
          else -> null
        }

        // Render incoming slot first (or both ordered smoothly) so active & incoming glide seamlessly
        for (slotIdx in 0..1) {
          val isActive = slotIdx == activeSlot
          val slotTrack = if (isActive) slotTracks[activeSlot] else previewTrack
          val normalizedU = when {
            isActive -> curProgress
            curProgress < -0.002f -> 1f + curProgress
            curProgress > 0.002f -> curProgress - 1f
            else -> 2f
          }

          if (slotTrack != null && abs(normalizedU) <= 1.05f) {
            val isSliding = abs(normalizedU) > 0.002f
            val tx = if (normalizedU < 0f) normalizedU * leftSpanPx else normalizedU * rightSpanPx
            val ty = (normalizedU * normalizedU) * arcDropPx
            val rollDeg = normalizedU * 16f
            val depthScale = 1f - abs(normalizedU) * 0.08f
            val slotAlpha = (1f - abs(normalizedU).pow(2.2f) * 0.22f).coerceIn(0f, 1f)

            val blurMod = if (isSliding && motionBlurDp > 0.25f) {
              Modifier.blur(motionBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            } else {
              Modifier
            }

            Box(
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  translationX = tx
                  translationY = ty
                  rotationZ = rollDeg
                  scaleX = platterScale * depthScale
                  scaleY = platterScale * depthScale
                  alpha = platterRevealProgress * slotAlpha
                }
                .then(blurMod),
              contentAlignment = Alignment.Center
            ) {
              VinylRecordPlatter(
                displayTrack = slotTrack,
                labelDp = labelDp,
                fullBleedPortrait = fullBleedPortrait,
                isPrimaryActive = isActive,
                isPlaying = isPlaying,
                phase = phase,
                smoothedBass = smoothedBass,
                bounceStrength = bounceStrength,
                settings = settings,
                canLoadArtwork = canLoadArtwork,
                artworkCacheOnly = artworkCacheOnly,
                centerLabelAlpha = if (isActive) centerLabelAlpha else 1f
              )
            }
          }
        }
      }

      // Rechord-inspired brushed silver S-curved tonearm extending up into the status bar
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = platterRevealProgress
            translationX = (1f - platterRevealProgress) * 18.dp.toPx()
          }
      ) {
        val pivot = if (fullBleedPortrait) {
          val safeBarTop = maxOf(statusBarTopPx, 24.dp.toPx())
          Offset(
            x = size.width * 0.905f,
            y = safeBarTop + (size.width * 0.082f).coerceIn(26.dp.toPx(), 42.dp.toPx())
          )
        } else {
          Offset(
            x = discCenterXPx + discRadiusPx * 0.86f,
            y = discCenterYPx - discRadiusPx * 0.74f
          )
        }

        val discCenter = Offset(discCenterXPx, discCenterYPx)
        val grooveAngleRad = Math.toRadians(if (fullBleedPortrait) 32.0 else 36.0)
        val outerStartR = discRadiusPx * 0.945f
        val innerEndR = discRadiusPx * if (fullBleedPortrait) 0.542f else 0.472f
        val needleTarget = Offset(
          x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
          y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
        )
        val rawDx = needleTarget.x - pivot.x
        val rawDy = needleTarget.y - pivot.y
        val armLen = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat().coerceAtLeast(110.dp.toPx())
        val u = Offset(rawDx / armLen, rawDy / armLen)
        val n = Offset(-u.y, u.x)

        val capsuleW = if (fullBleedPortrait) {
          (size.width * 0.148f).coerceIn(44.dp.toPx(), 66.dp.toPx())
        } else {
          (discRadiusPx * 0.30f).coerceIn(34.dp.toPx(), 58.dp.toPx())
        }

        // Stationary dark vertical capsule base + cue-rest lever
        val capsuleCenterX = pivot.x - capsuleW * 0.06f
        val capsuleTopY = pivot.y - capsuleW * 0.62f
        val capsuleHeight = capsuleW * 1.82f
        drawRoundRect(
          color = Color.Black.copy(alpha = 0.45f),
          topLeft = Offset(capsuleCenterX - capsuleW / 2f + 2.dp.toPx(), capsuleTopY + 5.dp.toPx()),
          size = Size(capsuleW, capsuleHeight),
          cornerRadius = CornerRadius(capsuleW / 2f, capsuleW / 2f)
        )
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1F222A), Color(0xFF121419), Color(0xFF0B0C10)),
            startY = capsuleTopY,
            endY = capsuleTopY + capsuleHeight
          ),
          topLeft = Offset(capsuleCenterX - capsuleW / 2f, capsuleTopY),
          size = Size(capsuleW, capsuleHeight),
          cornerRadius = CornerRadius(capsuleW / 2f, capsuleW / 2f)
        )
        drawRoundRect(
          color = Color.White.copy(alpha = 0.09f),
          topLeft = Offset(capsuleCenterX - capsuleW / 2f, capsuleTopY),
          size = Size(capsuleW, capsuleHeight),
          cornerRadius = CornerRadius(capsuleW / 2f, capsuleW / 2f),
          style = Stroke(width = 1.dp.toPx())
        )

        val ringCenter = Offset(capsuleCenterX, pivot.y)
        val ringRadius = capsuleW * 0.39f
        drawCircle(
          color = Color(0xFF07080B),
          radius = ringRadius + 2.dp.toPx(),
          center = ringCenter
        )
        drawCircle(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFFF1F5F9), Color(0xFF64748B), Color(0xFFCBD5E1)),
            start = Offset(ringCenter.x - ringRadius, ringCenter.y - ringRadius),
            end = Offset(ringCenter.x + ringRadius, ringCenter.y + ringRadius)
          ),
          radius = ringRadius,
          center = ringCenter,
          style = Stroke(width = (capsuleW * 0.085f).coerceIn(3.dp.toPx(), 5.5.dp.toPx()))
        )
        drawCircle(
          color = Color(0xFF0D0F14),
          radius = ringRadius * 0.72f,
          center = ringCenter
        )

        // Small diagonal cue-rest lever + white ball tip on lower-right of capsule (moves slightly with cue lift)
        val cueStart = Offset(capsuleCenterX + capsuleW * 0.14f, pivot.y + capsuleW * 0.70f)
        val cueEnd = Offset(
          capsuleCenterX + capsuleW * 0.56f,
          pivot.y + capsuleW * (0.90f - 0.10f * tonearmLift)
        )
        drawLine(
          color = Color(0xFF94A3B8),
          start = cueStart,
          end = cueEnd,
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round
        )
        drawCircle(
          color = Color(0xFFF8FAFC),
          radius = 2.6.dp.toPx(),
          center = cueEnd
        )

        // Rotating & vertically lifting tonearm assembly (parked cleanly outside vinyl rim, 0 deg outer edge -> inner label rim)
        val parkDeltaDeg = computeTonearmParkDeltaDeg(
          pivot = pivot,
          discCenter = discCenter,
          outerAnchorPt = needleTarget,
          armLen = armLen,
          discRadiusPx = discRadiusPx,
          viewportWidthPx = size.width,
          rightMarginPx = if (fullBleedPortrait) 26.dp.toPx() else 18.dp.toPx()
        )
        val trackSweepDeltaDeg = computeTonearmSweepDeltaDeg(
          pivot = pivot,
          discCenter = discCenter,
          outerAnchorPt = needleTarget,
          armLen = armLen,
          outerStartR = outerStartR,
          innerEndR = innerEndR,
          playbackProgress = smoothTrackProgress
        )
        val armAngleDeg = parkDeltaDeg * (1f - tonearmEngage) + trackSweepDeltaDeg * tonearmEngage
        val liftShift = Offset(-2.6.dp.toPx() * tonearmLift, -6.0.dp.toPx() * tonearmLift)
        val armScale = 1f + 0.022f * tonearmLift

        rotate(degrees = armAngleDeg, pivot = pivot) {
          fun liftPt(pt: Offset): Offset {
            val scaled = pivot + (pt - pivot) * armScale
            val distRatio = (hypot((pt.x - pivot.x).toDouble(), (pt.y - pivot.y).toDouble()).toFloat() / armLen).coerceIn(0f, 1.1f)
            return scaled + liftShift * distRatio
          }

          val cwRodEnd = liftPt(pivot - u * (armLen * 0.175f))
          val cwBodyStart = liftPt(pivot - u * (armLen * 0.072f))
          val cwBodyEnd = liftPt(pivot - u * (armLen * 0.165f))
          val cwWidth = (capsuleW * 0.32f).coerceIn(11.dp.toPx(), 20.dp.toPx())

          val wandStart = pivot + u * (capsuleW * 0.12f)
          val midStraight = liftPt(pivot + u * (armLen * 0.73f) - n * (armLen * 0.038f))
          val bendControl = liftPt(pivot + u * (armLen * 0.845f) - n * (armLen * 0.042f))
          val collarStart = liftPt(pivot + u * (armLen * 0.878f) - n * (armLen * 0.014f))
          val collarEnd = liftPt(pivot + u * (armLen * 0.906f) - n * (armLen * 0.008f))
          val headshellTip = liftPt(needleTarget)

          val wandWidth = if (fullBleedPortrait) 5.6.dp.toPx() else (discRadiusPx * 0.032f).coerceIn(3.5.dp.toPx(), 5.2.dp.toPx())
          val shadowOffset = Offset(
            (3.5f + 7.5f * tonearmLift).dp.toPx(),
            (7.0f + 12.0f * tonearmLift).dp.toPx()
          )
          val shadowAlpha = (0.44f - 0.22f * tonearmLift).coerceIn(0.18f, 0.45f)
          val shadowExtraWidth = (2.0f + 4.5f * tonearmLift).dp.toPx()

          val shadowWand = Path().apply {
            moveTo(cwBodyEnd.x + shadowOffset.x, cwBodyEnd.y + shadowOffset.y)
            lineTo(pivot.x + shadowOffset.x, pivot.y + shadowOffset.y)
            lineTo(midStraight.x + shadowOffset.x, midStraight.y + shadowOffset.y)
            quadraticTo(
              bendControl.x + shadowOffset.x,
              bendControl.y + shadowOffset.y,
              collarStart.x + shadowOffset.x,
              collarStart.y + shadowOffset.y
            )
            lineTo(headshellTip.x + shadowOffset.x, headshellTip.y + shadowOffset.y)
          }
          drawPath(
            path = shadowWand,
            color = Color.Black.copy(alpha = shadowAlpha),
            style = Stroke(width = wandWidth + shadowExtraWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          drawLine(
            color = Color(0xFF475569),
            start = pivot,
            end = cwRodEnd,
            strokeWidth = wandWidth * 0.82f,
            cap = StrokeCap.Round
          )
          drawLine(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFF64748B), Color(0xFFF1F5F9), Color(0xFF94A3B8)),
              start = cwBodyStart - n * (cwWidth * 0.5f),
              end = cwBodyStart + n * (cwWidth * 0.5f)
            ),
            start = cwBodyStart,
            end = cwBodyEnd,
            strokeWidth = cwWidth,
            cap = StrokeCap.Butt
          )
          drawLine(
            color = Color(0xFF1E293B),
            start = cwBodyEnd + u * 2.dp.toPx(),
            end = cwBodyEnd - u * 1.5.dp.toPx(),
            strokeWidth = cwWidth + 0.5.dp.toPx(),
            cap = StrokeCap.Butt
          )
          drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = cwBodyStart + n * (cwWidth * 0.32f),
            end = cwBodyEnd + u * 2.dp.toPx() + n * (cwWidth * 0.32f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
          )

          val wandPath = Path().apply {
            moveTo(wandStart.x, wandStart.y)
            lineTo(midStraight.x, midStraight.y)
            quadraticTo(bendControl.x, bendControl.y, collarStart.x, collarStart.y)
            lineTo(collarEnd.x, collarEnd.y)
          }
          drawPath(
            path = wandPath,
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
              start = wandStart,
              end = collarEnd
            ),
            style = Stroke(width = wandWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
          )
          val highlightPath = Path().apply {
            val hlShift = n * (wandWidth * 0.22f)
            moveTo(wandStart.x + hlShift.x, wandStart.y + hlShift.y)
            lineTo(midStraight.x + hlShift.x, midStraight.y + hlShift.y)
            quadraticTo(
              bendControl.x + hlShift.x,
              bendControl.y + hlShift.y,
              collarStart.x + hlShift.x,
              collarStart.y + hlShift.y
            )
          }
          drawPath(
            path = highlightPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          val blockCenter = pivot + u * (capsuleW * 0.04f)
          val blockHalfW = capsuleW * 0.21f
          val blockHalfH = capsuleW * 0.30f
          val blockPath = Path().apply {
            val tl = blockCenter - u * blockHalfH + n * blockHalfW
            val tr = blockCenter - u * blockHalfH - n * blockHalfW
            val br = blockCenter + u * blockHalfH - n * blockHalfW
            val bl = blockCenter + u * blockHalfH + n * blockHalfW
            moveTo(tl.x, tl.y)
            lineTo(tr.x, tr.y)
            lineTo(br.x, br.y)
            lineTo(bl.x, bl.y)
            close()
          }
          drawPath(
            path = blockPath,
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF64748B)),
              start = blockCenter + n * blockHalfW,
              end = blockCenter - n * blockHalfW
            )
          )
          drawPath(
            path = blockPath,
            color = Color.White.copy(alpha = 0.55f),
            style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
          )
          drawCircle(
            color = Color(0xFF334155),
            radius = (capsuleW * 0.040f).coerceIn(1.8.dp.toPx(), 2.8.dp.toPx()),
            center = blockCenter - u * (blockHalfH * 0.36f)
          )
          drawCircle(
            color = Color(0xFF1E293B),
            radius = (capsuleW * 0.036f).coerceIn(1.6.dp.toPx(), 2.5.dp.toPx()),
            center = blockCenter + u * (blockHalfH * 0.32f)
          )

          val collarW = wandWidth * 1.75f
          drawLine(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF475569)),
              start = collarStart + n * (collarW * 0.5f),
              end = collarStart - n * (collarW * 0.5f)
            ),
            start = collarStart,
            end = collarEnd,
            strokeWidth = collarW,
            cap = StrokeCap.Butt
          )
          val collarMid = Offset((collarStart.x + collarEnd.x) / 2f, (collarStart.y + collarEnd.y) / 2f)
          drawLine(
            color = Color(0xFF334155),
            start = collarMid + n * (collarW * 0.5f),
            end = collarMid - n * (collarW * 0.5f),
            strokeWidth = 1.dp.toPx()
          )

          val hsRaw = headshellTip - collarEnd
          val hsLen = hypot(hsRaw.x.toDouble(), hsRaw.y.toDouble()).toFloat().coerceAtLeast(14.dp.toPx())
          val hDir = Offset(hsRaw.x / hsLen, hsRaw.y / hsLen)
          val hPerp = Offset(-hDir.y, hDir.x)
          val hsBodyEnd = headshellTip - hDir * 4.5.dp.toPx()
          val hsWidth = collarW * 1.12f

          val hsPath = Path().apply {
            val halfTop = hsWidth * 0.52f
            val halfBot = hsWidth * 0.44f
            val p1 = collarEnd + hPerp * halfTop
            val p2 = collarEnd - hPerp * halfTop
            val p3 = hsBodyEnd - hPerp * halfBot
            val p4 = hsBodyEnd + hPerp * halfBot
            moveTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
            lineTo(p4.x, p4.y)
            close()
          }
          drawPath(
            path = hsPath,
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFF262A34), Color(0xFF121419)),
              start = collarEnd + hPerp * (hsWidth * 0.5f),
              end = collarEnd - hPerp * (hsWidth * 0.5f)
            )
          )
          drawPath(
            path = hsPath,
            color = Color.White.copy(alpha = 0.14f),
            style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Round)
          )

          val screwsCenter = collarEnd + hDir * ((hsLen - 4.5.dp.toPx()) * 0.34f)
          val screwOffset = hsWidth * 0.21f
          for (sign in listOf(-1f, 1f)) {
            val sc = screwsCenter + hPerp * (screwOffset * sign)
            drawCircle(color = Color(0xFFE2E8F0), radius = 1.4.dp.toPx(), center = sc)
            drawCircle(color = Color(0xFF0F172A), radius = 0.55.dp.toPx(), center = sc)
          }

          val liftAnchor = collarEnd + hDir * ((hsLen - 4.5.dp.toPx()) * 0.52f) + hPerp * (hsWidth * 0.35f)
          val liftCtrl = liftAnchor + hPerp * (hsWidth * 0.95f) - hDir * 1.dp.toPx()
          val liftTip = liftAnchor + hPerp * (hsWidth * 0.90f) + hDir * 7.5.dp.toPx()
          val liftPath = Path().apply {
            moveTo(liftAnchor.x, liftAnchor.y)
            quadraticTo(liftCtrl.x, liftCtrl.y, liftTip.x, liftTip.y)
          }
          drawPath(
            path = liftPath,
            color = Color(0xFFF8FAFC),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          // Stylus contact glint when seated cleanly on the spinning groove
          if (isPlaying && tonearmLift < 0.12f && tonearmEngage > 0.92f) {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                center = headshellTip,
                radius = 7.dp.toPx()
              ),
              radius = 7.dp.toPx(),
              center = headshellTip
            )
          }

          drawLine(
            color = Color.White,
            start = hsBodyEnd,
            end = headshellTip,
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
          )
          drawCircle(
            color = if (isPlaying && tonearmLift < 0.25f) Color.White else Color.White.copy(alpha = 0.72f),
            radius = 2.1.dp.toPx(),
            center = headshellTip
          )
        }
      }
    }
  }
}

@Composable
private fun VinylRecordPlatter(
  displayTrack: Track?,
  labelDp: Dp,
  fullBleedPortrait: Boolean,
  isPrimaryActive: Boolean,
  isPlaying: Boolean,
  phase: Float,
  smoothedBass: Float,
  bounceStrength: Float,
  settings: AppSettings,
  canLoadArtwork: Boolean,
  artworkCacheOnly: Boolean,
  centerLabelAlpha: Float
) {
  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center
  ) {
    // Stationary drop shadow beneath the black vinyl platter
    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = size.minDimension / 2f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.84f to Color.Black.copy(alpha = 0.56f),
            0.95f to Color.Black.copy(alpha = 0.24f),
            1.0f to Color.Transparent
          ),
          center = Offset(center.x + 2.dp.toPx(), center.y + 10.dp.toPx()),
          radius = radius * 1.06f
        ),
        radius = radius * 1.06f,
        center = Offset(center.x + 2.dp.toPx(), center.y + 10.dp.toPx())
      )
    }

    // Black vinyl platter ONLY receives spin / swing / float / tilt (NO bounce scaling!)
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          if (isPlaying) {
            when (settings.coverAnim) {
              CoverAnimStyle.SPIN -> rotationZ = phase * 360f
              CoverAnimStyle.SWING -> rotationZ = sin(phase * 2f * PI.toFloat() * 2f) * 6f
              CoverAnimStyle.FLOAT -> translationY = sin(phase * 2f * PI.toFloat() * 2f) * 10f
              CoverAnimStyle.TILT_3D -> {
                rotationY = sin(phase * 2f * PI.toFloat() * 2f) * 10f
                rotationX = sin(phase * 2f * PI.toFloat() * 2f + 1.2f) * 6f
                cameraDistance = 14f * density
              }
              CoverAnimStyle.PULSE, CoverAnimStyle.NONE -> Unit
            }
          }
        }
    ) {
      val radius = size.minDimension / 2f
      val grooveInnerR = radius * if (fullBleedPortrait) 0.515f else 0.462f
      val grooveOuterR = radius * 0.968f

      // Deep obsidian-black vinyl base
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF191B21),
            0.46f to Color(0xFF0B0C10),
            0.84f to Color(0xFF13151B),
            0.975f to Color(0xFF07080B),
            1.0f to Color(0xFF282C36)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )

      // Crisp concentric micro-grooves with realistic track break bands
      val grooveCount = 46
      for (i in 0 until grooveCount) {
        val t = i.toFloat() / (grooveCount - 1)
        val r = grooveInnerR + (grooveOuterR - grooveInnerR) * t
        val isTrackBreak = (i == 9 || i == 20 || i == 31 || i == 40)
        val grooveAlpha = when {
          isTrackBreak -> 0.19f
          i % 3 == 0 -> 0.085f
          i % 2 == 0 -> 0.05f
          else -> 0.028f
        }
        drawCircle(
          color = Color.White.copy(alpha = grooveAlpha),
          radius = r,
          center = center,
          style = Stroke(width = if (isTrackBreak) 1.35.dp.toPx() else 0.72.dp.toPx())
        )
      }

      // Subtle anisotropic vinyl pressing grain streaks that spin with the black vinyl
      drawArc(
        brush = Brush.sweepGradient(
          0.00f to Color.Transparent,
          0.06f to Color.White.copy(alpha = 0.045f),
          0.12f to Color.Transparent,
          0.34f to Color.Transparent,
          0.39f to Color.White.copy(alpha = 0.038f),
          0.45f to Color.Transparent,
          0.71f to Color.Transparent,
          0.77f to Color.White.copy(alpha = 0.042f),
          0.83f to Color.Transparent,
          1.00f to Color.Transparent
        ),
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = true,
        topLeft = Offset(center.x - grooveOuterR, center.y - grooveOuterR),
        size = Size(grooveOuterR * 2f, grooveOuterR * 2f)
      )

      // Faint spinning micro-glints on track-break bands so vinyl rotation reads immediately
      val glintAngles = floatArrayOf(24f, 148f, 265f)
      val glintRadii = floatArrayOf(
        grooveInnerR + (grooveOuterR - grooveInnerR) * (9f / 45f),
        grooveInnerR + (grooveOuterR - grooveInnerR) * (20f / 45f),
        grooveInnerR + (grooveOuterR - grooveInnerR) * (31f / 45f)
      )
      for (g in glintAngles.indices) {
        val gr = glintRadii[g]
        drawArc(
          color = Color.White.copy(alpha = 0.16f),
          startAngle = glintAngles[g],
          sweepAngle = 24f,
          useCenter = false,
          topLeft = Offset(center.x - gr, center.y - gr),
          size = Size(gr * 2f, gr * 2f),
          style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )
      }
    }

    // Stationary studio lighting reflections & chamfer rings (room lighting stays anchored while vinyl spins underneath)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = size.minDimension / 2f
      val grooveInnerR = radius * if (fullBleedPortrait) 0.515f else 0.462f

      drawArc(
        brush = Brush.sweepGradient(
          0.00f to Color.Transparent,
          0.08f to Color.White.copy(alpha = 0.14f),
          0.16f to Color.White.copy(alpha = 0.04f),
          0.24f to Color.Transparent,
          0.52f to Color.Transparent,
          0.60f to Color.White.copy(alpha = 0.11f),
          0.68f to Color.White.copy(alpha = 0.03f),
          0.76f to Color.Transparent,
          1.00f to Color.Transparent
        ),
        startAngle = -35f,
        sweepAngle = 360f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f)
      )

      drawCircle(
        color = Color.White.copy(alpha = 0.18f),
        radius = radius - 1.dp.toPx(),
        center = center,
        style = Stroke(width = 1.2.dp.toPx())
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.13f),
        radius = grooveInnerR * 0.985f,
        center = center,
        style = Stroke(width = 1.dp.toPx())
      )
    }

    // Stationary (non-spinning) circular center album art label — receives beat bounce ONLY!
    val labelModifier = Modifier
      .size(labelDp)
      .graphicsLayer {
        alpha = centerLabelAlpha
        val bounce = if (isPlaying && bounceStrength > 0.01f) {
          1f + (smoothedBass.toDouble().pow(1.25).toFloat() * 0.065f * bounceStrength).coerceIn(0f, 0.11f)
        } else 1f
        val pulse = if (isPlaying && settings.coverAnim == CoverAnimStyle.PULSE) {
          1f + 0.03f * sin(phase * 2f * PI.toFloat() * 4f)
        } else 1f
        scaleX = bounce * pulse
        scaleY = bounce * pulse
      }
      .clip(CircleShape)
      .border(1.5.dp, Color.Black.copy(alpha = 0.72f), CircleShape)
      .let { if (isPrimaryActive) it.testTag("vinyl_center_label") else it }

    Box(
      modifier = labelModifier,
      contentAlignment = Alignment.Center
    ) {
      Crossfade(
        targetState = displayTrack?.artworkPath ?: "",
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "vinylLabelArtCrossfade"
      ) { artPath ->
        CoverArtImage(
          artworkPath = if (canLoadArtwork) artPath.takeIf { it.isNotEmpty() } else null,
          contentDescription = displayTrack?.title ?: "Now playing artwork",
          thumbnailSizeDp = labelDp,
          cacheOnly = artworkCacheOnly,
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
        )
      }

      // Subtle paper label rim + stationary center spindle collar & hole
      Canvas(modifier = Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f
        drawCircle(
          color = Color.White.copy(alpha = 0.15f),
          radius = r - 1.dp.toPx(),
          center = center,
          style = Stroke(width = 0.8.dp.toPx())
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569)),
            center = center,
            radius = 4.2.dp.toPx()
          ),
          radius = 4.2.dp.toPx(),
          center = center
        )
        drawCircle(
          color = Color(0xFF0A0B0F),
          radius = 2.0.dp.toPx(),
          center = center
        )
      }
    }
  }
}

private fun applyVinylRubberBand(
  rawProgress: Float,
  canPrev: Boolean,
  canNext: Boolean
): Float {
  return when {
    rawProgress < 0f && !canNext -> (rawProgress * 0.24f).coerceAtLeast(-0.20f)
    rawProgress > 0f && !canPrev -> (rawProgress * 0.24f).coerceAtMost(0.20f)
    else -> rawProgress.coerceIn(-1f, 1f)
  }
}

internal fun computeTonearmSweepDeltaDeg(
  pivot: Offset,
  discCenter: Offset,
  outerAnchorPt: Offset,
  armLen: Float,
  outerStartR: Float,
  innerEndR: Float,
  playbackProgress: Float
): Float {
  val clamped = playbackProgress.coerceIn(0f, 1f)
  val targetR = outerStartR + (innerEndR - outerStartR) * clamped
  val dxC = discCenter.x - pivot.x
  val dyC = discCenter.y - pivot.y
  val d = hypot(dxC.toDouble(), dyC.toDouble()).toFloat().coerceAtLeast(1f)
  val toCenterAngle = atan2(dyC.toDouble(), dxC.toDouble())
  val baseArmAngle = atan2((outerAnchorPt.y - pivot.y).toDouble(), (outerAnchorPt.x - pivot.x).toDouble())

  val cosAlpha = ((d * d + armLen * armLen - targetR * targetR) / (2f * d * armLen)).coerceIn(-1f, 1f)
  val alpha = acos(cosAlpha.toDouble())

  val diff = atan2(sin(baseArmAngle - toCenterAngle), cos(baseArmAngle - toCenterAngle))
  val sideSign = if (diff >= 0.0) 1.0 else -1.0
  val desiredAngle = toCenterAngle + sideSign * alpha
  val deltaRad = atan2(sin(desiredAngle - baseArmAngle), cos(desiredAngle - baseArmAngle))
  return Math.toDegrees(deltaRad).toFloat()
}

internal fun computeTonearmParkDeltaDeg(
  pivot: Offset,
  discCenter: Offset,
  outerAnchorPt: Offset,
  armLen: Float,
  discRadiusPx: Float,
  viewportWidthPx: Float,
  rightMarginPx: Float = 26f
): Float {
  val dxC = discCenter.x - pivot.x
  val dyC = discCenter.y - pivot.y
  val d = hypot(dxC.toDouble(), dyC.toDouble()).toFloat().coerceAtLeast(1f)
  val toCenterAngle = atan2(dyC.toDouble(), dxC.toDouble())
  val baseArmAngle = atan2((outerAnchorPt.y - pivot.y).toDouble(), (outerAnchorPt.x - pivot.x).toDouble())
  val diff = atan2(sin(baseArmAngle - toCenterAngle), cos(baseArmAngle - toCenterAngle))
  val sideSign = if (diff >= 0.0) 1.0 else -1.0

  // Rest stylus cleanly outside the black vinyl rim (1.085 * discRadius)
  val parkTargetR = (discRadiusPx * 1.085f).coerceAtMost(d + armLen * 0.94f)
  val cosAlpha = ((d * d + armLen * armLen - parkTargetR * parkTargetR) / (2f * d * armLen)).coerceIn(-1f, 1f)
  val alpha = acos(cosAlpha.toDouble())
  var desiredAngle = toCenterAngle + sideSign * alpha

  // Clamp inward only if needed so the headshell & stylus never swing off the right edge of the viewport
  val maxTipX = (viewportWidthPx - rightMarginPx).coerceAtLeast(pivot.x - armLen * 0.88f)
  val projectedTipX = pivot.x + (armLen * cos(desiredAngle)).toFloat()
  if (projectedTipX > maxTipX && armLen > 1f) {
    val maxCos = ((maxTipX - pivot.x) / armLen).coerceIn(-1f, 1f).toDouble()
    val safeLowerAngle = acos(maxCos)
    if (sin(desiredAngle) >= 0.0 && desiredAngle < safeLowerAngle) {
      desiredAngle = safeLowerAngle
    }
  }

  val deltaRad = atan2(sin(desiredAngle - baseArmAngle), cos(desiredAngle - baseArmAngle))
  return Math.toDegrees(deltaRad).toFloat()
}
