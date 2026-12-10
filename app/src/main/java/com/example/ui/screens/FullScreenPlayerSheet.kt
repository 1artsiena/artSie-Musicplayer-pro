package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.icons.AppIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.viewmodel.ActiveLyricsSourceMeta
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.R
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.CoverAnimStyle
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.LyricsAnimStyle
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.RepeatMode
import com.example.model.ThemeConfig
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.player.SpectrumFrame
import com.example.ui.components.AudioVisualizerCanvas
import com.example.ui.components.BackgroundVideoPlayer
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalAsyncImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.computePagerTabSelectionWeight
import com.example.ui.components.drawPagerSlidingPill
import com.example.ui.components.formatMillis
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.DarkPlayerBottom
import com.example.ui.theme.DarkPlayerMid
import com.example.ui.theme.DarkPlayerTop
import com.example.ui.theme.DefaultTeal
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.rememberNowPlayingAmbientPalette
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FullScreenPlayerSheet(
  track: Track?,
  allTracks: List<Track>,
  upNextTracks: List<Track>,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long = { playbackState.currentPositionMs },
  spectrum: SpectrumFrame = SpectrumFrame(),
  spectrumProvider: () -> SpectrumFrame = { spectrum },
  lyrics: List<LyricLine>,
  isFavorite: Boolean,
  favoriteCount: Int,
  activeTab: PlayerSheetTab,
  isSplitPane: Boolean = false,
  isLandscape: Boolean = false,
  isBackdropVideoVisible: Boolean = true,
  sleepTimerRemainingSec: Long?,
  sleepTimerEndOfTrack: Boolean,
  themeConfig: ThemeConfig,
  settings: AppSettings,
  onClose: () -> Unit,
  onSelectTab: (PlayerSheetTab) -> Unit,
  onOpenSleepTimer: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onSeekBy: (Long) -> Unit,
  onSeekTo: (Long) -> Unit,
  onSetVolume: (Float) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEditTrack: () -> Unit,
  onEditLyrics: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSettings: () -> Unit,
  onShuffleAll: () -> Unit,
  onShuffleFavorites: () -> Unit,
  onReshuffleUpNext: () -> Unit,
  onAddRandomToQueue: () -> Unit,
  onSaveQueueAsPlaylist: () -> Unit,
  onClearUpNext: () -> Unit,
  onSkipToQueueTrack: (Track) -> Unit,
  onPlayTrackNextInQueue: (Track) -> Unit,
  onReorderUpNextQueue: (List<Track>) -> Unit,
  onRemoveFromQueue: (Track) -> Unit,
  onPickAudioFiles: () -> Unit,
  onSwitchPlaybackSource: (PlaybackSource) -> Unit = {},
  bitPerfectStatus: BitPerfectStatus = BitPerfectStatus(),
  onOpenAudioSettings: () -> Unit = onOpenSettings,
  onLockedVolumeAttempt: () -> Unit = {},
  voiceState: VoiceUiState = VoiceUiState(),
  onMicTap: () -> Unit = {},
  lyricsMeta: ActiveLyricsSourceMeta = ActiveLyricsSourceMeta(),
  onOpenLyricsProvider: () -> Unit = {},
  sheetExpandProgress: Float = 1f,
  sharedTransitionActive: Boolean = false,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val expandP = if (isSplitPane) 1f else sheetExpandProgress.coerceIn(0f, 1f)
  fun easeOutCubic(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
  }
  val backdropRevealAlpha = if (isSplitPane) 1f else easeOutCubic((expandP / 0.72f).coerceIn(0f, 1f))
  val vinylRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.08f) / 0.68f).coerceIn(0f, 1f))
  val topBarRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.16f) / 0.62f).coerceIn(0f, 1f))
  val controlsRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.18f) / 0.66f).coerceIn(0f, 1f))

  var showMoreMenu by remember { mutableStateOf(false) }
  var landscapePlayerControlsHidden by remember { mutableStateOf(true) }
  var canvasOriginInRoot by remember { mutableStateOf(Offset.Zero) }
  var discCenterInRoot by remember { mutableStateOf<Offset?>(null) }
  var discRadiusPx by remember { mutableFloatStateOf(0f) }
  var kineticSpotCenterInRoot by remember { mutableStateOf<Offset?>(null) }
  var kineticLyricsSizePx by remember { mutableStateOf(IntSize.Zero) }
  var veilOriginInRoot by remember { mutableStateOf(Offset.Zero) }

  val tabs = PlayerSheetTab.entries
  val tabCount = tabs.size
  val loopMultiplier = 10_000
  val virtualPageCount = tabCount * loopMultiplier
  val centerBase = tabCount * (loopMultiplier / 2)

  val playerPagerState = rememberPagerState(
    initialPage = centerBase + tabs.indexOf(activeTab).coerceAtLeast(0),
    pageCount = { virtualPageCount }
  )

  fun shortestTargetPage(targetTab: PlayerSheetTab): Int {
    val current = playerPagerState.currentPage
    val currMod = ((current % tabCount) + tabCount) % tabCount
    val targetMod = tabs.indexOf(targetTab).coerceAtLeast(0)
    var delta = targetMod - currMod
    if (delta > tabCount / 2) delta -= tabCount
    if (delta < -tabCount / 2) delta += tabCount
    return (current + delta).coerceIn(0, virtualPageCount - 1)
  }

  LaunchedEffect(activeTab) {
    val targetMod = tabs.indexOf(activeTab).coerceAtLeast(0)
    val currTargetMod = ((playerPagerState.targetPage % tabCount) + tabCount) % tabCount
    if (currTargetMod != targetMod) {
      playerPagerState.animateScrollToPage(shortestTargetPage(activeTab))
    }
  }

  LaunchedEffect(playerPagerState.targetPage) {
    val targetMod = ((playerPagerState.targetPage % tabCount) + tabCount) % tabCount
    val targetTab = tabs[targetMod]
    if (targetTab != activeTab) {
      onSelectTab(targetTab)
    }
  }

  // Respect background image (with bundled default wallpaper fallback) / video BGV settings
  val isRemoteCoverArt = track?.artworkPath?.let {
    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
  } == true
  val canLoadTrackArtwork = playbackState.hasAudioStarted ||
    playbackState.isPlaying ||
    playbackState.currentPositionMs > 0L ||
    (!playbackState.isBuffering && !isRemoteCoverArt)
  val effectiveArtworkPath = if (canLoadTrackArtwork) track?.artworkPath else null

  val backdropSuppressed = (isSplitPane || isLandscape) && !themeConfig.showBgInLandscape
  val bgImageModel by produceState<Any?>(
    initialValue = if (backdropSuppressed) null else R.drawable.default_bg_wallpaper,
    themeConfig.customBgPath,
    themeConfig.customBgVideoPath,
    themeConfig.useCoverBg,
    backdropSuppressed,
    effectiveArtworkPath
  ) {
    value = if (backdropSuppressed) {
      null
    } else {
      withContext(Dispatchers.IO) {
        val artPath = effectiveArtworkPath
        when {
          themeConfig.useCoverBg && !artPath.isNullOrBlank() ->
            if (artPath.startsWith("http://", ignoreCase = true) || artPath.startsWith("https://", ignoreCase = true)) {
              artPath
            } else {
              File(artPath).takeIf { it.exists() } ?: R.drawable.default_bg_wallpaper
            }
          themeConfig.customBgVideoPath.isNotBlank() && File(themeConfig.customBgVideoPath).exists() -> null
          themeConfig.customBgPath.isNotBlank() ->
            File(themeConfig.customBgPath).takeIf { it.exists() } ?: R.drawable.default_bg_wallpaper
          else -> R.drawable.default_bg_wallpaper
        }
      }
    }
  }
  val bgVideoFile by produceState<File?>(
    initialValue = null,
    themeConfig.customBgVideoPath,
    themeConfig.useCoverBg,
    backdropSuppressed,
    effectiveArtworkPath
  ) {
    value = if (backdropSuppressed || (themeConfig.useCoverBg && !effectiveArtworkPath.isNullOrBlank())) {
      null
    } else {
      withContext(Dispatchers.IO) {
        if (themeConfig.customBgVideoPath.isNotBlank()) {
          File(themeConfig.customBgVideoPath).takeIf { it.exists() }
        } else {
          null
        }
      }
    }
  }
  val hasAnyBackdrop = bgImageModel != null || bgVideoFile != null

  val lyricsClockSecState = rememberSmoothPlaybackSecState(
    positionMsProvider = positionMsProvider,
    isPlaying = playbackState.isPlaying && activeTab == PlayerSheetTab.LYRICS,
    playbackSpeed = playbackState.playbackSpeed
  )
  val isKineticSpotlightActive = activeTab == PlayerSheetTab.LYRICS &&
    settings.lyrics.style == LyricsAnimStyle.KINETIC_SPOTLIGHT &&
    lyrics.isNotEmpty()
  val kineticBeats = remember(isKineticSpotlightActive, lyrics) {
    if (isKineticSpotlightActive) {
      buildKineticSongBeats(lyrics)
    } else {
      emptyList()
    }
  }
  LaunchedEffect(isKineticSpotlightActive, track?.id) {
    if (!isKineticSpotlightActive) {
      kineticSpotCenterInRoot = null
      kineticLyricsSizePx = IntSize.Zero
    }
  }

  val visualizerAlpha by animateFloatAsState(
    targetValue = when {
      isKineticSpotlightActive -> 0.18f
      activeTab == PlayerSheetTab.NOW_PLAYING -> 1f
      else -> 0.34f
    },
    animationSpec = tween(260),
    label = "visualizerAlpha"
  )

  val ambientPalette = rememberNowPlayingAmbientPalette(
    artworkPath = effectiveArtworkPath ?: track?.artworkPath,
    fallbackPrimary = palette.accent,
    fallbackSecondary = palette.teal,
    enabled = !isSplitPane || track != null
  )
  val hasCustomMediaBackdrop = !backdropSuppressed && (
    (themeConfig.useCoverBg && !effectiveArtworkPath.isNullOrBlank()) ||
      themeConfig.customBgPath.isNotBlank() ||
      themeConfig.customBgVideoPath.isNotBlank()
    )

  val containerModifier = modifier.fillMaxSize()

  Box(modifier = containerModifier) {
    // Dynamic Blurred Ambient Album-Art Gradient Backdrop behind the entire Now Playing screen
    if (!isSplitPane) {
      DynamicAmbientBackdropLayer(
        ambientPalette = ambientPalette,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = backdropRevealAlpha }
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.10f to ambientPalette.deepBase.copy(alpha = 0.88f),
                1.0f to lerp(ambientPalette.deepBase, DarkPlayerBottom, 0.45f).copy(alpha = 0.94f)
              )
            )
          )
      ) {
        DynamicAmbientBackdropLayer(
          ambientPalette = ambientPalette,
          intensityAlpha = 0.58f,
          drawOpaqueBase = false,
          modifier = Modifier.fillMaxSize()
        )
      }
    }

    if (hasCustomMediaBackdrop && !isSplitPane) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = backdropRevealAlpha }
      ) {
        if (bgImageModel != null && bgImageModel != R.drawable.default_bg_wallpaper) {
          LocalAsyncImage(
            model = bgImageModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            targetSizePx = 1080,
            allowRgb565 = false,
            crossfade = true,
            fallbackResId = R.drawable.default_bg_wallpaper,
            modifier = Modifier
              .fillMaxSize()
              .then(
                if (themeConfig.bgBlurDp > 0.5f) {
                  Modifier.blur(themeConfig.bgBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                } else {
                  Modifier
                }
              )
          )
        } else {
          val activeVideoFile = bgVideoFile
          if (activeVideoFile != null && isBackdropVideoVisible) {
            BackgroundVideoPlayer(
              videoFile = activeVideoFile,
              isPlayingAllowed = true,
              blurDp = themeConfig.bgBlurDp,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
        // Softly tint custom wallpaper/cover with the extracted album-art ambient glow
        DynamicAmbientBackdropLayer(
          ambientPalette = ambientPalette,
          intensityAlpha = 0.48f,
          drawOpaqueBase = false,
          modifier = Modifier.fillMaxSize()
        )
      }
    }

    if (!isSplitPane) {
      if (isKineticSpotlightActive) {
        KineticSpotlightBackdropVeil(
          beats = kineticBeats,
          curSecState = lyricsClockSecState,
          clearAreaScale = settings.lyrics.kineticSpotlightClearScale,
          targetCenterInRoot = kineticSpotCenterInRoot,
          veilOriginInRoot = veilOriginInRoot,
          lyricsSizePx = kineticLyricsSizePx,
          glowColor = Color(settings.lyrics.kineticGlowColorHex),
          glowIntensity = settings.lyrics.kineticGlowIntensity,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = backdropRevealAlpha }
            .onGloballyPositioned { coords ->
              if (coords.isAttached) {
                val origin = coords.positionInRoot()
                if (abs(origin.x - veilOriginInRoot.x) > 0.5f || abs(origin.y - veilOriginInRoot.y) > 0.5f) {
                  veilOriginInRoot = origin
                }
              }
            }
        )
      } else if (hasCustomMediaBackdrop && themeConfig.bgDimAlpha > 0.01f) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = backdropRevealAlpha }
            .background(Color.Black.copy(alpha = themeConfig.bgDimAlpha.coerceIn(0f, 0.88f)))
        )
      }
    } else if (isKineticSpotlightActive) {
      KineticSpotlightBackdropVeil(
        beats = kineticBeats,
        curSecState = lyricsClockSecState,
        clearAreaScale = settings.lyrics.kineticSpotlightClearScale,
        targetCenterInRoot = kineticSpotCenterInRoot,
        veilOriginInRoot = veilOriginInRoot,
        lyricsSizePx = kineticLyricsSizePx,
        glowColor = Color(settings.lyrics.kineticGlowColorHex),
        glowIntensity = settings.lyrics.kineticGlowIntensity,
        modifier = Modifier
          .fillMaxSize()
          .onGloballyPositioned { coords ->
            if (coords.isAttached) {
              val origin = coords.positionInRoot()
              if (abs(origin.x - veilOriginInRoot.x) > 0.5f || abs(origin.y - veilOriginInRoot.y) > 0.5f) {
                veilOriginInRoot = origin
              }
            }
          }
      )
    }

    // Real-time Audio Visualizer Backdrop
    AudioVisualizerCanvas(
      settings = settings.visualizer,
      isPlaying = playbackState.isPlaying,
      isLyricsMode = activeTab != PlayerSheetTab.NOW_PLAYING,
      discCenterOffset = discCenterInRoot?.let { it - canvasOriginInRoot },
      discRadiusPx = discRadiusPx,
      spectrumProvider = spectrumProvider,
      modifier = Modifier
        .fillMaxSize()
        .alpha(visualizerAlpha * backdropRevealAlpha)
        .onGloballyPositioned { coords ->
          val origin = coords.positionInRoot()
          if (abs(origin.x - canvasOriginInRoot.x) > 0.5f || abs(origin.y - canvasOriginInRoot.y) > 0.5f) {
            canvasOriginInRoot = origin
          }
        }
    )

    val cutoutSides = if (isSplitPane) WindowInsetsSides.End else WindowInsetsSides.Horizontal
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
    ) {
      val landscapeMode = isLandscape || maxWidth > maxHeight
      val isCompactHeight = maxHeight < 560.dp || isSplitPane && maxHeight < 640.dp

      LaunchedEffect(landscapeMode) {
        landscapePlayerControlsHidden = landscapeMode
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(
            start = if (isCompactHeight) 14.dp else 18.dp,
            end = if (isCompactHeight) 14.dp else 18.dp,
            top = if (landscapeMode) 0.dp else if (isCompactHeight) 4.dp else 8.dp,
            bottom = if (isCompactHeight) 4.dp else 8.dp
          ),
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = topBarRevealProgress
              translationY = -(1f - topBarRevealProgress) * 24.dp.toPx()
            }
        ) {
          FullScreenTopBar(
            track = track,
            activeTab = activeTab,
            isSplitPane = isSplitPane,
            isLandscape = landscapeMode,
            compact = isCompactHeight,
            activeSource = playbackState.activeSource,
            hasMidiAttachment = playbackState.hasMidiAttachment,
            attachedMidiName = playbackState.attachedMidiName,
            bitPerfectStatus = bitPerfectStatus,
            voiceState = voiceState,
            onMicTap = onMicTap,
            onSwitchSource = onSwitchPlaybackSource,
            showMoreMenu = showMoreMenu,
            onShowMoreMenuChange = { showMoreMenu = it },
            onClose = onClose,
            onOpenSleepTimer = onOpenSleepTimer,
            onEditTrack = onEditTrack,
            onEditLyrics = onEditLyrics,
            onOpenLyricsProvider = onOpenLyricsProvider,
            onImportLrc = onImportLrc,
            onAddToPlaylist = onAddToPlaylist,
            onOpenSettings = onOpenSettings,
            onOpenAudioSettings = onOpenAudioSettings
          )
        }

        // Infinite-swiping Stage Pager: Now playing <-> Lyrics <-> Shuffle
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(
              top = if (landscapeMode) 0.dp else if (isCompactHeight) 2.dp else 6.dp,
              bottom = if (isCompactHeight) 2.dp else 6.dp
            )
        ) {
          HorizontalPager(
            state = playerPagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
          ) { virtualPage ->
            val pageTab = tabs[((virtualPage % tabCount) + tabCount) % tabCount]

            Box(
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  val pageOffset = (playerPagerState.currentPage - virtualPage) + playerPagerState.currentPageOffsetFraction
                  val absOff = abs(pageOffset).coerceIn(0f, 1f)
                  alpha = (1f - absOff * 0.35f).coerceIn(0f, 1f)
                },
              contentAlignment = Alignment.Center
            ) {
              when (pageTab) {
                PlayerSheetTab.NOW_PLAYING -> {
                  val isTargetPage = playerPagerState.currentPage == virtualPage
                  val handoffLabelAlpha = when {
                    isSplitPane || !sharedTransitionActive -> vinylRevealProgress
                    !isTargetPage -> 1f
                    expandP >= 0.992f -> 1f
                    expandP <= 0.90f -> 0f
                    else -> ((expandP - 0.90f) / 0.092f).coerceIn(0f, 1f)
                  }
                  DiscCoverStage(
                    track = track,
                    canLoadArtwork = canLoadTrackArtwork,
                    isPlaying = playbackState.isPlaying,
                    bassEnergyProvider = { spectrumProvider().bassEnergy },
                    isCompactHeight = isCompactHeight,
                    settings = settings,
                    ambientPalette = ambientPalette,
                    platterRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                    centerLabelAlpha = handoffLabelAlpha,
                    reportSharedLabelBounds = isTargetPage && !isSplitPane,
                    onPositioned = { centerInRoot, radius ->
                      if (playerPagerState.currentPage == virtualPage) {
                        val prevC = discCenterInRoot
                        if (prevC == null || abs(centerInRoot.x - prevC.x) > 0.5f || abs(centerInRoot.y - prevC.y) > 0.5f) {
                          discCenterInRoot = centerInRoot
                        }
                        if (abs(radius - discRadiusPx) > 0.5f) {
                          discRadiusPx = radius
                        }
                      }
                    }
                  )
                }

                PlayerSheetTab.LYRICS -> {
                  KaraokeLyricsStage(
                    lyrics = lyrics,
                    curSecState = lyricsClockSecState,
                    activeSource = playbackState.activeSource,
                    hasMidiAttachment = playbackState.hasMidiAttachment,
                    attachedMidiName = playbackState.attachedMidiName,
                    showSourceToggle = !landscapeMode,
                    isLandscape = landscapeMode,
                    isSplitPane = isSplitPane,
                    settings = settings,
                    precomputedKineticBeats = kineticBeats,
                    onKineticBoundsPositioned = { centerInRoot, sizePx ->
                      if (playerPagerState.currentPage == virtualPage) {
                        val prevC = kineticSpotCenterInRoot
                        if (prevC == null || abs(centerInRoot.x - prevC.x) > 0.5f || abs(centerInRoot.y - prevC.y) > 0.5f) {
                          kineticSpotCenterInRoot = centerInRoot
                        }
                        if (sizePx != kineticLyricsSizePx) {
                          kineticLyricsSizePx = sizePx
                        }
                      }
                    },
                    onSwitchSource = onSwitchPlaybackSource,
                    onSeekToMs = onSeekTo,
                    lyricsMeta = lyricsMeta,
                    onOpenLyricsProvider = onOpenLyricsProvider
                  )
                }

                PlayerSheetTab.SHUFFLE -> {
                  NowPlayingShuffleTabContent(
                    allTracks = allTracks,
                    upNextTracks = upNextTracks,
                    shuffleEnabled = playbackState.shuffleEnabled,
                    favoriteCount = favoriteCount,
                    compact = isCompactHeight,
                    onToggleShuffle = onToggleShuffle,
                    onShuffleAll = onShuffleAll,
                    onShuffleFavorites = onShuffleFavorites,
                    onReshuffleUpNext = onReshuffleUpNext,
                    onAddRandomToQueue = onAddRandomToQueue,
                    onSaveQueueAsPlaylist = onSaveQueueAsPlaylist,
                    onClearUpNext = onClearUpNext,
                    onSkipToTrack = onSkipToQueueTrack,
                    onPlayTrackNext = onPlayTrackNextInQueue,
                    onReorderQueue = onReorderUpNextQueue,
                    onRemoveFromQueue = onRemoveFromQueue,
                    onPickAudioFiles = onPickAudioFiles
                  )
                }
              }
            }
          }

          if (!landscapeMode) {
            Box(
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .padding(bottom = if (isCompactHeight) 2.dp else 4.dp)
                .graphicsLayer {
                  alpha = controlsRevealProgress
                  translationY = (1f - controlsRevealProgress) * 20.dp.toPx()
                },
              contentAlignment = Alignment.BottomStart
            ) {
              val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT
              IconButton(
                onClick = onMicTap,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(if (isCompactHeight) 36.dp else 42.dp)
                  .clip(CircleShape)
                  .background(if (isVoiceActive) palette.accent else Color.White.copy(alpha = 0.14f))
                  .then(
                    if (isVoiceActive) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier
                  )
                  .testTag("fs_voice_mic_button")
              ) {
                Icon(
                  imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
                  contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
                  tint = Color.White,
                  modifier = Modifier.size(if (isCompactHeight) 18.dp else 20.dp)
                )
              }
            }
          }

          StageVolumeOverlay(
            visible = activeTab == PlayerSheetTab.NOW_PLAYING || activeTab == PlayerSheetTab.LYRICS,
            volume = playbackState.volume,
            isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
            onVolumeChange = onSetVolume,
            onLockedVolumeAttempt = onLockedVolumeAttempt,
            compact = isCompactHeight,
            accent = palette.accent,
            teal = palette.teal,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(bottom = if (isCompactHeight) 2.dp else 4.dp)
              .graphicsLayer {
                alpha = controlsRevealProgress
                translationY = (1f - controlsRevealProgress) * 20.dp.toPx()
              }
          )
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 34.dp.toPx()
            },
          contentAlignment = Alignment.Center
        ) {
          CompactPlayerControlsDeck(
            track = track,
            playbackState = playbackState,
            positionMsProvider = positionMsProvider,
            isFavorite = isFavorite,
            activeTab = activeTab,
            playerPagerState = playerPagerState,
            compact = isCompactHeight,
            isLandscape = landscapeMode,
            playerControlsHidden = landscapeMode && landscapePlayerControlsHidden,
            onAddToPlaylist = onAddToPlaylist,
            onToggleFavorite = onToggleFavorite,
            onSeekTo = onSeekTo,
            onSeekBy = onSeekBy,
            onTogglePlayPause = onTogglePlayPause,
            onPrev = onPrev,
            onNext = onNext,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSelectTab = { tab ->
              if (landscapeMode && tab == activeTab) {
                landscapePlayerControlsHidden = !landscapePlayerControlsHidden
              } else if (tab == activeTab) {
                val currTargetMod = ((playerPagerState.targetPage % tabCount) + tabCount) % tabCount
                val wantedMod = tabs.indexOf(tab).coerceAtLeast(0)
                if (currTargetMod != wantedMod) {
                  scope.launch { playerPagerState.animateScrollToPage(shortestTargetPage(tab)) }
                }
              } else {
                onSelectTab(tab)
              }
            },
            modifier = Modifier.widthIn(max = 500.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun FullScreenTopBar(
  track: Track?,
  activeTab: PlayerSheetTab,
  isSplitPane: Boolean,
  isLandscape: Boolean,
  compact: Boolean,
  activeSource: PlaybackSource,
  hasMidiAttachment: Boolean,
  attachedMidiName: String,
  bitPerfectStatus: BitPerfectStatus,
  voiceState: VoiceUiState,
  onMicTap: () -> Unit,
  onSwitchSource: (PlaybackSource) -> Unit,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onEditTrack: () -> Unit,
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAudioSettings: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val btnSize = if (compact) 34.dp else 40.dp
  val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT

  @Composable
  fun CollapseButton(modifier: Modifier = Modifier) {
    IconButton(
      onClick = onClose,
      modifier = modifier
        .minimumInteractiveComponentSize()
        .size(btnSize)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.14f))
        .testTag("fs_collapse_button")
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = "Minimize player",
        tint = Color.White,
        modifier = Modifier.size(if (compact) 20.dp else 24.dp)
      )
    }
  }

  @Composable
  fun VoiceMicTopButton() {
    IconButton(
      onClick = onMicTap,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(btnSize)
        .clip(CircleShape)
        .background(if (isVoiceActive) palette.accent else Color.White.copy(alpha = 0.14f))
        .then(
          if (isVoiceActive) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier
        )
        .testTag("fs_voice_mic_button")
    ) {
      Icon(
        imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
        contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
        tint = Color.White,
        modifier = Modifier.size(if (compact) 18.dp else 20.dp)
      )
    }
  }

  @Composable
  fun MoreMenuButton() {
    Box {
      IconButton(
        onClick = { onShowMoreMenuChange(true) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(btnSize)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.14f))
          .testTag("fs_more_button")
      ) {
        Icon(
          imageVector = AppIcons.MoreHoriz,
          contentDescription = "More options",
          tint = Color.White,
          modifier = Modifier.size(if (compact) 19.dp else 21.dp)
        )
      }
      val menuItemColors = MenuDefaults.itemColors(
        textColor = palette.text,
        leadingIconColor = palette.text
      )
      DropdownMenu(
        expanded = showMoreMenu,
        onDismissRequest = { onShowMoreMenuChange(false) },
        containerColor = palette.card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border)
      ) {
        if (track != null) {
          DropdownMenuItem(
            text = { Text("Edit Track Info") },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            colors = menuItemColors,
            onClick = {
              onShowMoreMenuChange(false)
              onEditTrack()
            }
          )
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
          DropdownMenuItem(
            text = { Text("Edit / Paste Lyrics") },
            leadingIcon = { Icon(AppIcons.Lyrics, contentDescription = null) },
            colors = menuItemColors,
            onClick = {
              onShowMoreMenuChange(false)
              onEditLyrics()
            }
          )
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
          DropdownMenuItem(
            text = { Text("Choose Lyrics Provider") },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
            colors = menuItemColors,
            onClick = {
              onShowMoreMenuChange(false)
              onOpenLyricsProvider()
            }
          )
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
          DropdownMenuItem(
            text = { Text("Import .LRC File") },
            leadingIcon = { Icon(AppIcons.UploadFile, contentDescription = null) },
            colors = menuItemColors,
            onClick = {
              onShowMoreMenuChange(false)
              onImportLrc()
            }
          )
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
          DropdownMenuItem(
            text = { Text("Add to Playlist") },
            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            colors = menuItemColors,
            onClick = {
              onShowMoreMenuChange(false)
              onAddToPlaylist()
            }
          )
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        }
        DropdownMenuItem(
          text = { Text("Sleep Timer") },
          leadingIcon = { Icon(AppIcons.Bedtime, contentDescription = null) },
          colors = menuItemColors,
          onClick = {
            onShowMoreMenuChange(false)
            onOpenSleepTimer()
          }
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        DropdownMenuItem(
          text = { Text("Audio & Lyrics Settings") },
          leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
          colors = menuItemColors,
          onClick = {
            onShowMoreMenuChange(false)
            onOpenSettings()
          }
        )
      }
    }
  }

  if (isLandscape) {
    Box(modifier = Modifier.fillMaxWidth()) {
      if (!isSplitPane) {
        CollapseButton(modifier = Modifier.align(Alignment.TopStart))
      }

      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(horizontal = if (isSplitPane) 82.dp else 86.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        if (activeTab == PlayerSheetTab.LYRICS) {
          LyricsPlaybackSourceToggle(
            activeSource = activeSource,
            hasMidiAttachment = hasMidiAttachment,
            attachedMidiName = attachedMidiName,
            accent = palette.accent,
            teal = palette.teal,
            onAccent = palette.onAccent,
            onSwitchSource = onSwitchSource,
            compact = true
          )
        } else {
          Text(
            text = when (activeTab) {
              PlayerSheetTab.NOW_PLAYING -> "NOW PLAYING"
              PlayerSheetTab.LYRICS -> "KARAOKE LYRICS"
              PlayerSheetTab.SHUFFLE -> "NOW PLAYING SHUFFLE"
            },
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (track != null && track.album.isNotBlank()) {
            Text(
              text = track.album,
              fontSize = if (compact) 10.5.sp else 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = Color.White.copy(alpha = 0.9f),
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
          }
          if (activeTab == PlayerSheetTab.NOW_PLAYING && bitPerfectStatus.nowPlayingBadgeText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            BitPerfectNowPlayingBadge(
              status = bitPerfectStatus,
              compact = true,
              onClick = onOpenAudioSettings
            )
          }
        }
      }

      Row(
        modifier = Modifier.align(Alignment.TopEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        VoiceMicTopButton()
        MoreMenuButton()
      }
    }
  } else {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (!isSplitPane) {
        CollapseButton()
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = when (activeTab) {
            PlayerSheetTab.NOW_PLAYING -> "NOW PLAYING"
            PlayerSheetTab.LYRICS -> "KARAOKE LYRICS"
            PlayerSheetTab.SHUFFLE -> "NOW PLAYING SHUFFLE"
          },
          fontSize = if (compact) 9.5.sp else 10.5.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.1.sp,
          color = Color.White.copy(alpha = 0.7f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (track != null && track.album.isNotBlank()) {
          Text(
            text = track.album,
            fontSize = if (compact) 10.5.sp else 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            modifier = Modifier.basicMarquee(
              iterations = Int.MAX_VALUE,
              repeatDelayMillis = 1200,
              initialDelayMillis = 900,
              velocity = 36.dp
            )
          )
        }
        if (activeTab == PlayerSheetTab.NOW_PLAYING && bitPerfectStatus.nowPlayingBadgeText.isNotEmpty()) {
          Spacer(modifier = Modifier.height(3.dp))
          BitPerfectNowPlayingBadge(
            status = bitPerfectStatus,
            compact = compact,
            onClick = onOpenAudioSettings
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        MoreMenuButton()
      }
    }
  }
}

@Composable
private fun BitPerfectNowPlayingBadge(
  status: BitPerfectStatus,
  compact: Boolean,
  onClick: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val badgeText = status.nowPlayingBadgeText
  if (badgeText.isEmpty()) return
  val active = status.isBitPerfectActive
  val pillColor = if (active) palette.teal else Color.White.copy(alpha = 0.85f)
  val bgColor = if (active) palette.teal.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f)
  val borderColor = if (active) palette.teal.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.25f)

  Surface(
    shape = CircleShape,
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .clip(CircleShape)
      .clickable(onClick = onClick)
      .testTag("fs_bit_perfect_badge")
  ) {
    Row(
      modifier = Modifier.padding(
        horizontal = if (compact) 7.dp else 9.dp,
        vertical = if (compact) 2.dp else 3.dp
      ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = AppIcons.Usb,
        contentDescription = "Bit-Perfect USB audio status",
        tint = pillColor,
        modifier = Modifier.size(if (compact) 11.dp else 12.dp)
      )
      Text(
        text = badgeText,
        fontSize = if (compact) 9.sp else 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        color = pillColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun CompactPlayerControlsDeck(
  track: Track?,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long = { playbackState.currentPositionMs },
  isFavorite: Boolean,
  activeTab: PlayerSheetTab,
  playerPagerState: PagerState,
  compact: Boolean,
  isLandscape: Boolean = false,
  playerControlsHidden: Boolean = false,
  onAddToPlaylist: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBy: (Long) -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onSelectTab: (PlayerSheetTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val durationMs = playbackState.durationMs.takeIf { it > 0 } ?: track?.durationMs ?: 0L

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
  ) {
    AnimatedVisibility(
      visible = !isLandscape || !playerControlsHidden,
      enter = expandVertically(expandFrom = Alignment.Bottom, animationSpec = tween(220)) + fadeIn(tween(180)),
      exit = shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = tween(180)) + fadeOut(tween(140)),
      modifier = Modifier.testTag("fs_player_controls_body")
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
      ) {
        // Meta Row: [Add to Playlist] — Centered Title / Artist — [Favorite]
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
      IconButton(
        onClick = onAddToPlaylist,
        enabled = track != null,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(if (compact) 36.dp else 42.dp)
          .testTag("fs_add_to_playlist_button")
      ) {
        Icon(
          imageVector = AppIcons.PlaylistAdd,
          contentDescription = "Add to playlist",
          tint = Color.White.copy(alpha = if (track != null) 0.85f else 0.45f),
          modifier = Modifier.size(if (compact) 20.dp else 22.dp)
        )
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = track?.title ?: "No track selected",
          fontSize = if (compact) 15.5.sp else 18.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          textAlign = TextAlign.Center,
          modifier = Modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = 1200,
            initialDelayMillis = 900,
            velocity = 36.dp
          )
        )
        Text(
          text = track?.artist ?: "Load local audio files to begin",
          fontSize = if (compact) 11.5.sp else 13.sp,
          color = Color.White.copy(alpha = 0.74f),
          maxLines = 1,
          textAlign = TextAlign.Center,
          modifier = Modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            repeatDelayMillis = 1200,
            initialDelayMillis = 900,
            velocity = 36.dp
          )
        )
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(if (compact) 36.dp else 42.dp)
          .testTag("fs_favorite_button")
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = if (isFavorite) "Unfavorite" else "Favorite",
          tint = if (isFavorite) FavoritePink else Color.White.copy(alpha = 0.85f),
          modifier = Modifier.size(if (compact) 20.dp else 23.dp)
        )
      }
    }

    // Inline Adaptive-Density Studio Waveform Row: [1:07] [||||||] [3:32]
    val gatedPositionProvider: () -> Long = {
      if (playbackState.hasAudioStarted || playbackState.currentPositionMs > 0L) positionMsProvider() else 0L
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      PlaybackPositionLabel(
        positionMsProvider = gatedPositionProvider,
        compact = compact
      )

      WaveformScrubber(
        progressProvider = {
          if (durationMs > 0L && (playbackState.hasAudioStarted || playbackState.currentPositionMs > 0L)) {
            (gatedPositionProvider().toFloat() / durationMs).coerceIn(0f, 1f)
          } else 0f
        },
        trackKey = track?.signature ?: "default",
        accent = palette.accent,
        teal = palette.teal,
        barHeight = if (compact) 32.dp else 44.dp,
        onScrubFraction = { frac ->
          if (durationMs > 0L) onSeekTo((frac * durationMs).toLong())
        },
        modifier = Modifier
          .weight(1f)
          .testTag("fs_waveform_scrubber")
      )

      Text(
        text = formatMillis(durationMs),
        style = TextStyle(
          fontSize = if (compact) 11.sp else 12.sp,
          color = Color.White.copy(alpha = 0.88f),
          fontWeight = FontWeight.Medium,
          fontFeatureSettings = "tnum"
        )
      )
    }

    // Compact Transport Controls Row: [Shuffle]  [Prev] [-10] [Play] [+10] [Next]  [Repeat]
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val basePlay = if (compact) 46.dp else 54.dp
      val baseSkip = if (compact) 36.dp else 42.dp
      val baseJump = if (compact) 34.dp else 38.dp
      val baseEdge = if (compact) 34.dp else 36.dp
      val baseGap = if (compact) 4.dp else 6.dp
      val minRowWidth = baseEdge * 2 + baseSkip * 2 + baseJump * 2 + basePlay + baseGap * 6
      val fitScale = if (maxWidth < minRowWidth) {
        (maxWidth / minRowWidth).coerceIn(0.74f, 1f)
      } else {
        1f
      }
      val playSize = basePlay * fitScale
      val skipSize = baseSkip * fitScale
      val jumpSize = baseJump * fitScale
      val edgeSize = baseEdge * fitScale
      val innerGap = if (fitScale < 1f) {
        baseGap * fitScale
      } else {
        val extra = ((maxWidth - minRowWidth) / 6f).coerceIn(0.dp, 4.dp)
        baseGap + extra
      }
      val edgeIconSize = (if (compact) 18.dp else 21.dp) * fitScale
      val skipIconSize = (if (compact) 20.dp else 23.dp) * fitScale
      val jumpIconSize = (if (compact) 18.dp else 21.dp) * fitScale
      val playIconSize = (if (compact) 24.dp else 29.dp) * fitScale

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .size(width = edgeSize, height = if (compact) 38.dp else 44.dp)
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = onToggleShuffle)
            .testTag("fs_shuffle_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.Shuffle,
            contentDescription = "Shuffle",
            tint = if (playbackState.shuffleEnabled) palette.accent else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(edgeIconSize)
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(innerGap)
        ) {
          Box(
            modifier = Modifier
              .size(skipSize)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.1f))
              .interactiveTap(focusShape = CircleShape, onClick = onPrev)
              .testTag("fs_prev_button"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.SkipPrevious,
              contentDescription = "Previous",
              tint = Color.White,
              modifier = Modifier.size(skipIconSize)
            )
          }

          Box(
            modifier = Modifier
              .size(jumpSize)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
              .interactiveTap(focusShape = CircleShape, onClick = { onSeekBy(-10_000L) })
              .testTag("fs_back10_button"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.Replay10,
              contentDescription = "Back 10 seconds",
              tint = Color.White,
              modifier = Modifier.size(jumpIconSize)
            )
          }

          val isWaitingForBuffer = playbackState.isBuffering && !playbackState.isPlaying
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
          Box(
            modifier = Modifier
              .size(playSize)
              .clip(CircleShape)
              .background(palette.accent)
              .interactiveTap(focusShape = CircleShape, onClick = onTogglePlayPause)
              .testTag("fs_play_pause_button"),
            contentAlignment = Alignment.Center
          ) {
            if (showPlayButtonProgress) {
              CircularProgressIndicator(
                color = palette.onAccent,
                trackColor = palette.onAccent.copy(alpha = 0.22f),
                strokeWidth = 2.dp,
                modifier = Modifier
                  .matchParentSize()
                  .padding(2.dp)
                  .testTag("fs_play_buffering_line")
              )
            }
            Icon(
              imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
              tint = palette.onAccent,
              modifier = Modifier.size(playIconSize)
            )
          }

          Box(
            modifier = Modifier
              .size(jumpSize)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
              .interactiveTap(focusShape = CircleShape, onClick = { onSeekBy(10_000L) })
              .testTag("fs_fwd10_button"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.Forward10,
              contentDescription = "Forward 10 seconds",
              tint = Color.White,
              modifier = Modifier.size(jumpIconSize)
            )
          }

          Box(
            modifier = Modifier
              .size(skipSize)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.1f))
              .interactiveTap(focusShape = CircleShape, onClick = onNext)
              .testTag("fs_next_button"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.SkipNext,
              contentDescription = "Next",
              tint = Color.White,
              modifier = Modifier.size(skipIconSize)
            )
          }
        }

        Box(
          modifier = Modifier
            .size(width = edgeSize, height = if (compact) 38.dp else 44.dp)
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = onCycleRepeat)
            .testTag("fs_repeat_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) AppIcons.RepeatOne else AppIcons.Repeat,
            contentDescription = "Repeat",
            tint = if (playbackState.repeatMode != RepeatMode.OFF) palette.accent else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(edgeIconSize)
          )
        }
      }
    }
      }
    }

    // Bottom Center 3-Tab Pill Switcher: Playing / Lyrics / Shuffle
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = if (compact) 1.dp else 2.dp),
      contentAlignment = Alignment.Center
    ) {
      val sheetTabs = PlayerSheetTab.entries
      val sheetTabCount = sheetTabs.size
      val outerPad = 2.dp
      val gapDp = 2.dp
      val slotLefts = remember(sheetTabCount) { FloatArray(sheetTabCount) }
      val slotWidths = remember(sheetTabCount) { FloatArray(sheetTabCount) }
      var boundsVersion by remember(sheetTabCount) { mutableIntStateOf(0) }

      Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 0.dp
      ) {
        Box(
          modifier = Modifier
            .padding(outerPad)
            .clip(CircleShape)
            .drawBehind {
              @Suppress("UNUSED_VARIABLE")
              val ver = boundsVersion
              drawPagerSlidingPill(
                pagerState = playerPagerState,
                tabCount = sheetTabCount,
                wrapAround = true,
                slotLefts = slotLefts,
                slotWidths = slotWidths,
                gapPx = gapDp.toPx(),
                accentColor = palette.accent
              )
            }
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(gapDp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            sheetTabs.forEachIndexed { idx, tabItem ->
              PlayerSheetTabPillItem(
                tabItem = tabItem,
                tabIndex = idx,
                tabCount = sheetTabCount,
                pagerState = playerPagerState,
                compact = compact,
                onBoundsMeasured = { x, w ->
                  if (slotLefts[idx] != x || slotWidths[idx] != w) {
                    slotLefts[idx] = x
                    slotWidths[idx] = w
                    boundsVersion++
                  }
                },
                onClick = { onSelectTab(tabItem) }
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlayerSheetTabPillItem(
  tabItem: PlayerSheetTab,
  tabIndex: Int,
  tabCount: Int,
  pagerState: PagerState,
  compact: Boolean,
  onBoundsMeasured: (Float, Float) -> Unit,
  onClick: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val selectionWeight by remember(tabIndex, tabCount, pagerState) {
    derivedStateOf {
      computePagerTabSelectionWeight(
        tabIdx = tabIndex,
        pagerState = pagerState,
        tabCount = tabCount,
        wrapAround = true
      )
    }
  }
  val textColor = lerp(Color.White.copy(alpha = 0.78f), palette.onAccent, selectionWeight)

  Box(
    modifier = Modifier
      .onPlaced { coords ->
        onBoundsMeasured(coords.positionInParent().x, coords.size.width.toFloat())
      }
      .clip(CircleShape)
      .interactiveTap(onClick = onClick)
      .testTag("fs_tab_${tabItem.name.lowercase()}")
      .padding(
        horizontal = if (compact) 11.dp else 13.dp,
        vertical = if (compact) 1.5.dp else 2.dp
      ),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = tabItem.title,
      style = TextStyle(
        fontSize = if (compact) 10.sp else 10.5.sp,
        lineHeight = if (compact) 12.sp else 13.sp,
        fontWeight = if (selectionWeight >= 0.5f) FontWeight.Bold else FontWeight.SemiBold,
        color = textColor,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
      ),
      maxLines = 1
    )
  }
}

@Composable
private fun PlaybackPositionLabel(
  positionMsProvider: () -> Long,
  compact: Boolean
) {
  val formatted by remember(positionMsProvider) {
    derivedStateOf { formatMillis(positionMsProvider()) }
  }
  Text(
    text = formatted,
    style = TextStyle(
      fontSize = if (compact) 11.sp else 12.sp,
      color = Color.White.copy(alpha = 0.88f),
      fontWeight = FontWeight.Medium,
      fontFeatureSettings = "tnum"
    )
  )
}

@Composable
private fun DynamicAmbientBackdropLayer(
  ambientPalette: ArtworkAmbientPalette,
  intensityAlpha: Float = 1f,
  drawOpaqueBase: Boolean = true,
  modifier: Modifier = Modifier
) {
  val topDeep = lerp(ambientPalette.deepBase, Color(0xFF06070B), 0.24f)
  val midDeep = ambientPalette.deepBase
  val botDeep = lerp(ambientPalette.deepBase, Color(0xFF030407), 0.48f)
  val blendedMid = lerp(ambientPalette.primary, ambientPalette.secondary, 0.38f)

  Box(modifier = modifier) {
    if (drawOpaqueBase) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Brush.verticalGradient(listOf(topDeep, midDeep, botDeep)))
      )
    }

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .blur(48.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    ) {
      val maxDim = size.maxDimension.coerceAtLeast(1f)
      val alphaScale = intensityAlpha.coerceIn(0f, 1f)

      // Upper-left primary bloom
      val c1 = Offset(size.width * 0.20f, size.height * 0.16f)
      val r1 = maxDim * 0.72f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to ambientPalette.primary.copy(alpha = 0.66f * alphaScale),
            0.42f to ambientPalette.primary.copy(alpha = 0.28f * alphaScale),
            1.0f to Color.Transparent
          ),
          center = c1,
          radius = r1
        ),
        radius = r1,
        center = c1
      )

      // Center vinyl halo
      val c2 = Offset(size.width * 0.50f, size.height * 0.42f)
      val r2 = maxDim * 0.62f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to blendedMid.copy(alpha = 0.52f * alphaScale),
            0.48f to blendedMid.copy(alpha = 0.18f * alphaScale),
            1.0f to Color.Transparent
          ),
          center = c2,
          radius = r2
        ),
        radius = r2,
        center = c2
      )

      // Lower-right secondary counterbalance
      val c3 = Offset(size.width * 0.84f, size.height * 0.78f)
      val r3 = maxDim * 0.64f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to ambientPalette.secondary.copy(alpha = 0.58f * alphaScale),
            0.45f to ambientPalette.secondary.copy(alpha = 0.22f * alphaScale),
            1.0f to Color.Transparent
          ),
          center = c3,
          radius = r3
        ),
        radius = r3,
        center = c3
      )

      // Soft upper-right highlight
      val c4 = Offset(size.width * 0.86f, size.height * 0.14f)
      val r4 = maxDim * 0.46f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to ambientPalette.secondary.copy(alpha = 0.32f * alphaScale),
            0.55f to ambientPalette.secondary.copy(alpha = 0.10f * alphaScale),
            1.0f to Color.Transparent
          ),
          center = c4,
          radius = r4
        ),
        radius = r4,
        center = c4
      )
    }

    if (drawOpaqueBase) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colorStops = arrayOf(
                0.0f to Color.Black.copy(alpha = 0.16f),
                0.45f to Color.Black.copy(alpha = 0.08f),
                1.0f to Color.Black.copy(alpha = 0.34f)
              )
            )
          )
      )
    }
  }
}

