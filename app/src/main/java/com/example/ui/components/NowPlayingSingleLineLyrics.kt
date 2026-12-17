package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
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
import kotlinx.coroutines.CancellationException
import kotlin.math.floor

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

internal fun resolveNowPlayingLineSweepEndSec(line: LyricLine): Float {
  val timings = resolveNowPlayingWordTimings(line)
  return timings.lastOrNull()?.endSec ?: (line.timeSec + (line.endSec - line.timeSec).coerceIn(0.45f, 8.5f))
}

/**
 * Resolves the top lyric index for Now Playing two-line display.
 * Once the current active line completes its word-by-word sweep (with a brief 40ms settle),
 * it advances to the next line so the completed line fades up and the next line promotes smoothly.
 */
internal fun resolveNowPlayingEffectiveDisplayLyricIndex(
  lyrics: List<LyricLine>,
  curSec: Float
): Int {
  if (lyrics.isEmpty()) return 0
  val activeIdx = findActiveLyricIndex(lyrics, curSec).coerceIn(0, lyrics.lastIndex)
  if (activeIdx >= lyrics.lastIndex) return activeIdx
  val activeLine = lyrics[activeIdx]
  val sweepEndSec = resolveNowPlayingLineSweepEndSec(activeLine)
  return if (curSec >= sweepEndSec + 0.04f) {
    (activeIdx + 1).coerceAtMost(lyrics.lastIndex)
  } else {
    activeIdx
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

  val targetTopIdx by remember(lyrics, lyricsClockSecState) {
    derivedStateOf {
      resolveNowPlayingEffectiveDisplayLyricIndex(lyrics, lyricsClockSecState.value)
    }
  }

  var settledTopIdx by remember(lyrics) { mutableIntStateOf(targetTopIdx) }
  var exitingTopIdx by remember(lyrics) { mutableIntStateOf(-1) }
  val exitFadeAnim = remember(lyrics) { Animatable(0f) }
  val promoteAnim = remember(lyrics) { Animatable(0f) }

  LaunchedEffect(targetTopIdx, isStageVisible, lyrics) {
    if (lyrics.isEmpty()) {
      settledTopIdx = 0
      exitingTopIdx = -1
      exitFadeAnim.snapTo(0f)
      promoteAnim.snapTo(0f)
      return@LaunchedEffect
    }
    if (!isStageVisible || targetTopIdx < settledTopIdx || (targetTopIdx - settledTopIdx) > 2) {
      settledTopIdx = targetTopIdx.coerceIn(0, lyrics.lastIndex)
      exitingTopIdx = -1
      exitFadeAnim.snapTo(0f)
      promoteAnim.snapTo(0f)
      return@LaunchedEffect
    }
    try {
      while (settledTopIdx < targetTopIdx) {
        val current = settledTopIdx
        val fastCatchup = (targetTopIdx - current) > 1
        exitingTopIdx = current
        exitFadeAnim.snapTo(0f)
        promoteAnim.snapTo(0f)
        exitFadeAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = if (fastCatchup) 90 else 160, easing = FastOutSlowInEasing)
        )
        promoteAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = if (fastCatchup) 120 else 210, easing = FastOutSlowInEasing)
        )
        settledTopIdx = (current + 1).coerceAtMost(lyrics.lastIndex)
        exitingTopIdx = -1
        exitFadeAnim.snapTo(0f)
        promoteAnim.snapTo(0f)
      }
    } catch (ce: CancellationException) {
      if (exitingTopIdx >= 0 && promoteAnim.value > 0.35f) {
        settledTopIdx = (exitingTopIdx + 1).coerceAtMost(lyrics.lastIndex)
      }
      exitingTopIdx = -1
      exitFadeAnim.snapTo(0f)
      promoteAnim.snapTo(0f)
      throw ce
    }
  }

  val hasLyrics = lyrics.isNotEmpty()
  val idleStatusText = remember(lyricsMeta.isAutoSearching) {
    if (lyricsMeta.isAutoSearching) "Searching lyrics…" else "Lyrics not available"
  }
  val resolvedStatusColor = if (lyricsMeta.isAutoSearching) secondaryColor else secondaryColor.copy(alpha = 0.80f)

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
    val availableHeightDp = minOf(boundedHeightDp, maxAvailableHeightDp).coerceAtLeast(24f)
    val availableWidthPx = with(density) { (maxWidth - 4.dp).coerceAtLeast(80.dp).toPx() }

    if (!hasLyrics) {
      val idleSpec = remember(idleStatusText, widthDp, availableHeightDp, compact, fontFamily, availableWidthPx) {
        fitLyricLineSpec(
          text = idleStatusText,
          widthDp = widthDp,
          rowHeightDp = availableHeightDp,
          availableWidthPx = availableWidthPx,
          compact = compact,
          hasLyrics = false,
          fontFamily = fontFamily,
          textMeasurer = textMeasurer
        )
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 3.dp),
        contentAlignment = contentAlignment
      ) {
        Text(
          text = idleStatusText,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = idleSpec.fontSizeSp.sp,
            lineHeight = idleSpec.lineHeightSp.sp,
            letterSpacing = idleSpec.letterSpacingSp.sp,
            fontWeight = idleSpec.fontWeight,
            color = resolvedStatusColor,
            textAlign = textAlign,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth()
        )
      }
      return@BoxWithConstraints
    }

    val (swipeActiveColor, swipeBrightEdgeColor, swipeUnsungColor) = remember(primaryColor) {
      resolveNowPlayingWordSwipePalette(primaryColor)
    }
    val swipeGlowColor = remember(swipeBrightEdgeColor, primaryColor) {
      val lum = 0.299f * primaryColor.red + 0.587f * primaryColor.green + 0.114f * primaryColor.blue
      if (lum >= 0.45f) swipeBrightEdgeColor.copy(alpha = 0.62f) else primaryColor.copy(alpha = 0.28f)
    }
    val mutedNextColor = remember(secondaryColor, primaryColor) {
      lerp(secondaryColor.copy(alpha = 0.68f), primaryColor.copy(alpha = 0.46f), 0.35f)
    }

    val rowGapDp = if (compact) 3.dp else 4.dp
    val rowHeightBudgetDp = ((availableHeightDp - rowGapDp.value) * 0.52f).coerceAtLeast(18f)
    val defaultTopHeightPx = with(density) { (if (compact) 21.dp else 25.dp).toPx() }
    val defaultBottomHeightPx = with(density) { (if (compact) 17.dp else 20.dp).toPx() }
    var measuredTopHeightPx by remember { mutableIntStateOf(0) }
    var measuredBottomHeightPx by remember { mutableIntStateOf(0) }
    val topHeightPx = if (measuredTopHeightPx > 0) measuredTopHeightPx.toFloat() else defaultTopHeightPx
    val bottomHeightPx = if (measuredBottomHeightPx > 0) measuredBottomHeightPx.toFloat() else defaultBottomHeightPx
    val gapPx = with(density) { rowGapDp.toPx() }
    val slotPitchPx = topHeightPx + gapPx
    val totalHeightDp = with(density) { (topHeightPx + gapPx + bottomHeightPx + 4.dp.toPx()).toDp() }

    val curSec = lyricsClockSecState.value
    val isTransitioning = exitingTopIdx >= 0
    val exitP = exitFadeAnim.value.coerceIn(0f, 1f)
    val promoteP = promoteAnim.value.coerceIn(0f, 1f)

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(totalHeightDp)
        .padding(vertical = 2.dp),
      contentAlignment = Alignment.TopStart
    ) {
      if (!isTransitioning) {
        val currentIdx = settledTopIdx.coerceIn(0, lyrics.lastIndex)
        val currentLine = lyrics[currentIdx]
        val nextLine = lyrics.getOrNull(currentIdx + 1)

        TwoLineActiveRow(
          line = currentLine,
          lineIndex = currentIdx,
          curSec = curSec,
          isStageVisible = isStageVisible,
          widthDp = widthDp,
          rowHeightBudgetDp = rowHeightBudgetDp,
          availableWidthPx = availableWidthPx,
          compact = compact,
          fontFamily = fontFamily,
          textMeasurer = textMeasurer,
          activeColor = swipeActiveColor,
          brightEdgeColor = swipeBrightEdgeColor,
          unsungColor = swipeUnsungColor,
          glowColor = swipeGlowColor,
          fallbackColor = primaryColor,
          textAlign = textAlign,
          contentAlignment = contentAlignment,
          modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { sz -> if (sz.height > 0) measuredTopHeightPx = sz.height }
            .testTag("fs_now_playing_single_lyric_text")
        )

        if (nextLine != null) {
          TwoLineUpcomingRow(
            line = nextLine,
            widthDp = widthDp,
            rowHeightBudgetDp = rowHeightBudgetDp,
            availableWidthPx = availableWidthPx,
            compact = compact,
            fontFamily = fontFamily,
            textMeasurer = textMeasurer,
            color = mutedNextColor,
            textAlign = textAlign,
            contentAlignment = contentAlignment,
            modifier = Modifier
              .fillMaxWidth()
              .onSizeChanged { sz -> if (sz.height > 0) measuredBottomHeightPx = sz.height }
              .graphicsLayer { translationY = slotPitchPx }
              .testTag("fs_now_playing_next_lyric_text")
          )
        }
      } else {
        val finishedIdx = exitingTopIdx.coerceIn(0, lyrics.lastIndex)
        val finishedLine = lyrics[finishedIdx]
        val promotedIdx = finishedIdx + 1
        val promotedLine = lyrics.getOrNull(promotedIdx)
        val incomingNextLine = lyrics.getOrNull(finishedIdx + 2)

        // 1. Finished current line fades upward and disappears once done sweeping
        if (exitP < 0.995f) {
          val completedEndSec = remember(finishedLine) {
            resolveNowPlayingLineSweepEndSec(finishedLine) + 0.05f
          }
          TwoLineActiveRow(
            line = finishedLine,
            lineIndex = finishedIdx,
            curSec = maxOf(curSec, completedEndSec),
            isStageVisible = false,
            widthDp = widthDp,
            rowHeightBudgetDp = rowHeightBudgetDp,
            availableWidthPx = availableWidthPx,
            compact = compact,
            fontFamily = fontFamily,
            textMeasurer = textMeasurer,
            activeColor = swipeActiveColor,
            brightEdgeColor = swipeBrightEdgeColor,
            unsungColor = swipeUnsungColor,
            glowColor = swipeGlowColor,
            fallbackColor = primaryColor,
            textAlign = textAlign,
            contentAlignment = contentAlignment,
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                translationY = -exitP * (slotPitchPx * 0.56f)
                alpha = (1f - exitP).coerceIn(0f, 1f)
              }
          )
        }

        // 2. Next line waits gently during fade-out, then smoothly glides upward into current-line slot
        if (promotedLine != null) {
          val promoteShiftY = slotPitchPx * (1f - promoteP)
          val blendedActive = lerp(mutedNextColor, swipeActiveColor, promoteP)
          val blendedBright = lerp(mutedNextColor, swipeBrightEdgeColor, promoteP)
          val blendedUnsung = lerp(mutedNextColor, swipeUnsungColor, promoteP)
          TwoLineActiveRow(
            line = promotedLine,
            lineIndex = promotedIdx,
            curSec = curSec,
            isStageVisible = isStageVisible && promoteP > 0.75f,
            widthDp = widthDp,
            rowHeightBudgetDp = rowHeightBudgetDp,
            availableWidthPx = availableWidthPx,
            compact = compact,
            fontFamily = fontFamily,
            textMeasurer = textMeasurer,
            activeColor = blendedActive,
            brightEdgeColor = blendedBright,
            unsungColor = blendedUnsung,
            glowColor = swipeGlowColor.copy(alpha = swipeGlowColor.alpha * promoteP),
            fallbackColor = lerp(mutedNextColor, primaryColor, promoteP),
            textAlign = textAlign,
            contentAlignment = contentAlignment,
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                translationY = promoteShiftY
                alpha = (0.76f + 0.24f * promoteP).coerceIn(0f, 1f)
              }
              .testTag("fs_now_playing_single_lyric_text")
          )
        }

        // 3. New upcoming line fades gently into the bottom slot as next line moves up
        if (incomingNextLine != null && promoteP > 0.02f) {
          TwoLineUpcomingRow(
            line = incomingNextLine,
            widthDp = widthDp,
            rowHeightBudgetDp = rowHeightBudgetDp,
            availableWidthPx = availableWidthPx,
            compact = compact,
            fontFamily = fontFamily,
            textMeasurer = textMeasurer,
            color = mutedNextColor,
            textAlign = textAlign,
            contentAlignment = contentAlignment,
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                translationY = slotPitchPx + (1f - promoteP) * 10.dp.toPx()
                alpha = promoteP.coerceIn(0f, 1f)
              }
              .testTag("fs_now_playing_next_lyric_text")
          )
        }
      }
    }
  }
}

