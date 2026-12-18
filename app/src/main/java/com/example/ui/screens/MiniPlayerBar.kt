package com.example.ui.screens

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Track
import com.example.model.isRemoteAudio
import com.example.player.PlaybackUiState
import com.example.player.shouldShowPlayButtonBufferSpinner
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberArtworkAmbientColor
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LIQUID_GLASS_REFRACTION_AGSL = """
uniform shader composable;
uniform float2 resolution;
uniform float4 pillRect;
uniform float pillRadius;
uniform float density;
uniform float phase;

float sdRoundedBox(float2 p, float2 halfSize, float r) {
  float2 q = abs(p) - halfSize + r;
  return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
  float2 pillCenter = (pillRect.xy + pillRect.zw) * 0.5;
  float2 halfSize = (pillRect.zw - pillRect.xy) * 0.5;
  float2 rel = fragCoord - pillCenter;

  float dist = sdRoundedBox(rel, halfSize, pillRadius);
  float insetDp = max(0.0, -dist) / max(density, 1.0);

  float eps = 1.0;
  float gx = sdRoundedBox(rel + float2(eps, 0.0), halfSize, pillRadius) -
             sdRoundedBox(rel - float2(eps, 0.0), halfSize, pillRadius);
  float gy = sdRoundedBox(rel + float2(0.0, eps), halfSize, pillRadius) -
             sdRoundedBox(rel - float2(0.0, eps), halfSize, pillRadius);
  float2 grad = float2(gx, gy);
  float gLen = max(length(grad), 0.0001);
  float2 normal = grad / gLen;

  float2 normPos = rel / max(halfSize, float2(1.0));

  // Light-medium convex perimeter meniscus & subtle interior lens curve
  float rimFactor = exp(-insetDp * 0.165);
  float deepLens = exp(-insetDp * 0.060);

  // Smooth, restrained wavy liquid distortion field across the glass
  float2 dpPos = rel / max(density, 1.0);
  float w1 = sin(dpPos.x * 0.046 + dpPos.y * 0.036 + phase);
  float w2 = cos(dpPos.x * 0.072 - dpPos.y * 0.062 - phase * 0.80);
  float w3 = sin((dpPos.x * 0.105 + dpPos.y * 0.085) + w1 * 1.10 + phase * 0.60);
  float2 waveVec = float2(
    w1 * 0.58 + w3 * 0.42,
    w2 * 0.60 - w3 * 0.40
  );

  float waveAmpPx = (1.8 + 2.8 * rimFactor) * density;
  float meniscusPullPx = (8.2 * rimFactor + 1.5 * deepLens) * density;

  float2 refractOffset = -normal * meniscusPullPx + waveVec * waveAmpPx;
  refractOffset += float2(normPos.x * 1.4 * deepLens * density, normPos.y * 2.7 * rimFactor * density);

  // Optical RGB chromatic dispersion concentrated along the curved rim so interior text stays crisp
  float2 chromaDir = normalize(refractOffset + normal * 0.001 + float2(0.001, 0.0));
  float chromaSpreadPx = (0.45 + 1.9 * rimFactor + 0.35 * abs(w3)) * density;

  float2 uvG = clamp(fragCoord + refractOffset, float2(1.0), resolution - float2(1.0));
  float2 uvR = clamp(uvG + chromaDir * chromaSpreadPx, float2(1.0), resolution - float2(1.0));
  float2 uvB = clamp(uvG - chromaDir * chromaSpreadPx, float2(1.0), resolution - float2(1.0));

  half4 sampleR = composable.eval(uvR);
  half4 sampleG = composable.eval(uvG);
  half4 sampleB = composable.eval(uvB);

  half4 refracted = half4(sampleR.r, sampleG.g, sampleB.b, sampleG.a);

  // Gentle caustic light focusing along wave crests and curved meniscus rim
  float caustic = clamp(w1 * 0.55 + w3 * 0.45, -1.0, 1.0);
  float rimGlow = rimFactor * (0.065 + 0.04 * caustic);
  float waveSheen = max(0.0, caustic) * 0.034 * (0.40 + 0.60 * deepLens);
  half3 boosted = clamp(refracted.rgb + half3(rimGlow + waveSheen), half3(0.0), half3(1.0));

  return half4(boosted, refracted.a);
}
"""

