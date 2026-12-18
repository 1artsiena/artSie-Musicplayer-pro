package com.example.ui.modals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.BlurredDropdownMenu
import com.example.ui.components.BlurredMenuDivider
import com.example.ui.components.blurredMenuItemColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeDownloadStatus
import com.example.model.YouTubeDownloadTask
import com.example.model.YouTubePlaylistDetail
import com.example.model.YouTubePlaylistItem
import com.example.model.YouTubeTrackItem
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.PillButton
import com.example.ui.components.cleanGradientCard
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberArtworkAmbientColor
import java.util.Locale

@Composable
internal fun YouTubeSearchInputRow(
  query: String,
  onQueryChange: (String) -> Unit,
  onPasteUrl: () -> Unit,
  onSubmit: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val searchBrush = remember(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom) {
    Brush.verticalGradient(listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom))
  }
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = CircleShape,
        brush = searchBrush,
        borderWidth = 1.dp,
        borderColor = palette.subtleBorder,
        shadowElevation = if (palette.isDark) 0.dp else 2.5.dp,
        allowShadow = true,
        shadowColor = palette.softShadowColor
      )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 5.dp, top = 3.dp, bottom = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Icon(
        imageVector = AppIcons.Search,
        contentDescription = null,
        tint = palette.muted,
        modifier = Modifier.size(18.dp)
      )
      Box(
        modifier = Modifier
          .weight(1f)
          .padding(vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
      ) {
        if (query.isEmpty()) {
          Text(
            text = "Search songs or paste YouTube URL",
            fontSize = 12.5.sp,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          textStyle = TextStyle(
            color = palette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          cursorBrush = SolidColor(palette.accent),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("youtube_search_input")
        )
      }

      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .testTag("youtube_clear_search_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Clear search",
            tint = palette.muted,
            modifier = Modifier.size(17.dp)
          )
        }
      } else {
        IconButton(
          onClick = onPasteUrl,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .testTag("youtube_paste_button")
        ) {
          Icon(
            imageVector = AppIcons.Link,
            contentDescription = "Paste YouTube link from clipboard",
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      PillButton(
        onClick = onSubmit,
        primary = true,
        minHeight = 32.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.testTag("youtube_submit_search_button")
      ) {
        Text(
          text = "Go",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}

@Composable
internal fun YouTubeRecentlyPlayedCardView(
  items: List<YouTubeTrackItem>,
  currentTrackId: String?,
  isPlaying: Boolean,
  isLandscape: Boolean,
  downloads: Map<String, YouTubeDownloadTask>,
  audioQuality: YouTubeAudioQuality,
  onPlayTrack: (YouTubeTrackItem, List<YouTubeTrackItem>) -> Unit,
  onTogglePlayPause: () -> Unit,
  onPlayNext: (YouTubeTrackItem) -> Unit,
  onAddToQueue: (YouTubeTrackItem) -> Unit,
  onStartRadio: (YouTubeTrackItem) -> Unit,
  onDownload: (YouTubeTrackItem) -> Unit,
  onRemoveRecent: (String) -> Unit,
  onClearRecent: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val artRadiusPx = remember(density.density) { with(density) { 12.dp.toPx() } }
  val cardShape = RoundedCornerShape(20.dp)

  if (items.isEmpty()) {
    val emptyBrush = remember(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom) {
      Brush.verticalGradient(listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom))
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .cleanGradientCard(
          shape = cardShape,
          brush = emptyBrush,
          borderWidth = 1.dp,
          borderColor = palette.subtleBorder,
          shadowElevation = if (palette.isDark) 0.dp else 2.dp,
          allowShadow = true,
          shadowColor = palette.softShadowColor
        )
        .testTag("youtube_recently_played_card_empty")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = if (isLandscape) 9.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(if (isLandscape) 38.dp else 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.accentSoft),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.Schedule,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = "RECENTLY PLAYED",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            color = palette.accent
          )
          Text(
            text = "Stream any song or playlist to swipe your recent picks here",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
          )
        }
      }
    }
    return
  }

  val pagerState = rememberPagerState(
    initialPage = 0,
    pageCount = { items.size }
  )
  val headVideoId = items.firstOrNull()?.videoId
  LaunchedEffect(headVideoId) {
    if (items.isNotEmpty() && pagerState.currentPage != 0) {
      pagerState.animateScrollToPage(0)
    }
  }

  val activePageItem = items.getOrNull(pagerState.currentPage) ?: items.first()
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = activePageItem.thumbnailUrl,
    fallbackColor = palette.accent,
    enabled = true
  )
  val animatedAccent by animateColorAsState(
    targetValue = ambientColor,
    animationSpec = tween(260),
    label = "recentCardAccent"
  )
  val cardBrush = remember(
    palette.elevatedSurfaceTop,
    palette.elevatedSurfaceBottom,
    palette.isDark,
    animatedAccent
  ) {
    val top = lerp(
      palette.elevatedSurfaceTop,
      animatedAccent,
      if (palette.isDark) 0.16f else 0.08f
    )
    Brush.verticalGradient(listOf(top, palette.elevatedSurfaceBottom))
  }
  val cardBorder = lerp(
    palette.subtleBorder,
    animatedAccent,
    if (palette.isDark) 0.34f else 0.24f
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = cardShape,
        brush = cardBrush,
        borderWidth = 1.dp,
        borderColor = cardBorder,
        shadowElevation = if (palette.isDark) 0.dp else 3.dp,
        allowShadow = true,
        shadowColor = palette.softShadowColor
      )
      .testTag("youtube_recently_played_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = 12.dp,
          end = 8.dp,
          top = if (isLandscape) 7.dp else 10.dp,
          bottom = if (isLandscape) 7.dp else 10.dp
        ),
      verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
    ) {
      // Compact card eyebrow header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Icon(
            imageVector = AppIcons.Schedule,
            contentDescription = null,
            tint = animatedAccent,
            modifier = Modifier.size(13.dp)
          )
          Text(
            text = "RECENTLY PLAYED",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.85.sp,
            color = palette.muted
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (items.size > 1) {
            Text(
              text = "Swipe",
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              color = palette.muted
            )
          }
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(animatedAccent.copy(alpha = if (palette.isDark) 0.22f else 0.14f))
              .padding(horizontal = 8.dp, vertical = 2.dp)
          ) {
            Text(
              text = "${(pagerState.currentPage + 1).coerceIn(1, items.size)} / ${items.size}",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = animatedAccent
            )
          }
        }
      }

      // Single-card HorizontalPager (swipeable left & right)
      HorizontalPager(
        state = pagerState,
        pageSpacing = 12.dp,
        key = { idx -> items[idx].videoId },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("youtube_recently_played_pager")
      ) { page ->
        val item = items[page]
        val isCurrentItem = currentTrackId == "yt_${item.videoId}"
        val isActivePlaying = isCurrentItem && isPlaying
        val downloadTask = downloads[item.videoId]
        var menuExpanded by remember { mutableStateOf(false) }
        var artworkBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
        val itemShape = RoundedCornerShape(14.dp)

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .interactiveTap(focusShape = itemShape) {
              sharedTransition?.captureTrackRowTap(
                boundsInRoot = artworkBoundsInRoot,
                cornerRadiusPx = artRadiusPx,
                artworkPath = item.thumbnailUrl,
                trackId = "yt_${item.videoId}"
              )
              onPlayTrack(item, items)
            }
            .padding(vertical = 2.dp)
            .testTag("youtube_recent_item_${item.videoId}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val hideOriginForMorph = sharedTransition?.shouldHideTrackOrigin("yt_${item.videoId}") == true
          val artSize = if (isLandscape) 46.dp else 54.dp
          Box(
            modifier = Modifier
              .size(artSize)
              .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                  artworkBoundsInRoot = coords.boundsInRoot()
                }
              }
              .graphicsLayer { alpha = if (hideOriginForMorph) 0f else 1f }
              .clip(RoundedCornerShape(12.dp))
              .border(
                width = 0.85.dp,
                color = if (isCurrentItem) animatedAccent.copy(alpha = 0.65f)
                else if (palette.isDark) Color.White.copy(alpha = 0.14f)
                else Color.Black.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
              )
          ) {
            CoverArtImage(
              artworkPath = item.thumbnailUrl,
              contentDescription = item.title,
              thumbnailSizeDp = artSize,
              modifier = Modifier.fillMaxSize()
            )
            if (isCurrentItem) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.radialGradient(
                      listOf(
                        animatedAccent.copy(alpha = 0.42f),
                        Color.Black.copy(alpha = 0.50f)
                      )
                    )
                  ),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = if (isActivePlaying) AppIcons.GraphicEq else AppIcons.Pause,
                  contentDescription = if (isActivePlaying) "Playing" else "Paused",
                  tint = Color.White,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            Text(
              text = item.title,
              fontFamily = PlusJakartaFontFamily,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = if (isCurrentItem) animatedAccent else palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            val durationPart = item.durationText.ifBlank { formatYouTubeDuration(item.durationMs) }
            val metaLine = buildString {
              append(item.artist.ifBlank { "YouTube Music" })
              if (durationPart.isNotBlank()) {
                append(" • ")
                append(durationPart)
              }
            }
            Text(
              text = metaLine,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Surface(
            onClick = {
              if (isCurrentItem) {
                onTogglePlayPause()
              } else {
                sharedTransition?.captureTrackRowTap(
                  boundsInRoot = artworkBoundsInRoot,
                  cornerRadiusPx = artRadiusPx,
                  artworkPath = item.thumbnailUrl,
                  trackId = "yt_${item.videoId}"
                )
                onPlayTrack(item, items)
              }
            },
            shape = CircleShape,
            color = animatedAccent,
            contentColor = Color.White,
            shadowElevation = if (palette.isDark) 0.dp else 2.dp,
            modifier = Modifier
              .size(40.dp)
              .minimumInteractiveComponentSize()
              .testTag("youtube_recent_play_${item.videoId}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isActivePlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isActivePlaying) {
                  "Pause ${item.title}"
                } else {
                  "Play ${item.title}"
                },
                tint = Color.White,
                modifier = Modifier.size(21.dp)
              )
            }
          }

          Box {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("youtube_recent_more_${item.videoId}")
            ) {
              Icon(
                imageVector = AppIcons.MoreHoriz,
                contentDescription = "Recently played track options",
                tint = palette.muted,
                modifier = Modifier.size(19.dp)
              )
            }
            val ytMenuColors = blurredMenuItemColors()
            BlurredDropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false }
            ) {
              DropdownMenuItem(
                text = { Text("Stream Now") },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onPlayTrack(item, items)
                }
              )
              BlurredMenuDivider()
              DropdownMenuItem(
                text = { Text("Play Next") },
                leadingIcon = { Icon(AppIcons.SkipNext, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onPlayNext(item)
                }
              )
              BlurredMenuDivider()
              DropdownMenuItem(
                text = { Text("Add to Queue") },
                leadingIcon = { Icon(AppIcons.PlaylistAdd, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onAddToQueue(item)
                }
              )
              BlurredMenuDivider()
              DropdownMenuItem(
                text = { Text("Start YouTube Radio") },
                leadingIcon = { Icon(AppIcons.Podcasts, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onStartRadio(item)
                }
              )
              BlurredMenuDivider()
              val dlLabel = when (downloadTask?.status) {
                YouTubeDownloadStatus.COMPLETED -> "Downloaded (${audioQuality.shortLabel})"
                YouTubeDownloadStatus.DOWNLOADING,
                YouTubeDownloadStatus.QUEUED -> "Downloading…"
                YouTubeDownloadStatus.FAILED -> "Retry Download"
                null -> "Download (${audioQuality.shortLabel})"
              }
              DropdownMenuItem(
                text = { Text(dlLabel) },
                leadingIcon = { Icon(AppIcons.Download, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onDownload(item)
                }
              )
              BlurredMenuDivider()
              DropdownMenuItem(
                text = { Text("Remove from Recent") },
                leadingIcon = { Icon(AppIcons.PlaylistRemove, contentDescription = null) },
                colors = ytMenuColors,
                onClick = {
                  menuExpanded = false
                  onRemoveRecent(item.videoId)
                }
              )
              if (items.size > 1) {
                BlurredMenuDivider()
                DropdownMenuItem(
                  text = { Text("Clear Recently Played") },
                  leadingIcon = { Icon(AppIcons.ClearAll, contentDescription = null) },
                  colors = ytMenuColors,
                  onClick = {
                    menuExpanded = false
                    onClearRecent()
                  }
                )
              }
            }
          }
        }
      }

      // Page indicator dots when multiple recent items exist
      if (items.size > 1) {
        val maxDots = 7
        val windowStart = when {
          items.size <= maxDots -> 0
          pagerState.currentPage <= maxDots / 2 -> 0
          pagerState.currentPage >= items.size - (maxDots / 2) - 1 -> items.size - maxDots
          else -> pagerState.currentPage - (maxDots / 2)
        }
        val windowEnd = (windowStart + minOf(maxDots, items.size))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(end = 4.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          for (idx in windowStart until windowEnd) {
            val isSelected = idx == pagerState.currentPage
            val dotWidth by animateDpAsState(
              targetValue = if (isSelected) 18.dp else 6.dp,
              animationSpec = tween(220),
              label = "recentDotWidth"
            )
            Box(
              modifier = Modifier
                .padding(horizontal = 2.5.dp)
                .height(5.dp)
                .width(dotWidth)
                .clip(CircleShape)
                .background(
                  if (isSelected) animatedAccent
                  else palette.muted.copy(alpha = if (palette.isDark) 0.38f else 0.28f)
                )
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun YouTubePlaylistShelf(
  playlists: List<YouTubePlaylistItem>,
  activePlaylistId: String? = null,
  onOpenPlaylist: (String) -> Unit
) {
  val palette = LocalPlayerPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Charts & Playlists",
        fontFamily = PlusJakartaFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.25).sp,
        color = palette.text
      )
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(palette.accentSoft)
          .padding(horizontal = 8.dp, vertical = 2.dp)
      ) {
        Text(
          text = "${playlists.size}",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          color = palette.accent
        )
      }
    }
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      contentPadding = PaddingValues(vertical = 2.dp)
    ) {
      items(playlists, key = { it.playlistId }) { pl ->
        var isFocused by remember { mutableStateOf(false) }
        val isHighlighted = isFocused || activePlaylistId == pl.playlistId
        val ambientColor = rememberArtworkAmbientColor(
          artworkPath = pl.thumbnailUrl,
          fallbackColor = palette.accent,
          enabled = isHighlighted
        )
        val plShape = RoundedCornerShape(18.dp)
        Box(
          modifier = Modifier
            .width(152.dp)
            .clip(plShape)
            .then(
              if (isHighlighted) Modifier.background(ambientColor.copy(alpha = 0.14f))
              else Modifier
            )
            .onFocusChanged { isFocused = it.isFocused }
            .interactiveTap(
              focusShape = plShape,
              onClick = { onOpenPlaylist(pl.playlistId) }
            )
            .testTag("youtube_playlist_card_${pl.playlistId}")
        ) {
          Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            val useSquareThumb = LocalAppSettings.current.squareVideoThumbnails
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .then(if (useSquareThumb) Modifier.aspectRatio(1f) else Modifier.height(106.dp))
                .clip(RoundedCornerShape(13.dp))
                .border(
                  width = 0.75.dp,
                  color = if (palette.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                  shape = RoundedCornerShape(13.dp)
                )
            ) {
              CoverArtImage(
                artworkPath = pl.thumbnailUrl,
                contentDescription = pl.title,
                thumbnailSizeDp = 152.dp,
                modifier = Modifier.fillMaxSize()
              )
              Box(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(6.dp)
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.54f))
                  .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = AppIcons.QueueMusic,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(14.dp)
                )
              }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = pl.title,
                fontFamily = PlusJakartaFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
              )
              if (pl.subtitle.isNotBlank()) {
                Text(
                  text = pl.subtitle,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = palette.muted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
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
internal fun YouTubeTrackRow(
  item: YouTubeTrackItem,
  isCurrentPlaying: Boolean,
  downloadTask: YouTubeDownloadTask?,
  audioQuality: YouTubeAudioQuality,
  onPlay: () -> Unit,
  onPlayNext: () -> Unit,
  onAddToQueue: () -> Unit,
  onStartRadio: () -> Unit,
  onDownload: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val artRadiusPx = remember(density.density) { with(density) { 11.dp.toPx() } }
  var artworkBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }
  var isFocused by remember { mutableStateOf(false) }
  val isHighlighted = isCurrentPlaying || isFocused
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = item.thumbnailUrl,
    fallbackColor = palette.accent,
    enabled = isHighlighted
  )
  val ytRowShape = RoundedCornerShape(15.dp)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(ytRowShape)
      .then(
        if (isHighlighted) Modifier.background(ambientColor.copy(alpha = 0.14f))
        else Modifier
      )
      .onFocusChanged { isFocused = it.isFocused }
      .interactiveTap(focusShape = ytRowShape) {
        sharedTransition?.captureTrackRowTap(
          boundsInRoot = artworkBoundsInRoot,
          cornerRadiusPx = artRadiusPx,
          artworkPath = item.thumbnailUrl,
          trackId = "yt_${item.videoId}"
        )
        onPlay()
      }
      .testTag("youtube_track_row_${item.videoId}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      val hideOriginForMorph = sharedTransition?.shouldHideTrackOrigin("yt_${item.videoId}") == true
      Box(
        modifier = Modifier
          .size(48.dp)
          .onGloballyPositioned { coords ->
            if (coords.isAttached) {
              artworkBoundsInRoot = coords.boundsInRoot()
            }
          }
          .graphicsLayer { alpha = if (hideOriginForMorph) 0f else 1f }
          .clip(RoundedCornerShape(11.dp))
          .border(
            width = 0.75.dp,
            color = if (isHighlighted) ambientColor.copy(alpha = 0.5f)
            else if (palette.isDark) Color.White.copy(alpha = 0.12f)
            else Color.Black.copy(alpha = 0.06f),
            shape = RoundedCornerShape(11.dp)
          )
      ) {
        CoverArtImage(
          artworkPath = item.thumbnailUrl,
          contentDescription = item.title,
          thumbnailSizeDp = 48.dp,
          modifier = Modifier.fillMaxSize()
        )
        if (isCurrentPlaying) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.radialGradient(
                  listOf(
                    ambientColor.copy(alpha = 0.45f),
                    Color.Black.copy(alpha = 0.48f)
                  )
                )
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.GraphicEq,
              contentDescription = "Playing",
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
          text = item.title,
          fontFamily = PlusJakartaFontFamily,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (isCurrentPlaying) ambientColor else palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val durationPart = item.durationText.ifBlank { formatYouTubeDuration(item.durationMs) }
        val metaLine = buildString {
          append(item.artist.ifBlank { "YouTube Music" })
          if (durationPart.isNotBlank()) {
            append(" • ")
            append(durationPart)
          }
        }
        Text(
          text = metaLine,
          fontSize = 11.5.sp,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      IconButton(
        onClick = onDownload,
        modifier = Modifier
          .size(44.dp)
          .testTag("youtube_download_${item.videoId}")
      ) {
        when (downloadTask?.status) {
          YouTubeDownloadStatus.QUEUED,
          YouTubeDownloadStatus.DOWNLOADING -> {
            CircularProgressIndicator(
              progress = {
                if (downloadTask.progressFraction > 0f) downloadTask.progressFraction else 0.25f
              },
              strokeWidth = 2.2.dp,
              color = palette.accent,
              modifier = Modifier.size(18.dp)
            )
          }
          YouTubeDownloadStatus.COMPLETED -> {
            Icon(
              imageVector = AppIcons.CheckCircle,
              contentDescription = "Downloaded to local library",
              tint = palette.teal,
              modifier = Modifier.size(19.dp)
            )
          }
          YouTubeDownloadStatus.FAILED -> {
            Icon(
              imageVector = AppIcons.ErrorOutline,
              contentDescription = "Download failed, tap to retry",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(19.dp)
            )
          }
          null -> {
            Icon(
              imageVector = AppIcons.Download,
              contentDescription = "Download audio to library",
              tint = palette.text,
              modifier = Modifier.size(19.dp)
            )
          }
        }
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier
            .size(44.dp)
            .testTag("youtube_more_${item.videoId}")
        ) {
          Icon(
            imageVector = AppIcons.MoreHoriz,
            contentDescription = "Track actions",
            tint = palette.muted,
            modifier = Modifier.size(19.dp)
          )
        }
        val ytMenuColors = blurredMenuItemColors()
        BlurredDropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false }
        ) {
          DropdownMenuItem(
            text = { Text("Stream Now") },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
            colors = ytMenuColors,
            onClick = {
              menuExpanded = false
              onPlay()
            }
          )
          BlurredMenuDivider()
          DropdownMenuItem(
            text = { Text("Play Next") },
            leadingIcon = { Icon(AppIcons.SkipNext, contentDescription = null) },
            colors = ytMenuColors,
            onClick = {
              menuExpanded = false
              onPlayNext()
            }
          )
          BlurredMenuDivider()
          DropdownMenuItem(
            text = { Text("Add to Queue") },
            leadingIcon = { Icon(AppIcons.PlaylistAdd, contentDescription = null) },
            colors = ytMenuColors,
            onClick = {
              menuExpanded = false
              onAddToQueue()
            }
          )
          BlurredMenuDivider()
          DropdownMenuItem(
            text = { Text("Start YouTube Radio") },
            leadingIcon = { Icon(AppIcons.Podcasts, contentDescription = null) },
            colors = ytMenuColors,
            onClick = {
              menuExpanded = false
              onStartRadio()
            }
          )
          BlurredMenuDivider()
          DropdownMenuItem(
            text = { Text("Download (${audioQuality.shortLabel})") },
            leadingIcon = { Icon(AppIcons.Download, contentDescription = null) },
            colors = ytMenuColors,
            onClick = {
              menuExpanded = false
              onDownload()
            }
          )
        }
      }
    }
  }
}