@Composable
private fun DiscCoverStage(
  track: Track?,
  canLoadArtwork: Boolean = true,
  isPlaying: Boolean,
  bassEnergy: Float = 0f,
  bassEnergyProvider: () -> Float = { bassEnergy },
  isCompactHeight: Boolean,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  platterRevealProgress: Float = 1f,
  centerLabelAlpha: Float = 1f,
  reportSharedLabelBounds: Boolean = true,
  onPositioned: (Offset, Float) -> Unit
) {
  val sharedTransition = LocalSharedArtworkTransition.current
  val speed = settings.coverAnimSpeed.coerceIn(0.4f, 2.5f)
  val cycleMs = (14000f / speed).toInt().coerceAtLeast(2500)

  val infinite = rememberInfiniteTransition(label = "discMotion")
  val phase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(cycleMs, easing = LinearEasing), AnimRepeatMode.Restart),
    label = "discPhase"
  )

  // Tonearm smoothly drops onto the vinyl groove when playing and swings to rest when paused
  val tonearmEngage by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f),
    label = "vinylTonearmEngage"
  )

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

  val c1 = if (settings.visualizer.matchThemeColors) ambientPalette.primary else Color(settings.visualizer.color1Hex)
  val c2 = if (settings.visualizer.matchThemeColors) ambientPalette.secondary else Color(settings.visualizer.color2Hex)

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center
  ) {
    val availableMin = minOf(maxWidth, maxHeight)
    val baseDiscDp = when {
      isCompactHeight || availableMin < 240.dp -> (availableMin * 0.64f).coerceIn(112.dp, 228.dp)
      else -> (availableMin * 0.73f).coerceIn(170.dp, 296.dp)
    }
    val sizeScale = (settings.coverDiscSizePercent / 100f).coerceIn(0.60f, 1.30f)
    val discDp = (baseDiscDp * sizeScale).coerceIn(96.dp, (availableMin * 0.90f).coerceAtLeast(96.dp))
    val labelDp = (discDp * 0.44f).coerceAtLeast(44.dp)

    var lastCenter by remember { mutableStateOf(Offset.Unspecified) }
    var lastRadius by remember { mutableFloatStateOf(-1f) }
    val platterScale = 0.74f + 0.26f * platterRevealProgress.coerceIn(0f, 1f)

    Box(
      modifier = Modifier
        .size(discDp)
        .onGloballyPositioned { coords ->
          val pos = coords.positionInRoot()
          val w = coords.size.width.toFloat()
          val h = coords.size.height.toFloat()
          val nextCenter = Offset(pos.x + w / 2f, pos.y + h / 2f)
          val nextRadius = minOf(w, h) / 2f
          if (lastCenter == Offset.Unspecified ||
            abs(nextCenter.x - lastCenter.x) > 0.5f ||
            abs(nextCenter.y - lastCenter.y) > 0.5f ||
            abs(nextRadius - lastRadius) > 0.5f
          ) {
            lastCenter = nextCenter
            lastRadius = nextRadius
            onPositioned(nextCenter, nextRadius)
          }
        },
      contentAlignment = Alignment.Center
    ) {
      // Soft ambient bass-reactive glow behind the vinyl platter
      if (platterRevealProgress > 0.05f) {
        var cachedRadius by remember { mutableFloatStateOf(-1f) }
        var cachedHaloBrush by remember(c1, c2) { mutableStateOf<Brush?>(null) }

        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              val bass = if (isPlaying && bounceStrength > 0.01f) smoothedBass else 0.08f
              val bounce = 1f + (Math.pow(bass.toDouble(), 1.25).toFloat() * 0.16f * bounceStrength).coerceIn(0f, 0.28f)
              val haloScale = bounce * (1.16f + bass * 0.14f) * platterScale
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
                0.52f to c1.copy(alpha = 0.72f),
                0.78f to c2.copy(alpha = 0.40f),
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

      // Outer black vinyl platter (grooves, drop shadow, specular reflections)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            val bounce = if (isPlaying && bounceStrength > 0.01f) {
              1f + (Math.pow(smoothedBass.toDouble(), 1.25).toFloat() * 0.06f * bounceStrength).coerceIn(0f, 0.10f)
            } else 1f
            scaleX = platterScale * bounce
            scaleY = platterScale * bounce
            alpha = platterRevealProgress
            if (isPlaying) {
              when (settings.coverAnim) {
                CoverAnimStyle.SPIN -> Unit
                CoverAnimStyle.PULSE -> {
                  val p = 1f + 0.03f * sin(phase * 2f * PI.toFloat() * 4f)
                  scaleX *= p
                  scaleY *= p
                }
                CoverAnimStyle.FLOAT -> translationY = sin(phase * 2f * PI.toFloat() * 2f) * 10f
                CoverAnimStyle.SWING -> rotationZ = sin(phase * 2f * PI.toFloat() * 2f) * 6f
                CoverAnimStyle.TILT_3D -> {
                  rotationY = sin(phase * 2f * PI.toFloat() * 2f) * 10f
                  rotationX = sin(phase * 2f * PI.toFloat() * 2f + 1.2f) * 6f
                  cameraDistance = 14f * density
                }
                CoverAnimStyle.NONE -> Unit
              }
            }
          },
        contentAlignment = Alignment.Center
      ) {
        // Platter shadow + vinyl grooves + studio reflections (stationary lighting cones!)
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension / 2f
          val grooveInnerR = radius * 0.47f
          val grooveOuterR = radius * 0.965f

          // Subtle drop shadow under vinyl edge
          drawCircle(
            brush = Brush.radialGradient(
              colorStops = arrayOf(
                0.86f to Color.Black.copy(alpha = 0.45f),
                0.96f to Color.Black.copy(alpha = 0.18f),
                1.0f to Color.Transparent
              ),
              center = Offset(center.x, center.y + 8.dp.toPx()),
              radius = radius * 1.05f
            ),
            radius = radius * 1.05f,
            center = Offset(center.x, center.y + 8.dp.toPx())
          )

          // Deep obsidian-black vinyl base
          drawCircle(
            brush = Brush.radialGradient(
              colorStops = arrayOf(
                0.0f to Color(0xFF1A1C23),
                0.48f to Color(0xFF0D0E12),
                0.88f to Color(0xFF14161D),
                0.98f to Color(0xFF08090C),
                1.0f to Color(0xFF232630)
              ),
              center = center,
              radius = radius
            ),
            radius = radius,
            center = center
          )

          // Concentric pressed micro-grooves
          val grooveCount = 34
          for (i in 0 until grooveCount) {
            val t = i.toFloat() / (grooveCount - 1)
            val r = grooveInnerR + (grooveOuterR - grooveInnerR) * t
            val isTrackBreak = (i % 9 == 4)
            val grooveAlpha = if (isTrackBreak) 0.16f else if (i % 2 == 0) 0.08f else 0.04f
            drawCircle(
              color = Color.White.copy(alpha = grooveAlpha),
              radius = r,
              center = center,
              style = Stroke(width = if (isTrackBreak) 1.2.dp.toPx() else 0.7.dp.toPx())
            )
          }

          // Stationary soft diagonal studio light reflections on the vinyl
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

          // Outer edge specular chamfer ring + inner lead-out ring
          drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = radius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = grooveInnerR * 0.985f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
          )
        }

        // Spinning center circular album art label (the shared-element morph target!)
        Box(
          modifier = Modifier
            .size(labelDp)
            .onGloballyPositioned { coords ->
              if (reportSharedLabelBounds) {
                sharedTransition?.updateVinylCenterLabelBounds(coords)
              }
            }
            .graphicsLayer {
              alpha = centerLabelAlpha
              if (isPlaying) {
                when (settings.coverAnim) {
                  CoverAnimStyle.SPIN -> rotationZ = phase * 360f
                  CoverAnimStyle.SWING -> rotationZ = sin(phase * 2f * PI.toFloat() * 2f) * 8f
                  else -> Unit
                }
              }
            }
            .clip(CircleShape)
            .border(1.5.dp, Color.Black.copy(alpha = 0.65f), CircleShape)
            .testTag("vinyl_center_label"),
          contentAlignment = Alignment.Center
        ) {
          CoverArtImage(
            artworkPath = if (canLoadArtwork) track?.artworkPath else null,
            contentDescription = track?.title ?: "Now playing artwork",
            thumbnailSizeDp = labelDp,
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
          )

          // Subtle paper label vignette + brushed metal center spindle cap
          Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
              color = Color.White.copy(alpha = 0.16f),
              radius = r - 1.dp.toPx(),
              center = center,
              style = Stroke(width = 0.8.dp.toPx())
            )
            // Spindle collar
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF475569)),
                center = center,
                radius = 5.5.dp.toPx()
              ),
              radius = 5.5.dp.toPx(),
              center = center
            )
            // Center spindle hole
            drawCircle(
              color = Color(0xFF0A0B0F),
              radius = 2.6.dp.toPx(),
              center = center
            )
          }
        }
      }

      // Realistic Silver Tonearm on the top-right that rotates with play/pause
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = platterRevealProgress
            translationX = (1f - platterRevealProgress) * 18.dp.toPx()
          }
      ) {
        val discSize = size.minDimension
        val pivot = Offset(x = size.width * 0.93f, y = size.height * 0.13f)
        // -24 deg = parked off the vinyl edge; 0 deg = needle seated cleanly on the vinyl groove
        val armAngleDeg = -24f + 24f * tonearmEngage

        rotate(degrees = armAngleDeg, pivot = pivot) {
          val counterWeightEnd = Offset(pivot.x + discSize * 0.03f, pivot.y - discSize * 0.10f)
          val elbow = Offset(pivot.x - discSize * 0.04f, pivot.y + discSize * 0.34f)
          val headshellTip = Offset(pivot.x - discSize * 0.18f, pivot.y + discSize * 0.49f)

          // Soft shadow cast onto the turntable
          val shadowOffset = Offset(3.dp.toPx(), 6.dp.toPx())
          val shadowPath = Path().apply {
            moveTo(pivot.x + shadowOffset.x, pivot.y + shadowOffset.y)
            lineTo(elbow.x + shadowOffset.x, elbow.y + shadowOffset.y)
            lineTo(headshellTip.x + shadowOffset.x, headshellTip.y + shadowOffset.y)
          }
          drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = 0.42f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          // Counterweight bar & cylinder behind pivot
          drawLine(
            color = Color(0xFF64748B),
            start = pivot,
            end = counterWeightEnd,
            strokeWidth = 4.5.dp.toPx(),
            cap = StrokeCap.Round
          )
          drawLine(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFFE2E8F0)),
              start = Offset(counterWeightEnd.x - 6.dp.toPx(), counterWeightEnd.y),
              end = Offset(counterWeightEnd.x + 6.dp.toPx(), counterWeightEnd.y)
            ),
            start = Offset(pivot.x + discSize * 0.015f, pivot.y - discSize * 0.055f),
            end = counterWeightEnd,
            strokeWidth = 11.dp.toPx(),
            cap = StrokeCap.Butt
          )

          // Curved brushed silver tonearm tube
          val armPath = Path().apply {
            moveTo(pivot.x, pivot.y)
            quadraticTo(
              pivot.x - discSize * 0.01f,
              pivot.y + discSize * 0.22f,
              elbow.x,
              elbow.y
            )
            lineTo(headshellTip.x, headshellTip.y)
          }
          drawPath(
            path = armPath,
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
              start = pivot,
              end = headshellTip
            ),
            style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )

          // Angled silver headshell & cartridge
          val cartStart = Offset(
            elbow.x + (headshellTip.x - elbow.x) * 0.56f,
            elbow.y + (headshellTip.y - elbow.y) * 0.56f
          )
          drawLine(
            brush = Brush.linearGradient(
              colors = listOf(Color(0xFFCBD5E1), Color(0xFF475569)),
              start = cartStart,
              end = headshellTip
            ),
            start = cartStart,
            end = headshellTip,
            strokeWidth = 9.5.dp.toPx(),
            cap = StrokeCap.Round
          )
          // Stylus tip highlight
          drawCircle(
            color = if (isPlaying) ambientPalette.primary else Color.White.copy(alpha = 0.65f),
            radius = 2.3.dp.toPx(),
            center = headshellTip
          )
        }

        // Metallic circular gimbal pivot housing (drawn stationary over pivot)
        val housingRadius = 15.dp.toPx()
        drawCircle(
          color = Color.Black.copy(alpha = 0.45f),
          radius = housingRadius + 2.dp.toPx(),
          center = Offset(pivot.x + 1.dp.toPx(), pivot.y + 3.dp.toPx())
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF334155)),
            center = Offset(pivot.x - 3.dp.toPx(), pivot.y - 3.dp.toPx()),
            radius = housingRadius * 1.4f
          ),
          radius = housingRadius,
          center = pivot
        )
        drawCircle(
          color = Color(0xFF1E293B),
          radius = housingRadius * 0.42f,
          center = pivot
        )
        drawCircle(
          color = Color(0xFFE2E8F0),
          radius = housingRadius * 0.20f,
          center = pivot
        )
      }
    }
  }
}

