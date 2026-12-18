package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.Track
import com.example.ui.components.CoverArtImage
import com.example.ui.components.formatMillis
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.FavoritePink
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun NowPlayingShuffleTabContent(
  allTracks: List<Track>,
  upNextTracks: List<Track>,
  historyTracks: List<Track> = emptyList(),
  shuffleEnabled: Boolean,
  favoriteCount: Int,
  compact: Boolean,
  onToggleShuffle: () -> Unit,
  onShuffleAll: () -> Unit,
  onShuffleFavorites: () -> Unit,
  onReshuffleUpNext: () -> Unit,
  onAddRandomToQueue: () -> Unit,
  onSaveQueueAsPlaylist: () -> Unit,
  onClearUpNext: () -> Unit,
  onSkipToTrack: (Track) -> Unit,
  onPlayTrackNext: (Track) -> Unit,
  onReorderQueue: (List<Track>) -> Unit,
  onRemoveFromQueue: (Track) -> Unit,
  onPickAudioFiles: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val strings = LocalAppStrings.current
  val cardRadius = (settings.cornerRadiusDp * 0.78f).coerceAtLeast(10f).dp

  if (allTracks.isEmpty()) {
    ShuffleDarkEmptyState(
      icon = AppIcons.Shuffle,
      title = "No Songs to Shuffle",
      subtitle = "Import local audio files to build smart shuffle mixes and inspect your live queue.",
      actionLabel = "Add Audio Files",
      onAction = onPickAudioFiles,
      modifier = modifier.fillMaxSize()
    )
    return
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(vertical = if (compact) 2.dp else 4.dp),
    verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp)
  ) {
    // Top Header: Title + Up Next Count + Shuffle All CTA
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = AppIcons.QueueMusic,
          contentDescription = null,
          tint = palette.accent,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = if (shuffleEnabled) "Shuffled Queue" else "Up Next Queue",
          fontSize = if (compact) 14.sp else 16.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
        ) {
          Text(
            text = "${upNextTracks.size} up next",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }

      Surface(
        shape = CircleShape,
        color = palette.accent,
        modifier = Modifier
          .clip(CircleShape)
          .interactiveTap(onClick = onShuffleAll)
          .testTag("shuffle_all_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = AppIcons.Shuffle,
            contentDescription = null,
            tint = palette.onAccent,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = "Shuffle All",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onAccent
          )
        }
      }
    }

    // Shuffle Action Chips Strip (Mode, Reshuffle, Favorites, +5 Random, Save Mix, Clear)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(7.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      DarkGlassActionChip(
        icon = AppIcons.Shuffle,
        label = if (shuffleEnabled) "Shuffle: ON" else "Shuffle: OFF",
        active = shuffleEnabled,
        onClick = onToggleShuffle,
        modifier = Modifier.testTag("shuffle_tab_mode_chip")
      )
      DarkGlassActionChip(
        icon = Icons.Rounded.Refresh,
        label = "Reshuffle Up Next",
        active = false,
        onClick = onReshuffleUpNext,
        modifier = Modifier.testTag("reshuffle_up_next_button")
      )
      DarkGlassActionChip(
        icon = Icons.Filled.Favorite,
        iconTint = FavoritePink,
        label = "Favorites ($favoriteCount)",
        active = false,
        onClick = onShuffleFavorites,
        modifier = Modifier.testTag("shuffle_favorites_button")
      )
      DarkGlassActionChip(
        icon = Icons.Rounded.Add,
        label = "5 Random",
        active = false,
        onClick = onAddRandomToQueue,
        modifier = Modifier.testTag("add_random_to_queue_button")
      )
      DarkGlassActionChip(
        icon = AppIcons.PlaylistAdd,
        label = "Save Mix",
        active = false,
        onClick = onSaveQueueAsPlaylist,
        modifier = Modifier.testTag("save_queue_playlist_button")
      )
      if (upNextTracks.isNotEmpty()) {
        DarkGlassActionChip(
          icon = AppIcons.ClearAll,
          label = "Clear",
          active = false,
          onClick = onClearUpNext,
          modifier = Modifier.testTag("clear_queue_button")
        )
      }
    }

    if (settings.showQueueHistory && historyTracks.isNotEmpty()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("queue_history_section"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Text(
          text = "${strings.queueHistoryLabel} (${historyTracks.size})",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White.copy(alpha = 0.72f)
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          historyTracks.take(12).forEach { histTrack ->
            Surface(
              shape = CircleShape,
              color = Color.White.copy(alpha = 0.10f),
              border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
              modifier = Modifier
                .clip(CircleShape)
                .interactiveTap(onClick = { onSkipToTrack(histTrack) })
                .testTag("queue_history_item_${histTrack.id}")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                CoverArtImage(
                  artworkPath = histTrack.artworkPath,
                  contentDescription = histTrack.title,
                  thumbnailSizeDp = 24.dp,
                  modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                )
                Text(
                  text = histTrack.title,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White.copy(alpha = 0.90f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.width(120.dp)
                )
              }
            }
          }
        }
        Text(
          text = strings.upNextLabel,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White.copy(alpha = 0.72f),
          modifier = Modifier.padding(top = 2.dp)
        )
      }
    }

    if (upNextTracks.isEmpty()) {
      ShuffleDarkEmptyState(
        icon = AppIcons.Shuffle,
        title = "Up Next Queue is Empty",
        subtitle = "Tap Shuffle All, Favorites, or +5 Random above to build a live shuffled queue.",
        actionLabel = "Shuffle All Songs",
        onAction = onShuffleAll,
        modifier = Modifier.weight(1f)
      )
    } else {
      val listState = rememberLazyListState()
      val haptic = LocalHapticFeedback.current
      val density = LocalDensity.current

      var workingItems by remember { mutableStateOf(buildQueueDragItems(upNextTracks)) }
      var draggedKey by remember { mutableStateOf<String?>(null) }
      var dragOffsetY by remember { mutableFloatStateOf(0f) }
      var initialOrderIds by remember { mutableStateOf<List<String>>(emptyList()) }

      LaunchedEffect(upNextTracks) {
        if (draggedKey == null) {
          workingItems = buildQueueDragItems(upNextTracks)
        }
      }

      fun trySwapDraggedItem() {
        val key = draggedKey ?: return
        val currentIdx = workingItems.indexOfFirst { it.instanceKey == key }
        if (currentIdx == -1) return

        val visible = listState.layoutInfo.visibleItemsInfo
        val draggedInfo = visible.firstOrNull { it.key == key } ?: return
        val draggedCenterY = draggedInfo.offset + draggedInfo.size / 2f + dragOffsetY

        if (currentIdx < workingItems.lastIndex) {
          val nextKey = workingItems[currentIdx + 1].instanceKey
          val nextInfo = visible.firstOrNull { it.key == nextKey }
          if (nextInfo != null) {
            val nextCenterY = nextInfo.offset + nextInfo.size / 2f
            if (draggedCenterY > nextCenterY) {
              val delta = nextInfo.offset - draggedInfo.offset
              val mutable = workingItems.toMutableList()
              mutable.add(currentIdx + 1, mutable.removeAt(currentIdx))
              workingItems = mutable
              dragOffsetY -= delta
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (currentIdx == listState.firstVisibleItemIndex || currentIdx + 1 == listState.firstVisibleItemIndex) {
                listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              }
              return
            }
          }
        }

        if (currentIdx > 0) {
          val prevKey = workingItems[currentIdx - 1].instanceKey
          val prevInfo = visible.firstOrNull { it.key == prevKey }
          if (prevInfo != null) {
            val prevCenterY = prevInfo.offset + prevInfo.size / 2f
            if (draggedCenterY < prevCenterY) {
              val delta = draggedInfo.offset - prevInfo.offset
              val mutable = workingItems.toMutableList()
              mutable.add(currentIdx - 1, mutable.removeAt(currentIdx))
              workingItems = mutable
              dragOffsetY += delta
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (currentIdx == listState.firstVisibleItemIndex || currentIdx - 1 == listState.firstVisibleItemIndex) {
                listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              }
              return
            }
          }
        }
      }

      val edgeThresholdPx = with(density) { 44.dp.toPx() }
      val maxScrollStepPx = with(density) { 12.dp.toPx() }
      LaunchedEffect(draggedKey) {
        if (draggedKey == null) return@LaunchedEffect
        while (isActive && draggedKey != null) {
          val key = draggedKey ?: break
          val layoutInfo = listState.layoutInfo
          val draggedInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
          if (draggedInfo != null) {
            val itemTop = draggedInfo.offset + dragOffsetY
            val itemBottom = itemTop + draggedInfo.size
            val viewportTop = layoutInfo.viewportStartOffset.toFloat()
            val viewportBottom = layoutInfo.viewportEndOffset.toFloat()
            val scrollDelta = when {
              itemTop < viewportTop + edgeThresholdPx && listState.canScrollBackward -> {
                val ratio = ((viewportTop + edgeThresholdPx - itemTop) / edgeThresholdPx).coerceIn(0.15f, 1f)
                -maxScrollStepPx * ratio
              }
              itemBottom > viewportBottom - edgeThresholdPx && listState.canScrollForward -> {
                val ratio = ((itemBottom - (viewportBottom - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0.15f, 1f)
                maxScrollStepPx * ratio
              }
              else -> 0f
            }
            if (scrollDelta != 0f) {
              val consumed = listState.scrollBy(scrollDelta)
              if (consumed != 0f) {
                dragOffsetY += consumed
                trySwapDraggedItem()
              }
            }
          }
          delay(16L)
        }
      }

      fun finishDrag() {
        val activeKey = draggedKey ?: return
        draggedKey = null
        dragOffsetY = 0f
        val newOrderIds = workingItems.map { it.track.id }
        if (activeKey.isNotEmpty() && newOrderIds != initialOrderIds) {
          onReorderQueue(workingItems.map { it.track })
        }
        initialOrderIds = emptyList()
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(bottom = 48.dp)
      ) {
        itemsIndexed(
          items = workingItems,
          key = { _, item -> item.instanceKey },
          contentType = { _, _ -> "shuffle_row" }
        ) { idx, item ->
          val isDragging = item.instanceKey == draggedKey
          val dragScale by animateFloatAsState(
            targetValue = if (isDragging) 1.02f else 1f,
            label = "shuffleDragScale"
          )
          ShuffleQueueRow(
            position = idx + 1,
            instanceKey = item.instanceKey,
            track = item.track,
            cardRadius = cardRadius,
            isDragging = isDragging,
            dragOffsetY = if (isDragging) dragOffsetY else 0f,
            dragScale = dragScale,
            onDragStart = { key ->
              if (draggedKey == null) {
                draggedKey = key
                dragOffsetY = 0f
                initialOrderIds = workingItems.map { it.track.id }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              }
            },
            onDragDelta = { dy ->
              if (draggedKey == item.instanceKey) {
                dragOffsetY += dy
                trySwapDraggedItem()
              }
            },
            onDragEnd = { finishDrag() },
            onPlay = { if (draggedKey == null) onSkipToTrack(item.track) },
            onPlayNext = { if (draggedKey == null) onPlayTrackNext(item.track) },
            onRemove = { if (draggedKey == null) onRemoveFromQueue(item.track) },
            modifier = if (isDragging) Modifier else Modifier.animateItem()
          )
        }
      }
    }
  }
}

