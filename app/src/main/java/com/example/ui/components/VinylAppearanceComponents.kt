package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CoverAnimStyle
import com.example.model.VinylAppearance
import com.example.ui.theme.PlusJakartaFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal data class VinylGlitterSpeck(
  val radiusRatio: Float,
  val angleRad: Float,
  val sizeDp: Float,
  val alpha: Float,
  val isStar: Boolean,
  val tintIndex: Int
)

internal fun buildVinylGlitterSpecks(count: Int = 180): List<VinylGlitterSpeck> {
  val rng = Random(0x51A9F321L)
  return List(count) { idx ->
    val rRatio = 0.04f + rng.nextFloat() * 0.92f
    val angle = rng.nextFloat() * (2f * PI.toFloat())
    val isStar = idx % 7 == 0
    val sizeDp = if (isStar) (1.35f + rng.nextFloat() * 1.15f) else (0.65f + rng.nextFloat() * 1.15f)
    val alpha = if (isStar) (0.65f + rng.nextFloat() * 0.30f) else (0.30f + rng.nextFloat() * 0.58f)
    VinylGlitterSpeck(
      radiusRatio = rRatio,
      angleRad = angle,
      sizeDp = sizeDp,
      alpha = alpha,
      isStar = isStar,
      tintIndex = idx % 4
    )
  }
}

internal val DEFAULT_VINYL_GLITTER_SPECKS: List<VinylGlitterSpeck> = buildVinylGlitterSpecks(180)

private val GLITTER_TINTS = arrayOf(
  Color(0xFFFFFFFF),
  Color(0xFFDCE7F7),
  Color(0xFFF6E7B9),
  Color(0xFFCDE6FF)
)

