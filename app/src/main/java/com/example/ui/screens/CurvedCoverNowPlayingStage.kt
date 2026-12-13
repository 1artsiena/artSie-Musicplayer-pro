package com.example.ui.screens

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.LyricLine
import com.example.model.LyricsAnimStyle
import com.example.model.NowPlayingLayout
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.buildNowPlayingKaraokeAnnotatedText
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.util.LyricsOffsetMath
import com.example.viewmodel.ActiveLyricsSourceMeta
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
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
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onSwitchLayout: () -> Unit,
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
  val palette = LocalPlayerPalette.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT
  val audioOutputLabel = rememberAudioOutputDeviceLabel(bitPerfectStatus)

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
      accent = palette.accent,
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
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
      ) {
        Text(
          text = "${formatSimpleDuration(previewMs)} / ${formatSimpleDuration(durationMs)}",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
      }
    }

    // 3. Top-center collapse pill handle & subtle top-left voice mic button
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(top = 4.dp, start = sidePadDp, end = sidePadDp)
        .graphicsLayer {
          alpha = topBarRevealProgress
          translationY = -(1f - topBarRevealProgress) * 16.dp.toPx()
        }
    ) {
      IconButton(
        onClick = onMicTap,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .minimumInteractiveComponentSize()
          .size(32.dp)
          .clip(CircleShape)
          .background(if (isVoiceActive) palette.accent else Color.Black.copy(alpha = 0.22f))
          .then(if (isVoiceActive) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier)
          .testTag("fs_voice_mic_button")
      ) {
        Icon(
          imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
          contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
          tint = Color.White.copy(alpha = if (isVoiceActive) 1f else 0.76f),
          modifier = Modifier.size(16.dp)
        )
      }

      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .clickable(onClick = onClose)
          .semantics { contentDescription = "Minimize player" }
          .testTag("fs_collapse_button")
          .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(width = 36.dp, height = 3.5.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.42f))
        )
      }
    }

    // 4. Lower Stage: Inline 5-Line Lyrics + Vertical 6 Action Circles + Metadata + Volume + Bottom 3-Icon Tabs
    val actionBtnSize = if (compact || stageH < 680.dp) 36.dp else 42.dp
    val actionGap = if (compact || stageH < 680.dp) 5.5.dp else 7.5.dp
    val actionIconSize = (actionBtnSize * 0.50f).coerceIn(17.dp, 21.dp)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(
          top = heroLeftYDp + 12.dp,
          bottom = if (compact) 4.dp else 6.dp
        ),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Middle Content Zone: Left (5-line lyrics on top -> Title/Artist/Playing from at bottom) + Right (6 vertical action circles)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = sidePadDp)
          .testTag("fs_player_controls_body")
      ) {
        // Left Column: 5-line synchronized lyrics + bottom-anchored Track Metadata
        Column(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .padding(end = actionBtnSize + 12.dp)
            .graphicsLayer {
              alpha = metadataRevealProgress
              translationY = (1f - metadataRevealProgress) * 20.dp.toPx()
            },
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          CurvedLayoutInlineLyricsBlock(
            lyrics = lyrics,
            curSecState = lyricsClockSecState,
            lyricsMeta = lyricsMeta,
            settings = settings,
            maxVisibleLines = if (compact || stageH < 680.dp) 4 else 5,
            fontSizeSp = if (compact || stageH < 680.dp) 13.5f else 14.5f,
            accentColor = palette.accent,
            tealColor = palette.teal,
            onSeekToMs = { lineMs ->
              onSeekTo(LyricsOffsetMath.computeLineSeekTargetMs(lineMs / 1000f, lyricsOffsetMs))
            },
            onOpenFullLyrics = { onSelectTab(PlayerSheetTab.LYRICS) },
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(bottom = 8.dp)
          )

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = track?.title ?: "No track selected",
              fontSize = if (compact) 19.sp else 21.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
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
              fontSize = if (compact) 12.5.sp else 14.sp,
              fontWeight = FontWeight.Normal,
              color = Color.White.copy(alpha = 0.72f),
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
            val albumSubtitle = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" } ?: ""
            if (albumSubtitle.isNotEmpty()) {
              Text(
                text = albumSubtitle,
                fontSize = if (compact) 10.5.sp else 11.5.sp,
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            if (bitPerfectStatus.nowPlayingBadgeText.isNotEmpty()) {
              Spacer(modifier = Modifier.height(2.dp))
              BitPerfectNowPlayingBadge(
                status = bitPerfectStatus,
                compact = true,
                onClick = onOpenAudioSettings
              )
            }
          }
        }

        // Right Edge Vertical Column of 6 Circular Action Buttons: [Shuffle] [...] [Favorite] [Prev] [Play/Pause] [Next]
        val circleBg = Color.White.copy(alpha = 0.14f)
        val circleBorder = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f))

        Column(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 28.dp.toPx()
            },
          verticalArrangement = Arrangement.spacedBy(actionGap),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          CurvedCircleActionButton(
            size = actionBtnSize,
            containerColor = if (playbackState.shuffleEnabled) palette.accent.copy(alpha = 0.28f) else circleBg,
            border = if (playbackState.shuffleEnabled) BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)) else circleBorder,
            onClick = onToggleShuffle,
            modifier = Modifier.testTag("fs_shuffle_button")
          ) {
            Icon(
              imageVector = AppIcons.Shuffle,
              contentDescription = "Shuffle",
              tint = if (playbackState.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(actionIconSize)
            )
          }

          FullScreenMoreMenuButton(
            track = track,
            compact = compact,
            showMoreMenu = showMoreMenu,
            onShowMoreMenuChange = onShowMoreMenuChange,
            onEditTrack = onEditTrack,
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
            currentLayout = settings.nowPlayingLayout,
            onSwitchNowPlayingLayout = onSwitchLayout,
            buttonSizeDp = actionBtnSize,
            containerColor = circleBg,
            border = circleBorder
          )

          CurvedCircleActionButton(
            size = actionBtnSize,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("fs_favorite_button")
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
              tint = if (isFavorite) FavoritePink else Color.White,
              modifier = Modifier.size(actionIconSize)
            )
          }

          CurvedCircleActionButton(
            size = actionBtnSize,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onPrev,
            modifier = Modifier.testTag("fs_prev_button")
          ) {
            Icon(
              imageVector = AppIcons.SkipPrevious,
              contentDescription = "Previous",
              tint = Color.White,
              modifier = Modifier.size(actionIconSize)
            )
          }

          CurvedPlayPauseCircleButton(
            size = actionBtnSize,
            iconSize = (actionIconSize * 1.12f).coerceAtMost(24.dp),
            isPlaying = playbackState.isPlaying,
            isBuffering = playbackState.isBuffering,
            trackId = track?.id,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onTogglePlayPause
          )

          CurvedCircleActionButton(
            size = actionBtnSize,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onNext,
            modifier = Modifier.testTag("fs_next_button")
          ) {
            Icon(
              imageVector = AppIcons.SkipNext,
              contentDescription = "Next",
              tint = Color.White,
              modifier = Modifier.size(actionIconSize)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(if (compact) 4.dp else 8.dp))

      // Full-Width Inline Volume Slider
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = (sidePadDp - 4.dp).coerceAtLeast(8.dp))
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 26.dp.toPx()
          }
      ) {
        InlineVolumeSliderRow(
          volume = playbackState.volume,
          isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
          onVolumeChange = onSetVolume,
          onLockedVolumeAttempt = onLockedVolumeAttempt,
          compact = compact,
          accent = palette.accent,
          teal = palette.teal
        )
      }

      Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

      // Bottom 3-icon navigation row + active audio output label ("This phone", etc.)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 22.dp.toPx()
          },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        LandscapeBottomTabIconRow(
          activeTab = PlayerSheetTab.NOW_PLAYING,
          onSelectTab = onSelectTab,
          modifier = Modifier.fillMaxWidth()
        )
        Text(
          text = audioOutputLabel,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White.copy(alpha = 0.54f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .padding(bottom = 2.dp)
            .testTag("fs_audio_output_label")
        )
      }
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
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onSwitchLayout: () -> Unit,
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
  val palette = LocalPlayerPalette.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val scope = rememberCoroutineScope()
  val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT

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

    val rightPaneStartPad = stageW * 0.488f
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
      accent = palette.accent,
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
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
      ) {
        Text(
          text = "${formatSimpleDuration(previewMs)} / ${formatSimpleDuration(durationMs)}",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
      }
    }

    // 3. Right Pane: Collapse Pill, Metadata, Multi-line Lyrics, 6-Button Row, Volume Slider, 3-Icon Nav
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
        )
        .graphicsLayer {
          alpha = controlsRevealProgress
          translationY = (1f - controlsRevealProgress) * 18.dp.toPx()
        },
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top-left collapse handle pill & subtle top-right voice mic button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = topBarRevealProgress },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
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
              .background(Color.White.copy(alpha = 0.36f))
          )
        }

        IconButton(
          onClick = onMicTap,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(CircleShape)
            .background(if (isVoiceActive) palette.accent else Color.White.copy(alpha = 0.08f))
            .then(if (isVoiceActive) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier)
            .testTag("fs_voice_mic_button")
        ) {
          Icon(
            imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
            contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
            tint = Color.White.copy(alpha = if (isVoiceActive) 1f else 0.70f),
            modifier = Modifier.size(15.dp)
          )
        }
      }

      // Middle Section: Title / Artist / Playing from + Multi-line Lyrics
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .graphicsLayer {
            alpha = metadataRevealProgress
            translationY = (1f - metadataRevealProgress) * 16.dp.toPx()
          }
          .testTag("fs_player_controls_body"),
        verticalArrangement = Arrangement.SpaceEvenly
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
          Text(
            text = track?.title ?: "No track selected",
            fontSize = if (compact) 19.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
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
            fontSize = if (compact) 12.5.sp else 13.5.sp,
            fontWeight = FontWeight.Normal,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            modifier = Modifier.basicMarquee(
              iterations = Int.MAX_VALUE,
              repeatDelayMillis = 1200,
              initialDelayMillis = 900,
              velocity = 36.dp
            )
          )
          val albumSubtitle = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" } ?: ""
          if (albumSubtitle.isNotEmpty()) {
            Text(
              text = albumSubtitle,
              fontSize = if (compact) 10.5.sp else 11.5.sp,
              color = Color.White.copy(alpha = 0.56f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          if (bitPerfectStatus.nowPlayingBadgeText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(1.dp))
            BitPerfectNowPlayingBadge(
              status = bitPerfectStatus,
              compact = true,
              onClick = onOpenAudioSettings
            )
          }
        }

        CurvedLayoutInlineLyricsBlock(
          lyrics = lyrics,
          curSecState = lyricsClockSecState,
          lyricsMeta = lyricsMeta,
          settings = settings,
          maxVisibleLines = if (compact) 3 else 4,
          fontSizeSp = if (compact) 13.5f else 15f,
          accentColor = palette.accent,
          tealColor = palette.teal,
          onSeekToMs = { lineMs ->
            onSeekTo(LyricsOffsetMath.computeLineSeekTargetMs(lineMs / 1000f, lyricsOffsetMs))
          },
          onOpenFullLyrics = { onSelectTab(PlayerSheetTab.LYRICS) },
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .padding(vertical = if (compact) 4.dp else 6.dp)
        )
      }

      // Centered 6-Button Horizontal Row + Inline Volume Slider + Bottom 3-Icon Nav
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 24.dp.toPx()
          },
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
      ) {
        BoxWithConstraints(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.Center
        ) {
          val gap = if (compact) 7.dp else 10.dp
          val btnSize = ((maxWidth - gap * 5) / 6f).coerceIn(33.dp, 43.dp)
          val iconSize = (btnSize * 0.52f).coerceIn(16.dp, 21.dp)
          val circleBg = Color.White.copy(alpha = 0.14f)
          val circleBorder = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f))

          Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
          ) {
            CurvedCircleActionButton(
              size = btnSize,
              containerColor = circleBg,
              border = circleBorder,
              onClick = onPrev,
              modifier = Modifier.testTag("fs_prev_button")
            ) {
              Icon(
                imageVector = AppIcons.SkipPrevious,
                contentDescription = "Previous",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
              )
            }

            CurvedPlayPauseCircleButton(
              size = btnSize,
              iconSize = (iconSize * 1.12f).coerceAtMost(24.dp),
              isPlaying = playbackState.isPlaying,
              isBuffering = playbackState.isBuffering,
              trackId = track?.id,
              containerColor = circleBg,
              border = circleBorder,
              onClick = onTogglePlayPause
            )

            CurvedCircleActionButton(
              size = btnSize,
              containerColor = circleBg,
              border = circleBorder,
              onClick = onNext,
              modifier = Modifier.testTag("fs_next_button")
            ) {
              Icon(
                imageVector = AppIcons.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
              )
            }

            CurvedCircleActionButton(
              size = btnSize,
              containerColor = circleBg,
              border = circleBorder,
              onClick = onToggleFavorite,
              modifier = Modifier.testTag("fs_favorite_button")
            ) {
              Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
                tint = if (isFavorite) FavoritePink else Color.White,
                modifier = Modifier.size(iconSize)
              )
            }

            FullScreenMoreMenuButton(
              track = track,
              compact = compact,
              showMoreMenu = showMoreMenu,
              onShowMoreMenuChange = onShowMoreMenuChange,
              onEditTrack = onEditTrack,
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
              currentLayout = settings.nowPlayingLayout,
              onSwitchNowPlayingLayout = onSwitchLayout,
              buttonSizeDp = btnSize,
              containerColor = circleBg,
              border = circleBorder
            )

            CurvedCircleActionButton(
              size = btnSize,
              containerColor = if (playbackState.shuffleEnabled) palette.accent.copy(alpha = 0.28f) else circleBg,
              border = if (playbackState.shuffleEnabled) BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)) else circleBorder,
              onClick = onToggleShuffle,
              modifier = Modifier.testTag("fs_shuffle_button")
            ) {
              Icon(
                imageVector = AppIcons.Shuffle,
                contentDescription = "Shuffle",
                tint = if (playbackState.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(iconSize)
              )
            }
          }
        }

        InlineVolumeSliderRow(
          volume = playbackState.volume,
          isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
          onVolumeChange = onSetVolume,
          onLockedVolumeAttempt = onLockedVolumeAttempt,
          compact = compact,
          accent = palette.accent,
          teal = palette.teal
        )

        LandscapeBottomTabIconRow(
          activeTab = PlayerSheetTab.NOW_PLAYING,
          onSelectTab = onSelectTab,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}

