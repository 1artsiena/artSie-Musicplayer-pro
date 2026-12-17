package com.example.ui.screens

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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.LyricLine
import com.example.model.NowPlayingLayout
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.Track
import com.example.model.isRemoteAudio
import com.example.player.PlaybackUiState
import com.example.player.shouldShowPlayButtonBufferSpinner
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.SwipeableNowPlayingSingleLineLyrics
import com.example.ui.components.VinylTurntableStage
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.util.AudioFileTechInfo
import com.example.util.AudioTechInspector
import com.example.util.AudioTechSummaryCache
import com.example.viewmodel.ActiveLyricsSourceMeta
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun rememberAudioSpecSummary(
  track: Track?,
  bitPerfectStatus: BitPerfectStatus
): String {
  val context = LocalContext.current
  val cacheKey = track?.let { "${it.id}|${it.uriString}" }
  val cached = remember(cacheKey) { cacheKey?.let { AudioTechSummaryCache.get(it) } }

  val info by produceState<AudioFileTechInfo?>(
    initialValue = cached,
    key1 = cacheKey
  ) {
    if (track == null || cacheKey == null) {
      value = null
      return@produceState
    }
    AudioTechSummaryCache.get(cacheKey)?.let {
      value = it
      return@produceState
    }
    val inspected = runCatching { AudioTechInspector.inspect(context, track) }.getOrNull()
    if (inspected != null) {
      AudioTechSummaryCache.put(cacheKey, inspected)
    }
    value = inspected
  }

  return remember(info, track?.id, track?.fileName, bitPerfectStatus) {
    AudioTechSummaryCache.formatSpecLine(info, track, bitPerfectStatus)
  }
}