private fun fitLyricLineSpec(
  text: String,
  widthDp: Float,
  rowHeightDp: Float,
  availableWidthPx: Float,
  compact: Boolean,
  hasLyrics: Boolean,
  fontFamily: FontFamily,
  textMeasurer: androidx.compose.ui.text.TextMeasurer
): NowPlayingLyricSizeSpec {
  var candidate = computeNowPlayingLyricSizeSpec(
    text = text,
    availableWidthDp = widthDp,
    availableHeightDp = rowHeightDp,
    compact = compact,
    hasLyrics = hasLyrics
  )
  while (candidate.tier.level > 0) {
    val measuredWidth = textMeasurer.measure(
      text = text,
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
  return candidate
}

@Composable
private fun TwoLineActiveRow(
  line: LyricLine,
  lineIndex: Int,
  curSec: Float,
  isStageVisible: Boolean,
  widthDp: Float,
  rowHeightBudgetDp: Float,
  availableWidthPx: Float,
  compact: Boolean,
  fontFamily: FontFamily,
  textMeasurer: androidx.compose.ui.text.TextMeasurer,
  activeColor: Color,
  brightEdgeColor: Color,
  unsungColor: Color,
  glowColor: Color,
  fallbackColor: Color,
  textAlign: TextAlign,
  contentAlignment: Alignment,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val displayText = remember(line.text) { line.text.trim().ifEmpty { "♪" } }
  val lineSpec = remember(displayText, widthDp, rowHeightBudgetDp, compact, fontFamily, availableWidthPx) {
    fitLyricLineSpec(
      text = displayText,
      widthDp = widthDp,
      rowHeightDp = rowHeightBudgetDp,
      availableWidthPx = availableWidthPx,
      compact = compact,
      hasLyrics = true,
      fontFamily = fontFamily,
      textMeasurer = textMeasurer
    )
  }
  val lineProgress = remember(line, curSec) { computeKaraokeLineProgress(line, curSec) }
  val swipeAnnotated = remember(line, curSec, displayText, activeColor, brightEdgeColor, unsungColor, glowColor) {
    if (line.text.isNotBlank()) {
      buildNowPlayingWordSwipeAnnotatedText(
        line = line,
        curSec = curSec,
        activeColor = activeColor,
        brightEdgeColor = brightEdgeColor,
        unsungColor = unsungColor,
        glowColor = glowColor
      )
    } else {
      AnnotatedString(displayText)
    }
  }

  val hScroll = rememberScrollState()
  if (isStageVisible) {
    LaunchedEffect(lineIndex, lineProgress, hScroll.maxValue) {
      if (hScroll.maxValue > 0) {
        val targetPx = (hScroll.maxValue * ((lineProgress - 0.14f) / 0.72f).coerceIn(0f, 1f)).toInt()
        hScroll.scrollTo(targetPx)
      }
    }
  }

  val containerArrangement = if (textAlign == TextAlign.Center) Arrangement.Center else Arrangement.Start
  Box(
    modifier = modifier,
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
          color = fallbackColor,
          textAlign = textAlign,
          platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun TwoLineUpcomingRow(
  line: LyricLine,
  widthDp: Float,
  rowHeightBudgetDp: Float,
  availableWidthPx: Float,
  compact: Boolean,
  fontFamily: FontFamily,
  textMeasurer: androidx.compose.ui.text.TextMeasurer,
  color: Color,
  textAlign: TextAlign,
  contentAlignment: Alignment,
  modifier: Modifier = Modifier
) {
  val displayText = remember(line.text) { line.text.trim().ifEmpty { "♪" } }
  val topMatchSpec = remember(displayText, widthDp, rowHeightBudgetDp, compact, fontFamily, availableWidthPx) {
    fitLyricLineSpec(
      text = displayText,
      widthDp = widthDp,
      rowHeightDp = rowHeightBudgetDp,
      availableWidthPx = availableWidthPx,
      compact = compact,
      hasLyrics = true,
      fontFamily = fontFamily,
      textMeasurer = textMeasurer
    )
  }
  val subTierLevel = (topMatchSpec.tier.level - 1).coerceAtLeast(0)
  val subSpec = remember(subTierLevel, compact) {
    specForLyricSizeTier(NowPlayingLyricSizeTier.entries[subTierLevel], compact = compact)
  }
  val fontSizeSp = minOf(subSpec.fontSizeSp, (topMatchSpec.fontSizeSp * 0.86f)).coerceIn(10.5f, 16.5f)
  val lineHeightSp = (fontSizeSp * 1.24f).coerceAtLeast(subSpec.lineHeightSp * 0.92f)

  Box(
    modifier = modifier,
    contentAlignment = contentAlignment
  ) {
    Text(
      text = displayText,
      style = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = lineHeightSp.sp,
        letterSpacing = subSpec.letterSpacingSp.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        textAlign = textAlign,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
      ),
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.fillMaxWidth()
    )
  }
}
