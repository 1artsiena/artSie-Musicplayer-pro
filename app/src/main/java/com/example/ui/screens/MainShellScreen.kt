package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp as lerpRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.TrackExportDraft
import com.example.model.AppSettings
import com.example.model.AttachedMidi
import com.example.model.LyricLine
import com.example.model.MainTab
import com.example.model.NowPlayingLayout
import com.example.model.PlayerSheetTab
import com.example.model.PlaylistSubTab
import com.example.model.SortOrder
import com.example.model.ThemeConfig
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.ui.components.BackgroundVideoPlayer
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalAsyncImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.PillButton
import com.example.ui.components.cleanGradientCard
import com.example.ui.components.isTvDevice
import com.example.ui.components.rememberSharedArtworkTransitionState
import com.example.ui.components.tvFocusHighlight
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.resolveAppStrings
import com.example.ui.modals.CachedSongsDialog
import com.example.ui.modals.ConfirmTrackActionDialog
import com.example.ui.modals.CoverArtSearchDialog
import com.example.ui.modals.DiagnosticsReportDialog
import com.example.ui.modals.DonationDialog
import com.example.ui.modals.EditTrackDialog
import com.example.ui.modals.EqStudioDialog
import com.example.ui.modals.LanguagePickerDialog
import com.example.ui.modals.LyricsEditorDialog
import com.example.ui.modals.LyricsOffsetDialog
import com.example.ui.modals.LyricsProviderDialog
import com.example.ui.modals.PlaylistPickerDialog
import com.example.ui.modals.PolicyLegalDialog
import com.example.ui.modals.QuickTutorialDialog
import com.example.ui.modals.ReplayStatsDialog
import com.example.ui.modals.SettingsDialog
import com.example.ui.modals.SleepTimerDialog
import com.example.ui.modals.SongInfoDialog
import com.example.ui.modals.UnifiedSettingsContent
import com.example.ui.modals.WelcomeSyncDialog
import com.example.ui.modals.YouTubeOnlineTabPane
import com.example.ui.modals.YtQualityPickerDialog
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.ModalViewportBounds
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberArtworkAmbientColor
import com.example.viewmodel.MusicPlayerViewModel
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MainShellScreen(
  viewModel: MusicPlayerViewModel,
  onPickAudioFiles: () -> Unit,
  onPickFolderTree: () -> Unit,
  onRequestAudioPermission: () -> Unit,
  onPickLrcFile: (onLoadedIntoEditor: ((String) -> Unit)?) -> Unit,
  onPickMidiFile: (onPrepared: (AttachedMidi) -> Unit) -> Unit = {},
  onPickSoundFont: () -> Unit = {},
  onPickLyricsFont: () -> Unit = {},
  onExportTrackCopy: (TrackExportDraft) -> Unit = {},
  onPickWallpaperImage: () -> Unit,
  onPickFallbackCoverImage: () -> Unit,
  onPickBgVideo: () -> Unit,
  onMicTap: () -> Unit,
  onRequestDeleteTrackFromDevice: (Track) -> Unit = {},
  onExportBackup: () -> Unit = {},
  onImportBackup: () -> Unit = {}
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
  val availableTtsVoices by viewModel.availableTtsVoices.collectAsStateWithLifecycle()
  val tracks by viewModel.tracks.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val favorites by viewModel.favorites.collectAsStateWithLifecycle()
  val linkedFolders by viewModel.linkedFolders.collectAsStateWithLifecycle()
  val customMidiMap by viewModel.customMidiMap.collectAsStateWithLifecycle()
  val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
  val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
  val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
  val prevTrack by viewModel.prevTrackInQueue.collectAsStateWithLifecycle()
  val nextTrack by viewModel.nextTrackInQueue.collectAsStateWithLifecycle()
  val upNextTracks by viewModel.upNextTracks.collectAsStateWithLifecycle()
  val historyTracks by viewModel.historyTracks.collectAsStateWithLifecycle()
  val activeTrackLyrics by viewModel.activeTrackLyrics.collectAsStateWithLifecycle()
  val activeTrackLyricsMeta by viewModel.activeTrackLyricsMeta.collectAsStateWithLifecycle()
  val lyricsOffsetsMs by viewModel.lyricsOffsetsMs.collectAsStateWithLifecycle()
  val networkTransport by viewModel.networkTransport.collectAsStateWithLifecycle()
  val replayStats by viewModel.replayStats.collectAsStateWithLifecycle()
  val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
  val eqBandMetadata by viewModel.eqBandMetadata.collectAsStateWithLifecycle()
  val eqHardwareAttached by viewModel.eqHardwareAttached.collectAsStateWithLifecycle()

  val palette = LocalPlayerPalette.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  fun copyTextToClipboard(label: String, text: String, toastMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    viewModel.showToast(toastMessage)
  }

  LaunchedEffect(uiState.toastMessage) {
    if (uiState.toastMessage != null) {
      delay(2600L)
      viewModel.clearToast()
    }
  }

  val mainTabs = remember(appSettings.appModeOnlineEnabled) {
    if (appSettings.appModeOnlineEnabled) MainTab.entries
    else MainTab.entries.filter { it != MainTab.ONLINE }
  }
  val mainTabCount = mainTabs.size
  val pagerState = rememberPagerState(
    initialPage = mainTabs.indexOf(uiState.activeTab).coerceAtLeast(0),
    pageCount = { mainTabCount }
  )

  LaunchedEffect(uiState.activeTab, appSettings.appModeOnlineEnabled, mainTabs) {
    if (!appSettings.appModeOnlineEnabled && uiState.activeTab == MainTab.ONLINE) {
      viewModel.selectTab(MainTab.SONGS)
      return@LaunchedEffect
    }
    val targetIdx = mainTabs.indexOf(uiState.activeTab).coerceAtLeast(0)
    if (pagerState.currentPage != targetIdx) {
      pagerState.scrollToPage(targetIdx)
    }
    if (uiState.activeTab == MainTab.ONLINE && appSettings.appModeOnlineEnabled) {
      viewModel.onOnlineTabVisible()
    }
  }

  // Resolve background image (default wallpaper fallback when no cover/video/custom image is set) or video BGV off the main thread
  val bgImageModel by produceState<Any?>(
    initialValue = R.drawable.default_bg_wallpaper,
    themeConfig.useCoverBg,
    themeConfig.customBgPath,
    themeConfig.customBgVideoPath,
    currentTrack?.artworkPath
  ) {
    value = withContext(Dispatchers.IO) {
      val artPath = currentTrack?.artworkPath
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
  val bgVideoFile by produceState<File?>(
    initialValue = null,
    themeConfig.useCoverBg,
    themeConfig.customBgVideoPath,
    currentTrack?.artworkPath
  ) {
    value = withContext(Dispatchers.IO) {
      if (themeConfig.useCoverBg && !currentTrack?.artworkPath.isNullOrBlank()) {
        null
      } else if (themeConfig.customBgVideoPath.isNotBlank()) {
        File(themeConfig.customBgVideoPath).takeIf { it.exists() }
      } else {
        null
      }
    }
  }
  var isCompactSheetCovering by remember { mutableStateOf(false) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bg)
  ) {
    val containerMaxWidth = maxWidth
    val containerMaxHeight = maxHeight
    val isTv = remember(context) { isTvDevice(context) }
    val isLandscape = maxWidth > maxHeight
    val isMainScreenLandscape = isLandscape && isTv
    val showBackdrop = (bgImageModel != null || bgVideoFile != null) && (!isMainScreenLandscape || themeConfig.showBgInLandscape)

    val sharedArtworkTransition = rememberSharedArtworkTransitionState()
    LaunchedEffect(appSettings.nowPlayingLayout, isLandscape) {
      sharedArtworkTransition.resetTargetBoundsIfLayoutChanged(appSettings.nowPlayingLayout, isLandscape)
    }
    var shellContainerOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val viewportBounds = remember(maxWidth, containerMaxHeight) {
      ModalViewportBounds(
        portraitBaseWidth = minOf(maxWidth, containerMaxHeight),
        availableHeight = containerMaxHeight
      )
    }
    val glassBackdropLayer = rememberGraphicsLayer()
    var glassBackdropOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var bottomTabBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val cutoutStartDp = WindowInsets.displayCutout.asPaddingValues().calculateStartPadding(layoutDirection)
    val landscapeLeftReduction = if (isMainScreenLandscape && !isTv) 25.dp else 0.dp
    val tvHPadding = if (isTv) 24.dp else 0.dp
    val tvVPadding = if (isTv) 16.dp else 0.dp
    val fullWidthPx = with(density) { containerMaxWidth.toPx() }.coerceAtLeast(1f)
    val fullHeightPx = with(density) { containerMaxHeight.toPx() }.coerceAtLeast(1f)
    val sheetProgress = remember { Animatable(if (uiState.isFullScreenOpen) 1f else 0f) }
    var isDraggingSheet by remember { mutableStateOf(false) }
    var isExpandingTransition by remember { mutableStateOf(uiState.isFullScreenOpen) }

    LaunchedEffect(Unit) {
      snapshotFlow { sheetProgress.value >= 0.99f }
        .distinctUntilChanged()
        .collect { isCompactSheetCovering = it }
    }

    LaunchedEffect(Unit) {
      snapshotFlow { sheetProgress.value <= 0.002f && !uiState.isFullScreenOpen }
        .distinctUntilChanged()
        .collect { fullyClosed ->
          if (fullyClosed) {
            sharedArtworkTransition.clearTappedOriginAfterCollapse()
          }
        }
    }

    LaunchedEffect(uiState.isFullScreenOpen) {
      isExpandingTransition = uiState.isFullScreenOpen
      if (!isDraggingSheet) {
        val target = if (uiState.isFullScreenOpen) 1f else 0f
        if (abs(sheetProgress.value - target) > 0.001f) {
          sheetProgress.animateTo(
            targetValue = target,
            animationSpec = if (uiState.isFullScreenOpen) {
              spring(dampingRatio = 0.86f, stiffness = 265f)
            } else {
              spring(dampingRatio = 0.90f, stiffness = 320f)
            }
          )
        }
      }
    }

    val onSheetDragStart: () -> Unit = {
      isDraggingSheet = true
      isExpandingTransition = sheetProgress.value < 0.5f
      if (sheetProgress.value < 0.5f) {
        sharedArtworkTransition.markMiniPlayerExpand()
      }
    }
    val onSheetDragDelta: (Float) -> Unit = { deltaYPx ->
      val next = (sheetProgress.value - deltaYPx / fullHeightPx).coerceIn(0f, 1f)
      scope.launch(start = CoroutineStart.UNDISPATCHED) {
        sheetProgress.snapTo(next)
      }
    }
    val onSheetDragEnd: (Float) -> Unit = { velocityYPx ->
      val shouldOpen = when {
        velocityYPx < -600f -> true
        velocityYPx > 600f -> false
        else -> sheetProgress.value >= 0.25f
      }
      isExpandingTransition = shouldOpen
      scope.launch {
        if (shouldOpen) viewModel.openFullScreen() else viewModel.closeFullScreen()
        sheetProgress.animateTo(
          targetValue = if (shouldOpen) 1f else 0f,
          initialVelocity = (-velocityYPx / fullHeightPx).coerceIn(-6f, 6f),
          animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f)
        )
        isDraggingSheet = false
      }
    }

    val miniPlayerOverlayClearance = 86.dp

    CompositionLocalProvider(
      LocalModalViewportBounds provides viewportBounds,
      LocalSharedArtworkTransition provides sharedArtworkTransition,
      LocalAppStrings provides resolveAppStrings(appSettings.appLanguageCode)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onGloballyPositioned { coords ->
            if (coords.isAttached) {
              val origin = coords.positionInRoot()
              if (abs(origin.x - shellContainerOriginInRoot.x) > 0.5f ||
                abs(origin.y - shellContainerOriginInRoot.y) > 0.5f
              ) {
                shellContainerOriginInRoot = origin
              }
            }
          }
      ) {
        // Layer A: Recorded backdrop + ambient glow + app header + scrollable tab content (sampled live by liquid glass MiniPlayer)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .onGloballyPositioned { coords ->
              if (coords.isAttached) {
                val origin = coords.positionInRoot()
                if (abs(origin.x - glassBackdropOriginInRoot.x) > 0.5f ||
                  abs(origin.y - glassBackdropOriginInRoot.y) > 0.5f
                ) {
                  glassBackdropOriginInRoot = origin
                }
              }
            }
            .drawWithContent {
              if (!isCompactSheetCovering) {
                glassBackdropLayer.record {
                  this@drawWithContent.drawContent()
                }
                drawLayer(glassBackdropLayer)
              } else {
                drawContent()
              }
            }
        ) {
          // Full-bleed Wallpaper (custom or bundled default) / Video BGV / Cover Backdrop spanning portrait & landscape
          val effectiveBgBlurDp = if (appSettings.highPerformanceMode) themeConfig.bgBlurDp else 0f
          if (showBackdrop) {
            if (bgImageModel != null) {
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
                    if (effectiveBgBlurDp > 0.5f) {
                      Modifier.blur(effectiveBgBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    } else {
                      Modifier
                    }
                  )
              )
            } else {
              val activeVideoFile = bgVideoFile
              if (activeVideoFile != null) {
                BackgroundVideoPlayer(
                  videoFile = activeVideoFile,
                  isPlayingAllowed = !isCompactSheetCovering,
                  blurDp = effectiveBgBlurDp,
                  modifier = Modifier.fillMaxSize()
                )
              }
            }
            val dimOverlayModifier = when {
              palette.isDark && themeConfig.bgDimAlpha <= 0.01f -> Modifier.background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                  colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.50f),
                    0.48f to Color.Black.copy(alpha = 0.36f),
                    1.0f to Color.Black.copy(alpha = 0.54f)
                  )
                )
              )
              palette.isDark -> Modifier.background(Color.Black.copy(alpha = themeConfig.bgDimAlpha.coerceIn(0f, 0.85f)))
              themeConfig.bgDimAlpha <= 0.01f -> Modifier.background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                  colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.78f),
                    0.48f to Color.White.copy(alpha = 0.68f),
                    1.0f to Color.White.copy(alpha = 0.76f)
                  )
                )
              )
              else -> Modifier.background(Color.White.copy(alpha = (0.42f + themeConfig.bgDimAlpha * 0.52f).coerceIn(0.42f, 0.90f)))
            }
            Box(
              modifier = Modifier
                .fillMaxSize()
                .then(dimOverlayModifier)
            )
          }

          // Gentle atmospheric radial glow tinted by the active track artwork
          val shellAmbientColor = rememberArtworkAmbientColor(
            artworkPath = currentTrack?.artworkPath,
            fallbackColor = palette.accent,
            enabled = currentTrack != null
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .drawBehind {
                val bloomAlpha = if (palette.isDark) 0.14f else 0.12f
                val tealAlpha = if (palette.isDark) 0.10f else 0.08f
                drawCircle(
                  brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(
                      shellAmbientColor.copy(alpha = bloomAlpha),
                      shellAmbientColor.copy(alpha = bloomAlpha * 0.35f),
                      Color.Transparent
                    ),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.10f),
                    radius = size.maxDimension * 0.65f
                  ),
                  radius = size.maxDimension * 0.65f,
                  center = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.10f)
                )
                drawCircle(
                  brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(
                      palette.teal.copy(alpha = tealAlpha),
                      Color.Transparent
                    ),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.72f),
                    radius = size.maxDimension * 0.55f
                  ),
                  radius = size.maxDimension * 0.55f,
                  center = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.72f)
                )
              }
          )

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = tvHPadding, vertical = tvVPadding)
          ) {
            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .padding(
                  start = (cutoutStartDp + 12.dp - landscapeLeftReduction).coerceAtLeast(4.dp),
                  end = 12.dp,
                  top = (statusTopDp - 15.dp).coerceAtLeast(2.dp)
                ),
              verticalArrangement = Arrangement.spacedBy(if (isMainScreenLandscape) 7.dp else 10.dp)
            ) {
              AppHeaderSection(
                isImporting = uiState.isImporting,
                importDone = uiState.importDone,
                importTotal = uiState.importTotal,
                importLabel = uiState.importLabel,
                voiceState = voiceState,
                isLandscape = isMainScreenLandscape,
                onMicTap = onMicTap,
                onOpenDonation = { viewModel.setShowDonationModal(true) },
                onOpenPolicy = { viewModel.setShowPolicyModal(true) }
              )

              if (uiState.syncPermissionDenied && tracks.isEmpty()) {
                PermissionFallbackBanner(
                  onLinkFolder = onPickFolderTree,
                  onRetryPermission = onRequestAudioPermission
                )
              }

              if (!uiState.isSplashVisible || uiState.isInitialDataReady) {
                LibraryPagerContent(
                  pagerState = pagerState,
                  cornerRadiusDp = appSettings.cornerRadiusDp,
                  isLandscape = isMainScreenLandscape,
                  isSplitPane = false,
                  bottomContentPadding = miniPlayerOverlayClearance,
                  viewModel = viewModel,
                  onPickAudioFiles = onPickAudioFiles,
                  onLinkFolder = onPickFolderTree,
                  onRequestAudioPermission = onRequestAudioPermission,
                  onPickSoundFont = onPickSoundFont,
                  onPickLyricsFont = onPickLyricsFont,
                  onPickWallpaperImage = onPickWallpaperImage,
                  onPickFallbackCoverImage = onPickFallbackCoverImage,
                  onPickBgVideo = onPickBgVideo,
                  onExportBackup = onExportBackup,
                  onImportBackup = onImportBackup,
                  modifier = Modifier.weight(1f)
                )
              } else {
                Spacer(modifier = Modifier.weight(1f))
              }
            }

            Spacer(modifier = Modifier.height(with(density) { bottomTabBarHeightPx.toDp() }))
          }
        }

        // Layer B: Floating Liquid Glass Mini Player + Bottom Tab Bar + Full-Screen Now Playing Sheet
        Box(modifier = Modifier.fillMaxSize()) {
          Column(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(horizontal = tvHPadding, vertical = tvVPadding)
          ) {
            MiniPlayerSection(
              viewModel = viewModel,
              currentTrack = currentTrack,
              hasTracks = tracks.isNotEmpty() || currentTrack != null,
              backdropLayer = glassBackdropLayer,
              backdropOriginInRoot = glassBackdropOriginInRoot,
              pauseLiquidAnimation = isCompactSheetCovering || !appSettings.highPerformanceMode,
              onSheetDragStart = onSheetDragStart,
              onSheetDragDelta = onSheetDragDelta,
              onSheetDragEnd = onSheetDragEnd,
              onEmptyLibraryAction = onPickAudioFiles,
              applyNavigationBarsPadding = false,
              modifier = Modifier.padding(bottom = 2.dp)
            )

            MainBottomTabBar(
              tabs = mainTabs,
              activeTab = uiState.activeTab,
              isLandscape = isMainScreenLandscape,
              applyNavigationBarsPadding = true,
              onSelectTab = { viewModel.selectTab(it) },
              modifier = Modifier.onSizeChanged { size ->
                if (bottomTabBarHeightPx != size.height) {
                  bottomTabBarHeightPx = size.height
                }
              }
            )
          }

        val isSheetVisible by remember(uiState.isFullScreenOpen) {
          derivedStateOf { sheetProgress.value > 0.002f || uiState.isFullScreenOpen }
        }

        // Finger-following Full-Screen Now Playing & Karaoke Sheet with Shared-Element Artwork Morph
        if (isSheetVisible) {
          val (startArtBounds, startArtCornerPx) = sharedArtworkTransition.resolveStartBounds(isExpanding = isExpandingTransition)
          val shellRootRect = Rect(
            left = shellContainerOriginInRoot.x,
            top = shellContainerOriginInRoot.y,
            right = shellContainerOriginInRoot.x + fullWidthPx,
            bottom = shellContainerOriginInRoot.y + fullHeightPx
          )
          val targetVinylBounds = sharedArtworkTransition.resolveTargetBoundsOrEstimate(
            shellOriginInRoot = shellRootRect,
            density = density,
            layout = appSettings.nowPlayingLayout,
            isLandscape = isLandscape,
            coverDiscSizePercent = appSettings.coverDiscSizePercent
          )
          val isFromTappedRow = isExpandingTransition &&
            sharedArtworkTransition.preferTappedTrackOrigin &&
            sharedArtworkTransition.tappedTrackBoundsInRoot != null
          val isVinylLayout = appSettings.nowPlayingLayout == NowPlayingLayout.VINYL_TURNTABLE
          val useBottomDetachMorph = uiState.activePlayerTab == PlayerSheetTab.NOW_PLAYING &&
            !isFromTappedRow &&
            startArtBounds != null &&
            targetVinylBounds != null
          val useTappedRowMorph = uiState.activePlayerTab == PlayerSheetTab.NOW_PLAYING &&
            isFromTappedRow &&
            !isVinylLayout &&
            startArtBounds != null &&
            targetVinylBounds != null
          val useSharedMorph = useBottomDetachMorph || useTappedRowMorph
          val p = sheetProgress.value.coerceIn(0f, 1f)
          val sheetTranslationYPx = (1f - p) * fullHeightPx
          val sheetTopCornerDp = 28.dp * (1f - ((p - 0.86f) / 0.14f).coerceIn(0f, 1f))
          val pDetach = if (useBottomDetachMorph && startArtBounds != null && targetVinylBounds != null) {
            val detachTranslationPx = (startArtBounds.center.y - targetVinylBounds.center.y).coerceAtLeast(0f)
            (1f - detachTranslationPx / fullHeightPx).coerceIn(0.22f, 0.65f)
          } else {
            0.85f
          }
          val handoffBottomP = if (useBottomDetachMorph) (pDetach - 0.035f).coerceAtLeast(0.08f) else 0.76f
          val handoffTopP = if (useBottomDetachMorph) (pDetach + 0.035f).coerceAtMost(0.95f) else 0.88f
          val sharedArtworkRevealAlpha = if (useSharedMorph) {
            ((p - handoffBottomP) / (handoffTopP - handoffBottomP).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
          } else {
            null
          }
          val sheetAlpha = if (useBottomDetachMorph) {
            if (p >= pDetach) {
              1f
            } else {
              ((p - 0.04f) / (pDetach - 0.04f).coerceAtLeast(0.12f)).coerceIn(0f, 1f)
            }
          } else {
            (p / 0.06f).coerceIn(0f, 1f)
          }
          val inFlightNow = useSharedMorph && p in 0.002f..handoffTopP
          LaunchedEffect(inFlightNow) {
            sharedArtworkTransition.isMorphInFlight = inFlightNow
          }
          DisposableEffect(Unit) {
            onDispose {
              sharedArtworkTransition.isMorphInFlight = false
            }
          }

          Box(
            modifier = Modifier
              .fillMaxSize()
              .drawWithContent {
                val scrimAlpha = (0.36f * sheetProgress.value).coerceIn(0f, 0.36f)
                if (scrimAlpha > 0f) {
                  drawRect(Color.Black.copy(alpha = scrimAlpha))
                }
                drawContent()
              }
              .pointerInput(fullHeightPx) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  velocityTracker.resetTracking()
                  velocityTracker.addPosition(down.uptimeMillis, down.position)
                  var started = false
                  val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    // Swipe down to collapse, or allow pulling back while partially open
                    if (overSlop > 0f || sheetProgress.value < 0.99f) {
                      change.consume()
                      started = true
                      onSheetDragStart()
                      velocityTracker.addPosition(change.uptimeMillis, change.position)
                      onSheetDragDelta(overSlop)
                    }
                  }
                  if (drag != null && started) {
                    verticalDrag(drag.id) { change ->
                      val dy = change.positionChange().y
                      change.consume()
                      velocityTracker.addPosition(change.uptimeMillis, change.position)
                      if (dy != 0f) {
                        onSheetDragDelta(dy)
                      }
                    }
                    onSheetDragEnd(velocityTracker.calculateVelocity().y)
                  } else if (started) {
                    onSheetDragEnd(0f)
                  }
                }
              }
          ) {
            val isBackdropVideoVisible by remember {
              derivedStateOf { sheetProgress.value > 0.005f }
            }
            Box(
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  translationY = sheetTranslationYPx
                  alpha = sheetAlpha
                  if (sheetTopCornerDp > 0.25.dp) {
                    shape = RoundedCornerShape(topStart = sheetTopCornerDp, topEnd = sheetTopCornerDp)
                    clip = true
                  }
                }
            ) {
              FullScreenPlayerSheetSection(
                viewModel = viewModel,
                track = currentTrack,
                prevTrack = prevTrack,
                nextTrack = nextTrack,
                allTracks = tracks,
                upNextTracks = upNextTracks,
                historyTracks = historyTracks,
                lyrics = activeTrackLyrics,
                isFavorite = currentTrack?.let { favorites.contains(it.signature) } == true,
                favoriteCount = favorites.size,
                activeTab = uiState.activePlayerTab,
                isSplitPane = false,
                isLandscape = isLandscape,
                isBackdropVideoVisible = isBackdropVideoVisible,
                sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
                sleepTimerEndOfTrack = uiState.sleepTimerEndOfTrack,
                themeConfig = themeConfig,
                settings = appSettings,
                voiceState = voiceState,
                onMicTap = onMicTap,
                onClose = { viewModel.closeFullScreen() },
                onPickLrcFile = { onPickLrcFile(null) },
                onPickAudioFiles = onPickAudioFiles,
                sheetExpandProgress = p,
                sharedTransitionActive = useSharedMorph && targetVinylBounds != null,
                sharedArtworkRevealAlpha = sharedArtworkRevealAlpha
              )
            }

            // Floating shared-element album art detaching between MiniPlayer and Now Playing at the bottom meet point
            if (useSharedMorph && startArtBounds != null && targetVinylBounds != null && p in 0.002f..handoffTopP) {
              val morphedRect: Rect
              val morphedCornerPx: Float
              val liftWave: Float
              if (useBottomDetachMorph) {
                val actualDetachTy = (1f - pDetach) * fullHeightPx
                val liveSheetArtRect = targetVinylBounds.translate(0f, sheetTranslationYPx)
                val detachMeetRect = targetVinylBounds.translate(0f, actualDetachTy)
                val localP = (p / pDetach.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val morphP = if (p >= pDetach) {
                  1f
                } else {
                  val eased = FastOutSlowInEasing.transform(localP)
                  localP + (eased - localP) * 0.28f
                }
                val rawTargetRect = if (p >= pDetach) liveSheetArtRect else detachMeetRect
                morphedRect = lerpRect(startArtBounds, rawTargetRect, morphP)
                val targetCornerPx = if (isVinylLayout) {
                  minOf(rawTargetRect.width, rawTargetRect.height) / 2f
                } else {
                  0f
                }
                morphedCornerPx = startArtCornerPx + (targetCornerPx - startArtCornerPx) * morphP
                liftWave = if (p >= pDetach) 0f else sin(localP * PI.toFloat())
              } else {
                val maxTargetTranslationYPx = (startArtBounds.center.y - targetVinylBounds.center.y).coerceAtLeast(0f)
                val clampedTargetTranslationYPx = minOf(sheetTranslationYPx, maxTargetTranslationYPx)
                val liveTargetBounds = targetVinylBounds.translate(0f, clampedTargetTranslationYPx)
                val morphRaw = (p / 0.85f).coerceIn(0f, 1f)
                val morphInv = 1f - morphRaw
                val morphP = 1f - morphInv * morphInv * morphInv
                morphedRect = lerpRect(startArtBounds, liveTargetBounds, morphP)
                val targetCornerPx = 0f
                morphedCornerPx = startArtCornerPx + (targetCornerPx - startArtCornerPx) * morphP
                liftWave = sin(morphRaw * PI.toFloat())
              }

              val renderRect = if (isVinylLayout) {
                val side = (morphedRect.width + morphedRect.height) / 2f
                val half = side / 2f
                val c = morphedRect.center
                Rect(c.x - half, c.y - half, c.x + half, c.y + half)
              } else {
                morphedRect
              }
              val localLeftPx = (renderRect.left - shellContainerOriginInRoot.x).roundToInt()
              val localTopPx = (renderRect.top - shellContainerOriginInRoot.y).roundToInt()
              val morphedWidthDp = with(density) { renderRect.width.coerceAtLeast(1f).toDp() }
              val morphedHeightDp = with(density) { renderRect.height.coerceAtLeast(1f).toDp() }
              val morphedCornerDp = with(density) { morphedCornerPx.coerceAtLeast(0f).toDp() }
              val morphShape = if (isVinylLayout) CircleShape else RoundedCornerShape(morphedCornerDp)
              val handoffFadeOut = if (p > handoffBottomP) {
                (1f - ((p - handoffBottomP) / (handoffTopP - handoffBottomP).coerceAtLeast(0.01f))).coerceIn(0f, 1f)
              } else {
                1f
              }
              val liftScale = 1f + liftWave * 0.03f
              val morphElevationDp = (2f + liftWave * 10f).dp
              val morphArtworkPath = if (
                isExpandingTransition &&
                sharedArtworkTransition.preferTappedTrackOrigin &&
                !sharedArtworkTransition.tappedTrackArtworkPath.isNullOrBlank()
              ) {
                sharedArtworkTransition.tappedTrackArtworkPath
              } else {
                currentTrack?.artworkPath
              }

              Box(
                modifier = Modifier
                  .offset { IntOffset(localLeftPx, localTopPx) }
                  .size(width = morphedWidthDp, height = morphedHeightDp)
                  .graphicsLayer {
                    scaleX = liftScale
                    scaleY = liftScale
                    alpha = handoffFadeOut
                  }
                  .shadow(
                    elevation = morphElevationDp,
                    shape = morphShape,
                    clip = false
                  )
                  .clip(morphShape)
              ) {
                CoverArtImage(
                  artworkPath = morphArtworkPath,
                  contentDescription = currentTrack?.title ?: "Morphing album artwork",
                  showTextInEmblem = false,
                  highQuality = true,
                  modifier = Modifier.fillMaxSize()
                )
              }
            }
          }
        }
    }

    val isVoiceBannerVisible = voiceState.mode == VoiceListeningMode.ONE_SHOT ||
      voiceState.statusBannerMessage != null

    // Floating Voice Status Banner
    AnimatedVisibility(
      visible = isVoiceBannerVisible,
      enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
      exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 12.dp, start = 16.dp, end = 16.dp)
    ) {
      VoiceStatusBanner(
        voiceState = voiceState,
        onCancelOrDismiss = {
          if (voiceState.mode == VoiceListeningMode.ONE_SHOT) {
            viewModel.cancelVoiceListening()
          } else {
            viewModel.dismissVoiceBanner()
          }
        }
      )
    }

    // Floating Toast Pill Banner
    AnimatedVisibility(
      visible = uiState.toastMessage != null && !isVoiceBannerVisible,
      enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
      exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 12.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = Color(0xFF111827),
        shadowElevation = 6.dp
      ) {
        Text(
          text = uiState.toastMessage.orEmpty(),
          color = Color.White,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
      }
    }

    // Modals
    if (uiState.showSettingsModal) {
      val bitPerfectStatus by viewModel.bitPerfectStatus.collectAsStateWithLifecycle()
      val hasAudioPermission = LocalLibraryRepository.hasAudioReadPermission(context)
      val mediaStoreCount = remember(tracks) {
        tracks.count { it.folderId == LocalLibraryRepository.MEDIASTORE_SOURCE_ID }
      }
      LaunchedEffect(Unit) {
        viewModel.refreshTalkBackVoices()
        viewModel.refreshStorageStats()
      }
      SettingsDialog(
        settings = appSettings,
        themeConfig = themeConfig,
        bitPerfectStatus = bitPerfectStatus,
        selectedCategory = uiState.settingsCategoryIndex,
        sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
        sleepTimerEndOfTrack = uiState.sleepTimerEndOfTrack,
        availableTtsVoices = availableTtsVoices,
        trackCount = tracks.size,
        mediaStoreTrackCount = mediaStoreCount,
        hasAudioPermission = hasAudioPermission,
        linkedFolders = linkedFolders,
        onTestTalkBackVoice = { viewModel.testTalkBackVoice() },
        onImportSoundFont = onPickSoundFont,
        onResetSoundFont = { viewModel.resetSoundFont() },
        onImportLyricsFont = onPickLyricsFont,
        onRemoveLyricsFont = { fontId -> viewModel.removeLyricsFont(fontId) },
        onOpenSleepTimer = {
          viewModel.setShowSettingsModal(false)
          viewModel.setShowSleepTimerModal(true)
        },
        onDismiss = { viewModel.setShowSettingsModal(false) },
        onUpdateSettings = { viewModel.updateSettings(it) },
        onSelectPreset = { viewModel.applyThemePreset(it) },
        onUpdateTheme = { viewModel.updateTheme(it) },
        onPickWallpaperImage = onPickWallpaperImage,
        onPickFallbackCoverImage = onPickFallbackCoverImage,
        onPickBgVideo = onPickBgVideo,
        onRemoveBgVideo = { viewModel.removeBgVideo() },
        onSyncNow = { viewModel.syncLibrary(silentIfEmpty = false) },
        onToggleMediaStoreScan = { enabled ->
          if (enabled && !hasAudioPermission) {
            onRequestAudioPermission()
          } else {
            viewModel.setMediaStoreAutoScan(enabled)
          }
        },
        onRequestAudioPermission = onRequestAudioPermission,
        onLinkFolder = onPickFolderTree,
        onUnlinkFolder = { viewModel.unlinkFolder(it) },
        onReauthorizeFolder = onPickFolderTree,
        onPickAudioFiles = onPickAudioFiles,
        onClearLibrary = { viewModel.clearLibrary() },
        networkTransport = networkTransport,
        storageStats = storageStats,
        replayStats = replayStats,
        downloadsFolderLabel = viewModel.getDownloadsDirectoryLabel(),
        onOpenEqStudio = { viewModel.setShowEqStudioModal(true) },
        onOpenQualityPicker = { mode -> viewModel.openQualityPicker(mode) },
        onDownloadLikedSongs = { viewModel.downloadLikedYouTubeTracks() },
        onClearSongCache = { viewModel.clearSongCache() },
        onClearImageCache = { viewModel.clearImageCache() },
        onOpenCachedSongs = { viewModel.setShowCachedSongsModal(true) },
        onOpenReplayStats = { viewModel.setShowReplayStatsModal(true) },
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onResetListeningStats = { viewModel.resetListeningStats() },
        onOpenDiagnostics = { viewModel.setShowDiagnosticsModal(true) },
        onOpenLanguagePicker = { viewModel.setShowLanguagePickerModal(true) },
        onOpenQuickTutorial = {
          viewModel.setShowSettingsModal(false)
          viewModel.setShowQuickTutorialModal(true)
        },
        onOpenPolicy = {
          viewModel.setShowSettingsModal(false)
          viewModel.setShowPolicyModal(true)
        },
        onOpenSupport = {
          viewModel.setShowSettingsModal(false)
          viewModel.setShowDonationModal(true)
        }
      )
    }

    if (uiState.showEqStudioModal) {
      EqStudioDialog(
        settings = appSettings,
        bandsMeta = eqBandMetadata,
        isHardwareAttached = eqHardwareAttached,
        onSelectPreset = { name, curve -> viewModel.applyEqPreset(name, curve) },
        onUpdateBand = { idx, mb -> viewModel.updateEqBand(idx, mb) },
        onUpdateBalance = { bal -> viewModel.updateStereoBalance(bal) },
        onUpdateSettings = { viewModel.updateSettings(it) },
        onDismiss = { viewModel.setShowEqStudioModal(false) }
      )
    }

    if (uiState.showReplayStatsModal) {
      ReplayStatsDialog(
        stats = replayStats,
        onResetStats = { viewModel.resetListeningStats() },
        onDismiss = { viewModel.setShowReplayStatsModal(false) }
      )
    }

    if (uiState.showDiagnosticsModal) {
      val report = remember(uiState.showDiagnosticsModal) {
        viewModel.buildDiagnosticLogReport()
      }
      DiagnosticsReportDialog(
        reportText = report,
        onDismiss = { viewModel.setShowDiagnosticsModal(false) },
        onCopied = { viewModel.showToast("Diagnostic report copied") }
      )
    }

    uiState.qualityPickerMode?.let { mode ->
      YtQualityPickerDialog(
        mode = mode,
        settings = appSettings,
        networkTransport = networkTransport,
        onSelect = { quality ->
          when (mode) {
            "wifi" -> viewModel.updateSettings { it.copy(ytWifiAudioQuality = quality) }
            "mobile" -> viewModel.updateSettings { it.copy(ytMobileAudioQuality = quality) }
            else -> viewModel.updateSettings { it.copy(downloadQuality = quality) }
          }
        },
        onDismiss = { viewModel.openQualityPicker(null) }
      )
    }

    if (uiState.showLanguagePickerModal) {
      LanguagePickerDialog(
        selectedCode = appSettings.appLanguageCode,
        onSelect = { lang -> viewModel.updateSettings { it.copy(appLanguageCode = lang.code) } },
        onDismiss = { viewModel.setShowLanguagePickerModal(false) }
      )
    }

    if (uiState.showCachedSongsModal) {
      CachedSongsDialog(
        cachedSongs = storageStats.cachedSongs,
        totalBytes = storageStats.songCacheBytes,
        onEvictSong = { key -> viewModel.evictCachedSong(key) },
        onClearAll = { viewModel.clearSongCache() },
        onDismiss = { viewModel.setShowCachedSongsModal(false) }
      )
    }

    if (uiState.showPolicyModal) {
      PolicyLegalDialog(
        activeDocument = uiState.activePolicyDoc,
        onSelectDocument = { doc -> viewModel.selectPolicyDocument(doc) },
        onDismiss = { viewModel.setShowPolicyModal(false) }
      )
    }

    if (uiState.showDonationModal) {
      DonationDialog(
        onDismiss = { viewModel.setShowDonationModal(false) },
        onStatusMessage = { msg -> viewModel.showToast(msg) }
      )
    }

    if (uiState.showSleepTimerModal) {
      SleepTimerDialog(
        remainingSec = uiState.sleepTimerRemainingSec,
        endOfTrack = uiState.sleepTimerEndOfTrack,
        onDismiss = { viewModel.setShowSleepTimerModal(false) },
        onStartMinutes = { min -> viewModel.startSleepTimer(min) },
        onStartEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
        onCancelTimer = { viewModel.cancelSleepTimer() }
      )
    }

    if (uiState.showWelcomeSyncModal && !uiState.isSplashVisible) {
      WelcomeSyncDialog(
        settings = appSettings,
        onScanDeviceMusic = onRequestAudioPermission,
        onDismiss = { viewModel.completeSyncOnboarding(enableMediaStore = false) }
      )
    }

    if (uiState.showQuickTutorialModal && !uiState.isSplashVisible && !uiState.showWelcomeSyncModal) {
      QuickTutorialDialog(
        settings = appSettings,
        onComplete = { viewModel.completeQuickTutorial() }
      )
    }

    uiState.editingTrack?.let { editing ->
      EditTrackDialog(
        track = editing,
        initialLyrics = viewModel.getRawLyricsForTrack(editing),
        initialMidi = customMidiMap[editing.signature],
        isExportingCopy = uiState.isExportingCopy,
        onDismiss = { viewModel.openEditTrackModal(null) },
        onSave = { title, artist, album, lyrics, pendingMidi ->
          viewModel.saveEditedTrack(editing, title, artist, album, lyrics, pendingMidi)
        },
        onImportLrcIntoEdit = { cb -> onPickLrcFile(cb) },
        onRemoveLrc = { viewModel.removeTrackLyrics(editing) },
        onPickMidiIntoEdit = { cb -> onPickMidiFile(cb) },
        onDiscardDraftMidi = { path -> viewModel.discardDraftMidiFile(path, editing.signature) },
        onExportTrackCopy = onExportTrackCopy,
        onDelete = { viewModel.deleteTrack(editing) }
      )
    }

    uiState.coverSearchTrack?.let { searchTrack ->
      val coverSearchState by viewModel.coverSearchState.collectAsStateWithLifecycle()
      CoverArtSearchDialog(
        track = searchTrack,
        state = coverSearchState,
        onQueryChange = { viewModel.updateCoverSearchQuery(it) },
        onSelectFilter = { viewModel.setCoverSearchFilter(it) },
        onSearch = { viewModel.executeCoverArtSearch() },
        onSaveCandidate = { candidate -> viewModel.saveCoverArtFromYouTube(searchTrack, candidate) },
        onDismiss = { viewModel.openCoverSearchModal(null) }
      )
    }

    uiState.lyricsEditorTrack?.let { lrcTrack ->
      LyricsEditorDialog(
        track = lrcTrack,
        initialLyrics = viewModel.getRawLyricsForTrack(lrcTrack),
        onDismiss = { viewModel.openLyricsEditor(null) },
        onSaveLyrics = { raw -> viewModel.saveCustomLyrics(lrcTrack, raw) },
        onImportLrcIntoEditor = { cb -> onPickLrcFile(cb) }
      )
    }

    if (uiState.showLyricsProviderModal) {
      val lyricsMeta by viewModel.activeTrackLyricsMeta.collectAsStateWithLifecycle()
      LyricsProviderDialog(
        track = currentTrack,
        onlineState = lyricsMeta.trackOnlineState,
        onSelectOrFetch = { provider -> viewModel.selectOrFetchLyricsProvider(provider) },
        onRefreshAll = { viewModel.refreshOnlineLyricsForCurrentTrack() },
        onDismiss = { viewModel.setShowLyricsProviderModal(false) }
      )
    }

    uiState.playlistPickerTrack?.let { pickerTrack ->
      PlaylistPickerDialog(
        track = pickerTrack,
        playlists = playlists,
        onDismiss = { viewModel.openPlaylistPicker(null) },
        onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl, pickerTrack) },
        onCreatePlaylistAndAdd = { name -> viewModel.createPlaylist(name, pickerTrack.signature) }
      )
    }

    uiState.songInfoTrack?.let { infoTrack ->
      val infoMeta = if (infoTrack.id == currentTrack?.id) {
        activeTrackLyricsMeta
      } else {
        com.example.viewmodel.ActiveLyricsSourceMeta()
      }
      SongInfoDialog(
        track = infoTrack,
        attachedMidi = customMidiMap[infoTrack.signature],
        lyricsMeta = infoMeta,
        lyricsOffsetMs = lyricsOffsetsMs[infoTrack.signature] ?: 0L,
        onCopyInfo = { summary ->
          copyTextToClipboard("Song Info", summary, "Song info copied to clipboard")
        },
        onDismiss = { viewModel.openSongInfoModal(null) }
      )
    }

    uiState.lyricsOffsetTrack?.let { offsetTrack ->
      val playbackStateSnapshot by viewModel.playbackState.collectAsStateWithLifecycle()
      val offsetLyrics = remember(offsetTrack.id, currentTrack?.id, activeTrackLyrics) {
        if (offsetTrack.id == currentTrack?.id) activeTrackLyrics else emptyList()
      }
      LyricsOffsetDialog(
        track = offsetTrack,
        currentOffsetMs = lyricsOffsetsMs[offsetTrack.signature] ?: 0L,
        lyrics = offsetLyrics,
        playbackState = playbackStateSnapshot,
        positionMsProvider = { playbackStateSnapshot.currentPositionMs },
        onOffsetChange = { newOffset -> viewModel.setLyricsOffsetMs(offsetTrack, newOffset) },
        onReset = { viewModel.setLyricsOffsetMs(offsetTrack, 0L) },
        onDismiss = { viewModel.openLyricsOffsetModal(null) }
      )
    }

    uiState.confirmRemoveLibraryTrack?.let { remTrack ->
      ConfirmTrackActionDialog(
        title = "Remove from Library?",
        track = remTrack,
        message = "This removes the song from your app library and playlists. Your audio file stays untouched on your device.",
        confirmLabel = "Remove",
        isDanger = false,
        testTagPrefix = "confirm_remove_library",
        onConfirm = {
          viewModel.removeTrackFromLibrary(remTrack)
          viewModel.openConfirmRemoveLibraryModal(null)
        },
        onDismiss = { viewModel.openConfirmRemoveLibraryModal(null) }
      )
    }

    uiState.confirmDeleteMobileTrack?.let { delTrack ->
      ConfirmTrackActionDialog(
        title = "Delete from Mobile?",
        track = delTrack,
        message = "This permanently deletes the audio file from your phone storage and removes it from your library. This cannot be undone.",
        confirmLabel = "Delete File",
        isDanger = true,
        testTagPrefix = "confirm_delete_mobile",
        onConfirm = {
          val target = delTrack
          viewModel.openConfirmDeleteMobileModal(null)
          onRequestDeleteTrackFromDevice(target)
        },
        onDismiss = { viewModel.openConfirmDeleteMobileModal(null) }
      )
    }

    // Launch Splash Overlay (1.2s animated emblem + equalizer wave)
    SplashScreenOverlay(
      visible = uiState.isSplashVisible,
      isInitialDataReady = uiState.isInitialDataReady,
      onSplashFinished = { viewModel.dismissSplash() }
    )
      }
    }
  }
}

