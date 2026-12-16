package com.example.ui.screens

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.LyricLine
import com.example.model.NowPlayingLayout
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.buildNowPlayingWordSwipeAnnotatedText
import com.example.ui.components.resolveNowPlayingWordSwipePalette
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.viewmodel.ActiveLyricsSourceMeta
import com.example.voice.VoiceUiState
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

internal data class QuadraticBezierSpec(
  val p0: Offset,
  val p1: Offset,
  val p2: Offset
) {
  fun eval(t: Float): Offset {
    val u = t.coerceIn(0f, 1f)
    val inv = 1f - u
    return Offset(
      x = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x,
      y = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y
    )
  }

  fun tangent(t: Float): Offset {
    val u = t.coerceIn(0f, 1f)
    val inv = 1f - u
    return Offset(
      x = 2f * inv * (p1.x - p0.x) + 2f * u * (p2.x - p1.x),
      y = 2f * inv * (p1.y - p0.y) + 2f * u * (p2.y - p1.y)
    )
  }
}

internal fun computePortraitCoverBezier(
  width: Float,
  height: Float,
  isCompactHeight: Boolean = false
): QuadraticBezierSpec {
  val leftYFrac = if (isCompactHeight) 0.425f else 0.482f
  val rightYFrac = if (isCompactHeight) 0.295f else 0.340f
  return QuadraticBezierSpec(
    p0 = Offset(0f, height * leftYFrac),
    p1 = Offset(width * 0.45f, height * leftYFrac),
    p2 = Offset(width, height * rightYFrac)
  )
}

internal fun computeLandscapeCoverBezier(
  width: Float,
  height: Float
): QuadraticBezierSpec = QuadraticBezierSpec(
  p0 = Offset(width * 0.442f, 0f),
  p1 = Offset(width * 0.432f, height * 0.44f),
  p2 = Offset(width * 0.335f, height)
)

internal fun sampleCurvedScrubArcPoints(
  spec: QuadraticBezierSpec,
  outwardNormalSign: Float,
  offsetPx: Float,
  tStart: Float,
  tEnd: Float,
  segments: Int = 56
): List<Offset> {
  val count = segments.coerceAtLeast(8)
  return List(count + 1) { idx ->
    val frac = idx.toFloat() / count.toFloat()
    val t = tStart + (tEnd - tStart) * frac
    val pt = spec.eval(t)
    val tan = spec.tangent(t)
    val len = hypot(tan.x.toDouble(), tan.y.toDouble()).toFloat().coerceAtLeast(1e-4f)
    val nx = (-tan.y / len) * outwardNormalSign
    val ny = (tan.x / len) * outwardNormalSign
    Offset(
      x = pt.x + nx * offsetPx,
      y = pt.y + ny * offsetPx
    )
  }
}

internal fun computeArcProgressFromPoint(
  pointer: Offset,
  arcPoints: List<Offset>
): Pair<Float, Float> {
  if (arcPoints.size < 2) return Float.MAX_VALUE to 0f
  var bestDist = Float.MAX_VALUE
  var bestProgress = 0f
  val segCount = arcPoints.size - 1
  for (i in 0 until segCount) {
    val a = arcPoints[i]
    val b = arcPoints[i + 1]
    val abX = b.x - a.x
    val abY = b.y - a.y
    val lenSq = abX * abX + abY * abY
    val segT = if (lenSq <= 1e-6f) {
      0f
    } else {
      (((pointer.x - a.x) * abX + (pointer.y - a.y) * abY) / lenSq).coerceIn(0f, 1f)
    }
    val projX = a.x + abX * segT
    val projY = a.y + abY * segT
    val dist = hypot((pointer.x - projX).toDouble(), (pointer.y - projY).toDouble()).toFloat()
    if (dist < bestDist) {
      bestDist = dist
      bestProgress = ((i + segT) / segCount.toFloat()).coerceIn(0f, 1f)
    }
  }
  return bestDist to bestProgress
}

internal fun interpolatePointAlongArc(
  arcPoints: List<Offset>,
  progress01: Float
): Offset {
  if (arcPoints.isEmpty()) return Offset.Zero
  if (arcPoints.size == 1) return arcPoints[0]
  val clamped = progress01.coerceIn(0f, 1f)
  val scaled = clamped * (arcPoints.size - 1)
  val idx = scaled.toInt().coerceIn(0, arcPoints.size - 2)
  val frac = (scaled - idx).coerceIn(0f, 1f)
  val a = arcPoints[idx]
  val b = arcPoints[idx + 1]
  return Offset(
    x = a.x + (b.x - a.x) * frac,
    y = a.y + (b.y - a.y) * frac
  )
}

internal fun computeInlineLyricsWindowStart(
  totalLines: Int,
  activeIndex: Int,
  visibleCount: Int
): Int {
  if (totalLines <= visibleCount || totalLines <= 0) return 0
  val maxStart = (totalLines - visibleCount).coerceAtLeast(0)
  return (activeIndex - 1).coerceIn(0, maxStart)
}

private fun portraitCurvedHeroShape(isCompactHeight: Boolean): Shape = GenericShape { size, _ ->
  val spec = computePortraitCoverBezier(size.width, size.height, isCompactHeight = isCompactHeight)
  moveTo(0f, 0f)
  lineTo(size.width, 0f)
  lineTo(spec.p2.x, spec.p2.y)
  quadraticTo(spec.p1.x, spec.p1.y, spec.p0.x, spec.p0.y)
  close()
}

