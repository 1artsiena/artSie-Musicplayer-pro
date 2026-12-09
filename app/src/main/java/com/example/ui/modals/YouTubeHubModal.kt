package com.example.ui.modals

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppSettings
import com.example.model.Track
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadStatus
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.player.PlaybackUiState
import com.example.ui.components.PillButton
import com.example.ui.icons.AppIcons
import com.example.ui.screens.MiniPlayerBar
import com.example.ui.theme.LocalPlayerPalette
import com.example.viewmodel.YouTubeHubUiState

@Composable
fun YouTubeHubModal(
  state: YouTubeHubUiState,
  downloads: Map<String, YouTubeDownloadTask>,
  settings: AppSettings,
  currentTrackId: String?,
  onDismiss: () -> Unit,
  onQueryChange: (String) -> Unit,
  onSubmitQueryOrUrl: (String?) -> Unit,
  onSelectFilter: (YouTubeSearchFilter) -> Unit,
  onSelectMood: (YouTubeMoodCategory, Boolean) -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onClosePlaylist: () -> Unit,
  onSetDownloadsTab: (Boolean) -> Unit,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onPlayPlaylist: (YouTubePlaylistDetail) -> Unit,
  onQueuePlaylist: (YouTubePlaylistDetail) -> Unit,
  onDownloadTrack: (YouTubeTrackItem) -> Unit,
  onDownloadPlaylist: (YouTubePlaylistDetail) -> Unit,
  onClearFinishedDownloads: () -> Unit,
  onSelectAudioQuality: (YouTubeAudioQuality) -> Unit,
  onToggleRadioAutoQueue: (Boolean) -> Unit,
  isSignedIn: Boolean = false,
  onSignedInCookie: (String) -> Unit = {},
  onSignOut: () -> Unit = {},
  onDismissBotCheck: () -> Unit = {},
  currentTrack: Track? = null,
  playbackState: PlaybackUiState = PlaybackUiState(),
  positionMsProvider: () -> Long = { playbackState.currentPositionMs },
  toastMessage: String? = null,
  onTogglePlayPause: () -> Unit = {},
  onNextTrack: () -> Unit = {},
  onOpenFullPlayer: () -> Unit = {}
) {
  val palette = LocalPlayerPalette.current
  @Suppress("DEPRECATION")
  val clipboardManager = LocalClipboardManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var qualityMenuExpanded by remember { mutableStateOf(false) }
  var showSignInDialog by remember { mutableStateOf(false) }

  val activeDownloadCount = remember(downloads) {
    downloads.values.count {
      it.status == YouTubeDownloadStatus.QUEUED ||
        it.status == YouTubeDownloadStatus.DOWNLOADING
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false
    )
  ) {
    BackHandler {
      when {
        state.activePlaylist != null -> onClosePlaylist()
        state.showDownloadsTab -> onSetDownloadsTab(false)
        else -> onDismiss()
      }
    }

    Surface(
      shape = RectangleShape,
      color = palette.bg,
      modifier = Modifier
        .fillMaxSize()
        .testTag("youtube_hub_modal")
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
          Column(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
        // Header row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "YT music beta",
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
              color = palette.text
            )
            Text(
              text = if (state.isLoadingRadio) {
                "Loading YouTube Radio mix…"
              } else {
                "Background audio, charts & offline M4A/Opus"
              },
              fontSize = 11.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("youtube_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close YouTube browser",
              tint = palette.text
            )
          }
        }

        // Control pills row: Downloads, Radio Auto-Queue, Quality selector
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          val downloadsLabel = if (activeDownloadCount > 0) {
            "Downloads ($activeDownloadCount)"
          } else {
            "Downloads (${downloads.size})"
          }
          PillButton(
            onClick = { onSetDownloadsTab(!state.showDownloadsTab) },
            primary = state.showDownloadsTab,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            modifier = Modifier.testTag("youtube_downloads_tab_button")
          ) {
            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(downloadsLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          PillButton(
            onClick = { onToggleRadioAutoQueue(!settings.ytRadioAutoQueue) },
            primary = settings.ytRadioAutoQueue,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            modifier = Modifier.testTag("youtube_radio_toggle")
          ) {
            Icon(AppIcons.Podcasts, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (settings.ytRadioAutoQueue) "Radio On" else "Radio Off",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold
            )
          }

          Box {
            PillButton(
              onClick = { qualityMenuExpanded = true },
              minHeight = 32.dp,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
              modifier = Modifier.testTag("youtube_quality_button")
            ) {
              Text(
                text = "Audio: ${settings.ytAudioQuality.shortLabel}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
              )
            }
            DropdownMenu(
              expanded = qualityMenuExpanded,
              onDismissRequest = { qualityMenuExpanded = false }
            ) {
              YouTubeAudioQuality.entries.forEach { quality ->
                DropdownMenuItem(
                  text = { Text(quality.label) },
                  onClick = {
                    qualityMenuExpanded = false
                    onSelectAudioQuality(quality)
                  }
                )
              }
            }
          }

          PillButton(
            onClick = {
              if (isSignedIn) {
                onSignOut()
              } else {
                showSignInDialog = true
              }
            },
            primary = isSignedIn,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            modifier = Modifier.testTag("youtube_signin_button")
          ) {
            Text(
              text = if (isSignedIn) "YT Signed In" else "Sign In",
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }

        // Search + Paste URL row
        YouTubeSearchInputRow(
          query = state.query,
          onQueryChange = onQueryChange,
          onPasteUrl = {
            val clip = clipboardManager.getText()?.text?.trim().orEmpty()
            if (clip.isNotBlank()) {
              keyboardController?.hide()
              onSubmitQueryOrUrl(clip)
            }
          },
          onSubmit = {
            keyboardController?.hide()
            onSubmitQueryOrUrl(null)
          }
        )

        val botTrackTitle = state.botCheckRequiredForTitle
        if (!botTrackTitle.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("youtube_bot_check_banner")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (isSignedIn) {
                    "YouTube session expired on this network"
                  } else {
                    "YouTube requires sign-in on this network"
                  },
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "Sign in to stream \"$botTrackTitle\"",
                  fontSize = 11.sp,
                  color = palette.muted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              PillButton(
                onClick = { showSignInDialog = true },
                primary = true,
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                modifier = Modifier.testTag("youtube_bot_signin_retry_button")
              ) {
                Text("Sign In & Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
              IconButton(
                onClick = onDismissBotCheck,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("youtube_bot_dismiss_button")
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Dismiss YouTube sign-in prompt",
                  tint = palette.muted,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }

        // Autocomplete suggestions strip
        if (state.suggestions.isNotEmpty() && !state.isSearching && state.activePlaylist == null && !state.showDownloadsTab) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.glassTileSurface,
            border = BorderStroke(1.dp, palette.glassBorder),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column {
              state.suggestions.take(5).forEachIndexed { idx, suggestion ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      keyboardController?.hide()
                      onSubmitQueryOrUrl(suggestion)
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = AppIcons.Search,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(15.dp)
                  )
                  Text(
                    text = suggestion,
                    fontSize = 12.5.sp,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                if (idx < state.suggestions.take(5).lastIndex) {
                  HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                }
              }
            }
          }
        }

        // Body content
        Box(modifier = Modifier.weight(1f)) {
          when {
            state.showDownloadsTab -> {
              YouTubeDownloadsPane(
                downloads = downloads,
                onRetry = { task ->
                  onDownloadTrack(
                    YouTubeTrackItem(
                      videoId = task.videoId,
                      title = task.title,
                      artist = task.artist,
                      thumbnailUrl = task.thumbnailUrl
                    )
                  )
                },
                onClearFinished = onClearFinishedDownloads
              )
            }
            state.isLoadingPlaylist -> {
              Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
              }
            }
            state.activePlaylist != null -> {
              val detail = state.activePlaylist
              LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
              ) {
                item("playlist_header") {
                  YouTubePlaylistDetailHeader(
                    detail = detail,
                    onBack = onClosePlaylist,
                    onPlayAll = { onPlayPlaylist(detail) },
                    onQueueAll = { onQueuePlaylist(detail) },
                    onDownloadAll = { onDownloadPlaylist(detail) }
                  )
                }
                if (!state.errorMessage.isNullOrBlank()) {
                  item("playlist_error") {
                    YouTubeErrorRetryCard(
                      message = state.errorMessage,
                      onRetry = { onOpenPlaylist(detail.playlistId) }
                    )
                  }
                }
                items(detail.tracks, key = { "${detail.playlistId}_${it.videoId}" }) { item ->
                  YouTubeTrackRow(
                    item = item,
                    isCurrentPlaying = currentTrackId == "yt_${item.videoId}",
                    downloadTask = downloads[item.videoId],
                    audioQuality = settings.ytAudioQuality,
                    onPlay = { onPlayTrack(item, detail.tracks) },
                    onPlayNext = { onPlayNext(item) },
                    onAddToQueue = { onAddToQueue(item) },
                    onStartRadio = { onStartRadio(item) },
                    onDownload = { onDownloadTrack(item) }
                  )
                }
              }
            }
            state.hasSubmittedSearch -> {
              YouTubeSearchResultsPane(
                state = state,
                downloads = downloads,
                settings = settings,
                currentTrackId = currentTrackId,
                onSelectFilter = onSelectFilter,
                onRetry = { onSubmitQueryOrUrl(null) },
                onOpenPlaylist = onOpenPlaylist,
                onPlayTrack = onPlayTrack,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onStartRadio = onStartRadio,
                onDownloadTrack = onDownloadTrack
              )
            }
            else -> {
              YouTubeHomeFeedPane(
                state = state,
                downloads = downloads,
                settings = settings,
                currentTrackId = currentTrackId,
                onSelectMood = onSelectMood,
                onOpenPlaylist = onOpenPlaylist,
                onPlayTrack = onPlayTrack,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onStartRadio = onStartRadio,
                onDownloadTrack = onDownloadTrack
              )
            }
          }
          }
          }
          if (currentTrack != null) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                  WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
                .imePadding()
                .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 24.dp)
            ) {
              MiniPlayerBar(
                currentTrack = currentTrack,
                hasTracks = true,
                playbackState = playbackState,
                positionMsProvider = positionMsProvider,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                applyNavigationBarsPadding = false,
                onExpandFullScreen = {
                  onDismiss()
                  onOpenFullPlayer()
                },
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNextTrack
              )
            }
          } else {
            Spacer(
              modifier = Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
              )
            )
          }
        }

        AnimatedVisibility(
          visible = !toastMessage.isNullOrBlank(),
          enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
          exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
          modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 10.dp, start = 16.dp, end = 16.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = Color(0xFF111827),
            shadowElevation = 6.dp
          ) {
            Text(
              text = toastMessage.orEmpty(),
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            )
          }
        }
      }
    }
  }

  if (showSignInDialog) {
    YouTubeSignInDialog(
      onDismiss = { showSignInDialog = false },
      onSignedIn = { cookie ->
        showSignInDialog = false
        onSignedInCookie(cookie)
      }
    )
  }
}

