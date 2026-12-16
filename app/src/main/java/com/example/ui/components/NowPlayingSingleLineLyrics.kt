package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LyricLine
import com.example.model.WordTiming
import com.example.ui.screens.findActiveLyricIndex
import com.example.viewmodel.ActiveLyricsSourceMeta
import kotlin.math.floor
import kotlin.math.roundToInt

enum class NowPlayingLyricSizeTier(val level: Int) {
  VERY_SMALL(0),
  SMALL(1),
  MEDIUM(2),
  LARGE(3),
  VERY_LARGE(4)
}

@Immutable
data class NowPlayingLyricSizeSpec(
  val tier: NowPlayingLyricSizeTier,
  val fontSizeSp: Float,
  val lineHeightSp: Float,
  val letterSpacingSp: Float,
  val fontWeight: FontWeight,
  val wordCount: Int,
  val letterCount: Int
)

internal fun specForLyricSizeTier(
  tier: NowPlayingLyricSizeTier,
  compact: Boolean,
  wordCount: Int = 0,
  letterCount: Int = 0
): NowPlayingLyricSizeSpec {
  return when (tier) {
    NowPlayingLyricSizeTier.VERY_LARGE -> NowPlayingLyricSizeSpec(
      tier = tier,
      fontSizeSp = if (compact) 21.5f else 24.5f,
      lineHeightSp = if (compact) 25.5f else 29.0f,
      letterSpacingSp = -0.3f,
      fontWeight = FontWeight.ExtraBold,
      wordCount = wordCount,
      letterCount = letterCount
    )
    NowPlayingLyricSizeTier.LARGE -> NowPlayingLyricSizeSpec(
      tier = tier,
      fontSizeSp = if (compact) 18.0f else 20.0f,
      lineHeightSp = if (compact) 22.0f else 24.5f,
      letterSpacingSp = -0.15f,
      fontWeight = FontWeight.Bold,
      wordCount = wordCount,
      letterCount = letterCount
    )
    NowPlayingLyricSizeTier.MEDIUM -> NowPlayingLyricSizeSpec(
      tier = tier,
      fontSizeSp = if (compact) 15.0f else 16.5f,
      lineHeightSp = if (compact) 19.0f else 21.0f,
      letterSpacingSp = 0f,
      fontWeight = FontWeight.SemiBold,
      wordCount = wordCount,
      letterCount = letterCount
    )
    NowPlayingLyricSizeTier.SMALL -> NowPlayingLyricSizeSpec(
      tier = tier,
      fontSizeSp = if (compact) 12.5f else 13.5f,
      lineHeightSp = if (compact) 16.0f else 17.5f,
      letterSpacingSp = 0.08f,
      fontWeight = FontWeight.Medium,
      wordCount = wordCount,
      letterCount = letterCount
    )
    NowPlayingLyricSizeTier.VERY_SMALL -> NowPlayingLyricSizeSpec(
      tier = tier,
      fontSizeSp = if (compact) 10.5f else 11.2f,
      lineHeightSp = if (compact) 13.8f else 14.8f,
      letterSpacingSp = 0.14f,
      fontWeight = FontWeight.Medium,
      wordCount = wordCount,
      letterCount = letterCount
    )
  }
}

private val LYRIC_WHITESPACE_REGEX = Regex("\\s+")
private val LYRIC_WORD_TOKEN_REGEX = Regex("\\S+\\s*")

internal fun resolveNowPlayingWordTimings(line: LyricLine): List<WordTiming> {
  if (line.wordTimings.isNotEmpty()) return line.wordTimings
  val trimmed = line.text.trim()
  if (trimmed.isEmpty()) return emptyList()
  val chunks = LYRIC_WORD_TOKEN_REGEX.findAll(trimmed).map { it.value }.toList()
  if (chunks.isEmpty()) return emptyList()
  val weights = chunks.map { token ->
    token.count { !it.isWhitespace() }.coerceAtLeast(1).toFloat() + 1.4f
  }
  val totalWeight = weights.sum().coerceAtLeast(1f)
  val totalSpan = (line.endSec - line.timeSec).coerceIn(0.45f, 8.5f)
  var cursorSec = line.timeSec
  return chunks.mapIndexed { idx, chunk ->
    val w = weights[idx]
    val segSpan = totalSpan * (w / totalWeight)
    val endSec = if (idx == chunks.lastIndex) line.timeSec + totalSpan else cursorSec + segSpan
    WordTiming(
      startSec = cursorSec,
      endSec = endSec.coerceAtLeast(cursorSec + 0.05f),
      text = chunk
    ).also {
      cursorSec = it.endSec
    }
  }
}

