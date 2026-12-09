package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DarkPlayerBottom
import com.example.ui.theme.DarkPlayerMid
import com.example.ui.theme.DarkPlayerTop
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashScreenOverlay(
  visible: Boolean,
  isInitialDataReady: Boolean,
  onSplashFinished: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  var isExiting by remember { mutableStateOf(false) }

  // Brief animated reveal + wait briefly if initial settings/library hydration is still in flight
  LaunchedEffect(visible) {
    if (!visible) return@LaunchedEffect
    delay(420L)
    var waitedMs = 0L
    while (!isInitialDataReady && waitedMs < 450L) {
      delay(40L)
      waitedMs += 40L
    }
    isExiting = true
    delay(220L)
    onSplashFinished()
  }

  val logoScale = remember { Animatable(0.72f) }
  val titleAlpha = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    logoScale.animateTo(
      targetValue = 1f,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
      )
    )
  }
  LaunchedEffect(Unit) {
    delay(140L)
    titleAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
  }

  // Keep animation clock strictly inside State object and read ONLY in draw / graphicsLayer phases
  // so SplashScreenOverlay never recomposes or relayouts per frame.
  val animClock = remember { mutableFloatStateOf(0f) }
  LaunchedEffect(visible, isExiting) {
    if (!visible || isExiting) return@LaunchedEffect
    val startMs = withInfiniteAnimationFrameMillis { it }
    while (isActive) {
      withInfiniteAnimationFrameMillis { frameMs ->
        animClock.floatValue = (frameMs - startMs) / 1000f
      }
    }
  }

  val contentAlpha by animateFloatAsState(
    targetValue = if (isExiting) 0f else 1f,
    animationSpec = tween(220, easing = FastOutSlowInEasing),
    label = "splashFadeOut"
  )

  val accent = palette.accent
  val teal = palette.teal
  val pathPrimary = remember { Path() }
  val pathSecondary = remember { Path() }
  val bgBrush = remember {
    Brush.verticalGradient(colors = listOf(DarkPlayerTop, DarkPlayerMid, DarkPlayerBottom))
  }
  val primaryWaveBrush = remember(accent, teal) {
    Brush.horizontalGradient(
      colors = listOf(Color.Transparent, accent.copy(alpha = 0.72f), teal.copy(alpha = 0.72f), Color.Transparent)
    )
  }
  val secondaryWaveBrush = remember(accent, teal) {
    Brush.horizontalGradient(
      colors = listOf(Color.Transparent, teal.copy(alpha = 0.48f), accent.copy(alpha = 0.48f), Color.Transparent)
    )
  }
  val progressBrush = remember(accent, teal) {
    Brush.horizontalGradient(listOf(accent, teal))
  }
  val unitGlowBrush = remember(accent, teal) {
    Brush.radialGradient(
      colorStops = arrayOf(
        0.0f to accent.copy(alpha = 0.28f),
        0.48f to teal.copy(alpha = 0.14f),
        1.0f to Color.Transparent
      ),
      center = Offset.Zero,
      radius = 1f
    )
  }

  AnimatedVisibility(
    visible = visible && !isExiting,
    exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.04f, animationSpec = tween(220)),
    modifier = modifier
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(bgBrush)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .graphicsLayer { alpha = contentAlpha }
        .testTag("splash_screen_overlay"),
      contentAlignment = Alignment.Center
    ) {
      // Equalizer Wave Overlay + Radial Pulse Canvas (pure draw-phase updates, zero allocations)
      Canvas(modifier = Modifier.fillMaxSize()) {
        val tSec = animClock.floatValue
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.45f
        val pulse = 0.5f + 0.5f * sin(tSec * 4.2f)

        val glowRadius = minOf(w, h) * (0.36f + pulse * 0.05f)
        withTransform({
          translate(left = cx, top = cy)
          scale(scaleX = glowRadius, scaleY = glowRadius, pivot = Offset.Zero)
        }) {
          drawCircle(
            brush = unitGlowBrush,
            radius = 1f,
            center = Offset.Zero
          )
        }

        val wavePoints = 48
        val maxAmp = h * 0.055f
        pathPrimary.reset()
        pathSecondary.reset()
        for (i in 0..wavePoints) {
          val frac = i.toFloat() / wavePoints
          val x = frac * w
          val envelope = sin(frac * PI).toFloat()
          val y1 = cy + (
            sin(frac * 8.5f - tSec * 5.2f) * 0.62f +
              cos(frac * 15f + tSec * 3.4f) * 0.38f
            ) * maxAmp * envelope
          val y2 = cy + (
            cos(frac * 7.2f + tSec * 4.6f) * 0.58f +
              sin(frac * 13f - tSec * 6.0f) * 0.42f
            ) * (maxAmp * 0.85f) * envelope
          if (i == 0) {
            pathPrimary.moveTo(x, y1)
            pathSecondary.moveTo(x, y2)
          } else {
            pathPrimary.lineTo(x, y1)
            pathSecondary.lineTo(x, y2)
          }
        }
        drawPath(
          path = pathSecondary,
          brush = secondaryWaveBrush,
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
          path = pathPrimary,
          brush = primaryWaveBrush,
          style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )

        val barCount = 24
        val totalSpan = minOf(w * 0.74f, 320.dp.toPx())
        val step = totalSpan / barCount
        val barWidth = (step * 0.52f).coerceAtLeast(3.dp.toPx())
        val startX = cx - totalSpan / 2f + (step - barWidth) / 2f
        val eqCenterY = cy + 92.dp.toPx()

        for (i in 0 until barCount) {
          val distFromCenter = abs(i - (barCount - 1) / 2f) / (barCount / 2f)
          val centerWeight = (1f - distFromCenter * 0.55f).coerceIn(0.3f, 1f)
          val energy = (
            0.35f +
              0.38f * abs(sin(tSec * 6.4f + i * 0.48f)) +
              0.27f * abs(cos(tSec * 4.1f - i * 0.73f))
            ) * centerWeight
          val barH = 10.dp.toPx() + 36.dp.toPx() * energy
          val x = startX + i * step
          val color = if (i % 2 == 0) accent else teal
          drawRoundRect(
            color = color.copy(alpha = 0.85f),
            topLeft = Offset(x, eqCenterY - barH / 2f),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
          )
        }
      }

      // Centered Emblem + Title + GPU-scaled Loading Track
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 32.dp)
      ) {
        Box(
          modifier = Modifier
            .size(116.dp)
            .graphicsLayer {
              val beatPulse = 1f + 0.032f * sin(animClock.floatValue * 6.2f)
              val s = logoScale.value * beatPulse
              scaleX = s
              scaleY = s
            }
            .clip(CircleShape)
            .border(
              width = 2.5.dp,
              brush = Brush.linearGradient(listOf(accent, teal)),
              shape = CircleShape
            )
            .background(Color(0xFF171A29)),
          contentAlignment = Alignment.Center
        ) {
          Image(
            painter = painterResource(id = R.drawable.artsie_cover_art),
            contentDescription = stringResource(id = R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
          )
        }

        Spacer(modifier = Modifier.height(74.dp))

        Text(
          text = buildAnnotatedString {
            append("artSie ")
            withStyle(SpanStyle(color = accent)) { append("Music") }
            append(" pro")
          },
          fontSize = 26.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = (-0.4).sp,
          color = Color.White,
          textAlign = TextAlign.Center,
          modifier = Modifier.graphicsLayer { alpha = titleAlpha.value }
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "Hi-Res Audio • Karaoke • Glass Visualizer",
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White.copy(alpha = 0.68f),
          textAlign = TextAlign.Center,
          modifier = Modifier.graphicsLayer { alpha = titleAlpha.value }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // GPU-only scaleX shimmer progress track (zero layout passes per frame)
        Box(
          modifier = Modifier
            .width(140.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .graphicsLayer { alpha = titleAlpha.value }
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(3.dp)
              .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0.5f)
                scaleX = (animClock.floatValue / 0.45f).coerceIn(0.12f, 1f)
              }
              .clip(CircleShape)
              .background(progressBrush)
          )
        }
      }
    }
  }
}
