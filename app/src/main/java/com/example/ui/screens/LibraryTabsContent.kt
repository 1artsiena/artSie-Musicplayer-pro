package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DateTrackGroup
import com.example.model.FolderGroupSummary
import com.example.model.MainTab
import com.example.model.MediaGroupSummary
import com.example.model.Playlist
import com.example.model.PlaylistCardSummary
import com.example.model.PlaylistSubTab
import com.example.model.SortOrder
import com.example.model.SubFilter
import com.example.model.Track
import com.example.ui.components.CompactPillTextField
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.PillButton
import com.example.ui.components.cleanGradientCard
import com.example.ui.components.formatMillis
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
import com.example.ui.icons.AppIcons
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberArtworkAmbientColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Stable
class LibraryScrollStates {
  val lastAddedListState = LazyListState()
  val favoritesListState = LazyListState()
  val customPlaylistTracksState = LazyListState()
  val customPlaylistsGridState = LazyGridState()
  val foldersListState = LazyListState()
  val folderTracksState = LazyListState()
  val songsListState = LazyListState()
  val artistsGridState = LazyGridState()
  val artistsTracksState = LazyListState()
}

@Composable
fun rememberLibraryScrollStates(): LibraryScrollStates = remember { LibraryScrollStates() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTabHost(
  tab: MainTab,
  totalTrackCount: Int,
  recentTracks: List<Track>,
  recentDateGroups: List<DateTrackGroup>,
  favoriteTracks: List<Track>,
  playlists: List<Playlist>,
  playlistCards: List<PlaylistCardSummary>,
  filteredSongs: List<Track>,
  artistGroups: List<MediaGroupSummary>,
  folderGroups: List<FolderGroupSummary> = emptyList(),
  subFilterTracks: List<Track>,
  favorites: Set<String>,
  currentTrackId: String?,
  isPlaying: Boolean,
  playlistSubTab: PlaylistSubTab,
  subFilter: SubFilter?,
  searchQuery: String,
  sortOrder: SortOrder,
  isRefreshing: Boolean,
  scrollStates: LibraryScrollStates,
  isLandscape: Boolean = false,
  onRefresh: () -> Unit,
  onSelectPlaylistSubTab: (PlaylistSubTab) -> Unit,
  onOpenSubFilter: (String, String) -> Unit,
  onClearSubFilter: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSortOrderChange: (SortOrder) -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onEditTrack: (Track) -> Unit,
  onPickPlaylistForTrack: (Track) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onRemoveFromPlaylist: (Playlist, Track) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onShuffleAll: () -> Unit,
  onShuffleTracks: (List<Track>) -> Unit = {},
  onPickAudioFiles: () -> Unit,
  onLinkFolder: () -> Unit = {},
  onRemoveFolder: (FolderGroupSummary) -> Unit = {},
  onlineContent: @Composable () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val cardRadius = settings.cornerRadiusDp.coerceAtLeast(14f).dp
  val cardShape = RoundedCornerShape(cardRadius)
  val hostBrush = remember(palette.glassCardSurface, palette.elevatedSurfaceBottom) {
    Brush.verticalGradient(
      listOf(
        palette.glassCardSurface,
        lerp(palette.glassCardSurface, palette.elevatedSurfaceBottom, 0.35f)
      )
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .cleanGradientCard(
        shape = cardShape,
        brush = hostBrush,
        borderWidth = 1.dp,
        borderColor = palette.glassBorder,
        shadowElevation = 0.dp,
        allowShadow = false
      )
  ) {
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.fillMaxSize()
    ) {
      when (tab) {
        MainTab.PLAYLISTS -> PlaylistsTabContent(
          totalTrackCount = totalTrackCount,
          recentTracks = recentTracks,
          recentDateGroups = recentDateGroups,
          favoriteTracks = favoriteTracks,
          playlists = playlists,
          playlistCards = playlistCards,
          subFilterTracks = subFilterTracks,
          favorites = favorites,
          currentTrackId = currentTrackId,
          isPlaying = isPlaying,
          subTab = playlistSubTab,
          subFilter = subFilter,
          scrollStates = scrollStates,
          isLandscape = isLandscape,
          onSelectSubTab = onSelectPlaylistSubTab,
          onOpenSubFilter = onOpenSubFilter,
          onClearSubFilter = onClearSubFilter,
          onPlayTrack = onPlayTrack,
          onToggleFavorite = onToggleFavorite,
          onEditTrack = onEditTrack,
          onPickPlaylistForTrack = onPickPlaylistForTrack,
          onCreatePlaylist = onCreatePlaylist,
          onRemoveFromPlaylist = onRemoveFromPlaylist,
          onDeletePlaylist = onDeletePlaylist,
          onShuffleTracks = onShuffleTracks,
          onPickAudioFiles = onPickAudioFiles
        )

        MainTab.SONGS -> SongsTabContent(
          totalTrackCount = totalTrackCount,
          filteredTracks = filteredSongs,
          subFilter = subFilter,
          subFilterTracks = subFilterTracks,
          favorites = favorites,
          currentTrackId = currentTrackId,
          isPlaying = isPlaying,
          searchQuery = searchQuery,
          sortOrder = sortOrder,
          listState = scrollStates.songsListState,
          onSearchQueryChange = onSearchQueryChange,
          onSortOrderChange = onSortOrderChange,
          onClearSubFilter = onClearSubFilter,
          onPlayTrack = onPlayTrack,
          onToggleFavorite = onToggleFavorite,
          onEditTrack = onEditTrack,
          onPickPlaylistForTrack = onPickPlaylistForTrack,
          onShuffleAll = onShuffleAll,
          onShuffleTracks = onShuffleTracks,
          onPickAudioFiles = onPickAudioFiles
        )

        MainTab.ARTISTS -> GroupedMediaTabContent(
          groupType = "artist",
          emptyTitle = "No Artists Yet",
          emptySubtitle = "Import local audio files to automatically organize your library by artist.",
          emptyIcon = Icons.Outlined.Person,
          groups = artistGroups,
          groupTracks = subFilterTracks,
          favorites = favorites,
          currentTrackId = currentTrackId,
          isPlaying = isPlaying,
          subFilter = subFilter,
          gridState = scrollStates.artistsGridState,
          tracksListState = scrollStates.artistsTracksState,
          onOpenSubFilter = onOpenSubFilter,
          onClearSubFilter = onClearSubFilter,
          onPlayTrack = onPlayTrack,
          onToggleFavorite = onToggleFavorite,
          onEditTrack = onEditTrack,
          onPickPlaylistForTrack = onPickPlaylistForTrack,
          onShuffleTracks = onShuffleTracks,
          onPickAudioFiles = onPickAudioFiles
        )

        MainTab.FOLDERS -> FoldersTabContent(
          folderGroups = folderGroups,
          subFilterTracks = subFilterTracks,
          favorites = favorites,
          currentTrackId = currentTrackId,
          isPlaying = isPlaying,
          subFilter = subFilter,
          foldersListState = scrollStates.foldersListState,
          folderTracksState = scrollStates.folderTracksState,
          isLandscape = isLandscape,
          onOpenSubFilter = onOpenSubFilter,
          onClearSubFilter = onClearSubFilter,
          onPlayTrack = onPlayTrack,
          onToggleFavorite = onToggleFavorite,
          onEditTrack = onEditTrack,
          onPickPlaylistForTrack = onPickPlaylistForTrack,
          onShuffleTracks = onShuffleTracks,
          onLinkFolder = onLinkFolder,
          onRemoveFolder = onRemoveFolder
        )

        MainTab.ONLINE -> onlineContent()
      }
    }
  }
}

@Composable
private fun PlaylistsTabContent(
  totalTrackCount: Int,
  recentTracks: List<Track>,
  recentDateGroups: List<DateTrackGroup>,
  favoriteTracks: List<Track>,
  playlists: List<Playlist>,
  playlistCards: List<PlaylistCardSummary>,
  subFilterTracks: List<Track>,
  favorites: Set<String>,
  currentTrackId: String?,
  isPlaying: Boolean,
  subTab: PlaylistSubTab,
  subFilter: SubFilter?,
  scrollStates: LibraryScrollStates,
  isLandscape: Boolean = false,
  onSelectSubTab: (PlaylistSubTab) -> Unit,
  onOpenSubFilter: (String, String) -> Unit,
  onClearSubFilter: () -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onEditTrack: (Track) -> Unit,
  onPickPlaylistForTrack: (Track) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onRemoveFromPlaylist: (Playlist, Track) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  onShuffleTracks: (List<Track>) -> Unit,
  onPickAudioFiles: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val subTabScrollState = rememberScrollState()

  LaunchedEffect(subTab) {
    when (subTab) {
      PlaylistSubTab.LAST_ADDED -> subTabScrollState.animateScrollTo(0)
      PlaylistSubTab.CUSTOM -> subTabScrollState.animateScrollTo(subTabScrollState.maxValue)
      else -> Unit
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = if (isLandscape) 10.dp else 14.dp),
    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 13.dp)
  ) {
    // Sub-Tab Pill Bar (Last added / Favorite ❤️ / Playlists)
    val subTabBarBrush = remember(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom) {
      Brush.verticalGradient(listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom))
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .cleanGradientCard(
          shape = CircleShape,
          brush = subTabBarBrush,
          borderWidth = 1.dp,
          borderColor = palette.glassBorder,
          shadowElevation = if (palette.isDark) 0.dp else 2.dp,
          allowShadow = !palette.isGlassActive,
          shadowColor = palette.softShadowColor
        )
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .padding(if (isLandscape) 3.dp else 4.dp)
      ) {
        val barWidth = maxWidth
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(subTabScrollState)
        ) {
          Row(
            modifier = Modifier.widthIn(min = barWidth),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            PlaylistSubTab.entries.forEach { tabItem ->
              val active = subTab == tabItem
              val count = when (tabItem) {
                PlaylistSubTab.LAST_ADDED -> recentTracks.size
                PlaylistSubTab.FAVORITES -> favoriteTracks.size
                PlaylistSubTab.CUSTOM -> playlists.size
              }
              val tabBg by animateColorAsState(
                targetValue = if (active) palette.accent else Color.Transparent,
                animationSpec = tween(220),
                label = "subTabBg"
              )
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(tabBg)
                  .interactiveTap(focusShape = CircleShape) { onSelectSubTab(tabItem) }
                  .testTag("subtab_${tabItem.name.lowercase()}")
                  .padding(
                    vertical = if (isLandscape) 4.dp else 7.dp,
                    horizontal = if (isLandscape) 8.dp else 10.dp
                  ),
                contentAlignment = Alignment.Center
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 3.dp else 5.dp)
                ) {
                  Text(
                    text = tabItem.title,
                    style = TextStyle(
                      fontFamily = PlusJakartaFontFamily,
                      fontSize = if (isLandscape) 10.5.sp else 11.5.sp,
                      lineHeight = if (isLandscape) 12.sp else 14.sp,
                      fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                      color = if (active) palette.onAccent else palette.muted,
                      platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1
                  )
                  Box(
                    modifier = Modifier
                      .clip(CircleShape)
                      .background(
                        if (active) Color.White.copy(alpha = 0.28f)
                        else palette.muted.copy(alpha = 0.13f)
                      )
                      .padding(
                        horizontal = if (isLandscape) 5.dp else 6.dp,
                        vertical = if (isLandscape) 1.dp else 1.5.dp
                      )
                  ) {
                    Text(
                      text = "$count",
                      style = TextStyle(
                        fontSize = if (isLandscape) 8.5.sp else 9.5.sp,
                        lineHeight = if (isLandscape) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) palette.onAccent else palette.muted,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                      )
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    when (subTab) {
      PlaylistSubTab.LAST_ADDED -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "Last added",
              fontFamily = PlusJakartaFontFamily,
              fontSize = 17.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.3).sp,
              color = palette.text
            )
            CountBadgePill(text = "${recentTracks.size} songs")
          }
          PillButton(
            onClick = onPickAudioFiles,
            primary = true,
            modifier = Modifier.testTag("last_added_add_audio_button")
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Audio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }

        if (recentTracks.isEmpty()) {
          DashedEmptyState(
            icon = AppIcons.Schedule,
            title = "No Recently Added Songs",
            subtitle = "Import local audio files to see your latest songs here.\nThey stay saved even after closing the app.",
            actionLabel = "Add Audio Files",
            onAction = onPickAudioFiles,
            modifier = Modifier.weight(1f)
          )
        } else {
          LazyColumn(
            state = scrollStates.lastAddedListState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
          ) {
            recentDateGroups.forEach { group ->
              val dateLabel = group.label
              val items = group.tracks
              item(key = "hdr_$dateLabel", contentType = "date_header") {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = dateLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.muted
                  )
                  Text(
                    text = "${items.size} added",
                    fontSize = 11.sp,
                    color = palette.muted
                  )
                }
              }
              items(
                items = items,
                key = { t -> "recent_${t.id}" },
                contentType = { _ -> "track_row" }
              ) { track ->
                TrackRow(
                  track = track,
                  isActive = track.id == currentTrackId,
                  isPlaying = isPlaying && track.id == currentTrackId,
                  isFavorite = favorites.contains(track.signature),
                  onClick = { onPlayTrack(track, recentTracks) },
                  onToggleFavorite = { onToggleFavorite(track) },
                  onEdit = { onEditTrack(track) },
                  onAddToPlaylist = { onPickPlaylistForTrack(track) }
                )
              }
            }
          }
        }
      }

      PlaylistSubTab.FAVORITES -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "Favorite ❤️",
              fontFamily = PlusJakartaFontFamily,
              fontSize = 17.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.3).sp,
              color = palette.text
            )
            CountBadgePill(text = "${favoriteTracks.size} songs")
          }
          if (favoriteTracks.isNotEmpty()) {
            PillButton(
              onClick = { onShuffleTracks(favoriteTracks) },
              primary = true,
              modifier = Modifier.testTag("shuffle_favorites_button")
            ) {
              Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                text = "Shuffle All",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }

        if (favoriteTracks.isEmpty()) {
          DashedEmptyState(
            icon = Icons.Outlined.FavoriteBorder,
            title = "No Favorites Yet",
            subtitle = "Tap the heart icon on any song or inside the player to save it to Favorite ❤️.",
            actionLabel = if (totalTrackCount == 0) "Add Audio Files" else null,
            onAction = onPickAudioFiles,
            modifier = Modifier.weight(1f)
          )
        } else {
          LazyColumn(
            state = scrollStates.favoritesListState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
          ) {
            items(
              items = favoriteTracks,
              key = { t -> "fav_${t.id}" },
              contentType = { _ -> "track_row" }
            ) { track ->
              TrackRow(
                track = track,
                isActive = track.id == currentTrackId,
                isPlaying = isPlaying && track.id == currentTrackId,
                isFavorite = true,
                onClick = { onPlayTrack(track, favoriteTracks) },
                onToggleFavorite = { onToggleFavorite(track) },
                onEdit = { onEditTrack(track) },
                onAddToPlaylist = { onPickPlaylistForTrack(track) }
              )
            }
          }
        }
      }

      PlaylistSubTab.CUSTOM -> {
        val selectedPlaylist = if (subFilter?.type == "playlist") {
          playlists.find { it.id == subFilter.value }
        } else null

        if (selectedPlaylist != null) {
          val plTracks = subFilterTracks
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f)
            ) {
              PillButton(
                onClick = onClearSubFilter,
                modifier = Modifier.testTag("playlist_back_button")
              ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Back", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
              Column {
                Text(
                  text = selectedPlaylist.name,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${plTracks.size} songs",
                  fontSize = 11.sp,
                  color = palette.muted
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (plTracks.isNotEmpty()) {
                PillButton(
                  onClick = { onShuffleTracks(plTracks) },
                  primary = true,
                  modifier = Modifier.testTag("shuffle_playlist_button")
                ) {
                  Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "Shuffle All",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                  )
                }
              }
              PillButton(
                onClick = { onDeletePlaylist(selectedPlaylist.id) },
                danger = true,
                modifier = Modifier.testTag("delete_playlist_button")
              ) {
                Icon(AppIcons.DeleteOutline, contentDescription = "Delete playlist", modifier = Modifier.size(16.dp))
              }
            }
          }

          if (plTracks.isEmpty()) {
            DashedEmptyState(
              icon = AppIcons.QueueMusic,
              title = "Playlist is Empty",
              subtitle = "Tap the + button on any song to add it to \"${selectedPlaylist.name}\".",
              actionLabel = null,
              onAction = {},
              modifier = Modifier.weight(1f)
            )
          } else {
            LazyColumn(
              state = scrollStates.customPlaylistTracksState,
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(bottom = 12.dp)
            ) {
              items(
                items = plTracks,
                key = { t -> "pl_${selectedPlaylist.id}_${t.id}" },
                contentType = { _ -> "track_row" }
              ) { track ->
                TrackRow(
                  track = track,
                  isActive = track.id == currentTrackId,
                  isPlaying = isPlaying && track.id == currentTrackId,
                  isFavorite = favorites.contains(track.signature),
                  onClick = { onPlayTrack(track, plTracks) },
                  onToggleFavorite = { onToggleFavorite(track) },
                  onEdit = { onEditTrack(track) },
                  onAddToPlaylist = { onRemoveFromPlaylist(selectedPlaylist, track) },
                  trailingExtraIcon = AppIcons.RemoveCircleOutline,
                  trailingExtraContentDescription = "Remove from playlist"
                )
              }
            }
          }
        } else {
          var newName by remember { mutableStateOf("") }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            CompactPillTextField(
              value = newName,
              onValueChange = { newName = it },
              placeholder = "New playlist name...",
              modifier = Modifier
                .weight(1f)
                .testTag("new_playlist_name_input")
            )
            PillButton(
              onClick = {
                onCreatePlaylist(newName)
                newName = ""
              },
              primary = true,
              modifier = Modifier.testTag("create_playlist_button")
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(3.dp))
              Text("Create", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }

          if (playlistCards.isEmpty()) {
            DashedEmptyState(
              icon = AppIcons.LibraryMusic,
              title = "No Playlists Yet",
              subtitle = "Create a custom playlist above to organize your favorite tracks.",
              actionLabel = null,
              onAction = {},
              modifier = Modifier.weight(1f)
            )
          } else {
            LazyVerticalGrid(
              state = scrollStates.customPlaylistsGridState,
              columns = GridCells.Adaptive(minSize = 148.dp),
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 12.dp)
            ) {
              items(
                items = playlistCards,
                key = { card -> card.playlist.id },
                contentType = { _ -> "media_grid_card" }
              ) { card ->
                val pl = card.playlist
                val containsActiveTrack = currentTrackId != null &&
                  playlists.any { p ->
                    p.id == pl.id && p.trackSignatures.isNotEmpty()
                  } && subFilter?.value == pl.id
                MediaGridCard(
                  title = pl.name,
                  subtitle = "${card.songCount} song${if (card.songCount == 1) "" else "s"}",
                  artworkPath = card.artworkPath,
                  isHighlighted = containsActiveTrack,
                  onClick = { onOpenSubFilter("playlist", pl.id) },
                  modifier = Modifier.testTag("playlist_card_${pl.id}")
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FoldersTabContent(
  folderGroups: List<FolderGroupSummary>,
  subFilterTracks: List<Track>,
  favorites: Set<String>,
  currentTrackId: String?,
  isPlaying: Boolean,
  subFilter: SubFilter?,
  foldersListState: LazyListState,
  folderTracksState: LazyListState,
  isLandscape: Boolean = false,
  onOpenSubFilter: (String, String) -> Unit,
  onClearSubFilter: () -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onEditTrack: (Track) -> Unit,
  onPickPlaylistForTrack: (Track) -> Unit,
  onShuffleTracks: (List<Track>) -> Unit,
  onLinkFolder: () -> Unit,
  onRemoveFolder: (FolderGroupSummary) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val activeFolderPath = if (subFilter?.type == "folder") subFilter.value else null

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 12.dp, vertical = if (isLandscape) 8.dp else 12.dp),
    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp)
  ) {
    if (activeFolderPath != null) {
      val folderTracks = subFilterTracks
      val folderDisplay = activeFolderPath.substringAfterLast('/').ifBlank { activeFolderPath }
      val folderParent = if (activeFolderPath.contains('/')) activeFolderPath.substringBeforeLast('/') else ""
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          PillButton(
            onClick = onClearSubFilter,
            modifier = Modifier.testTag("folder_back_button")
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Back", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          Column {
            Text(
              text = folderDisplay,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = if (folderParent.isNotBlank()) {
                "$folderParent • ${folderTracks.size} song${if (folderTracks.size == 1) "" else "s"}"
              } else {
                "${folderTracks.size} song${if (folderTracks.size == 1) "" else "s"}"
              },
              fontSize = 11.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        if (folderTracks.isNotEmpty()) {
          PillButton(
            onClick = { onShuffleTracks(folderTracks) },
            primary = true,
            modifier = Modifier.testTag("shuffle_folder_button")
          ) {
            Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Shuffle All",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }

      if (folderTracks.isEmpty()) {
        DashedEmptyState(
          icon = AppIcons.FolderOpen,
          title = "Folder is Empty",
          subtitle = "No audio files are currently in this folder.",
          actionLabel = null,
          onAction = {},
          modifier = Modifier.weight(1f)
        )
      } else {
        LazyColumn(
          state = folderTracksState,
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 12.dp)
        ) {
          items(
            items = folderTracks,
            key = { t -> "fld_${activeFolderPath}_${t.id}" },
            contentType = { _ -> "track_row" }
          ) { track ->
            TrackRow(
              track = track,
              isActive = track.id == currentTrackId,
              isPlaying = isPlaying && track.id == currentTrackId,
              isFavorite = favorites.contains(track.signature),
              onClick = { onPlayTrack(track, folderTracks) },
              onToggleFavorite = { onToggleFavorite(track) },
              onEdit = { onEditTrack(track) },
              onAddToPlaylist = { onPickPlaylistForTrack(track) }
            )
          }
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "Folders",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            color = palette.text
          )
          CountBadgePill(text = "${folderGroups.size} folder${if (folderGroups.size == 1) "" else "s"}")
        }
        PillButton(
          onClick = onLinkFolder,
          primary = true,
          modifier = Modifier.testTag("folder_link_button")
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(3.dp))
          Text("Link Folder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }

      if (folderGroups.isEmpty()) {
        DashedEmptyState(
          icon = AppIcons.FolderOpen,
          title = "No Song Folders Detected",
          subtitle = "Sync device audio or link a music folder to browse detected song folders here.",
          actionLabel = "Link Folder",
          onAction = onLinkFolder,
          modifier = Modifier.weight(1f)
        )
      } else {
        var pendingRemoveFolder by remember { mutableStateOf<FolderGroupSummary?>(null) }

        LazyColumn(
          state = foldersListState,
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(bottom = 12.dp)
        ) {
          items(
            items = folderGroups,
            key = { g -> "folder_group_${g.pathKey}" },
            contentType = { _ -> "folder_row" }
          ) { group ->
            FolderRowCard(
              group = group,
              onClick = { onOpenSubFilter("folder", group.pathKey) },
              onLongClick = { pendingRemoveFolder = group }
            )
          }
        }

        pendingRemoveFolder?.let { target ->
          RemoveFolderDialog(
            group = target,
            onDismiss = { pendingRemoveFolder = null },
            onConfirmRemove = {
              pendingRemoveFolder = null
              onRemoveFolder(target)
            }
          )
        }
      }
    }
  }
}

@Composable
private fun RemoveFolderDialog(
  group: FolderGroupSummary,
  onDismiss: () -> Unit,
  onConfirmRemove: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.1f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.88f).coerceAtMost(420.dp))
        .heightIn(max = modalBounds.modalMaxHeight(360.dp))
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(DangerRed.copy(alpha = 0.14f))
              .border(1.dp, DangerRed.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.DeleteOutline,
              contentDescription = null,
              tint = DangerRed,
              modifier = Modifier.size(20.dp)
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Remove Folder?",
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
            Text(
              text = "${group.displayName} • ${group.count} song${if (group.count == 1) "" else "s"}",
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        if (group.parentPath.isNotBlank()) {
          Text(
            text = "Path: ${group.pathKey}",
            fontSize = 11.5.sp,
            color = palette.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }

        Text(
          text = "Removes this folder and all ${group.count} song${if (group.count == 1) "" else "s"} inside it from your library, playlists, favorites, and offline cache.",
          fontSize = 12.5.sp,
          lineHeight = 18.sp,
          color = palette.text.copy(alpha = 0.85f)
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("cancel_remove_folder_button")
          ) {
            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          PillButton(
            onClick = onConfirmRemove,
            danger = true,
            modifier = Modifier.testTag("confirm_remove_folder_button")
          ) {
            Icon(AppIcons.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Remove", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun FolderRowCard(
  group: FolderGroupSummary,
  onClick: () -> Unit,
  onLongClick: () -> Unit = {}
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val haptic = LocalHapticFeedback.current
  val radius = (settings.cornerRadiusDp * 0.95f).coerceAtLeast(14f).dp
  var isFocused by remember { mutableStateOf(false) }
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = group.artworkPath,
    fallbackColor = palette.accent,
    enabled = isFocused
  )
  val borderColor by animateColorAsState(
    targetValue = if (isFocused) ambientColor.copy(alpha = 0.55f) else palette.glassBorder,
    animationSpec = tween(220),
    label = "folderRowBorder"
  )
  val shadowElev by animateDpAsState(
    targetValue = when {
      isFocused -> 6.dp
      !palette.isDark -> 2.dp
      else -> 0.dp
    },
    animationSpec = tween(220),
    label = "folderRowShadow"
  )
  val cardBrush = remember(
    palette.elevatedSurfaceTop,
    palette.elevatedSurfaceBottom,
    isFocused,
    ambientColor
  ) {
    val top = if (isFocused) lerp(palette.elevatedSurfaceTop, ambientColor, 0.10f) else palette.elevatedSurfaceTop
    val bottom = if (isFocused) lerp(palette.elevatedSurfaceBottom, ambientColor, 0.05f) else palette.elevatedSurfaceBottom
    Brush.verticalGradient(listOf(top, bottom))
  }

  val folderShape = RoundedCornerShape(radius)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = folderShape,
        brush = cardBrush,
        borderWidth = 1.dp,
        borderColor = borderColor,
        shadowElevation = shadowElev,
        allowShadow = !palette.isGlassActive,
        shadowColor = palette.softShadowColor
      )
      .onFocusChanged { isFocused = it.isFocused }
      .interactiveTap(
        focusShape = folderShape,
        onClick = onClick,
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onLongClick()
        }
      )
      .testTag("folder_row_${group.displayName.lowercase().replace(" ", "_")}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(46.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(
            Brush.linearGradient(
              listOf(
                palette.accent.copy(alpha = 0.16f),
                palette.teal.copy(alpha = 0.12f)
              )
            )
          )
          .border(1.dp, palette.accent.copy(alpha = 0.24f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = AppIcons.Folder,
          contentDescription = null,
          tint = palette.accent,
          modifier = Modifier.size(22.dp)
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = group.displayName,
          fontFamily = PlusJakartaFontFamily,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = if (group.parentPath.isNotBlank()) {
            "${group.parentPath} • ${group.count} song${if (group.count == 1) "" else "s"}"
          } else {
            "${group.count} song${if (group.count == 1) "" else "s"}"
          },
          fontSize = 11.5.sp,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      CountBadgePill(text = "${group.count}")
    }
  }
}

@Composable
private fun SongsTabContent(
  totalTrackCount: Int,
  filteredTracks: List<Track>,
  subFilter: SubFilter? = null,
  subFilterTracks: List<Track> = emptyList(),
  favorites: Set<String>,
  currentTrackId: String?,
  isPlaying: Boolean,
  searchQuery: String,
  sortOrder: SortOrder,
  listState: LazyListState,
  onSearchQueryChange: (String) -> Unit,
  onSortOrderChange: (SortOrder) -> Unit,
  onClearSubFilter: () -> Unit = {},
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onEditTrack: (Track) -> Unit,
  onPickPlaylistForTrack: (Track) -> Unit,
  onShuffleAll: () -> Unit,
  onShuffleTracks: (List<Track>) -> Unit = {},
  onPickAudioFiles: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  var showSortMenu by remember { mutableStateOf(false) }
  val isAlbumFilter = subFilter?.type == "album"
  val displayedTracks = remember(isAlbumFilter, subFilterTracks, filteredTracks, searchQuery, sortOrder) {
    if (!isAlbumFilter) {
      filteredTracks
    } else {
      val q = searchQuery.trim()
      val searched = if (q.isEmpty()) {
        subFilterTracks
      } else {
        subFilterTracks.filter {
          it.title.contains(q, ignoreCase = true) ||
            it.artist.contains(q, ignoreCase = true) ||
            it.album.contains(q, ignoreCase = true)
        }
      }
      when (sortOrder) {
        SortOrder.ADDED_DESC -> searched.sortedByDescending { it.addedAt }
        SortOrder.ADDED_ASC -> searched.sortedBy { it.addedAt }
        SortOrder.TITLE -> searched.sortedBy { it.title.lowercase() }
        SortOrder.ARTIST -> searched.sortedBy { it.artist.lowercase() }
        SortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
      }
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 12.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Search & Sort row
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      CompactPillTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = "Search songs, artists, albums...",
        leadingIcon = {
          Icon(
            Icons.Rounded.Search,
            contentDescription = "Search",
            tint = palette.muted,
            modifier = Modifier.size(16.dp)
          )
        },
        trailingIcon = if (searchQuery.isNotEmpty()) {
          {
            Icon(
              Icons.Rounded.Close,
              contentDescription = "Clear search",
              tint = palette.muted,
              modifier = Modifier
                .size(16.dp)
                .clickable { onSearchQueryChange("") }
            )
          }
        } else null,
        modifier = Modifier
          .weight(1f)
          .testTag("songs_search_input")
      )

      Box {
        PillButton(
          onClick = { showSortMenu = true },
          modifier = Modifier.testTag("songs_sort_button")
        ) {
          Icon(AppIcons.Sort, contentDescription = "Sort", modifier = Modifier.size(16.dp))
        }
        DropdownMenu(
          expanded = showSortMenu,
          onDismissRequest = { showSortMenu = false },
          containerColor = palette.card,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, palette.border)
        ) {
          SortOrder.entries.forEachIndexed { idx, order ->
            if (idx > 0) {
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
            }
            DropdownMenuItem(
              text = {
                Text(
                  text = order.label,
                  fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal,
                  color = if (order == sortOrder) palette.accent else palette.text
                )
              },
              colors = MenuDefaults.itemColors(textColor = palette.text),
              onClick = {
                onSortOrderChange(order)
                showSortMenu = false
              }
            )
          }
        }
      }
    }

    if (isAlbumFilter) {
      val albumArtPath = remember(subFilterTracks) {
        subFilterTracks.firstOrNull { !it.artworkPath.isNullOrBlank() }?.artworkPath
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("album_subfilter_header"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          PillButton(
            onClick = onClearSubFilter,
            modifier = Modifier.testTag("album_back_button")
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Back", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          if (!albumArtPath.isNullOrBlank()) {
            CoverArtImage(
              artworkPath = albumArtPath,
              contentDescription = subFilter?.value ?: "Album",
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = subFilter?.value.orEmpty(),
              fontFamily = PlusJakartaFontFamily,
              fontSize = 15.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Album • ${displayedTracks.size} song${if (displayedTracks.size == 1) "" else "s"}",
              fontSize = 11.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        if (displayedTracks.isNotEmpty()) {
          PillButton(
            onClick = { onShuffleTracks(displayedTracks) },
            primary = true,
            modifier = Modifier.testTag("album_shuffle_all_button")
          ) {
            Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Shuffle all", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "All Songs",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            color = palette.text
          )
          CountBadgePill("${displayedTracks.size} songs")
        }
        PillButton(
          onClick = onShuffleAll,
          primary = true,
          modifier = Modifier.testTag("songs_shuffle_all_button")
        ) {
          Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Shuffle all", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (displayedTracks.isEmpty()) {
      DashedEmptyState(
        icon = AppIcons.MusicNote,
        title = if (totalTrackCount == 0) "Your Library is Empty" else "No Matching Songs",
        subtitle = if (totalTrackCount == 0) {
          "Import MP3, M4A, FLAC, WAV, or OGG files from local storage for offline playback."
        } else {
          "Try clearing your search filter."
        },
        actionLabel = if (totalTrackCount == 0) "Add Audio Files" else null,
        onAction = onPickAudioFiles,
        modifier = Modifier.weight(1f)
      )
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
      ) {
        items(
          items = displayedTracks,
          key = { t -> "song_${t.id}" },
          contentType = { _ -> "track_row" }
        ) { track ->
          TrackRow(
            track = track,
            isActive = track.id == currentTrackId,
            isPlaying = isPlaying && track.id == currentTrackId,
            isFavorite = favorites.contains(track.signature),
            onClick = { onPlayTrack(track, displayedTracks) },
            onToggleFavorite = { onToggleFavorite(track) },
            onEdit = { onEditTrack(track) },
            onAddToPlaylist = { onPickPlaylistForTrack(track) }
          )
        }
      }
    }
  }
}

@Composable
private fun GroupedMediaTabContent(
  groupType: String,
  emptyTitle: String,
  emptySubtitle: String,
  emptyIcon: ImageVector,
  groups: List<MediaGroupSummary>,
  groupTracks: List<Track>,
  favorites: Set<String>,
  currentTrackId: String?,
  isPlaying: Boolean,
  subFilter: SubFilter?,
  gridState: LazyGridState,
  tracksListState: LazyListState,
  onOpenSubFilter: (String, String) -> Unit,
  onClearSubFilter: () -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onEditTrack: (Track) -> Unit,
  onPickPlaylistForTrack: (Track) -> Unit,
  onShuffleTracks: (List<Track>) -> Unit,
  onPickAudioFiles: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val activeGroup = if (subFilter?.type == groupType) subFilter.value else null

  if (activeGroup != null) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          PillButton(
            onClick = onClearSubFilter,
            modifier = Modifier.testTag("${groupType}_back_button")
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Back", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          Column {
            Text(
              text = activeGroup,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "${groupTracks.size} song${if (groupTracks.size == 1) "" else "s"}",
              fontSize = 11.sp,
              color = palette.muted
            )
          }
        }
        if (groupTracks.isNotEmpty()) {
          PillButton(
            onClick = { onShuffleTracks(groupTracks) },
            primary = true,
            modifier = Modifier.testTag("${groupType}_shuffle_all_button")
          ) {
            Icon(AppIcons.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Shuffle All",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }

      LazyColumn(
        state = tracksListState,
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
      ) {
        items(
          items = groupTracks,
          key = { t -> "${groupType}_${t.id}" },
          contentType = { _ -> "track_row" }
        ) { track ->
          TrackRow(
            track = track,
            isActive = track.id == currentTrackId,
            isPlaying = isPlaying && track.id == currentTrackId,
            isFavorite = favorites.contains(track.signature),
            onClick = { onPlayTrack(track, groupTracks) },
            onToggleFavorite = { onToggleFavorite(track) },
            onEdit = { onEditTrack(track) },
            onAddToPlaylist = { onPickPlaylistForTrack(track) }
          )
        }
      }
    }
    return
  }

  if (groups.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp)
    ) {
      DashedEmptyState(
        icon = emptyIcon,
        title = emptyTitle,
        subtitle = emptySubtitle,
        actionLabel = "Add Audio Files",
        onAction = onPickAudioFiles,
        modifier = Modifier.fillMaxSize()
      )
    }
  } else {
    LazyVerticalGrid(
      state = gridState,
      columns = GridCells.Adaptive(minSize = 148.dp),
      modifier = Modifier
        .fillMaxSize()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      contentPadding = PaddingValues(bottom = 12.dp)
    ) {
      item(span = { GridItemSpan(maxLineSpan) }, contentType = "grid_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = groupType.replaceFirstChar { it.uppercase() } + "s",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            color = palette.text
          )
          CountBadgePill("${groups.size}")
        }
      }
      items(
        items = groups,
        key = { g -> "${groupType}_${g.name}" },
        contentType = { _ -> "media_grid_card" }
      ) { group ->
        MediaGridCard(
          title = group.name,
          subtitle = "${group.count} song${if (group.count == 1) "" else "s"}",
          artworkPath = group.artworkPath,
          isHighlighted = subFilter?.type == groupType && subFilter.value == group.name,
          onClick = { onOpenSubFilter(groupType, group.name) },
          modifier = Modifier.testTag("${groupType}_card_${group.name.lowercase().replace(" ", "_")}")
        )
      }
    }
  }
}

@Composable
private fun MediaGridCard(
  title: String,
  subtitle: String,
  artworkPath: String?,
  isHighlighted: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val radius = (settings.cornerRadiusDp * 1.12f).coerceAtLeast(16f).dp
  val artRadius = (radius - 4.dp).coerceAtLeast(10.dp)
  var isFocused by remember { mutableStateOf(false) }
  val isSelectedOrFocused = isHighlighted || isFocused
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = artworkPath,
    fallbackColor = palette.accent,
    enabled = isSelectedOrFocused
  )
  val borderColor by animateColorAsState(
    targetValue = if (isSelectedOrFocused) ambientColor.copy(alpha = 0.58f) else palette.glassBorder,
    animationSpec = tween(240),
    label = "gridCardBorder"
  )
  val shadowElev by animateDpAsState(
    targetValue = when {
      isSelectedOrFocused -> 7.dp
      !palette.isDark -> 3.dp
      else -> 0.dp
    },
    animationSpec = tween(240),
    label = "gridCardShadow"
  )
  val cardBrush = remember(
    palette.elevatedSurfaceTop,
    palette.elevatedSurfaceBottom,
    isSelectedOrFocused,
    ambientColor
  ) {
    val top = if (isSelectedOrFocused) lerp(palette.elevatedSurfaceTop, ambientColor, 0.14f) else palette.elevatedSurfaceTop
    val bottom = if (isSelectedOrFocused) lerp(palette.elevatedSurfaceBottom, ambientColor, 0.06f) else palette.elevatedSurfaceBottom
    Brush.verticalGradient(listOf(top, bottom))
  }

  val gridShape = RoundedCornerShape(radius)
  Box(
    modifier = modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = gridShape,
        brush = cardBrush,
        borderWidth = if (isSelectedOrFocused) 1.3.dp else 1.dp,
        borderColor = borderColor,
        shadowElevation = shadowElev,
        allowShadow = !palette.isGlassActive,
        shadowColor = palette.softShadowColor
      )
      .onFocusChanged { isFocused = it.isFocused }
      .interactiveTap(focusShape = gridShape, onClick = onClick)
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1f)
          .clip(RoundedCornerShape(artRadius))
          .border(
            width = 0.75.dp,
            color = if (palette.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
            shape = RoundedCornerShape(artRadius)
          )
      ) {
        CoverArtImage(
          artworkPath = artworkPath,
          contentDescription = title,
          thumbnailSizeDp = 160.dp,
          modifier = Modifier.fillMaxSize()
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          fontFamily = PlusJakartaFontFamily,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
fun TrackRow(
  track: Track,
  isActive: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEdit: () -> Unit,
  onAddToPlaylist: () -> Unit,
  trailingExtraIcon: ImageVector = Icons.Rounded.Add,
  trailingExtraContentDescription: String = "Add to playlist"
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val radius = (settings.cornerRadiusDp * 0.95f).coerceAtLeast(14f).dp
  val artRadius = (radius * 0.68f).coerceAtLeast(10.dp)
  val artRadiusPx = remember(artRadius, density.density) { with(density) { artRadius.toPx() } }
  var artworkBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
  val dateStr = remember(track.addedAt) {
    trackDateFormat.get()!!.format(Date(track.addedAt))
  }
  var isFocused by remember { mutableStateOf(false) }
  val isHighlighted = isActive || isFocused
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = track.artworkPath,
    fallbackColor = palette.accent,
    enabled = isHighlighted
  )
  val borderColor by animateColorAsState(
    targetValue = if (isHighlighted) ambientColor.copy(alpha = 0.56f) else palette.glassBorder,
    animationSpec = tween(220),
    label = "trackRowBorder"
  )
  val shadowElev by animateDpAsState(
    targetValue = when {
      isHighlighted -> if (palette.isDark) 2.dp else 4.dp
      !palette.isDark -> 1.5.dp
      else -> 0.dp
    },
    animationSpec = tween(220),
    label = "trackRowShadow"
  )
  val rowBrush = remember(
    palette.elevatedSurfaceTop,
    palette.elevatedSurfaceBottom,
    isHighlighted,
    ambientColor
  ) {
    if (isHighlighted) {
      Brush.horizontalGradient(
        listOf(
          lerp(palette.elevatedSurfaceTop, ambientColor, 0.16f),
          lerp(palette.elevatedSurfaceBottom, ambientColor, 0.06f)
        )
      )
    } else {
      Brush.verticalGradient(listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom))
    }
  }

  val rowShape = RoundedCornerShape(radius)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = rowShape,
        brush = rowBrush,
        borderWidth = if (isHighlighted) 1.25.dp else 1.dp,
        borderColor = borderColor,
        shadowElevation = shadowElev,
        allowShadow = !palette.isGlassActive,
        shadowColor = palette.softShadowColor
      )
      .onFocusChanged { isFocused = it.isFocused }
      .interactiveTap(focusShape = rowShape) {
        sharedTransition?.captureTrackRowTap(
          boundsInRoot = artworkBoundsInRoot,
          cornerRadiusPx = artRadiusPx,
          artworkPath = track.artworkPath
        )
        onClick()
      }
      .testTag("track_row_${track.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(48.dp)
          .onGloballyPositioned { coords ->
            if (coords.isAttached) {
              artworkBoundsInRoot = coords.boundsInRoot()
            }
          }
          .clip(RoundedCornerShape(artRadius))
          .border(
            width = 0.75.dp,
            color = if (isHighlighted) ambientColor.copy(alpha = 0.5f)
            else if (palette.isDark) Color.White.copy(alpha = 0.12f)
            else Color.Black.copy(alpha = 0.06f),
            shape = RoundedCornerShape(artRadius)
          )
      ) {
        CoverArtImage(
          artworkPath = track.artworkPath,
          contentDescription = track.title,
          showTextInEmblem = false,
          thumbnailSizeDp = 48.dp,
          modifier = Modifier.fillMaxSize()
        )
        if (isActive) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.radialGradient(
                  listOf(
                    ambientColor.copy(alpha = 0.42f),
                    Color.Black.copy(alpha = 0.48f)
                  )
                )
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isPlaying) AppIcons.GraphicEq else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Playing" else "Selected",
              tint = Color.White,
              modifier = Modifier.size(21.dp)
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Text(
          text = track.title,
          fontFamily = PlusJakartaFontFamily,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = if (isActive) ambientColor else palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${track.artist} • ${track.album} • $dateStr",
          fontSize = 11.5.sp,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      // Compact reorganized [Time + Actions] cluster with tight spacing so music info has maximum width
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = formatMillis(track.durationMs),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.muted,
            maxLines = 1
          )
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .tvFocusHighlight(shape = CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 16.dp),
                onClick = onToggleFavorite
              )
              .testTag("track_fav_${track.id}"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
              tint = if (isFavorite) FavoritePink else palette.muted,
              modifier = Modifier.size(16.dp)
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .tvFocusHighlight(shape = CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 16.dp),
                onClick = onEdit
              )
              .testTag("track_edit_${track.id}"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit metadata",
              tint = palette.muted,
              modifier = Modifier.size(15.dp)
            )
          }
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .tvFocusHighlight(shape = CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 16.dp),
                onClick = onAddToPlaylist
              )
              .testTag("track_playlist_${track.id}"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = trailingExtraIcon,
              contentDescription = trailingExtraContentDescription,
              tint = palette.muted,
              modifier = Modifier.size(16.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun CountBadgePill(text: String) {
  val palette = LocalPlayerPalette.current
  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(palette.accentSoft)
      .border(0.75.dp, palette.accent.copy(alpha = 0.22f), CircleShape)
      .padding(horizontal = 9.dp, vertical = 3.dp)
  ) {
    Text(
      text = text,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = palette.accent
    )
  }
}

@Composable
internal fun DashedEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String?,
  onAction: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val radius = (settings.cornerRadiusDp * 0.95f).coerceAtLeast(14f).dp

  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(radius))
      .background(
        Brush.verticalGradient(listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom))
      ),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRoundRect(
        color = palette.border,
        style = Stroke(
          width = 1.5.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        ),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx())
      )
    }

    Column(
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.elevatedSurfaceTop,
        border = BorderStroke(1.dp, palette.glassBorder),
        shadowElevation = if (palette.isDark || palette.isGlassActive) 0.dp else 4.dp,
        modifier = Modifier.size(52.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(25.dp)
          )
        }
      }
      Text(
        text = title,
        fontFamily = PlusJakartaFontFamily,
        fontSize = 16.5.sp,
        fontWeight = FontWeight.Bold,
        color = palette.text,
        textAlign = TextAlign.Center
      )
      Text(
        text = subtitle,
        fontSize = 12.sp,
        color = palette.muted,
        textAlign = TextAlign.Center,
        lineHeight = 17.5.sp
      )
      if (!actionLabel.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        PillButton(
          onClick = onAction,
          primary = true,
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
          modifier = Modifier.testTag("empty_state_action_button")
        ) {
          Text(actionLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

private val trackDateFormat = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d", Locale.getDefault())
}