internal fun buildNowPlayingWordSwipeAnnotatedText(
  line: LyricLine,
  curSec: Float,
  activeColor: Color,
  brightEdgeColor: Color,
  unsungColor: Color,
  glowColor: Color = brightEdgeColor.copy(alpha = 0.58f),
  firstWordFontSizeSp: Float? = null,
  remainderFontSizeSp: Float? = null,
  firstWordFontWeight: FontWeight? = null,
  remainderFontWeight: FontWeight? = null
): AnnotatedString {
  val timings = resolveNowPlayingWordTimings(line)
  if (timings.isEmpty()) {
    return AnnotatedString(line.text.trim())
  }

  val builder = AnnotatedString.Builder()
  val sungShadow = Shadow(color = glowColor.copy(alpha = 0.24f), blurRadius = 6f)
  val swipeEdgeShadow = Shadow(color = glowColor, blurRadius = 11f)

  for (wt in timings) {
    val wordText = wt.text
    if (wordText.isEmpty()) continue
    when {
      curSec >= wt.endSec -> {
        builder.pushStyle(SpanStyle(color = activeColor, shadow = sungShadow))
        builder.append(wordText)
        builder.pop()
      }
      curSec > wt.startSec -> {
        val wordSpan = (wt.endSec - wt.startSec).coerceAtLeast(0.08f)
        val wf = ((curSec - wt.startSec) / wordSpan).coerceIn(0f, 1f)
        val exactChar = wf * wordText.length
        val litFull = floor(exactChar.toDouble()).toInt().coerceIn(0, wordText.length)
        val edgeFrac = (exactChar - litFull).coerceIn(0f, 1f)

        if (litFull > 0) {
          builder.pushStyle(SpanStyle(color = brightEdgeColor, shadow = swipeEdgeShadow))
          builder.append(wordText.substring(0, litFull))
          builder.pop()
        }
        if (litFull < wordText.length) {
          val edgeColor = lerp(unsungColor, brightEdgeColor, 0.30f + 0.70f * edgeFrac)
          val edgeShadow = if (edgeFrac > 0.20f) {
            Shadow(color = glowColor.copy(alpha = (0.4f + 0.6f * edgeFrac).coerceIn(0f, 1f)), blurRadius = 10f * edgeFrac)
          } else {
            null
          }
          builder.pushStyle(SpanStyle(color = edgeColor, shadow = edgeShadow))
          builder.append(wordText.substring(litFull, litFull + 1))
          builder.pop()

          if (litFull + 1 < wordText.length) {
            builder.pushStyle(SpanStyle(color = unsungColor))
            builder.append(wordText.substring(litFull + 1))
            builder.pop()
          }
        }
      }
      else -> {
        builder.pushStyle(SpanStyle(color = unsungColor))
        builder.append(wordText)
        builder.pop()
      }
    }
  }

  val built = builder.toAnnotatedString()
  if (firstWordFontSizeSp != null || remainderFontSizeSp != null || firstWordFontWeight != null || remainderFontWeight != null) {
    val fullText = built.text
    if (fullText.isNotEmpty()) {
      val firstSpace = fullText.indexOfFirst { it.isWhitespace() }
      val firstEnd = if (firstSpace > 0) firstSpace else fullText.length
      val styledBuilder = AnnotatedString.Builder(built)
      if (firstWordFontSizeSp != null || firstWordFontWeight != null) {
        styledBuilder.addStyle(
          style = SpanStyle(
            fontSize = firstWordFontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontWeight = firstWordFontWeight
          ),
          start = 0,
          end = firstEnd
        )
      }
      if (firstEnd < fullText.length && (remainderFontSizeSp != null || remainderFontWeight != null)) {
        styledBuilder.addStyle(
          style = SpanStyle(
            fontSize = remainderFontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontWeight = remainderFontWeight
          ),
          start = firstEnd,
          end = fullText.length
        )
      }
      return styledBuilder.toAnnotatedString()
    }
  }
  return built
}

