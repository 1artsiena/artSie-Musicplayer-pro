package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.NowPlayingLayout
import com.example.ui.components.CoverArtImage
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.screens.computePortraitCoverBezier
import com.example.ui.screens.interpolatePointAlongArc
import com.example.ui.screens.sampleCurvedScrubArcPoints
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.PlusJakartaFontFamily

@Composable
internal fun NowPlayingLayoutPickerModal(
  currentLayout: NowPlayingLayout,
  artworkPath: String?,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String,
  onDismiss: () -> Unit,
  onApply: (NowPlayingLayout) -> Unit
) {
  var draftLayout by remember(currentLayout) { mutableStateOf(currentLayout) }
  val layouts = NowPlayingLayout.entries
  val listState = rememberLazyListState(
    initialFirstVisibleItemIndex = layouts.indexOf(currentLayout).coerceAtLeast(0)
  )

  LaunchedEffect(draftLayout) {
    val idx = layouts.indexOf(draftLayout).coerceAtLeast(0)
    runCatching { listState.animateScrollToItem(idx) }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false
    )
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.54f))
        .clickable(
          interactionSource = null,
          indication = null,
          onClick = onDismiss
        )
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 16.dp),
      contentAlignment = Alignment.BottomCenter
    ) {
      val compactHeight = maxHeight < 520.dp
      val cardWidth = if (compactHeight) 118.dp else 148.dp
      val cardHeight = if (compactHeight) 210.dp else 296.dp

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF1A1A1F),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
          .heightIn(max = maxHeight - 16.dp)
          .clickable(interactionSource = null, indication = null, onClick = {})
          .testTag("now_playing_layout_picker_modal")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 18.dp, bottom = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text(
            text = "Now Playing layout",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 18.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
          )

          Spacer(modifier = Modifier.height(16.dp))

          LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            itemsIndexed(layouts, key = { _, item -> item.name }) { _, option ->
              val selected = option == draftLayout
              LayoutPreviewCard(
                layout = option,
                selected = selected,
                artworkPath = artworkPath,
                ambientPalette = ambientPalette,
                audioSpecLine = audioSpecLine,
                audioOutputLabel = audioOutputLabel,
                width = cardWidth,
                height = cardHeight,
                onClick = { draftLayout = option },
                modifier = Modifier.testTag("layout_picker_card_${option.name.lowercase()}")
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // 3-Way Segmented Pill: Default | Vinyl | Poster
          Surface(
            shape = CircleShape,
            color = Color(0xFF28282D),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              layouts.forEach { option ->
                val selected = option == draftLayout
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (selected) Color(0xFF626268) else Color.Transparent)
                    .interactiveTap(focusShape = CircleShape, onClick = { draftLayout = option })
                    .padding(vertical = 8.dp)
                    .testTag("layout_picker_pill_${option.name.lowercase()}"),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = option.label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          // Cancel + Apply Action Row
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("layout_picker_cancel"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Cancel",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.90f)
              )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
              shape = CircleShape,
              color = Color.White,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .interactiveTap(focusShape = CircleShape, onClick = { onApply(draftLayout) })
                .testTag("layout_picker_apply")
            ) {
              Text(
                text = "Apply",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LayoutPreviewCard(
  layout: NowPlayingLayout,
  selected: Boolean,
  artworkPath: String?,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String,
  width: Dp,
  height: Dp,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape(16.dp)
  val border = if (selected) {
    BorderStroke(2.dp, Color.White)
  } else {
    BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
  }
  val bgBrush = Brush.verticalGradient(
    colors = listOf(
      lerp(ambientPalette.deepBase, Color.Black, 0.28f),
      lerp(ambientPalette.deepBase, ambientPalette.primary, 0.24f),
      lerp(ambientPalette.deepBase, Color.Black, 0.56f)
    )
  )

  Surface(
    shape = shape,
    color = ambientPalette.deepBase,
    border = border,
    modifier = modifier
      .size(width = width, height = height)
      .clip(shape)
      .clickable(onClick = onClick)
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(bgBrush)
    ) {
      when (layout) {
        NowPlayingLayout.DEFAULT -> DefaultPreviewContent(
          artworkPath = artworkPath,
          ambientPalette = ambientPalette,
          audioSpecLine = audioSpecLine,
          audioOutputLabel = audioOutputLabel
        )
        NowPlayingLayout.VINYL_TURNTABLE -> VinylPreviewContent(
          artworkPath = artworkPath,
          ambientPalette = ambientPalette
        )
        NowPlayingLayout.CURVED_COVER -> PosterPreviewContent(
          artworkPath = artworkPath,
          ambientPalette = ambientPalette
        )
      }
    }
  }
}

@Composable
private fun DefaultPreviewContent(
  artworkPath: String?,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String
) {
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary

  Box(modifier = Modifier.fillMaxSize()) {
    // Top faded album cover
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.49f)
        .align(Alignment.TopCenter)
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
          drawContent()
          drawRect(
            brush = Brush.verticalGradient(
              colorStops = arrayOf(
                0.0f to Color.Black,
                0.55f to Color.Black,
                1.0f to Color.Transparent
              )
            ),
            blendMode = BlendMode.DstIn
          )
        }
    ) {
      CoverArtImage(
        artworkPath = artworkPath,
        contentDescription = "",
        modifier = Modifier.fillMaxSize()
      )
      Text(
        text = "Playing from Queue",
        fontSize = 5.5.sp,
        color = primaryTint.copy(alpha = 0.84f),
        maxLines = 1,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 6.dp)
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 9.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.Bottom,
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      if (audioSpecLine.isNotBlank()) {
        Text(
          text = audioSpecLine,
          fontSize = 5.sp,
          color = secondaryTint,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(primaryTint.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.MoreHoriz,
            contentDescription = null,
            tint = primaryTint,
            modifier = Modifier.size(9.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Miniature linear scrubber + remaining time
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.5.dp)
          .clip(CircleShape)
          .background(primaryTint.copy(alpha = 0.22f))
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.32f)
            .fillMaxHeight()
            .background(primaryTint.copy(alpha = 0.85f))
        )
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.End
      ) {
        Text(
          text = "-2:19",
          fontSize = 5.5.sp,
          color = secondaryTint
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Mini transport icons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = AppIcons.FastRewind,
          contentDescription = null,
          tint = secondaryTint.copy(alpha = 0.72f),
          modifier = Modifier.size(16.dp)
        )
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
          tint = primaryTint,
          modifier = Modifier.size(20.dp)
        )
        Icon(
          imageVector = AppIcons.FastForward,
          contentDescription = null,
          tint = primaryTint,
          modifier = Modifier.size(16.dp)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      MiniVolumePreviewRow(primaryTint = primaryTint, secondaryTint = secondaryTint)

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(AppIcons.Lyrics, contentDescription = null, tint = secondaryTint, modifier = Modifier.size(9.dp))
        Icon(AppIcons.Headphones, contentDescription = null, tint = primaryTint, modifier = Modifier.size(10.dp))
        Icon(AppIcons.QueueMusic, contentDescription = null, tint = secondaryTint, modifier = Modifier.size(9.dp))
      }

      Spacer(modifier = Modifier.height(3.dp))

      Text(
        text = audioOutputLabel,
        fontSize = 5.sp,
        color = secondaryTint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun VinylPreviewContent(
  artworkPath: String?,
  ambientPalette: ArtworkAmbientPalette
) {
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary

  Box(modifier = Modifier.fillMaxSize()) {
    // Mini Vinyl Disc + Tonearm on Top Half
    Canvas(modifier = Modifier.fillMaxSize()) {
      val discRadius = size.width * 0.74f
      val discCenter = Offset(size.width * 0.08f, size.height * 0.25f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(Color(0xFF1F1F23), Color(0xFF0A0A0D), Color(0xFF18181C)),
          center = discCenter,
          radius = discRadius
        ),
        radius = discRadius,
        center = discCenter
      )
      for (frac in listOf(0.58f, 0.68f, 0.78f, 0.88f, 0.96f)) {
        drawCircle(
          color = Color.White.copy(alpha = 0.06f),
          radius = discRadius * frac,
          center = discCenter,
          style = Stroke(width = 0.7.dp.toPx())
        )
      }
      // Mini Tonearm Pivot & Arm
      val pivot = Offset(size.width * 0.87f, size.height * 0.08f)
      val head = Offset(size.width * 0.65f, size.height * 0.41f)
      drawCircle(color = Color(0xFF232329), radius = 10.dp.toPx(), center = pivot)
      drawCircle(color = Color(0xFFD4D6DE), radius = 5.dp.toPx(), center = pivot)
      drawLine(
        color = Color(0xFFE0E2E9),
        start = pivot,
        end = head,
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round
      )
      drawCircle(color = Color(0xFF1B1B20), radius = 2.5.dp.toPx(), center = head)
    }

    // Center album art circle clipped cleanly
    Box(
      modifier = Modifier
        .size(72.dp)
        .offset(x = (-18).dp, y = 48.dp)
        .clip(CircleShape)
        .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape)
    ) {
      CoverArtImage(
        artworkPath = artworkPath,
        contentDescription = "",
        modifier = Modifier.fillMaxSize()
      )
    }

    // Right vertical mini circle stack
    Column(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(end = 7.dp, bottom = 30.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      val miniBtns = listOf(
        AppIcons.MoreHoriz,
        Icons.Outlined.FavoriteBorder,
        AppIcons.FastRewind,
        Icons.Rounded.PlayArrow,
        AppIcons.FastForward
      )
      miniBtns.forEach { icon ->
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(primaryTint.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primaryTint,
            modifier = Modifier.size(9.dp)
          )
        }
      }
    }

    // Bottom-left Vinyl label + Follow the rhythm + Mini volume bar
    Column(
      modifier = Modifier
        .align(Alignment.BottomStart)
        .fillMaxWidth()
        .padding(horizontal = 9.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = "Vinyl",
        fontFamily = PlusJakartaFontFamily,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = primaryTint
      )
      Text(
        text = "Follow the rhythm",
        fontSize = 6.5.sp,
        color = secondaryTint
      )
      Spacer(modifier = Modifier.height(4.dp))
      MiniVolumePreviewRow(primaryTint = primaryTint, secondaryTint = secondaryTint)
    }
  }
}

@Composable
private fun PosterPreviewContent(
  artworkPath: String?,
  ambientPalette: ArtworkAmbientPalette
) {
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val cardH = maxHeight
    val curveShape = remember {
      GenericShape { size, _ ->
        val spec = computePortraitCoverBezier(size.width, size.height, isCompactHeight = false)
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(spec.p2.x, spec.p2.y)
        quadraticTo(spec.p1.x, spec.p1.y, spec.p0.x, spec.p0.y)
        close()
      }
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .clip(curveShape)
    ) {
      CoverArtImage(
        artworkPath = artworkPath,
        contentDescription = "",
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.50f)
      )
    }

    // Mini curved scrub arc + 1:25 label
    Canvas(modifier = Modifier.fillMaxSize()) {
      val spec = computePortraitCoverBezier(size.width, size.height, isCompactHeight = false)
      val arcPts = sampleCurvedScrubArcPoints(
        spec = spec,
        outwardNormalSign = 1f,
        offsetPx = 2.5.dp.toPx(),
        tStart = 0.04f,
        tEnd = 0.96f,
        segments = 32
      )
      if (arcPts.size >= 2) {
        val fullPath = Path().apply {
          moveTo(arcPts.first().x, arcPts.first().y)
          for (i in 1 until arcPts.size) lineTo(arcPts[i].x, arcPts[i].y)
        }
        drawPath(
          path = fullPath,
          color = secondaryTint.copy(alpha = 0.35f),
          style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
        val activeEnd = interpolatePointAlongArc(arcPts, 0.34f)
        val activeIdx = (0.34f * (arcPts.size - 1)).toInt().coerceIn(0, arcPts.size - 2)
        val activePath = Path().apply {
          moveTo(arcPts.first().x, arcPts.first().y)
          for (i in 1..activeIdx) lineTo(arcPts[i].x, arcPts[i].y)
          lineTo(activeEnd.x, activeEnd.y)
        }
        drawPath(
          path = activePath,
          color = primaryTint,
          style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 9.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.Bottom
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(top = cardH * 0.49f),
        contentAlignment = Alignment.TopStart
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "1:25",
            fontSize = 5.5.sp,
            color = secondaryTint
          )
          Text(
            text = "Follow the rhythm",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = primaryTint,
            lineHeight = 13.sp
          )
        }
      }

      Text(
        text = "Poster",
        fontFamily = PlusJakartaFontFamily,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = primaryTint
      )
      Spacer(modifier = Modifier.height(6.dp))
      MiniVolumePreviewRow(primaryTint = primaryTint, secondaryTint = secondaryTint)
    }
  }
}

@Composable
private fun MiniVolumePreviewRow(
  primaryTint: Color,
  secondaryTint: Color
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Icon(
      imageVector = AppIcons.VolumeDown,
      contentDescription = null,
      tint = secondaryTint,
      modifier = Modifier.size(8.dp)
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .height(2.dp)
        .clip(CircleShape)
        .background(secondaryTint.copy(alpha = 0.25f))
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(0.55f)
          .fillMaxHeight()
          .background(primaryTint)
      )
    }
  }
}
