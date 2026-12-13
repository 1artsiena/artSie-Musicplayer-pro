package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.LyricLine
import com.example.model.PlaybackSource
import com.example.model.PlayerSheetTab
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.ui.components.NowPlayingKaraokeRibbon
import com.example.ui.components.VinylTurntableStage
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalPlayerPalette
import com.example.viewmodel.ActiveLyricsSourceMeta
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.delay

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
  voiceState: VoiceUiState,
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
  onSwitchLayout: () -> Unit = {},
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

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val stageWidth = maxWidth
    val rightPaneStartPad = stageWidth * 0.515f
    val rightPaneEndPad = sidePadDp + 6.dp
    val isVoiceActive = voiceState.mode == VoiceListeningMode.ONE_SHOT

    // Full-bleed edge-to-edge left black vinyl platter, silver S-curved tonearm, and tiny scrub bar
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

    // Subtle top-right collapse & voice mic actions matching serene landscape backdrop
    Row(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .statusBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
        .padding(top = 6.dp, end = rightPaneEndPad)
        .graphicsLayer {
          alpha = topBarRevealProgress
          translationY = -(1f - topBarRevealProgress) * 16.dp.toPx()
        },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      IconButton(
        onClick = onMicTap,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(34.dp)
          .clip(CircleShape)
          .background(if (isVoiceActive) palette.accent else Color.White.copy(alpha = 0.10f))
          .then(
            if (isVoiceActive) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier
          )
          .testTag("fs_voice_mic_button")
      ) {
        Icon(
          imageVector = if (isVoiceActive) AppIcons.Mic else AppIcons.MicNone,
          contentDescription = if (isVoiceActive) "Stop voice listening" else "Speak voice command",
          tint = Color.White.copy(alpha = if (isVoiceActive) 1f else 0.80f),
          modifier = Modifier.size(17.dp)
        )
      }

      IconButton(
        onClick = onClose,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(34.dp)
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.10f))
          .testTag("fs_collapse_button")
      ) {
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowDown,
          contentDescription = "Minimize player",
          tint = Color.White.copy(alpha = 0.84f),
          modifier = Modifier.size(20.dp)
        )
      }
    }

    // Right-half controls stack & bottom 3-icon navigation bar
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
      Spacer(modifier = Modifier.weight(1f))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("fs_player_controls_body"),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
      ) {
        // Left-aligned Song Title, Artist, Context subtitle, and optional Bit-Perfect badge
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
            fontSize = if (compact) 20.sp else 23.sp,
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
            fontSize = if (compact) 13.sp else 14.5.sp,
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
              fontSize = if (compact) 11.sp else 12.sp,
              color = Color.White.copy(alpha = 0.58f),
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

        // Left-aligned 1-by-1 Karaoke Lyrics Rhythm Ribbon
        if (track != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                alpha = metadataRevealProgress
                translationY = (1f - metadataRevealProgress) * 14.dp.toPx()
              }
          ) {
            NowPlayingKaraokeRibbon(
              lyrics = lyrics,
              curSecState = lyricsClockSecState,
              lyricsMeta = lyricsMeta,
              ls = settings.lyrics,
              isPlaying = playbackState.isPlaying,
              bassEnergyProvider = bassEnergyProvider,
              accentColor = palette.accent,
              tealColor = palette.teal,
              compact = compact,
              minimalInline = true,
              onClick = { onSelectTab(PlayerSheetTab.LYRICS) }
            )
          }
        }

        // 6 Circular Action/Transport Buttons Row: [Prev] [Play/Pause] [Next] [Favorite] [More] [Shuffle]
        BoxWithConstraints(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = controlsRevealProgress
              translationY = (1f - controlsRevealProgress) * 24.dp.toPx()
            },
          contentAlignment = Alignment.Center
        ) {
          val gap = if (compact) 7.dp else 10.dp
          val btnSize = ((maxWidth - gap * 5) / 6f).coerceIn(34.dp, 45.dp)
          val iconSize = (btnSize * 0.52f).coerceIn(17.dp, 22.dp)
          val circleBg = Color.White.copy(alpha = 0.14f)
          val circleBorder = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f))

          Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(btnSize)
                .clip(CircleShape)
                .background(circleBg)
                .border(circleBorder, CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = onPrev)
                .testTag("fs_prev_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = AppIcons.SkipPrevious,
                contentDescription = "Previous",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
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
                .size(btnSize)
                .clip(CircleShape)
                .background(circleBg)
                .border(circleBorder, CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = onTogglePlayPause)
                .testTag("fs_play_pause_button"),
              contentAlignment = Alignment.Center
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
                imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size((iconSize * 1.12f).coerceAtMost(26.dp))
              )
            }

            Box(
              modifier = Modifier
                .size(btnSize)
                .clip(CircleShape)
                .background(circleBg)
                .border(circleBorder, CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = onNext)
                .testTag("fs_next_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = AppIcons.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
              )
            }

            Box(
              modifier = Modifier
                .size(btnSize)
                .clip(CircleShape)
                .background(circleBg)
                .border(circleBorder, CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = onToggleFavorite)
                .testTag("fs_favorite_button"),
              contentAlignment = Alignment.Center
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

            Box(
              modifier = Modifier
                .size(btnSize)
                .clip(CircleShape)
                .background(
                  if (playbackState.shuffleEnabled) palette.accent.copy(alpha = 0.28f) else circleBg
                )
                .border(
                  if (playbackState.shuffleEnabled) {
                    BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                  } else {
                    circleBorder
                  },
                  CircleShape
                )
                .interactiveTap(focusShape = CircleShape, onClick = onToggleShuffle)
                .testTag("fs_shuffle_button"),
              contentAlignment = Alignment.Center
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

        // Inline Volume Slider matching the full-width slider beneath the action circles
        Box(
          modifier = Modifier
            .fillMaxWidth()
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
      }

      Spacer(modifier = Modifier.weight(0.85f))

      LandscapeBottomTabIconRow(
        activeTab = PlayerSheetTab.NOW_PLAYING,
        onSelectTab = onSelectTab,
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
internal fun LandscapeBottomTabIconRow(
  activeTab: PlayerSheetTab,
  onSelectTab: (PlayerSheetTab) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val items = listOf(
    Triple(PlayerSheetTab.LYRICS, AppIcons.Lyrics, "Lyrics"),
    Triple(PlayerSheetTab.NOW_PLAYING, AppIcons.Headphones, "Now Playing"),
    Triple(PlayerSheetTab.SHUFFLE, AppIcons.QueueMusic, "Queue & Shuffle")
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
          .padding(horizontal = 14.dp, vertical = 4.dp)
          .testTag("fs_tab_${tabItem.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Icon(
          imageVector = iconVec,
          contentDescription = label,
          tint = Color.White.copy(alpha = if (selected) 1f else 0.62f),
          modifier = Modifier.size(21.dp)
        )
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