internal fun DrawScope.drawVinylDiscFinish(
  appearance: VinylAppearance,
  radius: Float,
  grooveInnerR: Float,
  grooveOuterR: Float,
  grooveCount: Int = 46,
  glitterSpecks: List<VinylGlitterSpeck> = DEFAULT_VINYL_GLITTER_SPECKS
) {
  when (appearance) {
    VinylAppearance.CLASSIC_WAX -> {
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF191B21),
            0.46f to Color(0xFF0B0C10),
            0.84f to Color(0xFF13151B),
            0.975f to Color(0xFF07080B),
            1.0f to Color(0xFF282C36)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
    }

    VinylAppearance.SHIMMER -> {
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF23262F),
            0.48f to Color(0xFF12141A),
            0.86f to Color(0xFF1B1E27),
            0.975f to Color(0xFF090A0E),
            1.0f to Color(0xFF424857)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
      drawCircle(
        brush = Brush.sweepGradient(
          0.00f to Color.Transparent,
          0.08f to Color(0xFFE8ECF5).copy(alpha = 0.22f),
          0.16f to Color(0xFFFFFFFF).copy(alpha = 0.30f),
          0.25f to Color.Transparent,
          0.36f to Color(0xFFC7CEDE).copy(alpha = 0.14f),
          0.46f to Color.Transparent,
          0.58f to Color(0xFFE8ECF5).copy(alpha = 0.24f),
          0.66f to Color(0xFFFFFFFF).copy(alpha = 0.28f),
          0.75f to Color.Transparent,
          0.86f to Color(0xFFC7CEDE).copy(alpha = 0.12f),
          1.00f to Color.Transparent
        ),
        radius = radius * 0.992f,
        center = center
      )
    }

    VinylAppearance.METALLIC -> {
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF838996),
            0.48f to Color(0xFF5C626E),
            0.82f to Color(0xFF9EA4B1),
            0.96f to Color(0xFF474C57),
            1.0f to Color(0xFFDDE2EC)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
      drawCircle(
        brush = Brush.sweepGradient(
          0.00f to Color(0xFF31353F).copy(alpha = 0.72f),
          0.09f to Color(0xFFB7BDC9).copy(alpha = 0.78f),
          0.18f to Color(0xFFF3F6FC).copy(alpha = 0.92f),
          0.26f to Color(0xFF898F9B).copy(alpha = 0.65f),
          0.38f to Color(0xFF23262E).copy(alpha = 0.80f),
          0.48f to Color(0xFF525763).copy(alpha = 0.52f),
          0.59f to Color(0xFFB7BDC9).copy(alpha = 0.76f),
          0.68f to Color(0xFFF3F6FC).copy(alpha = 0.90f),
          0.77f to Color(0xFF7B818E).copy(alpha = 0.62f),
          0.89f to Color(0xFF242730).copy(alpha = 0.80f),
          1.00f to Color(0xFF31353F).copy(alpha = 0.72f)
        ),
        radius = radius * 0.988f,
        center = center
      )
    }

    VinylAppearance.GLITTER -> {
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF171920),
            0.52f to Color(0xFF0A0B0F),
            0.88f to Color(0xFF12141B),
            0.975f to Color(0xFF06070A),
            1.0f to Color(0xFF333845)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
    }

    VinylAppearance.PICTURE_DISC -> {
      // Underlying artwork is clipped to CircleShape inside VinylRecordPlatter; only overlay outer rim & grooves below
      drawCircle(
        color = Color(0xFF0B0C10).copy(alpha = 0.42f),
        radius = radius - 0.8.dp.toPx(),
        center = center,
        style = Stroke(width = 1.6.dp.toPx())
      )
    }

    VinylAppearance.PINWHEEL -> {
      val wedgeCount = 16
      val stepDeg = 360f / wedgeCount.toFloat()
      val discTopLeft = Offset(center.x - radius, center.y - radius)
      val discSize = Size(radius * 2f, radius * 2f)
      for (i in 0 until wedgeCount) {
        val wedgeColor = if (i % 2 == 0) Color(0xFF8C919D) else Color(0xFF181A20)
        drawArc(
          color = wedgeColor,
          startAngle = i * stepDeg - 90f,
          sweepAngle = stepDeg + 0.35f,
          useCenter = true,
          topLeft = discTopLeft,
          size = discSize
        )
      }
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.46f to Color.Black.copy(alpha = 0.08f),
            0.84f to Color.Transparent,
            0.98f to Color.Black.copy(alpha = 0.30f),
            1.0f to Color.White.copy(alpha = 0.16f)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
    }

    VinylAppearance.TRI_COLOR -> {
      val discTopLeft = Offset(center.x - radius, center.y - radius)
      val discSize = Size(radius * 2f, radius * 2f)
      val wedgeColors = arrayOf(
        Color(0xFF4A4E58),
        Color(0xFF16181E),
        Color(0xFF7D8390)
      )
      for (i in 0 until 3) {
        drawArc(
          color = wedgeColors[i],
          startAngle = i * 120f - 105f,
          sweepAngle = 120.4f,
          useCenter = true,
          topLeft = discTopLeft,
          size = discSize
        )
      }
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.46f to Color.Black.copy(alpha = 0.08f),
            0.86f to Color.Transparent,
            0.98f to Color.Black.copy(alpha = 0.28f),
            1.0f to Color.White.copy(alpha = 0.16f)
          ),
          center = center,
          radius = radius
        ),
        radius = radius,
        center = center
      )
    }
  }

  // Concentric micro-grooves tailored to each vinyl finish
  val safeCount = grooveCount.coerceAtLeast(4)
  val isBrightSurface = appearance == VinylAppearance.METALLIC ||
    appearance == VinylAppearance.PINWHEEL ||
    appearance == VinylAppearance.TRI_COLOR
  val isPictureDisc = appearance == VinylAppearance.PICTURE_DISC

  for (i in 0 until safeCount) {
    val t = i.toFloat() / (safeCount - 1)
    val r = grooveInnerR + (grooveOuterR - grooveInnerR) * t
    val isTrackBreak = safeCount >= 32 && (i == 9 || i == 20 || i == 31 || i == 40)
    val grooveColor = when {
      appearance == VinylAppearance.METALLIC -> {
        if (i % 2 == 0) Color.White.copy(alpha = if (isTrackBreak) 0.28f else 0.13f)
        else Color.Black.copy(alpha = if (isTrackBreak) 0.26f else 0.14f)
      }
      isPictureDisc -> {
        Color.White.copy(alpha = if (isTrackBreak) 0.16f else if (i % 2 == 0) 0.07f else 0.03f)
      }
      isBrightSurface -> {
        if (i % 2 == 0) Color.White.copy(alpha = if (isTrackBreak) 0.18f else 0.075f)
        else Color.Black.copy(alpha = if (isTrackBreak) 0.22f else 0.10f)
      }
      appearance == VinylAppearance.SHIMMER -> {
        Color.White.copy(alpha = if (isTrackBreak) 0.24f else if (i % 3 == 0) 0.12f else 0.055f)
      }
      else -> {
        Color.White.copy(alpha = if (isTrackBreak) 0.19f else if (i % 3 == 0) 0.085f else if (i % 2 == 0) 0.05f else 0.028f)
      }
    }
    val strokeW = if (isTrackBreak) 1.35.dp.toPx() else (radius / 180f).coerceIn(0.45f, 0.9f).dp.toPx()
    drawCircle(
      color = grooveColor,
      radius = r,
      center = center,
      style = Stroke(width = strokeW)
    )
  }

  // Spinning glitter particles for Glitter finish
  if (appearance == VinylAppearance.GLITTER) {
    val scaleFactor = (radius / 140.dp.toPx()).coerceIn(0.32f, 1.35f)
    val band = (grooveOuterR - grooveInnerR).coerceAtLeast(1f)
    for (speck in glitterSpecks) {
      val r = grooveInnerR + band * speck.radiusRatio
      val pt = Offset(
        x = center.x + cos(speck.angleRad) * r,
        y = center.y + sin(speck.angleRad) * r
      )
      val tint = GLITTER_TINTS[speck.tintIndex].copy(alpha = speck.alpha)
      val dotR = (speck.sizeDp * scaleFactor).dp.toPx().coerceAtLeast(0.75f)
      drawCircle(color = tint, radius = dotR, center = pt)
      if (speck.isStar) {
        val ray = dotR * 2.1f
        val sw = (dotR * 0.55f).coerceAtLeast(0.7f)
        drawLine(
          color = tint.copy(alpha = (speck.alpha * 0.85f).coerceIn(0f, 1f)),
          start = Offset(pt.x - ray, pt.y),
          end = Offset(pt.x + ray, pt.y),
          strokeWidth = sw,
          cap = StrokeCap.Round
        )
        drawLine(
          color = tint.copy(alpha = (speck.alpha * 0.85f).coerceIn(0f, 1f)),
          start = Offset(pt.x, pt.y - ray),
          end = Offset(pt.x, pt.y + ray),
          strokeWidth = sw,
          cap = StrokeCap.Round
        )
      }
    }
  }

  // Anisotropic vinyl pressing grain streaks
  val grainAlphaMul = when (appearance) {
    VinylAppearance.SHIMMER -> 1.9f
    VinylAppearance.METALLIC -> 1.5f
    VinylAppearance.PICTURE_DISC -> 0.85f
    else -> 1.0f
  }
  drawArc(
    brush = Brush.sweepGradient(
      0.00f to Color.Transparent,
      0.06f to Color.White.copy(alpha = (0.045f * grainAlphaMul).coerceIn(0f, 0.25f)),
      0.12f to Color.Transparent,
      0.34f to Color.Transparent,
      0.39f to Color.White.copy(alpha = (0.038f * grainAlphaMul).coerceIn(0f, 0.25f)),
      0.45f to Color.Transparent,
      0.71f to Color.Transparent,
      0.77f to Color.White.copy(alpha = (0.042f * grainAlphaMul).coerceIn(0f, 0.25f)),
      0.83f to Color.Transparent,
      1.00f to Color.Transparent
    ),
    startAngle = 0f,
    sweepAngle = 360f,
    useCenter = true,
    topLeft = Offset(center.x - grooveOuterR, center.y - grooveOuterR),
    size = Size(grooveOuterR * 2f, grooveOuterR * 2f)
  )

  if (grooveCount >= 24 && !isPictureDisc) {
    val glintAngles = floatArrayOf(24f, 148f, 265f)
    val glintFracs = floatArrayOf(9f / 45f, 20f / 45f, 31f / 45f)
    for (g in glintAngles.indices) {
      val gr = grooveInnerR + (grooveOuterR - grooveInnerR) * glintFracs[g]
      drawArc(
        color = Color.White.copy(alpha = if (appearance == VinylAppearance.SHIMMER || appearance == VinylAppearance.METALLIC) 0.24f else 0.16f),
        startAngle = glintAngles[g],
        sweepAngle = 24f,
        useCenter = false,
        topLeft = Offset(center.x - gr, center.y - gr),
        size = Size(gr * 2f, gr * 2f),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
      )
    }
  }
}

