package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberArtworkAmbientColor
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import kotlinx.coroutines.delay

@Composable
fun MiniPlayerBar(
  currentTrack: Track?,
  hasTracks: Boolean,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long = { playbackState.currentPositionMs },
  voiceState: VoiceUiState = VoiceUiState(),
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
            change.consume()
            started = true
            onSheetDragStart()
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            onSheetDragDelta(overSlop)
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

    // Floating Apple-style Liquid Glass pill container
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 580.dp)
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
                val alpha = (if (isDark) 0.14f else 0.07f) * (1.15f - frac * 0.65f)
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
      // Layer 1: Soft-blurred translucent glass frost & internal optical refraction caustics
      Box(
        modifier = Modifier
          .matchParentSize()
          .blur(20.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
          .drawBehind {
            // Base frosted translucent fill
            val frostTop = if (isDark) {
              Color(0xFF202634).copy(alpha = 0.52f)
            } else {
              Color.White.copy(alpha = 0.62f)
            }
            val frostMid = if (isDark) {
              Color(0xFF141824).copy(alpha = 0.44f)
            } else {
              Color(0xFFF3F6FB).copy(alpha = 0.46f)
            }
            val frostBottom = if (isDark) {
              Color(0xFF1A202D).copy(alpha = 0.56f)
            } else {
              Color(0xFFEAF0F8).copy(alpha = 0.58f)
            }
            drawRect(
              brush = Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to frostTop,
                  0.52f to frostMid,
                  1.0f to frostBottom
                )
              )
            )

            // Left artwork refractive caustic bloom
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  refractedTint.copy(alpha = if (isDark) 0.34f else 0.24f),
                  refractedTint.copy(alpha = if (isDark) 0.12f else 0.08f),
                  Color.Transparent
                ),
                center = Offset(34.dp.toPx(), size.height * 0.50f),
                radius = size.height * 1.75f
              ),
              radius = size.height * 1.75f,
              center = Offset(34.dp.toPx(), size.height * 0.50f)
            )

            // Right cool cyan/teal optical refraction counter-caustic
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  palette.teal.copy(alpha = if (isDark) 0.22f else 0.16f),
                  Color.Transparent
                ),
                center = Offset(size.width * 0.86f, size.height * 0.68f),
                radius = size.height * 1.5f
              ),
              radius = size.height * 1.5f,
              center = Offset(size.width * 0.86f, size.height * 0.68f)
            )

            // Upper-center convex lens light pool
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (isDark) 0.20f else 0.48f),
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

      // Layer 2: Crisp optical surface sheen, subtle chromatic aberration dispersion & top specular edge
      Canvas(modifier = Modifier.matchParentSize()) {
        val pillRadius = size.height * 0.5f
        val corner = CornerRadius(pillRadius, pillRadius)

        // Convex liquid glass vertical surface sheen (bright top meniscus -> clear core -> soft lower bounce)
        drawRoundRect(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to Color.White.copy(alpha = if (isDark) 0.20f else 0.46f),
              0.24f to Color.White.copy(alpha = if (isDark) 0.07f else 0.18f),
              0.55f to Color.Transparent,
              0.84f to Color.Transparent,
              1.0f to Color.White.copy(alpha = if (isDark) 0.08f else 0.22f)
            )
          ),
          cornerRadius = corner
        )

        // Subtle chromatic aberration / prismatic glass edge dispersion
        val strokeThin = 0.9.dp.toPx()
        val insetShift = 0.75.dp.toPx()
        // Cool cyan/ice-blue dispersion along upper-left glass rim
        drawRoundRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color(0xFF7DD3FC).copy(alpha = if (isDark) 0.28f else 0.32f),
              Color(0xFFA5F3FC).copy(alpha = if (isDark) 0.12f else 0.16f),
              Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width * 0.75f, size.height)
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
              Color(0xFFC084FC).copy(alpha = if (isDark) 0.14f else 0.16f),
              Color(0xFFF472B6).copy(alpha = if (isDark) 0.22f else 0.24f)
            ),
            start = Offset(size.width * 0.25f, 0f),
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
              0.0f to borderVoiceBoost.copy(alpha = if (isDark) 0.44f else 0.82f),
              0.38f to Color.White.copy(alpha = if (isDark) 0.16f else 0.36f),
              0.72f to Color.White.copy(alpha = if (isDark) 0.10f else 0.24f),
              1.0f to Color.White.copy(alpha = if (isDark) 0.24f else 0.52f)
            )
          ),
          topLeft = Offset(strokeThin * 0.5f, strokeThin * 0.5f),
          size = Size(size.width - strokeThin, size.height - strokeThin),
          cornerRadius = CornerRadius(pillRadius - strokeThin * 0.5f, pillRadius - strokeThin * 0.5f),
          style = Stroke(width = strokeThin)
        )

        // Soft white specular highlight along the top edge & curved pill shoulders
        val topSpecInset = 1.15.dp.toPx()
        val specStroke = 1.35.dp.toPx()
        drawRoundRect(
          brush = Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to Color.White.copy(alpha = if (isDark) 0.82f else 0.98f),
              0.18f to Color.White.copy(alpha = if (isDark) 0.26f else 0.46f),
              0.42f to Color.Transparent,
              0.88f to Color.Transparent,
              1.0f to Color.White.copy(alpha = if (isDark) 0.18f else 0.38f)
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
              0.22f to Color.White.copy(alpha = if (isDark) 0.55f else 0.78f),
              0.50f to Color.White.copy(alpha = if (isDark) 0.78f else 0.95f),
              0.78f to Color.White.copy(alpha = if (isDark) 0.55f else 0.78f),
              1.0f to Color.Transparent
            ),
            startX = crestStart,
            endX = crestEnd
          ),
          start = Offset(crestStart, 1.3.dp.toPx()),
          end = Offset(crestEnd, 1.3.dp.toPx()),
          strokeWidth = 1.25.dp.toPx(),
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
          val allowArtworkLoad = playbackState.hasAudioStarted ||
            playbackState.isPlaying ||
            playbackState.currentPositionMs > 0L ||
            (!playbackState.isBuffering && !isRemoteArt)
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

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = currentTrack?.title ?: if (hasTracks) "Ready to play" else "No songs loaded",
              fontFamily = PlusJakartaFontFamily,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = primaryTextColor,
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
              fontSize = 12.sp,
              color = secondaryTextColor,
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
          isLocalOfflineTrack = currentTrack != null && !currentTrack.isRemoteAudio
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