@Composable
private fun rememberSmoothPlaybackSecState(
  positionMsProvider: () -> Long,
  isPlaying: Boolean,
  playbackSpeed: Float
): State<Float> {
  val currentPosProvider by rememberUpdatedState(positionMsProvider)
  var anchorPosMs by remember { mutableLongStateOf(currentPosProvider()) }
  var anchorWallMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val smoothSecState = remember { mutableFloatStateOf(anchorPosMs / 1000f) }

  LaunchedEffect(isPlaying) {
    snapshotFlow { currentPosProvider() }.collect { posMs ->
      anchorPosMs = posMs
      anchorWallMs = System.currentTimeMillis()
      if (!isPlaying) {
        smoothSecState.floatValue = posMs / 1000f
      }
    }
  }

  LaunchedEffect(isPlaying, playbackSpeed) {
    if (!isPlaying) return@LaunchedEffect
    while (isActive) {
      withInfiniteAnimationFrameMillis {
        val elapsed = (System.currentTimeMillis() - anchorWallMs).coerceIn(0L, 120L)
        smoothSecState.floatValue = (anchorPosMs + (elapsed * playbackSpeed).toLong()) / 1000f
      }
    }
  }
  return smoothSecState
}

@Composable
private fun KineticSpotlightBackdropVeil(
  beats: List<KineticBeat>,
  curSecState: State<Float>,
  clearAreaScale: Float,
  targetCenterInRoot: Offset?,
  veilOriginInRoot: Offset,
  lyricsSizePx: IntSize,
  glowColor: Color,
  glowIntensity: Float,
  modifier: Modifier = Modifier
) {
  val beatTarget by remember(beats) {
    derivedStateOf {
      val f = computeKineticSongSpotlightFrame(beats, curSecState.value)
      KineticBeatTarget(
        showBeat = f.showBeat,
        beatIndex = f.beatIndex,
        spotNormX = f.spotNormX,
        spotNormY = f.spotNormY,
        expandScale = f.expandScale
      )
    }
  }
  val smoothSpotX by animateFloatAsState(
    targetValue = beatTarget.spotNormX,
    animationSpec = tween(durationMillis = 190),
    label = "kineticBackdropSpotX"
  )
  val smoothSpotY by animateFloatAsState(
    targetValue = beatTarget.spotNormY,
    animationSpec = tween(durationMillis = 190),
    label = "kineticBackdropSpotY"
  )
  val smoothExpandScale by animateFloatAsState(
    targetValue = beatTarget.expandScale,
    animationSpec = tween(durationMillis = 160),
    label = "kineticBackdropExpandScale"
  )

  var veilSizePx by remember { mutableStateOf(IntSize.Zero) }
  val desiredCenter = if (targetCenterInRoot != null && veilSizePx.width > 0 && veilSizePx.height > 0) {
    val local = targetCenterInRoot - veilOriginInRoot
    Offset(
      x = local.x.coerceIn(0f, veilSizePx.width.toFloat()),
      y = local.y.coerceIn(0f, veilSizePx.height.toFloat())
    )
  } else {
    Offset(veilSizePx.width * smoothSpotX, veilSizePx.height * smoothSpotY)
  }
  val smoothSpotCenter by animateOffsetAsState(
    targetValue = desiredCenter,
    animationSpec = tween(durationMillis = 150),
    label = "kineticBackdropSpotCenter"
  )
  val smoothLyricsW by animateFloatAsState(
    targetValue = lyricsSizePx.width.toFloat(),
    animationSpec = tween(durationMillis = 160),
    label = "kineticBackdropLyricsW"
  )
  val smoothLyricsH by animateFloatAsState(
    targetValue = lyricsSizePx.height.toFloat(),
    animationSpec = tween(durationMillis = 160),
    label = "kineticBackdropLyricsH"
  )

  Canvas(
    modifier = modifier.onSizeChanged { if (it != veilSizePx) veilSizePx = it }
  ) {
    val activeBeat = beats.getOrNull(beatTarget.beatIndex)
    val active = if (beatTarget.showBeat && activeBeat != null) {
      computeKineticBeatIntensity(activeBeat, curSecState.value, showBeat = true).coerceIn(0f, 1f)
    } else 0f
    val glowStrength = glowIntensity.coerceIn(0f, 1f)
    val spotCenter = if (veilSizePx.width > 0 && veilSizePx.height > 0) {
      smoothSpotCenter
    } else {
      Offset(size.width * smoothSpotX, size.height * smoothSpotY)
    }
    val beamRadius = computeKineticSpotlightRadiusPx(
      minDimensionPx = size.minDimension,
      active = active,
      clearAreaScale = clearAreaScale,
      expandScale = smoothExpandScale,
      lyricsWidthPx = smoothLyricsW,
      lyricsHeightPx = smoothLyricsH
    )

    // Black shade veil over the wallpaper: deep black when spotlight is gone, clearing around centered lyrics
    drawRect(
      brush = Brush.radialGradient(
        colorStops = arrayOf(
          0.00f to Color.Black.copy(alpha = (0.91f - 0.79f * active).coerceIn(0.10f, 0.94f)),
          0.48f to Color.Black.copy(alpha = (0.92f - 0.62f * active).coerceIn(0.24f, 0.94f)),
          0.80f to Color.Black.copy(alpha = (0.93f - 0.22f * active).coerceIn(0.66f, 0.95f)),
          1.00f to Color.Black.copy(alpha = (0.94f - 0.06f * active).coerceIn(0.84f, 0.96f))
        ),
        center = spotCenter,
        radius = beamRadius
      )
    )

    if (active > 0.02f && glowStrength > 0.02f) {
      val haloRadius = beamRadius * 0.85f
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            glowColor.copy(alpha = 0.22f * glowStrength * active),
            glowColor.copy(alpha = 0.07f * glowStrength * active),
            Color.Transparent
          ),
          center = spotCenter,
          radius = haloRadius
        ),
        radius = haloRadius,
        center = spotCenter
      )
    }
  }
}