@Composable
private fun YouTubeDownloadsPane(
  downloads: Map<String, YouTubeDownloadTask>,
  onRetry: (YouTubeDownloadTask) -> Unit,
  onClearFinished: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val tasks = remember(downloads) {
    downloads.values.toList().reversed()
  }
  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(bottom = 8.dp)
  ) {
    item("downloads_header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Offline Audio Downloads",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text
          )
          Text(
            text = "Saved songs appear in Music/artSie/music & Songs & Folders",
            fontSize = 11.sp,
            color = palette.muted
          )
        }
        if (tasks.any { it.status == YouTubeDownloadStatus.COMPLETED || it.status == YouTubeDownloadStatus.FAILED }) {
          PillButton(
            onClick = onClearFinished,
            minHeight = 30.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("youtube_clear_downloads_button")
          ) {
            Text("Clear Done", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
    if (tasks.isEmpty()) {
      item("downloads_empty") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.glassTileSurface,
          border = BorderStroke(1.dp, palette.glassBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "No active or completed YouTube audio downloads yet. Tap the download icon on any track or playlist.",
            fontSize = 12.sp,
            color = palette.muted,
            modifier = Modifier.padding(16.dp)
          )
        }
      }
    } else {
      items(tasks, key = { it.videoId }) { task ->
        YouTubeDownloadTaskRow(
          task = task,
          onRetry = { onRetry(task) }
        )
      }
    }
  }
}