@Composable
private fun AppHeaderSection(
  isImporting: Boolean,
  importDone: Int,
  importTotal: Int,
  importLabel: String,
  voiceState: VoiceUiState,
  isLandscape: Boolean,
  onMicTap: () -> Unit,
  onOpenDonation: () -> Unit,
  onOpenPolicy: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT

  Column(verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 9.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .padding(end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = buildAnnotatedString {
            append("artSie ")
            withStyle(SpanStyle(color = palette.accent)) { append("Music") }
            append(" pro")
          },
          style = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontSize = if (isLandscape) 22.sp else 21.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.text,
            letterSpacing = (-0.6).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "Local Library  •  Online  •  Voice",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (isVoiceActive) palette.accent else Color.Transparent)
            .tvFocusHighlight(shape = CircleShape)
            .clickable(onClick = onMicTap)
            .testTag("header_voice_mic_button")
            .padding(horizontal = 9.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
            contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
            tint = if (isVoiceActive) palette.onAccent else palette.text,
            modifier = Modifier.size(17.dp)
          )
        }

        val donationCd = stringResource(R.string.donation_button_cd)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .tvFocusHighlight(shape = CircleShape)
            .clickable(onClick = onOpenDonation)
            .semantics { contentDescription = donationCd }
            .testTag("header_donation_button")
            .padding(horizontal = 9.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "☕",
            style = TextStyle(
              fontSize = 14.sp,
              lineHeight = 16.sp,
              platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
          )
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .tvFocusHighlight(shape = CircleShape)
            .clickable(onClick = onOpenPolicy)
            .testTag("header_policy_button")
            .padding(horizontal = 9.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.Policy,
            contentDescription = "Privacy Policy and Terms",
            tint = palette.text,
            modifier = Modifier.size(17.dp)
          )
        }
      }
    }

    AnimatedVisibility(visible = isImporting) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val progress = if (importTotal > 0) (importDone.toFloat() / importTotal).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
          progress = { progress },
          color = palette.accent,
          trackColor = palette.border,
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
        )
        Text(text = importLabel, fontSize = 11.sp, color = palette.muted)
      }
    }
  }
}