private fun landscapeCurvedHeroShape(): Shape = GenericShape { size, _ ->
  val spec = computeLandscapeCoverBezier(size.width, size.height)
  moveTo(0f, 0f)
  lineTo(spec.p0.x, spec.p0.y)
  quadraticTo(spec.p1.x, spec.p1.y, spec.p2.x, spec.p2.y)
  lineTo(0f, size.height)
  close()
}

@Composable
internal fun CurvedCoverPortraitStage(
  track: Track?,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long,
  deferUncachedRemoteArtwork: Boolean,
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  bitPerfectStatus: BitPerfectStatus,
  voiceState: VoiceUiState,
  isFavorite: Boolean,
  compact: Boolean,
  sidePadDp: Dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  artworkRevealProgress: Float,
  centerLabelAlpha: Float = artworkRevealProgress,
  metadataRevealProgress: Float = 1f,
  controlsRevealProgress: Float,
  topBarRevealProgress: Float,
  reportSharedLabelBounds: Boolean,
  isStageVisible: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  onMicTap: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onSwipePrev: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSetVolume: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  onToggleFavorite: () -> Unit,
  onToggleShuffle: () -> Unit,
  onEditTrack: () -> Unit,
  onSearchCoverArt: () -> Unit = {},
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onSwitchLayout: () -> Unit,
  onToggleOrientation: () -> Unit = {},
  onSelectTab: (PlayerSheetTab) -> Unit,
  lyricsOffsetMs: Long = 0L,
  onOpenAlbum: () -> Unit = {},
  onOpenArtist: () -> Unit = {},
  onOpenSongInfo: () -> Unit = {},
  onOpenLyricsOffset: () -> Unit = {},
  onCopyLog: () -> Unit = {},
  onRequestRemoveFromLibrary: () -> Unit = {},
  onRequestDeleteFromDevice: () -> Unit = {}
) {
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val audioOutputLabel = rememberAudioOutputDeviceLabel(bitPerfectStatus)
  val audioSpecLine = rememberAudioSpecSummary(track = track, bitPerfectStatus = bitPerfectStatus)

  val durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L
  val liveProgress = rememberSmoothPlaybackProgress(
    trackId = track?.id,
    durationMs = durationMs,
    positionMsProvider = positionMsProvider,
    isPlaying = playbackState.isPlaying
  )

  var isScrubbing by remember { mutableStateOf(false) }
  var scrubProgress by remember { mutableFloatStateOf(0f) }
  val swipeOffsetPx = remember { Animatable(0f) }
  val latestOnNext by rememberUpdatedState(onNext)
  val latestOnSwipePrev by rememberUpdatedState(onSwipePrev)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)
  val latestDurationMs by rememberUpdatedState(durationMs)

  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary
  val playingFromLabel = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" }
    ?: "Playing from Songs"

  val activeLyricIndex by remember(lyrics, lyricsClockSecState) {
    derivedStateOf { findActiveLyricIndex(lyrics, lyricsClockSecState.value) }
  }
  val posterHeadlineRaw = remember(lyrics, activeLyricIndex, track?.title, lyricsMeta.isAutoSearching) {
    when {
      lyrics.isNotEmpty() -> lyrics.getOrNull(activeLyricIndex)?.text?.trim().orEmpty()
        .ifEmpty { track?.title ?: "No track selected" }
      lyricsMeta.isAutoSearching -> "Searching lyrics…"
      else -> track?.title ?: "No track selected"
    }
  }
  val posterHeadlineAnnotated = remember(posterHeadlineRaw, compact) {
    buildEditorialHeadlineAnnotated(
      text = posterHeadlineRaw,
      primarySizeSp = if (compact) 25f else 30f,
      secondarySizeSp = if (compact) 17f else 20f
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageW = maxWidth
    val stageH = maxHeight
    val widthPx = with(density) { stageW.toPx() }
    val heightPx = with(density) { stageH.toPx() }
    val bezierSpec = remember(widthPx, heightPx, compact) {
      computePortraitCoverBezier(widthPx, heightPx, isCompactHeight = compact)
    }
    val arcGapPx = with(density) { 5.5.dp.toPx() }
    val arcPoints = remember(bezierSpec, arcGapPx) {
      sampleCurvedScrubArcPoints(
        spec = bezierSpec,
        outwardNormalSign = 1f,
        offsetPx = arcGapPx,
        tStart = 0.045f,
        tEnd = 0.960f,
        segments = 60
      )
    }
    val hitTolerancePx = with(density) { 26.dp.toPx() }

    val heroLeftYDp = with(density) { bezierSpec.p0.y.toDp() }
    val heroShape = remember(compact) { portraitCurvedHeroShape(isCompactHeight = compact) }

    // 1. Full-bleed Top Curved Album Art Hero (behind status bar)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          alpha = artworkRevealProgress
          scaleX = 0.96f + 0.04f * artworkRevealProgress
          scaleY = 0.96f + 0.04f * artworkRevealProgress
        }
        .clip(heroShape)
        .pointerInput(track?.id) {
          detectHorizontalDragGestures(
            onDragEnd = {
              val dx = swipeOffsetPx.value
              val threshold = widthPx * 0.16f
              scope.launch {
                if (dx <= -threshold) {
                  latestOnNext()
                } else if (dx >= threshold) {
                  latestOnSwipePrev()
                }
                swipeOffsetPx.animateTo(0f, spring(stiffness = 460f, dampingRatio = 0.82f))
              }
            },
            onDragCancel = {
              scope.launch { swipeOffsetPx.animateTo(0f, spring(stiffness = 460f, dampingRatio = 0.82f)) }
            },
            onHorizontalDrag = { change, dragAmount ->
              if (change.position.y <= bezierSpec.p0.y) {
                change.consume()
                scope.launch {
                  swipeOffsetPx.snapTo((swipeOffsetPx.value + dragAmount).coerceIn(-widthPx * 0.35f, widthPx * 0.35f))
                }
              }
            }
          )
        }
    ) {
      Crossfade(
        targetState = track?.id to track?.artworkPath,
        animationSpec = tween(durationMillis = 280),
        label = "curvedPortraitArtworkCrossfade",
        modifier = Modifier
          .fillMaxWidth()
          .height(heroLeftYDp + 6.dp)
          .align(Alignment.TopCenter)
          .onGloballyPositioned { coords ->
            if (reportSharedLabelBounds && isStageVisible) {
              sharedTransition?.updateVinylCenterLabelBounds(
                coords = coords,
                layout = NowPlayingLayout.CURVED_COVER,
                isLandscape = false
              )
            }
          }
          .graphicsLayer {
            translationX = swipeOffsetPx.value * 0.24f
            alpha = centerLabelAlpha
          }
      ) { (_, artPath) ->
        CoverArtImage(
          artworkPath = artPath,
          contentDescription = track?.title ?: "Album art",
          cacheOnly = deferUncachedRemoteArtwork,
          highQuality = true,
          modifier = Modifier.fillMaxSize()
        )
      }

      // Subtle top gradient scrim so status bar & collapse pill remain legible on bright covers
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (compact) 72.dp else 96.dp)
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color.Black.copy(alpha = 0.34f),
                Color.Transparent
              )
            )
          )
      )
    }

    // 2. Curved Playback Progress & Interactive Scrub Arc hugging below the artwork curve
    val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
    CurvedArcScrubOverlay(
      arcPoints = arcPoints,
      progress01 = displayedProgress,
      isScrubbing = isScrubbing,
      hitTolerancePx = hitTolerancePx,
      accent = ambientPalette.primary,
      activeStrokeColor = primaryTint,
      trackStrokeColor = secondaryTint.copy(alpha = 0.36f),
      onScrubStart = { p ->
        isScrubbing = true
        scrubProgress = p
      },
      onScrubMove = { p -> scrubProgress = p },
      onScrubEnd = { p ->
        isScrubbing = false
        if (latestDurationMs > 0L) {
          latestOnSeekTo((p * latestDurationMs).toLong())
        }
      },
      onScrubCancel = { isScrubbing = false }
    )

    // Arc endpoint timestamps ("0:00" on left end, "5:10" on right end)
    val arcStartPt = arcPoints.firstOrNull()
    val arcEndPt = arcPoints.lastOrNull()
    val currentTimeMs = (displayedProgress * durationMs).toLong()
    if (arcStartPt != null && arcEndPt != null) {
      val leftTimeY = (arcStartPt.y + with(density) { 5.dp.toPx() }).roundToInt()
      val rightTimeY = (arcEndPt.y + with(density) { 5.dp.toPx() }).roundToInt()
      Text(
        text = formatSimpleDuration(currentTimeMs),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = secondaryTint,
        modifier = Modifier
          .align(Alignment.TopStart)
          .offset { IntOffset(with(density) { 6.dp.roundToPx() }, leftTimeY) }
          .graphicsLayer { alpha = metadataRevealProgress }
      )
      Text(
        text = formatSimpleDuration(durationMs),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = secondaryTint,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset { IntOffset(-with(density) { 8.dp.roundToPx() }, rightTimeY) }
          .graphicsLayer { alpha = metadataRevealProgress }
      )
    }

    // Floating time preview pill while dragging along the curved progress arc
    AnimatedVisibility(
      visible = isScrubbing && durationMs > 0L,
      enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.9f, animationSpec = tween(110)),
      exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f, animationSpec = tween(150)),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = (heroLeftYDp - 44.dp).coerceAtLeast(36.dp))
    ) {
      val previewMs = (scrubProgress * durationMs).toLong()
      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, primaryTint.copy(alpha = 0.28f))
      ) {
        Text(
          text = "${formatSimpleDuration(previewMs)} / ${formatSimpleDuration(durationMs)}",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = primaryTint,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
      }
    }

    // 3. Top-center collapse pill handle only
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 4.dp)
        .graphicsLayer {
          alpha = topBarRevealProgress
          translationY = -(1f - topBarRevealProgress) * 16.dp.toPx()
        }
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .clickable(onClick = onClose)
          .semantics { contentDescription = "Minimize player" }
          .testTag("fs_collapse_button")
          .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(width = 36.dp, height = 3.5.dp)
            .clip(CircleShape)
            .background(primaryTint.copy(alpha = 0.45f))
        )
      }
    }

    // 4. Lower Stage: Left Editorial Kinetic Lockup + Bottom Metadata, Right 6 Action Circles, Spec + Volume + 3-Icon Tabs
    val actionBtnSize = if (compact || stageH < 680.dp) 36.dp else 42.dp
    val actionGap = if (compact || stageH < 680.dp) 5.5.dp else 7.5.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(
          top = heroLeftYDp + 24.dp,
          bottom = if (compact) 4.dp else 6.dp
        ),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = sidePadDp)
          .testTag("fs_player_controls_body")
      ) {
        // Left Column: Bold Editorial Headline / Lyric Lockup + Bottom-Anchored Track Metadata
        Column(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .padding(end = actionBtnSize + 14.dp, bottom = 4.dp)
            .graphicsLayer {
              alpha = metadataRevealProgress
              translationY = (1f - metadataRevealProgress) * 20.dp.toPx()
            },
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          EditorialWordSwipeHeadline(
            lyrics = lyrics,
            activeLyricIndex = activeLyricIndex,
            lyricsClockSecState = lyricsClockSecState,
            fallbackRawText = posterHeadlineRaw,
            fallbackAnnotated = posterHeadlineAnnotated,
            primarySizeSp = if (compact) 25f else 30f,
            secondarySizeSp = if (compact) 17f else 20f,
            lineHeightSp = if (compact) 28f else 34f,
            maxLines = 3,
            primaryTint = primaryTint,
            isStageVisible = isStageVisible,
            onClick = { onSelectTab(PlayerSheetTab.LYRICS) },
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 6.dp, bottom = 4.dp)
          )

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = track?.title ?: "No track selected",
              fontFamily = PlusJakartaFontFamily,
              fontSize = if (compact) 17.5.sp else 19.5.sp,
              fontWeight = FontWeight.Bold,
              color = primaryTint,
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
            Text(
              text = track?.artist ?: "Load local audio files to begin",
              fontSize = if (compact) 12.sp else 13.5.sp,
              fontWeight = FontWeight.Normal,
              color = secondaryTint,
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
            Text(
              text = playingFromLabel,
              fontSize = if (compact) 10.5.sp else 11.sp,
              color = secondaryTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        // Right Edge Vertical Column of 6 Circular Ambient Action Buttons: [Layout] [...] [Heart] [<<] [Play/Pause] [>>]
        RechordRightActionColumn(
          track = track,
          playbackState = playbackState,
          isFavorite = isFavorite,
          compact = compact,
          buttonSize = actionBtnSize,
          gap = actionGap,
          currentLayout = NowPlayingLayout.CURVED_COVER,
          ambientPalette = ambientPalette,
          showMoreMenu = showMoreMenu,
          onShowMoreMenuChange = onShowMoreMenuChange,
          onOpenLayoutPicker = onSwitchLayout,
          onToggleOrientation = onToggleOrientation,
          onToggleFavorite = onToggleFavorite,
          onPrev = onPrev,
          onTogglePlayPause = onTogglePlayPause,
          onNext = onNext,
          onEditTrack = onEditTrack,
          onSearchCoverArt = onSearchCoverArt,
          onEditLyrics = onEditLyrics,
          onOpenLyricsProvider = onOpenLyricsProvider,
          onImportLrc = onImportLrc,
          onAddToPlaylist = onAddToPlaylist,
          onOpenSleepTimer = onOpenSleepTimer,
          onOpenSettings = onOpenSettings,
          lyricsOffsetMs = lyricsOffsetMs,
          onOpenAlbum = onOpenAlbum,
          onOpenArtist = onOpenArtist,
          onOpenSongInfo = onOpenSongInfo,
          onOpenLyricsOffset = onOpenLyricsOffset,
          onCopyLog = onCopyLog,
          onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
          onRequestDeleteFromDevice = onRequestDeleteFromDevice,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 28.dp.toPx()
            }
        )
      }

      Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))

      RechordPlayerFooter(
        audioSpecLine = audioSpecLine,
        audioOutputLabel = audioOutputLabel,
        volume = playbackState.volume,
        isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
        compact = compact,
        sidePadDp = (sidePadDp - 4.dp).coerceAtLeast(8.dp),
        ambientPalette = ambientPalette,
        controlsRevealProgress = controlsRevealProgress,
        activeTab = PlayerSheetTab.NOW_PLAYING,
        onVolumeChange = onSetVolume,
        onLockedVolumeAttempt = onLockedVolumeAttempt,
        onSelectTab = onSelectTab
      )
    }
  }
}

