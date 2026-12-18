package com.example.ui.modals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.BlurredDropdownMenu
import com.example.ui.components.BlurredMenuDivider
import com.example.ui.components.blurredMenuItemColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppSettings
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadStatus
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubeMoodCategory
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.model.isLikelyVideoItem
import com.example.ui.components.PillButton
import com.example.ui.components.cleanGradientCard
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.viewmodel.YouTubeHubUiState

@Composable
fun YouTubeOnlineTabPane(
  state: YouTubeHubUiState,
  downloads: Map<String, YouTubeDownloadTask>,
  settings: AppSettings,
  currentTrackId: String?,
  isPlaying: Boolean = false,
  isLandscape: Boolean = false,
  bottomContentPadding: Dp = 12.dp,
  onQueryChange: (String) -> Unit,
  onSubmitQueryOrUrl: (String?) -> Unit,
  onSelectFilter: (YouTubeSearchFilter) -> Unit,
  onSelectMood: (YouTubeMoodCategory, Boolean) -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onClosePlaylist: () -> Unit,
  onSetDownloadsTab: (Boolean) -> Unit,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onTogglePlayPause: () -> Unit = {},
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onPlayPlaylist: (YouTubePlaylistDetail) -> Unit,
  onQueuePlaylist: (YouTubePlaylistDetail) -> Unit,
  onDownloadTrack: (YouTubeTrackItem) -> Unit,
  onDownloadPlaylist: (YouTubePlaylistDetail) -> Unit,
  onClearFinishedDownloads: () -> Unit,
  onRemoveRecent: (String) -> Unit = {},
  onClearRecent: () -> Unit = {},
  onSelectAudioQuality: (YouTubeAudioQuality) -> Unit,
  onToggleRadioAutoQueue: (Boolean) -> Unit,
  isSignedIn: Boolean = false,
  onSignedInCookie: (String) -> Unit = {},
  onSignOut: () -> Unit = {},
  onDismissBotCheck: () -> Unit = {}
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

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(start = 14.dp, end = 14.dp, top = if (isLandscape) 10.dp else 13.dp)
      .testTag("online_tab_pane"),
    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 7.dp else 10.dp)
  ) {
    // Control pills row: Downloads, Radio Auto-Queue, Quality selector, Sign In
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
        BlurredDropdownMenu(
          expanded = qualityMenuExpanded,
          onDismissRequest = { qualityMenuExpanded = false }
        ) {
          YouTubeAudioQuality.entries.forEachIndexed { idx, quality ->
            if (idx > 0) {
              BlurredMenuDivider()
            }
            val selectedQuality = quality == settings.ytAudioQuality
            DropdownMenuItem(
              text = {
                Text(
                  text = quality.label,
                  fontWeight = if (selectedQuality) FontWeight.Bold else FontWeight.Normal
                )
              },
              colors = blurredMenuItemColors(highlighted = selectedQuality),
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

    // Single swipeable left/right Recently Played card view directly below search bar
    if (!state.showDownloadsTab &&
      state.activePlaylist == null &&
      state.suggestions.isEmpty() &&
      !state.hasSubmittedSearch
    ) {
      YouTubeRecentlyPlayedCardView(
        items = state.recentlyPlayed,
        currentTrackId = currentTrackId,
        isPlaying = isPlaying,
        isLandscape = isLandscape,
        downloads = downloads,
        audioQuality = settings.ytAudioQuality,
        onPlayTrack = onPlayTrack,
        onTogglePlayPause = onTogglePlayPause,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onStartRadio = onStartRadio,
        onDownload = onDownloadTrack,
        onRemoveRecent = onRemoveRecent,
        onClearRecent = onClearRecent
      )
    }

    val botTrackTitle = state.botCheckRequiredForTitle
    if (!botTrackTitle.isNullOrBlank()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 6.dp)
          .testTag("youtube_bot_check_banner"),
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

    // Autocomplete suggestions strip
    if (state.suggestions.isNotEmpty() && !state.isSearching && state.activePlaylist == null && !state.showDownloadsTab) {
      Column(modifier = Modifier.fillMaxWidth()) {
        state.suggestions.take(5).forEachIndexed { idx, suggestion ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                keyboardController?.hide()
                onSubmitQueryOrUrl(suggestion)
              }
              .padding(horizontal = 8.dp, vertical = 8.dp),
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
            HorizontalDivider(color = palette.border.copy(alpha = 0.45f))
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
            bottomContentPadding = bottomContentPadding,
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
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 40.dp),
            contentAlignment = Alignment.Center
          ) {
            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(30.dp))
          }
        }
        state.activePlaylist != null -> {
          val detail = state.activePlaylist
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = bottomContentPadding)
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
            bottomContentPadding = bottomContentPadding,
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
            bottomContentPadding = bottomContentPadding,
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
  bottomContentPadding: Dp = 12.dp,
  onRetry: (YouTubeDownloadTask) -> Unit,
  onClearFinished: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val tasks = remember(downloads) {
    downloads.values.toList().reversed()
  }
  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(bottom = bottomContentPadding)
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
        Text(
          text = "No active or completed YouTube audio downloads yet. Tap the download icon on any track or playlist.",
          fontSize = 12.sp,
          color = palette.muted,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp)
        )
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
  bottomContentPadding: Dp = 12.dp,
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
      horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      YouTubeSearchFilter.entries.forEach { filter ->
        YouTubeCategoryPill(
          label = filter.label,
          selected = state.activeFilter == filter,
          dotColor = palette.accent,
          onClick = { onSelectFilter(filter) },
          modifier = Modifier.testTag("youtube_filter_${filter.name.lowercase()}")
        )
      }
    }

    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(9.dp),
      contentPadding = PaddingValues(bottom = bottomContentPadding)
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
              activePlaylistId = state.activePlaylist?.playlistId,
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
  bottomContentPadding: Dp = 12.dp,
  onSelectMood: (YouTubeMoodCategory, Boolean) -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onDownloadTrack: (YouTubeTrackItem) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val visibleHomeTracks = remember(state.homeTracks, settings.hideVideosFromHome) {
    if (settings.hideVideosFromHome) {
      state.homeTracks.filterNot { it.isLikelyVideoItem() }
    } else {
      state.homeTracks
    }
  }
  val hiddenVideoCount = (state.homeTracks.size - visibleHomeTracks.size).coerceAtLeast(0)
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        YouTubeMoodCategory.entries.forEach { mood ->
          YouTubeCategoryPill(
            label = mood.label,
            selected = state.selectedMood == mood,
            dotColor = mood.accentSwatch(palette.accent),
            onClick = { onSelectMood(mood, false) },
            modifier = Modifier.testTag("youtube_mood_${mood.name.lowercase()}")
          )
        }
      }
      IconButton(
        onClick = { onSelectMood(state.selectedMood, true) },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(34.dp)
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
      verticalArrangement = Arrangement.spacedBy(9.dp),
      contentPadding = PaddingValues(bottom = bottomContentPadding)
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
              activePlaylistId = state.activePlaylist?.playlistId,
              onOpenPlaylist = onOpenPlaylist
            )
          }
        }
        if (visibleHomeTracks.isNotEmpty() || hiddenVideoCount > 0) {
          item("home_tracks_header") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "${state.selectedMood.label} Tracks",
                fontFamily = PlusJakartaFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.25).sp,
                color = palette.text
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                if (hiddenVideoCount > 0) {
                  Text(
                    text = "$hiddenVideoCount video${if (hiddenVideoCount == 1) "" else "s"} hidden",
                    fontSize = 10.sp,
                    color = palette.muted
                  )
                }
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accentSoft)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = "${visibleHomeTracks.size}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                  )
                }
              }
            }
          }
        }
        items(visibleHomeTracks, key = { "home_${it.videoId}" }) { item ->
          YouTubeTrackRow(
            item = item,
            isCurrentPlaying = currentTrackId == "yt_${item.videoId}",
            downloadTask = downloads[item.videoId],
            audioQuality = settings.ytAudioQuality,
            onPlay = { onPlayTrack(item, visibleHomeTracks) },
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
private fun YouTubeCategoryPill(
  label: String,
  selected: Boolean,
  dotColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val bgTop by animateColorAsState(
    targetValue = if (selected) dotColor else palette.elevatedSurfaceTop,
    animationSpec = tween(220),
    label = "catPillTop"
  )
  val bgBottom by animateColorAsState(
    targetValue = if (selected) {
      Color(
        red = (dotColor.red * 0.86f).coerceIn(0f, 1f),
        green = (dotColor.green * 0.86f).coerceIn(0f, 1f),
        blue = (dotColor.blue * 0.86f).coerceIn(0f, 1f),
        alpha = 1f
      )
    } else {
      palette.elevatedSurfaceBottom
    },
    animationSpec = tween(220),
    label = "catPillBottom"
  )
  val borderColor by animateColorAsState(
    targetValue = if (selected) dotColor else palette.subtleBorder,
    animationSpec = tween(220),
    label = "catPillBorder"
  )

  Box(
    modifier = modifier
      .defaultMinSize(minHeight = 33.dp)
      .cleanGradientCard(
        shape = CircleShape,
        brush = Brush.verticalGradient(listOf(bgTop, bgBottom)),
        borderWidth = 1.dp,
        borderColor = borderColor,
        shadowElevation = when {
          selected -> 4.dp
          !palette.isDark -> 1.5.dp
          else -> 0.dp
        },
        allowShadow = true,
        shadowColor = palette.softShadowColor
      )
      .interactiveTap(focusShape = CircleShape, onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = Modifier
          .size(6.5.dp)
          .clip(CircleShape)
          .background(if (selected) Color.White else dotColor.copy(alpha = 0.85f))
      )
      Text(
        text = label,
        fontFamily = PlusJakartaFontFamily,
        fontSize = 11.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = if (selected) Color.White else palette.text,
        maxLines = 1
      )
    }
  }
}

private fun YouTubeMoodCategory.accentSwatch(defaultAccent: Color): Color = when (this) {
  YouTubeMoodCategory.QUICK_PICKS -> defaultAccent
  YouTubeMoodCategory.CHARTS -> Color(0xFF0284C7)
  YouTubeMoodCategory.POP -> Color(0xFFEC4899)
  YouTubeMoodCategory.HIP_HOP -> Color(0xFFEA580C)
  YouTubeMoodCategory.CHILL -> Color(0xFF4F46E5)
  YouTubeMoodCategory.WORKOUT -> Color(0xFFE11D48)
  YouTubeMoodCategory.FOCUS -> Color(0xFF059669)
  YouTubeMoodCategory.ROCK -> Color(0xFF7C3AED)
}
