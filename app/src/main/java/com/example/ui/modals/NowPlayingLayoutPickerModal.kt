package com.example.ui.modals

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CoverAnimStyle
import com.example.model.NowPlayingLayout
import com.example.model.VinylAppearance
import com.example.ui.components.CoverArtImage
import com.example.ui.components.DEFAULT_VINYL_GLITTER_SPECKS
import com.example.ui.components.VinylAppearancePickerModal
import com.example.ui.components.VinylAppearanceThumbnail
import com.example.ui.components.drawVinylDiscFinish
import com.example.ui.components.interactiveTap
import com.example.ui.icons.AppIcons
import com.example.ui.screens.computePortraitCoverBezier
import com.example.ui.screens.interpolatePointAlongArc
import com.example.ui.screens.sampleCurvedScrubArcPoints
import com.example.ui.theme.ArtworkAmbientPalette
import com.example.ui.theme.PlusJakartaFontFamily
import kotlin.math.roundToInt

@Composable
internal fun NowPlayingLayoutPickerModal(
  currentLayout: NowPlayingLayout,
  currentVinylAppearance: VinylAppearance = VinylAppearance.CLASSIC_WAX,
  currentSpinCoverArt: Boolean = true,
  coverAnim: CoverAnimStyle = CoverAnimStyle.SPIN,
  coverAnimSpeed: Float = 1.0f,
  artworkPath: String?,
  trackTitle: String = "",
  trackArtist: String = "",
  trackAlbum: String = "",
  activeLyricLine: String = "",
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String,
  onDismiss: () -> Unit,
  onApply: (NowPlayingLayout, VinylAppearance, Boolean) -> Unit
) {
  var draftLayout by remember(currentLayout) { mutableStateOf(currentLayout) }
  var draftAppearance by remember(currentVinylAppearance) { mutableStateOf(currentVinylAppearance) }
  var draftSpinCoverArt by remember(currentSpinCoverArt) { mutableStateOf(currentSpinCoverArt) }
  var showAppearanceModal by remember { mutableStateOf(false) }

  val layouts = NowPlayingLayout.entries
  val appearances = VinylAppearance.entries

  val displayTitle = trackTitle.takeIf { it.isNotBlank() } ?: "Follow the rhythm"
  val displayArtist = trackArtist.takeIf { it.isNotBlank() } ?: "artSie Music pro"
  val displayPlayingFrom = trackAlbum.takeIf { it.isNotBlank() }?.let { "Playing from $it" }
    ?: "Playing from Songs"
  val displayLyric = activeLyricLine.takeIf { it.isNotBlank() } ?: "Follow the rhythm"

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
        .background(Color.Black.copy(alpha = 0.56f))
        .clickable(
          interactionSource = null,
          indication = null,
          onClick = onDismiss
        )
        .statusBarsPadding()
        .navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(horizontal = 12.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      val availW = maxWidth
      val availH = maxHeight
      val isLandscapeLayout = availW > availH && availW >= 520.dp
      val modalMaxW = if (isLandscapeLayout) minOf(availW, 780.dp) else minOf(availW, 540.dp)

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF16171C),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
          .widthIn(max = modalMaxW)
          .fillMaxWidth()
          .heightIn(max = (availH - 8.dp).coerceAtLeast(220.dp))
          .clickable(interactionSource = null, indication = null, onClick = {})
          .testTag("now_playing_layout_picker_modal")
      ) {
        if (isLandscapeLayout) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "Now Playing layout",
              fontFamily = PlusJakartaFontFamily,
              fontSize = 17.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            val bodyMaxH = (availH - 72.dp).coerceAtLeast(160.dp)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = bodyMaxH),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              // Left pane: all 3 preview cards scaled side-by-side so none are clipped
              BoxWithConstraints(
                modifier = Modifier
                  .weight(1.22f)
                  .fillMaxWidth(),
                contentAlignment = Alignment.Center
              ) {
                val gapDp = 8.dp
                val cardMaxW = ((maxWidth - gapDp * 2) / 3f).coerceAtLeast(58.dp)
                val cardMaxH = bodyMaxH.coerceAtLeast(140.dp)
                val scale = minOf(cardMaxW.value / 148f, cardMaxH.value / 292f).coerceIn(0.42f, 1.0f)
                val cardW = (148f * scale).dp
                val cardH = (292f * scale).dp

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  layouts.forEach { option ->
                    LayoutPreviewCard(
                      layout = option,
                      selected = option == draftLayout,
                      vinylAppearance = draftAppearance,
                      spinCoverArt = draftSpinCoverArt,
                      artworkPath = artworkPath,
                      trackTitle = displayTitle,
                      trackArtist = displayArtist,
                      playingFromLabel = displayPlayingFrom,
                      lyricPreviewLine = displayLyric,
                      ambientPalette = ambientPalette,
                      audioSpecLine = audioSpecLine,
                      audioOutputLabel = audioOutputLabel,
                      width = cardW,
                      height = cardH,
                      onClick = { draftLayout = option },
                      modifier = Modifier.testTag("layout_picker_card_${option.name.lowercase()}")
                    )
                  }
                }
              }

              // Right pane: Segmented pill + Vinyl options + Cancel/Apply
              Column(
                modifier = Modifier
                  .weight(0.95f)
                  .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                LayoutSegmentedPill(
                  layouts = layouts,
                  draftLayout = draftLayout,
                  onSelect = { draftLayout = it }
                )

                AnimatedVisibility(
                  visible = draftLayout == NowPlayingLayout.VINYL_TURNTABLE,
                  enter = fadeIn() + expandVertically(),
                  exit = fadeOut() + shrinkVertically()
                ) {
                  VinylCustomizationSection(
                    draftAppearance = draftAppearance,
                    appearances = appearances,
                    draftSpinCoverArt = draftSpinCoverArt,
                    artworkPath = artworkPath,
                    horizontalPad = 0.dp,
                    onOpenAppearanceModal = { showAppearanceModal = true },
                    onSelectAppearance = { draftAppearance = it },
                    onToggleSpinCoverArt = { draftSpinCoverArt = it }
                  )
                }

                LayoutPickerActionsRow(
                  horizontalPad = 0.dp,
                  onDismiss = onDismiss,
                  onApply = { onApply(draftLayout, draftAppearance, draftSpinCoverArt) }
                )
              }
            }
          }
        } else {
          val cardGapDp = 10.dp
          val cardRowInnerW = (modalMaxW - 28.dp).coerceAtLeast(220.dp)
          val cardMaxW = ((cardRowInnerW - cardGapDp * 2) / 3f).coerceAtLeast(68.dp)
          val chromeReserve = if (draftLayout == NowPlayingLayout.VINYL_TURNTABLE) 356.dp else 206.dp
          val cardMaxH = (availH - chromeReserve).coerceAtLeast(150.dp)
          val previewScale = minOf(cardMaxW.value / 148f, cardMaxH.value / 292f).coerceIn(0.46f, 1.0f)
          val cardW = (148f * previewScale).dp
          val cardH = (292f * previewScale).dp

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(top = 16.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "Now Playing layout",
              fontFamily = PlusJakartaFontFamily,
              fontSize = 18.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
              horizontalArrangement = Arrangement.spacedBy(cardGapDp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically
            ) {
              layouts.forEach { option ->
                LayoutPreviewCard(
                  layout = option,
                  selected = option == draftLayout,
                  vinylAppearance = draftAppearance,
                  spinCoverArt = draftSpinCoverArt,
                  artworkPath = artworkPath,
                  trackTitle = displayTitle,
                  trackArtist = displayArtist,
                  playingFromLabel = displayPlayingFrom,
                  lyricPreviewLine = displayLyric,
                  ambientPalette = ambientPalette,
                  audioSpecLine = audioSpecLine,
                  audioOutputLabel = audioOutputLabel,
                  width = cardW,
                  height = cardH,
                  onClick = { draftLayout = option },
                  modifier = Modifier.testTag("layout_picker_card_${option.name.lowercase()}")
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3-Way Segmented Pill: Default | Vinyl | Poster
            LayoutSegmentedPill(
              layouts = layouts,
              draftLayout = draftLayout,
              onSelect = { draftLayout = it },
              modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Vinyl Customization Controls (Vinyl appearance selector + quick chips + Spin Cover Art toggle)
            AnimatedVisibility(
              visible = draftLayout == NowPlayingLayout.VINYL_TURNTABLE,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically()
            ) {
              VinylCustomizationSection(
                draftAppearance = draftAppearance,
                appearances = appearances,
                draftSpinCoverArt = draftSpinCoverArt,
                artworkPath = artworkPath,
                horizontalPad = 16.dp,
                onOpenAppearanceModal = { showAppearanceModal = true },
                onSelectAppearance = { draftAppearance = it },
                onToggleSpinCoverArt = { draftSpinCoverArt = it },
                modifier = Modifier.padding(top = 12.dp)
              )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LayoutPickerActionsRow(
              horizontalPad = 18.dp,
              onDismiss = onDismiss,
              onApply = { onApply(draftLayout, draftAppearance, draftSpinCoverArt) }
            )
          }
        }
      }
    }
  }

  if (showAppearanceModal) {
    VinylAppearancePickerModal(
      currentAppearance = draftAppearance,
      spinCoverArt = draftSpinCoverArt,
      artworkPath = artworkPath,
      coverAnim = coverAnim,
      coverAnimSpeed = coverAnimSpeed,
      onDismiss = { showAppearanceModal = false },
      onDone = { chosen ->
        draftAppearance = chosen
        showAppearanceModal = false
      }
    )
  }
}

@Composable
private fun LayoutPreviewCard(
  layout: NowPlayingLayout,
  selected: Boolean,
  vinylAppearance: VinylAppearance,
  spinCoverArt: Boolean,
  artworkPath: String?,
  trackTitle: String,
  trackArtist: String,
  playingFromLabel: String,
  lyricPreviewLine: String,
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

  val previewScaleX = width.value / 148f
  val previewScaleY = height.value / 292f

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
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .requiredSize(width = 148.dp, height = 292.dp)
          .graphicsLayer {
            scaleX = previewScaleX
            scaleY = previewScaleY
          }
          .background(bgBrush)
      ) {
        when (layout) {
          NowPlayingLayout.DEFAULT -> DefaultPreviewContent(
            artworkPath = artworkPath,
            trackTitle = trackTitle,
            trackArtist = trackArtist,
            playingFromLabel = playingFromLabel,
            lyricPreviewLine = lyricPreviewLine,
            ambientPalette = ambientPalette,
            audioSpecLine = audioSpecLine,
            audioOutputLabel = audioOutputLabel
          )
          NowPlayingLayout.VINYL_TURNTABLE -> VinylPreviewContent(
            vinylAppearance = vinylAppearance,
            spinCoverArt = spinCoverArt,
            artworkPath = artworkPath,
            trackTitle = trackTitle,
            trackArtist = trackArtist,
            playingFromLabel = playingFromLabel,
            lyricPreviewLine = lyricPreviewLine,
            ambientPalette = ambientPalette,
            audioSpecLine = audioSpecLine,
            audioOutputLabel = audioOutputLabel
          )
          NowPlayingLayout.CURVED_COVER -> PosterPreviewContent(
            artworkPath = artworkPath,
            trackTitle = trackTitle,
            trackArtist = trackArtist,
            playingFromLabel = playingFromLabel,
            lyricPreviewLine = lyricPreviewLine,
            ambientPalette = ambientPalette,
            audioSpecLine = audioSpecLine,
            audioOutputLabel = audioOutputLabel
          )
        }
      }
    }
  }
}

