package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsSettings
import com.example.ui.icons.AppIcons
import com.example.ui.screens.findActiveLyricIndex
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.viewmodel.ActiveLyricsSourceMeta
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

@Composable
fun NowPlayingKaraokeRibbon(
  lyrics: List<LyricLine>,
  curSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  ls: LyricsSettings,
  isPlaying: Boolean,
  bassEnergyProvider: () -> Float,
  accentColor: Color,
  tealColor: Color,
  compact: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  minimalInline: Boolean = false
) {
  val openLyricsCd = stringResource(R.string.now_playing_lyrics_open_cd)
  val syncingLabel = stringResource(R.string.now_playing_lyrics_syncing)
  val emptyCueLabel = stringResource(R.string.now_playing_lyrics_cue)
  val currentBassProvider by rememberUpdatedState(bassEnergyProvider)

  var smoothedBass by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(isPlaying) {
    if (!isPlaying) {
      smoothedBass = 0f
      return@LaunchedEffect
    }
    var prevMs = withInfiniteAnimationFrameMillis { it }
    while (isActive) {
      withInfiniteAnimationFrameMillis { nowMs ->
        val dt = ((nowMs - prevMs).coerceIn(1L, 50L)) / 1000f
        prevMs = nowMs
        val target = currentBassProvider().coerceIn(0f, 1.4f)
        val blend = (dt * 16f).coerceIn(0.14f, 0.60f)
        smoothedBass += (target - smoothedBass) * blend
      }
    }
  }

  val activeIndex by remember(lyrics, curSecState) {
    derivedStateOf { findActiveLyricIndex(lyrics, curSecState.value) }
  }
  val activeLine = lyrics.getOrNull(activeIndex)

  val rawPartColor = when (activeLine?.part) {
    DuetPart.V1 -> Color(ls.v1ColorHex)
    DuetPart.V2 -> Color(ls.v2ColorHex)
    DuetPart.BOTH -> Color(ls.duetColorHex)
    DuetPart.CENTER -> lerp(Color(ls.v1ColorHex), accentColor, 0.35f)
    null -> accentColor
  }
  val activeHighlightColor = ensureBrightKaraokeColor(rawPartColor)
  val brightEdgeColor = lerp(activeHighlightColor, Color.White, 0.38f)
  val unsungColor = Color.White.copy(alpha = 0.46f)
  val fontFamily = remember(ls.font, ls.activeCustomFontId, ls.customFonts) {
    resolveLyricsFontFamily(ls)
  }
  val baseFontSizeSp = if (compact) 12.5f else 13.5f

  Box(
    modifier = modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(if (minimalInline) 10.dp else 16.dp))
      .clickable(onClick = onClick)
      .semantics { contentDescription = openLyricsCd }
      .testTag("fs_now_playing_lyrics_ribbon"),
    contentAlignment = if (minimalInline) Alignment.CenterStart else Alignment.Center
  ) {
    val isSingingActive = activeLine != null &&
      curSecState.value >= (activeLine.timeSec - 0.10f) &&
      curSecState.value <= (activeLine.endSec + 0.25f)
    val borderAlpha = if (lyrics.isNotEmpty() && isSingingActive) {
      (0.24f + smoothedBass * 0.28f).coerceIn(0.24f, 0.54f)
    } else {
      0.16f
    }

    Surface(
      shape = RoundedCornerShape(if (minimalInline) 10.dp else 16.dp),
      color = if (minimalInline) Color.Transparent else Color.Black.copy(alpha = 0.28f),
      border = if (minimalInline) null else BorderStroke(1.dp, activeHighlightColor.copy(alpha = borderAlpha)),
      shadowElevation = 0.dp,
      modifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
          val beatScale = if (isPlaying && lyrics.isNotEmpty() && isSingingActive) {
            1f + (smoothedBass * 0.015f).coerceIn(0f, 0.024f)
          } else {
            1f
          }
          scaleX = beatScale
          scaleY = beatScale
        }
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .then(
            if (minimalInline) {
              Modifier
            } else {
              Modifier.background(
                Brush.horizontalGradient(
                  colors = listOf(
                    activeHighlightColor.copy(alpha = if (isSingingActive) 0.14f else 0.05f),
                    Color.Transparent,
                    activeHighlightColor.copy(alpha = if (isSingingActive) 0.09f else 0.03f)
                  )
                )
              )
            }
          )
          .padding(
            horizontal = if (minimalInline) 0.dp else if (compact) 10.dp else 12.dp,
            vertical = if (minimalInline) 3.dp else if (compact) 6.dp else 7.5.dp
          ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (minimalInline) 6.dp else 8.dp)
      ) {
        if (lyrics.isEmpty() && lyricsMeta.isAutoSearching) {
          CircularProgressIndicator(
            strokeWidth = 1.6.dp,
            color = tealColor,
            modifier = Modifier.size(13.dp)
          )
        } else {
          VocalRhythmBarsIndicator(
            isPlaying = isPlaying,
            hasLyrics = lyrics.isNotEmpty(),
            isActivelySinging = isSingingActive,
            curSecState = curSecState,
            smoothedBass = smoothedBass,
            barColor = activeHighlightColor,
            modifier = Modifier.size(width = if (minimalInline) 14.dp else 16.dp, height = if (minimalInline) 12.dp else 14.dp)
          )
        }

        Box(
          modifier = if (minimalInline) Modifier.weight(1f, fill = false) else Modifier.weight(1f),
          contentAlignment = if (minimalInline) Alignment.CenterStart else Alignment.Center
        ) {
          if (lyrics.isEmpty()) {
            Text(
              text = if (lyricsMeta.isAutoSearching) syncingLabel else emptyCueLabel,
              style = TextStyle(
                fontFamily = fontFamily,
                fontSize = baseFontSizeSp.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = if (lyricsMeta.isAutoSearching) 0.80f else 0.56f),
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          } else {
            AnimatedContent(
              targetState = activeIndex,
              transitionSpec = {
                val forward = targetState >= initialState
                val enter = slideInVertically(animationSpec = tween(210)) { h ->
                  if (forward) h / 2 else -h / 2
                } + fadeIn(animationSpec = tween(180))
                val exit = slideOutVertically(animationSpec = tween(160)) { h ->
                  if (forward) -h / 2 else h / 2
                } + fadeOut(animationSpec = tween(140))
                (enter togetherWith exit).using(SizeTransform(clip = false))
              },
              label = "nowPlayingKaraokeLineSlide"
            ) { targetIdx ->
              val line = lyrics.getOrNull(targetIdx)
              if (line != null) {
                val curSec = curSecState.value
                val lineProgress = computeKaraokeLineProgress(line, curSec)
                val annotated = remember(
                  line,
                  curSec,
                  activeHighlightColor,
                  brightEdgeColor,
                  unsungColor,
                  baseFontSizeSp,
                  ls.style
                ) {
                  buildNowPlayingKaraokeAnnotatedText(
                    line = line,
                    curSec = curSec,
                    activeColor = activeHighlightColor,
                    brightEdgeColor = brightEdgeColor,
                    unsungColor = unsungColor,
                    baseFontSizeSp = baseFontSizeSp,
                    glowEnabled = ls.style != LyricsAnimStyle.CLASSIC
                  )
                }

                val hScroll = rememberScrollState()
                LaunchedEffect(targetIdx, lineProgress, hScroll.maxValue) {
                  if (hScroll.maxValue > 0) {
                    val targetPx = (hScroll.maxValue * ((lineProgress - 0.14f) / 0.72f).coerceIn(0f, 1f)).toInt()
                    hScroll.scrollTo(targetPx)
                  }
                }

                BoxWithConstraints(modifier = if (minimalInline) Modifier else Modifier.fillMaxWidth()) {
                  Row(
                    modifier = Modifier
                      .horizontalScroll(hScroll, enabled = false)
                      .then(if (minimalInline) Modifier else Modifier.widthIn(min = maxWidth)),
                    horizontalArrangement = if (minimalInline) Arrangement.Start else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = annotated,
                      style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = baseFontSizeSp.sp,
                        lineHeight = (baseFontSizeSp * 1.25f).sp,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                      ),
                      maxLines = 1,
                      softWrap = false,
                      modifier = Modifier.testTag("fs_now_playing_karaoke_text")
                    )
                  }
                }
              }
            }
          }
        }

        Icon(
          imageVector = AppIcons.ChevronRight,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.58f),
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}