@Composable
private fun KaraokeLyricsStage(
  lyrics: List<LyricLine>,
  curSec: Float = 0f,
  curSecState: State<Float>? = null,
  activeSource: PlaybackSource,
  hasMidiAttachment: Boolean,
  attachedMidiName: String,
  showSourceToggle: Boolean = true,
  isLandscape: Boolean = false,
  isSplitPane: Boolean = false,
  settings: AppSettings,
  precomputedKineticBeats: List<KineticBeat> = emptyList(),
  precomputedKineticFrame: KineticSpotlightFrame? = null,
  onKineticBoundsPositioned: (Offset, IntSize) -> Unit = { _, _ -> },
  onSwitchSource: (PlaybackSource) -> Unit,
  onSeekToMs: (Long) -> Unit,
  lyricsMeta: ActiveLyricsSourceMeta = ActiveLyricsSourceMeta(),
  onOpenLyricsProvider: () -> Unit = {}
) {
  val palette = LocalPlayerPalette.current
  val ls = settings.lyrics
  val clockState = curSecState ?: rememberUpdatedState(curSec)

  val activeIndex by remember(lyrics, clockState) {
    derivedStateOf { findActiveLyricIndex(lyrics, clockState.value) }
  }

  val v1Color = Color(ls.v1ColorHex)
  val v2Color = Color(ls.v2ColorHex)
  val duetColor = Color(ls.duetColorHex)
  val baseColor = Color(ls.baseColorHex)
  val baseStrokeColor = Color(ls.baseStrokeColorHex)
  val highlightStrokeColor = Color(ls.highlightStrokeColorHex)
  val resolvedFontFamily = remember(ls.font, ls.activeCustomFontId, ls.customFonts) {
    resolveLyricsFontFamily(ls)
  }
  val textShadow = remember(ls.shadowEnabled, ls.shadowColorHex, ls.shadowOpacity, ls.shadowOffsetYDp, ls.shadowBlurDp) {
    if (ls.shadowEnabled) {
      Shadow(
        color = Color(ls.shadowColorHex).copy(alpha = ls.shadowOpacity.coerceIn(0f, 1f)),
        offset = Offset(0f, ls.shadowOffsetYDp * 2f),
        blurRadius = ls.shadowBlurDp * 2f
      )
    } else null
  }

  Column(
    modifier = Modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    if (showSourceToggle) {
      LyricsPlaybackSourceToggle(
        activeSource = activeSource,
        hasMidiAttachment = hasMidiAttachment,
        attachedMidiName = attachedMidiName,
        accent = palette.accent,
        teal = palette.teal,
        onAccent = palette.onAccent,
        onSwitchSource = onSwitchSource,
        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
      )
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(
          start = if (isLandscape) 56.dp else 0.dp,
          end = if (isLandscape) 56.dp else 0.dp,
          bottom = 36.dp
        ),
      contentAlignment = Alignment.Center
    ) {
      if (lyrics.isEmpty()) {
        Column(
          modifier = Modifier
            .padding(horizontal = 24.dp)
            .testTag("lyrics_empty_stage"),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          if (lyricsMeta.isAutoSearching) {
            CircularProgressIndicator(
              strokeWidth = 2.6.dp,
              color = palette.teal,
              modifier = Modifier.size(30.dp)
            )
            Text(
              text = "Syncing lyrics...",
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White.copy(alpha = 0.85f),
              textAlign = TextAlign.Center
            )
          } else {
            Icon(
              imageVector = AppIcons.Lyrics,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.55f),
              modifier = Modifier.size(34.dp)
            )
            Text(
              text = stringResource(R.string.lyrics_empty_stage_hint),
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
              color = Color.White.copy(alpha = 0.68f),
              textAlign = TextAlign.Center
            )
          }
        }
      } else if (ls.style == LyricsAnimStyle.CLASSIC) {
        ClassicLineLyricsStage(
          lyrics = lyrics,
          activeIndex = activeIndex,
          ls = ls,
          fontFamily = resolvedFontFamily,
          isLandscape = isLandscape,
          isSplitPane = isSplitPane,
          onSeekToMs = onSeekToMs,
          modifier = Modifier.fillMaxSize()
        )
      } else if (ls.style == LyricsAnimStyle.KINETIC_SPOTLIGHT) {
        KineticSpotlightLyricsStage(
          lyrics = lyrics,
          activeIndex = activeIndex,
          curSecState = clockState,
          ls = ls,
          fontFamily = resolvedFontFamily,
          isLandscape = isLandscape,
          onSeekToMs = onSeekToMs,
          precomputedBeats = precomputedKineticBeats,
          precomputedFrame = precomputedKineticFrame,
          onLyricsBoundsPositioned = onKineticBoundsPositioned,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        val clampedActive = activeIndex.coerceIn(0, lyrics.lastIndex)
        val activeIsTop = (clampedActive % 2 == 0)
        val topIndex = if (activeIsTop) clampedActive else (clampedActive + 1).takeIf { it < lyrics.size }
        val bottomIndex = if (!activeIsTop) clampedActive else (clampedActive + 1).takeIf { it < lyrics.size }

        Column(
          modifier = Modifier
            .then(if (isLandscape && !isSplitPane) Modifier.widthIn(max = 520.dp) else Modifier)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isLandscape) 6.dp else 10.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          KaraokeSlotContainer(
            slot = KaraokeSlot.TOP,
            slotIndex = topIndex,
            clampedActiveIndex = clampedActive,
            lyrics = lyrics,
            curSecState = clockState,
            ls = ls,
            fontFamily = resolvedFontFamily,
            v1Color = v1Color,
            v2Color = v2Color,
            duetColor = duetColor,
            baseColor = baseColor,
            baseStrokeColor = baseStrokeColor,
            highlightStrokeColor = highlightStrokeColor,
            textShadow = textShadow,
            isDarkPalette = palette.isDark,
            onSeekToMs = onSeekToMs
          )

          KaraokeSlotContainer(
            slot = KaraokeSlot.BOTTOM,
            slotIndex = bottomIndex,
            clampedActiveIndex = clampedActive,
            lyrics = lyrics,
            curSecState = clockState,
            ls = ls,
            fontFamily = resolvedFontFamily,
            v1Color = v1Color,
            v2Color = v2Color,
            duetColor = duetColor,
            baseColor = baseColor,
            baseStrokeColor = baseStrokeColor,
            highlightStrokeColor = highlightStrokeColor,
            textShadow = textShadow,
            isDarkPalette = palette.isDark,
            onSeekToMs = onSeekToMs
          )

          if (isLandscape) {
            Spacer(Modifier.height(80.dp))
          }
        }
      }

      if (lyricsMeta.sourceLabel.isNotBlank() || lyricsMeta.isAutoSearching) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.42f),
          border = BorderStroke(
            1.dp,
            if (lyricsMeta.isWordSynced) palette.teal.copy(alpha = 0.55f)
            else Color.White.copy(alpha = 0.18f)
          ),
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 2.dp)
            .clip(CircleShape)
            .clickable(onClick = onOpenLyricsProvider)
            .minimumInteractiveComponentSize()
            .testTag("lyrics_provider_pill")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (lyricsMeta.isAutoSearching) {
              CircularProgressIndicator(
                strokeWidth = 1.6.dp,
                color = palette.teal,
                modifier = Modifier.size(11.dp)
              )
            } else {
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(
                    when {
                      lyricsMeta.isWordSynced -> palette.teal
                      lyricsMeta.isSynced -> palette.accent
                      else -> Color.White.copy(alpha = 0.5f)
                    }
                  )
              )
            }
            val labelText = when {
              lyricsMeta.isFallbackHint -> "Choose lyrics provider"
              lyricsMeta.sourceLabel.isNotBlank() -> "Lyrics by ${lyricsMeta.sourceLabel}"
              else -> "Syncing lyrics..."
            }
            Text(
              text = labelText,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White.copy(alpha = 0.84f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = "Choose lyrics provider",
              tint = Color.White.copy(alpha = 0.72f),
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }
    }
  }
}