@Composable
private fun CurvedCircleActionButton(
  size: Dp,
  containerColor: Color,
  border: BorderStroke,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(containerColor)
      .border(border, CircleShape)
      .interactiveTap(focusShape = CircleShape, onClick = onClick),
    contentAlignment = Alignment.Center,
    content = content
  )
}

@Composable
private fun CurvedPlayPauseCircleButton(
  size: Dp,
  iconSize: Dp,
  isPlaying: Boolean,
  isBuffering: Boolean,
  trackId: String?,
  containerColor: Color,
  border: BorderStroke,
  onClick: () -> Unit
) {
  val isWaitingForBuffer = isBuffering && !isPlaying
  var showPlayButtonProgress by remember { mutableStateOf(false) }
  LaunchedEffect(isWaitingForBuffer, trackId) {
    if (isWaitingForBuffer) {
      showPlayButtonProgress = false
      delay(280L)
      showPlayButtonProgress = true
    } else {
      showPlayButtonProgress = false
    }
  }
  CurvedCircleActionButton(
    size = size,
    containerColor = containerColor,
    border = border,
    onClick = onClick,
    modifier = Modifier.testTag("fs_play_pause_button")
  ) {
    if (showPlayButtonProgress) {
      CircularProgressIndicator(
        color = Color.White,
        trackColor = Color.White.copy(alpha = 0.22f),
        strokeWidth = 2.dp,
        modifier = Modifier
          .matchParentSize()
          .padding(2.dp)
          .testTag("fs_play_buffering_line")
      )
    }
    Icon(
      imageVector = if (isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
      contentDescription = if (isPlaying) "Pause" else "Play",
      tint = Color.White,
      modifier = Modifier.size(iconSize)
    )
  }
}

@Composable
private fun CurvedArcScrubOverlay(
  arcPoints: List<Offset>,
  progress01: Float,
  isScrubbing: Boolean,
  hitTolerancePx: Float,
  accent: Color,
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
        color = Color.White.copy(alpha = if (isScrubbing) 0.30f else 0.22f),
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
          color = Color.White.copy(alpha = if (isScrubbing) 1f else 0.90f),
          style = Stroke(width = baseStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (isScrubbing) {
          drawCircle(
            color = accent.copy(alpha = 0.36f),
            radius = 11.dp.toPx(),
            center = endPt
          )
          drawCircle(
            color = Color.White,
            radius = 5.dp.toPx(),
            center = endPt
          )
        }
      }
    }
  }
}