@Composable
private fun VocalRhythmBarsIndicator(
  isPlaying: Boolean,
  hasLyrics: Boolean,
  isActivelySinging: Boolean,
  curSecState: State<Float>,
  smoothedBass: Float,
  barColor: Color,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier) {
    val barCount = 3
    val barW = (size.width * 0.20f).coerceAtLeast(2.dp.toPx())
    val gap = (size.width - barCount * barW) / (barCount - 1)
    val maxH = size.height
    val minH = maxH * 0.26f
    val sec = curSecState.value

    for (i in 0 until barCount) {
      val phase = when (i) {
        0 -> sec * 7.6f + 0.3f
        1 -> sec * 10.8f + 1.7f
        else -> sec * 8.9f + 3.1f
      }
      val wave = (sin(phase.toDouble()).toFloat() * 0.5f + 0.5f)
      val norm = when {
        !isPlaying -> 0.24f + (if (i == 1) 0.14f else 0.04f)
        !hasLyrics -> 0.26f + wave * 0.25f
        isActivelySinging -> (0.28f + wave * (0.48f + smoothedBass * 0.38f)).coerceIn(0.24f, 1f)
        else -> (0.22f + wave * (0.24f + smoothedBass * 0.24f)).coerceIn(0.20f, 0.72f)
      }
      val h = (minH + (maxH - minH) * norm).coerceIn(minH, maxH)
      val x = i * (barW + gap)
      val top = (maxH - h) / 2f
      drawRoundRect(
        color = if (isPlaying && isActivelySinging) {
          barColor.copy(alpha = 0.92f)
        } else {
          barColor.copy(alpha = if (isPlaying) 0.65f else 0.44f)
        },
        topLeft = Offset(x, top),
        size = Size(barW, h),
        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
      )
    }
  }
}