@Composable
private fun YouTubeSearchResultsPane(
  state: YouTubeHubUiState,
  downloads: Map<String, YouTubeDownloadTask>,
  settings: AppSettings,
  currentTrackId: String?,
  onSelectFilter: (YouTubeSearchFilter) -> Unit,
  onRetry: () -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onDownloadTrack: (YouTubeTrackItem) -> Unit
) {
  val palette = LocalPlayerPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      YouTubeSearchFilter.entries.forEach { filter ->
        PillButton(
          onClick = { onSelectFilter(filter) },
          primary = state.activeFilter == filter,
          minHeight = 30.dp,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
          modifier = Modifier.testTag("youtube_filter_${filter.name.lowercase()}")
        ) {
          Text(filter.label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(bottom = 8.dp)
    ) {
      if (state.isSearching) {
        item("search_loading") {
          Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
          }
        }
      } else {
        if (!state.errorMessage.isNullOrBlank()) {
          item("search_error") {
            YouTubeErrorRetryCard(message = state.errorMessage, onRetry = onRetry)
          }
        }
        if (state.searchPlaylists.isNotEmpty()) {
          item("search_playlists") {
            YouTubePlaylistShelf(
              playlists = state.searchPlaylists,
              onOpenPlaylist = onOpenPlaylist
            )
          }
        }
        items(state.searchTracks, key = { "search_${it.videoId}" }) { item ->
          YouTubeTrackRow(
            item = item,
            isCurrentPlaying = currentTrackId == "yt_${item.videoId}",
            downloadTask = downloads[item.videoId],
            audioQuality = settings.ytAudioQuality,
            onPlay = { onPlayTrack(item, state.searchTracks) },
            onPlayNext = { onPlayNext(item) },
            onAddToQueue = { onAddToQueue(item) },
            onStartRadio = { onStartRadio(item) },
            onDownload = { onDownloadTrack(item) }
          )
        }
      }
    }
  }
}