@Composable
fun MiniPlayerBar(
  currentTrack: Track?,
  hasTracks: Boolean,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long = { playbackState.currentPositionMs },
  voiceState: VoiceUiState = VoiceUiState(),
  backdropLayer: GraphicsLayer? = null,
  backdropOriginInRoot: Offset = Offset.Zero,
  pauseLiquidAnimation: Boolean = false,
  onExpandFullScreen: () -> Unit,
  onSheetDragStart: () -> Unit = {},
  onSheetDragDelta: (Float) -> Unit = {},
  onSheetDragEnd: (Float) -> Unit = {},
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onEmptyLibraryAction: () -> Unit = {},
  shape: Shape = CircleShape,
  shadowElevation: Dp = 14.dp,
  applyNavigationBarsPadding: Boolean = true,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val density = LocalDensity.current
  val sharedTransition = LocalSharedArtworkTransition.current
  val durationMs = playbackState.durationMs.takeIf { it > 0 } ?: currentTrack?.durationMs ?: 0L
  val ambientColor = rememberArtworkAmbientColor(
    artworkPath = currentTrack?.artworkPath,
    fallbackColor = palette.accent,
    enabled = currentTrack != null
  )

  val isVoiceActivelyListening = voiceState.mode == VoiceListeningMode.ONE_SHOT

  val pulseProgress = if (isVoiceActivelyListening) {
    val transition = rememberInfiniteTransition(label = "miniPlayerVoiceGlow")
    val value by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "miniPlayerVoicePulse"
    )
    value
  } else {
    0f
  }

  val glowVisibility by animateFloatAsState(
    targetValue = if (isVoiceActivelyListening) 1f else 0f,
    animationSpec = tween(durationMillis = 260),
    label = "miniPlayerGlowVisibility"
  )

  val glowColor by animateColorAsState(
    targetValue = if (isVoiceActivelyListening) palette.accent else ambientColor,
    animationSpec = tween(durationMillis = 260),
    label = "miniPlayerGlowColor"
  )

  // Transparent outer wrapper floating cleanly over any backdrop
  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(Color.Transparent)
      .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
      .padding(horizontal = 14.dp, vertical = 4.dp)
      .pointerInput(Unit) {
        val velocityTracker = VelocityTracker()
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          velocityTracker.resetTracking()
          velocityTracker.addPosition(down.uptimeMillis, down.position)
          var started = false
          val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
            if (overSlop < 0f) {
              change.consume()
              started = true
              onSheetDragStart()
              velocityTracker.addPosition(change.uptimeMillis, change.position)
              onSheetDragDelta(overSlop)
            }
          }
          if (drag != null && started) {
            verticalDrag(drag.id) { change ->
              val dy = change.positionChange().y
              change.consume()
              velocityTracker.addPosition(change.uptimeMillis, change.position)
              if (dy != 0f) {
                onSheetDragDelta(dy)
              }
            }
            onSheetDragEnd(velocityTracker.calculateVelocity().y)
          } else if (started) {
            onSheetDragEnd(0f)
          }
        }
      }
      .testTag("mini_player_bar"),
    contentAlignment = Alignment.Center
  ) {
    val isDark = palette.isDark
    val refractedTint = if (currentTrack != null) ambientColor else palette.accent
    val pillShadowStrength = (shadowElevation.value / 14f).coerceIn(0f, 1.4f)
    var pillOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var pillSizePx by remember { mutableStateOf(IntSize.Zero) }

    val wavePhaseState: State<Float> = if (!pauseLiquidAnimation) {
      val liquidTransition = rememberInfiniteTransition(label = "liquidGlassWave")
      liquidTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 11000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart
        ),
        label = "liquidGlassWavePhase"
      )
    } else {
      remember { mutableFloatStateOf(0f) }
    }

    // Floating Apple-style Liquid Glass pill container
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 580.dp)
        .onGloballyPositioned { coords ->
          if (coords.isAttached) {
            val origin = coords.positionInRoot()
            if (abs(origin.x - pillOriginInRoot.x) > 0.5f ||
              abs(origin.y - pillOriginInRoot.y) > 0.5f
            ) {
              pillOriginInRoot = origin
            }
          }
        }
        .onSizeChanged { size ->
          if (pillSizePx != size) {
            pillSizePx = size
          }
        }
        // Soft peripheral drop shadow clipped OUTSIDE the pill so the frosted interior stays crystal-clear
        .drawBehind {
          if (pillShadowStrength > 0.01f) {
            val pillRadius = size.height * 0.5f
            val pillPath = Path().apply {
              addRoundRect(
                RoundRect(
                  left = 0f,
                  top = 0f,
                  right = size.width,
                  bottom = size.height,
                  cornerRadius = CornerRadius(pillRadius, pillRadius)
                )
              )
            }
            clipPath(pillPath, clipOp = ClipOp.Difference) {
              val layers = 4
              for (i in 1..layers) {
                val frac = i / layers.toFloat()
                val spread = (3.5.dp.toPx() * frac) * pillShadowStrength
                val dy = (4.5.dp.toPx() * frac) * pillShadowStrength
                val alpha = (if (isDark) 0.16f else 0.08f) * (1.15f - frac * 0.65f)
                val r = pillRadius + spread
                drawRoundRect(
                  color = Color.Black.copy(alpha = alpha),
                  topLeft = Offset(-spread * 0.55f, dy - spread * 0.25f),
                  size = Size(size.width + spread * 1.1f, size.height + spread),
                  cornerRadius = CornerRadius(r, r)
                )
              }
            }
          }
        }
        .clip(shape)
    ) {
      // Layer 1A: Live overscanned backdrop with AGSL wavy liquid refraction & RGB dispersion (API 33+, gated by highPerformanceMode)
      val allowFullGlass = LocalAppSettings.current.highPerformanceMode
      if (backdropLayer != null && allowFullGlass) {
        val overscanPx = remember(density.density) { with(density) { 16.dp.toPx() } }
        val liquidShader = remember {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(LIQUID_GLASS_REFRACTION_AGSL)
          } else {
            null
          }
        }
        val frostBlurPx = remember(density.density) { with(density) { 1.8.dp.toPx() } }
        val frostBlurEffect = remember(frostBlurPx) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && frostBlurPx > 0.5f) {
            AndroidRenderEffect.createBlurEffect(frostBlurPx, frostBlurPx, Shader.TileMode.CLAMP)
          } else {
            null
          }
        }
        Box(
          modifier = Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
              val pad = overscanPx.roundToInt()
              val w = (constraints.maxWidth + pad * 2).coerceAtLeast(1)
              val h = (constraints.maxHeight + pad * 2).coerceAtLeast(1)
              val placeable = measurable.measure(Constraints.fixed(w, h))
              layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(-pad, -pad)
              }
            }
            .then(
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && liquidShader != null) {
                Modifier.graphicsLayer {
                  clip = false
                  if (pillSizePx.width > 0 && pillSizePx.height > 0) {
                    val w = pillSizePx.width.toFloat() + overscanPx * 2f
                    val h = pillSizePx.height.toFloat() + overscanPx * 2f
                    val pillRadiusPx = pillSizePx.height.toFloat() * 0.5f
                    liquidShader.setFloatUniform("resolution", w, h)
                    liquidShader.setFloatUniform(
                      "pillRect",
                      overscanPx,
                      overscanPx,
                      overscanPx + pillSizePx.width.toFloat(),
                      overscanPx + pillSizePx.height.toFloat()
                    )
                    liquidShader.setFloatUniform("pillRadius", pillRadiusPx)
                    liquidShader.setFloatUniform("density", density.density)
                    liquidShader.setFloatUniform("phase", wavePhaseState.value)
                    val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(
                      liquidShader,
                      "composable"
                    )
                    renderEffect = (
                      if (frostBlurEffect != null) {
                        AndroidRenderEffect.createChainEffect(refractionEffect, frostBlurEffect)
                      } else {
                        refractionEffect
                      }
                      ).asComposeRenderEffect()
                  }
                }
              } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(2.8.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
              } else {
                Modifier
              }
            )
            .drawBehind {
              val dx = overscanPx - (pillOriginInRoot.x - backdropOriginInRoot.x)
              val dy = overscanPx - (pillOriginInRoot.y - backdropOriginInRoot.y)
              translate(left = dx, top = dy) {
                drawLayer(backdropLayer)
              }
            }
        )
      }

      // Layer 1B: Translucent Liquid Glass frost tint & ambient color caustics
      Box(
        modifier = Modifier
          .matchParentSize()
          .drawBehind {
            val hasLiveBackdrop = backdropLayer != null
            val frostTop = if (isDark) {
              Color(0xFF1F2736).copy(alpha = if (hasLiveBackdrop) 0.24f else 0.38f)
            } else {
              Color.White.copy(alpha = if (hasLiveBackdrop) 0.34f else 0.48f)
            }
            val frostMid = if (isDark) {
              Color(0xFF121723).copy(alpha = if (hasLiveBackdrop) 0.14f else 0.28f)
            } else {
              Color(0xFFF3F6FB).copy(alpha = if (hasLiveBackdrop) 0.18f else 0.34f)
            }
            val frostBottom = if (isDark) {
              Color(0xFF19202E).copy(alpha = if (hasLiveBackdrop) 0.28f else 0.42f)
            } else {
              Color(0xFFEAF0F8).copy(alpha = if (hasLiveBackdrop) 0.30f else 0.46f)
            }
            drawRect(
              brush = Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to frostTop,
                  0.50f to frostMid,
                  1.0f to frostBottom
                )
              )
            )

            // Left artwork refractive caustic bloom
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  refractedTint.copy(alpha = if (isDark) 0.18f else 0.14f),
                  refractedTint.copy(alpha = if (isDark) 0.05f else 0.04f),
                  Color.Transparent
                ),
                center = Offset(34.dp.toPx(), size.height * 0.50f),
                radius = size.height * 1.65f
              ),
              radius = size.height * 1.65f,
              center = Offset(34.dp.toPx(), size.height * 0.50f)
            )

            // Right cool cyan/teal optical refraction counter-caustic
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  palette.teal.copy(alpha = if (isDark) 0.12f else 0.09f),
                  Color.Transparent
                ),
                center = Offset(size.width * 0.86f, size.height * 0.68f),
                radius = size.height * 1.45f
              ),
              radius = size.height * 1.45f,
              center = Offset(size.width * 0.86f, size.height * 0.68f)
            )

            // Upper-center convex lens light pool
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (isDark) 0.11f else 0.26f),
                  Color.Transparent
                ),
                center = Offset(size.width * 0.46f, size.height * 0.14f),
                radius = size.width * 0.42f
              ),
              topLeft = Offset(size.width * 0.08f, -size.height * 0.35f),
              size = Size(size.width * 0.78f, size.height * 0.95f)
            )

            // Voice active refractive pulse inside the glass
            if (glowVisibility > 0.01f) {
              val auraAlpha = if (isVoiceActivelyListening) {
                (0.18f + 0.18f * pulseProgress) * glowVisibility
              } else {
                0.08f * glowVisibility
              }
              drawCircle(
                brush = Brush.radialGradient(
                  colors = listOf(
                    glowColor.copy(alpha = auraAlpha),
                    Color.Transparent
                  ),
                  center = Offset(size.width * 0.72f, size.height * 0.50f),
                  radius = size.width * 0.38f
                ),
                radius = size.width * 0.38f,
                center = Offset(size.width * 0.72f, size.height * 0.50f)
              )
            }
          }
      )

      // Layer 2: Crisp optical surface sheen, wavy liquid caustic ribbons, chromatic aberration & top specular edge
      Canvas(modifier = Modifier.matchParentSize()) {
        val pillRadius = size.height * 0.5f
        val corner = CornerRadius(pillRadius, pillRadius)
        val phase = wavePhaseState.value

        // Convex liquid glass vertical surface sheen
        drawRoundRect(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to Color.White.copy(alpha = if (isDark) 0.17f else 0.38f),
              0.22f to Color.White.copy(alpha = if (isDark) 0.05f else 0.14f),
              0.52f to Color.Transparent,
              0.82f to Color.Transparent,
              1.0f to Color.White.copy(alpha = if (isDark) 0.08f else 0.19f)
            )
          ),
          cornerRadius = corner
        )

        // Subtle undulating liquid caustic light ribbons inside the curved glass
        val rippleAlpha = if (isDark) 0.042f else 0.10f
        val waveShiftX = sin(phase) * 11.dp.toPx()
        val wavePath1 = Path().apply {
          moveTo(-size.width * 0.05f, size.height * 0.36f)
          cubicTo(
            size.width * 0.24f + waveShiftX,
            size.height * (0.14f + 0.08f * sin(phase)),
            size.width * 0.62f - waveShiftX,
            size.height * (0.68f - 0.08f * sin(phase)),
            size.width * 1.05f,
            size.height * 0.32f
          )
        }
        drawPath(
          path = wavePath1,
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color.Transparent,
              Color.White.copy(alpha = rippleAlpha),
              Color(0xFFA5F3FC).copy(alpha = rippleAlpha * 0.85f),
              Color.White.copy(alpha = rippleAlpha * 0.9f),
              Color.Transparent
            )
          ),
          style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
        )
        val wavePath2 = Path().apply {
          moveTo(-size.width * 0.05f, size.height * 0.72f)
          cubicTo(
            size.width * 0.32f - waveShiftX * 0.7f,
            size.height * (0.86f - 0.06f * sin(phase * 1.2f)),
            size.width * 0.70f + waveShiftX * 0.7f,
            size.height * (0.40f + 0.06f * sin(phase * 1.2f)),
            size.width * 1.05f,
            size.height * 0.68f
          )
        }
        drawPath(
          path = wavePath2,
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color.Transparent,
              Color(0xFFF472B6).copy(alpha = rippleAlpha * 0.55f),
              Color.White.copy(alpha = rippleAlpha * 0.75f),
              Color.Transparent
            )
          ),
          style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Chromatic aberration / prismatic glass edge dispersion
        val strokeThin = 0.95.dp.toPx()
        val insetShift = 0.85.dp.toPx()
        // Cool cyan/ice-blue dispersion along upper-left glass rim
        drawRoundRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color(0xFF7DD3FC).copy(alpha = if (isDark) 0.28f else 0.30f),
              Color(0xFFA5F3FC).copy(alpha = if (isDark) 0.12f else 0.14f),
              Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width * 0.78f, size.height)
          ),
          topLeft = Offset(insetShift * 0.4f, insetShift * 0.4f),
          size = Size(size.width - insetShift * 0.8f, size.height - insetShift * 0.8f),
          cornerRadius = CornerRadius(pillRadius - insetShift * 0.4f, pillRadius - insetShift * 0.4f),
          style = Stroke(width = strokeThin)
        )
        // Warm rose/violet dispersion along lower-right glass rim
        drawRoundRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              Color(0xFFC084FC).copy(alpha = if (isDark) 0.14f else 0.15f),
              Color(0xFFF472B6).copy(alpha = if (isDark) 0.22f else 0.22f)
            ),
            start = Offset(size.width * 0.22f, 0f),
            end = Offset(size.width, size.height)
          ),
          topLeft = Offset(insetShift, insetShift),
          size = Size(size.width - insetShift * 2f, size.height - insetShift * 2f),
          cornerRadius = CornerRadius(pillRadius - insetShift, pillRadius - insetShift),
          style = Stroke(width = strokeThin)
        )

        // Outer crisp translucent glass border
        val borderVoiceBoost = if (glowVisibility > 0.01f) {
          lerp(Color.White, glowColor, 0.55f * glowVisibility)
        } else {
          Color.White
        }
        drawRoundRect(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to borderVoiceBoost.copy(alpha = if (isDark) 0.40f else 0.76f),
              0.38f to Color.White.copy(alpha = if (isDark) 0.14f else 0.32f),
              0.72f to Color.White.copy(alpha = if (isDark) 0.10f else 0.22f),
              1.0f to Color.White.copy(alpha = if (isDark) 0.22f else 0.48f)
            )
          ),
          topLeft = Offset(strokeThin * 0.5f, strokeThin * 0.5f),
          size = Size(size.width - strokeThin, size.height - strokeThin),
          cornerRadius = CornerRadius(pillRadius - strokeThin * 0.5f, pillRadius - strokeThin * 0.5f),
          style = Stroke(width = strokeThin)
        )

        // Soft white specular highlight along the top edge & curved pill shoulders
        val topSpecInset = 1.15.dp.toPx()
        val specStroke = 1.4.dp.toPx()
        drawRoundRect(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to Color.White.copy(alpha = if (isDark) 0.74f else 0.88f),
              0.18f to Color.White.copy(alpha = if (isDark) 0.22f else 0.40f),
              0.42f to Color.Transparent,
              0.88f to Color.Transparent,
              1.0f to Color.White.copy(alpha = if (isDark) 0.16f else 0.34f)
            )
          ),
          topLeft = Offset(topSpecInset, topSpecInset),
          size = Size(size.width - topSpecInset * 2f, size.height - topSpecInset * 2f),
          cornerRadius = CornerRadius(pillRadius - topSpecInset, pillRadius - topSpecInset),
          style = Stroke(width = specStroke)
        )

        // Extra soft specular crest line across the flat upper glass edge
        val crestStart = pillRadius * 0.72f
        val crestEnd = (size.width - pillRadius * 0.72f).coerceAtLeast(crestStart + 1f)
        drawLine(
          brush = Brush.horizontalGradient(
            colorStops = arrayOf(
              0.0f to Color.Transparent,
              0.22f to Color.White.copy(alpha = if (isDark) 0.58f else 0.80f),
              0.50f to Color.White.copy(alpha = if (isDark) 0.82f else 0.96f),
              0.78f to Color.White.copy(alpha = if (isDark) 0.58f else 0.80f),
              1.0f to Color.Transparent
            ),
            startX = crestStart,
            endX = crestEnd
          ),
          start = Offset(crestStart, 1.3.dp.toPx()),
          end = Offset(crestEnd, 1.3.dp.toPx()),
          strokeWidth = 1.3.dp.toPx(),
          cap = StrokeCap.Round
        )
      }

      // Layer 3: Sharp foreground controls & concentric glass layout
      val primaryTextColor = if (isDark) Color.White else palette.text
      val secondaryTextColor = if (isDark) Color.White.copy(alpha = 0.68f) else palette.muted

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Concentric circular artwork + title/artist + sleek inset progress hairline
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(CircleShape)
            .tvFocusHighlight(shape = CircleShape)
            .clickable {
              sharedTransition?.markMiniPlayerExpand()
              onExpandFullScreen()
            }
            .padding(end = 6.dp)
            .testTag("mini_player_expand_area"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
          val isRemoteArt = currentTrack?.artworkPath?.let {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
          } == true
          val allowArtworkLoad = !isRemoteArt ||
            playbackState.hasAudioStarted ||
            playbackState.isPlaying ||
            playbackState.currentPositionMs > 0L ||
            !playbackState.isBuffering
          val miniCornerPx = remember(density.density) { with(density) { 23.dp.toPx() } }
          val hideMiniOrigin = sharedTransition?.shouldHideMiniPlayerOrigin() == true

          Box(
            modifier = Modifier
              .size(46.dp)
              .onGloballyPositioned { coords ->
                sharedTransition?.updateMiniPlayerBounds(coords, miniCornerPx)
              }
              .graphicsLayer { alpha = if (hideMiniOrigin) 0f else 1f }
              .clip(CircleShape)
              .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                  listOf(
                    Color.White.copy(alpha = if (isDark) 0.45f else 0.78f),
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.25f)
                  )
                ),
                shape = CircleShape
              )
          ) {
            CoverArtImage(
              artworkPath = currentTrack?.artworkPath,
              contentDescription = currentTrack?.title ?: "Default cover",
              showTextInEmblem = false,
              thumbnailSizeDp = 46.dp,
              cacheOnly = !allowArtworkLoad,
              modifier = Modifier.matchParentSize()
            )
          }

          val textGlassShadow = remember(isDark) {
            Shadow(
              color = if (isDark) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.72f),
              offset = Offset(0f, 1f),
              blurRadius = 6f
            )
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = currentTrack?.title ?: if (hasTracks) "Ready to play" else "No songs loaded",
              style = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = primaryTextColor,
                shadow = textGlassShadow
              ),
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
            Text(
              text = currentTrack?.artist?.takeIf { it.isNotBlank() }
                ?: if (hasTracks) "Tap a song or Play to start" else "Tap Sync or Add Audio to begin",
              style = TextStyle(
                fontSize = 12.sp,
                color = secondaryTextColor,
                shadow = textGlassShadow
              ),
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )

            Spacer(modifier = Modifier.height(1.dp))

            // Inset glass-capsule playback progress track (draw-phase only, zero recomposition)
            val progressBrush = remember(ambientColor, palette.teal, currentTrack?.id, isDark) {
              val start = if (currentTrack != null) ambientColor else palette.accent
              Brush.horizontalGradient(
                listOf(
                  start,
                  lerp(start, palette.teal, 0.55f),
                  Color.White.copy(alpha = if (isDark) 0.90f else 0.95f)
                )
              )
            }
            val trackBgColor = if (isDark) {
              Color.White.copy(alpha = 0.14f)
            } else {
              Color.Black.copy(alpha = 0.10f)
            }
            Canvas(
              modifier = Modifier
                .fillMaxWidth()
                .height(2.2.dp)
            ) {
              val r = size.height * 0.5f
              drawRoundRect(
                color = trackBgColor,
                cornerRadius = CornerRadius(r, r)
              )
              if (durationMs > 0L && (playbackState.hasAudioStarted || playbackState.currentPositionMs > 0L)) {
                val frac = (positionMsProvider().toFloat() / durationMs).coerceIn(0f, 1f)
                if (frac > 0f) {
                  val fillWidth = (size.width * frac).coerceAtLeast(size.height)
                  drawRoundRect(
                    brush = progressBrush,
                    size = Size(width = fillWidth, height = size.height),
                    cornerRadius = CornerRadius(r, r)
                  )
                }
              }
            }
          }
        }

        AnimatedVisibility(
          visible = isVoiceActivelyListening,
          enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.7f),
          exit = fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.7f)
        ) {
          val voiceIndicatorDescription = "Voice recognition is actively listening for commands"
          Box(
            modifier = Modifier
              .size(20.dp)
              .semantics { contentDescription = voiceIndicatorDescription }
              .testTag("mini_player_voice_glow_indicator"),
            contentAlignment = Alignment.Center
          ) {
            Canvas(modifier = Modifier.size(20.dp)) {
              val center = Offset(size.width / 2f, size.height / 2f)
              val haloRadius = (size.minDimension * 0.36f) + (size.minDimension * 0.14f) * pulseProgress
              val haloAlpha = 0.28f + 0.34f * pulseProgress
              drawCircle(
                brush = Brush.radialGradient(
                  colors = listOf(
                    glowColor.copy(alpha = haloAlpha),
                    glowColor.copy(alpha = haloAlpha * 0.25f),
                    Color.Transparent
                  ),
                  center = center,
                  radius = haloRadius
                ),
                radius = haloRadius,
                center = center
              )

              val coreRadius = (2.7f + 0.9f * pulseProgress).dp.toPx()
              val coreAlpha = 0.78f + 0.22f * pulseProgress
              drawCircle(
                color = glowColor.copy(alpha = coreAlpha),
                radius = coreRadius,
                center = center
              )
              drawCircle(
                color = Color.White.copy(alpha = 0.45f + 0.40f * pulseProgress),
                radius = coreRadius * 0.42f,
                center = center
              )
            }
          }
        }

        // Play / Pause Liquid Glass Orb button (48.dp minimum touch target)
        val isWaitingForBuffer = shouldShowPlayButtonBufferSpinner(
          isBuffering = playbackState.isBuffering,
          isPlaying = playbackState.isPlaying,
          hasAudioStarted = playbackState.hasAudioStarted,
          currentPositionMs = playbackState.currentPositionMs,
          isLocalOfflineTrack = currentTrack != null && !currentTrack.isRemoteAudio,
          isAudioSounding = playbackState.isAudioSounding
        )
        var showPlayButtonProgress by remember { mutableStateOf(false) }
        LaunchedEffect(isWaitingForBuffer, currentTrack?.id) {
          if (isWaitingForBuffer) {
            showPlayButtonProgress = false
            delay(280L)
            showPlayButtonProgress = true
          } else {
            showPlayButtonProgress = false
          }
        }
        val playOrbTop = lerp(palette.accent, Color.White, 0.24f)
        val playOrbBottom = lerp(palette.accent, Color.Black, 0.14f)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(CircleShape)
            .background(
              brush = Brush.verticalGradient(
                listOf(
                  playOrbTop.copy(alpha = 0.92f),
                  playOrbBottom.copy(alpha = 0.96f)
                )
              )
            )
            .border(
              width = 0.9.dp,
              brush = Brush.verticalGradient(
                listOf(
                  Color.White.copy(alpha = 0.68f),
                  Color.White.copy(alpha = 0.18f)
                )
              ),
              shape = CircleShape
            )
            .interactiveTap(
              focusShape = CircleShape,
              onClick = {
                if (hasTracks || currentTrack != null) {
                  onTogglePlayPause()
                } else {
                  onEmptyLibraryAction()
                }
              }
            )
            .testTag("mini_play_pause_button"),
          contentAlignment = Alignment.Center
        ) {
          if (isWaitingForBuffer && showPlayButtonProgress) {
            CircularProgressIndicator(
              color = palette.onAccent,
              trackColor = palette.onAccent.copy(alpha = 0.22f),
              strokeWidth = 1.8.dp,
              modifier = Modifier
                .matchParentSize()
                .padding(2.dp)
                .testTag("mini_play_buffering_line")
            )
          }
          Icon(
            imageVector = if (playbackState.isPlaying) AppIcons.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
            tint = palette.onAccent,
            modifier = Modifier.size(23.dp)
          )
        }

        // Skip Next glass icon button (48.dp touch target)
        IconButton(
          onClick = onNext,
          enabled = hasTracks || currentTrack != null,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("mini_next_button")
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(
                if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
              )
              .border(
                width = 0.75.dp,
                color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.50f),
                shape = CircleShape
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = AppIcons.SkipNext,
              contentDescription = "Next track",
              tint = if (hasTracks || currentTrack != null) primaryTextColor else secondaryTextColor.copy(alpha = 0.45f),
              modifier = Modifier.size(21.dp)
            )
          }
        }
      }
    }
  }
}