internal fun resolveNowPlayingWordSwipePalette(primaryColor: Color): Triple<Color, Color, Color> {
  val lum = 0.299f * primaryColor.red + 0.587f * primaryColor.green + 0.114f * primaryColor.blue
  val activeColor = primaryColor.copy(alpha = 0.98f)
  val brightEdgeColor = if (lum >= 0.45f) {
    lerp(activeColor, Color.White, 0.45f)
  } else {
    lerp(activeColor, Color.Black, 0.22f)
  }
  val unsungColor = primaryColor.copy(alpha = 0.36f)
  return Triple(activeColor, brightEdgeColor, unsungColor)
}

/**
 * Computes one of 5 lyric size tiers (VERY_SMALL .. VERY_LARGE) based on available screen space
 * plus word and letter counts. Fewer letters/words + larger space -> larger tier; many words/letters
 * or tighter screen space -> smaller tier.
 */
internal fun computeNowPlayingLyricSizeSpec(
  text: String,
  availableWidthDp: Float,
  availableHeightDp: Float,
  compact: Boolean = false,
  hasLyrics: Boolean = true
): NowPlayingLyricSizeSpec {
  val clean = text.trim()
  val words = if (clean.isEmpty()) emptyList() else clean.split(LYRIC_WHITESPACE_REGEX).filter { it.isNotEmpty() }
  val wordCount = words.size
  val letterCount = clean.count { it.isLetterOrDigit() }
  val charCount = clean.length

  if (!hasLyrics || clean.isEmpty()) {
    val idleTier = if (availableWidthDp < 210f || availableHeightDp < 34f) {
      NowPlayingLyricSizeTier.VERY_SMALL
    } else {
      NowPlayingLyricSizeTier.SMALL
    }
    return specForLyricSizeTier(idleTier, compact = compact, wordCount = wordCount, letterCount = letterCount)
  }

  val longestWordLetters = words.maxOfOrNull { token -> token.count { it.isLetterOrDigit() } } ?: 0

  val baseLevel = when {
    letterCount <= 9 && wordCount <= 2 && charCount <= 12 && longestWordLetters <= 8 -> 4
    letterCount <= 18 && wordCount <= 4 && charCount <= 22 && longestWordLetters <= 10 -> 3
    letterCount <= 30 && wordCount <= 6 && charCount <= 36 && longestWordLetters <= 13 -> 2
    letterCount <= 44 && wordCount <= 9 && charCount <= 54 -> 1
    else -> 0
  }

  // Adjust by available screen space (both width and height)
  val spaceDelta = when {
    availableWidthDp < 195f || availableHeightDp < 32f -> -2
    compact || availableWidthDp < 250f || availableHeightDp < 44f -> -1
    availableWidthDp >= 340f && availableHeightDp >= 64f && wordCount <= 6 && letterCount <= 32 -> +1
    else -> 0
  }

  val maxLevelByHeight = when {
    availableHeightDp < 28f -> 1
    availableHeightDp < 36f -> 2
    availableHeightDp < 46f -> 3
    else -> 4
  }

  val finalLevel = (baseLevel + spaceDelta).coerceIn(0, maxLevelByHeight)
  val chosenTier = NowPlayingLyricSizeTier.entries[finalLevel]
  return specForLyricSizeTier(
    tier = chosenTier,
    compact = compact,
    wordCount = wordCount,
    letterCount = letterCount
  )
}