@Composable
private fun PermissionFallbackBanner(
  onLinkFolder: () -> Unit,
  onRetryPermission: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Text(
      text = "Device scan access wasn't granted. Link a music folder or retry.",
      fontSize = 11.sp,
      color = palette.text,
      lineHeight = 14.sp,
      modifier = Modifier.weight(1f)
    )
    PillButton(
      onClick = onLinkFolder,
      primary = true,
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
      modifier = Modifier.testTag("fallback_link_folder_button")
    ) {
      Text("Link Folder", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
    PillButton(
      onClick = onRetryPermission,
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
      modifier = Modifier.testTag("fallback_retry_permission_button")
    ) {
      Text("Retry", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
private fun MainBottomTabBar(
  tabs: List<MainTab> = MainTab.entries,
  activeTab: MainTab,
  isLandscape: Boolean,
  applyNavigationBarsPadding: Boolean,
  onSelectTab: (MainTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val strings = LocalAppStrings.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
      .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          horizontal = 4.dp,
          vertical = if (isLandscape) 3.dp else 5.dp
        ),
      horizontalArrangement = Arrangement.spacedBy(1.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEach { tab ->
        val selected = tab == activeTab
        val icon = when (tab) {
          MainTab.PLAYLISTS -> AppIcons.QueueMusic
          MainTab.SONGS -> AppIcons.MusicNote
          MainTab.ARTISTS -> AppIcons.PersonOutline
          MainTab.FOLDERS -> AppIcons.Folder
          MainTab.SETTINGS -> AppIcons.Settings
          MainTab.ONLINE -> AppIcons.Podcasts
        }
        val tabLabel = when (tab) {
          MainTab.PLAYLISTS -> strings.tabPlaylists
          MainTab.SONGS -> strings.tabSongs
          MainTab.ARTISTS -> strings.tabArtists
          MainTab.FOLDERS -> strings.tabFolders
          MainTab.SETTINGS -> strings.settingsTitle
          MainTab.ONLINE -> strings.tabOnline
        }
        Column(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .tvFocusHighlight(shape = RoundedCornerShape(14.dp))
            .clickable { onSelectTab(tab) }
            .testTag("main_tab_${tab.name.lowercase()}")
            .padding(vertical = if (isLandscape) 2.dp else 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(if (selected) palette.accent else Color.Transparent)
              .padding(
                horizontal = if (isLandscape) 8.dp else 10.dp,
                vertical = if (isLandscape) 2.dp else 3.dp
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = icon,
              contentDescription = tabLabel,
              tint = if (selected) palette.onAccent else palette.muted,
              modifier = Modifier.size(if (isLandscape) 16.dp else 18.dp)
            )
          }
          Text(
            text = tabLabel,
            style = TextStyle(
              fontFamily = PlusJakartaFontFamily,
              fontSize = if (isLandscape) 9.sp else 9.5.sp,
              lineHeight = if (isLandscape) 10.5.sp else 11.5.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              color = if (selected) palette.accent else palette.muted,
              platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun MiniPlayerSection(
  viewModel: MusicPlayerViewModel,
  currentTrack: Track?,
  hasTracks: Boolean,
  backdropLayer: GraphicsLayer? = null,
  backdropOriginInRoot: Offset = Offset.Zero,
  pauseLiquidAnimation: Boolean = false,
  onSheetDragStart: () -> Unit,
  onSheetDragDelta: (Float) -> Unit,
  onSheetDragEnd: (Float) -> Unit,
  onEmptyLibraryAction: () -> Unit,
  applyNavigationBarsPadding: Boolean = false,
  modifier: Modifier = Modifier
) {
  val playbackMeta by remember(viewModel) {
    viewModel.playbackState.map { it.copy(currentPositionMs = 0L) }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = PlaybackUiState())
  val positionMsState = remember(viewModel) {
    viewModel.playbackState.map { it.currentPositionMs }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = 0L)
  val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
  MiniPlayerBar(
    currentTrack = currentTrack,
    hasTracks = hasTracks,
    playbackState = playbackMeta,
    positionMsProvider = { positionMsState.value },
    voiceState = voiceState,
    backdropLayer = backdropLayer,
    backdropOriginInRoot = backdropOriginInRoot,
    pauseLiquidAnimation = pauseLiquidAnimation,
    onExpandFullScreen = { viewModel.openFullScreen() },
    onSheetDragStart = onSheetDragStart,
    onSheetDragDelta = onSheetDragDelta,
    onSheetDragEnd = onSheetDragEnd,
    onTogglePlayPause = { viewModel.togglePlayPause() },
    onNext = { viewModel.playNext() },
    onEmptyLibraryAction = onEmptyLibraryAction,
    applyNavigationBarsPadding = applyNavigationBarsPadding,
    modifier = modifier
  )
}

@Composable
private fun VoiceStatusBanner(
  voiceState: VoiceUiState,
  onCancelOrDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val isListening = voiceState.mode == VoiceListeningMode.ONE_SHOT
  val pulseTransition = rememberInfiniteTransition(label = "voiceBannerPulse")
  val pulseAlpha by pulseTransition.animateFloat(
    initialValue = 0.55f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(650), AnimRepeatMode.Reverse),
    label = "voicePulseAlpha"
  )

  val borderColor = when {
    isListening -> palette.accent
    voiceState.isBannerError -> Color(0xFFEF4444)
    else -> palette.teal
  }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = Color(0xFF111827).copy(alpha = 0.94f),
    border = BorderStroke(1.2.dp, borderColor.copy(alpha = if (isListening) pulseAlpha else 0.85f)),
    shadowElevation = 8.dp,
    modifier = Modifier
      .clip(RoundedCornerShape(22.dp))
      .clickable(onClick = onCancelOrDismiss)
      .testTag("voice_status_banner")
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(CircleShape)
          .background(borderColor.copy(alpha = if (isListening) 0.25f else 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = AppIcons.Mic,
          contentDescription = null,
          tint = borderColor,
          modifier = Modifier.size(16.dp)
        )
      }

      Column(modifier = Modifier.weight(1f, fill = false)) {
        val headline = voiceState.statusBannerMessage ?: "Listening…"
        Text(
          text = headline,
          color = Color.White,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (voiceState.liveTranscript.isNotBlank()) {
          Text(
            text = "\"${voiceState.liveTranscript}\"",
            color = palette.teal,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = "Dismiss voice banner",
        tint = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

@Composable
private fun FullScreenPlayerSheetSection(
  viewModel: MusicPlayerViewModel,
  track: Track?,
  prevTrack: Track? = null,
  nextTrack: Track? = null,
  allTracks: List<Track>,
  upNextTracks: List<Track>,
  historyTracks: List<Track> = emptyList(),
  lyrics: List<LyricLine>,
  isFavorite: Boolean,
  favoriteCount: Int,
  activeTab: PlayerSheetTab,
  isSplitPane: Boolean,
  isLandscape: Boolean,
  isBackdropVideoVisible: Boolean,
  sleepTimerRemainingSec: Long?,
  sleepTimerEndOfTrack: Boolean,
  themeConfig: ThemeConfig,
  settings: AppSettings,
  voiceState: VoiceUiState,
  onMicTap: () -> Unit,
  onClose: () -> Unit,
  onPickLrcFile: () -> Unit,
  onPickAudioFiles: () -> Unit,
  sheetExpandProgress: Float = 1f,
  sharedTransitionActive: Boolean = false,
  sharedArtworkRevealAlpha: Float? = null
) {
  val playbackMeta by remember(viewModel) {
    viewModel.playbackState.map { it.copy(currentPositionMs = 0L) }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = PlaybackUiState())
  val positionMsState = remember(viewModel) {
    viewModel.playbackState.map { it.currentPositionMs }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = 0L)
  val spectrumState = viewModel.spectrumFrame.collectAsStateWithLifecycle()
  val bitPerfectStatus by viewModel.bitPerfectStatus.collectAsStateWithLifecycle()
  val lyricsMeta by viewModel.activeTrackLyricsMeta.collectAsStateWithLifecycle()
  val lyricsOffsetMs by viewModel.activeTrackLyricsOffsetMs.collectAsStateWithLifecycle()
  val context = LocalContext.current

  FullScreenPlayerSheet(
    track = track,
    prevTrack = prevTrack,
    nextTrack = nextTrack,
    allTracks = allTracks,
    upNextTracks = upNextTracks,
    historyTracks = historyTracks,
    playbackState = playbackMeta,
    positionMsProvider = { positionMsState.value },
    spectrumProvider = { spectrumState.value },
    lyrics = lyrics,
    isFavorite = isFavorite,
    favoriteCount = favoriteCount,
    activeTab = activeTab,
    isSplitPane = isSplitPane,
    isLandscape = isLandscape,
    isBackdropVideoVisible = isBackdropVideoVisible,
    sleepTimerRemainingSec = sleepTimerRemainingSec,
    sleepTimerEndOfTrack = sleepTimerEndOfTrack,
    themeConfig = themeConfig,
    settings = settings,
    onClose = onClose,
    onSelectTab = { viewModel.selectPlayerTab(it) },
    onOpenSleepTimer = { viewModel.setShowSleepTimerModal(true) },
    onTogglePlayPause = { viewModel.togglePlayPause() },
    onPrev = { viewModel.playPrev() },
    onSwipePrev = { viewModel.playPrev(forceSkip = true) },
    onNext = { viewModel.playNext() },
    onSeekBy = { viewModel.seekBy(it) },
    onSeekTo = { viewModel.seekTo(it) },
    onSetVolume = { viewModel.setVolume(it) },
    onToggleShuffle = { viewModel.toggleShuffle() },
    onCycleRepeat = { viewModel.cycleRepeat() },
    onToggleFavorite = { track?.let { viewModel.toggleFavorite(it) } },
    onEditTrack = { track?.let { viewModel.openEditTrackModal(it) } },
    onSearchCoverArt = { track?.let { viewModel.openCoverSearchModal(it) } },
    onEditLyrics = { track?.let { viewModel.openLyricsEditor(it) } },
    onImportLrc = onPickLrcFile,
    onAddToPlaylist = { track?.let { viewModel.openPlaylistPicker(it) } },
    onOpenSettings = { viewModel.setShowSettingsModal(true, 2) },
    onShuffleAll = { viewModel.shuffleAllTracks() },
    onShuffleFavorites = { viewModel.shuffleFavoriteTracks() },
    onReshuffleUpNext = { viewModel.reshuffleUpNext() },
    onAddRandomToQueue = { viewModel.addRandomTracksToQueue() },
    onSaveQueueAsPlaylist = { viewModel.saveQueueAsPlaylist() },
    onClearUpNext = { viewModel.clearUpNextQueue() },
    onSkipToQueueTrack = { viewModel.skipToQueueTrack(it) },
    onPlayTrackNextInQueue = { viewModel.playTrackNextInQueue(it) },
    onReorderUpNextQueue = { viewModel.reorderUpNextQueue(it) },
    onRemoveFromQueue = { viewModel.removeTrackFromQueue(it) },
    onPickAudioFiles = onPickAudioFiles,
    onSwitchPlaybackSource = { viewModel.switchPlaybackSource(it) },
    bitPerfectStatus = bitPerfectStatus,
    onOpenAudioSettings = { viewModel.setShowSettingsModal(true, 0) },
    onLockedVolumeAttempt = { viewModel.notifyBitPerfectVolumeLocked() },
    voiceState = voiceState,
    onMicTap = onMicTap,
    lyricsMeta = lyricsMeta,
    onOpenLyricsProvider = { viewModel.setShowLyricsProviderModal(true) },
    onSwitchNowPlayingLayout = {
      viewModel.updateSettings { current ->
        val nextLayout = when (current.nowPlayingLayout) {
          NowPlayingLayout.DEFAULT -> NowPlayingLayout.VINYL_TURNTABLE
          NowPlayingLayout.VINYL_TURNTABLE -> NowPlayingLayout.CURVED_COVER
          NowPlayingLayout.CURVED_COVER -> NowPlayingLayout.DEFAULT
        }
        current.copy(nowPlayingLayout = nextLayout)
      }
    },
    onSelectNowPlayingLayout = { chosen ->
      viewModel.updateSettings { current -> current.copy(nowPlayingLayout = chosen) }
    },
    onApplyNowPlayingLayoutOptions = { chosenLayout, chosenAppearance, chosenSpinCoverArt ->
      viewModel.updateSettings { current ->
        current.copy(
          nowPlayingLayout = chosenLayout,
          vinylAppearance = chosenAppearance,
          spinCoverArt = chosenSpinCoverArt
        )
      }
    },
    onToggleNowPlayingOrientation = { viewModel.toggleNowPlayingOrientation() },
    lyricsOffsetMs = lyricsOffsetMs,
    onOpenAlbum = { track?.let { viewModel.openAlbumForTrack(it) } },
    onOpenArtist = { track?.let { viewModel.openArtistForTrack(it) } },
    onOpenSongInfo = { track?.let { viewModel.openSongInfoModal(it) } },
    onOpenLyricsOffset = { track?.let { viewModel.openLyricsOffsetModal(it) } },
    onCopyLog = {
      val report = viewModel.buildDiagnosticLogReport()
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      cm?.setPrimaryClip(ClipData.newPlainText("artSie Diagnostic Log", report))
      viewModel.showToast("Diagnostic log copied to clipboard")
    },
    onRequestRemoveFromLibrary = { track?.let { viewModel.openConfirmRemoveLibraryModal(it) } },
    onRequestDeleteFromDevice = { track?.let { viewModel.openConfirmDeleteMobileModal(it) } },
    sheetExpandProgress = sheetExpandProgress,
    sharedTransitionActive = sharedTransitionActive,
    sharedArtworkRevealAlpha = sharedArtworkRevealAlpha
  )
}

@Composable
private fun LibraryPagerContent(
  pagerState: androidx.compose.foundation.pager.PagerState,
  cornerRadiusDp: Float,
  isLandscape: Boolean,
  isSplitPane: Boolean,
  bottomContentPadding: androidx.compose.ui.unit.Dp = 12.dp,
  viewModel: MusicPlayerViewModel,
  onPickAudioFiles: () -> Unit,
  onLinkFolder: () -> Unit,
  onRequestAudioPermission: () -> Unit,
  onPickSoundFont: () -> Unit,
  onPickLyricsFont: () -> Unit,
  onPickWallpaperImage: () -> Unit,
  onPickFallbackCoverImage: () -> Unit,
  onPickBgVideo: () -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  modifier: Modifier = Modifier
) {
  val scrollStates = rememberLibraryScrollStates()
  val favorites by viewModel.favorites.collectAsStateWithLifecycle()
  val isRefreshing by remember(viewModel) {
    viewModel.uiState.map { it.isRefreshing }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = false)
  val totalTrackCount by remember(viewModel) {
    viewModel.tracks.map { it.size }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = 0)
  val activeTrackPlayback by remember(viewModel) {
    viewModel.playbackState
      .map { it.currentTrackId to it.isPlaying }
      .distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = null to false)

  val appModeOnlineEnabled by remember(viewModel) {
    viewModel.appSettings.map { it.appModeOnlineEnabled }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = true)
  val tabs = remember(appModeOnlineEnabled) {
    if (appModeOnlineEnabled) MainTab.entries
    else MainTab.entries.filter { it != MainTab.ONLINE }
  }
  val tabCount = tabs.size

  HorizontalPager(
    state = pagerState,
    beyondViewportPageCount = 1,
    userScrollEnabled = false,
    modifier = modifier.fillMaxWidth()
  ) { pageIdx ->
    val tab = tabs[pageIdx.coerceIn(0, tabCount - 1)]

    Box(modifier = Modifier.fillMaxSize()) {
      when (tab) {
        MainTab.PLAYLISTS -> {
          val playlistSubTab by remember(viewModel) {
            viewModel.uiState.map { it.playlistSubTab }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = PlaylistSubTab.LAST_ADDED)
          val subFilter by remember(viewModel) {
            viewModel.uiState.map { it.subFilter }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = null)
          val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
          val recentDateGroups by viewModel.recentDateGroups.collectAsStateWithLifecycle()
          val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
          val playlists by viewModel.playlists.collectAsStateWithLifecycle()
          val playlistCards by viewModel.playlistCards.collectAsStateWithLifecycle()
          val subFilterTracks by viewModel.subFilterTracks.collectAsStateWithLifecycle()

          LibraryTabHost(
            tab = tab,
            totalTrackCount = totalTrackCount,
            recentTracks = recentTracks,
            recentDateGroups = recentDateGroups,
            favoriteTracks = favoriteTracks,
            playlists = playlists,
            playlistCards = playlistCards,
            filteredSongs = emptyList(),
            artistGroups = emptyList(),
            subFilterTracks = subFilterTracks,
            favorites = favorites,
            currentTrackId = activeTrackPlayback.first,
            isPlaying = activeTrackPlayback.second,
            playlistSubTab = playlistSubTab,
            subFilter = subFilter,
            searchQuery = "",
            sortOrder = SortOrder.ADDED_DESC,
            isRefreshing = isRefreshing,
            scrollStates = scrollStates,
            isLandscape = isLandscape,
            bottomContentPadding = bottomContentPadding,
            onRefresh = { viewModel.syncLinkedFolders(silentIfEmpty = false) },
            onSelectPlaylistSubTab = { viewModel.selectPlaylistSubTab(it) },
            onOpenSubFilter = { type, value -> viewModel.openSubFilter(type, value) },
            onClearSubFilter = { viewModel.clearSubFilter() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSortOrderChange = { viewModel.updateSortOrder(it) },
            onPlayTrack = { track, queue ->
              viewModel.playTrack(track, queue)
              if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onEditTrack = { viewModel.openEditTrackModal(it) },
            onPickPlaylistForTrack = { viewModel.openPlaylistPicker(it) },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onRemoveFromPlaylist = { pl, track -> viewModel.removeTrackFromPlaylist(pl, track) },
            onDeletePlaylist = { viewModel.deletePlaylist(it) },
            onShuffleAll = { viewModel.shuffleAllTracks() },
            onShuffleTracks = { viewModel.shuffleTracks(it) },
            onPickAudioFiles = onPickAudioFiles
          )
        }

        MainTab.SONGS -> {
          val songsState by remember(viewModel) {
            viewModel.uiState.map { it.searchQuery to it.sortOrder }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = "" to SortOrder.ADDED_DESC)
          val subFilter by remember(viewModel) {
            viewModel.uiState.map { it.subFilter }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = null)
          val filteredSongs by viewModel.filteredSongs.collectAsStateWithLifecycle()
          val subFilterTracks by viewModel.subFilterTracks.collectAsStateWithLifecycle()

          LibraryTabHost(
            tab = tab,
            totalTrackCount = totalTrackCount,
            recentTracks = emptyList(),
            recentDateGroups = emptyList(),
            favoriteTracks = emptyList(),
            playlists = emptyList(),
            playlistCards = emptyList(),
            filteredSongs = filteredSongs,
            artistGroups = emptyList(),
            subFilterTracks = subFilterTracks,
            favorites = favorites,
            currentTrackId = activeTrackPlayback.first,
            isPlaying = activeTrackPlayback.second,
            playlistSubTab = PlaylistSubTab.LAST_ADDED,
            subFilter = subFilter,
            searchQuery = songsState.first,
            sortOrder = songsState.second,
            isRefreshing = isRefreshing,
            scrollStates = scrollStates,
            isLandscape = isLandscape,
            bottomContentPadding = bottomContentPadding,
            onRefresh = { viewModel.syncLinkedFolders(silentIfEmpty = false) },
            onSelectPlaylistSubTab = { viewModel.selectPlaylistSubTab(it) },
            onOpenSubFilter = { type, value -> viewModel.openSubFilter(type, value) },
            onClearSubFilter = { viewModel.clearSubFilter() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSortOrderChange = { viewModel.updateSortOrder(it) },
            onPlayTrack = { track, queue ->
              viewModel.playTrack(track, queue)
              if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onEditTrack = { viewModel.openEditTrackModal(it) },
            onPickPlaylistForTrack = { viewModel.openPlaylistPicker(it) },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onRemoveFromPlaylist = { pl, track -> viewModel.removeTrackFromPlaylist(pl, track) },
            onDeletePlaylist = { viewModel.deletePlaylist(it) },
            onShuffleAll = { viewModel.shuffleAllTracks() },
            onShuffleTracks = { viewModel.shuffleTracks(it) },
            onPickAudioFiles = onPickAudioFiles
          )
        }

        MainTab.ARTISTS -> {
          val subFilter by remember(viewModel) {
            viewModel.uiState.map { it.subFilter }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = null)
          val artistGroups by viewModel.artistGroups.collectAsStateWithLifecycle()
          val subFilterTracks by viewModel.subFilterTracks.collectAsStateWithLifecycle()

          LibraryTabHost(
            tab = tab,
            totalTrackCount = totalTrackCount,
            recentTracks = emptyList(),
            recentDateGroups = emptyList(),
            favoriteTracks = emptyList(),
            playlists = emptyList(),
            playlistCards = emptyList(),
            filteredSongs = emptyList(),
            artistGroups = artistGroups,
            subFilterTracks = subFilterTracks,
            favorites = favorites,
            currentTrackId = activeTrackPlayback.first,
            isPlaying = activeTrackPlayback.second,
            playlistSubTab = PlaylistSubTab.LAST_ADDED,
            subFilter = subFilter,
            searchQuery = "",
            sortOrder = SortOrder.ADDED_DESC,
            isRefreshing = isRefreshing,
            scrollStates = scrollStates,
            isLandscape = isLandscape,
            bottomContentPadding = bottomContentPadding,
            onRefresh = { viewModel.syncLinkedFolders(silentIfEmpty = false) },
            onSelectPlaylistSubTab = { viewModel.selectPlaylistSubTab(it) },
            onOpenSubFilter = { type, value -> viewModel.openSubFilter(type, value) },
            onClearSubFilter = { viewModel.clearSubFilter() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSortOrderChange = { viewModel.updateSortOrder(it) },
            onPlayTrack = { track, queue ->
              viewModel.playTrack(track, queue)
              if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onEditTrack = { viewModel.openEditTrackModal(it) },
            onPickPlaylistForTrack = { viewModel.openPlaylistPicker(it) },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onRemoveFromPlaylist = { pl, track -> viewModel.removeTrackFromPlaylist(pl, track) },
            onDeletePlaylist = { viewModel.deletePlaylist(it) },
            onShuffleAll = { viewModel.shuffleAllTracks() },
            onShuffleTracks = { viewModel.shuffleTracks(it) },
            onPickAudioFiles = onPickAudioFiles
          )
        }

        MainTab.FOLDERS -> {
          val subFilter by remember(viewModel) {
            viewModel.uiState.map { it.subFilter }.distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = null)
          val folderGroups by viewModel.folderGroups.collectAsStateWithLifecycle()
          val subFilterTracks by viewModel.subFilterTracks.collectAsStateWithLifecycle()

          LibraryTabHost(
            tab = tab,
            totalTrackCount = totalTrackCount,
            recentTracks = emptyList(),
            recentDateGroups = emptyList(),
            favoriteTracks = emptyList(),
            playlists = emptyList(),
            playlistCards = emptyList(),
            filteredSongs = emptyList(),
            artistGroups = emptyList(),
            folderGroups = folderGroups,
            subFilterTracks = subFilterTracks,
            favorites = favorites,
            currentTrackId = activeTrackPlayback.first,
            isPlaying = activeTrackPlayback.second,
            playlistSubTab = PlaylistSubTab.LAST_ADDED,
            subFilter = subFilter,
            searchQuery = "",
            sortOrder = SortOrder.ADDED_DESC,
            isRefreshing = isRefreshing,
            scrollStates = scrollStates,
            isLandscape = isLandscape,
            bottomContentPadding = bottomContentPadding,
            onRefresh = { viewModel.syncLinkedFolders(silentIfEmpty = false) },
            onSelectPlaylistSubTab = { viewModel.selectPlaylistSubTab(it) },
            onOpenSubFilter = { type, value -> viewModel.openSubFilter(type, value) },
            onClearSubFilter = { viewModel.clearSubFilter() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSortOrderChange = { viewModel.updateSortOrder(it) },
            onPlayTrack = { track, queue ->
              viewModel.playTrack(track, queue)
              if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onEditTrack = { viewModel.openEditTrackModal(it) },
            onPickPlaylistForTrack = { viewModel.openPlaylistPicker(it) },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onRemoveFromPlaylist = { pl, track -> viewModel.removeTrackFromPlaylist(pl, track) },
            onDeletePlaylist = { viewModel.deletePlaylist(it) },
            onShuffleAll = { viewModel.shuffleAllTracks() },
            onShuffleTracks = { viewModel.shuffleTracks(it) },
            onPickAudioFiles = onPickAudioFiles,
            onLinkFolder = onLinkFolder,
            onRemoveFolder = { viewModel.removeFolderAndContents(it) }
          )
        }

        MainTab.SETTINGS -> {
          val context = LocalContext.current
          val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
          val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
          val bitPerfectStatus by viewModel.bitPerfectStatus.collectAsStateWithLifecycle()
          val availableTtsVoices by viewModel.availableTtsVoices.collectAsStateWithLifecycle()
          val tracks by viewModel.tracks.collectAsStateWithLifecycle()
          val linkedFolders by viewModel.linkedFolders.collectAsStateWithLifecycle()
          val networkTransport by viewModel.networkTransport.collectAsStateWithLifecycle()
          val replayStats by viewModel.replayStats.collectAsStateWithLifecycle()
          val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
          val sleepTimerState by remember(viewModel) {
            viewModel.uiState
              .map { it.sleepTimerRemainingSec to it.sleepTimerEndOfTrack }
              .distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = null to false)
          val hasAudioPermission = LocalLibraryRepository.hasAudioReadPermission(context)
          val mediaStoreCount = remember(tracks) {
            tracks.count { it.folderId == LocalLibraryRepository.MEDIASTORE_SOURCE_ID }
          }
          LaunchedEffect(Unit) {
            viewModel.refreshTalkBackVoices()
            viewModel.refreshStorageStats()
          }

          LibraryGlassFrame(modifier = Modifier.fillMaxSize()) {
            UnifiedSettingsContent(
              settings = appSettings,
              themeConfig = themeConfig,
              bitPerfectStatus = bitPerfectStatus,
              listState = scrollStates.settingsListState,
              contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = bottomContentPadding),
              sleepTimerRemainingSec = sleepTimerState.first,
              sleepTimerEndOfTrack = sleepTimerState.second,
              availableTtsVoices = availableTtsVoices,
              trackCount = tracks.size,
              mediaStoreTrackCount = mediaStoreCount,
              hasAudioPermission = hasAudioPermission,
              linkedFolders = linkedFolders,
              onTestTalkBackVoice = { viewModel.testTalkBackVoice() },
              onImportSoundFont = onPickSoundFont,
              onResetSoundFont = { viewModel.resetSoundFont() },
              onImportLyricsFont = onPickLyricsFont,
              onRemoveLyricsFont = { fontId -> viewModel.removeLyricsFont(fontId) },
              onOpenSleepTimer = { viewModel.setShowSleepTimerModal(true) },
              onUpdateSettings = { viewModel.updateSettings(it) },
              onSelectPreset = { viewModel.applyThemePreset(it) },
              onUpdateTheme = { viewModel.updateTheme(it) },
              onPickWallpaperImage = onPickWallpaperImage,
              onPickFallbackCoverImage = onPickFallbackCoverImage,
              onPickBgVideo = onPickBgVideo,
              onRemoveBgVideo = { viewModel.removeBgVideo() },
              onSyncNow = { viewModel.syncLibrary(silentIfEmpty = false) },
              onToggleMediaStoreScan = { enabled ->
                if (enabled && !hasAudioPermission) {
                  onRequestAudioPermission()
                } else {
                  viewModel.setMediaStoreAutoScan(enabled)
                }
              },
              onRequestAudioPermission = onRequestAudioPermission,
              onLinkFolder = onLinkFolder,
              onUnlinkFolder = { viewModel.unlinkFolder(it) },
              onReauthorizeFolder = onLinkFolder,
              onPickAudioFiles = onPickAudioFiles,
              onClearLibrary = { viewModel.clearLibrary() },
              networkTransport = networkTransport,
              storageStats = storageStats,
              replayStats = replayStats,
              downloadsFolderLabel = viewModel.getDownloadsDirectoryLabel(),
              onOpenEqStudio = { viewModel.setShowEqStudioModal(true) },
              onOpenQualityPicker = { mode -> viewModel.openQualityPicker(mode) },
              onDownloadLikedSongs = { viewModel.downloadLikedYouTubeTracks() },
              onClearSongCache = { viewModel.clearSongCache() },
              onClearImageCache = { viewModel.clearImageCache() },
              onOpenCachedSongs = { viewModel.setShowCachedSongsModal(true) },
              onOpenReplayStats = { viewModel.setShowReplayStatsModal(true) },
              onExportBackup = onExportBackup,
              onImportBackup = onImportBackup,
              onResetListeningStats = { viewModel.resetListeningStats() },
              onOpenDiagnostics = { viewModel.setShowDiagnosticsModal(true) },
              onOpenLanguagePicker = { viewModel.setShowLanguagePickerModal(true) },
              onOpenQuickTutorial = { viewModel.setShowQuickTutorialModal(true) },
              onOpenPolicy = { viewModel.setShowPolicyModal(true) },
              onOpenSupport = { viewModel.setShowDonationModal(true) },
              modifier = Modifier.fillMaxSize()
            )
          }
        }

        MainTab.ONLINE -> {
          val ytState by viewModel.youtubeState.collectAsStateWithLifecycle()
          val ytDownloads by viewModel.youtubeDownloads.collectAsStateWithLifecycle()
          val ytSignedIn by viewModel.isYouTubeSignedIn.collectAsStateWithLifecycle()
          val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

          LibraryTabHost(
            tab = tab,
            totalTrackCount = totalTrackCount,
            recentTracks = emptyList(),
            recentDateGroups = emptyList(),
            favoriteTracks = emptyList(),
            playlists = emptyList(),
            playlistCards = emptyList(),
            filteredSongs = emptyList(),
            artistGroups = emptyList(),
            subFilterTracks = emptyList(),
            favorites = favorites,
            currentTrackId = activeTrackPlayback.first,
            isPlaying = activeTrackPlayback.second,
            playlistSubTab = PlaylistSubTab.LAST_ADDED,
            subFilter = null,
            searchQuery = "",
            sortOrder = SortOrder.ADDED_DESC,
            isRefreshing = false,
            scrollStates = scrollStates,
            isLandscape = isLandscape,
            bottomContentPadding = bottomContentPadding,
            onRefresh = { viewModel.refreshOnlineTab() },
            onSelectPlaylistSubTab = { viewModel.selectPlaylistSubTab(it) },
            onOpenSubFilter = { type, value -> viewModel.openSubFilter(type, value) },
            onClearSubFilter = { viewModel.clearSubFilter() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSortOrderChange = { viewModel.updateSortOrder(it) },
            onPlayTrack = { track, queue ->
              viewModel.playTrack(track, queue)
              if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onEditTrack = { viewModel.openEditTrackModal(it) },
            onPickPlaylistForTrack = { viewModel.openPlaylistPicker(it) },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onRemoveFromPlaylist = { pl, track -> viewModel.removeTrackFromPlaylist(pl, track) },
            onDeletePlaylist = { viewModel.deletePlaylist(it) },
            onShuffleAll = { viewModel.shuffleAllTracks() },
            onShuffleTracks = { viewModel.shuffleTracks(it) },
            onPickAudioFiles = onPickAudioFiles,
            onlineContent = {
              YouTubeOnlineTabPane(
                state = ytState,
                downloads = ytDownloads,
                settings = appSettings,
                currentTrackId = activeTrackPlayback.first,
                isPlaying = activeTrackPlayback.second,
                isLandscape = isLandscape,
                bottomContentPadding = bottomContentPadding,
                onQueryChange = { viewModel.updateYouTubeQuery(it) },
                onSubmitQueryOrUrl = { viewModel.submitYouTubeQueryOrUrl(it) },
                onSelectFilter = { viewModel.setYouTubeSearchFilter(it) },
                onSelectMood = { cat, force -> viewModel.selectYouTubeMood(cat, force) },
                onOpenPlaylist = { viewModel.openYouTubePlaylist(it) },
                onClosePlaylist = { viewModel.closeYouTubePlaylist() },
                onSetDownloadsTab = { viewModel.setYouTubeDownloadsTab(it) },
                onPlayTrack = { item, ctx ->
                  viewModel.playYouTubeTrack(item, ctx)
                  if (!isSplitPane) viewModel.openFullScreen(PlayerSheetTab.NOW_PLAYING)
                },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onPlayNext = { viewModel.playYouTubeNext(it) },
                onAddToQueue = { viewModel.addYouTubeToQueue(it) },
                onStartRadio = { viewModel.startYouTubeRadio(it) },
                onPlayPlaylist = { viewModel.playYouTubePlaylist(it) },
                onQueuePlaylist = { viewModel.queueYouTubePlaylist(it) },
                onDownloadTrack = { viewModel.downloadYouTubeTrack(it) },
                onDownloadPlaylist = { viewModel.downloadYouTubePlaylist(it) },
                onClearFinishedDownloads = { viewModel.clearFinishedYouTubeDownloads() },
                onRemoveRecent = { viewModel.removeYouTubeRecentlyPlayed(it) },
                onClearRecent = { viewModel.clearYouTubeRecentlyPlayed() },
                onSelectAudioQuality = { viewModel.setYouTubeAudioQuality(it) },
                onToggleRadioAutoQueue = { viewModel.setYouTubeRadioAutoQueue(it) },
                isSignedIn = ytSignedIn,
                onSignedInCookie = { viewModel.setYouTubeSessionCookie(it) },
                onSignOut = { viewModel.signOutYouTube() },
                onDismissBotCheck = { viewModel.dismissYouTubeBotCheckPrompt() }
              )
            }
          )
        }
      }
    }
  }
}