@Composable
internal fun rememberSmoothPlaybackProgress(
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

internal fun buildEditorialHeadlineAnnotated(
  text: String,
  primarySizeSp: Float = 30f,
  secondarySizeSp: Float = 20f
): AnnotatedString {
  val clean = text.trim()
  if (clean.isEmpty()) return AnnotatedString("")
  val firstSpace = clean.indexOf(' ')
  if (firstSpace <= 0) {
    return buildAnnotatedString {
      withStyle(SpanStyle(fontSize = primarySizeSp.sp, fontWeight = FontWeight.ExtraBold)) {
        append(clean)
      }
    }
  }
  val firstWord = clean.substring(0, firstSpace)
  val remainder = clean.substring(firstSpace)
  return buildAnnotatedString {
    withStyle(SpanStyle(fontSize = primarySizeSp.sp, fontWeight = FontWeight.ExtraBold)) {
      append(firstWord)
    }
    withStyle(SpanStyle(fontSize = secondarySizeSp.sp, fontWeight = FontWeight.SemiBold)) {
      append(remainder)
    }
  }
}

@Composable
internal fun DefaultNowPlayingPortraitStage(
  track: Track?,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long,
  deferUncachedRemoteArtwork: Boolean,
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  bitPerfectStatus: BitPerfectStatus,
  isFavorite: Boolean,
  compact: Boolean,
  sidePadDp: Dp,
  ambientPalette: ArtworkAmbientPalette,
  artworkRevealProgress: Float,
  centerLabelAlpha: Float,
  metadataRevealProgress: Float,
  controlsRevealProgress: Float,
  topBarRevealProgress: Float,
  reportSharedLabelBounds: Boolean,
  isStageVisible: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onSwipePrev: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSetVolume: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEditTrack: () -> Unit,
  onSearchCoverArt: () -> Unit = {},
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenLayoutPicker: () -> Unit,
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

  val activePrimaryTint = ambientPalette.onAmbientPrimary
  val activeSecondaryTint = ambientPalette.onAmbientSecondary
  val playingFromLabel = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" }
    ?: "Playing from Songs"

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageW = maxWidth
    val stageH = maxHeight
    val widthPx = with(density) { stageW.toPx() }
    val heroFraction = if (compact || stageH < 660.dp) 0.43f else 0.47f
    val heroHeightDp = stageH * heroFraction

    // 1. Full-bleed Edge-to-Edge Artwork Hero with Seamless Bottom Ambient Dissolve
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(heroHeightDp)
        .align(Alignment.TopCenter)
        .graphicsLayer {
          alpha = artworkRevealProgress
          scaleX = 0.96f + 0.04f * artworkRevealProgress
          scaleY = 0.96f + 0.04f * artworkRevealProgress
        }
        .onGloballyPositioned { coords ->
          if (reportSharedLabelBounds && isStageVisible) {
            sharedTransition?.updateVinylCenterLabelBounds(
              coords = coords,
              layout = NowPlayingLayout.DEFAULT,
              isLandscape = false
            )
          }
        }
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
              change.consume()
              scope.launch {
                swipeOffsetPx.snapTo((swipeOffsetPx.value + dragAmount).coerceIn(-widthPx * 0.35f, widthPx * 0.35f))
              }
            }
          )
        }
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            translationX = swipeOffsetPx.value * 0.24f
            alpha = centerLabelAlpha
          }
          .drawWithContent {
            drawContent()
            drawRect(
              brush = Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to Color.Black,
                  0.58f to Color.Black,
                  0.82f to Color.Black.copy(alpha = 0.44f),
                  1.0f to Color.Transparent
                )
              ),
              blendMode = BlendMode.DstIn
            )
          }
      ) {
        Crossfade(
          targetState = track?.id to track?.artworkPath,
          animationSpec = tween(durationMillis = 280),
          label = "defaultArtworkCrossfade",
          modifier = Modifier.fillMaxSize()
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

      // Subtle top scrim for handle & "Playing from..." readability on bright art
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp)
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)
            )
          )
      )

      // Top Center Handle Pill + "Playing from ..."
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(start = sidePadDp, end = sidePadDp, top = 4.dp)
          .graphicsLayer {
            alpha = topBarRevealProgress
            translationY = -(1f - topBarRevealProgress) * 14.dp.toPx()
          },
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClose)
            .semantics { contentDescription = "Minimize player" }
            .testTag("fs_collapse_button")
            .padding(horizontal = 20.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .size(width = 36.dp, height = 3.5.dp)
              .clip(CircleShape)
              .background(activePrimaryTint.copy(alpha = 0.56f))
          )
        }
        Text(
          text = playingFromLabel,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = activePrimaryTint.copy(alpha = 0.88f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    // 2. Lower Portrait Deck: Spec Line -> Title/Artist + Star/More -> Inline Lyrics -> Linear Scrubber -> Big Unboxed Controls -> Footer
    val contentPad = if (compact) 18.dp else 24.dp
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(top = (heroHeightDp - 4.dp).coerceAtLeast(180.dp), bottom = if (compact) 4.dp else 6.dp)
        .testTag("fs_player_controls_body"),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Centered Audio Spec Line
      Text(
        text = audioSpecLine,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = activeSecondaryTint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = contentPad)
          .graphicsLayer { alpha = metadataRevealProgress }
          .testTag("fs_audio_spec_line")
      )

      // Title / Artist + [Star] [...] Circular Buttons
      val circleSize = if (compact) 36.dp else 40.dp
      val circleBg = activePrimaryTint.copy(alpha = 0.14f)
      val circleBorder = BorderStroke(0.75.dp, activePrimaryTint.copy(alpha = 0.08f))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = contentPad)
          .graphicsLayer {
            alpha = metadataRevealProgress
            translationY = (1f - metadataRevealProgress) * 16.dp.toPx()
          },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = track?.title ?: "No track selected",
            fontFamily = PlusJakartaFontFamily,
            fontSize = if (compact) 18.sp else 20.5.sp,
            fontWeight = FontWeight.Bold,
            color = activePrimaryTint,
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
            color = activeSecondaryTint,
            maxLines = 1,
            modifier = Modifier.basicMarquee(
              iterations = Int.MAX_VALUE,
              repeatDelayMillis = 1200,
              initialDelayMillis = 900,
              velocity = 36.dp
            )
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          RechordCircleActionButton(
            size = circleSize,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onToggleOrientation,
            modifier = Modifier.testTag("fs_rotate_orientation_button")
          ) {
            Icon(
              imageVector = AppIcons.ScreenRotation,
              contentDescription = "Switch to landscape mode",
              tint = activePrimaryTint,
              modifier = Modifier.size(if (compact) 17.dp else 19.dp)
            )
          }

          RechordCircleActionButton(
            size = circleSize,
            containerColor = circleBg,
            border = circleBorder,
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("fs_favorite_button")
          ) {
            Icon(
              imageVector = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
              contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
              tint = activePrimaryTint,
              modifier = Modifier.size(if (compact) 18.dp else 20.dp)
            )
          }

          FullScreenMoreMenuButton(
            track = track,
            compact = compact,
            showMoreMenu = showMoreMenu,
            onShowMoreMenuChange = onShowMoreMenuChange,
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
            currentLayout = NowPlayingLayout.DEFAULT,
            onSwitchNowPlayingLayout = onOpenLayoutPicker,
            buttonSizeDp = circleSize,
            containerColor = circleBg,
            border = circleBorder,
            iconTint = activePrimaryTint
          )
        }
      }

      // Inline 1-line Lyrics + Horizontal Scrubber + Remaining Time
      val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
      val activePosMs = if (isScrubbing) {
        (scrubProgress * durationMs).toLong()
      } else {
        (liveProgress * durationMs).toLong()
      }
      val remainingMs = (durationMs - activePosMs).coerceAtLeast(0L)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = contentPad)
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 18.dp.toPx()
          },
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        SwipeableNowPlayingSingleLineLyrics(
          lyrics = lyrics,
          lyricsClockSecState = lyricsClockSecState,
          lyricsMeta = lyricsMeta,
          fontFamily = PlusJakartaFontFamily,
          primaryColor = activePrimaryTint.copy(alpha = 0.92f),
          secondaryColor = activeSecondaryTint,
          compact = compact,
          maxAvailableHeightDp = if (compact) 36f else 52f,
          isStageVisible = isStageVisible,
          onClick = { onSelectTab(PlayerSheetTab.LYRICS) }
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(durationMs) {
              detectTapGestures { offset ->
                if (latestDurationMs <= 0L) return@detectTapGestures
                val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                latestOnSeekTo((frac * latestDurationMs).toLong())
              }
            }
            .pointerInput(durationMs) {
              detectHorizontalDragGestures(
                onDragStart = { offset ->
                  isScrubbing = true
                  scrubProgress = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                },
                onDragEnd = {
                  val targetMs = (scrubProgress * latestDurationMs).toLong()
                  isScrubbing = false
                  if (latestDurationMs > 0L) latestOnSeekTo(targetMs)
                },
                onDragCancel = { isScrubbing = false },
                onHorizontalDrag = { change, _ ->
                  change.consume()
                  scrubProgress = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                }
              )
            }
            .testTag("fs_default_scrub_bar"),
          contentAlignment = Alignment.Center
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = if (isScrubbing) 4.5.dp.toPx() else 3.dp.toPx()
            val top = (size.height - trackH) / 2f
            val r = trackH / 2f
            drawRoundRect(
              color = activePrimaryTint.copy(alpha = 0.18f),
              topLeft = Offset(0f, top),
              size = Size(size.width, trackH),
              cornerRadius = CornerRadius(r, r)
            )
            val fillW = (size.width * displayedProgress).coerceIn(0f, size.width)
            if (fillW > 0.5f) {
              drawRoundRect(
                color = activePrimaryTint.copy(alpha = if (isScrubbing) 1f else 0.90f),
                topLeft = Offset(0f, top),
                size = Size(fillW, trackH),
                cornerRadius = CornerRadius(r, r)
              )
            }
            if (isScrubbing) {
              drawCircle(
                color = activePrimaryTint,
                radius = 6.dp.toPx(),
                center = Offset(fillW, size.height / 2f)
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = formatPortraitTime(activePosMs),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = activeSecondaryTint
          )
          Text(
            text = if (durationMs > 0L) "-${formatPortraitTime(remainingMs)}" else "0:00",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = activeSecondaryTint
          )
        }
      }

      // Large Unboxed Transport Controls: <<  Play/Pause  >>
      val isWaitingForBuffer = shouldShowPlayButtonBufferSpinner(
        isBuffering = playbackState.isBuffering,
        isPlaying = playbackState.isPlaying,
        hasAudioStarted = playbackState.hasAudioStarted,
        currentPositionMs = playbackState.currentPositionMs,
        isLocalOfflineTrack = track != null && !track.isRemoteAudio,
        isAudioSounding = playbackState.isAudioSounding
      )
      var showPlayButtonProgress by remember { mutableStateOf(false) }
      LaunchedEffect(isWaitingForBuffer, track?.id) {
        if (isWaitingForBuffer) {
          showPlayButtonProgress = false
          delay(280L)
          showPlayButtonProgress = true
        } else {
          showPlayButtonProgress = false
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = contentPad)
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 20.dp.toPx()
          },
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(if (compact) 48.dp else 56.dp)
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = onPrev)
            .testTag("fs_prev_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.FastRewind,
            contentDescription = "Previous",
            tint = activeSecondaryTint.copy(alpha = 0.85f),
            modifier = Modifier.size(if (compact) 34.dp else 40.dp)
          )
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(if (compact) 54.dp else 64.dp)
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = onTogglePlayPause)
            .testTag("fs_play_pause_button"),
          contentAlignment = Alignment.Center
        ) {
          if (isWaitingForBuffer && showPlayButtonProgress) {
            CircularProgressIndicator(
              color = activePrimaryTint,
              trackColor = activePrimaryTint.copy(alpha = 0.22f),
              strokeWidth = 2.dp,
              modifier = Modifier
                .size(if (compact) 44.dp else 52.dp)
                .testTag("fs_play_buffering_line")
            )
          }
          Icon(
            imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
            tint = activePrimaryTint,
            modifier = Modifier.size(if (compact) 42.dp else 50.dp)
          )
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(if (compact) 48.dp else 56.dp)
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = onNext)
            .testTag("fs_next_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.FastForward,
            contentDescription = "Next",
            tint = activePrimaryTint,
            modifier = Modifier.size(if (compact) 34.dp else 40.dp)
          )
        }
      }

      // Bottom Volume Slider + Clean 3-Icon Bar + Output Label
      RechordPlayerFooter(
        audioSpecLine = null,
        audioOutputLabel = audioOutputLabel,
        volume = playbackState.volume,
        isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
        compact = compact,
        sidePadDp = (contentPad - 4.dp).coerceAtLeast(8.dp),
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
internal fun VinylPortraitRechordStage(
  track: Track?,
  prevTrack: Track?,
  nextTrack: Track?,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long,
  deferUncachedRemoteArtwork: Boolean,
  bassEnergyProvider: () -> Float,
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  bitPerfectStatus: BitPerfectStatus,
  isFavorite: Boolean,
  compact: Boolean,
  statusBarTopDp: Dp,
  sidePadDp: Dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  vinylRevealProgress: Float,
  centerLabelAlpha: Float,
  metadataRevealProgress: Float,
  controlsRevealProgress: Float,
  topBarRevealProgress: Float,
  reportSharedLabelBounds: Boolean,
  isStageVisible: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onSwipePrev: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSetVolume: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEditTrack: () -> Unit,
  onSearchCoverArt: () -> Unit = {},
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenLayoutPicker: () -> Unit,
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
  val audioOutputLabel = rememberAudioOutputDeviceLabel(bitPerfectStatus)
  val audioSpecLine = rememberAudioSpecSummary(track = track, bitPerfectStatus = bitPerfectStatus)
  val playingFromLabel = track?.album?.takeIf { it.isNotBlank() }?.let { "Playing from $it" }
    ?: "Playing from Songs"

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageH = maxHeight
    val actionBtnSize = if (compact || stageH < 680.dp) 36.dp else 42.dp
    val actionGap = if (compact || stageH < 680.dp) 5.5.dp else 7.5.dp

    // 1. Top Full-Bleed Black Vinyl Platter + Silver S-Curved Tonearm
    VinylTurntableStage(
      track = track,
      prevTrack = prevTrack,
      nextTrack = nextTrack,
      durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L,
      positionMsProvider = positionMsProvider,
      hasAudioStarted = playbackState.hasAudioStarted,
      canLoadArtwork = true,
      artworkCacheOnly = deferUncachedRemoteArtwork,
      isPlaying = playbackState.isPlaying,
      bassEnergyProvider = bassEnergyProvider,
      isCompactHeight = compact,
      fullBleedPortrait = true,
      statusBarTopDp = statusBarTopDp,
      settings = settings,
      ambientPalette = ambientPalette,
      platterRevealProgress = vinylRevealProgress,
      centerLabelAlpha = centerLabelAlpha,
      reportSharedLabelBounds = reportSharedLabelBounds,
      isStageVisible = isStageVisible,
      onSeekToMs = onSeekTo,
      onSwipeNext = onNext,
      onSwipePrev = onSwipePrev,
      modifier = Modifier.fillMaxSize()
    )

    // 2. Top Center Collapse Handle Pill Only
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 4.dp)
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
          .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .size(width = 36.dp, height = 3.5.dp)
            .clip(CircleShape)
            .background(ambientPalette.onAmbientPrimary.copy(alpha = 0.42f))
        )
      }
    }

    // 3. Lower Content Zone: Bottom-Left Metadata + Right-Edge 6 Ambient Circles + Spec + Volume + 3-Icon Nav
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(bottom = if (compact) 4.dp else 6.dp),
      verticalArrangement = Arrangement.Bottom
    ) {
      val lyricsFontFamily = remember(settings.lyrics.font, settings.lyrics.activeCustomFontId, settings.lyrics.customFonts) {
        resolveLyricsFontFamily(settings.lyrics)
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = sidePadDp)
          .testTag("fs_player_controls_body")
      ) {
        // Bottom-left Swipeable Single-Line Lyrics + Title / Artist / Playing from
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(end = actionBtnSize + 14.dp, bottom = 6.dp)
            .graphicsLayer {
              alpha = metadataRevealProgress
              translationY = (1f - metadataRevealProgress) * 18.dp.toPx()
            },
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          SwipeableNowPlayingSingleLineLyrics(
            lyrics = lyrics,
            lyricsClockSecState = lyricsClockSecState,
            lyricsMeta = lyricsMeta,
            fontFamily = lyricsFontFamily,
            primaryColor = ambientPalette.onAmbientPrimary.copy(alpha = 0.94f),
            secondaryColor = ambientPalette.onAmbientSecondary,
            compact = compact,
            maxAvailableHeightDp = if (compact || stageH < 680.dp) 44f else 66f,
            isStageVisible = isStageVisible,
            onClick = { onSelectTab(PlayerSheetTab.LYRICS) },
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = if (compact) 4.dp else 8.dp)
          )
          Text(
            text = track?.title ?: "No track selected",
            fontFamily = PlusJakartaFontFamily,
            fontSize = if (compact) 18.sp else 20.5.sp,
            fontWeight = FontWeight.Bold,
            color = ambientPalette.onAmbientPrimary,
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
            color = ambientPalette.onAmbientSecondary,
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
            fontSize = if (compact) 10.5.sp else 11.5.sp,
            fontWeight = FontWeight.Normal,
            color = ambientPalette.onAmbientSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        // Right-edge 6 vertical ambient-tinted circular action buttons
        RechordRightActionColumn(
          track = track,
          playbackState = playbackState,
          isFavorite = isFavorite,
          compact = compact,
          buttonSize = actionBtnSize,
          gap = actionGap,
          currentLayout = NowPlayingLayout.VINYL_TURNTABLE,
          ambientPalette = ambientPalette,
          showMoreMenu = showMoreMenu,
          onShowMoreMenuChange = onShowMoreMenuChange,
          onOpenLayoutPicker = onOpenLayoutPicker,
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
internal fun RechordRightActionColumn(
  track: Track?,
  playbackState: PlaybackUiState,
  isFavorite: Boolean,
  compact: Boolean,
  buttonSize: Dp,
  gap: Dp,
  currentLayout: NowPlayingLayout,
  ambientPalette: ArtworkAmbientPalette,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onOpenLayoutPicker: () -> Unit,
  onToggleOrientation: () -> Unit = {},
  onToggleFavorite: () -> Unit,
  onPrev: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onEditTrack: () -> Unit,
  onSearchCoverArt: () -> Unit = {},
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  lyricsOffsetMs: Long,
  onOpenAlbum: () -> Unit,
  onOpenArtist: () -> Unit,
  onOpenSongInfo: () -> Unit,
  onOpenLyricsOffset: () -> Unit,
  onCopyLog: () -> Unit,
  onRequestRemoveFromLibrary: () -> Unit,
  onRequestDeleteFromDevice: () -> Unit,
  modifier: Modifier = Modifier
) {
  val iconSize = (buttonSize * 0.48f).coerceIn(17.dp, 21.dp)
  val primaryTint = ambientPalette.onAmbientPrimary
  val circleBg = primaryTint.copy(alpha = 0.14f)
  val circleBorder = BorderStroke(0.75.dp, primaryTint.copy(alpha = 0.08f))

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(gap),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 1. Portrait / Landscape Rotate
    RechordCircleActionButton(
      size = buttonSize,
      containerColor = circleBg,
      border = circleBorder,
      onClick = onToggleOrientation,
      modifier = Modifier.testTag("fs_rotate_orientation_button")
    ) {
      Icon(
        imageVector = AppIcons.ScreenRotation,
        contentDescription = "Switch to landscape mode",
        tint = primaryTint,
        modifier = Modifier.size(iconSize)
      )
    }

    // 2. More Options (...)
    FullScreenMoreMenuButton(
      track = track,
      compact = compact,
      showMoreMenu = showMoreMenu,
      onShowMoreMenuChange = onShowMoreMenuChange,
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
      currentLayout = currentLayout,
      onSwitchNowPlayingLayout = onOpenLayoutPicker,
      buttonSizeDp = buttonSize,
      containerColor = circleBg,
      border = circleBorder,
      iconTint = primaryTint
    )

    // 3. Favorite Heart
    RechordCircleActionButton(
      size = buttonSize,
      containerColor = circleBg,
      border = circleBorder,
      onClick = onToggleFavorite,
      modifier = Modifier.testTag("fs_favorite_button")
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
        tint = if (isFavorite) FavoritePink else primaryTint,
        modifier = Modifier.size(iconSize)
      )
    }

    // 4. Previous (<<)
    RechordCircleActionButton(
      size = buttonSize,
      containerColor = circleBg,
      border = circleBorder,
      onClick = onPrev,
      modifier = Modifier.testTag("fs_prev_button")
    ) {
      Icon(
        imageVector = AppIcons.FastRewind,
        contentDescription = "Previous",
        tint = primaryTint.copy(alpha = 0.72f),
        modifier = Modifier.size(iconSize)
      )
    }

    // 5. Play / Pause
    RechordPlayPauseCircleButton(
      size = buttonSize,
      iconSize = (iconSize * 1.12f).coerceAtMost(24.dp),
      isPlaying = playbackState.isPlaying,
      isBuffering = playbackState.isBuffering,
      hasAudioStarted = playbackState.hasAudioStarted,
      currentPositionMs = playbackState.currentPositionMs,
      isLocalOfflineTrack = track != null && !track.isRemoteAudio,
      isAudioSounding = playbackState.isAudioSounding,
      trackId = track?.id,
      containerColor = circleBg,
      border = circleBorder,
      iconTint = primaryTint,
      onClick = onTogglePlayPause
    )

    // 6. Next (>>)
    RechordCircleActionButton(
      size = buttonSize,
      containerColor = circleBg,
      border = circleBorder,
      onClick = onNext,
      modifier = Modifier.testTag("fs_next_button")
    ) {
      Icon(
        imageVector = AppIcons.FastForward,
        contentDescription = "Next",
        tint = primaryTint,
        modifier = Modifier.size(iconSize)
      )
    }
  }
}