@Composable
internal fun CurvedCoverLandscapeStage(
  track: Track?,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long,
  deferUncachedRemoteArtwork: Boolean,
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  bitPerfectStatus: BitPerfectStatus,
  @Suppress("UNUSED_PARAMETER") voiceState: VoiceUiState,
  isFavorite: Boolean,
  compact: Boolean,
  sidePadDp: Dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  artworkRevealProgress: Float,
  centerLabelAlpha: Float = artworkRevealProgress,
  metadataRevealProgress: Float = 1f,
  controlsRevealProgress: Float,
  topBarRevealProgress: Float,
  reportSharedLabelBounds: Boolean,
  isStageVisible: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  @Suppress("UNUSED_PARAMETER") onMicTap: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onSwipePrev: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSetVolume: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  onToggleFavorite: () -> Unit,
  @Suppress("UNUSED_PARAMETER") onToggleShuffle: () -> Unit,
  onEditTrack: () -> Unit,
  onSearchCoverArt: () -> Unit = {},
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onSwitchLayout: () -> Unit,
  onToggleOrientation: () -> Unit = {},
  onSelectTab: (PlayerSheetTab) -> Unit,
  lyricsOffsetMs: Long = 0L,
  onOpenAlbum: () -> Unit = {},
  onOpenArtist: () -> Unit = {},
  onOpenSongInfo: () -> Unit = {},
  onOpenLyricsOffset: () -> Unit = {},
  onCopyLog: () -> Unit = {},
  onRequestRemoveFromLibrary: () -> Unit = {},
  onRequestDeleteFromDevice: () -> Unit = {}
) {
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val audioSpecLine = rememberAudioSpecSummary(track = track, bitPerfectStatus = bitPerfectStatus)

  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary
  val playingFromLabel = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" }
    ?: "Playing from Songs"

  val activeLyricIndex by remember(lyrics, lyricsClockSecState) {
    derivedStateOf { findActiveLyricIndex(lyrics, lyricsClockSecState.value) }
  }
  val posterHeadlineRaw = remember(lyrics, activeLyricIndex, track?.title, lyricsMeta.isAutoSearching) {
    when {
      lyrics.isNotEmpty() -> lyrics.getOrNull(activeLyricIndex)?.text?.trim().orEmpty()
        .ifEmpty { track?.title ?: "No track selected" }
      lyricsMeta.isAutoSearching -> "Searching lyrics…"
      else -> track?.title ?: "No track selected"
    }
  }
  val posterHeadlineAnnotated = remember(posterHeadlineRaw, compact) {
    buildEditorialHeadlineAnnotated(
      text = posterHeadlineRaw,
      primarySizeSp = if (compact) 25f else 28f,
      secondarySizeSp = if (compact) 16.5f else 19f
    )
  }

  val durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L
  val liveProgress = rememberSmoothPlaybackProgress(
    trackId = track?.id,
    durationMs = durationMs,
    positionMsProvider = positionMsProvider,
    isPlaying = playbackState.isPlaying
  )

  var isScrubbing by remember { mutableStateOf(false) }
  var scrubProgress by remember { mutableFloatStateOf(0f) }
  val swipeOffsetPx = remember { Animatable(0f) }
  val latestOnNext by rememberUpdatedState(onNext)
  val latestOnSwipePrev by rememberUpdatedState(onSwipePrev)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)
  val latestDurationMs by rememberUpdatedState(durationMs)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageW = maxWidth
    val stageH = maxHeight
    val widthPx = with(density) { stageW.toPx() }
    val heightPx = with(density) { stageH.toPx() }
    val bezierSpec = remember(widthPx, heightPx) {
      computeLandscapeCoverBezier(widthPx, heightPx)
    }
    val arcGapPx = with(density) { 5.5.dp.toPx() }
    val arcPoints = remember(bezierSpec, arcGapPx) {
      sampleCurvedScrubArcPoints(
        spec = bezierSpec,
        outwardNormalSign = -1f,
        offsetPx = arcGapPx,
        tStart = 0.085f,
        tEnd = 0.915f,
        segments = 60
      )
    }
    val hitTolerancePx = with(density) { 26.dp.toPx() }
    val heroShape = remember { landscapeCurvedHeroShape() }

    val rightPaneStartPad = stageW * 0.496f
    val rightPaneEndPad = sidePadDp + 6.dp

    // 1. Full-bleed Left Curved Album Art Hero
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          alpha = artworkRevealProgress
          scaleX = 0.96f + 0.04f * artworkRevealProgress
          scaleY = 0.96f + 0.04f * artworkRevealProgress
        }
        .clip(heroShape)
        .pointerInput(track?.id) {
          detectHorizontalDragGestures(
            onDragEnd = {
              val dx = swipeOffsetPx.value
              val threshold = widthPx * 0.11f
              scope.launch {
                if (dx <= -threshold) {
                  latestOnNext()
                } else if (dx >= threshold) {
                  latestOnSwipePrev()
                }
                swipeOffsetPx.animateTo(0f, spring(stiffness = 460f, dampingRatio = 0.82f))
              }
            },
            onDragCancel = {
              scope.launch { swipeOffsetPx.animateTo(0f, spring(stiffness = 460f, dampingRatio = 0.82f)) }
            },
            onHorizontalDrag = { change, dragAmount ->
              if (change.position.x <= bezierSpec.p0.x) {
                change.consume()
                scope.launch {
                  swipeOffsetPx.snapTo((swipeOffsetPx.value + dragAmount).coerceIn(-widthPx * 0.25f, widthPx * 0.25f))
                }
              }
            }
          )
        }
    ) {
      Crossfade(
        targetState = track?.id to track?.artworkPath,
        animationSpec = tween(durationMillis = 280),
        label = "curvedLandscapeArtworkCrossfade",
        modifier = Modifier
          .fillMaxHeight()
          .width(stageW * 0.48f)
          .onGloballyPositioned { coords ->
            if (reportSharedLabelBounds && isStageVisible) {
              sharedTransition?.updateVinylCenterLabelBounds(
                coords = coords,
                layout = NowPlayingLayout.CURVED_COVER,
                isLandscape = true
              )
            }
          }
          .graphicsLayer {
            translationX = swipeOffsetPx.value * 0.22f
            alpha = centerLabelAlpha
          }
      ) { (_, artPath) ->
        CoverArtImage(
          artworkPath = artPath,
          contentDescription = track?.title ?: "Album art",
          cacheOnly = deferUncachedRemoteArtwork,
          highQuality = true,
          modifier = Modifier.fillMaxSize()
        )
      }
    }

    // 2. Curved Vertical Scrub Arc along right curve of landscape artwork
    val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
    CurvedArcScrubOverlay(
      arcPoints = arcPoints,
      progress01 = displayedProgress,
      isScrubbing = isScrubbing,
      hitTolerancePx = hitTolerancePx,
      accent = ambientPalette.primary,
      activeStrokeColor = primaryTint,
      trackStrokeColor = secondaryTint.copy(alpha = 0.36f),
      onScrubStart = { p ->
        isScrubbing = true
        scrubProgress = p
      },
      onScrubMove = { p -> scrubProgress = p },
      onScrubEnd = { p ->
        isScrubbing = false
        if (latestDurationMs > 0L) {
          latestOnSeekTo((p * latestDurationMs).toLong())
        }
      },
      onScrubCancel = { isScrubbing = false }
    )

    // Arc endpoint timestamps ("5:10" at top of arc, "0:00" at bottom of arc)
    val arcStartPt = arcPoints.firstOrNull()
    val arcEndPt = arcPoints.lastOrNull()
    val currentTimeMs = (displayedProgress * durationMs).toLong()
    if (arcStartPt != null && arcEndPt != null) {
      val topTimeX = (arcStartPt.x + with(density) { 8.dp.toPx() }).roundToInt()
      val topTimeY = (arcStartPt.y - with(density) { 14.dp.toPx() }).roundToInt()
        .coerceAtLeast(with(density) { 6.dp.roundToPx() })
      val bottomTimeX = (arcEndPt.x + with(density) { 8.dp.toPx() }).roundToInt()
      val bottomTimeY = (arcEndPt.y - with(density) { 2.dp.toPx() }).roundToInt()
        .coerceAtMost((heightPx - with(density) { 18.dp.toPx() }).roundToInt().coerceAtLeast(0))

      Text(
        text = formatSimpleDuration(durationMs),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = secondaryTint,
        modifier = Modifier
          .align(Alignment.TopStart)
          .offset { IntOffset(topTimeX, topTimeY) }
          .graphicsLayer { alpha = metadataRevealProgress }
      )
      Text(
        text = formatSimpleDuration(currentTimeMs),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = secondaryTint,
        modifier = Modifier
          .align(Alignment.TopStart)
          .offset { IntOffset(bottomTimeX, bottomTimeY) }
          .graphicsLayer { alpha = metadataRevealProgress }
      )
    }

    // Floating scrub timestamp pill during landscape arc drag
    AnimatedVisibility(
      visible = isScrubbing && durationMs > 0L,
      enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.9f, animationSpec = tween(110)),
      exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f, animationSpec = tween(150)),
      modifier = Modifier
        .align(Alignment.TopStart)
        .statusBarsPadding()
        .padding(start = rightPaneStartPad + 2.dp, top = 8.dp)
    ) {
      val previewMs = (scrubProgress * durationMs).toLong()
      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, primaryTint.copy(alpha = 0.28f))
      ) {
        Text(
          text = "${formatSimpleDuration(previewMs)} / ${formatSimpleDuration(durationMs)}",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = primaryTint,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
      }
    }

    // 3. Right Pane: Top Collapse Pill, Metadata + Editorial Headline, 6-Button Row, Spec + Volume + 3-Icon Nav
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        .padding(
          start = rightPaneStartPad,
          end = rightPaneEndPad,
          top = if (compact) 4.dp else 8.dp,
          bottom = if (compact) 4.dp else 8.dp
        ),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Subtle top-left collapse handle pill only
      Box(
        modifier = Modifier
          .graphicsLayer {
            alpha = topBarRevealProgress
            translationY = -(1f - topBarRevealProgress) * 14.dp.toPx()
          }
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClose)
            .semantics { contentDescription = "Minimize player" }
            .testTag("fs_collapse_button")
            .padding(end = 16.dp, top = 6.dp, bottom = 6.dp),
          contentAlignment = Alignment.CenterStart
        ) {
          Box(
            modifier = Modifier
              .size(width = 34.dp, height = 3.5.dp)
              .clip(CircleShape)
              .background(primaryTint.copy(alpha = 0.42f))
          )
        }
      }

      // Upper-middle Metadata & Bold Editorial Headline / Lyric Lockup
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .graphicsLayer {
            alpha = metadataRevealProgress
            translationY = (1f - metadataRevealProgress) * 16.dp.toPx()
          }
          .testTag("fs_player_controls_body"),
        verticalArrangement = Arrangement.Top
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
          Text(
            text = track?.title ?: "No track selected",
            fontFamily = PlusJakartaFontFamily,
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            color = primaryTint,
            maxLines = 1,
            modifier = Modifier.basicMarquee(
              iterations = Int.MAX_VALUE,
              repeatDelayMillis = 1200,
              initialDelayMillis = 900,
              velocity = 36.dp
            )
          )
          Text(
            text = track?.artist ?: "Load local audio files to begin",
            fontSize = if (compact) 12.sp else 13.sp,
            fontWeight = FontWeight.Normal,
            color = secondaryTint,
            maxLines = 1,
            modifier = Modifier.basicMarquee(
              iterations = Int.MAX_VALUE,
              repeatDelayMillis = 1200,
              initialDelayMillis = 900,
              velocity = 36.dp
            )
          )
          Text(
            text = playingFromLabel,
            fontSize = if (compact) 10.5.sp else 11.sp,
            color = secondaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (bitPerfectStatus.nowPlayingBadgeText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(1.dp))
            BitPerfectNowPlayingBadge(
              status = bitPerfectStatus,
              compact = true,
              onClick = onOpenAudioSettings
            )
          }
        }

        Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))

        EditorialWordSwipeHeadline(
          lyrics = lyrics,
          activeLyricIndex = activeLyricIndex,
          lyricsClockSecState = lyricsClockSecState,
          fallbackRawText = posterHeadlineRaw,
          fallbackAnnotated = posterHeadlineAnnotated,
          primarySizeSp = if (compact) 25f else 28f,
          secondarySizeSp = if (compact) 16.5f else 19f,
          lineHeightSp = if (compact) 27f else 31f,
          maxLines = 2,
          primaryTint = primaryTint,
          isStageVisible = isStageVisible,
          onClick = { onSelectTab(PlayerSheetTab.LYRICS) },
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
        )
      }

      // Centered 6-Button Row + Audio Spec Summary + Inline Volume Slider + Bottom 3-Icon Nav
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 24.dp.toPx()
          },
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        LandscapeRechordActionRow(
          track = track,
          playbackState = playbackState,
          isFavorite = isFavorite,
          compact = compact,
          currentLayout = settings.nowPlayingLayout,
          ambientPalette = ambientPalette,
          showMoreMenu = showMoreMenu,
          onShowMoreMenuChange = onShowMoreMenuChange,
          onPrev = onPrev,
          onTogglePlayPause = onTogglePlayPause,
          onNext = onNext,
          onToggleFavorite = onToggleFavorite,
          onSwitchLayout = onSwitchLayout,
          onToggleOrientation = onToggleOrientation,
          onEditTrack = onEditTrack,
          onSearchCoverArt = onSearchCoverArt,
          onEditLyrics = onEditLyrics,
          onOpenLyricsProvider = onOpenLyricsProvider,
          onImportLrc = onImportLrc,
          onAddToPlaylist = onAddToPlaylist,
          onOpenSleepTimer = onOpenSleepTimer,
          onOpenSettings = onOpenSettings,
          lyricsOffsetMs = lyricsOffsetMs,
          onOpenAlbum = onOpenAlbum,
          onOpenArtist = onOpenArtist,
          onOpenSongInfo = onOpenSongInfo,
          onOpenLyricsOffset = onOpenLyricsOffset,
          onCopyLog = onCopyLog,
          onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
          onRequestDeleteFromDevice = onRequestDeleteFromDevice,
          modifier = Modifier.fillMaxWidth()
        )

        if (audioSpecLine.isNotBlank()) {
          Text(
            text = audioSpecLine,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = secondaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("fs_audio_spec_line")
          )
        }

        InlineVolumeSliderRow(
          volume = playbackState.volume,
          isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
          onVolumeChange = onSetVolume,
          onLockedVolumeAttempt = onLockedVolumeAttempt,
          compact = compact,
          accent = ambientPalette.primary,
          teal = ambientPalette.secondary,
          primaryTint = primaryTint,
          secondaryTint = secondaryTint
        )

        LandscapeBottomTabIconRow(
          activeTab = PlayerSheetTab.NOW_PLAYING,
          onSelectTab = onSelectTab,
          activeTint = primaryTint,
          inactiveTint = secondaryTint.copy(alpha = 0.78f),
          showIndicator = false,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}