@Composable
private fun LayoutSegmentedPill(
  layouts: List<NowPlayingLayout>,
  draftLayout: NowPlayingLayout,
  onSelect: (NowPlayingLayout) -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = CircleShape,
    color = Color(0xFF23252C),
    modifier = modifier.fillMaxWidth()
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
            .background(if (selected) Color(0xFF5D6069) else Color.Transparent)
            .interactiveTap(focusShape = CircleShape, onClick = { onSelect(option) })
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
}

@Composable
private fun VinylCustomizationSection(
  draftAppearance: VinylAppearance,
  appearances: List<VinylAppearance>,
  draftSpinCoverArt: Boolean,
  artworkPath: String?,
  horizontalPad: Dp,
  onOpenAppearanceModal: () -> Unit,
  onSelectAppearance: (VinylAppearance) -> Unit,
  onToggleSpinCoverArt: (Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = Color(0xFF23252C),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = horizontalPad)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onOpenAppearanceModal)
        .testTag("vinyl_appearance_choose_row")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        VinylAppearanceThumbnail(
          appearance = draftAppearance,
          artworkPath = artworkPath,
          modifier = Modifier.size(30.dp)
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
          Text(
            text = "Vinyl appearance",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = draftAppearance.label,
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Text(
          text = "Choose",
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF38BDF8),
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = horizontalPad),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      items(appearances, key = { it.name }) { item ->
        val isSelected = item == draftAppearance
        Surface(
          shape = CircleShape,
          color = if (isSelected) Color(0xFF2E3340) else Color(0xFF1F2128),
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f)
          ),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .interactiveTap(focusShape = CircleShape, onClick = { onSelectAppearance(item) })
            .testTag("vinyl_appearance_chip_${item.name.lowercase()}")
        ) {
          Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            VinylAppearanceThumbnail(
              appearance = item,
              artworkPath = artworkPath,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = item.label,
              fontSize = 11.5.sp,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (isSelected) Color.White else Color.White.copy(alpha = 0.85f),
              maxLines = 1
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = horizontalPad)
        .clip(RoundedCornerShape(14.dp))
        .clickable { onToggleSpinCoverArt(!draftSpinCoverArt) }
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .testTag("spin_cover_art_row"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(1.dp)
      ) {
        Text(
          text = "Spin Cover Art",
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White
        )
        Text(
          text = "When off, only the black vinyl spins",
          fontSize = 11.sp,
          color = Color.White.copy(alpha = 0.62f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Switch(
        checked = draftSpinCoverArt,
        onCheckedChange = onToggleSpinCoverArt,
        colors = SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = Color(0xFF38BDF8),
          uncheckedThumbColor = Color(0xFFCBD5E1),
          uncheckedTrackColor = Color(0xFF2D313B),
          uncheckedBorderColor = Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier.testTag("spin_cover_art_switch")
      )
    }
  }
}

@Composable
private fun LayoutPickerActionsRow(
  horizontalPad: Dp,
  onDismiss: () -> Unit,
  onApply: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = horizontalPad),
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
        .interactiveTap(
          focusShape = CircleShape,
          onClick = onApply
        )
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

@Composable
private fun DefaultPreviewContent(
  artworkPath: String?,
  trackTitle: String,
  trackArtist: String,
  playingFromLabel: String,
  lyricPreviewLine: String,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String
) {
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary

  Box(modifier = Modifier.fillMaxSize()) {
    // Top edge-to-edge album cover with seamless bottom dissolve (47% height)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.47f)
        .align(Alignment.TopCenter)
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
          drawContent()
          drawRect(
            brush = Brush.verticalGradient(
              colorStops = arrayOf(
                0.0f to Color.Black,
                0.56f to Color.Black,
                0.82f to Color.Black.copy(alpha = 0.44f),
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
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(26.dp)
          .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)))
      )
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 5.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Box(
          modifier = Modifier
            .size(width = 14.dp, height = 1.8.dp)
            .clip(CircleShape)
            .background(primaryTint.copy(alpha = 0.56f))
        )
        Text(
          text = playingFromLabel,
          fontSize = 4.8.sp,
          color = primaryTint.copy(alpha = 0.88f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    // Lower deck matching DefaultNowPlayingPortraitStage
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(start = 8.dp, end = 8.dp, top = 128.dp, bottom = 5.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      if (audioSpecLine.isNotBlank()) {
        Text(
          text = audioSpecLine,
          fontSize = 4.6.sp,
          color = secondaryTint,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )
      }

      // Title / Artist + [Star] [...]
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = trackTitle,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = primaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = trackArtist,
            fontSize = 5.5.sp,
            color = secondaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
          listOf(AppIcons.StarOutline, AppIcons.MoreHoriz).forEach { icon ->
            MiniCircleButton(icon = icon, tint = primaryTint, sizeDp = 12.dp, iconSizeDp = 7.dp)
          }
        }
      }

      // Single-line lyric cue + Linear Scrubber + both timestamps
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = lyricPreviewLine,
          fontSize = 5.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = primaryTint.copy(alpha = 0.88f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(1.8.dp)
            .clip(CircleShape)
            .background(primaryTint.copy(alpha = 0.20f))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(0.36f)
              .fillMaxHeight()
              .background(primaryTint.copy(alpha = 0.88f))
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(text = "1:04", fontSize = 4.6.sp, color = secondaryTint)
          Text(text = "-2:19", fontSize = 4.6.sp, color = secondaryTint)
        }
      }

      // Large unboxed transport controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(AppIcons.FastRewind, contentDescription = null, tint = secondaryTint.copy(alpha = 0.82f), modifier = Modifier.size(14.dp))
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = primaryTint, modifier = Modifier.size(17.dp))
        Icon(AppIcons.FastForward, contentDescription = null, tint = primaryTint, modifier = Modifier.size(14.dp))
      }

      MiniFooterPreviewBlock(
        audioSpecLine = null,
        audioOutputLabel = audioOutputLabel,
        primaryTint = primaryTint,
        secondaryTint = secondaryTint
      )
    }
  }
}