@Composable
internal fun RechordPlayerFooter(
  audioSpecLine: String?,
  audioOutputLabel: String,
  volume: Float,
  isVolumeLocked: Boolean,
  compact: Boolean,
  sidePadDp: Dp,
  ambientPalette: ArtworkAmbientPalette,
  controlsRevealProgress: Float,
  activeTab: PlayerSheetTab,
  onVolumeChange: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  onSelectTab: (PlayerSheetTab) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        alpha = controlsRevealProgress
        translationY = (1f - controlsRevealProgress) * 22.dp.toPx()
      },
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    if (!audioSpecLine.isNullOrBlank()) {
      Text(
        text = audioSpecLine,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        color = ambientPalette.onAmbientSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = sidePadDp + 6.dp, vertical = 2.dp)
          .testTag("fs_audio_spec_line")
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = sidePadDp)
    ) {
      InlineVolumeSliderRow(
        volume = volume,
        isVolumeLocked = isVolumeLocked,
        onVolumeChange = onVolumeChange,
        onLockedVolumeAttempt = onLockedVolumeAttempt,
        compact = compact,
        accent = ambientPalette.primary,
        teal = ambientPalette.secondary,
        primaryTint = ambientPalette.onAmbientPrimary,
        secondaryTint = ambientPalette.onAmbientSecondary
      )
    }

    Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

    LandscapeBottomTabIconRow(
      activeTab = activeTab,
      onSelectTab = onSelectTab,
      activeTint = ambientPalette.onAmbientPrimary,
      inactiveTint = ambientPalette.onAmbientSecondary.copy(alpha = 0.78f),
      showIndicator = false,
      modifier = Modifier.fillMaxWidth()
    )

    Text(
      text = audioOutputLabel,
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      color = ambientPalette.onAmbientSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .padding(top = 1.dp, bottom = 2.dp)
        .testTag("fs_audio_output_label")
    )
  }
}