@Composable
private fun YouTubeHomeFeedPane(
  state: YouTubeHubUiState,
  downloads: Map<String, YouTubeDownloadTask>,
  settings: AppSettings,
  currentTrackId: String?,
  onSelectMood: (YouTubeMoodCategory, Boolean) -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onDownloadTrack: (YouTubeTrackItem) -> Unit
) {
  val palette = LocalPlayerPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        YouTubeMoodCategory.entries.forEach { mood ->
          PillButton(
            onClick = { onSelectMood(mood, false) },
            primary = state.selectedMood == mood,
            minHeight = 30.dp,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
            modifier = Modifier.testTag("youtube_mood_${mood.name.lowercase()}")
          ) {
            Text(mood.label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
      IconButton(
        onClick = { onSelectMood(state.selectedMood, true) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(32.dp)
          .testTag("youtube_refresh_home_button")
      ) {
        Icon(
          imageVector = AppIcons.Refresh,
          contentDescription = "Refresh charts and mood feed",
          tint = palette.muted,
          modifier = Modifier.size(17.dp)
        )
      }
    }

    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(bottom = 8.dp)
    ) {
      if (state.isLoadingHome) {
        item("home_loading") {
          Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
          }
        }
      } else {
        if (!state.errorMessage.isNullOrBlank()) {
          item("home_error") {
            YouTubeErrorRetryCard(
              message = state.errorMessage,
              onRetry = { onSelectMood(state.selectedMood, true) }
            )
          }
        }
        if (state.homePlaylists.isNotEmpty()) {
          item("home_playlists") {
            YouTubePlaylistShelf(
              playlists = state.homePlaylists,
              onOpenPlaylist = onOpenPlaylist
            )
          }
        }
        if (state.homeTracks.isNotEmpty()) {
          item("home_tracks_header") {
            Text(
              text = "${state.selectedMood.label} Tracks",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = palette.muted
            )
          }
        }
        items(state.homeTracks, key = { "home_${it.videoId}" }) { item ->
          YouTubeTrackRow(
            item = item,
            isCurrentPlaying = currentTrackId == "yt_${item.videoId}",
            downloadTask = downloads[item.videoId],
            audioQuality = settings.ytAudioQuality,
            onPlay = { onPlayTrack(item, state.homeTracks) },
            onPlayNext = { onPlayNext(item) },
            onAddToQueue = { onAddToQueue(item) },
            onStartRadio = { onStartRadio(item) },
            onDownload = { onDownloadTrack(item) }
          )
        }
      }
    }
  }
}
