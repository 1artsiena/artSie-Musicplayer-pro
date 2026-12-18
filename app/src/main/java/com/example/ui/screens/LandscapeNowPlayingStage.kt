package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.model.isRemoteAudio
import com.example.player.PlaybackUiState
import com.example.ui.components.SwipeableNowPlayingSingleLineLyrics
import com.example.ui.components.VinylTurntableStage
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.viewmodel.ActiveLyricsSourceMeta
import com.example.voice.VoiceUiState

@Composable
internal fun LandscapeNowPlayingRechordStage(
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
  @Suppress("UNUSED_PARAMETER") voiceState: VoiceUiState,
  isFavorite: Boolean,
  compact: Boolean,
  statusBarTopDp: Dp,
  sidePadDp: Dp,
  settings: AppSettings,
  ambientPalette: ArtworkAmbientPalette,
  vinylRevealProgress: Float,
  centerLabelAlpha: Float,
  metadataRevealProgress: Float = 1f,
  controlsRevealProgress: Float,
  @Suppress("UNUSED_PARAMETER") topBarRevealProgress: Float,
  reportSharedLabelBounds: Boolean,
  isStageVisible: Boolean,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  @Suppress("UNUSED_PARAMETER") onClose: () -> Unit,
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
  onSwitchLayout: () -> Unit = {},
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
  val strings = com.example.ui.i18n.LocalAppStrings.current
  val audioSpecLine = rememberAudioSpecSummary(track = track, bitPerfectStatus = bitPerfectStatus)
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary
  val playingFromLabel = track?.album?.takeIf { it.isNotBlank() }?.let { "${strings.playingFromLabel} $it" }
    ?: "${strings.playingFromLabel} ${strings.tabSongs}"
  val lyricsFontFamily = remember(settings.lyrics.font, settings.lyrics.activeCustomFontId, settings.lyrics.customFonts) {
    resolveLyricsFontFamily(settings.lyrics)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageWidth = maxWidth
    val rightPaneStartPad = stageWidth * 0.515f
    val rightPaneEndPad = sidePadDp + 6.dp

    // Full-bleed edge-to-edge left black vinyl platter and silver S-curved tonearm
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
      fullBleedPortrait = false,
      fullBleedLandscape = true,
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

    // Right-half metadata, single-line lyrics cue, 6-circle action row, audio spec, volume slider & bottom 3-icon nav
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        .padding(
          start = rightPaneStartPad,
          end = rightPaneEndPad,
          top = if (compact) 8.dp else 12.dp,
          bottom = if (compact) 4.dp else 8.dp
        ),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Spacer(modifier = Modifier.weight(1.1f))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("fs_player_controls_body"),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
      ) {
        // Left-aligned Title, Artist, Playing-from subtitle, and single-line lyrics cue
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = metadataRevealProgress
              translationY = (1f - metadataRevealProgress) * 18.dp.toPx()
            },
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = track?.title ?: "No track selected",
            fontFamily = PlusJakartaFontFamily,
            fontSize = if (compact) 18.5.sp else 20.5.sp,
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
          if (!settings.hideSongStatus) {
            Text(
              text = playingFromLabel,
              fontSize = if (compact) 10.5.sp else 11.5.sp,
              color = secondaryTint,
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

          Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))

          SwipeableNowPlayingSingleLineLyrics(
            lyrics = lyrics,
            lyricsClockSecState = lyricsClockSecState,
            lyricsMeta = lyricsMeta,
            fontFamily = lyricsFontFamily,
            primaryColor = primaryTint.copy(alpha = 0.92f),
            secondaryColor = secondaryTint.copy(alpha = 0.80f),
            compact = compact,
            maxAvailableHeightDp = if (compact) 50f else 68f,
            isStageVisible = isStageVisible,
            onClick = { onSelectTab(PlayerSheetTab.LYRICS) }
          )
        }

        // 6 Circular Action/Transport Buttons Row: [<<] [Play/Pause] [>>] [Heart] [...] [Layout]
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
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 24.dp.toPx()
            }
        )

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 24.dp.toPx()
            },
          verticalArrangement = Arrangement.spacedBy(2.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          if (settings.showStatsForNerds && audioSpecLine.isNotBlank()) {
            Text(
              text = audioSpecLine,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Medium,
              color = secondaryTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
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
        }
      }

      Spacer(modifier = Modifier.weight(0.55f))

      LandscapeBottomTabIconRow(
        activeTab = PlayerSheetTab.NOW_PLAYING,
        onSelectTab = onSelectTab,
        activeTint = primaryTint,
        inactiveTint = secondaryTint.copy(alpha = 0.78f),
        showIndicator = false,
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = controlsRevealProgress
            translationY = (1f - controlsRevealProgress) * 20.dp.toPx()
          }
      )
    }
  }
}

