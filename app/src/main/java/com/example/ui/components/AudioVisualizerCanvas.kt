package com.example.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.VisualizerSettings
import com.example.model.VisualizerStyle
import com.example.player.SpectrumFrame
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders all 8 real-time Audio Visualizer styles behind the Full-Screen Now Playing drawer,
 * matching the flagship Web Audio HTML canvas implementation (glow bloom, sparkles, secondary waves,
 * reflections, and continuous monotonic animation time).
 */
@Composable
fun AudioVisualizerCanvas(
  spectrum: SpectrumFrame = SpectrumFrame(),
  settings: VisualizerSettings,
  isPlaying: Boolean,
  isLyricsMode: Boolean,
  discCenterOffset: Offset?,
  discRadiusPx: Float,
  modifier: Modifier = Modifier,
  spectrumProvider: () -> SpectrumFrame = { spectrum }
) {
  if (!settings.enabled) return
  val palette = LocalPlayerPalette.current
  val c1 = if (settings.matchThemeColors) palette.accent else Color(settings.color1Hex)
  val c2 = if (settings.matchThemeColors) palette.teal else Color(settings.color2Hex)

  val isRadialMode = settings.style == VisualizerStyle.NEBULA_WAVE ||
    settings.style == VisualizerStyle.AURORA

  val currentSpectrumProvider by rememberUpdatedState(spectrumProvider)
  var tNow by remember { mutableFloatStateOf(0f) }
  var frameTick by remember { mutableIntStateOf(0) }
  val shockwaveAges = remember { FloatArray(4) { -1f } }
  val shockwaveStrengths = remember { FloatArray(4) { 0f } }
  val nebulaLayerPaths = remember { List(3) { Path() } }
  val nebulaEchoPath = remember { Path() }
  val nebulaCrestPath = remember { Path() }
  val nebulaFillPath = remember { Path() }
  val auroraRibbonPath = remember { Path() }
  val brushCache = remember(c1, c2) { VisualizerBrushCache(c1, c2) }

  LaunchedEffect(settings.enabled, isPlaying, isLyricsMode, isRadialMode, settings.style) {
    if (!settings.enabled) return@LaunchedEffect
    if (!isPlaying) {
      shockwaveAges.fill(-1f)
      return@LaunchedEffect
    }
    val startMs = withInfiniteAnimationFrameMillis { it }
    var prevSec = 0f
    var lastTriggeredImpulse = 0f
    var lastTriggerSec = -1f
    var nextShockIdx = 0
    while (isActive) {
      withInfiniteAnimationFrameMillis { frameMs ->
        val curSec = (frameMs - startMs) / 1000f
        val dt = (curSec - prevSec).coerceIn(0f, 0.05f)
        prevSec = curSec
        tNow = curSec

        if (isPlaying && settings.style == VisualizerStyle.NEBULA_WAVE) {
          val liveSpec = currentSpectrumProvider()
          val imp = liveSpec.bassImpulse
          val bp = liveSpec.bassPeak
          val risingEdge = imp > 0.24f && (imp - lastTriggeredImpulse) > 0.09f && (curSec - lastTriggerSec) > 0.16f
          val heavySubHold = bp > 0.78f && (curSec - lastTriggerSec) > 0.30f
          if (risingEdge || heavySubHold) {
            shockwaveAges[nextShockIdx] = 0f
            shockwaveStrengths[nextShockIdx] = max(imp, bp * 0.9f).coerceIn(0.45f, 1.0f)
            nextShockIdx = (nextShockIdx + 1) % shockwaveAges.size
            lastTriggerSec = curSec
          }
          lastTriggeredImpulse = imp

          for (i in shockwaveAges.indices) {
            val age = shockwaveAges[i]
            if (age >= 0f) {
              val nextAge = age + dt * 1.15f
              shockwaveAges[i] = if (nextAge >= 1f) -1f else nextAge
            }
          }
        }
        frameTick++
      }
    }
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    val spectrum = currentSpectrumProvider()
    val w = size.width
    val h = size.height
    val widthFrac = (settings.widthPercent / 100f).coerceIn(0.2f, 1f)
    val heightScale = (settings.heightPercent / 100f).coerceIn(0.2f, 2f)
    val bins = spectrum.bins
    val binCount = bins.size
    val twoPi = (2.0 * PI).toFloat()
    val halfPi = (PI / 2.0).toFloat()

    val cx = discCenterOffset?.x ?: (w * 0.5f)
    val cy = discCenterOffset?.y ?: (h * 0.36f)
    val baseRadius = if (discRadiusPx > 10f) discRadiusPx + 4f * density else min(w, h) * 0.24f

    // Idle / paused resting halo
    if (!isPlaying) {
      if (isRadialMode && !isLyricsMode) {
        val glowRadius = (baseRadius + 18f * density).coerceAtLeast(10f)
        drawCircle(
          brush = brushCache.idleHalo(cx, cy, glowRadius),
          radius = glowRadius,
          center = Offset(cx, cy)
        )

        val count = 64
        val strokeW = max(1.5f * density, widthFrac * 3.2f * density)
        for (i in 0 until count) {
          val angle = (i.toFloat() / count) * twoPi - halfPi + tNow * 0.15f
          val idlePulse = (sin(i * 0.55f + tNow * 1.2f) * 0.5f + 0.5f) * 7f * density * heightScale
          val r1 = baseRadius + 2f * density
          val r2 = r1 + 3f * density + idlePulse
          drawLine(
            color = (if (i % 2 == 0) c1 else c2).copy(alpha = 0.32f),
            start = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
            end = Offset(cx + cos(angle) * r2, cy + sin(angle) * r2),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
          )
        }
      }
      return@Canvas
    }

    val radialBudget = if (discRadiusPx > 10f) {
      min(min(w, h) * 0.20f, discRadiusPx * 0.72f)
    } else {
      min(w, h) * 0.20f
    }
    val maxRay = radialBudget * heightScale
    val sweepBrush = brushCache.sweep(w, h)

    when (settings.style) {
      /* ========== NEBULA WAVE (Bass-Reactive Cosmic Plasma + Shockwaves) ========== */
      VisualizerStyle.NEBULA_WAVE -> {
        @Suppress("UNUSED_VARIABLE")
        val tickRead = frameTick
        val bassPeak = (spectrum.bassPeak * heightScale).coerceIn(0f, 1.5f)
        val bassImpulse = (spectrum.bassImpulse * heightScale).coerceIn(0f, 1.35f)
        val bassSurge = (bassPeak * 0.72f + bassImpulse * 0.45f).coerceIn(0f, 1.6f)

        if (!isLyricsMode) {
          // DISC MODE: Radial Cosmic Halo + 3 Plasma Rings + Expanding Bass Shockwaves + Stardust Burst
          val bloomR = (baseRadius + maxRay * (1.15f + bassSurge * 0.55f)).coerceAtLeast(12f)
          drawCircle(
            brush = Brush.radialGradient(
              colorStops = arrayOf(
                0.0f to c1.copy(alpha = (0.28f + bassSurge * 0.24f).coerceAtMost(0.62f)),
                0.42f to c2.copy(alpha = (0.18f + bassPeak * 0.18f).coerceAtMost(0.45f)),
                0.78f to c1.copy(alpha = (0.07f + bassImpulse * 0.12f).coerceAtMost(0.24f)),
                1.0f to Color.Transparent
              ),
              center = Offset(cx, cy),
              radius = bloomR
            ),
            radius = bloomR,
            center = Offset(cx, cy)
          )

          // Expanding low-frequency shockwave rings
          for (sIdx in shockwaveAges.indices) {
            val age = shockwaveAges[sIdx]
            if (age < 0f) continue
            val strength = shockwaveStrengths[sIdx]
            val easeOut = 1f - (1f - age) * (1f - age)
            val ringR = baseRadius + 4f * density + easeOut * maxRay * (1.55f + 0.35f * strength)
            val fade = (1f - age) * (1f - age)
            val ringColor = if (sIdx % 2 == 0) c2 else c1
            val strokeW = max(1.4f * density, (4.2f - age * 2.6f) * density * widthFrac)
            drawCircle(
              color = ringColor.copy(alpha = (fade * 0.28f * strength).coerceIn(0f, 0.45f)),
              radius = ringR,
              center = Offset(cx, cy),
              style = Stroke(width = strokeW * 2.8f)
            )
            drawCircle(
              color = ringColor.copy(alpha = (fade * 0.85f * strength).coerceIn(0f, 0.92f)),
              radius = ringR,
              center = Offset(cx, cy),
              style = Stroke(width = strokeW)
            )
          }

          // 3 layered orbiting cosmic plasma rings reacting to sub-bass + spectrum
          val pts = 128
          val halfPts = pts / 2
          for (layer in 0 until 3) {
            val layerPath = nebulaLayerPaths[layer].apply { reset() }
            val layerSpeed = (0.22f + layer * 0.13f) * (if (layer % 2 == 0) 1f else -1f)
            val layerBaseGain = 0.55f + layer * 0.24f
            val freqHarmonic = 3 + layer * 2
            for (i in 0..pts) {
              val idx = i % pts
              val sym = if (idx < halfPts) idx else (pts - 1 - idx)
              val binIdx = ((sym.toFloat() / halfPts) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
              val binAmp = (bins[binIdx] * heightScale).coerceIn(0f, 1.45f)
              val angle = (idx.toFloat() / pts) * twoPi - halfPi
              val plasmaRipple = sin(angle * freqHarmonic + tNow * (2.1f + layer * 0.7f)) *
                (0.18f + bassSurge * 0.45f)
              val waveLift = max(0f, binAmp * 0.65f + bassSurge * 0.42f + plasmaRipple)
              val r = baseRadius + (4f + layer * 5f) * density + waveLift * maxRay * layerBaseGain
              val px = cx + cos(angle + tNow * layerSpeed * 0.25f) * r
              val py = cy + sin(angle + tNow * layerSpeed * 0.25f) * r
              if (i == 0) layerPath.moveTo(px, py) else layerPath.lineTo(px, py)
            }
            layerPath.close()

            if (layer == 2) {
              drawPath(
                path = layerPath,
                brush = Brush.radialGradient(
                  colorStops = arrayOf(
                    0.46f to c1.copy(alpha = (0.10f + bassPeak * 0.12f).coerceAtMost(0.32f)),
                    0.80f to c2.copy(alpha = (0.16f + bassImpulse * 0.14f).coerceAtMost(0.38f)),
                    1.0f to Color.Transparent
                  ),
                  center = Offset(cx, cy),
                  radius = (baseRadius + maxRay * 1.35f).coerceAtLeast(12f)
                )
              )
            }

            val ringStroke = max(1.4f * density, (3.4f - layer * 0.65f) * density * widthFrac)
            val ringAlpha = (0.86f - layer * 0.18f + bassImpulse * 0.14f).coerceIn(0.25f, 1f)
            val ringColor = when (layer) {
              0 -> c2
              1 -> c1
              else -> Color.White.copy(alpha = 0.85f)
            }
            drawPath(
              path = layerPath,
              brush = sweepBrush,
              alpha = ringAlpha * 0.28f,
              style = Stroke(width = ringStroke * 2.6f, cap = StrokeCap.Round)
            )
            drawPath(
              path = layerPath,
              color = ringColor.copy(alpha = ringAlpha),
              style = Stroke(width = ringStroke, cap = StrokeCap.Round)
            )
          }

          // Reactive Stardust Burst particles orbiting outward on bass peaks
          val dustCount = 36
          val dustHalf = dustCount / 2
          for (d in 0 until dustCount) {
            val sym = if (d < dustHalf) d else (dustCount - 1 - d)
            val binIdx = ((sym.toFloat() / (dustHalf - 1).coerceAtLeast(1)) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
            val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.35f)
            val burst = (amp * 0.55f + bassSurge * 0.68f).coerceIn(0f, 1.5f)
            if (burst < 0.16f) continue
            val angle = (d.toFloat() / dustCount) * twoPi + tNow * (0.28f + (sym % 4) * 0.09f)
            val r = baseRadius + 8f * density + burst * maxRay * 1.18f + sin(tNow * 2.6f + d) * 3.5f * density
            val sx = cx + cos(angle) * r
            val sy = cy + sin(angle) * r
            val dotR = (1.1f + burst * 2.4f) * density * widthFrac
            val col = if (d % 2 == 0) c2 else c1
            drawCircle(
              color = col.copy(alpha = (0.22f + bassImpulse * 0.16f).coerceAtMost(0.45f)),
              radius = dotR * 2.2f,
              center = Offset(sx, sy)
            )
            drawCircle(
              color = col.copy(alpha = (0.58f + burst * 0.36f).coerceAtMost(1f)),
              radius = dotR,
              center = Offset(sx, sy)
            )
          }
        } else {
          // LYRICS MODE: Full-width layered cosmic plasma wave horizon + vertical shockwave ripples + stardust
          val drawW = w * widthFrac
          val startX = (w - drawW) * 0.5f
          val midY = h * 0.56f
          val ampScale = h * 0.19f * heightScale * (0.70f + bassSurge * 0.68f)

          // Soft wide horizon nebula glow
          val bandH = (ampScale * 1.65f).coerceAtLeast(24f * density)
          drawRect(
            brush = Brush.verticalGradient(
              colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.5f to c1.copy(alpha = (0.14f + bassSurge * 0.14f).coerceAtMost(0.32f)),
                1.0f to Color.Transparent
              ),
              startY = midY - bandH,
              endY = midY + bandH
            ),
            topLeft = Offset(startX, midY - bandH),
            size = Size(drawW, bandH * 2f)
          )

          // Horizontal shockwave wave-echo ripples driven by bass peaks
          for (sIdx in shockwaveAges.indices) {
            val age = shockwaveAges[sIdx]
            if (age < 0f) continue
            val strength = shockwaveStrengths[sIdx]
            val fade = (1f - age) * (1f - age)
            val ySpread = age * h * 0.24f * heightScale * (0.75f + 0.45f * strength)
            val rippleColor = if (sIdx % 2 == 0) c2 else c1
            val rippleStroke = max(1.2f * density, (2.8f - age * 1.8f) * density)
            for (dir in intArrayOf(-1, 1)) {
              val echoPath = nebulaEchoPath.apply { reset() }
              val segs = 48
              val sliceW = drawW / segs
              for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val px = startX + i * sliceW
                val env = sin(frac * PI.toFloat())
                val py = midY + dir * ySpread * env +
                  sin(frac * 10f + tNow * 4f * dir) * 5f * density * fade
                if (i == 0) echoPath.moveTo(px, py) else echoPath.lineTo(px, py)
              }
              drawPath(
                path = echoPath,
                color = rippleColor.copy(alpha = (fade * 0.52f * strength).coerceIn(0f, 0.72f)),
                style = Stroke(width = rippleStroke, cap = StrokeCap.Round)
              )
            }
          }

          // 3 layered organic cosmic plasma waves across full width
          val wavePts = 64
          val waveArr = spectrum.wave
          val sliceW = drawW / (wavePts - 1).coerceAtLeast(1)
          for (layer in 0 until 3) {
            val crestPath = nebulaCrestPath.apply { reset() }
            val fillPath = nebulaFillPath.apply { reset() }
            val layerScale = 1.0f - layer * 0.26f
            val freqMult = 2.6f + layer * 1.4f
            val phaseSpeed = (1.8f + layer * 0.9f) * (if (layer % 2 == 0) 1f else -1f)

            for (i in 0 until wavePts) {
              val frac = i.toFloat() / (wavePts - 1)
              val edgeFade = sin(frac * PI.toFloat())
              val binIdx = (frac * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
              val specAmp = bins[binIdx] * 0.55f
              val audioWave = waveArr[i.coerceIn(0, waveArr.size - 1)]
              val plasma = sin(frac * twoPi * freqMult + tNow * phaseSpeed) * (0.28f + bassPeak * 0.48f)
              val yOffset = (audioWave * 0.75f + plasma + specAmp * (if (layer % 2 == 0) 0.45f else -0.40f)) *
                ampScale * layerScale * edgeFade
              val px = startX + i * sliceW
              val py = midY + yOffset
              if (i == 0) {
                crestPath.moveTo(px, py)
                fillPath.moveTo(startX, midY)
                fillPath.lineTo(px, py)
              } else {
                crestPath.lineTo(px, py)
                fillPath.lineTo(px, py)
              }
            }
            fillPath.lineTo(startX + drawW, midY)
            fillPath.close()

            if (layer == 0) {
              drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                  colorStops = arrayOf(
                    0.0f to c1.copy(alpha = 0.22f),
                    0.5f to c2.copy(alpha = 0.12f),
                    1.0f to c1.copy(alpha = 0.22f)
                  ),
                  startY = midY - ampScale,
                  endY = midY + ampScale
                )
              )
            }

            val strokeW = max(1.3f * density, (3.4f - layer * 0.8f) * density * widthFrac)
            val strokeColor = if (layer == 0) c1 else if (layer == 1) c2 else Color.White.copy(alpha = 0.75f)
            drawPath(
              path = crestPath,
              brush = sweepBrush,
              alpha = (0.22f - layer * 0.05f).coerceAtLeast(0.08f),
              style = Stroke(width = strokeW * 2.5f, cap = StrokeCap.Round)
            )
            drawPath(
              path = crestPath,
              color = strokeColor.copy(alpha = (0.85f - layer * 0.20f).coerceIn(0.3f, 0.95f)),
              style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
          }

          // Stardust particles bursting vertically along the horizon on bass peaks
          val starCount = 28
          for (s in 0 until starCount) {
            val frac = (s + 0.5f) / starCount
            val binIdx = (frac * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
            val burst = (bins[binIdx] * 0.5f + bassSurge * 0.65f).coerceIn(0f, 1.4f)
            if (burst < 0.20f) continue
            val dir = if (s % 2 == 0) -1f else 1f
            val px = startX + frac * drawW + sin(tNow * 1.4f + s) * 8f * density
            val py = midY + dir * (12f * density + burst * ampScale * 0.95f)
            val r = (1.1f + burst * 2.0f) * density * widthFrac
            val col = if (s % 2 == 0) c2 else c1
            drawCircle(
              color = col.copy(alpha = 0.20f),
              radius = r * 2.2f,
              center = Offset(px, py)
            )
            drawCircle(
              color = col.copy(alpha = (0.50f + burst * 0.35f).coerceAtMost(0.92f)),
              radius = r,
              center = Offset(px, py)
            )
          }
        }
      }

      /* ========== AURORA BLOOM (flagship) ========== */
      VisualizerStyle.AURORA -> {
        val count = 96
        val half = count / 2
        val rot = tNow * 0.22f

        // Deep ambient bloom behind the cover
        val bloomR = (baseRadius + maxRay * (0.95f + spectrum.bassEnergy * 0.38f)).coerceAtLeast(10f)
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0.0f to c1.copy(alpha = (0.24f + spectrum.bassEnergy * 0.20f).coerceAtMost(0.58f)),
              0.48f to c2.copy(alpha = (0.14f + spectrum.midEnergy * 0.12f).coerceAtMost(0.35f)),
              1.0f to Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = bloomR
          ),
          radius = bloomR,
          center = Offset(cx, cy)
        )

        // Soft filled aurora band (outer ribbon)
        val ribbonPath = auroraRibbonPath.apply { reset() }
        for (i in 0..count) {
          val idx = i % count
          val sym = if (idx < half) idx else (count - 1 - idx)
          val binIdx = ((sym.toFloat() / half) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
          val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.5f)
          val angle = (idx.toFloat() / count) * twoPi - halfPi + rot
          val r = baseRadius + 6f * density + amp * maxRay * 0.92f
          val px = cx + cos(angle) * r
          val py = cy + sin(angle) * r
          if (i == 0) ribbonPath.moveTo(px, py) else ribbonPath.lineTo(px, py)
        }
        ribbonPath.close()
        val ribbonRadius = (baseRadius + maxRay).coerceAtLeast(10f)
        drawPath(
          path = ribbonPath,
          brush = brushCache.auroraRibbon(cx, cy, ribbonRadius)
        )

        // Outer neon stroke + soft bloom halo
        val outerStrokeW = max(2f * density, widthFrac * 3.6f * density)
        drawPath(
          path = ribbonPath,
          brush = sweepBrush,
          alpha = 0.26f,
          style = Stroke(width = outerStrokeW * 2.8f, cap = StrokeCap.Round)
        )
        drawPath(
          path = ribbonPath,
          brush = sweepBrush,
          alpha = 0.88f,
          style = Stroke(width = outerStrokeW, cap = StrokeCap.Round)
        )

        // Spectrum rays (shorter, denser) under the aurora band
        val rayStrokeW = max(1.6f * density, widthFrac * 2.8f * density)
        for (i in 0 until count) {
          val sym = if (i < half) i else (count - 1 - i)
          val binIdx = ((sym.toFloat() / half) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
          val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.45f)
          val angle = (i.toFloat() / count) * twoPi - halfPi + rot * 0.6f
          val r1 = baseRadius + 1f * density
          val r2 = r1 + max(3f * density, amp * maxRay * 0.72f)
          drawLine(
            color = (if (i % 2 == 0) c1 else c2).copy(alpha = (0.55f + amp * 0.35f).coerceIn(0f, 1f)),
            start = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
            end = Offset(cx + cos(angle) * r2, cy + sin(angle) * r2),
            strokeWidth = rayStrokeW,
            cap = StrokeCap.Round
          )
        }

        // Orbiting sparkles symmetrically mirrored across both left and right sides
        val sparkleCount = 28
        val sparkleHalf = sparkleCount / 2
        for (s in 0 until sparkleCount) {
          val sym = if (s < sparkleHalf) s else (sparkleCount - 1 - s)
          val binIdx = ((sym.toFloat() / (sparkleHalf - 1).coerceAtLeast(1)) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
          val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.4f)
          if (amp < 0.14f) continue
          val angle = (s.toFloat() / sparkleCount) * twoPi + tNow * (0.4f + (sym % 5) * 0.08f)
          val r = baseRadius + 10f * density + amp * maxRay * 1.05f + sin(tNow * 2f + s) * 4f * density
          val sx = cx + cos(angle) * r
          val sy = cy + sin(angle) * r
          val dotRadius = (1.3f + amp * 2.8f) * density * widthFrac
          val col = if (s % 2 == 0) c2 else c1
          drawCircle(
            color = col.copy(alpha = 0.24f),
            radius = dotRadius * 2.1f,
            center = Offset(sx, sy)
          )
          drawCircle(
            color = col.copy(alpha = (0.58f + amp * 0.40f).coerceAtMost(1f)),
            radius = dotRadius,
            center = Offset(sx, sy)
          )
        }
      }

      /* ========== BOTTOM FREQUENCY BARS ========== */
      VisualizerStyle.BARS -> {
        val drawW = w * widthFrac
        val startX = (w - drawW) * 0.5f
        val count = 48
        val step = drawW / count
        val barW = max(2f * density, step * 0.62f)
        val maxBarH = h * 0.52f
        val corner = CornerRadius(min(barW * 0.5f, 5f * density), min(barW * 0.5f, 5f * density))
        val barBrush = brushCache.barsGradient(h - maxBarH, h)

        for (i in 0 until count) {
          val binIdx = ((i.toFloat() / (count - 1).coerceAtLeast(1)) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
          val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.4f)
          val barH = max(3f * density, amp * maxBarH)
          val x = startX + i * step + (step - barW) * 0.5f
          val y = h - barH

          // Main bar
          drawRoundRect(
            brush = barBrush,
            topLeft = Offset(x, y),
            size = Size(barW, barH),
            cornerRadius = corner,
            alpha = 0.78f
          )

          // Peak cap
          if (amp > 0.15f) {
            drawRect(
              color = Color.White.copy(alpha = 0.62f),
              topLeft = Offset(x, y),
              size = Size(barW, max(1.5f * density, 2.2f * density))
            )
          }
        }
      }

      /* ========== CENTER MIRROR WAVE ========== */
      VisualizerStyle.MIRROR -> {
        val drawW = w * widthFrac
        val startX = (w - drawW) * 0.5f
        val count = 48
        val step = drawW / count
        val barW = max(2f * density, step * 0.6f)
        val midY = h * 0.45f
        val maxHalfH = h * 0.29f
        val corner = CornerRadius(min(barW * 0.5f, 5f * density), min(barW * 0.5f, 5f * density))

        // Soft center glow line
        drawLine(
          brush = brushCache.mirrorCenterLine(startX, startX + drawW),
          start = Offset(startX, midY),
          end = Offset(startX + drawW, midY),
          strokeWidth = 1.5f * density
        )

        val mirrorBrush = brushCache.mirrorBarGradient(midY - maxHalfH, midY + maxHalfH)
        for (i in 0 until count) {
          val binIdx = ((i.toFloat() / (count - 1).coerceAtLeast(1)) * (binCount - 1)).toInt().coerceIn(0, binCount - 1)
          val amp = (bins[binIdx] * heightScale).coerceIn(0f, 1.4f)
          val halfH = max(2f * density, amp * maxHalfH)
          val x = startX + i * step + (step - barW) * 0.5f
          drawRoundRect(
            brush = mirrorBrush,
            topLeft = Offset(x, midY - halfH),
            size = Size(barW, halfH * 2f),
            cornerRadius = corner,
            alpha = (0.58f + amp * 0.22f).coerceAtMost(0.92f)
          )
        }
      }

    }
  }
}