@Composable
private fun VinylPreviewContent(
  vinylAppearance: VinylAppearance,
  spinCoverArt: Boolean,
  artworkPath: String?,
  trackTitle: String,
  trackArtist: String,
  playingFromLabel: String,
  lyricPreviewLine: String,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String
) {
  val primaryTint = ambientPalette.onAmbientPrimary
  val secondaryTint = ambientPalette.onAmbientSecondary
  val density = LocalDensity.current
  val isPictureDisc = vinylAppearance == VinylAppearance.PICTURE_DISC

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val cardW = maxWidth
    val discDp = cardW * 1.18f
    val labelDp = discDp * 0.50f
    val discRadiusDp = discDp / 2f
    val discCenterX = cardW * 0.84f - discRadiusDp
    val discCenterY = discRadiusDp - 6.dp
    val centerXOffset = discCenterX - discRadiusDp
    val centerYOffset = discCenterY - discRadiusDp

    // 1. Tonearm holder base capsule + gimbal ring (below sliding vinyl)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val pivot = Offset(size.width * 0.905f, size.height * 0.105f)
      val capW = (size.width * 0.145f).coerceIn(13.dp.toPx(), 20.dp.toPx())
      val capH = capW * 1.82f
      drawRoundRect(
        color = Color(0xFF101218),
        topLeft = Offset(pivot.x - capW * 0.56f, pivot.y - capW * 0.62f),
        size = Size(capW, capH),
        cornerRadius = CornerRadius(capW / 2f, capW / 2f)
      )
      drawCircle(color = Color(0xFFDDE3EE), radius = capW * 0.34f, center = Offset(pivot.x - capW * 0.06f, pivot.y), style = Stroke(width = 1.2.dp.toPx()))
    }

    // 2. Vinyl platter (matches live VinylAppearance + spinCoverArt)
    Box(
      modifier = Modifier
        .offset {
          with(density) { IntOffset(centerXOffset.roundToPx(), centerYOffset.roundToPx()) }
        }
        .size(discDp),
      contentAlignment = Alignment.Center
    ) {
      // Soft physical drop shadow
      Canvas(modifier = Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f
        val sc = center + Offset(2.dp.toPx(), 5.dp.toPx())
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(0.55f to Color.Black.copy(alpha = 0.66f), 0.84f to Color.Black.copy(alpha = 0.25f), 1.0f to Color.Transparent),
            center = sc,
            radius = r * 1.12f
          ),
          radius = r * 1.12f,
          center = sc
        )
      }

      if (isPictureDisc) {
        CoverArtImage(
          artworkPath = artworkPath,
          contentDescription = "",
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = 14f }
            .clip(CircleShape)
        )
      }

      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { rotationZ = 14f }
      ) {
        val r = size.minDimension / 2f
        drawVinylDiscFinish(
          appearance = vinylAppearance,
          radius = r,
          grooveInnerR = r * 0.50f,
          grooveOuterR = r * 0.968f,
          grooveCount = 26,
          glitterSpecks = DEFAULT_VINYL_GLITTER_SPECKS
        )
      }

      if (!isPictureDisc) {
        Box(
          modifier = Modifier
            .size(labelDp)
            .graphicsLayer {
              if (spinCoverArt) rotationZ = 14f
            }
            .clip(CircleShape)
            .border(1.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
        ) {
          CoverArtImage(
            artworkPath = artworkPath,
            contentDescription = "",
            modifier = Modifier.fillMaxSize()
          )
        }
      }
    }

    // 3. Silver S-curved tonearm over vinyl + top collapse handle
    Canvas(modifier = Modifier.fillMaxSize()) {
      val discR = discDp.toPx() / 2f
      val dc = Offset(discCenterX.toPx(), discCenterY.toPx())
      val pivot = Offset(size.width * 0.905f, size.height * 0.105f)
      val needle = Offset(dc.x + discR * 0.80f * kotlin.math.cos(0.58f), dc.y + discR * 0.80f * kotlin.math.sin(0.58f))
      val dx = needle.x - pivot.x
      val dy = needle.y - pivot.y
      val ctrl = Offset(pivot.x + dx * 0.62f + dy * 0.14f, pivot.y + dy * 0.62f - dx * 0.14f)
      val path = Path().apply {
        moveTo(pivot.x, pivot.y)
        quadraticTo(ctrl.x, ctrl.y, needle.x, needle.y)
      }
      drawPath(path = path, color = Color(0xFFE2E8F0), style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
      drawCircle(color = Color(0xFF0F1117), radius = 2.0.dp.toPx(), center = needle)
    }

    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 5.dp)
        .size(width = 14.dp, height = 1.8.dp)
        .clip(CircleShape)
        .background(primaryTint.copy(alpha = 0.45f))
    )

    // 4. Lower content matching VinylPortraitRechordStage
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp, vertical = 5.dp),
      verticalArrangement = Arrangement.Bottom
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        // Bottom-left Lyrics + Title / Artist / Playing from
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(end = 18.dp, bottom = 2.dp),
          verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
          Text(
            text = lyricPreviewLine,
            fontSize = 6.2.sp,
            fontWeight = FontWeight.SemiBold,
            color = primaryTint.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = trackTitle,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            color = primaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = trackArtist,
            fontSize = 5.5.sp,
            color = secondaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = playingFromLabel,
            fontSize = 4.6.sp,
            color = secondaryTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        // Right-edge 6 vertical circle buttons: [Rotate] [...] [Heart] [<<] [▶] [>>]
        MiniRightActionColumn(
          primaryTint = primaryTint,
          modifier = Modifier.align(Alignment.BottomEnd)
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      MiniFooterPreviewBlock(
        audioSpecLine = audioSpecLine.takeIf { it.isNotBlank() },
        audioOutputLabel = audioOutputLabel,
        primaryTint = primaryTint,
        secondaryTint = secondaryTint
      )
    }
  }
}

