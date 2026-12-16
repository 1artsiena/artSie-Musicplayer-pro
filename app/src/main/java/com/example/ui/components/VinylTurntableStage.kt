package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.CoverAnimStyle
import com.example.model.NowPlayingLayout
import com.example.model.Track
import com.example.model.VinylAppearance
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
import kotlin.math.sqrt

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
  fullBleedLandscape: Boolean = false,
  statusBarTopDp: Dp = 0.dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  platterRevealProgress: Float = 1f,
  centerLabelAlpha: Float = 1f,
  reportSharedLabelBounds: Boolean = true,
  isStageVisible: Boolean = true,
  onSeekToMs: (Long) -> Unit = {},
  onSwipeNext: () -> Unit = {},
  onSwipePrev: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val speed = settings.coverAnimSpeed.coerceIn(0.4f, 2.5f)
  val cycleMs = (14000f / speed).toInt().coerceAtLeast(2500)

  var phase by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(
    isPlaying,
    isStageVisible,
    platterRevealProgress > 0.01f,
    cycleMs,
    settings.coverAnim
  ) {
    if (!isPlaying || !isStageVisible || platterRevealProgress <= 0.01f || settings.coverAnim == CoverAnimStyle.NONE) {
      return@LaunchedEffect
    }
    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val nowNanos = withFrameNanos { it }
      val dtMs = ((nowNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 100f)
      lastFrameNanos = nowNanos
      phase = (phase + dtMs / cycleMs.toFloat()) % 1f
    }
  }

  val latestTrack by rememberUpdatedState(track)
  val latestPrevTrack by rememberUpdatedState(prevTrack)
  val latestNextTrack by rememberUpdatedState(nextTrack)
  val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
  val latestOnSwipePrev by rememberUpdatedState(onSwipePrev)
  val latestOnSeekToMs by rememberUpdatedState(onSeekToMs)
  val latestDurationMs by rememberUpdatedState(durationMs)

  // Persistent two-slot record carousel so incoming discs promote seamlessly with zero frame flash
  var activeSlot by remember { mutableIntStateOf(0) }
  val slotTracks = remember { mutableStateListOf<Track?>(track, null) }
  val progressAnim = remember { Animatable(0f) }

  var isDragging by remember { mutableStateOf(false) }
  var isScrubbingTonearm by remember { mutableStateOf(false) }
  var scrubProgress by remember { mutableFloatStateOf(0f) }
  var pendingSeekProgress by remember { mutableStateOf<Float?>(null) }
  var pendingSeekAtMs by remember { mutableLongStateOf(0L) }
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
      pendingSeekProgress = null
      isScrubbingTonearm = false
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

  // Clear post-drop seek hold cleanly after playback catches up or timeout elapses
  LaunchedEffect(track?.id) {
    pendingSeekProgress = null
    isScrubbingTonearm = false
  }
  LaunchedEffect(pendingSeekAtMs) {
    if (pendingSeekProgress != null) {
      delay(1100L)
      pendingSeekProgress = null
    }
  }

  // Tonearm swing angle (0f = parked outside vinyl, 1f = positioned over groove)
  val targetEngage = when {
    isScrubbingTonearm -> 1f
    isDragging && abs(progressAnim.value) > 0.02f -> 0.24f
    isTransitionActive -> 0.14f
    isTonearmCueLifted -> 0.92f
    isPlaying -> 1f
    else -> 0f
  }
  val tonearmEngage by animateFloatAsState(
    targetValue = targetEngage,
    animationSpec = when {
      isScrubbingTonearm -> spring(dampingRatio = 0.82f, stiffness = 520f)
      isTonearmCueLifted || isTransitionActive -> spring(dampingRatio = 0.80f, stiffness = 240f)
      else -> spring(dampingRatio = 0.78f, stiffness = 175f)
    },
    label = "vinylTonearmEngage"
  )

  // Tonearm vertical cue lift (0f = seated gently on vinyl, 1f = lifted above vinyl)
  val targetLift = when {
    isScrubbingTonearm -> 0.48f
    isDragging && abs(progressAnim.value) > 0.015f -> 1f
    isTransitionActive || isTonearmCueLifted -> 1f
    !isPlaying -> PARKED_TONEARM_LIFT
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
  val scrubGlow by animateFloatAsState(
    targetValue = if (isScrubbingTonearm) 1f else 0f,
    animationSpec = tween(durationMillis = 150),
    label = "vinylTonearmScrubGlow"
  )
  val curSwipeFraction = abs(progressAnim.value).coerceIn(0f, 1f)
  val swipeFloatTarget = when {
    isDragging -> (0.55f + 0.45f * curSwipeFraction).coerceIn(0f, 1f)
    isTransitionActive -> 1f
    else -> 0f
  }
  val swipeFloatLift by animateFloatAsState(
    targetValue = swipeFloatTarget,
    animationSpec = spring(
      dampingRatio = 0.76f,
      stiffness = if (swipeFloatTarget > 0.1f) 360f else 220f
    ),
    label = "vinylSwipeFloatLift"
  )

  // Track playback progress so the tonearm sweeps from the outer vinyl edge (0f) to the artwork label rim (1f)
  val rawPosMs = positionMsProvider()
  val liveFraction = if (durationMs > 0L) (rawPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
  val heldSeek = pendingSeekProgress
  if (heldSeek != null && abs(liveFraction - heldSeek) < 0.025f) {
    pendingSeekProgress = null
  }
  val targetTrackProgress = when {
    track == null || durationMs <= 0L -> 0f
    isTransitionActive || pendingTrackId != null -> 0f
    isScrubbingTonearm -> scrubProgress
    heldSeek != null -> heldSeek
    !hasAudioStarted && rawPosMs <= 0L -> 0f
    else -> liveFraction
  }
  val smoothTrackProgress by animateFloatAsState(
    targetValue = targetTrackProgress,
    animationSpec = tween(durationMillis = 260, easing = LinearEasing),
    label = "vinylTonearmTrackProgress"
  )
  val activeTrackProgress = if (isScrubbingTonearm || heldSeek != null) targetTrackProgress else smoothTrackProgress

  val c1 = ambientPalette.primary
  val c2 = ambientPalette.secondary
  val localDensity = LocalDensity.current

  val isFullBleedStage = fullBleedPortrait || fullBleedLandscape

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = if (isFullBleedStage) Alignment.TopStart else Alignment.Center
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
    } else if (fullBleedLandscape) {
      val baseLandscapeDiscDp = maxHeight * 1.15f
      discDp = (baseLandscapeDiscDp * sizeScale).coerceIn(
        (maxHeight * 0.78f).coerceAtLeast(140.dp),
        minOf(maxHeight * 1.24f, maxWidth * 0.62f).coerceAtLeast(140.dp)
      )
      labelDp = (discDp * 0.525f).coerceAtLeast(56.dp)
      val discRadiusDp = discDp / 2f
      val rightEdgeTarget = minOf(maxWidth * 0.415f, discRadiusDp * 1.45f)
      discCenterX = rightEdgeTarget - discRadiusDp
      discCenterY = maxHeight * 0.50f
    } else {
      val availableMin = minOf(maxWidth, maxHeight)
      val baseDiscDp = when {
        isCompactHeight || availableMin < 240.dp -> (availableMin * 0.64f).coerceIn(112.dp, 228.dp)
        else -> (availableMin * 0.73f).coerceIn(170.dp, 296.dp)
      }
      val maxShadowSafeDiscDp = ((maxHeight - 62.dp) / 1.21f).coerceAtLeast(96.dp)
      val maxAllowedDiscDp = minOf((availableMin * 0.90f).coerceAtLeast(96.dp), maxShadowSafeDiscDp)
      discDp = (baseDiscDp * sizeScale).coerceIn(96.dp.coerceAtMost(maxAllowedDiscDp), maxAllowedDiscDp)
      labelDp = (discDp * 0.44f).coerceAtLeast(44.dp)
      discCenterX = maxWidth / 2f
      discCenterY = maxHeight / 2f
    }

    val stageWidthDp = maxWidth
    val stageWidthPx = with(localDensity) { stageWidthDp.toPx() }
    val stageHeightPx = with(localDensity) { maxHeight.toPx() }
    val discCenterXPx = with(localDensity) { discCenterX.toPx() }
    val discCenterYPx = with(localDensity) { discCenterY.toPx() }
    val discPx = with(localDensity) { discDp.toPx() }
    val discRadiusPx = discPx / 2f
    val statusBarTopPx = with(localDensity) { statusBarTopDp.toPx() }
    val arcDropPx = with(localDensity) { 26.dp.toPx() }

    // Shared turntable & tonearm geometry for both Canvas rendering and middle-arm drag scrubbing
    val tonearmPivot = when {
      fullBleedPortrait -> {
        val safeBarTop = maxOf(statusBarTopPx, with(localDensity) { 24.dp.toPx() })
        Offset(
          x = stageWidthPx * 0.905f,
          y = safeBarTop + (stageWidthPx * 0.082f).coerceIn(
            with(localDensity) { 26.dp.toPx() },
            with(localDensity) { 42.dp.toPx() }
          )
        )
      }
      fullBleedLandscape -> {
        val vinylRightX = discCenterXPx + discRadiusPx
        val safeBarTop = maxOf(statusBarTopPx, with(localDensity) { 18.dp.toPx() })
        val minPivotX = vinylRightX + with(localDensity) { 48.dp.toPx() }
        val maxPivotX = (stageWidthPx * 0.485f).coerceAtLeast(minPivotX)
        Offset(
          x = (vinylRightX + (stageWidthPx * 0.088f)).coerceIn(minPivotX, maxPivotX),
          y = (safeBarTop + stageHeightPx * 0.14f).coerceIn(
            safeBarTop + with(localDensity) { 30.dp.toPx() },
            stageHeightPx * 0.25f
          )
        )
      }
      else -> {
        Offset(
          x = discCenterXPx + discRadiusPx * 0.86f,
          y = discCenterYPx - discRadiusPx * 0.74f
        )
      }
    }
    val discCenter = Offset(discCenterXPx, discCenterYPx)
    val grooveAngleRad = Math.toRadians(
      when {
        fullBleedPortrait -> 32.0
        fullBleedLandscape -> 40.0
        else -> 36.0
      }
    )
    val outerStartR = discRadiusPx * 0.945f
    val innerEndR = discRadiusPx * if (isFullBleedStage) 0.542f else 0.472f
    val needleTarget = Offset(
      x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
      y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
    )
    val rawDx = needleTarget.x - tonearmPivot.x
    val rawDy = needleTarget.y - tonearmPivot.y
    val armLen = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
      .coerceAtLeast(with(localDensity) { 110.dp.toPx() })
    val parkDeltaDeg = computeTonearmParkDeltaDeg(
      pivot = tonearmPivot,
      discCenter = discCenter,
      outerAnchorPt = needleTarget,
      armLen = armLen,
      discRadiusPx = discRadiusPx,
      viewportWidthPx = if (fullBleedLandscape) stageWidthPx * 0.50f else stageWidthPx,
      rightMarginPx = with(localDensity) {
        (if (fullBleedPortrait) 26.dp else if (fullBleedLandscape) 10.dp else 18.dp).toPx()
      }
    )
    val trackSweepDeltaDeg = computeTonearmSweepDeltaDeg(
      pivot = tonearmPivot,
      discCenter = discCenter,
      outerAnchorPt = needleTarget,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = activeTrackProgress
    )
    val scrubArcSpec = computeTonearmScrubArcSpec(
      pivot = tonearmPivot,
      discCenter = discCenter,
      outerAnchorPt = needleTarget,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = activeTrackProgress
    )
    val armAngleDeg = parkDeltaDeg * (1f - tonearmEngage) + trackSweepDeltaDeg * tonearmEngage

    val latestPivot by rememberUpdatedState(tonearmPivot)
    val latestDiscCenter by rememberUpdatedState(discCenter)
    val latestNeedleTarget by rememberUpdatedState(needleTarget)
    val latestArmLen by rememberUpdatedState(armLen)
    val latestOuterStartR by rememberUpdatedState(outerStartR)
    val latestInnerEndR by rememberUpdatedState(innerEndR)
    val latestArmAngleDeg by rememberUpdatedState(armAngleDeg)
    val latestScrubArcSpec by rememberUpdatedState(scrubArcSpec)
    val latestCanScrub by rememberUpdatedState(track != null && durationMs > 0L && !isTransitionActive)

    // Directional exit/enter spans guarantee both edges clear the viewport AND active/incoming vinyls never overlap
    val swipeEdgePadPx = with(localDensity) { 32.dp.toPx() }
    val swipeGapPx = with(localDensity) { 28.dp.toPx() }
    val (leftSpanPx, rightSpanPx) = computeVinylSwipeSpansPx(
      stageWidthPx = stageWidthPx,
      discCenterXPx = discCenterXPx,
      discRadiusPx = discRadiusPx,
      edgePadPx = swipeEdgePadPx,
      gapPx = swipeGapPx,
      fullBleedLandscape = fullBleedLandscape
    )
    val capsuleW = with(localDensity) {
      when {
        fullBleedPortrait -> (stageWidthPx * 0.148f).coerceIn(44.dp.toPx(), 66.dp.toPx())
        fullBleedLandscape -> (stageHeightPx * 0.150f).coerceIn(40.dp.toPx(), 60.dp.toPx())
        else -> (discRadiusPx * 0.30f).coerceIn(34.dp.toPx(), 58.dp.toPx())
      }
    }
    val wandWidth = with(localDensity) {
      if (isFullBleedStage) 5.5.dp.toPx() else (discRadiusPx * 0.032f).coerceIn(3.5.dp.toPx(), 5.2.dp.toPx())
    }
    val dragReferencePx = max(
      if (fullBleedLandscape) stageWidthPx * 0.42f else stageWidthPx * 0.72f,
      with(localDensity) { 200.dp.toPx() }
    )
    val middleHitRadiusPx = with(localDensity) { 42.dp.toPx() }
    val wandHitRadiusPx = with(localDensity) { 34.dp.toPx() }

    val swipeGestureModifier = Modifier.pointerInput(dragReferencePx, fullBleedLandscape, stageWidthPx) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (fullBleedLandscape && down.position.x > stageWidthPx * 0.54f) {
          return@awaitEachGesture
        }
        val hitTonearm = latestCanScrub && isPointOnTonearmScrubZone(
          pt = down.position,
          pivot = latestPivot,
          needleTarget = latestNeedleTarget,
          armLen = latestArmLen,
          armAngleDeg = latestArmAngleDeg,
          middleRadiusPx = middleHitRadiusPx,
          wandRadiusPx = wandHitRadiusPx
        )

        if (hitTonearm) {
          var scrubStarted = false
          val dragStart = awaitTouchSlopOrCancellation(down.id) { change, _ ->
            change.consume()
            scrubStarted = true
            swipeAnimJob?.cancel()
            swipeAnimJob = null
            isScrubbingTonearm = true
            scrubProgress = computeTonearmScrubProgressFromPoint(
              pointer = change.position,
              pivot = latestPivot,
              discCenter = latestDiscCenter,
              outerAnchorPt = latestNeedleTarget,
              armLen = latestArmLen,
              outerStartR = latestOuterStartR,
              innerEndR = latestInnerEndR
            )
          }

          if (dragStart != null && scrubStarted) {
            val completed = drag(dragStart.id) { change ->
              change.consume()
              scrubProgress = computeTonearmScrubProgressFromPoint(
                pointer = change.position,
                pivot = latestPivot,
                discCenter = latestDiscCenter,
                outerAnchorPt = latestNeedleTarget,
                armLen = latestArmLen,
                outerStartR = latestOuterStartR,
                innerEndR = latestInnerEndR
              )
            }
            if (completed && latestDurationMs > 0L) {
              val dropMs = (scrubProgress * latestDurationMs).toLong().coerceIn(0L, latestDurationMs)
              pendingSeekProgress = scrubProgress
              pendingSeekAtMs = SystemClock.uptimeMillis()
              latestOnSeekToMs(dropMs)
            }
            isScrubbingTonearm = false
          } else {
            isScrubbingTonearm = false
          }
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
            if (commitNext) {
              val nextTarget = targetNextTrack
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = nextTarget
              lockedIncomingSlot = incomingSlot
              pendingTrackId = nextTarget.id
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
            } else if (commitPrev) {
              val prevTarget = targetPrevTrack
              val incomingSlot = 1 - activeSlot
              slotTracks[incomingSlot] = prevTarget
              lockedIncomingSlot = incomingSlot
              pendingTrackId = prevTarget.id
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

    val discBoxModifier = if (isFullBleedStage) {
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
      contentAlignment = if (isFullBleedStage) Alignment.TopStart else Alignment.Center
    ) {
      // Bottom Layer: Stationary tonearm holder base, gimbal ring, cue lever & rest cradle (underneath sliding vinyl)
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = platterRevealProgress
            translationX = (1f - platterRevealProgress) * 18.dp.toPx()
          }
      ) {
        val pivot = tonearmPivot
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

        // Stationary physical turntable tonearm placeholder (pedestal post + U-shaped cradle) at parked angle
        val parkedLiftShift = Offset(-2.6.dp.toPx() * PARKED_TONEARM_LIFT, -6.0.dp.toPx() * PARKED_TONEARM_LIFT)
        val parkedArmScale = 1f + 0.022f * PARKED_TONEARM_LIFT
        val restSpec = computeTonearmRestSpec(
          pivot = pivot,
          outerAnchorPt = needleTarget,
          armLen = armLen,
          parkDeltaDeg = parkDeltaDeg,
          liftShiftPx = parkedLiftShift,
          armScale = parkedArmScale
        )
        val restCenter = restSpec.center
        val restPerp = restSpec.perpDir
        val restWandDir = restSpec.wandDir
        val restPedestalRadius = (wandWidth * 1.95f).coerceIn(8.dp.toPx(), 12.5.dp.toPx())
        val restCollarRadius = restPedestalRadius * 0.56f
        val cradleHalfSpan = wandWidth * 1.18f
        val isArmSeatedInRest = !isPlaying && tonearmEngage < 0.08f

        // Pedestal drop shadow & circular dark turntable mount
        drawCircle(
          color = Color.Black.copy(alpha = 0.44f),
          radius = restPedestalRadius * 1.14f,
          center = restCenter + Offset(2.dp.toPx(), 5.dp.toPx())
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFF282C36), Color(0xFF13161D), Color(0xFF0A0B0F)),
            center = restCenter,
            radius = restPedestalRadius
          ),
          radius = restPedestalRadius,
          center = restCenter
        )
        drawCircle(
          color = Color.White.copy(alpha = if (isArmSeatedInRest) 0.22f else 0.14f),
          radius = restPedestalRadius,
          center = restCenter,
          style = Stroke(width = 1.dp.toPx())
        )
        // Raised stem collar beneath cradle
        drawCircle(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A)),
            start = restCenter - restPerp * restCollarRadius,
            end = restCenter + restPerp * restCollarRadius
          ),
          radius = restCollarRadius,
          center = restCenter
        )
        // Open U-shaped rubberized saddle cradle perpendicular to parked wand
        val cradleBaseLeft = restCenter - restPerp * cradleHalfSpan + restWandDir * 1.5.dp.toPx()
        val cradleBaseRight = restCenter + restPerp * cradleHalfSpan + restWandDir * 1.5.dp.toPx()
        val cradleTipLeft = restCenter - restPerp * (cradleHalfSpan * 0.92f) - restWandDir * (wandWidth * 0.85f)
        val cradleTipRight = restCenter + restPerp * (cradleHalfSpan * 0.92f) - restWandDir * (wandWidth * 0.85f)
        val cradlePath = Path().apply {
          moveTo(cradleTipLeft.x, cradleTipLeft.y)
          lineTo(cradleBaseLeft.x, cradleBaseLeft.y)
          quadraticTo(
            restCenter.x + restWandDir.x * (wandWidth * 0.72f),
            restCenter.y + restWandDir.y * (wandWidth * 0.72f),
            cradleBaseRight.x,
            cradleBaseRight.y
          )
          lineTo(cradleTipRight.x, cradleTipRight.y)
        }
        drawPath(
          path = cradlePath,
          color = Color(0xFF0B0D12),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
          path = cradlePath,
          color = if (isArmSeatedInRest) Color(0xFF94A3B8).copy(alpha = 0.78f) else Color(0xFF64748B).copy(alpha = 0.56f),
          style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
      }

      // Middle Layer: Vinyl platters + center album art (above tonearm holder, underneath rotating tonearm)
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
                sharedTransition?.updateVinylCenterLabelBounds(
                  coords = coords,
                  layout = NowPlayingLayout.VINYL_TURNTABLE,
                  isLandscape = fullBleedLandscape
                )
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
              alpha = (glowAlpha * platterRevealProgress).coerceIn(0f, 1f)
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

        // Render active and incoming vinyl platters with non-overlapping separation and subtle floating elevation
        for (slotIdx in 0..1) {
          val isActive = slotIdx == activeSlot
          val slotTrack = if (isActive) slotTracks[activeSlot] else previewTrack
          val normalizedU = when {
            isActive -> curProgress
            curProgress < -0.002f -> 1f + curProgress
            curProgress > 0.002f -> curProgress - 1f
            else -> 2f
          }

          if ((slotTrack != null || isActive) && abs(normalizedU) <= 1.05f) {
            val isSliding = abs(normalizedU) > 0.002f
            val slotLift = swipeFloatLift * (1f - abs(normalizedU) * 0.12f).coerceIn(0.75f, 1f)
            val tx = if (normalizedU < 0f) normalizedU * leftSpanPx else normalizedU * rightSpanPx
            val liftUpPx = with(localDensity) { 11.dp.toPx() } * swipeFloatLift
            val slightArcY = (normalizedU * normalizedU) * (arcDropPx * 0.18f)
            val ty = -liftUpPx + slightArcY
            val rollDeg = normalizedU * 10f
            val floatScale = 1f + 0.032f * slotLift - abs(normalizedU) * 0.012f
            val slotAlpha = if (fullBleedLandscape && normalizedU > 0.08f) {
              (1f - ((normalizedU - 0.08f) / 0.42f).coerceIn(0f, 1f).pow(1.3f)).coerceIn(0f, 1f)
            } else {
              (1f - abs(normalizedU).pow(2.4f) * 0.16f).coerceIn(0f, 1f)
            }

            val activeMotionBlurDp = if (isSliding) motionBlurDp else 0f
            val totalSlotAlpha = (platterRevealProgress * slotAlpha).coerceIn(0f, 1f)
            val shadowPadDp = computeVinylShadowPadDpFloat(discDp.value).dp
            val shadowStageDp = discDp + shadowPadDp * 2f

            // Expand wrapper to full shadowStageDp with NO alpha graphicsLayer so RenderNode never crops overhanging drop shadows
            Box(
              modifier = Modifier
                .wrapContentSize(align = Alignment.Center, unbounded = true)
                .requiredSize(shadowStageDp)
                .graphicsLayer {
                  translationX = tx
                  translationY = ty
                  rotationZ = rollDeg
                  scaleX = platterScale * floatScale
                  scaleY = platterScale * floatScale
                },
              contentAlignment = Alignment.Center
            ) {
              VinylRecordPlatter(
                discDp = discDp,
                displayTrack = slotTrack,
                labelDp = labelDp,
                isFullBleedVinyl = isFullBleedStage,
                isPrimaryActive = isActive,
                isPlaying = isPlaying,
                phaseProvider = { phase },
                smoothedBass = smoothedBass,
                bounceStrength = bounceStrength,
                settings = settings,
                canLoadArtwork = canLoadArtwork,
                artworkCacheOnly = artworkCacheOnly,
                centerLabelAlpha = if (isActive) centerLabelAlpha else 1f,
                platterAlpha = totalSlotAlpha,
                liftFraction = slotLift,
                motionBlurDp = activeMotionBlurDp
              )
            }
          }
        }
      }

      // Top Layer: Scrub target ring, scrub arc, and rotating & lifting tonearm assembly
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = platterRevealProgress
            translationX = (1f - platterRevealProgress) * 18.dp.toPx()
          }
      ) {
        val pivot = tonearmPivot
        val u = Offset(rawDx / armLen, rawDy / armLen)
        val n = Offset(-u.y, u.x)

        // Subtle live target groove ring on the black vinyl while scrubbing the tonearm
        if (scrubGlow > 0.02f) {
          val scrubTargetR = outerStartR + (innerEndR - outerStartR) * scrubProgress
          drawCircle(
            color = c1.copy(alpha = 0.28f * scrubGlow),
            radius = scrubTargetR,
            center = discCenter,
            style = Stroke(width = 2.0.dp.toPx())
          )
        }

        // Tiny curved scrub bar along the tonearm needle path — visible ONLY while actively dragging
        if (track != null && durationMs > 0L && scrubGlow > 0.01f && abs(scrubArcSpec.sweepAngleDeg) > 0.5f) {
          val arcRadius = scrubArcSpec.radiusPx
          val arcTopLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius)
          val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
          val startDeg = scrubArcSpec.startAngleDeg
          val fullSweepDeg = scrubArcSpec.sweepAngleDeg
          val curSweepDeg = scrubArcSpec.currentDeltaDeg
          val activeColor = lerp(c1, Color.White, 0.36f)

          // Recessed track backing groove
          drawArc(
            color = Color.Black.copy(alpha = 0.54f * scrubGlow),
            startAngle = startDeg,
            sweepAngle = fullSweepDeg,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = (4.8.dp + 1.0.dp * scrubGlow).toPx(), cap = StrokeCap.Round)
          )
          // Subtle metallic rail background
          drawArc(
            color = Color.White.copy(alpha = 0.34f * scrubGlow),
            startAngle = startDeg,
            sweepAngle = fullSweepDeg,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = (2.0.dp + 0.6.dp * scrubGlow).toPx(), cap = StrokeCap.Round)
          )

          // Micro end-stop ticks marking 0% (outer groove) and 100% (label rim) of the needle path
          val startRad = Math.toRadians(startDeg.toDouble())
          val endRad = Math.toRadians((startDeg + fullSweepDeg).toDouble())
          val startPt = Offset(
            pivot.x + (arcRadius * cos(startRad)).toFloat(),
            pivot.y + (arcRadius * sin(startRad)).toFloat()
          )
          val endPt = Offset(
            pivot.x + (arcRadius * cos(endRad)).toFloat(),
            pivot.y + (arcRadius * sin(endRad)).toFloat()
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.62f * scrubGlow),
            radius = 1.6.dp.toPx(),
            center = startPt
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.62f * scrubGlow),
            radius = 1.6.dp.toPx(),
            center = endPt
          )

          // Soft ambient glow + filled active progress arc
          drawArc(
            color = c1.copy(alpha = 0.34f * scrubGlow),
            startAngle = startDeg,
            sweepAngle = curSweepDeg,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 7.2.dp.toPx(), cap = StrokeCap.Round)
          )
          if (abs(curSweepDeg) > 0.15f) {
            drawArc(
              color = activeColor.copy(alpha = 0.96f * scrubGlow),
              startAngle = startDeg,
              sweepAngle = curSweepDeg,
              useCenter = false,
              topLeft = arcTopLeft,
              size = arcSize,
              style = Stroke(width = (2.4.dp + 0.7.dp * scrubGlow).toPx(), cap = StrokeCap.Round)
            )
          }

          // Precision thumb node sitting on the needle path at the scrubbed progress angle
          val thumbRad = Math.toRadians((startDeg + curSweepDeg).toDouble())
          val thumbPt = Offset(
            pivot.x + (arcRadius * cos(thumbRad)).toFloat(),
            pivot.y + (arcRadius * sin(thumbRad)).toFloat()
          )
          drawCircle(
            color = Color.Black.copy(alpha = 0.60f * scrubGlow),
            radius = (3.3.dp + 1.0.dp * scrubGlow).toPx(),
            center = thumbPt
          )
          drawCircle(
            color = activeColor.copy(alpha = scrubGlow),
            radius = (2.5.dp + 0.9.dp * scrubGlow).toPx(),
            center = thumbPt
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.92f * scrubGlow),
            radius = (1.1.dp + 0.45.dp * scrubGlow).toPx(),
            center = thumbPt
          )
        }

        // Rotating & vertically lifting tonearm assembly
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

          // Tactile anodized scrub grip sleeve in the middle of the tonearm wand
          val gripStart = liftPt(pivot + u * (armLen * 0.435f) - n * (armLen * 0.0226f))
          val gripMid = liftPt(pivot + u * (armLen * 0.50f) - n * (armLen * 0.0260f))
          val gripEnd = liftPt(pivot + u * (armLen * 0.565f) - n * (armLen * 0.0294f))
          val gRaw = gripEnd - gripStart
          val gLen = hypot(gRaw.x.toDouble(), gRaw.y.toDouble()).toFloat().coerceAtLeast(1f)
          val gDir = Offset(gRaw.x / gLen, gRaw.y / gLen)
          val gPerp = Offset(-gDir.y, gDir.x)
          val sleeveWidth = wandWidth * (1.58f + 0.28f * scrubGlow)

          if (scrubGlow > 0.02f) {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.55f * scrubGlow), Color.Transparent),
                center = gripMid,
                radius = 22.dp.toPx()
              ),
              radius = 22.dp.toPx(),
              center = gripMid
            )
          }
          drawLine(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFF1E222B), Color(0xFF64748B), Color(0xFF0F172A)),
              start = gripStart + gPerp * (sleeveWidth * 0.5f),
              end = gripStart - gPerp * (sleeveWidth * 0.5f)
            ),
            start = gripStart,
            end = gripEnd,
            strokeWidth = sleeveWidth,
            cap = StrokeCap.Round
          )
          for (ringT in floatArrayOf(0.28f, 0.50f, 0.72f)) {
            val rc = Offset(gripStart.x + gRaw.x * ringT, gripStart.y + gRaw.y * ringT)
            val halfSpan = sleeveWidth * 0.45f
            drawLine(
              color = if (ringT == 0.50f && scrubGlow > 0.1f) {
                Color.White.copy(alpha = 0.92f)
              } else {
                Color.White.copy(alpha = 0.48f)
              },
              start = rc + gPerp * halfSpan,
              end = rc - gPerp * halfSpan,
              strokeWidth = if (ringT == 0.50f) 1.5.dp.toPx() else 1.0.dp.toPx(),
              cap = StrokeCap.Round
            )
          }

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

          // Stylus contact glint or scrub hover halo beneath headshell tip
          if (scrubGlow > 0.05f) {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.65f * scrubGlow), Color.Transparent),
                center = headshellTip,
                radius = 12.dp.toPx()
              ),
              radius = 12.dp.toPx(),
              center = headshellTip
            )
          } else if (isPlaying && tonearmLift < 0.12f && tonearmEngage > 0.92f) {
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

      // Floating timestamp pill at bottom-center (or beneath left turntable pane in landscape) when dragging tonearm
      AnimatedVisibility(
        visible = isScrubbingTonearm && durationMs > 0L,
        enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.92f, animationSpec = tween(110)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(150)),
        modifier = Modifier
          .align(if (fullBleedLandscape) Alignment.BottomStart else Alignment.BottomCenter)
          .padding(
            start = if (fullBleedLandscape) (stageWidthDp * 0.28f).coerceAtLeast(12.dp) else 0.dp,
            bottom = if (isCompactHeight) 8.dp else 14.dp
          )
          .testTag("vinyl_tonearm_scrub_pill")
      ) {
        val targetMs = (scrubProgress * durationMs).toLong().coerceIn(0L, durationMs)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.Black.copy(alpha = 0.74f),
          border = BorderStroke(1.dp, c1.copy(alpha = 0.58f)),
          shadowElevation = 6.dp
        ) {
          Text(
            text = "${formatScrubTime(targetMs)} / ${formatScrubTime(durationMs)}",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun VinylRecordPlatter(
  discDp: Dp,
  displayTrack: Track?,
  labelDp: Dp,
  isFullBleedVinyl: Boolean,
  isPrimaryActive: Boolean,
  isPlaying: Boolean,
  phaseProvider: () -> Float,
  smoothedBass: Float,
  bounceStrength: Float,
  settings: AppSettings,
  canLoadArtwork: Boolean,
  artworkCacheOnly: Boolean,
  centerLabelAlpha: Float,
  platterAlpha: Float = 1f,
  liftFraction: Float = 0f,
  motionBlurDp: Float = 0f
) {
  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center
  ) {
    // Deep two-layer physical drop shadow spanning full shadowStageDp with drawCircle alpha (no offscreen saveLayer bounds)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = (discDp / 2f).toPx()
      val lift = liftFraction.coerceIn(0f, 1.2f)
      val shadowAlpha = platterAlpha.coerceIn(0f, 1f)
      if (shadowAlpha <= 0.002f) return@Canvas

      val ambientOffset = Offset(
        (4.5f + 5.5f * lift).dp.toPx(),
        (13.0f + 13.0f * lift).dp.toPx()
      )
      val ambientCenter = center + ambientOffset
      val ambientRadius = radius * (1.13f + 0.06f * lift)
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.54f to Color.Black.copy(alpha = 0.76f),
            0.78f to Color.Black.copy(alpha = 0.46f),
            0.92f to Color.Black.copy(alpha = 0.18f),
            1.0f to Color.Transparent
          ),
          center = ambientCenter,
          radius = ambientRadius
        ),
        radius = ambientRadius,
        center = ambientCenter,
        alpha = shadowAlpha
      )

      val rimOffset = Offset(
        (1.5f + 2.5f * lift).dp.toPx(),
        (4.5f + 5.5f * lift).dp.toPx()
      )
      val rimCenter = center + rimOffset
      val rimRadius = radius * (1.038f + 0.02f * lift)
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.82f to Color.Black.copy(alpha = (0.84f - 0.24f * lift).coerceIn(0.50f, 0.85f)),
            0.94f to Color.Black.copy(alpha = (0.44f - 0.14f * lift).coerceIn(0.22f, 0.45f)),
            1.0f to Color.Transparent
          ),
          center = rimCenter,
          radius = rimRadius
        ),
        radius = rimRadius,
        center = rimCenter,
        alpha = shadowAlpha
      )
    }

    // Apply platterAlpha + optional motion blur ONLY to the disc + label wrapper (never to the outer shadow Canvas)
    val discBlurWrapperMod = Modifier
      .requiredSize(discDp + 24.dp)
      .graphicsLayer {
        if (platterAlpha < 0.999f) {
          alpha = platterAlpha
        }
      }
      .then(
        if (motionBlurDp > 0.25f) {
          Modifier.blur(motionBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
        } else {
          Modifier
        }
      )

    Box(
      modifier = discBlurWrapperMod,
      contentAlignment = Alignment.Center
    ) {
      val isPictureDisc = settings.vinylAppearance == VinylAppearance.PICTURE_DISC

      Box(
        modifier = Modifier.size(discDp),
        contentAlignment = Alignment.Center
      ) {
        // Vinyl platter ONLY receives spin / swing / float / tilt (NO bounce scaling!)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              if (isPlaying) {
                val phase = phaseProvider()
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
            },
          contentAlignment = Alignment.Center
        ) {
          if (isPictureDisc) {
            Crossfade(
              targetState = displayTrack?.artworkPath ?: "",
              animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
              label = "vinylPictureDiscArtCrossfade",
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = centerLabelAlpha }
                .clip(CircleShape)
            ) { artPath ->
              CoverArtImage(
                artworkPath = if (canLoadArtwork) artPath.takeIf { it.isNotEmpty() } else null,
                contentDescription = displayTrack?.title ?: "Now playing artwork",
                cacheOnly = artworkCacheOnly,
                highQuality = true,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(CircleShape)
              )
            }
          }

          Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val grooveInnerR = radius * if (isFullBleedVinyl) 0.515f else 0.462f
            val grooveOuterR = radius * 0.968f
            drawVinylDiscFinish(
              appearance = settings.vinylAppearance,
              radius = radius,
              grooveInnerR = grooveInnerR,
              grooveOuterR = grooveOuterR,
              grooveCount = 46,
              glitterSpecks = DEFAULT_VINYL_GLITTER_SPECKS
            )
          }
        }

        // Stationary studio lighting reflections & chamfer rings (room lighting stays anchored while vinyl spins underneath)
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension / 2f
          val grooveInnerR = radius * if (isFullBleedVinyl) 0.515f else 0.462f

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
          if (!isPictureDisc) {
            drawCircle(
              color = Color.White.copy(alpha = 0.13f),
              radius = grooveInnerR * 0.985f,
              center = center,
              style = Stroke(width = 1.dp.toPx())
            )
          }
        }

        // Circular center album art label — spins with vinyl when spinCoverArt is enabled, or stays upright when off
        val labelModifier = Modifier
          .size(labelDp)
          .graphicsLayer {
            alpha = centerLabelAlpha
            val bounce = if (isPlaying && bounceStrength > 0.01f) {
              1f + (smoothedBass.toDouble().pow(1.25).toFloat() * 0.065f * bounceStrength).coerceIn(0f, 0.11f)
            } else 1f
            val pulse = if (isPlaying && settings.coverAnim == CoverAnimStyle.PULSE) {
              1f + 0.03f * sin(phaseProvider() * 2f * PI.toFloat() * 4f)
            } else 1f
            scaleX = bounce * pulse
            scaleY = bounce * pulse
            if (isPlaying && settings.spinCoverArt && !isPictureDisc) {
              val phase = phaseProvider()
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
          .clip(CircleShape)
          .let {
            if (isPictureDisc) it
            else it.border(1.5.dp, Color.Black.copy(alpha = 0.72f), CircleShape)
          }
          .let { if (isPrimaryActive) it.testTag("vinyl_center_label") else it }

        Box(
          modifier = labelModifier,
          contentAlignment = Alignment.Center
        ) {
          if (!isPictureDisc) {
            Crossfade(
              targetState = displayTrack?.artworkPath ?: "",
              animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
              label = "vinylLabelArtCrossfade"
            ) { artPath ->
              CoverArtImage(
                artworkPath = if (canLoadArtwork) artPath.takeIf { it.isNotEmpty() } else null,
                contentDescription = displayTrack?.title ?: "Now playing artwork",
                cacheOnly = artworkCacheOnly,
                highQuality = true,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(CircleShape)
              )
            }
          }

          // Subtle paper label rim + stationary center spindle collar & hole
          Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            if (!isPictureDisc) {
              drawCircle(
                color = Color.White.copy(alpha = 0.15f),
                radius = r - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
              )
            }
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

internal fun computeVinylShadowPadDpFloat(discSizeDp: Float): Float =
  (discSizeDp.coerceAtLeast(0f) * 0.16f + 42f).coerceAtLeast(48f)

internal fun computeVinylSwipeSpansPx(
  stageWidthPx: Float,
  discCenterXPx: Float,
  discRadiusPx: Float,
  edgePadPx: Float,
  gapPx: Float,
  fullBleedLandscape: Boolean
): Pair<Float, Float> {
  // Effective max scaled diameter (~1.045x when floating) + explicit breathing gap so discs never overlap
  val minNonOverlapSpan = (discRadiusPx * 2f) * 1.045f + gapPx
  val leftSpanPx = maxOf(
    discCenterXPx + discRadiusPx + edgePadPx,
    stageWidthPx * 0.96f,
    minNonOverlapSpan
  )
  val rightSpanPx = if (fullBleedLandscape) {
    maxOf(stageWidthPx * 0.56f, minNonOverlapSpan)
  } else {
    maxOf(
      (stageWidthPx - discCenterXPx) + discRadiusPx + edgePadPx,
      stageWidthPx * 0.96f,
      minNonOverlapSpan
    )
  }
  return leftSpanPx to rightSpanPx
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

internal fun computeTonearmScrubProgressFromPoint(
  pointer: Offset,
  pivot: Offset,
  discCenter: Offset,
  outerAnchorPt: Offset,
  armLen: Float,
  outerStartR: Float,
  innerEndR: Float
): Float {
  val endDeltaDeg = computeTonearmSweepDeltaDeg(
    pivot = pivot,
    discCenter = discCenter,
    outerAnchorPt = outerAnchorPt,
    armLen = armLen,
    outerStartR = outerStartR,
    innerEndR = innerEndR,
    playbackProgress = 1f
  )
  val ptrDist = hypot((pointer.x - pivot.x).toDouble(), (pointer.y - pivot.y).toDouble()).toFloat()
  if (ptrDist < 8f || abs(endDeltaDeg) < 0.1f) return 0f

  val dxC = discCenter.x - pivot.x
  val dyC = discCenter.y - pivot.y
  val d = hypot(dxC.toDouble(), dyC.toDouble()).toFloat().coerceAtLeast(1f)
  val toCenterAngle = atan2(dyC.toDouble(), dxC.toDouble())
  val baseArmAngle = atan2((outerAnchorPt.y - pivot.y).toDouble(), (outerAnchorPt.x - pivot.x).toDouble())
  val pointerAngle = atan2((pointer.y - pivot.y).toDouble(), (pointer.x - pivot.x).toDouble())

  // Compensate for the S-curved wand offset along the straight shaft (0.0..0.73 * armLen)
  val distRatio = (ptrDist / armLen.coerceAtLeast(1f)).coerceIn(0f, 1.1f)
  val shaftBendAngle = atan2(-0.038, 0.73)
  val bendCompensation = when {
    distRatio <= 0.73f -> shaftBendAngle
    distRatio < 0.906f -> shaftBendAngle * ((0.906f - distRatio) / (0.906f - 0.73f))
    else -> 0.0
  }

  val rawDeltaDeg = Math.toDegrees(
    atan2(sin(pointerAngle - baseArmAngle - bendCompensation), cos(pointerAngle - baseArmAngle - bendCompensation))
  ).toFloat()
  val spanSign = if (endDeltaDeg >= 0f) 1f else -1f
  val clampedDeltaDeg = (rawDeltaDeg * spanSign).coerceIn(0f, abs(endDeltaDeg)) * spanSign

  val clampedArmAngle = baseArmAngle + Math.toRadians(clampedDeltaDeg.toDouble())
  val alpha = abs(atan2(sin(clampedArmAngle - toCenterAngle), cos(clampedArmAngle - toCenterAngle)))
  val rSquared = (d * d + armLen * armLen - 2.0 * d * armLen * cos(alpha)).coerceAtLeast(0.0)
  val rAtPointer = sqrt(rSquared).toFloat()
  val radialSpan = (outerStartR - innerEndR).coerceAtLeast(1f)
  return ((outerStartR - rAtPointer) / radialSpan).coerceIn(0f, 1f)
}

internal const val PARKED_TONEARM_LIFT = 0.22f
internal const val TONEARM_REST_WAND_FRACTION = 0.645f

internal data class TonearmRestSpec(
  val center: Offset,
  val wandDir: Offset,
  val perpDir: Offset
)

internal fun computeTonearmRestSpec(
  pivot: Offset,
  outerAnchorPt: Offset,
  armLen: Float,
  parkDeltaDeg: Float,
  liftShiftPx: Offset = Offset.Zero,
  armScale: Float = 1f
): TonearmRestSpec {
  val rawDx = outerAnchorPt.x - pivot.x
  val rawDy = outerAnchorPt.y - pivot.y
  val safeLen = armLen.coerceAtLeast(1f)
  val baseHyp = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat().coerceAtLeast(1f)
  val u = Offset(rawDx / baseHyp, rawDy / baseHyp)
  val n = Offset(-u.y, u.x)
  val bendSlope = 0.038f / 0.73f

  val unscaledRest = pivot + u * (safeLen * TONEARM_REST_WAND_FRACTION) -
    n * (safeLen * TONEARM_REST_WAND_FRACTION * bendSlope)
  val distRatio = (hypot((unscaledRest.x - pivot.x).toDouble(), (unscaledRest.y - pivot.y).toDouble()).toFloat() / safeLen)
    .coerceIn(0f, 1.1f)
  val liftedLocal = pivot + (unscaledRest - pivot) * armScale + liftShiftPx * distRatio

  val rad = Math.toRadians(parkDeltaDeg.toDouble())
  val c = cos(rad).toFloat()
  val s = sin(rad).toFloat()
  val dx = liftedLocal.x - pivot.x
  val dy = liftedLocal.y - pivot.y
  val center = Offset(pivot.x + dx * c - dy * s, pivot.y + dx * s + dy * c)

  val rawTan = u - n * bendSlope
  val tanLen = hypot(rawTan.x.toDouble(), rawTan.y.toDouble()).toFloat().coerceAtLeast(1e-4f)
  val tx = rawTan.x / tanLen
  val ty = rawTan.y / tanLen
  val rotWandDir = Offset(tx * c - ty * s, tx * s + ty * c)
  val rotPerpDir = Offset(-rotWandDir.y, rotWandDir.x)

  return TonearmRestSpec(
    center = center,
    wandDir = rotWandDir,
    perpDir = rotPerpDir
  )
}

internal data class TonearmScrubArcSpec(
  val radiusPx: Float,
  val startAngleDeg: Float,
  val sweepAngleDeg: Float,
  val currentDeltaDeg: Float
)

internal fun computeTonearmScrubArcSpec(
  pivot: Offset,
  discCenter: Offset,
  outerAnchorPt: Offset,
  armLen: Float,
  outerStartR: Float,
  innerEndR: Float,
  playbackProgress: Float
): TonearmScrubArcSpec {
  val rawDx = outerAnchorPt.x - pivot.x
  val rawDy = outerAnchorPt.y - pivot.y
  val safeLen = armLen.coerceAtLeast(1f)
  val radiusPx = safeLen
  val startAngleDeg = Math.toDegrees(atan2(rawDy.toDouble(), rawDx.toDouble())).toFloat()
  val sweepAngleDeg = computeTonearmSweepDeltaDeg(
    pivot = pivot,
    discCenter = discCenter,
    outerAnchorPt = outerAnchorPt,
    armLen = safeLen,
    outerStartR = outerStartR,
    innerEndR = innerEndR,
    playbackProgress = 1f
  )
  val currentDeltaDeg = computeTonearmSweepDeltaDeg(
    pivot = pivot,
    discCenter = discCenter,
    outerAnchorPt = outerAnchorPt,
    armLen = safeLen,
    outerStartR = outerStartR,
    innerEndR = innerEndR,
    playbackProgress = playbackProgress.coerceIn(0f, 1f)
  )
  return TonearmScrubArcSpec(
    radiusPx = radiusPx,
    startAngleDeg = startAngleDeg,
    sweepAngleDeg = sweepAngleDeg,
    currentDeltaDeg = currentDeltaDeg
  )
}

internal fun isPointOnTonearmScrubArc(
  pt: Offset,
  pivot: Offset,
  arcSpec: TonearmScrubArcSpec,
  hitHalfWidthPx: Float
): Boolean {
  val dx = pt.x - pivot.x
  val dy = pt.y - pivot.y
  val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
  if (abs(dist - arcSpec.radiusPx) > hitHalfWidthPx) return false
  val angleRad = atan2(dy.toDouble(), dx.toDouble())
  val startRad = Math.toRadians(arcSpec.startAngleDeg.toDouble())
  val relDeg = Math.toDegrees(atan2(sin(angleRad - startRad), cos(angleRad - startRad))).toFloat()
  val span = abs(arcSpec.sweepAngleDeg)
  val sign = if (arcSpec.sweepAngleDeg >= 0f) 1f else -1f
  val signedRel = relDeg * sign
  val padDeg = Math.toDegrees((hitHalfWidthPx / arcSpec.radiusPx.coerceAtLeast(1f)).toDouble()).toFloat()
  return signedRel in -padDeg..(span + padDeg)
}

internal fun isPointOnTonearmScrubZone(
  pt: Offset,
  pivot: Offset,
  needleTarget: Offset,
  armLen: Float,
  armAngleDeg: Float,
  middleRadiusPx: Float,
  wandRadiusPx: Float
): Boolean {
  val rawDx = needleTarget.x - pivot.x
  val rawDy = needleTarget.y - pivot.y
  val len = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat().coerceAtLeast(1f)
  val u = Offset(rawDx / len, rawDy / len)
  val n = Offset(-u.y, u.x)

  val rad = Math.toRadians(armAngleDeg.toDouble())
  val c = cos(rad).toFloat()
  val s = sin(rad).toFloat()
  fun rotatePt(p: Offset): Offset {
    val dx = p.x - pivot.x
    val dy = p.y - pivot.y
    return Offset(pivot.x + dx * c - dy * s, pivot.y + dx * s + dy * c)
  }

  val wandStartRot = rotatePt(pivot + u * (armLen * 0.22f) - n * (armLen * 0.011f))
  val wandMidRot = rotatePt(pivot + u * (armLen * 0.50f) - n * (armLen * 0.026f))
  val wandEndRot = rotatePt(needleTarget)

  val midDist = hypot((pt.x - wandMidRot.x).toDouble(), (pt.y - wandMidRot.y).toDouble()).toFloat()
  if (midDist <= middleRadiusPx) return true

  val segDist = distancePointToSegment(pt, wandStartRot, wandEndRot)
  return segDist <= wandRadiusPx
}

internal fun distancePointToSegment(pt: Offset, a: Offset, b: Offset): Float {
  val abx = b.x - a.x
  val aby = b.y - a.y
  val abLenSq = abx * abx + aby * aby
  if (abLenSq <= 1e-4f) return hypot((pt.x - a.x).toDouble(), (pt.y - a.y).toDouble()).toFloat()
  val t = (((pt.x - a.x) * abx + (pt.y - a.y) * aby) / abLenSq).coerceIn(0f, 1f)
  val projX = a.x + abx * t
  val projY = a.y + aby * t
  return hypot((pt.x - projX).toDouble(), (pt.y - projY).toDouble()).toFloat()
}

private fun formatScrubTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val hours = totalSec / 3600L
  val mins = (totalSec % 3600L) / 60L
  val secs = totalSec % 60L
  return if (hours > 0L) {
    String.format("%d:%02d:%02d", hours, mins, secs)
  } else {
    String.format("%d:%02d", mins, secs)
  }
}