private class VisualizerBrushCache(
  private val c1: Color,
  private val c2: Color
) {
  private var sweepW = -1f
  private var sweepH = -1f
  private var sweepBrush: Brush? = null

  private var idleCx = -1f
  private var idleCy = -1f
  private var idleR = -1f
  private var idleBrush: Brush? = null

  private var auroraCx = -1f
  private var auroraCy = -1f
  private var auroraR = -1f
  private var auroraBrush: Brush? = null

  private var barsTop = -1f
  private var barsBottom = -1f
  private var barsBrush: Brush? = null

  private var lineStartX = -1f
  private var lineEndX = -1f
  private var lineBrush: Brush? = null

  private var mirrorTop = -1f
  private var mirrorBottom = -1f
  private var mirrorBrush: Brush? = null

  fun sweep(w: Float, h: Float): Brush {
    val existing = sweepBrush
    if (existing != null && sweepW == w && sweepH == h) return existing
    sweepW = w
    sweepH = h
    return Brush.linearGradient(
      colors = listOf(c1, c2),
      start = Offset(0f, h),
      end = Offset(w, 0f)
    ).also { sweepBrush = it }
  }

  fun idleHalo(cx: Float, cy: Float, r: Float): Brush {
    val existing = idleBrush
    if (existing != null && idleCx == cx && idleCy == cy && idleR == r) return existing
    idleCx = cx
    idleCy = cy
    idleR = r
    return Brush.radialGradient(
      colorStops = arrayOf(
        0.72f to c1.copy(alpha = 0.14f),
        1.0f to Color.Transparent
      ),
      center = Offset(cx, cy),
      radius = r
    ).also { idleBrush = it }
  }

  fun auroraRibbon(cx: Float, cy: Float, r: Float): Brush {
    val existing = auroraBrush
    if (existing != null && auroraCx == cx && auroraCy == cy && auroraR == r) return existing
    auroraCx = cx
    auroraCy = cy
    auroraR = r
    return Brush.radialGradient(
      colorStops = arrayOf(
        0.45f to c1.copy(alpha = 0.09f),
        0.78f to c2.copy(alpha = 0.20f),
        1.0f to c1.copy(alpha = 0.05f)
      ),
      center = Offset(cx, cy),
      radius = r
    ).also { auroraBrush = it }
  }

  fun barsGradient(startY: Float, endY: Float): Brush {
    val existing = barsBrush
    if (existing != null && barsTop == startY && barsBottom == endY) return existing
    barsTop = startY
    barsBottom = endY
    return Brush.verticalGradient(
      colorStops = arrayOf(
        0.0f to c2.copy(alpha = 0.62f),
        0.45f to c2.copy(alpha = 0.88f),
        1.0f to c1.copy(alpha = 0.95f)
      ),
      startY = startY,
      endY = endY
    ).also { barsBrush = it }
  }

  fun mirrorCenterLine(startX: Float, endX: Float): Brush {
    val existing = lineBrush
    if (existing != null && lineStartX == startX && lineEndX == endX) return existing
    lineStartX = startX
    lineEndX = endX
    return Brush.horizontalGradient(
      colors = listOf(Color.Transparent, c1.copy(alpha = 0.38f), Color.Transparent),
      startX = startX,
      endX = endX
    ).also { lineBrush = it }
  }

  fun mirrorBarGradient(startY: Float, endY: Float): Brush {
    val existing = mirrorBrush
    if (existing != null && mirrorTop == startY && mirrorBottom == endY) return existing
    mirrorTop = startY
    mirrorBottom = endY
    return Brush.verticalGradient(
      colorStops = arrayOf(
        0.0f to c2.copy(alpha = 0.85f),
        0.5f to c1.copy(alpha = 0.95f),
        1.0f to c2.copy(alpha = 0.85f)
      ),
      startY = startY,
      endY = endY
    ).also { mirrorBrush = it }
  }
}