@Composable
internal fun RechordCircleActionButton(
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
internal fun RechordPlayPauseCircleButton(
  size: Dp,
  iconSize: Dp,
  isPlaying: Boolean,
  isBuffering: Boolean,
  hasAudioStarted: Boolean = false,
  currentPositionMs: Long = 0L,
  isLocalOfflineTrack: Boolean = false,
  isAudioSounding: Boolean = false,
  trackId: String?,
  containerColor: Color,
  border: BorderStroke,
  iconTint: Color = Color.White,
  onClick: () -> Unit
) {
  val isWaitingForBuffer = shouldShowPlayButtonBufferSpinner(
    isBuffering = isBuffering,
    isPlaying = isPlaying,
    hasAudioStarted = hasAudioStarted,
    currentPositionMs = currentPositionMs,
    isLocalOfflineTrack = isLocalOfflineTrack,
    isAudioSounding = isAudioSounding
  )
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
  RechordCircleActionButton(
    size = size,
    containerColor = containerColor,
    border = border,
    onClick = onClick,
    modifier = Modifier.testTag("fs_play_pause_button")
  ) {
    if (isWaitingForBuffer && showPlayButtonProgress) {
      CircularProgressIndicator(
        color = iconTint,
        trackColor = iconTint.copy(alpha = 0.22f),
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
      tint = iconTint,
      modifier = Modifier.size(iconSize)
    )
  }
}

private fun formatPortraitTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