private fun ensureBrightKaraokeColor(raw: Color): Color {
  val lum = 0.299f * raw.red + 0.587f * raw.green + 0.114f * raw.blue
  return if (lum < 0.36f) lerp(raw, Color.White, 0.48f) else raw
}

internal fun computeKaraokeLineProgress(line: LyricLine, curSec: Float): Float {
  val start = line.wordTimings.firstOrNull()?.startSec ?: line.timeSec
  val end = (line.wordTimings.lastOrNull()?.endSec ?: line.endSec).coerceAtLeast(start + 0.35f)
  return ((curSec - start) / (end - start)).coerceIn(0f, 1f)
}

internal fun buildNowPlayingKaraokeAnnotatedText(
  line: LyricLine,
  curSec: Float,
  activeColor: Color,
  brightEdgeColor: Color,
  unsungColor: Color,
  baseFontSizeSp: Float,
  glowEnabled: Boolean = true
): AnnotatedString {
  val builder = AnnotatedString.Builder()
  val glowShadow = if (glowEnabled) {
    Shadow(color = activeColor.copy(alpha = 0.78f), blurRadius = 12f)
  } else {
    null
  }

  if (line.wordTimings.isNotEmpty()) {
    for (wt in line.wordTimings) {
      val wordText = wt.text
      if (wordText.isEmpty()) continue
      if (curSec >= wt.endSec) {
        builder.pushStyle(
          SpanStyle(
            color = activeColor,
            fontWeight = FontWeight.ExtraBold,
            shadow = glowShadow
          )
        )
        builder.append(wordText)
        builder.pop()
      } else if (curSec >= wt.startSec) {
        val wf = ((curSec - wt.startSec) / (wt.endSec - wt.startSec).coerceAtLeast(0.08f)).coerceIn(0f, 1f)
        val exactChar = wf * wordText.length
        val litFull = floor(exactChar.toDouble()).toInt().coerceIn(0, wordText.length)
        val edgeFrac = (exactChar - litFull).coerceIn(0f, 1f)

        if (litFull > 0) {
          builder.pushStyle(
            SpanStyle(
              color = brightEdgeColor,
              fontWeight = FontWeight.Black,
              fontSize = (baseFontSizeSp + 1.2f).sp,
              shadow = glowShadow
            )
          )
          builder.append(wordText.substring(0, litFull))
          builder.pop()
        }
        if (litFull < wordText.length) {
          val edgeColor = lerp(unsungColor, brightEdgeColor, 0.25f + 0.75f * edgeFrac)
          builder.pushStyle(
            SpanStyle(
              color = edgeColor,
              fontWeight = if (edgeFrac > 0.35f) FontWeight.Black else FontWeight.Bold,
              fontSize = (baseFontSizeSp + 1.1f * edgeFrac).sp,
              shadow = if (edgeFrac > 0.25f) glowShadow else null
            )
          )
          builder.append(wordText.substring(litFull, litFull + 1))
          builder.pop()

          if (litFull + 1 < wordText.length) {
            builder.pushStyle(
              SpanStyle(
                color = unsungColor,
                fontWeight = FontWeight.Medium
              )
            )
            builder.append(wordText.substring(litFull + 1))
            builder.pop()
          }
        }
      } else {
        builder.pushStyle(
          SpanStyle(
            color = unsungColor,
            fontWeight = FontWeight.Medium
          )
        )
        builder.append(wordText)
        builder.pop()
      }
    }
  } else {
    val chars = line.text
    val spanSec = (line.endSec - line.timeSec).coerceAtLeast(0.45f)
    val progress = ((curSec - line.timeSec) / spanSec).coerceIn(0f, 1f)
    val exactChar = progress * chars.length
    val litFull = floor(exactChar.toDouble()).toInt().coerceIn(0, chars.length)
    val edgeFrac = (exactChar - litFull).coerceIn(0f, 1f)

    if (litFull > 0) {
      builder.pushStyle(
        SpanStyle(
          color = activeColor,
          fontWeight = FontWeight.ExtraBold,
          shadow = glowShadow
        )
      )
      builder.append(chars.substring(0, litFull))
      builder.pop()
    }
    if (litFull < chars.length) {
      if (progress > 0f && abs(edgeFrac) > 0.01f) {
        val edgeColor = lerp(unsungColor, brightEdgeColor, 0.25f + 0.75f * edgeFrac)
        builder.pushStyle(
          SpanStyle(
            color = edgeColor,
            fontWeight = FontWeight.Black,
            fontSize = (baseFontSizeSp + 1.0f * edgeFrac).sp,
            shadow = glowShadow
          )
        )
        builder.append(chars.substring(litFull, litFull + 1))
        builder.pop()

        if (litFull + 1 < chars.length) {
          builder.pushStyle(
            SpanStyle(
              color = unsungColor,
              fontWeight = FontWeight.Medium
            )
          )
          builder.append(chars.substring(litFull + 1))
          builder.pop()
        }
      } else {
        builder.pushStyle(
          SpanStyle(
            color = unsungColor,
            fontWeight = FontWeight.Medium
          )
        )
        builder.append(chars.substring(litFull))
        builder.pop()
      }
    }
  }
  return builder.toAnnotatedString()
}