private enum class KaraokeSlot {
  TOP,
  BOTTOM
}

@Composable
private fun KaraokeSlotContainer(
  slot: KaraokeSlot,
  slotIndex: Int?,
  clampedActiveIndex: Int,
  lyrics: List<LyricLine>,
  curSecState: State<Float>,
  ls: com.example.model.LyricsSettings,
  fontFamily: FontFamily,
  v1Color: Color,
  v2Color: Color,
  duetColor: Color,
  baseColor: Color,
  baseStrokeColor: Color,
  highlightStrokeColor: Color,
  textShadow: Shadow?,
  isDarkPalette: Boolean,
  onSeekToMs: (Long) -> Unit
) {
  AnimatedContent(
    targetState = slotIndex,
    transitionSpec = {
      val movingForward = (targetState ?: Int.MAX_VALUE) >= (initialState ?: 0)
      val enter = slideInVertically(animationSpec = tween(220)) { h ->
        if (movingForward) h / 5 else -h / 5
      } + fadeIn(animationSpec = tween(200))
      val exit = slideOutVertically(animationSpec = tween(170)) { h ->
        if (movingForward) -h / 5 else h / 5
      } + fadeOut(animationSpec = tween(150))
      (enter togetherWith exit).using(SizeTransform(clip = false))
    },
    label = if (slot == KaraokeSlot.TOP) "karaokeTopSlotTransition" else "karaokeBottomSlotTransition"
  ) { targetSlotIdx ->
    val line = targetSlotIdx?.let { lyrics.getOrNull(it) }
    if (line != null && targetSlotIdx != null) {
      KaraokeLyricLineItem(
        lineIndex = targetSlotIdx,
        slot = slot,
        line = line,
        isCurrent = targetSlotIdx == clampedActiveIndex,
        curSecState = curSecState,
        ls = ls,
        fontFamily = fontFamily,
        v1Color = v1Color,
        v2Color = v2Color,
        duetColor = duetColor,
        baseColor = baseColor,
        baseStrokeColor = baseStrokeColor,
        highlightStrokeColor = highlightStrokeColor,
        textShadow = textShadow,
        isDarkPalette = isDarkPalette,
        onSeekToMs = onSeekToMs
      )
    } else {
      Spacer(
        modifier = Modifier
          .fillMaxWidth()
          .height((ls.textSizeSp * 1.36f + 16f).dp)
      )
    }
  }
}