@Composable
internal fun VinylAppearanceThumbnail(
  appearance: VinylAppearance,
  artworkPath: String?,
  modifier: Modifier = Modifier,
  showCenterArtOnPictureDisc: Boolean = true,
  fallbackLabelColor: Color = Color(0xFF9E8A93)
) {
  Box(
    modifier = modifier
      .clip(CircleShape)
      .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape),
    contentAlignment = Alignment.Center
  ) {
    if (appearance == VinylAppearance.PICTURE_DISC && showCenterArtOnPictureDisc) {
      CoverArtImage(
        artworkPath = artworkPath,
        contentDescription = appearance.label,
        modifier = Modifier
          .fillMaxSize()
          .clip(CircleShape)
      )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
      val radius = size.minDimension / 2f
      val labelRadius = if (appearance == VinylAppearance.PICTURE_DISC) radius * 0.22f else radius * 0.42f
      drawVinylDiscFinish(
        appearance = appearance,
        radius = radius,
        grooveInnerR = radius * 0.45f,
        grooveOuterR = radius * 0.94f,
        grooveCount = 12,
        glitterSpecks = DEFAULT_VINYL_GLITTER_SPECKS
      )

      if (appearance != VinylAppearance.PICTURE_DISC) {
        drawCircle(
          color = fallbackLabelColor,
          radius = labelRadius,
          center = center
        )
        drawCircle(
          color = Color.Black.copy(alpha = 0.38f),
          radius = labelRadius,
          center = center,
          style = Stroke(width = 0.75.dp.toPx())
        )
      }
      drawCircle(
        color = Color(0xFF13151B),
        radius = (radius * 0.10f).coerceAtLeast(1.4.dp.toPx()),
        center = center
      )
    }
  }
}