@Composable
private fun CurvedLayoutInlineLyricsBlock(
  lyrics: List<LyricLine>,
  curSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  settings: AppSettings,
  maxVisibleLines: Int,
  fontSizeSp: Float,
  accentColor: Color,
  tealColor: Color,
  onSeekToMs: (Long) -> Unit,
  onOpenFullLyrics: () -> Unit,
  modifier: Modifier = Modifier
) {
  val ls = settings.lyrics
  val fontFamily: FontFamily = remember(ls.font, ls.activeCustomFontId, ls.customFonts) {
    resolveLyricsFontFamily(ls)
  }
  val openLyricsCd = stringResource(R.string.now_playing_lyrics_open_cd)
  val syncingLabel = stringResource(R.string.now_playing_lyrics_syncing)
  val emptyCueLabel = stringResource(R.string.now_playing_lyrics_cue)
  val lineHeightSp = fontSizeSp * 1.45f
  val rowEstHeightDp = (lineHeightSp * 1.48f).dp
  val blockMaxHeightDp = rowEstHeightDp * maxVisibleLines

  if (lyrics.isEmpty()) {
    Box(
      modifier = modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onOpenFullLyrics)
        .semantics { contentDescription = openLyricsCd }
        .testTag("fs_now_playing_lyrics_ribbon"),
      contentAlignment = Alignment.TopStart
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 6.dp)
      ) {
        if (lyricsMeta.isAutoSearching) {
          CircularProgressIndicator(
            strokeWidth = 1.6.dp,
            color = tealColor,
            modifier = Modifier.size(13.dp)
          )
        }
        Text(
          text = if (lyricsMeta.isAutoSearching) syncingLabel else emptyCueLabel,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = if (lyricsMeta.isAutoSearching) 0.72f else 0.44f),
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
    return
  }

  val activeIndex by remember(lyrics, curSecState) {
    derivedStateOf { findActiveLyricIndex(lyrics, curSecState.value) }
  }
  val listState = rememberLazyListState()
  LaunchedEffect(activeIndex, lyrics.size, maxVisibleLines) {
    val targetIdx = computeInlineLyricsWindowStart(
      totalLines = lyrics.size,
      activeIndex = activeIndex,
      visibleCount = maxVisibleLines
    )
    if (!listState.isScrollInProgress) {
      listState.animateScrollToItem(targetIdx)
    }
  }

  LazyColumn(
    state = listState,
    verticalArrangement = Arrangement.spacedBy(6.dp),
    contentPadding = PaddingValues(vertical = 2.dp),
    modifier = modifier
      .height(blockMaxHeightDp)
      .testTag("fs_now_playing_lyrics_ribbon")
  ) {
    itemsIndexed(
      items = lyrics,
      key = { idx, line -> "${idx}_${line.timeSec}" }
    ) { idx, line ->
      val isActive = idx == activeIndex
      val dist = abs(idx - activeIndex)
      val curSec = if (isActive) curSecState.value else 0f

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .clickable {
            if (isActive) {
              onOpenFullLyrics()
            } else {
              onSeekToMs((line.timeSec * 1000f).toLong().coerceAtLeast(0L))
            }
          }
          .padding(vertical = 2.dp)
      ) {
        if (isActive) {
          val activeBright = Color.White
          val brightEdge = lerp(Color.White, accentColor, 0.22f)
          val unsung = Color.White.copy(alpha = 0.50f)
          val annotated = remember(line, curSec, activeBright, brightEdge, unsung, fontSizeSp, ls.style) {
            buildNowPlayingKaraokeAnnotatedText(
              line = line,
              curSec = curSec,
              activeColor = activeBright,
              brightEdgeColor = brightEdge,
              unsungColor = unsung,
              baseFontSizeSp = fontSizeSp,
              glowEnabled = ls.style != LyricsAnimStyle.CLASSIC
            )
          }
          Text(
            text = annotated,
            style = TextStyle(
              fontFamily = fontFamily,
              fontSize = fontSizeSp.sp,
              lineHeight = lineHeightSp.sp,
              platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("fs_now_playing_karaoke_text")
          )
        } else {
          val inactiveAlpha = when {
            dist <= 1 -> 0.48f
            dist == 2 -> 0.38f
            else -> 0.28f
          }
          Text(
            text = line.text,
            style = TextStyle(
              fontFamily = fontFamily,
              fontSize = fontSizeSp.sp,
              lineHeight = lineHeightSp.sp,
              fontWeight = FontWeight.Medium,
              color = Color.White.copy(alpha = inactiveAlpha),
              platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun rememberSmoothPlaybackProgress(
  trackId: String?,
  durationMs: Long,
  positionMsProvider: () -> Long,
  isPlaying: Boolean
): Float {
  val currentPosProvider by rememberUpdatedState(positionMsProvider)
  var progress by remember(trackId) {
    val dur = durationMs.coerceAtLeast(1L)
    mutableFloatStateOf((currentPosProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f))
  }
  LaunchedEffect(trackId, durationMs, isPlaying) {
    val dur = durationMs.coerceAtLeast(1L)
    progress = (currentPosProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    if (!isPlaying || durationMs <= 0L) return@LaunchedEffect
    while (isActive) {
      withInfiniteAnimationFrameMillis {
        progress = (currentPosProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f)
      }
    }
  }
  return progress
}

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