private data class KaraokeLineRenderText(
  val fillText: AnnotatedString,
  val baseStrokeText: AnnotatedString?,
  val highlightStrokeText: AnnotatedString?
)

@Composable
private fun KaraokeLyricLineItem(
  lineIndex: Int,
  slot: KaraokeSlot,
  line: LyricLine,
  isCurrent: Boolean,
  curSecState: State<Float>,
  ls: com.example.model.LyricsSettings,
  fontFamily: FontFamily,
  v1Color: Color,
  v2Color: Color,
  duetColor: Color,
  baseColor: Color,
  baseStrokeColor: Color,
  highlightStrokeColor: Color,
  textShadow: Shadow?,
  isDarkPalette: Boolean,
  onSeekToMs: (Long) -> Unit
) {
  val partColor = when (line.part) {
    DuetPart.V1 -> v1Color
    DuetPart.V2 -> v2Color
    DuetPart.BOTH -> duetColor
    DuetPart.CENTER -> v1Color
  }
  val unsungLineColor = if (line.part != DuetPart.CENTER) {
    lerp(baseColor, partColor, 0.45f).copy(alpha = 0.85f)
  } else {
    baseColor.copy(alpha = 0.74f)
  }
  val unsungWordColor = if (line.part != DuetPart.CENTER) {
    lerp(baseColor, partColor, 0.42f).copy(alpha = 0.86f)
  } else {
    baseColor.copy(alpha = 0.74f)
  }

  val lineAlign = when {
    line.part == DuetPart.BOTH -> TextAlign.Center
    slot == KaraokeSlot.TOP -> TextAlign.Start
    else -> TextAlign.End
  }

  val horAlign = when {
    line.part == DuetPart.BOTH -> Alignment.CenterHorizontally
    slot == KaraokeSlot.TOP -> Alignment.Start
    else -> Alignment.End
  }

  val lineScale by animateFloatAsState(
    targetValue = if (isCurrent) 1.03f else 0.94f,
    animationSpec = spring(stiffness = 380f, dampingRatio = 0.78f),
    label = "lyricLineScale"
  )

  val strokeEnabled = ls.strokeEnabled && ls.strokeWidthPx > 0f
  val strokeWidthPx = if (strokeEnabled) {
    val scaledDp = if (isCurrent) ls.strokeWidthPx else (ls.strokeWidthPx * 0.85f).coerceAtLeast(0.8f)
    with(LocalDensity.current) { scaledDp.dp.toPx() }
  } else 0f

  val curSecForActive = if (isCurrent && ls.style != LyricsAnimStyle.CLASSIC) curSecState.value else 0f
  val renderText: KaraokeLineRenderText = remember(
    line,
    curSecForActive,
    isCurrent,
    ls,
    partColor,
    unsungLineColor,
    unsungWordColor,
    baseStrokeColor,
    highlightStrokeColor,
    strokeEnabled,
    isDarkPalette
  ) {
    val curSec = curSecForActive
    val fillBuilder = AnnotatedString.Builder()
    val baseStrokeBuilder = if (strokeEnabled) AnnotatedString.Builder() else null
    val highlightStrokeBuilder = if (strokeEnabled) AnnotatedString.Builder() else null
    var hasBaseStroke = false
    var hasHighlightStroke = false

    fun appendSegment(
      text: String,
      isHighlighted: Boolean,
      fillStyle: SpanStyle,
      strokeFontWeight: FontWeight? = fillStyle.fontWeight,
      strokeFontSize: androidx.compose.ui.unit.TextUnit = fillStyle.fontSize
    ) {
      fillBuilder.pushStyle(fillStyle)
      fillBuilder.append(text)
      fillBuilder.pop()
      if (baseStrokeBuilder != null && highlightStrokeBuilder != null) {
        if (isHighlighted) {
          hasHighlightStroke = true
          baseStrokeBuilder.pushStyle(
            SpanStyle(color = Color.Transparent, fontWeight = strokeFontWeight, fontSize = strokeFontSize)
          )
          baseStrokeBuilder.append(text)
          baseStrokeBuilder.pop()

          highlightStrokeBuilder.pushStyle(
            SpanStyle(color = highlightStrokeColor, fontWeight = strokeFontWeight, fontSize = strokeFontSize)
          )
          highlightStrokeBuilder.append(text)
          highlightStrokeBuilder.pop()
        } else {
          hasBaseStroke = true
          baseStrokeBuilder.pushStyle(
            SpanStyle(color = baseStrokeColor, fontWeight = strokeFontWeight, fontSize = strokeFontSize)
          )
          baseStrokeBuilder.append(text)
          baseStrokeBuilder.pop()

          highlightStrokeBuilder.pushStyle(
            SpanStyle(color = Color.Transparent, fontWeight = strokeFontWeight, fontSize = strokeFontSize)
          )
          highlightStrokeBuilder.append(text)
          highlightStrokeBuilder.pop()
        }
      }
    }

    if (ls.style == LyricsAnimStyle.CLASSIC || !isCurrent) {
      val col = if (isCurrent) partColor else unsungLineColor
      appendSegment(
        text = line.text,
        isHighlighted = isCurrent,
        fillStyle = SpanStyle(color = col)
      )
    } else if (line.wordTimings.isNotEmpty()) {
      // Exact one-by-one word & character progression synchronized with WordTiming tokens
      val glowShadow = Shadow(color = partColor.copy(alpha = 0.92f), blurRadius = 18f)
      val activeEdgeColor = if (isDarkPalette) lerp(partColor, Color.White, 0.28f) else partColor

      for (wt in line.wordTimings) {
        val wordText = wt.text
        if (curSec >= wt.endSec) {
          appendSegment(
            text = wordText,
            isHighlighted = true,
            fillStyle = SpanStyle(
              color = partColor,
              fontWeight = FontWeight.ExtraBold,
              shadow = if (ls.style == LyricsAnimStyle.GLOW) glowShadow else textShadow
            )
          )
        } else if (curSec >= wt.startSec) {
          val wf = ((curSec - wt.startSec) / (wt.endSec - wt.startSec).coerceAtLeast(0.08f)).coerceIn(0f, 1f)
          val litCount = (wordText.length * wf + 0.35f).toInt().coerceIn(0, wordText.length)
          if (litCount > 0) {
            val isPop = ls.style == LyricsAnimStyle.POP
            appendSegment(
              text = wordText.substring(0, litCount),
              isHighlighted = true,
              fillStyle = SpanStyle(
                color = if (isPop || ls.style == LyricsAnimStyle.GLOW) activeEdgeColor else partColor,
                fontWeight = FontWeight.Black,
                fontSize = if (isPop) (ls.textSizeSp + 5f).sp else (ls.textSizeSp + 2.5f).sp,
                shadow = if (isPop || ls.style == LyricsAnimStyle.GLOW) glowShadow else textShadow
              )
            )
          }
          if (litCount < wordText.length) {
            appendSegment(
              text = wordText.substring(litCount),
              isHighlighted = false,
              fillStyle = SpanStyle(color = unsungWordColor, shadow = textShadow)
            )
          }
        } else {
          appendSegment(
            text = wordText,
            isHighlighted = false,
            fillStyle = SpanStyle(color = unsungWordColor, shadow = textShadow)
          )
        }
      }
    } else {
      val chars = line.text
      val spanSec = (line.endSec - line.timeSec).coerceAtLeast(0.4f)
      val progress = ((curSec - line.timeSec) / spanSec).coerceIn(0f, 1f)
      val activeCharCount = (chars.length * progress).toInt().coerceIn(0, chars.length)
      if (activeCharCount > 0) {
        appendSegment(
          text = chars.substring(0, activeCharCount),
          isHighlighted = true,
          fillStyle = SpanStyle(
            color = partColor,
            fontWeight = FontWeight.ExtraBold,
            shadow = if (ls.style == LyricsAnimStyle.GLOW) {
              Shadow(color = partColor.copy(alpha = 0.9f), blurRadius = 18f)
            } else textShadow
          )
        )
      }
      if (activeCharCount < chars.length) {
        appendSegment(
          text = chars.substring(activeCharCount),
          isHighlighted = false,
          fillStyle = SpanStyle(color = unsungWordColor, shadow = textShadow)
        )
      }
    }

    KaraokeLineRenderText(
      fillText = fillBuilder.toAnnotatedString(),
      baseStrokeText = if (hasBaseStroke) baseStrokeBuilder?.toAnnotatedString() else null,
      highlightStrokeText = if (hasHighlightStroke) highlightStrokeBuilder?.toAnnotatedString() else null
    )
  }

  val baseFontSize = (if (isCurrent) ls.textSizeSp + 2f else (ls.textSizeSp * 0.9f).coerceAtLeast(13f)).sp
  val baseFontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
  val baseLineHeight = (ls.textSizeSp * 1.36f).sp

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        scaleX = lineScale
        scaleY = lineScale
        alpha = if (isCurrent) 1f else 0.82f
      }
      .clip(RoundedCornerShape(12.dp))
      .clickable { onSeekToMs((line.timeSec * 1000f).toLong()) }
      .minimumInteractiveComponentSize()
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .testTag("lyric_line_$lineIndex"),
    horizontalAlignment = horAlign
  ) {
    if (line.label.isNotBlank()) {
      Text(
        text = line.label,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = partColor.copy(alpha = if (isCurrent) 0.94f else 0.72f),
        letterSpacing = 0.6.sp
      )
    }
    Box(modifier = Modifier.fillMaxWidth()) {
      renderText.baseStrokeText?.let { baseStrokeAnnotated ->
        Text(
          text = baseStrokeAnnotated,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = baseFontSize,
            fontWeight = baseFontWeight,
            lineHeight = baseLineHeight,
            textAlign = lineAlign,
            drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }
      renderText.highlightStrokeText?.let { highlightStrokeAnnotated ->
        Text(
          text = highlightStrokeAnnotated,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = baseFontSize,
            fontWeight = baseFontWeight,
            lineHeight = baseLineHeight,
            textAlign = lineAlign,
            drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }
      Text(
        text = renderText.fillText,
        style = TextStyle(
          fontFamily = fontFamily,
          fontSize = baseFontSize,
          fontWeight = baseFontWeight,
          lineHeight = baseLineHeight,
          textAlign = lineAlign,
          shadow = textShadow
        ),
        modifier = Modifier.fillMaxWidth()
      )
    }
  }
}

@Composable
private fun LyricsPlaybackSourceToggle(
  activeSource: PlaybackSource,
  hasMidiAttachment: Boolean,
  attachedMidiName: String,
  accent: Color,
  teal: Color,
  onAccent: Color,
  onSwitchSource: (PlaybackSource) -> Unit,
  compact: Boolean = false,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)
  ) {
    Surface(
      shape = CircleShape,
      color = Color.Black.copy(alpha = 0.36f),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
      Row(
        modifier = Modifier.padding(if (compact) 2.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        val isAudio = activeSource == PlaybackSource.AUDIO
        val isMidi = activeSource == PlaybackSource.MIDI
        val pillHPad = if (compact) 11.dp else 14.dp
        val pillVPad = if (compact) 4.dp else 6.dp
        val iconSize = if (compact) 13.dp else 14.dp
        val labelSize = if (compact) 10.5.sp else 11.5.sp

        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isAudio) accent else Color.Transparent)
            .tvFocusHighlight(shape = CircleShape)
            .clickable { onSwitchSource(PlaybackSource.AUDIO) }
            .testTag("lyrics_source_audio_button")
            .padding(horizontal = pillHPad, vertical = pillVPad),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = AppIcons.GraphicEq,
            contentDescription = "Audio playback",
            tint = if (isAudio) onAccent else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(iconSize)
          )
          Text(
            text = "Audio",
            fontSize = labelSize,
            fontWeight = FontWeight.Bold,
            color = if (isAudio) onAccent else Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false
          )
        }

        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isMidi) teal else Color.Transparent)
            .alpha(if (hasMidiAttachment || isMidi) 1f else 0.56f)
            .tvFocusHighlight(shape = CircleShape)
            .clickable { onSwitchSource(PlaybackSource.MIDI) }
            .testTag("lyrics_source_midi_button")
            .padding(horizontal = pillHPad, vertical = pillVPad),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = AppIcons.Piano,
            contentDescription = "MIDI accompaniment",
            tint = if (isMidi) Color.Black else Color.White.copy(alpha = 0.82f),
            modifier = Modifier.size(iconSize)
          )
          Text(
            text = "MIDI",
            fontSize = labelSize,
            fontWeight = FontWeight.Bold,
            color = if (isMidi) Color.Black else Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            softWrap = false
          )
        }
      }
    }

    if (activeSource == PlaybackSource.MIDI && attachedMidiName.isNotBlank()) {
      Text(
        text = "MIDI: $attachedMidiName",
        fontSize = if (compact) 9.sp else 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = teal.copy(alpha = 0.92f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .padding(horizontal = 24.dp)
          .testTag("lyrics_midi_active_name")
      )
    }
  }
}