@Composable
private fun CurvedArcScrubOverlay(
  arcPoints: List<Offset>,
  progress01: Float,
  isScrubbing: Boolean,
  hitTolerancePx: Float,
  accent: Color,
  activeStrokeColor: Color = Color.White,
  trackStrokeColor: Color = Color.White.copy(alpha = 0.22f),
  onScrubStart: (Float) -> Unit,
  onScrubMove: (Float) -> Unit,
  onScrubEnd: (Float) -> Unit,
  onScrubCancel: () -> Unit
) {
  val currentArcPoints by rememberUpdatedState(arcPoints)
  val currentOnStart by rememberUpdatedState(onScrubStart)
  val currentOnMove by rememberUpdatedState(onScrubMove)
  val currentOnEnd by rememberUpdatedState(onScrubEnd)
  val currentOnCancel by rememberUpdatedState(onScrubCancel)

  val smoothStrokeScale by animateFloatAsState(
    targetValue = if (isScrubbing) 1.55f else 1f,
    animationSpec = spring(stiffness = 480f, dampingRatio = 0.8f),
    label = "curvedScrubStroke"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .pointerInput(hitTolerancePx) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val pts = currentArcPoints
          val (dist, initialProgress) = computeArcProgressFromPoint(down.position, pts)
          if (dist > hitTolerancePx) return@awaitEachGesture

          down.consume()
          var latestProgress = initialProgress
          currentOnStart(latestProgress)

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
            if (change == null || change.changedToUpIgnoreConsumed()) {
              change?.consume()
              currentOnEnd(latestProgress)
              break
            }
            if (!change.pressed) {
              currentOnCancel()
              break
            }
            change.consume()
            val (_, nextProg) = computeArcProgressFromPoint(change.position, pts)
            latestProgress = nextProg
            currentOnMove(latestProgress)
          }
        }
      }
      .testTag("fs_curved_scrub_arc")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val pts = currentArcPoints
      if (pts.size < 2) return@Canvas

      val trackPath = Path().apply {
        moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
          lineTo(pts[i].x, pts[i].y)
        }
      }
      val baseStrokePx = 2.3.dp.toPx() * smoothStrokeScale
      drawPath(
        path = trackPath,
        color = trackStrokeColor,
        style = Stroke(width = baseStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
      )

      val clampedProg = progress01.coerceIn(0f, 1f)
      if (clampedProg > 0.002f) {
        val exactSeg = clampedProg * (pts.size - 1)
        val fullIdx = exactSeg.toInt().coerceIn(0, pts.size - 2)
        val endPt = interpolatePointAlongArc(pts, clampedProg)
        val activePath = Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 1..fullIdx) {
            lineTo(pts[i].x, pts[i].y)
          }
          lineTo(endPt.x, endPt.y)
        }
        drawPath(
          path = activePath,
          color = activeStrokeColor.copy(alpha = if (isScrubbing) 1f else 0.90f),
          style = Stroke(width = baseStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (isScrubbing) {
          drawCircle(
            color = accent.copy(alpha = 0.36f),
            radius = 11.dp.toPx(),
            center = endPt
          )
          drawCircle(
            color = activeStrokeColor,
            radius = 5.dp.toPx(),
            center = endPt
          )
        }
      }
    }
  }
}