@Composable
private fun PosterPreviewContent(
  artworkPath: String?,
  trackTitle: String,
  trackArtist: String,
  playingFromLabel: String,
  lyricPreviewLine: String,
  ambientPalette: ArtworkAmbientPalette,
  audioSpecLine: String,
  audioOutputLabel: String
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
          .fillMaxHeight(0.49f)
      )
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(24.dp)
          .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent)))
      )
    }

    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 5.dp)
        .size(width = 14.dp, height = 1.8.dp)
        .clip(CircleShape)
        .background(primaryTint.copy(alpha = 0.45f))
    )

    // Mini curved scrub arc + both endpoint timestamps ("1:25" & "3:44")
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

    // Arc endpoint timestamps positioned just under left and right arc ends
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = cardH * 0.48f, start = 4.dp, end = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(text = "1:25", fontSize = 4.6.sp, color = secondaryTint, modifier = Modifier.padding(top = 2.dp))
      Text(text = "3:44", fontSize = 4.6.sp, color = secondaryTint, modifier = Modifier.padding(top = 12.dp))
    }

    // Lower deck matching CurvedCoverPortraitStage: Editorial headline + bottom metadata + 6 right circles + footer
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(start = 8.dp, end = 8.dp, top = cardH * 0.53f, bottom = 5.dp),
      verticalArrangement = Arrangement.Bottom
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        Column(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .padding(end = 18.dp, bottom = 2.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = lyricPreviewLine,
            fontFamily = PlusJakartaFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = primaryTint,
            lineHeight = 9.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )

          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = trackTitle,
              fontFamily = PlusJakartaFontFamily,
              fontSize = 7.2.sp,
              fontWeight = FontWeight.Bold,
              color = primaryTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = trackArtist,
              fontSize = 5.2.sp,
              color = secondaryTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = playingFromLabel,
              fontSize = 4.5.sp,
              color = secondaryTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        MiniRightActionColumn(
          primaryTint = primaryTint,
          modifier = Modifier.align(Alignment.BottomEnd)
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      MiniFooterPreviewBlock(
        audioSpecLine = audioSpecLine.takeIf { it.isNotBlank() },
        audioOutputLabel = audioOutputLabel,
        primaryTint = primaryTint,
        secondaryTint = secondaryTint
      )
    }
  }
}