@Composable
private fun WaveformScrubber(
  progress: Float = 0f,
  progressProvider: () -> Float = { progress },
  trackKey: String,
  accent: Color,
  teal: Color,
  barHeight: Dp = 44.dp,
  onScrubFraction: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val currentOnScrub by rememberUpdatedState(onScrubFraction)
  val currentProgressProvider by rememberUpdatedState(progressProvider)
  var dragFraction by remember { mutableStateOf<Float?>(null) }

  val playedStartColor = if (teal == DefaultTeal) Color(0xFF343BFF) else teal
  val playedMidColor = if (teal == DefaultTeal) Color(0xFF911EFF) else lerp(teal, accent, 0.5f)

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(barHeight)
      .pointerInput(Unit) {
        detectTapGestures { offset ->
          val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          dragFraction = null
          currentOnScrub(frac)
        }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            dragFraction = frac
            currentOnScrub(frac)
          },
          onDragEnd = { dragFraction = null },
          onDragCancel = { dragFraction = null },
          onHorizontalDrag = { change, _ ->
            change.consume()
            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            dragFraction = frac
            currentOnScrub(frac)
          }
        )
      }
  ) {
    val barW = with(density) { 2.1.dp.toPx() }
    val gap = with(density) { 2.25.dp.toPx() }
    val pitch = barW + gap
    val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(pitch * 16f)
    val count = ((widthPx + gap) / pitch).toInt().coerceIn(16, 160)
    val barHeights = remember(trackKey, count) { buildWaveformProfile(trackKey, count) }

    Canvas(modifier = Modifier.fillMaxSize()) {
      val displayProgress = (dragFraction ?: currentProgressProvider()).coerceIn(0f, 1f)
      val totalW = count * barW + (count - 1) * gap
      val startX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
      val midY = size.height / 2f
      val maxBarH = (size.height * 0.92f).coerceAtLeast(barW)
      val playheadX = startX + totalW * displayProgress
      val playedSpan = (playheadX - startX).coerceAtLeast(barW)

      for (i in 0 until count) {
        val amp = barHeights[i]
        val bh = max(barW, maxBarH * amp)
        val x = startX + i * pitch
        val barCenterX = x + barW / 2f
        val y = midY - bh / 2f
        val isPlayed = displayProgress > 0f && (barCenterX <= playheadX || displayProgress >= 0.999f)
        val color = if (isPlayed) {
          val localT = ((barCenterX - startX) / playedSpan).coerceIn(0f, 1f)
          if (localT < 0.5f) {
            lerp(playedStartColor, playedMidColor, localT * 2f)
          } else {
            lerp(playedMidColor, accent, (localT - 0.5f) * 2f)
          }
        } else {
          Color.White.copy(alpha = 0.90f)
        }
        drawRoundRect(
          color = color,
          topLeft = Offset(x, y),
          size = Size(barW, bh),
          cornerRadius = CornerRadius(barW / 2f, barW / 2f)
        )
      }
    }
  }
}

