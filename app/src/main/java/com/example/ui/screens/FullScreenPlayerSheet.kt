package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.model.NowPlayingLayout
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.RepeatMode
import com.example.model.ThemeConfig
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.player.SpectrumFrame
import com.example.ui.components.BackgroundVideoPlayer
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalAsyncImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.NowPlayingKaraokeRibbon
import com.example.ui.components.VinylTurntableStage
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
import com.example.util.LyricsOffsetMath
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FullScreenPlayerSheet(
  track: Track?,
  prevTrack: Track? = null,
  nextTrack: Track? = null,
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
  onSwipePrev: () -> Unit = onPrev,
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
  onSwitchNowPlayingLayout: () -> Unit = {},
  lyricsOffsetMs: Long = 0L,
  onOpenAlbum: () -> Unit = {},
  onOpenArtist: () -> Unit = {},
  onOpenSongInfo: () -> Unit = {},
  onOpenLyricsOffset: () -> Unit = {},
  onCopyLog: () -> Unit = {},
  onRequestRemoveFromLibrary: () -> Unit = {},
  onRequestDeleteFromDevice: () -> Unit = {},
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
  val backdropRevealAlpha = if (isSplitPane) 1f else easeOutCubic((expandP / 0.64f).coerceIn(0f, 1f))
  val vinylRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.06f) / 0.64f).coerceIn(0f, 1f))
  val topBarRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.12f) / 0.58f).coerceIn(0f, 1f))
  val metadataRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.16f) / 0.54f).coerceIn(0f, 1f))
  val controlsRevealProgress = if (isSplitPane) 1f else easeOutCubic(((expandP - 0.22f) / 0.58f).coerceIn(0f, 1f))

  val sharedTransition = LocalSharedArtworkTransition.current
  var showMoreMenu by remember { mutableStateOf(false) }
  var landscapePlayerControlsHidden by remember { mutableStateOf(true) }
  var kineticSpotCenterInRoot by remember { mutableStateOf<Offset?>(null) }
  var kineticLyricsSizePx by remember { mutableStateOf(IntSize.Zero) }
  var veilOriginInRoot by remember { mutableStateOf(Offset.Zero) }

  val tabs = PlayerSheetTab.entries
  val tabCount = tabs.size

  val playerPagerState = rememberPagerState(
    initialPage = tabs.indexOf(activeTab).coerceAtLeast(0),
    pageCount = { tabCount }
  )

  LaunchedEffect(activeTab) {
    val targetIdx = tabs.indexOf(activeTab).coerceAtLeast(0)
    if (playerPagerState.currentPage != targetIdx) {
      playerPagerState.scrollToPage(targetIdx)
    }
  }

  LaunchedEffect(playerPagerState.currentPage) {
    val targetTab = tabs[playerPagerState.currentPage.coerceIn(0, tabCount - 1)]
    if (targetTab != activeTab) {
      onSelectTab(targetTab)
    }
  }

  LaunchedEffect(activeTab, settings.nowPlayingLayout, isLandscape, isSplitPane) {
    showMoreMenu = false
    if (!isSplitPane) {
      sharedTransition?.resetTargetBoundsIfLayoutChanged(settings.nowPlayingLayout, isLandscape)
    }
  }

  LaunchedEffect(playerPagerState.isScrollInProgress) {
    if (playerPagerState.isScrollInProgress) {
      showMoreMenu = false
    }
  }

  // Always show local/cached artwork on the vinyl immediately; defer uncached remote artwork fetches until audio starts
  val isRemoteCoverArt = track?.artworkPath?.let {
    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
  } == true
  val deferUncachedRemoteArtwork = isRemoteCoverArt &&
    playbackState.isBuffering &&
    !playbackState.hasAudioStarted &&
    !playbackState.isPlaying &&
    playbackState.currentPositionMs == 0L
  val effectiveArtworkPath = track?.artworkPath

  val backdropSuppressed = (isSplitPane || isLandscape) && !themeConfig.showBgInLandscape
  val bgImageModel by produceState<Any?>(
    initialValue = if (backdropSuppressed) null else R.drawable.default_bg_wallpaper,
    themeConfig.customBgPath,
    themeConfig.customBgVideoPath,
    themeConfig.useCoverBg,
    backdropSuppressed,
    effectiveArtworkPath,
    deferUncachedRemoteArtwork
  ) {
    value = if (backdropSuppressed) {
      null
    } else {
      withContext(Dispatchers.IO) {
        val artPath = if (deferUncachedRemoteArtwork) null else effectiveArtworkPath
        when {
          themeConfig.useCoverBg && !artPath.isNullOrBlank() ->
            if (artPath.startsWith("http://", ignoreCase = true) ||
              artPath.startsWith("https://", ignoreCase = true) ||
              artPath.startsWith("msthumb://", ignoreCase = true) ||
              artPath.startsWith("content://", ignoreCase = true) ||
              artPath.startsWith("file://", ignoreCase = true) ||
              artPath.startsWith("android.resource://", ignoreCase = true)
            ) {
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

  val rawLyricsClockSecState = rememberSmoothPlaybackSecState(
    positionMsProvider = positionMsProvider,
    isPlaying = playbackState.isPlaying && (
      activeTab == PlayerSheetTab.LYRICS ||
        (activeTab == PlayerSheetTab.NOW_PLAYING && lyrics.isNotEmpty())
      ),
    playbackSpeed = playbackState.playbackSpeed
  )
  val lyricsClockSecState = remember(rawLyricsClockSecState, lyricsOffsetMs) {
    derivedStateOf {
      LyricsOffsetMath.applyOffsetSec(rawLyricsClockSecState.value, lyricsOffsetMs)
    }
  }
  val onSeekFromLyricsLineMs: (Long) -> Unit = remember(onSeekTo, lyricsOffsetMs) {
    { lineMs ->
      onSeekTo(LyricsOffsetMath.computeLineSeekTargetMs(lineMs / 1000f, lyricsOffsetMs))
    }
  }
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

  // Dedicated wallpaper resolver for the Lyrics tab (always displays wallpaper on Lyrics tab)
  val lyricsWallpaperImageModel by produceState<Any?>(
    initialValue = R.drawable.default_bg_wallpaper,
    themeConfig.customBgPath,
    themeConfig.customBgVideoPath
  ) {
    value = withContext(Dispatchers.IO) {
      when {
        themeConfig.customBgVideoPath.isNotBlank() && File(themeConfig.customBgVideoPath).exists() -> null
        themeConfig.customBgPath.isNotBlank() ->
          File(themeConfig.customBgPath).takeIf { it.exists() } ?: R.drawable.default_bg_wallpaper
        else -> R.drawable.default_bg_wallpaper
      }
    }
  }
  val lyricsWallpaperVideoFile by produceState<File?>(
    initialValue = null,
    themeConfig.customBgVideoPath
  ) {
    value = withContext(Dispatchers.IO) {
      if (themeConfig.customBgVideoPath.isNotBlank()) {
        File(themeConfig.customBgVideoPath).takeIf { it.exists() }
      } else {
        null
      }
    }
  }
  val lyricsWallpaperAlpha by animateFloatAsState(
    targetValue = if (activeTab == PlayerSheetTab.LYRICS) 1f else 0f,
    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
    label = "lyricsWallpaperAlpha"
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
          intensityAlpha = 0.68f,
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

    // Wallpaper background displayed behind the Lyrics tab across portrait, landscape, and split-pane
    if (lyricsWallpaperAlpha > 0.005f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = lyricsWallpaperAlpha * backdropRevealAlpha }
      ) {
        if (lyricsWallpaperImageModel != null) {
          LocalAsyncImage(
            model = lyricsWallpaperImageModel,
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
          val activeLyricsVideo = lyricsWallpaperVideoFile
          if (activeLyricsVideo != null && isBackdropVideoVisible) {
            BackgroundVideoPlayer(
              videoFile = activeLyricsVideo,
              isPlayingAllowed = true,
              blurDp = themeConfig.bgBlurDp,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
        // Subtle ambient tint + legibility dim over wallpaper so synced lyrics remain sharp
        DynamicAmbientBackdropLayer(
          ambientPalette = ambientPalette,
          intensityAlpha = 0.30f,
          drawOpaqueBase = false,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to Color.Black.copy(alpha = maxOf(0.46f, themeConfig.bgDimAlpha)),
                  0.5f to Color.Black.copy(alpha = maxOf(0.36f, themeConfig.bgDimAlpha * 0.85f)),
                  1.0f to Color.Black.copy(alpha = maxOf(0.56f, themeConfig.bgDimAlpha))
                )
              )
            )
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

    val cutoutSides = if (isSplitPane) WindowInsetsSides.End else WindowInsetsSides.Horizontal
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val landscapeMode = isLandscape || maxWidth > maxHeight
      val isCompactHeight = maxHeight < 560.dp || (isSplitPane && maxHeight < 640.dp)
      val isPortraitRechord = !landscapeMode && !isSplitPane
      val isLandscapeRechord = landscapeMode && !isSplitPane
      val sidePadDp = if (isCompactHeight) 14.dp else 18.dp
      var topBarHeightPx by remember { mutableIntStateOf(0) }
      val topBarHeightDp = with(density) { topBarHeightPx.toDp() }

      LaunchedEffect(landscapeMode) {
        landscapePlayerControlsHidden = landscapeMode
      }

      if (isPortraitRechord && settings.nowPlayingLayout == NowPlayingLayout.CURVED_COVER) {
        val portraitAudioOutputLabel = rememberAudioOutputDeviceLabel(bitPerfectStatus)
        HorizontalPager(
          state = playerPagerState,
          beyondViewportPageCount = 1,
          userScrollEnabled = activeTab != PlayerSheetTab.NOW_PLAYING,
          modifier = Modifier.fillMaxSize()
        ) { pageIdx ->
          val pageTab = tabs[pageIdx.coerceIn(0, tabCount - 1)]
          Box(modifier = Modifier.fillMaxSize()) {
            when (pageTab) {
              PlayerSheetTab.NOW_PLAYING -> {
                val isTargetPage = playerPagerState.currentPage == pageIdx
                val handoffHeroAlpha = when {
                  !sharedTransitionActive -> vinylRevealProgress
                  !isTargetPage -> 1f
                  expandP >= 0.99f -> 1f
                  expandP <= 0.88f -> 0f
                  else -> ((expandP - 0.88f) / 0.11f).coerceIn(0f, 1f)
                }
                CurvedCoverPortraitStage(
                  track = track,
                  playbackState = playbackState,
                  positionMsProvider = positionMsProvider,
                  deferUncachedRemoteArtwork = deferUncachedRemoteArtwork,
                  lyrics = lyrics,
                  lyricsClockSecState = lyricsClockSecState,
                  lyricsMeta = lyricsMeta,
                  bitPerfectStatus = bitPerfectStatus,
                  voiceState = voiceState,
                  isFavorite = isFavorite,
                  compact = isCompactHeight,
                  sidePadDp = sidePadDp,
                  settings = settings,
                  ambientPalette = ambientPalette,
                  artworkRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                  centerLabelAlpha = handoffHeroAlpha,
                  metadataRevealProgress = metadataRevealProgress,
                  controlsRevealProgress = controlsRevealProgress,
                  topBarRevealProgress = topBarRevealProgress,
                  reportSharedLabelBounds = isTargetPage,
                  isStageVisible = isTargetPage,
                  showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.NOW_PLAYING && isTargetPage && !playerPagerState.isScrollInProgress,
                  onShowMoreMenuChange = { showMoreMenu = it },
                  onClose = onClose,
                  onMicTap = onMicTap,
                  onTogglePlayPause = onTogglePlayPause,
                  onPrev = onPrev,
                  onSwipePrev = onSwipePrev,
                  onNext = onNext,
                  onSeekTo = onSeekTo,
                  onSetVolume = onSetVolume,
                  onLockedVolumeAttempt = onLockedVolumeAttempt,
                  onToggleFavorite = onToggleFavorite,
                  onToggleShuffle = onToggleShuffle,
                  onEditTrack = onEditTrack,
                  onEditLyrics = onEditLyrics,
                  onOpenLyricsProvider = onOpenLyricsProvider,
                  onImportLrc = onImportLrc,
                  onAddToPlaylist = onAddToPlaylist,
                  onOpenSleepTimer = onOpenSleepTimer,
                  onOpenSettings = onOpenSettings,
                  onOpenAudioSettings = onOpenAudioSettings,
                  onSwitchLayout = onSwitchNowPlayingLayout,
                  onSelectTab = onSelectTab,
                  lyricsOffsetMs = lyricsOffsetMs,
                  onOpenAlbum = onOpenAlbum,
                  onOpenArtist = onOpenArtist,
                  onOpenSongInfo = onOpenSongInfo,
                  onOpenLyricsOffset = onOpenLyricsOffset,
                  onCopyLog = onCopyLog,
                  onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                  onRequestDeleteFromDevice = onRequestDeleteFromDevice
                )
              }

              PlayerSheetTab.LYRICS -> {
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                    .padding(
                      start = sidePadDp,
                      end = sidePadDp,
                      top = if (isCompactHeight) 2.dp else 4.dp,
                      bottom = if (isCompactHeight) 4.dp else 6.dp
                    ),
                  verticalArrangement = Arrangement.SpaceBetween,
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  FullScreenTopBar(
                    track = track,
                    activeTab = PlayerSheetTab.LYRICS,
                    isSplitPane = false,
                    isLandscape = false,
                    compact = isCompactHeight,
                    showMoreButtonInTopBar = true,
                    reserveTopRightTonearmSpace = false,
                    activeSource = playbackState.activeSource,
                    hasMidiAttachment = playbackState.hasMidiAttachment,
                    attachedMidiName = playbackState.attachedMidiName,
                    bitPerfectStatus = bitPerfectStatus,
                    voiceState = voiceState,
                    onMicTap = onMicTap,
                    onSwitchSource = onSwitchPlaybackSource,
                    showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.LYRICS && playerPagerState.currentPage == pageIdx && !playerPagerState.isScrollInProgress,
                    onShowMoreMenuChange = { showMoreMenu = it },
                    onClose = onClose,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onEditTrack = onEditTrack,
                    onEditLyrics = onEditLyrics,
                    onOpenLyricsProvider = onOpenLyricsProvider,
                    onImportLrc = onImportLrc,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenSettings = onOpenSettings,
                    onOpenAudioSettings = onOpenAudioSettings,
                    lyricsOffsetMs = lyricsOffsetMs,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenSongInfo = onOpenSongInfo,
                    onOpenLyricsOffset = onOpenLyricsOffset,
                    onCopyLog = onCopyLog,
                    onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                    onRequestDeleteFromDevice = onRequestDeleteFromDevice,
                    currentLayout = settings.nowPlayingLayout,
                    onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
                  )
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxWidth()
                      .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    KaraokeLyricsStage(
                      lyrics = lyrics,
                      curSecState = lyricsClockSecState,
                      activeSource = playbackState.activeSource,
                      hasMidiAttachment = playbackState.hasMidiAttachment,
                      attachedMidiName = playbackState.attachedMidiName,
                      showSourceToggle = true,
                      isLandscape = false,
                      isSplitPane = false,
                      settings = settings,
                      precomputedKineticBeats = kineticBeats,
                      onKineticBoundsPositioned = { centerInRoot, sizePx ->
                        if (playerPagerState.currentPage == pageIdx) {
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
                      onSeekToMs = onSeekFromLyricsLineMs,
                      lyricsMeta = lyricsMeta,
                      onOpenLyricsProvider = onOpenLyricsProvider
                    )
                  }
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    LandscapeBottomTabIconRow(
                      activeTab = activeTab,
                      onSelectTab = onSelectTab,
                      modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                      text = portraitAudioOutputLabel,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      color = Color.White.copy(alpha = 0.54f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }

              PlayerSheetTab.SHUFFLE -> {
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                    .padding(
                      start = sidePadDp,
                      end = sidePadDp,
                      top = if (isCompactHeight) 2.dp else 4.dp,
                      bottom = if (isCompactHeight) 4.dp else 6.dp
                    ),
                  verticalArrangement = Arrangement.SpaceBetween,
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  FullScreenTopBar(
                    track = track,
                    activeTab = PlayerSheetTab.SHUFFLE,
                    isSplitPane = false,
                    isLandscape = false,
                    compact = isCompactHeight,
                    showMoreButtonInTopBar = true,
                    reserveTopRightTonearmSpace = false,
                    activeSource = playbackState.activeSource,
                    hasMidiAttachment = playbackState.hasMidiAttachment,
                    attachedMidiName = playbackState.attachedMidiName,
                    bitPerfectStatus = bitPerfectStatus,
                    voiceState = voiceState,
                    onMicTap = onMicTap,
                    onSwitchSource = onSwitchPlaybackSource,
                    showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.SHUFFLE && playerPagerState.currentPage == pageIdx && !playerPagerState.isScrollInProgress,
                    onShowMoreMenuChange = { showMoreMenu = it },
                    onClose = onClose,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onEditTrack = onEditTrack,
                    onEditLyrics = onEditLyrics,
                    onOpenLyricsProvider = onOpenLyricsProvider,
                    onImportLrc = onImportLrc,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenSettings = onOpenSettings,
                    onOpenAudioSettings = onOpenAudioSettings,
                    lyricsOffsetMs = lyricsOffsetMs,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenSongInfo = onOpenSongInfo,
                    onOpenLyricsOffset = onOpenLyricsOffset,
                    onCopyLog = onCopyLog,
                    onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                    onRequestDeleteFromDevice = onRequestDeleteFromDevice,
                    currentLayout = settings.nowPlayingLayout,
                    onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
                  )
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxWidth()
                      .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                  ) {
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
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    LandscapeBottomTabIconRow(
                      activeTab = activeTab,
                      onSelectTab = onSelectTab,
                      modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                      text = portraitAudioOutputLabel,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      color = Color.White.copy(alpha = 0.54f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }
        }
      } else if (isPortraitRechord) {
        Box(modifier = Modifier.fillMaxSize()) {
          Column(modifier = Modifier.fillMaxSize()) {
            // Full-bleed stage starting at y = 0 (behind the status bar)
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
            ) {
              HorizontalPager(
                state = playerPagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = activeTab != PlayerSheetTab.NOW_PLAYING,
                modifier = Modifier.fillMaxSize()
              ) { pageIdx ->
                val pageTab = tabs[pageIdx.coerceIn(0, tabCount - 1)]

                Box(modifier = Modifier.fillMaxSize()) {
                  when (pageTab) {
                    PlayerSheetTab.NOW_PLAYING -> {
                      val isTargetPage = playerPagerState.currentPage == pageIdx
                      val handoffLabelAlpha = when {
                        !sharedTransitionActive -> vinylRevealProgress
                        !isTargetPage -> 1f
                        expandP >= 0.99f -> 1f
                        expandP <= 0.88f -> 0f
                        else -> ((expandP - 0.88f) / 0.11f).coerceIn(0f, 1f)
                      }
                      VinylTurntableStage(
                        track = track,
                        prevTrack = prevTrack,
                        nextTrack = nextTrack ?: upNextTracks.firstOrNull(),
                        durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L,
                        positionMsProvider = positionMsProvider,
                        hasAudioStarted = playbackState.hasAudioStarted,
                        canLoadArtwork = true,
                        artworkCacheOnly = deferUncachedRemoteArtwork,
                        isPlaying = playbackState.isPlaying,
                        bassEnergyProvider = { spectrumProvider().bassEnergy },
                        isCompactHeight = isCompactHeight,
                        fullBleedPortrait = true,
                        statusBarTopDp = statusBarTopDp,
                        settings = settings,
                        ambientPalette = ambientPalette,
                        platterRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                        centerLabelAlpha = handoffLabelAlpha,
                        reportSharedLabelBounds = isTargetPage,
                        isStageVisible = isTargetPage,
                        onSeekToMs = onSeekTo,
                        onSwipeNext = onNext,
                        onSwipePrev = onSwipePrev
                      )
                    }

                    PlayerSheetTab.LYRICS -> {
                      Box(
                        modifier = Modifier
                          .fillMaxSize()
                          .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                          .padding(
                            top = statusBarTopDp + topBarHeightDp + if (isCompactHeight) 6.dp else 10.dp,
                            start = sidePadDp,
                            end = sidePadDp,
                            bottom = if (isCompactHeight) 2.dp else 6.dp
                          ),
                        contentAlignment = Alignment.Center
                      ) {
                        KaraokeLyricsStage(
                          lyrics = lyrics,
                          curSecState = lyricsClockSecState,
                          activeSource = playbackState.activeSource,
                          hasMidiAttachment = playbackState.hasMidiAttachment,
                          attachedMidiName = playbackState.attachedMidiName,
                          showSourceToggle = true,
                          isLandscape = false,
                          isSplitPane = false,
                          settings = settings,
                          precomputedKineticBeats = kineticBeats,
                          onKineticBoundsPositioned = { centerInRoot, sizePx ->
                            if (playerPagerState.currentPage == pageIdx) {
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
                          onSeekToMs = onSeekFromLyricsLineMs,
                          lyricsMeta = lyricsMeta,
                          onOpenLyricsProvider = onOpenLyricsProvider
                        )
                      }
                    }

                    PlayerSheetTab.SHUFFLE -> {
                      Box(
                        modifier = Modifier
                          .fillMaxSize()
                          .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                          .padding(
                            top = statusBarTopDp + topBarHeightDp + if (isCompactHeight) 6.dp else 10.dp,
                            start = sidePadDp,
                            end = sidePadDp,
                            bottom = if (isCompactHeight) 2.dp else 6.dp
                          ),
                        contentAlignment = Alignment.Center
                      ) {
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
              }

              // Bottom-left voice mic button above controls
              Box(
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                  .padding(horizontal = sidePadDp)
                  .widthIn(max = 500.dp)
                  .fillMaxWidth()
                  .padding(bottom = if (isCompactHeight) 4.dp else 8.dp)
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

              // Bottom-right More menu on Now Playing (keeping top-right tonearm unobstructed)
              if (activeTab == PlayerSheetTab.NOW_PLAYING) {
                Box(
                  modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                    .padding(end = sidePadDp, bottom = if (isCompactHeight) 4.dp else 8.dp)
                    .graphicsLayer {
                      alpha = controlsRevealProgress
                      translationY = (1f - controlsRevealProgress) * 20.dp.toPx()
                    },
                  contentAlignment = Alignment.BottomEnd
                ) {
                  FullScreenMoreMenuButton(
                    track = track,
                    compact = isCompactHeight,
                    showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.NOW_PLAYING && !playerPagerState.isScrollInProgress,
                    onShowMoreMenuChange = { showMoreMenu = it },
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
                    onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
                  )
                }
              }
            }

            // Bottom metadata, volume slider, and transport controls
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                .padding(
                  start = sidePadDp,
                  end = sidePadDp,
                  bottom = if (isCompactHeight) 4.dp else 8.dp
                )
                .graphicsLayer {
                  alpha = controlsRevealProgress
                  translationY = (1f - controlsRevealProgress) * 34.dp.toPx()
                },
              contentAlignment = Alignment.Center
            ) {
              CompactPlayerControlsDeck(
                track = track,
                playbackState = playbackState,
                lyrics = lyrics,
                lyricsClockSecState = lyricsClockSecState,
                lyricsMeta = lyricsMeta,
                lyricsSettings = settings.lyrics,
                bassEnergyProvider = { spectrumProvider().bassEnergy },
                isFavorite = isFavorite,
                activeTab = activeTab,
                metadataRevealProgress = metadataRevealProgress,
                compact = isCompactHeight,
                isLandscape = false,
                playerControlsHidden = false,
                isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
                onAddToPlaylist = onAddToPlaylist,
                onToggleFavorite = onToggleFavorite,
                onSetVolume = onSetVolume,
                onLockedVolumeAttempt = onLockedVolumeAttempt,
                onSeekBy = onSeekBy,
                onTogglePlayPause = onTogglePlayPause,
                onPrev = onPrev,
                onNext = onNext,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onSelectTab = { tab ->
                  if (tab == activeTab) {
                    val wantedIdx = tabs.indexOf(tab).coerceAtLeast(0)
                    if (playerPagerState.currentPage != wantedIdx) {
                      scope.launch { playerPagerState.scrollToPage(wantedIdx) }
                    }
                  } else {
                    onSelectTab(tab)
                  }
                },
                modifier = Modifier.widthIn(max = 500.dp)
              )
            }
          }

          // Floating Top Bar inside status bar insets (omits top-right More icon on NOW_PLAYING so tonearm & counterweight shine cleanly)
          Box(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .statusBarsPadding()
              .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
              .padding(
                start = sidePadDp,
                end = sidePadDp,
                top = if (isCompactHeight) 2.dp else 4.dp
              )
              .onSizeChanged { if (it.height != topBarHeightPx) topBarHeightPx = it.height }
              .graphicsLayer {
                alpha = topBarRevealProgress
                translationY = -(1f - topBarRevealProgress) * 24.dp.toPx()
              }
          ) {
            FullScreenTopBar(
              track = track,
              activeTab = activeTab,
              isSplitPane = false,
              isLandscape = false,
              compact = isCompactHeight,
              showMoreButtonInTopBar = activeTab != PlayerSheetTab.NOW_PLAYING,
              reserveTopRightTonearmSpace = activeTab == PlayerSheetTab.NOW_PLAYING,
              activeSource = playbackState.activeSource,
              hasMidiAttachment = playbackState.hasMidiAttachment,
              attachedMidiName = playbackState.attachedMidiName,
              bitPerfectStatus = bitPerfectStatus,
              voiceState = voiceState,
              onMicTap = onMicTap,
              onSwitchSource = onSwitchPlaybackSource,
              showMoreMenu = showMoreMenu && activeTab != PlayerSheetTab.NOW_PLAYING && !playerPagerState.isScrollInProgress,
              onShowMoreMenuChange = { showMoreMenu = it },
              onClose = onClose,
              onOpenSleepTimer = onOpenSleepTimer,
              onEditTrack = onEditTrack,
              onEditLyrics = onEditLyrics,
              onOpenLyricsProvider = onOpenLyricsProvider,
              onImportLrc = onImportLrc,
              onAddToPlaylist = onAddToPlaylist,
              onOpenSettings = onOpenSettings,
              onOpenAudioSettings = onOpenAudioSettings,
              lyricsOffsetMs = lyricsOffsetMs,
              onOpenAlbum = onOpenAlbum,
              onOpenArtist = onOpenArtist,
              onOpenSongInfo = onOpenSongInfo,
              onOpenLyricsOffset = onOpenLyricsOffset,
              onCopyLog = onCopyLog,
              onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
              onRequestDeleteFromDevice = onRequestDeleteFromDevice,
              currentLayout = settings.nowPlayingLayout,
              onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
            )
          }
        }
      } else if (isLandscapeRechord) {
        Box(modifier = Modifier.fillMaxSize()) {
          HorizontalPager(
            state = playerPagerState,
            beyondViewportPageCount = 1,
            userScrollEnabled = activeTab != PlayerSheetTab.NOW_PLAYING,
            modifier = Modifier.fillMaxSize()
          ) { pageIdx ->
            val pageTab = tabs[pageIdx.coerceIn(0, tabCount - 1)]
            Box(modifier = Modifier.fillMaxSize()) {
              when (pageTab) {
                PlayerSheetTab.NOW_PLAYING -> {
                  val isTargetPage = playerPagerState.currentPage == pageIdx
                  val handoffLabelAlpha = when {
                    !sharedTransitionActive -> vinylRevealProgress
                    !isTargetPage -> 1f
                    expandP >= 0.99f -> 1f
                    expandP <= 0.88f -> 0f
                    else -> ((expandP - 0.88f) / 0.11f).coerceIn(0f, 1f)
                  }
                  if (settings.nowPlayingLayout == NowPlayingLayout.CURVED_COVER) {
                    CurvedCoverLandscapeStage(
                      track = track,
                      playbackState = playbackState,
                      positionMsProvider = positionMsProvider,
                      deferUncachedRemoteArtwork = deferUncachedRemoteArtwork,
                      lyrics = lyrics,
                      lyricsClockSecState = lyricsClockSecState,
                      lyricsMeta = lyricsMeta,
                      bitPerfectStatus = bitPerfectStatus,
                      voiceState = voiceState,
                      isFavorite = isFavorite,
                      compact = isCompactHeight,
                      sidePadDp = sidePadDp,
                      settings = settings,
                      ambientPalette = ambientPalette,
                      artworkRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                      centerLabelAlpha = handoffLabelAlpha,
                      metadataRevealProgress = metadataRevealProgress,
                      controlsRevealProgress = controlsRevealProgress,
                      topBarRevealProgress = topBarRevealProgress,
                      reportSharedLabelBounds = isTargetPage,
                      isStageVisible = isTargetPage,
                      showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.NOW_PLAYING && isTargetPage && !playerPagerState.isScrollInProgress,
                      onShowMoreMenuChange = { showMoreMenu = it },
                      onClose = onClose,
                      onMicTap = onMicTap,
                      onTogglePlayPause = onTogglePlayPause,
                      onPrev = onPrev,
                      onSwipePrev = onSwipePrev,
                      onNext = onNext,
                      onSeekTo = onSeekTo,
                      onSetVolume = onSetVolume,
                      onLockedVolumeAttempt = onLockedVolumeAttempt,
                      onToggleFavorite = onToggleFavorite,
                      onToggleShuffle = onToggleShuffle,
                      onEditTrack = onEditTrack,
                      onEditLyrics = onEditLyrics,
                      onOpenLyricsProvider = onOpenLyricsProvider,
                      onImportLrc = onImportLrc,
                      onAddToPlaylist = onAddToPlaylist,
                      onOpenSleepTimer = onOpenSleepTimer,
                      onOpenSettings = onOpenSettings,
                      onOpenAudioSettings = onOpenAudioSettings,
                      onSwitchLayout = onSwitchNowPlayingLayout,
                      onSelectTab = onSelectTab,
                      lyricsOffsetMs = lyricsOffsetMs,
                      onOpenAlbum = onOpenAlbum,
                      onOpenArtist = onOpenArtist,
                      onOpenSongInfo = onOpenSongInfo,
                      onOpenLyricsOffset = onOpenLyricsOffset,
                      onCopyLog = onCopyLog,
                      onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                      onRequestDeleteFromDevice = onRequestDeleteFromDevice
                    )
                  } else {
                    LandscapeNowPlayingRechordStage(
                      track = track,
                      prevTrack = prevTrack,
                      nextTrack = nextTrack ?: upNextTracks.firstOrNull(),
                      playbackState = playbackState,
                      positionMsProvider = positionMsProvider,
                      deferUncachedRemoteArtwork = deferUncachedRemoteArtwork,
                      bassEnergyProvider = { spectrumProvider().bassEnergy },
                      lyrics = lyrics,
                      lyricsClockSecState = lyricsClockSecState,
                      lyricsMeta = lyricsMeta,
                      bitPerfectStatus = bitPerfectStatus,
                      voiceState = voiceState,
                      isFavorite = isFavorite,
                      compact = isCompactHeight,
                      statusBarTopDp = statusBarTopDp,
                      sidePadDp = sidePadDp,
                      settings = settings,
                      ambientPalette = ambientPalette,
                      vinylRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                      centerLabelAlpha = handoffLabelAlpha,
                      metadataRevealProgress = metadataRevealProgress,
                      controlsRevealProgress = controlsRevealProgress,
                      topBarRevealProgress = topBarRevealProgress,
                      reportSharedLabelBounds = isTargetPage,
                      isStageVisible = isTargetPage,
                      showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.NOW_PLAYING && isTargetPage && !playerPagerState.isScrollInProgress,
                      onShowMoreMenuChange = { showMoreMenu = it },
                      onClose = onClose,
                      onMicTap = onMicTap,
                      onTogglePlayPause = onTogglePlayPause,
                      onPrev = onPrev,
                      onSwipePrev = onSwipePrev,
                      onNext = onNext,
                      onSeekTo = onSeekTo,
                      onSetVolume = onSetVolume,
                      onLockedVolumeAttempt = onLockedVolumeAttempt,
                      onToggleFavorite = onToggleFavorite,
                      onToggleShuffle = onToggleShuffle,
                      onEditTrack = onEditTrack,
                      onEditLyrics = onEditLyrics,
                      onOpenLyricsProvider = onOpenLyricsProvider,
                      onImportLrc = onImportLrc,
                      onAddToPlaylist = onAddToPlaylist,
                      onOpenSleepTimer = onOpenSleepTimer,
                      onOpenSettings = onOpenSettings,
                      onOpenAudioSettings = onOpenAudioSettings,
                      onSwitchLayout = onSwitchNowPlayingLayout,
                      onSelectTab = onSelectTab,
                      lyricsOffsetMs = lyricsOffsetMs,
                      onOpenAlbum = onOpenAlbum,
                      onOpenArtist = onOpenArtist,
                      onOpenSongInfo = onOpenSongInfo,
                      onOpenLyricsOffset = onOpenLyricsOffset,
                      onCopyLog = onCopyLog,
                      onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                      onRequestDeleteFromDevice = onRequestDeleteFromDevice
                    )
                  }
                }

                PlayerSheetTab.LYRICS -> {
                  Column(
                    modifier = Modifier
                      .fillMaxSize()
                      .statusBarsPadding()
                      .navigationBarsPadding()
                      .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                      .padding(
                        start = sidePadDp,
                        end = sidePadDp,
                        top = 4.dp,
                        bottom = if (isCompactHeight) 4.dp else 8.dp
                      ),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                  ) {
                    FullScreenTopBar(
                      track = track,
                      activeTab = PlayerSheetTab.LYRICS,
                      isSplitPane = false,
                      isLandscape = true,
                      compact = isCompactHeight,
                      showMoreButtonInTopBar = true,
                      reserveTopRightTonearmSpace = false,
                      activeSource = playbackState.activeSource,
                      hasMidiAttachment = playbackState.hasMidiAttachment,
                      attachedMidiName = playbackState.attachedMidiName,
                      bitPerfectStatus = bitPerfectStatus,
                      voiceState = voiceState,
                      onMicTap = onMicTap,
                      onSwitchSource = onSwitchPlaybackSource,
                      showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.LYRICS && playerPagerState.currentPage == pageIdx && !playerPagerState.isScrollInProgress,
                      onShowMoreMenuChange = { showMoreMenu = it },
                      onClose = onClose,
                      onOpenSleepTimer = onOpenSleepTimer,
                      onEditTrack = onEditTrack,
                      onEditLyrics = onEditLyrics,
                      onOpenLyricsProvider = onOpenLyricsProvider,
                      onImportLrc = onImportLrc,
                      onAddToPlaylist = onAddToPlaylist,
                      onOpenSettings = onOpenSettings,
                      onOpenAudioSettings = onOpenAudioSettings,
                      lyricsOffsetMs = lyricsOffsetMs,
                      onOpenAlbum = onOpenAlbum,
                      onOpenArtist = onOpenArtist,
                      onOpenSongInfo = onOpenSongInfo,
                      onOpenLyricsOffset = onOpenLyricsOffset,
                      onCopyLog = onCopyLog,
                      onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                      onRequestDeleteFromDevice = onRequestDeleteFromDevice,
                      currentLayout = settings.nowPlayingLayout,
                      onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
                    )
                    Box(
                      modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                      contentAlignment = Alignment.Center
                    ) {
                      KaraokeLyricsStage(
                        lyrics = lyrics,
                        curSecState = lyricsClockSecState,
                        activeSource = playbackState.activeSource,
                        hasMidiAttachment = playbackState.hasMidiAttachment,
                        attachedMidiName = playbackState.attachedMidiName,
                        showSourceToggle = false,
                        isLandscape = true,
                        isSplitPane = false,
                        settings = settings,
                        precomputedKineticBeats = kineticBeats,
                        onKineticBoundsPositioned = { centerInRoot, sizePx ->
                          if (playerPagerState.currentPage == pageIdx) {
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
                        onSeekToMs = onSeekFromLyricsLineMs,
                        lyricsMeta = lyricsMeta,
                        onOpenLyricsProvider = onOpenLyricsProvider
                      )
                    }
                    LandscapeBottomTabIconRow(
                      activeTab = activeTab,
                      onSelectTab = onSelectTab,
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                }

                PlayerSheetTab.SHUFFLE -> {
                  Column(
                    modifier = Modifier
                      .fillMaxSize()
                      .statusBarsPadding()
                      .navigationBarsPadding()
                      .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
                      .padding(
                        start = sidePadDp,
                        end = sidePadDp,
                        top = 4.dp,
                        bottom = if (isCompactHeight) 4.dp else 8.dp
                      ),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                  ) {
                    FullScreenTopBar(
                      track = track,
                      activeTab = PlayerSheetTab.SHUFFLE,
                      isSplitPane = false,
                      isLandscape = true,
                      compact = isCompactHeight,
                      showMoreButtonInTopBar = true,
                      reserveTopRightTonearmSpace = false,
                      activeSource = playbackState.activeSource,
                      hasMidiAttachment = playbackState.hasMidiAttachment,
                      attachedMidiName = playbackState.attachedMidiName,
                      bitPerfectStatus = bitPerfectStatus,
                      voiceState = voiceState,
                      onMicTap = onMicTap,
                      onSwitchSource = onSwitchPlaybackSource,
                      showMoreMenu = showMoreMenu && activeTab == PlayerSheetTab.SHUFFLE && playerPagerState.currentPage == pageIdx && !playerPagerState.isScrollInProgress,
                      onShowMoreMenuChange = { showMoreMenu = it },
                      onClose = onClose,
                      onOpenSleepTimer = onOpenSleepTimer,
                      onEditTrack = onEditTrack,
                      onEditLyrics = onEditLyrics,
                      onOpenLyricsProvider = onOpenLyricsProvider,
                      onImportLrc = onImportLrc,
                      onAddToPlaylist = onAddToPlaylist,
                      onOpenSettings = onOpenSettings,
                      onOpenAudioSettings = onOpenAudioSettings,
                      lyricsOffsetMs = lyricsOffsetMs,
                      onOpenAlbum = onOpenAlbum,
                      onOpenArtist = onOpenArtist,
                      onOpenSongInfo = onOpenSongInfo,
                      onOpenLyricsOffset = onOpenLyricsOffset,
                      onCopyLog = onCopyLog,
                      onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
                      onRequestDeleteFromDevice = onRequestDeleteFromDevice,
                      currentLayout = settings.nowPlayingLayout,
                      onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
                    )
                    Box(
                      modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                      contentAlignment = Alignment.Center
                    ) {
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
                    LandscapeBottomTabIconRow(
                      activeTab = activeTab,
                      onSelectTab = onSelectTab,
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(cutoutSides))
            .padding(
              start = sidePadDp,
              end = sidePadDp,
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
              showMoreButtonInTopBar = true,
              reserveTopRightTonearmSpace = false,
              activeSource = playbackState.activeSource,
              hasMidiAttachment = playbackState.hasMidiAttachment,
              attachedMidiName = playbackState.attachedMidiName,
              bitPerfectStatus = bitPerfectStatus,
              voiceState = voiceState,
              onMicTap = onMicTap,
              onSwitchSource = onSwitchPlaybackSource,
              showMoreMenu = showMoreMenu && !playerPagerState.isScrollInProgress,
              onShowMoreMenuChange = { showMoreMenu = it },
              onClose = onClose,
              onOpenSleepTimer = onOpenSleepTimer,
              onEditTrack = onEditTrack,
              onEditLyrics = onEditLyrics,
              onOpenLyricsProvider = onOpenLyricsProvider,
              onImportLrc = onImportLrc,
              onAddToPlaylist = onAddToPlaylist,
              onOpenSettings = onOpenSettings,
              onOpenAudioSettings = onOpenAudioSettings,
              lyricsOffsetMs = lyricsOffsetMs,
              onOpenAlbum = onOpenAlbum,
              onOpenArtist = onOpenArtist,
              onOpenSongInfo = onOpenSongInfo,
              onOpenLyricsOffset = onOpenLyricsOffset,
              onCopyLog = onCopyLog,
              onRequestRemoveFromLibrary = onRequestRemoveFromLibrary,
              onRequestDeleteFromDevice = onRequestDeleteFromDevice,
              currentLayout = settings.nowPlayingLayout,
              onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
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
              userScrollEnabled = activeTab != PlayerSheetTab.NOW_PLAYING,
              modifier = Modifier.fillMaxSize()
            ) { pageIdx ->
              val pageTab = tabs[pageIdx.coerceIn(0, tabCount - 1)]

              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
              ) {
                when (pageTab) {
                  PlayerSheetTab.NOW_PLAYING -> {
                    val isTargetPage = playerPagerState.currentPage == pageIdx
                    val handoffLabelAlpha = when {
                      isSplitPane || !sharedTransitionActive -> vinylRevealProgress
                      !isTargetPage -> 1f
                      expandP >= 0.99f -> 1f
                      expandP <= 0.88f -> 0f
                      else -> ((expandP - 0.88f) / 0.11f).coerceIn(0f, 1f)
                    }
                    VinylTurntableStage(
                      track = track,
                      prevTrack = prevTrack,
                      nextTrack = nextTrack ?: upNextTracks.firstOrNull(),
                      durationMs = playbackState.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L,
                      positionMsProvider = positionMsProvider,
                      hasAudioStarted = playbackState.hasAudioStarted,
                      canLoadArtwork = true,
                      artworkCacheOnly = deferUncachedRemoteArtwork,
                      isPlaying = playbackState.isPlaying,
                      bassEnergyProvider = { spectrumProvider().bassEnergy },
                      isCompactHeight = isCompactHeight,
                      fullBleedPortrait = false,
                      statusBarTopDp = 0.dp,
                      settings = settings,
                      ambientPalette = ambientPalette,
                      platterRevealProgress = if (isTargetPage) vinylRevealProgress else 1f,
                      centerLabelAlpha = handoffLabelAlpha,
                      reportSharedLabelBounds = isTargetPage && !isSplitPane,
                      isStageVisible = isTargetPage,
                      onSeekToMs = onSeekTo,
                      onSwipeNext = onNext,
                      onSwipePrev = onSwipePrev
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
                        if (playerPagerState.currentPage == pageIdx) {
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
                      onSeekToMs = onSeekFromLyricsLineMs,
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
              lyrics = lyrics,
              lyricsClockSecState = lyricsClockSecState,
              lyricsMeta = lyricsMeta,
              lyricsSettings = settings.lyrics,
              bassEnergyProvider = { spectrumProvider().bassEnergy },
              isFavorite = isFavorite,
              activeTab = activeTab,
              metadataRevealProgress = metadataRevealProgress,
              compact = isCompactHeight,
              isLandscape = landscapeMode,
              playerControlsHidden = landscapeMode && landscapePlayerControlsHidden,
              isVolumeLocked = bitPerfectStatus.isBitPerfectActive && playbackState.activeSource == PlaybackSource.AUDIO,
              onAddToPlaylist = onAddToPlaylist,
              onToggleFavorite = onToggleFavorite,
              onSetVolume = onSetVolume,
              onLockedVolumeAttempt = onLockedVolumeAttempt,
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
                  val wantedIdx = tabs.indexOf(tab).coerceAtLeast(0)
                  if (playerPagerState.currentPage != wantedIdx) {
                    scope.launch { playerPagerState.scrollToPage(wantedIdx) }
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
}

@Composable
internal fun FullScreenMoreMenuButton(
  track: Track?,
  compact: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onEditTrack: () -> Unit,
  onEditLyrics: () -> Unit,
  onOpenLyricsProvider: () -> Unit,
  onImportLrc: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onOpenSettings: () -> Unit,
  lyricsOffsetMs: Long = 0L,
  onOpenAlbum: () -> Unit = {},
  onOpenArtist: () -> Unit = {},
  onOpenSongInfo: () -> Unit = {},
  onOpenLyricsOffset: () -> Unit = {},
  onCopyLog: () -> Unit = {},
  onRequestRemoveFromLibrary: () -> Unit = {},
  onRequestDeleteFromDevice: () -> Unit = {},
  currentLayout: NowPlayingLayout? = null,
  onSwitchNowPlayingLayout: (() -> Unit)? = null,
  buttonSizeDp: Dp? = null,
  containerColor: Color = Color.White.copy(alpha = 0.14f),
  border: BorderStroke? = null
) {
  val palette = LocalPlayerPalette.current
  val btnSize = buttonSizeDp ?: if (compact) 34.dp else 40.dp
  val iconSize = if (buttonSizeDp != null) (btnSize * 0.52f).coerceIn(17.dp, 22.dp) else if (compact) 19.dp else 21.dp
  Box {
    IconButton(
      onClick = { onShowMoreMenuChange(true) },
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(btnSize)
        .clip(CircleShape)
        .background(containerColor)
        .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
        .testTag("fs_more_button")
    ) {
      Icon(
        imageVector = AppIcons.MoreHoriz,
        contentDescription = "More options",
        tint = Color.White,
        modifier = Modifier.size(iconSize)
      )
    }
    val menuItemColors = MenuDefaults.itemColors(
      textColor = palette.text,
      leadingIconColor = palette.text
    )
    val dangerMenuItemColors = MenuDefaults.itemColors(
      textColor = Color(0xFFEF4444),
      leadingIconColor = Color(0xFFEF4444)
    )
    DropdownMenu(
      expanded = showMoreMenu,
      onDismissRequest = { onShowMoreMenuChange(false) },
      containerColor = palette.card,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, palette.border)
    ) {
      if (currentLayout != null && onSwitchNowPlayingLayout != null) {
        DropdownMenuItem(
          text = {
            Text(
              if (currentLayout == NowPlayingLayout.CURVED_COVER) {
                "Switch to Vinyl Turntable"
              } else {
                "Switch to Curved Cover"
              }
            )
          },
          leadingIcon = { Icon(AppIcons.Album, contentDescription = null) },
          colors = menuItemColors,
          onClick = {
            onShowMoreMenuChange(false)
            onSwitchNowPlayingLayout()
          }
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
      }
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
          text = {
            Text(
              if (lyricsOffsetMs == 0L) "Lyrics Offset"
              else "Lyrics Offset (${LyricsOffsetMath.formatOffsetShort(lyricsOffsetMs)})"
            )
          },
          leadingIcon = { Icon(AppIcons.Tune, contentDescription = null) },
          colors = menuItemColors,
          modifier = Modifier.testTag("fs_menu_lyrics_offset"),
          onClick = {
            onShowMoreMenuChange(false)
            onOpenLyricsOffset()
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
        DropdownMenuItem(
          text = { Text("Open Album") },
          leadingIcon = { Icon(AppIcons.Album, contentDescription = null) },
          colors = menuItemColors,
          modifier = Modifier.testTag("fs_menu_open_album"),
          onClick = {
            onShowMoreMenuChange(false)
            onOpenAlbum()
          }
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        DropdownMenuItem(
          text = { Text("Open Artist") },
          leadingIcon = { Icon(AppIcons.PersonOutline, contentDescription = null) },
          colors = menuItemColors,
          modifier = Modifier.testTag("fs_menu_open_artist"),
          onClick = {
            onShowMoreMenuChange(false)
            onOpenArtist()
          }
        )
        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        DropdownMenuItem(
          text = { Text("Song Info") },
          leadingIcon = { Icon(AppIcons.InfoOutline, contentDescription = null) },
          colors = menuItemColors,
          modifier = Modifier.testTag("fs_menu_song_info"),
          onClick = {
            onShowMoreMenuChange(false)
            onOpenSongInfo()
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
      HorizontalDivider(thickness = 0.5.dp, color = palette.border)
      DropdownMenuItem(
        text = { Text("Copy Log") },
        leadingIcon = { Icon(AppIcons.ContentCopy, contentDescription = null) },
        colors = menuItemColors,
        modifier = Modifier.testTag("fs_menu_copy_log"),
        onClick = {
          onShowMoreMenuChange(false)
          onCopyLog()
        }
      )
      if (track != null) {
        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        DropdownMenuItem(
          text = { Text("Remove from Library") },
          leadingIcon = { Icon(AppIcons.PlaylistRemove, contentDescription = null) },
          colors = menuItemColors,
          modifier = Modifier.testTag("fs_menu_remove_library"),
          onClick = {
            onShowMoreMenuChange(false)
            onRequestRemoveFromLibrary()
          }
        )
        if (!track.uriString.startsWith("yt://")) {
          HorizontalDivider(thickness = 0.5.dp, color = palette.border)
          DropdownMenuItem(
            text = { Text("Delete from Mobile") },
            leadingIcon = { Icon(AppIcons.DeleteOutline, contentDescription = null) },
            colors = dangerMenuItemColors,
            modifier = Modifier.testTag("fs_menu_delete_mobile"),
            onClick = {
              onShowMoreMenuChange(false)
              onRequestDeleteFromDevice()
            }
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
  showMoreButtonInTopBar: Boolean = true,
  reserveTopRightTonearmSpace: Boolean = false,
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
  onOpenAudioSettings: () -> Unit,
  lyricsOffsetMs: Long = 0L,
  onOpenAlbum: () -> Unit = {},
  onOpenArtist: () -> Unit = {},
  onOpenSongInfo: () -> Unit = {},
  onOpenLyricsOffset: () -> Unit = {},
  onCopyLog: () -> Unit = {},
  onRequestRemoveFromLibrary: () -> Unit = {},
  onRequestDeleteFromDevice: () -> Unit = {},
  currentLayout: NowPlayingLayout? = null,
  onSwitchNowPlayingLayout: (() -> Unit)? = null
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
  fun TopMoreButton() {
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
      currentLayout = currentLayout,
      onSwitchNowPlayingLayout = onSwitchNowPlayingLayout
    )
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
        if (showMoreButtonInTopBar) {
          TopMoreButton()
        }
      }
    }
  } else {
    if (reserveTopRightTonearmSpace && !isSplitPane) {
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClose)
            .semantics { contentDescription = "Minimize player" }
            .testTag("fs_collapse_button")
            .padding(horizontal = 16.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .size(width = 36.dp, height = 3.5.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.34f))
          )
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
            color = Color.White.copy(alpha = 0.72f),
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

        when {
          showMoreButtonInTopBar -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              TopMoreButton()
            }
          }
          reserveTopRightTonearmSpace -> {
            Spacer(modifier = Modifier.width(68.dp))
          }
        }
      }
    }
  }
}

@Composable
internal fun BitPerfectNowPlayingBadge(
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
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  lyricsSettings: com.example.model.LyricsSettings,
  bassEnergyProvider: () -> Float,
  isFavorite: Boolean,
  activeTab: PlayerSheetTab,
  metadataRevealProgress: Float = 1f,
  compact: Boolean,
  isLandscape: Boolean = false,
  playerControlsHidden: Boolean = false,
  isVolumeLocked: Boolean = false,
  onAddToPlaylist: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSetVolume: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit = {},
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

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
  ) {
    AnimatedVisibility(
      visible = !isLandscape || !playerControlsHidden,
      enter = expandVertically(expandFrom = Alignment.Bottom, animationSpec = tween(220)) + fadeIn(tween(180)),
      exit = shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = tween(180)) + fadeOut(tween(140)),
      modifier = Modifier.testTag("fs_player_controls_body")
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = metadataRevealProgress
              translationY = (1f - metadataRevealProgress) * 16.dp.toPx()
            },
          verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
        ) {
          if (activeTab == PlayerSheetTab.NOW_PLAYING && track != null) {
            NowPlayingKaraokeRibbon(
              lyrics = lyrics,
              curSecState = lyricsClockSecState,
              lyricsMeta = lyricsMeta,
              ls = lyricsSettings,
              isPlaying = playbackState.isPlaying,
              bassEnergyProvider = bassEnergyProvider,
              accentColor = palette.accent,
              tealColor = palette.teal,
              compact = compact,
              onClick = { onSelectTab(PlayerSheetTab.LYRICS) }
            )
          }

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
        }

    // Inline Rechord-style Volume Slider Row across Now Playing / Lyrics / Shuffle tabs
    InlineVolumeSliderRow(
      volume = playbackState.volume,
      isVolumeLocked = isVolumeLocked,
      onVolumeChange = onSetVolume,
      onLockedVolumeAttempt = onLockedVolumeAttempt,
      compact = compact,
      accent = palette.accent,
      teal = palette.teal
    )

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

    // Bottom Center 3-Tab Pill Switcher: Playing / Lyrics / Shuffle (instant highlight, no tab animation)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = if (compact) 1.dp else 2.dp),
      contentAlignment = Alignment.Center
    ) {
      val sheetTabs = PlayerSheetTab.entries
      val outerPad = 2.dp
      val gapDp = 2.dp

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
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(gapDp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            sheetTabs.forEach { tabItem ->
              PlayerSheetTabPillItem(
                tabItem = tabItem,
                selected = tabItem == activeTab,
                compact = compact,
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
  selected: Boolean,
  compact: Boolean,
  onClick: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val textColor = if (selected) palette.onAccent else Color.White.copy(alpha = 0.78f)

  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(if (selected) palette.accent else Color.Transparent)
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
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = textColor,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
      ),
      maxLines = 1
    )
  }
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
      modifier = Modifier.fillMaxSize()
    ) {
      val maxDim = size.maxDimension.coerceAtLeast(1f)
      val alphaScale = intensityAlpha.coerceIn(0f, 1f)

      // Upper-left primary bloom
      val c1 = Offset(size.width * 0.20f, size.height * 0.16f)
      val r1 = maxDim * 0.78f
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to ambientPalette.primary.copy(alpha = 0.72f * alphaScale),
            0.45f to ambientPalette.primary.copy(alpha = 0.32f * alphaScale),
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
internal fun InlineVolumeSliderRow(
  volume: Float,
  isVolumeLocked: Boolean = false,
  onVolumeChange: (Float) -> Unit,
  onLockedVolumeAttempt: () -> Unit = {},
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
    label = "inlineHorizontalVolume"
  )
  val displayVol = if (isVolumeLocked) 1.0f else if (isDragging) clampedVolume else animatedVol
  val percentInt = (displayVol * 100).roundToInt().coerceIn(0, 100)
  val volumeLabel = stringResource(R.string.volume_slider_label)
  val muteToggleLabel = stringResource(R.string.volume_mute_toggle)
  val iconSize = if (compact) 17.dp else 19.dp

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    AnimatedVisibility(
      visible = isDragging,
      enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.9f, animationSpec = tween(110)),
      exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f, animationSpec = tween(150))
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, if (isVolumeLocked) teal.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.24f)),
        modifier = Modifier.padding(bottom = 2.dp)
      ) {
        Text(
          text = if (isVolumeLocked) "100% DAC" else "$percentInt%",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = if (isVolumeLocked) teal else Color.White,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = if (compact) 40.dp else 46.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(if (compact) 34.dp else 38.dp)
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
            else -> AppIcons.VolumeDown
          },
          contentDescription = if (isVolumeLocked) "Volume locked at 100% for Bit-Perfect USB DAC" else muteToggleLabel,
          tint = when {
            isVolumeLocked -> teal
            displayVol <= 0.01f -> Color.White.copy(alpha = 0.48f)
            else -> Color.White.copy(alpha = 0.80f)
          },
          modifier = Modifier.size(iconSize)
        )
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .height(if (compact) 34.dp else 38.dp)
          .semantics {
            contentDescription = volumeLabel
            stateDescription = if (isVolumeLocked) "100% DAC locked" else "$percentInt%"
          }
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              if (currentIsLocked) {
                currentOnLockedAttempt()
                return@detectTapGestures
              }
              val padPx = 8.dp.toPx()
              val usableW = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
              val next = ((offset.x - padPx) / usableW).coerceIn(0f, 1f)
              currentOnVolumeChange(next)
            }
          }
          .pointerInput(Unit) {
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                isDragging = true
                if (currentIsLocked) {
                  currentOnLockedAttempt()
                  return@detectHorizontalDragGestures
                }
                val padPx = 8.dp.toPx()
                val usableW = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
                val next = ((offset.x - padPx) / usableW).coerceIn(0f, 1f)
                currentOnVolumeChange(next)
              },
              onDragEnd = { isDragging = false },
              onDragCancel = { isDragging = false },
              onHorizontalDrag = { change, _ ->
                change.consume()
                if (currentIsLocked) return@detectHorizontalDragGestures
                val padPx = 8.dp.toPx()
                val usableW = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
                val next = ((change.position.x - padPx) / usableW).coerceIn(0f, 1f)
                currentOnVolumeChange(next)
              }
            )
          }
          .testTag("fs_volume_slider"),
        contentAlignment = Alignment.Center
      ) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
        ) {
          val trackH = (if (isDragging) 5.5.dp else 4.dp).toPx()
          val trackW = size.width.coerceAtLeast(1f)
          val top = (size.height - trackH) / 2f
          val radius = trackH / 2f

          // Inactive horizontal rail
          drawRoundRect(
            color = Color.White.copy(alpha = 0.24f),
            topLeft = Offset(0f, top),
            size = Size(trackW, trackH),
            cornerRadius = CornerRadius(radius, radius)
          )

          // Active volume fill
          val fillW = (trackW * displayVol).coerceIn(0f, trackW)
          if (fillW > 0.5f) {
            drawRoundRect(
              brush = Brush.horizontalGradient(
                colors = if (isVolumeLocked) {
                  listOf(teal.copy(alpha = 0.85f), teal)
                } else {
                  listOf(Color.White.copy(alpha = 0.92f), lerp(Color.White, accent, 0.26f))
                },
                startX = 0f,
                endX = fillW
              ),
              topLeft = Offset(0f, top),
              size = Size(fillW, trackH),
              cornerRadius = CornerRadius(radius, radius)
            )
          }

          // Smooth circular volume thumb + soft glow
          val thumbCenter = Offset(fillW, size.height / 2f)
          val glowRadius = (if (isDragging) 12.dp else 8.dp).toPx()
          val thumbRadius = (if (isDragging) 6.5.dp else 5.dp).toPx()
          drawCircle(
            color = (if (isVolumeLocked) teal else accent).copy(alpha = if (isDragging) 0.42f else 0.22f),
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
          .minimumInteractiveComponentSize()
          .size(if (compact) 34.dp else 38.dp)
          .clip(CircleShape)
          .clickable {
            if (currentIsLocked) {
              currentOnLockedAttempt()
            } else {
              currentOnVolumeChange((clampedVolume + 0.10f).coerceIn(0f, 1f))
            }
          }
          .testTag("fs_volume_max_button"),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = if (isVolumeLocked) AppIcons.Usb else AppIcons.VolumeUp,
          contentDescription = if (isVolumeLocked) "Volume locked at 100% for Bit-Perfect USB DAC" else "Increase volume",
          tint = if (isVolumeLocked) teal else Color.White.copy(alpha = 0.84f),
          modifier = Modifier.size(iconSize)
        )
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