@Composable
private fun MiniRightActionColumn(
  primaryTint: Color,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(2.5.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    val miniBtns = listOf(
      AppIcons.ScreenRotation,
      AppIcons.MoreHoriz,
      Icons.Outlined.FavoriteBorder,
      AppIcons.FastRewind,
      Icons.Rounded.PlayArrow,
      AppIcons.FastForward
    )
    miniBtns.forEach { icon ->
      MiniCircleButton(
        icon = icon,
        tint = primaryTint,
        sizeDp = 12.5.dp,
        iconSizeDp = 7.dp
      )
    }
  }
}

@Composable
private fun MiniCircleButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: Color,
  sizeDp: Dp,
  iconSizeDp: Dp
) {
  Box(
    modifier = Modifier
      .size(sizeDp)
      .clip(CircleShape)
      .background(tint.copy(alpha = 0.16f)),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(iconSizeDp)
    )
  }
}

@Composable
private fun MiniFooterPreviewBlock(
  audioSpecLine: String?,
  audioOutputLabel: String,
  primaryTint: Color,
  secondaryTint: Color
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    if (!audioSpecLine.isNullOrBlank()) {
      Text(
        text = audioSpecLine,
        fontSize = 4.4.sp,
        color = secondaryTint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    MiniVolumePreviewRow(primaryTint = primaryTint, secondaryTint = secondaryTint)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(AppIcons.Lyrics, contentDescription = null, tint = secondaryTint, modifier = Modifier.size(7.5.dp))
      Icon(AppIcons.Headphones, contentDescription = null, tint = primaryTint, modifier = Modifier.size(8.5.dp))
      Icon(AppIcons.QueueMusic, contentDescription = null, tint = secondaryTint, modifier = Modifier.size(7.5.dp))
    }
    Text(
      text = audioOutputLabel,
      fontSize = 4.4.sp,
      color = secondaryTint,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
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
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    Icon(
      imageVector = AppIcons.VolumeDown,
      contentDescription = null,
      tint = secondaryTint,
      modifier = Modifier.size(7.dp)
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .height(1.8.dp)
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