@Composable
internal fun YouTubePlaylistDetailHeader(
  detail: YouTubePlaylistDetail,
  onBack: () -> Unit,
  onPlayAll: () -> Unit,
  onQueueAll: () -> Unit,
  onDownloadAll: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      PillButton(
        onClick = onBack,
        minHeight = 34.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.testTag("youtube_playlist_back_button")
      ) {
        Icon(AppIcons.ChevronLeft, contentDescription = "Back", modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(2.dp))
        Text("Back", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
      }
      CoverArtImage(
        artworkPath = detail.thumbnailUrl,
        contentDescription = detail.title,
        thumbnailSizeDp = 48.dp,
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(10.dp))
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = detail.title,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${detail.tracks.size} tracks${if (detail.subtitle.isNotBlank()) " • ${detail.subtitle}" else ""}",
          fontSize = 11.sp,
          color = palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      PillButton(
        onClick = onPlayAll,
        primary = true,
        minHeight = 34.dp,
        modifier = Modifier.testTag("youtube_playlist_play_all")
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Play All", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
      }
      PillButton(
        onClick = onQueueAll,
        minHeight = 34.dp,
        modifier = Modifier.testTag("youtube_playlist_queue_all")
      ) {
        Icon(AppIcons.QueueMusic, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Queue", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
      }
      PillButton(
        onClick = onDownloadAll,
        minHeight = 34.dp,
        modifier = Modifier.testTag("youtube_playlist_download_all")
      ) {
        Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Download All", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
internal fun YouTubeDownloadTaskRow(
  task: YouTubeDownloadTask,
  onRetry: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 7.dp)
      .testTag("youtube_download_task_${task.videoId}"),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        CoverArtImage(
          artworkPath = task.thumbnailUrl,
          contentDescription = task.title,
          thumbnailSizeDp = 42.dp,
          modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(8.dp))
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = task.title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          val pct = (task.progressFraction * 100f).toInt().coerceIn(0, 100)
          val statusLabel = when (task.status) {
            YouTubeDownloadStatus.QUEUED -> "Queued"
            YouTubeDownloadStatus.DOWNLOADING -> if (pct > 0) "Downloading $pct%" else "Downloading…"
            YouTubeDownloadStatus.COMPLETED -> "Saved • ${task.formatLabel.ifBlank { task.quality.shortLabel }}"
            YouTubeDownloadStatus.FAILED -> task.errorMessage ?: "Download failed"
          }
          Text(
            text = "${task.artist} • $statusLabel",
            fontSize = 11.sp,
            color = if (task.status == YouTubeDownloadStatus.FAILED) MaterialTheme.colorScheme.error else palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        if (task.status == YouTubeDownloadStatus.FAILED) {
          IconButton(
            onClick = onRetry,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(36.dp)
              .testTag("youtube_retry_download_${task.videoId}")
          ) {
            Icon(
              imageVector = AppIcons.Refresh,
              contentDescription = "Retry download",
              tint = palette.accent,
              modifier = Modifier.size(18.dp)
            )
          }
        } else if (task.status == YouTubeDownloadStatus.COMPLETED) {
          Icon(
            imageVector = AppIcons.CheckCircle,
            contentDescription = "Download completed",
            tint = palette.teal,
            modifier = Modifier.size(18.dp)
          )
        }
      }
      if (task.status == YouTubeDownloadStatus.DOWNLOADING || task.status == YouTubeDownloadStatus.QUEUED) {
        LinearProgressIndicator(
          progress = {
            if (task.status == YouTubeDownloadStatus.DOWNLOADING && task.progressFraction > 0f) {
              task.progressFraction.coerceIn(0.05f, 1f)
            } else {
              0.2f
            }
          },
          color = palette.accent,
          trackColor = palette.border,
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
        )
      }
  }
}

@Composable
internal fun YouTubeErrorRetryCard(
  message: String,
  onRetry: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val errorColor = MaterialTheme.colorScheme.error
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Icon(
      imageVector = AppIcons.ErrorOutline,
      contentDescription = null,
      tint = errorColor,
      modifier = Modifier.size(20.dp)
    )
    Text(
      text = message,
      fontSize = 12.sp,
      color = palette.text,
      modifier = Modifier.weight(1f)
    )
    PillButton(
      onClick = onRetry,
      minHeight = 32.dp,
      modifier = Modifier.testTag("youtube_retry_button")
    ) {
      Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
  }
}

private fun formatYouTubeDuration(ms: Long): String {
  if (ms <= 0L) return ""
  val totalSec = ms / 1000L
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%d:%02d", min, sec)
}