// Shared rememberSmoothPlaybackProgress lives in PortraitNowPlayingStages.kt

@Composable
internal fun rememberAudioOutputDeviceLabel(bitPerfectStatus: BitPerfectStatus): String {
  val context = LocalContext.current
  var detectedLabel by remember { mutableStateOf("This phone") }

  DisposableEffect(context) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    fun resolve(): String {
      val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
      val bt = outputs.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
      }
      if (bt != null) {
        val name = bt.productName?.toString()?.trim().orEmpty()
        return name.ifEmpty { "Bluetooth audio" }
      }
      val usb = outputs.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET
      }
      if (usb != null) {
        val name = usb.productName?.toString()?.trim().orEmpty()
        return name.ifEmpty { "USB DAC" }
      }
      val wired = outputs.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
      }
      if (wired != null) return "Wired headphones"
      return "This phone"
    }

    detectedLabel = runCatching { resolve() }.getOrDefault("This phone")
    val callback = object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        detectedLabel = runCatching { resolve() }.getOrDefault("This phone")
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        detectedLabel = runCatching { resolve() }.getOrDefault("This phone")
      }
    }
    audioManager?.registerAudioDeviceCallback(callback, null)
    onDispose {
      audioManager?.unregisterAudioDeviceCallback(callback)
    }
  }

  return when {
    bitPerfectStatus.isBitPerfectActive && bitPerfectStatus.usbDeviceName.isNotBlank() ->
      bitPerfectStatus.usbDeviceName
    bitPerfectStatus.isBitPerfectActive -> "USB DAC"
    bitPerfectStatus.usbDeviceConnected && bitPerfectStatus.usbDeviceName.isNotBlank() ->
      bitPerfectStatus.usbDeviceName
    else -> detectedLabel
  }
}