private fun buildWaveformProfile(seedKey: String, count: Int): FloatArray {
  val seed = seedKey.hashCode().toLong()
  var state = (seed xor 0x5DEECE66DL) and ((1L shl 48) - 1L)
  fun nextUnit(): Float {
    state = (state * 0x5DEECE66DL + 0xBL) and ((1L shl 48) - 1L)
    return ((state ushr 24).toInt() / 16777216f).coerceIn(0f, 1f)
  }

  val phaseA = nextUnit() * 6.28f
  val phaseB = nextUnit() * 6.28f
  val phaseC = nextUnit() * 6.28f

  return FloatArray(count) { i ->
    val p = i.toFloat() / (count - 1).coerceAtLeast(1)
    // Multi-phrase dynamic envelope (quiet intros, choruses, dips)
    val phrase = 0.34f + 0.66f * abs(sin(p * PI.toFloat() * 3.2f + phaseA))
    val beat = 0.25f + 0.75f * abs(sin(p * PI.toFloat() * 11.5f + phaseB))
    val micro = 0.30f + 0.70f * abs(sin(p * PI.toFloat() * 27f + phaseC))
    val rand = nextUnit()
    val raw = when {
      rand < 0.14f -> 0.03f // crisp center dot rest
      rand < 0.32f -> 0.14f + nextUnit() * 0.18f
      rand > 0.87f -> (0.76f + nextUnit() * 0.24f) * (0.65f + 0.35f * phrase)
      else -> (0.28f + 0.56f * phrase * beat * (0.55f + 0.45f * micro))
    }
    raw.coerceIn(0.03f, 1.0f)
  }
}

@Composable
private fun StageVolumeOverlay(
  visible: Boolean,
  volume: Float,
  isVolumeLocked: Boolean = false,
  onVolumeChange: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit = {},
  compact: Boolean,
  accent: Color,
  teal: Color,
  modifier: Modifier = Modifier
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
    modifier = modifier
  ) {
    VerticalVolumeSlider(
      volume = volume,
      isVolumeLocked = isVolumeLocked,
      onVolumeChange = onVolumeChange,
      onLockedVolumeAttempt = onLockedVolumeAttempt,
      compact = compact,
      accent = accent,
      teal = teal
    )
  }
}

@Composable
private fun VerticalVolumeSlider(
  volume: Float,
  isVolumeLocked: Boolean,
  onVolumeChange: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit,
  compact: Boolean,
  accent: Color,
  teal: Color,
  modifier: Modifier = Modifier
) {
  val clampedVolume = if (isVolumeLocked) 1.0f else volume.coerceIn(0f, 1f)
  val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
  val currentOnLockedAttempt by rememberUpdatedState(onLockedVolumeAttempt)
  val currentIsLocked by rememberUpdatedState(isVolumeLocked)
  var isDragging by remember { mutableStateOf(false) }
  var lastNonZeroVolume by remember { mutableFloatStateOf(1.0f) }
  if (!isVolumeLocked && clampedVolume > 0.02f) {
    lastNonZeroVolume = clampedVolume
  }

  val animatedVol by animateFloatAsState(
    targetValue = clampedVolume,
    animationSpec = spring(stiffness = 600f, dampingRatio = 0.85f),
    label = "verticalVolume"
  )
  val displayVol = if (isVolumeLocked) 1.0f else if (isDragging) clampedVolume else animatedVol
  val percentInt = (displayVol * 100).roundToInt().coerceIn(0, 100)
  val volumeLabel = stringResource(R.string.volume_slider_label)
  val muteToggleLabel = stringResource(R.string.volume_mute_toggle)

  val sliderHeight = if (compact) 118.dp else 150.dp

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    AnimatedVisibility(
      visible = isDragging,
      enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.88f, animationSpec = tween(120)),
      exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.88f, animationSpec = tween(160))
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, if (isVolumeLocked) teal.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.24f))
      ) {
        Text(
          text = if (isVolumeLocked) "100% DAC" else "$percentInt%",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (isVolumeLocked) teal else Color.White,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
      }
    }

    Box(
      modifier = Modifier
        .width(48.dp)
        .height(sliderHeight)
        .semantics {
          contentDescription = volumeLabel
          stateDescription = if (isVolumeLocked) "100% DAC locked" else "$percentInt%"
        }
        .testTag("fs_vertical_volume_slider"),
      contentAlignment = Alignment.Center
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = 6.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .pointerInput(Unit) {
              detectTapGestures { offset ->
                if (currentIsLocked) {
                  currentOnLockedAttempt()
                  return@detectTapGestures
                }
                val padPx = 6.dp.toPx()
                val usableH = (size.height.toFloat() - padPx * 2f).coerceAtLeast(1f)
                val next = (1f - ((offset.y - padPx) / usableH)).coerceIn(0f, 1f)
                currentOnVolumeChange(next)
              }
            }
            .pointerInput(Unit) {
              detectVerticalDragGestures(
                onDragStart = { offset ->
                  isDragging = true
                  if (currentIsLocked) {
                    currentOnLockedAttempt()
                    return@detectVerticalDragGestures
                  }
                  val padPx = 6.dp.toPx()
                  val usableH = (size.height.toFloat() - padPx * 2f).coerceAtLeast(1f)
                  val next = (1f - ((offset.y - padPx) / usableH)).coerceIn(0f, 1f)
                  currentOnVolumeChange(next)
                },
                onDragEnd = { isDragging = false },
                onDragCancel = { isDragging = false },
                onVerticalDrag = { change, _ ->
                  change.consume()
                  if (currentIsLocked) return@detectVerticalDragGestures
                  val padPx = 6.dp.toPx()
                  val usableH = (size.height.toFloat() - padPx * 2f).coerceAtLeast(1f)
                  val next = (1f - ((change.position.y - padPx) / usableH)).coerceIn(0f, 1f)
                  currentOnVolumeChange(next)
                }
              )
            },
          contentAlignment = Alignment.Center
        ) {
          Canvas(
            modifier = Modifier
              .fillMaxSize()
              .padding(vertical = 6.dp)
          ) {
            val trackW = 6.dp.toPx()
            val trackH = size.height.coerceAtLeast(1f)
            val left = (size.width - trackW) / 2f
            val radius = trackW / 2f

            // Inactive vertical rail
            drawRoundRect(
              color = Color.White.copy(alpha = 0.28f),
              topLeft = Offset(left, 0f),
              size = Size(trackW, trackH),
              cornerRadius = CornerRadius(radius, radius)
            )

            // Active gradient fill from bottom up
            val fillH = (trackH * displayVol).coerceIn(0f, trackH)
            val thumbY = (trackH - fillH).coerceIn(0f, trackH)
            if (fillH > 0.5f) {
              drawRoundRect(
                brush = Brush.verticalGradient(
                  colors = listOf(teal, accent),
                  startY = thumbY,
                  endY = trackH
                ),
                topLeft = Offset(left, thumbY),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(radius, radius)
              )
            }

            // Thumb indicator
            val thumbCenter = Offset(size.width / 2f, thumbY)
            val glowRadius = (if (isDragging) 11.dp else 8.dp).toPx()
            val thumbRadius = (if (isDragging) 6.5.dp else 5.dp).toPx()
            drawCircle(
              color = accent.copy(alpha = if (isDragging) 0.45f else 0.28f),
              radius = glowRadius,
              center = thumbCenter
            )
            drawCircle(
              color = Color.White,
              radius = thumbRadius,
              center = thumbCenter
            )
          }
        }

        Box(
          modifier = Modifier
            .size(width = 48.dp, height = if (compact) 30.dp else 34.dp)
            .clip(CircleShape)
            .clickable {
              if (currentIsLocked) {
                currentOnLockedAttempt()
              } else if (clampedVolume > 0.01f) {
                currentOnVolumeChange(0f)
              } else {
                currentOnVolumeChange(lastNonZeroVolume.coerceIn(0.2f, 1f))
              }
            }
            .testTag("fs_volume_mute_button"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = when {
              isVolumeLocked -> AppIcons.Usb
              displayVol <= 0.01f -> AppIcons.VolumeOff
              displayVol < 0.5f -> AppIcons.VolumeDown
              else -> AppIcons.VolumeUp
            },
            contentDescription = if (isVolumeLocked) "Volume locked at 100% for Bit-Perfect USB DAC" else muteToggleLabel,
            tint = when {
              isVolumeLocked -> teal
              displayVol <= 0.01f -> Color.White.copy(alpha = 0.55f)
              else -> Color.White.copy(alpha = 0.92f)
            },
            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
          )
        }
      }
    }
  }
}

internal fun findActiveLyricIndex(lyrics: List<LyricLine>, curSec: Float): Int {
  if (lyrics.isEmpty()) return 0
  var low = 0
  var high = lyrics.lastIndex
  var ans = -1
  while (low <= high) {
    val mid = (low + high) ushr 1
    if (curSec >= lyrics[mid].timeSec) {
      ans = mid
      low = mid + 1
    } else {
      high = mid - 1
    }
  }
  return if (ans < 0) 0 else ans
}

