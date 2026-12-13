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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.icons.AppIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import com.example.player.PlaybackUiState
import com.example.ui.components.CoverArtImage
import com.example.ui.components.LocalSharedArtworkTransition
import com.example.ui.components.cleanGradientCard
import com.example.ui.components.interactiveTap
import com.example.ui.components.tvFocusHighlight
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
  shape: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
  shadowElevation: Dp = 0.dp,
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

  val baseBorder = if (currentTrack != null) {
    lerp(palette.glassBorder, ambientColor.copy(alpha = 0.42f), 0.35f)
  } else {
    palette.glassBorder
  }

  val animatedBorderColor = if (glowVisibility > 0.01f) {
    val edgeAlpha = if (isVoiceActivelyListening) 0.36f + 0.34f * pulseProgress else 0.32f
    lerp(baseBorder, glowColor.copy(alpha = edgeAlpha), glowVisibility)
  } else {
    baseBorder
  }

  val surfaceBrush = remember(palette.elevatedSurfaceTop, palette.glassCardSurface, ambientColor, currentTrack?.id) {
    val top = if (currentTrack != null) lerp(palette.elevatedSurfaceTop, ambientColor, 0.09f) else palette.elevatedSurfaceTop
    val bottom = palette.glassCardSurface
    Brush.verticalGradient(listOf(top, bottom))
  }
  val resolvedShadow = if (shadowElevation > 0.dp) shadowElevation else if (palette.isDark) 4.dp else 10.dp

  Box(
    modifier = modifier
      .fillMaxWidth()
      .cleanGradientCard(
        shape = shape,
        brush = surfaceBrush,
        borderWidth = 1.dp,
        borderColor = animatedBorderColor,
        shadowElevation = resolvedShadow,
        allowShadow = !palette.isGlassActive,
        shadowColor = palette.softShadowColor
      )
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
      .testTag("mini_player_bar")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .drawBehind {
          if (currentTrack != null) {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  ambientColor.copy(alpha = if (palette.isDark) 0.16f else 0.13f),
                  Color.Transparent
                ),
                center = Offset(38.dp.toPx(), size.height * 0.55f),
                radius = 120.dp.toPx()
              ),
              radius = 120.dp.toPx(),
              center = Offset(38.dp.toPx(), size.height * 0.55f)
            )
          }
          if (glowVisibility > 0.01f) {
            val auraAlpha = if (isVoiceActivelyListening) {
              (0.10f + 0.14f * pulseProgress) * glowVisibility
            } else {
              0.05f * glowVisibility
            }
            val auraRadius = size.width * (if (isVoiceActivelyListening) 0.34f + 0.08f * pulseProgress else 0.24f)
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  glowColor.copy(alpha = auraAlpha),
                  glowColor.copy(alpha = auraAlpha * 0.25f),
                  Color.Transparent
                ),
                center = Offset(size.width * 0.5f, 4.dp.toPx()),
                radius = auraRadius
              ),
              radius = auraRadius,
              center = Offset(size.width * 0.5f, 4.dp.toPx())
            )
          }
        }
        .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
    ) {
      // Hairline live progress bar along the top edge (draw-phase only, zero recomposition)
      val progressBrush = remember(ambientColor, palette.teal, currentTrack?.id) {
        val start = if (currentTrack != null) ambientColor else palette.accent
        Brush.horizontalGradient(listOf(start, palette.teal))
      }
      val trackBgColor = palette.border.copy(alpha = 0.35f)
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(2.5.dp)
      ) {
        drawRect(color = trackBgColor)
        if (durationMs > 0L && (playbackState.hasAudioStarted || playbackState.currentPositionMs > 0L)) {
          val frac = (positionMsProvider().toFloat() / durationMs).coerceIn(0f, 1f)
          if (frac > 0f) {
            drawRect(
              brush = progressBrush,
              size = Size(width = size.width * frac, height = size.height)
            )
          }
        }
      }

      // Subtle center pull pill (softly glows when art C voice is actively listening)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clickable {
            sharedTransition?.markMiniPlayerExpand()
            onExpandFullScreen()
          }
          .padding(top = 5.dp, bottom = 1.dp),
        contentAlignment = Alignment.Center
      ) {
        val pillColor = if (glowVisibility > 0.01f) {
          val targetPillAlpha = if (isVoiceActivelyListening) 0.52f + 0.44f * pulseProgress else 0.42f
          lerp(palette.muted.copy(alpha = 0.28f), glowColor.copy(alpha = targetPillAlpha), glowVisibility)
        } else {
          palette.muted.copy(alpha = 0.28f)
        }
        val pillWidth = if (isVoiceActivelyListening) (34f + 6f * pulseProgress).dp else 34.dp
        Box(
          modifier = Modifier
            .width(pillWidth)
            .height(3.dp)
            .clip(CircleShape)
            .background(pillColor)
        )
      }

      // Compact Single Row: Cover Art + Title/Artist + Glowing Voice Indicator + Play/Pause + Skip Next
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
            .clickable {
              sharedTransition?.markMiniPlayerExpand()
              onExpandFullScreen()
            }
            .padding(vertical = 2.dp)
            .testTag("mini_player_expand_area"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val isRemoteArt = currentTrack?.artworkPath?.let {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
          } == true
          val allowArtworkLoad = playbackState.hasAudioStarted ||
            playbackState.isPlaying ||
            playbackState.currentPositionMs > 0L ||
            (!playbackState.isBuffering && !isRemoteArt)
          val miniCornerPx = remember(density.density) { with(density) { 11.dp.toPx() } }
          val hideMiniOrigin = sharedTransition?.shouldHideMiniPlayerOrigin() == true
          Box(
            modifier = Modifier
              .size(46.dp)
              .onGloballyPositioned { coords ->
                sharedTransition?.updateMiniPlayerBounds(coords, miniCornerPx)
              }
              .graphicsLayer { alpha = if (hideMiniOrigin) 0f else 1f }
              .clip(RoundedCornerShape(11.dp))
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
              color = palette.text,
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
              color = palette.muted,
              maxLines = 1,
              modifier = Modifier.basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 1200,
                initialDelayMillis = 900,
                velocity = 36.dp
              )
            )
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
              val haloRadius = if (isVoiceActivelyListening) {
                (size.minDimension * 0.36f) + (size.minDimension * 0.14f) * pulseProgress
              } else {
                size.minDimension * 0.34f
              }
              val haloAlpha = if (isVoiceActivelyListening) {
                0.28f + 0.34f * pulseProgress
              } else {
                0.18f
              }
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

              val coreRadius = if (isVoiceActivelyListening) {
                (2.7f + 0.9f * pulseProgress).dp.toPx()
              } else {
                2.2.dp.toPx()
              }
              val coreAlpha = if (isVoiceActivelyListening) {
                0.78f + 0.22f * pulseProgress
              } else {
                0.62f
              }
              drawCircle(
                color = glowColor.copy(alpha = coreAlpha),
                radius = coreRadius,
                center = center
              )
              if (isVoiceActivelyListening) {
                drawCircle(
                  color = Color.White.copy(alpha = 0.45f + 0.40f * pulseProgress),
                  radius = coreRadius * 0.42f,
                  center = center
                )
              }
            }
          }
        }

        // Play / Pause primary circle button (48.dp touch target)
        val isWaitingForBuffer = playbackState.isBuffering && !playbackState.isPlaying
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
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(CircleShape)
            .background(palette.accent)
            .interactiveTap(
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
          if (showPlayButtonProgress) {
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

        // Skip Next icon button (48.dp touch target)
        IconButton(
          onClick = onNext,
          enabled = hasTracks || currentTrack != null,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("mini_next_button")
        ) {
          Icon(
            imageVector = AppIcons.SkipNext,
            contentDescription = "Next track",
            tint = if (hasTracks || currentTrack != null) palette.text else palette.muted.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
          )
        }
      }
    }
  }
}