@Composable
internal fun SwipeableNowPlayingSingleLineLyrics(
  lyrics: List<LyricLine>,
  lyricsClockSecState: State<Float>,
  lyricsMeta: ActiveLyricsSourceMeta,
  fontFamily: FontFamily,
  primaryColor: Color,
  secondaryColor: Color,
  compact: Boolean,
  modifier: Modifier = Modifier,
  maxAvailableHeightDp: Float = 72f,
  textAlign: TextAlign = TextAlign.Start,
  contentAlignment: Alignment = Alignment.CenterStart,
  isStageVisible: Boolean = true,
  onClick: () -> Unit
) {
  val openLyricsCd = stringResource(R.string.now_playing_lyrics_open_cd)
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()

  val activeLyricIndex by remember(lyrics, lyricsClockSecState) {
    derivedStateOf {
      if (lyrics.isEmpty()) 0 else findActiveLyricIndex(lyrics, lyricsClockSecState.value)
    }
  }

  val displayText = remember(lyrics, activeLyricIndex, lyricsMeta.isAutoSearching) {
    when {
      lyrics.isNotEmpty() -> lyrics.getOrNull(activeLyricIndex)?.text?.trim().orEmpty()
        .ifEmpty { "♪" }
      lyricsMeta.isAutoSearching -> "Searching lyrics…"
      else -> "Lyrics not available"
    }
  }

  val hasLyrics = lyrics.isNotEmpty()
  val resolvedColor = when {
    hasLyrics -> primaryColor
    lyricsMeta.isAutoSearching -> secondaryColor
    else -> secondaryColor.copy(alpha = 0.80f)
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .semantics { contentDescription = openLyricsCd }
      .testTag("fs_now_playing_lyrics_ribbon"),
    contentAlignment = contentAlignment
  ) {
    val widthDp = maxWidth.value.coerceAtLeast(120f)
    val boundedHeightDp = if (constraints.hasBoundedHeight) maxHeight.value else maxAvailableHeightDp
    val availableHeightDp = minOf(boundedHeightDp, maxAvailableHeightDp).coerceAtLeast(20f)
    val availableWidthPx = with(density) { (maxWidth - 4.dp).coerceAtLeast(80.dp).toPx() }

    val baseSpec = remember(displayText, widthDp, availableHeightDp, compact, hasLyrics) {
      computeNowPlayingLyricSizeSpec(
        text = displayText,
        availableWidthDp = widthDp,
        availableHeightDp = availableHeightDp,
        compact = compact,
        hasLyrics = hasLyrics
      )
    }

    // Step down smoothly across the 5 tiers if measured text exceeds available single-line width
    val fittedSpec = remember(baseSpec, displayText, availableWidthPx, fontFamily, compact) {
      var candidate = baseSpec
      while (candidate.tier.level > 0) {
        val measuredWidth = textMeasurer.measure(
          text = displayText,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = candidate.fontSizeSp.sp,
            fontWeight = candidate.fontWeight,
            letterSpacing = candidate.letterSpacingSp.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 1,
          softWrap = false
        ).size.width.toFloat()
        if (measuredWidth <= availableWidthPx) {
          break
        }
        val lowerTier = NowPlayingLyricSizeTier.entries[candidate.tier.level - 1]
        candidate = specForLyricSizeTier(
          tier = lowerTier,
          compact = compact,
          wordCount = candidate.wordCount,
          letterCount = candidate.letterCount
        )
      }
      candidate
    }

    val (swipeActiveColor, swipeBrightEdgeColor, swipeUnsungColor) = remember(primaryColor) {
      resolveNowPlayingWordSwipePalette(primaryColor)
    }
    val swipeGlowColor = remember(swipeBrightEdgeColor, primaryColor) {
      val lum = 0.299f * primaryColor.red + 0.587f * primaryColor.green + 0.114f * primaryColor.blue
      if (lum >= 0.45f) swipeBrightEdgeColor.copy(alpha = 0.62f) else primaryColor.copy(alpha = 0.28f)
    }

    val lyricKey = activeLyricIndex to displayText
    if (!isStageVisible) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 3.dp),
        contentAlignment = contentAlignment
      ) {
        val line = if (hasLyrics) lyrics.getOrNull(activeLyricIndex) else null
        val curSec = lyricsClockSecState.value
        val staticText = remember(line, curSec, hasLyrics, displayText, swipeActiveColor, swipeBrightEdgeColor, swipeUnsungColor, swipeGlowColor) {
          if (hasLyrics && line != null) {
            buildNowPlayingWordSwipeAnnotatedText(
              line = line,
              curSec = curSec,
              activeColor = swipeActiveColor,
              brightEdgeColor = swipeBrightEdgeColor,
              unsungColor = swipeUnsungColor,
              glowColor = swipeGlowColor
            )
          } else {
            AnnotatedString(displayText)
          }
        }
        Text(
          text = staticText,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = fittedSpec.fontSizeSp.sp,
            lineHeight = fittedSpec.lineHeightSp.sp,
            letterSpacing = fittedSpec.letterSpacingSp.sp,
            fontWeight = fittedSpec.fontWeight,
            color = resolvedColor,
            textAlign = textAlign,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth()
        )
      }
    } else {
      AnimatedContent(
        targetState = lyricKey,
        transitionSpec = {
          val forward = targetState.first >= initialState.first
          val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
          ) { fullWidth ->
            if (forward) (fullWidth * 0.34f).roundToInt() else -(fullWidth * 0.34f).roundToInt()
          } + fadeIn(animationSpec = tween(durationMillis = 210))
          val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
          ) { fullWidth ->
            if (forward) -(fullWidth * 0.34f).roundToInt() else (fullWidth * 0.34f).roundToInt()
          } + fadeOut(animationSpec = tween(durationMillis = 160))
          (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = "nowPlayingSingleLineLyricSwipe",
        modifier = Modifier.fillMaxWidth()
      ) { (targetIdx, lineText) ->
        val lineSpec = remember(lineText, widthDp, availableHeightDp, compact, hasLyrics, fontFamily, availableWidthPx) {
          var candidate = computeNowPlayingLyricSizeSpec(
            text = lineText,
            availableWidthDp = widthDp,
            availableHeightDp = availableHeightDp,
            compact = compact,
            hasLyrics = hasLyrics
          )
          while (candidate.tier.level > 0) {
            val measuredWidth = textMeasurer.measure(
              text = lineText,
              style = TextStyle(
                fontFamily = fontFamily,
                fontSize = candidate.fontSizeSp.sp,
                fontWeight = candidate.fontWeight,
                letterSpacing = candidate.letterSpacingSp.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
              ),
              maxLines = 1,
              softWrap = false
            ).size.width.toFloat()
            if (measuredWidth <= availableWidthPx) break
            val lowerTier = NowPlayingLyricSizeTier.entries[candidate.tier.level - 1]
            candidate = specForLyricSizeTier(
              tier = lowerTier,
              compact = compact,
              wordCount = candidate.wordCount,
              letterCount = candidate.letterCount
            )
          }
          candidate
        }

        val targetLine = if (hasLyrics) lyrics.getOrNull(targetIdx) else null
        val curSec = lyricsClockSecState.value
        val lineProgress = remember(targetLine, curSec, hasLyrics) {
          if (hasLyrics && targetLine != null) {
            computeKaraokeLineProgress(targetLine, curSec)
          } else {
            0f
          }
        }
        val swipeAnnotated = remember(
          targetLine,
          curSec,
          hasLyrics,
          lineText,
          swipeActiveColor,
          swipeBrightEdgeColor,
          swipeUnsungColor,
          swipeGlowColor
        ) {
          if (hasLyrics && targetLine != null && targetLine.text.isNotBlank()) {
            buildNowPlayingWordSwipeAnnotatedText(
              line = targetLine,
              curSec = curSec,
              activeColor = swipeActiveColor,
              brightEdgeColor = swipeBrightEdgeColor,
              unsungColor = swipeUnsungColor,
              glowColor = swipeGlowColor
            )
          } else {
            AnnotatedString(lineText)
          }
        }

        val hScroll = rememberScrollState()
        LaunchedEffect(targetIdx, lineProgress, hScroll.maxValue) {
          if (hScroll.maxValue > 0) {
            val targetPx = (hScroll.maxValue * ((lineProgress - 0.14f) / 0.72f).coerceIn(0f, 1f)).toInt()
            hScroll.scrollTo(targetPx)
          }
        }

        val containerArrangement = if (textAlign == TextAlign.Center) {
          Arrangement.Center
        } else {
          Arrangement.Start
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
          contentAlignment = contentAlignment
        ) {
          Row(
            modifier = Modifier
              .horizontalScroll(hScroll, enabled = false)
              .widthIn(min = with(density) { availableWidthPx.toDp() }),
            horizontalArrangement = containerArrangement,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = swipeAnnotated,
              style = TextStyle(
                fontFamily = fontFamily,
                fontSize = lineSpec.fontSizeSp.sp,
                lineHeight = lineSpec.lineHeightSp.sp,
                letterSpacing = lineSpec.letterSpacingSp.sp,
                fontWeight = lineSpec.fontWeight,
                color = resolvedColor,
                textAlign = textAlign,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
              ),
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .testTag("fs_now_playing_single_lyric_text")
            )
          }
        }
      }
    }
  }
}