@Composable
internal fun VinylAppearancePickerModal(
  currentAppearance: VinylAppearance,
  spinCoverArt: Boolean,
  artworkPath: String?,
  coverAnim: CoverAnimStyle,
  coverAnimSpeed: Float,
  onDismiss: () -> Unit,
  onDone: (VinylAppearance) -> Unit
) {
  var selectedAppearance by remember(currentAppearance) { mutableStateOf(currentAppearance) }
  var previewPhase by remember { mutableFloatStateOf(0f) }
  val cycleMs = (14000f / coverAnimSpeed.coerceIn(0.4f, 2.5f)).toInt().coerceAtLeast(2500)

  LaunchedEffect(coverAnim, cycleMs) {
    if (coverAnim == CoverAnimStyle.NONE) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val nowNanos = withFrameNanos { it }
      val dtMs = ((nowNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 100f)
      lastFrameNanos = nowNanos
      previewPhase = (previewPhase + dtMs / cycleMs.toFloat()) % 1f
    }
  }

  val gridAppearances = remember {
    listOf(
      VinylAppearance.SHIMMER,
      VinylAppearance.METALLIC,
      VinylAppearance.GLITTER,
      VinylAppearance.PICTURE_DISC,
      VinylAppearance.PINWHEEL,
      VinylAppearance.TRI_COLOR
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false
    )
  ) {
    Surface(
      color = Color(0xFF050507),
      modifier = Modifier
        .fillMaxSize()
        .testTag("vinyl_appearance_modal")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // Header Row: "Vinyl appearance" + White "✓ Done" pill
        Row(
          modifier = Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Vinyl appearance",
            fontFamily = PlusJakartaFontFamily,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )

          Spacer(modifier = Modifier.width(12.dp))

          Surface(
            shape = CircleShape,
            color = Color.White,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .interactiveTap(focusShape = CircleShape, onClick = { onDone(selectedAppearance) })
              .testTag("vinyl_appearance_done_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = "Done",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
          modifier = Modifier
            .widthIn(max = 540.dp)
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // Live Preview Hero Card
          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .height(252.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color(0xFF2F2F4C),
                    Color(0xFF232234),
                    Color(0xFF151519)
                  )
                )
              )
              .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
          ) {
            val discDp = minOf(maxWidth, maxHeight) * 0.78f
            val labelDp = discDp * 0.44f
            val isPictureDisc = selectedAppearance == VinylAppearance.PICTURE_DISC

            Box(
              modifier = Modifier.size(discDp),
              contentAlignment = Alignment.Center
            ) {
              // Subtle shadow under the preview vinyl
              Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                  brush = Brush.radialGradient(
                    colorStops = arrayOf(
                      0.55f to Color.Black.copy(alpha = 0.65f),
                      0.82f to Color.Black.copy(alpha = 0.28f),
                      1.0f to Color.Transparent
                    ),
                    center = center + Offset(3.dp.toPx(), 8.dp.toPx()),
                    radius = r * 1.12f
                  ),
                  radius = r * 1.12f,
                  center = center + Offset(3.dp.toPx(), 8.dp.toPx())
                )
              }

              // Spinning disc (and picture disc artwork if selected)
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                    when (coverAnim) {
                      CoverAnimStyle.SPIN -> rotationZ = previewPhase * 360f
                      CoverAnimStyle.SWING -> rotationZ = sin(previewPhase * 2f * PI.toFloat() * 2f) * 6f
                      CoverAnimStyle.FLOAT -> translationY = sin(previewPhase * 2f * PI.toFloat() * 2f) * 6f
                      CoverAnimStyle.TILT_3D -> {
                        rotationY = sin(previewPhase * 2f * PI.toFloat() * 2f) * 10f
                        rotationX = sin(previewPhase * 2f * PI.toFloat() * 2f + 1.2f) * 6f
                      }
                      CoverAnimStyle.PULSE, CoverAnimStyle.NONE -> Unit
                    }
                  },
                contentAlignment = Alignment.Center
              ) {
                if (isPictureDisc) {
                  CoverArtImage(
                    artworkPath = artworkPath,
                    contentDescription = "Picture disc preview",
                    highQuality = true,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                  )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val r = size.minDimension / 2f
                  drawVinylDiscFinish(
                    appearance = selectedAppearance,
                    radius = r,
                    grooveInnerR = r * 0.45f,
                    grooveOuterR = r * 0.968f,
                    grooveCount = 34,
                    glitterSpecks = DEFAULT_VINYL_GLITTER_SPECKS
                  )
                }
              }

              // Stationary room studio lighting ring + center art label
              Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawArc(
                  brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.08f to Color.White.copy(alpha = 0.16f),
                    0.18f to Color.Transparent,
                    0.52f to Color.Transparent,
                    0.60f to Color.White.copy(alpha = 0.12f),
                    0.70f to Color.Transparent,
                    1.00f to Color.Transparent
                  ),
                  startAngle = -35f,
                  sweepAngle = 360f,
                  useCenter = true,
                  topLeft = Offset(center.x - r, center.y - r),
                  size = Size(r * 2f, r * 2f)
                )
                drawCircle(
                  color = Color.White.copy(alpha = 0.22f),
                  radius = r - 0.8.dp.toPx(),
                  center = center,
                  style = Stroke(width = 1.dp.toPx())
                )
              }

              if (!isPictureDisc) {
                Box(
                  modifier = Modifier
                    .size(labelDp)
                    .graphicsLayer {
                      if (spinCoverArt) {
                        when (coverAnim) {
                          CoverAnimStyle.SPIN -> rotationZ = previewPhase * 360f
                          CoverAnimStyle.SWING -> rotationZ = sin(previewPhase * 2f * PI.toFloat() * 2f) * 6f
                          CoverAnimStyle.FLOAT -> translationY = sin(previewPhase * 2f * PI.toFloat() * 2f) * 6f
                          CoverAnimStyle.TILT_3D -> {
                            rotationY = sin(previewPhase * 2f * PI.toFloat() * 2f) * 10f
                            rotationX = sin(previewPhase * 2f * PI.toFloat() * 2f + 1.2f) * 6f
                          }
                          CoverAnimStyle.PULSE, CoverAnimStyle.NONE -> Unit
                        }
                      }
                    }
                    .clip(CircleShape)
                    .border(1.2.dp, Color.Black.copy(alpha = 0.7f), CircleShape),
                  contentAlignment = Alignment.Center
                ) {
                  CoverArtImage(
                    artworkPath = artworkPath,
                    contentDescription = "Center label preview",
                    highQuality = true,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                  )
                }
              }

              // Center spindle
              Canvas(modifier = Modifier.size(10.dp)) {
                drawCircle(color = Color(0xFFCBD5E1), radius = 3.2.dp.toPx(), center = center)
                drawCircle(color = Color(0xFF0A0B0F), radius = 1.6.dp.toPx(), center = center)
              }
            }

            // Sleek silver tonearm + dark pivot capsule on the top-right of the preview card
            Canvas(modifier = Modifier.fillMaxSize()) {
              val discCenter = Offset(size.width * 0.50f, size.height * 0.50f)
              val discR = discDp.toPx() / 2f
              val pivot = Offset(discCenter.x + discR * 0.90f, discCenter.y - discR * 0.66f)
              val needle = Offset(discCenter.x + discR * 0.58f, discCenter.y + discR * 0.34f)
              val capW = 14.dp.toPx()
              val capH = 26.dp.toPx()
              drawRoundRect(
                color = Color(0xFF101218),
                topLeft = Offset(pivot.x - capW / 2f, pivot.y - capH * 0.36f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(capW / 2f, capW / 2f)
              )
              val dx = needle.x - pivot.x
              val dy = needle.y - pivot.y
              val ctrl = Offset(pivot.x + dx * 0.65f + dy * 0.14f, pivot.y + dy * 0.65f - dx * 0.14f)
              val armPath = Path().apply {
                moveTo(pivot.x - dx * 0.08f, pivot.y - dy * 0.08f)
                lineTo(pivot.x, pivot.y)
                quadraticTo(ctrl.x, ctrl.y, needle.x, needle.y)
              }
              drawPath(
                path = armPath,
                color = Color(0xFFE5E9F2),
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
              )
              drawCircle(color = Color(0xFFE5E9F2), radius = 5.dp.toPx(), center = pivot)
              drawCircle(color = Color(0xFF14161D), radius = 2.4.dp.toPx(), center = pivot)
              val headStart = Offset(needle.x + (ctrl.x - needle.x) * 0.16f, needle.y + (ctrl.y - needle.y) * 0.16f)
              drawLine(
                color = Color(0xFF111319),
                start = headStart,
                end = needle,
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round
              )
              drawCircle(color = Color(0xFFF1F5F9), radius = 1.4.dp.toPx(), center = needle)
            }
          }

          // 2x3 Grid matching reference layout (Shimmer, Metallic, Glitter / Picture disc, Pinwheel, Tri-Color)
          gridAppearances.chunked(3).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              rowItems.forEach { option ->
                val isSelected = option == selectedAppearance
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = Color(0xFF17181E),
                  border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.07f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { selectedAppearance = option }
                    .testTag("vinyl_appearance_card_${option.name.lowercase()}")
                ) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(vertical = 14.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    VinylAppearanceThumbnail(
                      appearance = option,
                      artworkPath = artworkPath,
                      modifier = Modifier.size(64.dp)
                    )
                    Text(
                      text = option.label,
                      fontSize = 13.sp,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }

          // Classic Wax (Original Black Vinyl) selector row right below the 2x3 grid
          val isClassicSelected = selectedAppearance == VinylAppearance.CLASSIC_WAX
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF17181E),
            border = BorderStroke(
              width = if (isClassicSelected) 2.dp else 1.dp,
              color = if (isClassicSelected) Color.White else Color.White.copy(alpha = 0.07f)
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .clickable { selectedAppearance = VinylAppearance.CLASSIC_WAX }
              .testTag("vinyl_appearance_card_classic_wax")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              VinylAppearanceThumbnail(
                appearance = VinylAppearance.CLASSIC_WAX,
                artworkPath = artworkPath,
                modifier = Modifier.size(40.dp)
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = VinylAppearance.CLASSIC_WAX.label,
                  fontSize = 14.sp,
                  fontWeight = if (isClassicSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = Color.White
                )
                Text(
                  text = "Original deep obsidian black vinyl",
                  fontSize = 11.5.sp,
                  color = Color.White.copy(alpha = 0.56f)
                )
              }
              if (isClassicSelected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = "Selected",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
        }
      }
    }
  }
}