private fun formatSimpleDuration(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}

@Composable
private fun EditorialWordSwipeHeadline(
  lyrics: List<LyricLine>,
  activeLyricIndex: Int,
  lyricsClockSecState: State<Float>,
  fallbackRawText: String,
  fallbackAnnotated: AnnotatedString,
  primarySizeSp: Float,
  secondarySizeSp: Float,
  lineHeightSp: Float,
  maxLines: Int,
  primaryTint: Color,
  isStageVisible: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val hasLyrics = lyrics.isNotEmpty()
  val (swipeActiveColor, swipeBrightEdgeColor, swipeUnsungColor) = remember(primaryTint) {
    resolveNowPlayingWordSwipePalette(primaryTint)
  }
  val swipeGlowColor = remember(swipeBrightEdgeColor, primaryTint) {
    val lum = 0.299f * primaryTint.red + 0.587f * primaryTint.green + 0.114f * primaryTint.blue
    if (lum >= 0.45f) swipeBrightEdgeColor.copy(alpha = 0.62f) else primaryTint.copy(alpha = 0.28f)
  }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .testTag("fs_now_playing_lyrics_ribbon")
  ) {
    if (!hasLyrics) {
      Text(
        text = fallbackAnnotated,
        color = primaryTint,
        lineHeight = lineHeightSp.sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
      )
    } else if (!isStageVisible) {
      val line = lyrics.getOrNull(activeLyricIndex)
      val curSec = lyricsClockSecState.value
      val text = remember(
        line,
        curSec,
        fallbackAnnotated,
        primarySizeSp,
        secondarySizeSp,
        swipeActiveColor,
        swipeBrightEdgeColor,
        swipeUnsungColor,
        swipeGlowColor
      ) {
        if (line != null && line.text.isNotBlank()) {
          buildNowPlayingWordSwipeAnnotatedText(
            line = line,
            curSec = curSec,
            activeColor = swipeActiveColor,
            brightEdgeColor = swipeBrightEdgeColor,
            unsungColor = swipeUnsungColor,
            glowColor = swipeGlowColor,
            firstWordFontSizeSp = primarySizeSp,
            remainderFontSizeSp = secondarySizeSp,
            firstWordFontWeight = FontWeight.ExtraBold,
            remainderFontWeight = FontWeight.SemiBold
          )
        } else {
          fallbackAnnotated
        }
      }
      Text(
        text = text,
        color = primaryTint,
        lineHeight = lineHeightSp.sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
      )
    } else {
      AnimatedContent(
        targetState = activeLyricIndex to fallbackRawText,
        transitionSpec = {
          val forward = targetState.first >= initialState.first
          val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
          ) { fullWidth ->
            if (forward) (fullWidth * 0.30f).roundToInt() else -(fullWidth * 0.30f).roundToInt()
          } + fadeIn(animationSpec = tween(durationMillis = 210))
          val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
          ) { fullWidth ->
            if (forward) -(fullWidth * 0.30f).roundToInt() else (fullWidth * 0.30f).roundToInt()
          } + fadeOut(animationSpec = tween(durationMillis = 160))
          (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = "posterEditorialWordSwipe",
        modifier = Modifier.fillMaxWidth()
      ) { (targetIdx, _) ->
        val targetLine = lyrics.getOrNull(targetIdx)
        val curSec = lyricsClockSecState.value
        val annotated = remember(
          targetLine,
          curSec,
          fallbackAnnotated,
          primarySizeSp,
          secondarySizeSp,
          swipeActiveColor,
          swipeBrightEdgeColor,
          swipeUnsungColor,
          swipeGlowColor
        ) {
          if (targetLine != null && targetLine.text.isNotBlank()) {
            buildNowPlayingWordSwipeAnnotatedText(
              line = targetLine,
              curSec = curSec,
              activeColor = swipeActiveColor,
              brightEdgeColor = swipeBrightEdgeColor,
              unsungColor = swipeUnsungColor,
              glowColor = swipeGlowColor,
              firstWordFontSizeSp = primarySizeSp,
              remainderFontSizeSp = secondarySizeSp,
              firstWordFontWeight = FontWeight.ExtraBold,
              remainderFontWeight = FontWeight.SemiBold
            )
          } else {
            fallbackAnnotated
          }
        }
        Text(
          text = annotated,
          color = primaryTint,
          lineHeight = lineHeightSp.sp,
          maxLines = maxLines,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}