@Composable
private fun DarkGlassActionChip(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  iconTint: Color? = null
) {
  val palette = LocalPlayerPalette.current
  Surface(
    shape = CircleShape,
    color = if (active) palette.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.11f),
    border = BorderStroke(
      width = 1.dp,
      color = if (active) palette.accent else Color.White.copy(alpha = 0.22f)
    ),
    shadowElevation = 0.dp,
    modifier = modifier
      .clip(CircleShape)
      .tvFocusHighlight(shape = CircleShape)
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint ?: if (active) palette.accent else Color.White.copy(alpha = 0.88f),
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1
      )
    }
  }
}

private data class QueueDragItem(
  val instanceKey: String,
  val track: Track
)

private fun buildQueueDragItems(tracks: List<Track>): List<QueueDragItem> {
  val seenCounts = HashMap<String, Int>(tracks.size)
  return tracks.map { track ->
    val count = seenCounts.getOrDefault(track.id, 0)
    seenCounts[track.id] = count + 1
    QueueDragItem(
      instanceKey = "shuf_${track.id}#$count",
      track = track
    )
  }
}

@Composable
private fun ShuffleQueueRow(
  position: Int,
  instanceKey: String,
  track: Track,
  cardRadius: androidx.compose.ui.unit.Dp,
  isDragging: Boolean,
  dragOffsetY: Float,
  dragScale: Float,
  onDragStart: (String) -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragEnd: () -> Unit,
  onPlay: () -> Unit,
  onPlayNext: () -> Unit,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val rowRadius = (cardRadius * 0.85f).coerceAtLeast(8.dp)
  val currentOnDragStart by rememberUpdatedState(onDragStart)
  val currentOnDragDelta by rememberUpdatedState(onDragDelta)
  val currentOnDragEnd by rememberUpdatedState(onDragEnd)

  Surface(
    shape = RoundedCornerShape(rowRadius),
    color = if (isDragging) Color.White.copy(alpha = 0.16f) else Color.Transparent,
    border = if (isDragging) BorderStroke(1.2.dp, palette.accent) else null,
    shadowElevation = if (isDragging) 8.dp else 0.dp,
    modifier = modifier
      .fillMaxWidth()
      .zIndex(if (isDragging) 10f else 0f)
      .graphicsLayer {
        translationY = dragOffsetY
        scaleX = dragScale
        scaleY = dragScale
      }
      .clip(RoundedCornerShape(rowRadius))
      .interactiveTap(onClick = onPlay)
      .testTag("shuffle_queue_row_${track.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Box(
        modifier = Modifier
          .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
          .pointerInput(instanceKey) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              down.consume()
              currentOnDragStart(instanceKey)
              try {
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  if (!change.pressed) {
                    break
                  }
                  val dy = change.positionChange().y
                  change.consume()
                  if (dy != 0f) {
                    currentOnDragDelta(dy)
                  }
                }
              } finally {
                currentOnDragEnd()
              }
            }
          }
          .testTag("shuffle_drag_handle_${track.id}"),
        contentAlignment = Alignment.Center
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (isDragging) palette.accent.copy(alpha = 0.44f) else palette.accent.copy(alpha = 0.22f),
          border = BorderStroke(
            width = 1.dp,
            color = if (isDragging) palette.accent else Color.White.copy(alpha = 0.18f)
          )
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Icon(
              imageVector = AppIcons.DragIndicator,
              contentDescription = "Drag to reorder track $position",
              tint = if (isDragging) Color.White else Color.White.copy(alpha = 0.68f),
              modifier = Modifier.size(12.dp)
            )
            Text(
              text = "$position",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              style = TextStyle(fontFeatureSettings = "tnum")
            )
          }
        }
      }

      CoverArtImage(
        artworkPath = track.artworkPath,
        contentDescription = track.title,
        showTextInEmblem = false,
        thumbnailSizeDp = 38.dp,
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape((rowRadius * 0.65f).coerceAtLeast(6.dp)))
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = track.title,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${track.artist} • ${formatMillis(track.durationMs)}",
          fontSize = 11.sp,
          color = Color.White.copy(alpha = 0.68f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        if (position > 1) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 16.dp),
                onClick = onPlayNext
              )
              .testTag("shuffle_pin_next_${track.id}"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.VerticalAlignTop,
              contentDescription = "Play next",
              tint = palette.accent,
              modifier = Modifier.size(16.dp)
            )
          }
        }

        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = ripple(bounded = false, radius = 16.dp),
              onClick = onRemove
            )
            .testTag("shuffle_remove_${track.id}"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Remove from queue",
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(15.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun ShuffleDarkEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String,
  onAction: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(20.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = palette.accent.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = Modifier.size(48.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
          )
        }
      }
      Text(
        text = title,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        textAlign = TextAlign.Center
      )
      Text(
        text = subtitle,
        fontSize = 12.sp,
        color = Color.White.copy(alpha = 0.72f),
        textAlign = TextAlign.Center,
        lineHeight = 16.sp
      )
      Spacer(Modifier.height(2.dp))
      Surface(
        shape = CircleShape,
        color = palette.accent,
        modifier = Modifier
          .clip(CircleShape)
          .interactiveTap(onClick = onAction)
          .testTag("shuffle_empty_action_button")
      ) {
        Text(
          text = actionLabel,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = palette.onAccent,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
      }
    }
  }
}