@Composable
internal fun LandscapeRechordActionRow(
  track: Track?,
  playbackState: PlaybackUiState,
  isFavorite: Boolean,
  compact: Boolean,
  currentLayout: NowPlayingLayout,
  ambientPalette: ArtworkAmbientPalette,
  showMoreMenu: Boolean,
  onShowMoreMenuChange: (Boolean) -> Unit,
  onPrev: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSwitchLayout: () -> Unit,
  onToggleOrientation: () -> Unit = {},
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
  BoxWithConstraints(
    modifier = modifier,
    contentAlignment = Alignment.Center
  ) {
    val gap = if (compact) 7.dp else 9.dp
    val btnSize = ((maxWidth - gap * 5) / 6f).coerceIn(33.dp, 42.dp)
    val iconSize = (btnSize * 0.52f).coerceIn(16.dp, 21.dp)
    val primaryTint = ambientPalette.onAmbientPrimary
    val circleBg = primaryTint.copy(alpha = 0.14f)
    val circleBorder = BorderStroke(0.8.dp, primaryTint.copy(alpha = 0.08f))

    Row(
      horizontalArrangement = Arrangement.spacedBy(gap),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // 1. Previous (<<)
      RechordCircleActionButton(
        size = btnSize,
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

      // 2. Play / Pause
      RechordPlayPauseCircleButton(
        size = btnSize,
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

      // 3. Next (>>)
      RechordCircleActionButton(
        size = btnSize,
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

      // 4. Heart
      RechordCircleActionButton(
        size = btnSize,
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

      // 5. More (...)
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
        onSwitchNowPlayingLayout = onSwitchLayout,
        buttonSizeDp = btnSize,
        containerColor = circleBg,
        border = circleBorder,
        iconTint = primaryTint
      )

      // 6. Portrait / Landscape Rotate
      RechordCircleActionButton(
        size = btnSize,
        containerColor = circleBg,
        border = circleBorder,
        onClick = onToggleOrientation,
        modifier = Modifier.testTag("fs_rotate_orientation_button")
      ) {
        Icon(
          imageVector = AppIcons.ScreenRotation,
          contentDescription = "Switch to portrait mode",
          tint = primaryTint,
          modifier = Modifier.size((iconSize * 0.96f).coerceAtLeast(16.dp))
        )
      }
    }
  }
}

@Composable
internal fun LandscapeBottomTabIconRow(
  activeTab: PlayerSheetTab,
  onSelectTab: (PlayerSheetTab) -> Unit,
  activeTint: Color = Color.White,
  inactiveTint: Color = Color.White.copy(alpha = 0.62f),
  showIndicator: Boolean = true,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val strings = com.example.ui.i18n.LocalAppStrings.current
  val items = listOf(
    Triple(PlayerSheetTab.LYRICS, AppIcons.Lyrics, strings.playerTabLyrics),
    Triple(PlayerSheetTab.NOW_PLAYING, AppIcons.Headphones, strings.playerTabPlaying),
    Triple(PlayerSheetTab.SHUFFLE, AppIcons.QueueMusic, strings.playerTabShuffle)
  )

  Row(
    modifier = modifier.widthIn(max = 460.dp),
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = Alignment.CenterVertically
  ) {
    items.forEach { (tabItem, iconVec, label) ->
      val selected = tabItem == activeTab
      Column(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .interactiveTap(focusShape = CircleShape, onClick = { onSelectTab(tabItem) })
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .testTag("fs_tab_${tabItem.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (showIndicator) 3.dp else 0.dp)
      ) {
        Icon(
          imageVector = iconVec,
          contentDescription = label,
          tint = if (selected) activeTint else inactiveTint,
          modifier = Modifier.size(22.dp)
        )
        if (showIndicator) {
          Box(
            modifier = Modifier
              .width(if (selected) 16.dp else 4.dp)
              .height(2.5.dp)
              .clip(CircleShape)
              .background(
                if (selected) palette.accent else Color.Transparent
              )
          )
        }
      }
    }
  }
}
