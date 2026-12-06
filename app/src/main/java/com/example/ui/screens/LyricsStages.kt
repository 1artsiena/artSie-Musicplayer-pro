package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClassicLineEffect
import com.example.model.LyricLine
import com.example.model.LyricsSettings
import com.example.model.WordTiming
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class KineticBeat(
  val words: List<WordTiming>,
  val startSec: Float,
  val endSec: Float,
  val focalIndex: Int
)

private val KINETIC_FILLER_WORDS = setOf(
  "a", "an", "the", "and", "or", "but", "in", "on", "at", "to", "of", "for",
  "is", "are", "was", "were", "be", "it", "its", "my", "your", "our", "their",
  "his", "her", "with", "this", "that", "from", "into", "by", "as", "so", "if",
  "then", "than", "when", "who", "what", "where", "how", "all", "no", "not"
)

private fun normalizeKineticTokens(line: LyricLine): List<WordTiming> {
  val rawWords = if (line.wordTimings.isNotEmpty()) {
    line.wordTimings.mapNotNull { wt ->
      val trimmed = wt.text.trim()
      if (trimmed.isEmpty()) null else wt.copy(text = trimmed)
    }
  } else {
    emptyList()
  }
  if (rawWords.isNotEmpty()) return rawWords

  val split = line.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
  if (split.isEmpty()) return emptyList()
  val start = line.timeSec.coerceAtLeast(0f)
  val end = line.endSec.coerceAtLeast(start + 0.45f)
  val span = (end - start).coerceAtLeast(0.45f)
  val weights = split.map { it.length.coerceAtLeast(2).toFloat() }
  val totalWeight = weights.sum().coerceAtLeast(1f)
  var cursor = start
  return split.mapIndexed { idx, token ->
    val portion = span * (weights[idx] / totalWeight)
    val tokenEnd = if (idx == split.lastIndex) end else (cursor + portion)
    val wt = WordTiming(text = token, startSec = cursor, endSec = tokenEnd.coerceAtLeast(cursor + 0.08f))
    cursor = wt.endSec
    wt
  }
}

private fun cleanWordAlphaLen(raw: String): Int =
  raw.count { it.isLetterOrDigit() }

private fun isKineticFiller(raw: String): Boolean {
  val clean = raw.lowercase(Locale.US).trim { !it.isLetterOrDigit() }
  return clean.isEmpty() || clean in KINETIC_FILLER_WORDS
}

fun buildKineticBeats(line: LyricLine): List<KineticBeat> {
  val tokens = normalizeKineticTokens(line)
  if (tokens.isEmpty()) return emptyList()

  val beats = mutableListOf<KineticBeat>()
  var idx = 0
  while (idx < tokens.size) {
    val group = mutableListOf<WordTiming>()
    val first = tokens[idx]
    group += first
    idx++

    // Long solo focal word (e.g. "PREREQUISITE", "INCOMPETENCE") stands dramatically alone
    if (cleanWordAlphaLen(first.text) < 10) {
      while (idx < tokens.size && group.size < 3) {
        val next = tokens[idx]
        val currentChars = group.sumOf { cleanWordAlphaLen(it.text) }
        val nextChars = cleanWordAlphaLen(next.text)
        val hasContentAlready = group.any { !isKineticFiller(it.text) }

        if (nextChars >= 10) {
          // Allow at most 1 short lead-in filler (like "A", "THE") with a long word, otherwise let it punch solo
          if (group.size == 1 && isKineticFiller(group[0].text) && cleanWordAlphaLen(group[0].text) <= 4) {
            group += next
            idx++
          }
          break
        }

        if (currentChars + nextChars > 16 && hasContentAlready) {
          break
        }
        if (group.size >= 2 && hasContentAlready && !isKineticFiller(next.text)) {
          break
        }

        group += next
        idx++
        if (!isKineticFiller(next.text) && nextChars >= 6 && group.size >= 2) {
          break
        }
      }
    }

    val focalIndex = selectKineticFocalIndex(group)
    val startSec = group.first().startSec
    val endSec = group.last().endSec.coerceAtLeast(startSec + 0.12f)
    beats += KineticBeat(
      words = group,
      startSec = startSec,
      endSec = endSec,
      focalIndex = focalIndex
    )
  }
  return beats
}

private fun selectKineticFocalIndex(group: List<WordTiming>): Int {
  if (group.size <= 1) return 0
  var bestIdx = 0
  var bestScore = -1f
  group.forEachIndexed { idx, wt ->
    val len = cleanWordAlphaLen(wt.text).toFloat()
    val fillerPenalty = if (isKineticFiller(wt.text)) 0.25f else 1.0f
    // Slight tie-break toward center/later word in short phrases (e.g. "WHO MADE", "THE CIRCUS GOT")
    val posBonus = idx * 0.35f
    val score = len * fillerPenalty + posBonus
    if (score > bestScore) {
      bestScore = score
      bestIdx = idx
    }
  }
  return bestIdx
}

@Immutable
data class KineticSpawnSlot(
  val biasX: Float,
  val biasY: Float,
  val textAlign: TextAlign
)

@Immutable
data class KineticSpotlightFrame(
  val showBeat: Boolean,
  val beatIndex: Int,
  val intensity: Float,
  val anchorIndex: Int,
  val slot: KineticSpawnSlot,
  val spotNormX: Float,
  val spotNormY: Float
)

private val KINETIC_INTRO_SLOT = KineticSpawnSlot(
  biasX = 0f,
  biasY = -0.04f,
  textAlign = TextAlign.Center
)

private val KINETIC_SPAWN_ANCHORS = listOf(
  KineticSpawnSlot(biasX = -0.76f, biasY = -0.60f, textAlign = TextAlign.Start),   // Upper Left
  KineticSpawnSlot(biasX = 0.76f, biasY = 0.54f, textAlign = TextAlign.End),       // Lower Right
  KineticSpawnSlot(biasX = 0.72f, biasY = -0.54f, textAlign = TextAlign.End),      // Upper Right
  KineticSpawnSlot(biasX = -0.72f, biasY = 0.56f, textAlign = TextAlign.Start),    // Lower Left
  KineticSpawnSlot(biasX = -0.82f, biasY = -0.04f, textAlign = TextAlign.Start),   // Mid Left
  KineticSpawnSlot(biasX = 0.82f, biasY = 0.08f, textAlign = TextAlign.End),       // Mid Right
  KineticSpawnSlot(biasX = 0.20f, biasY = -0.68f, textAlign = TextAlign.Center),   // Top Center-Right
  KineticSpawnSlot(biasX = -0.20f, biasY = 0.66f, textAlign = TextAlign.Center)    // Bottom Center-Left
)

private fun rawKineticAnchorIndex(lineIndex: Int, beatIndex: Int): Int {
  if (lineIndex <= 0 && beatIndex <= 0) return -1
  var h = (lineIndex * 73 + beatIndex * 139 + (lineIndex xor beatIndex) * 29 + 17) and 0x7FFFFFFF
  h = ((h ushr 4) xor h) and 0x7FFFFFFF
  return h % KINETIC_SPAWN_ANCHORS.size
}

fun selectKineticSpawnSlot(
  lineIndex: Int,
  beatIndex: Int,
  maxWordLen: Int = 6,
  previousAnchorIndex: Int = Int.MIN_VALUE
): Pair<Int, KineticSpawnSlot> {
  if (lineIndex <= 0 && beatIndex <= 0) {
    return -1 to KINETIC_INTRO_SLOT
  }
  var anchorIdx = rawKineticAnchorIndex(lineIndex, beatIndex).coerceIn(0, KINETIC_SPAWN_ANCHORS.lastIndex)
  if (previousAnchorIndex in KINETIC_SPAWN_ANCHORS.indices && anchorIdx == previousAnchorIndex) {
    anchorIdx = (anchorIdx + 3) % KINETIC_SPAWN_ANCHORS.size
  }
  val base = KINETIC_SPAWN_ANCHORS[anchorIdx]
  // Long solo words scale horizontal bias subtly so they stay centered enough to read cleanly without clipping
  val xScale = when {
    maxWordLen >= 12 -> 0.26f
    maxWordLen >= 9 -> 0.54f
    else -> 1f
  }
  val scaledBiasX = (base.biasX * xScale).coerceIn(-0.88f, 0.88f)
  val alignedText = when {
    scaledBiasX < -0.26f -> TextAlign.Start
    scaledBiasX > 0.26f -> TextAlign.End
    else -> TextAlign.Center
  }
  return anchorIdx to KineticSpawnSlot(
    biasX = scaledBiasX,
    biasY = base.biasY,
    textAlign = alignedText
  )
}

fun resolveKineticAnchorIndex(
  lyrics: List<LyricLine>,
  lineIndex: Int,
  beatIndex: Int
): Int {
  if (lineIndex <= 0 && beatIndex <= 0) return -1
  val startLine = (lineIndex - 3).coerceAtLeast(0)
  var prevAnchor = Int.MIN_VALUE
  for (li in startLine..lineIndex) {
    val line = lyrics.getOrNull(li) ?: continue
    val lineBeatsCount = if (li == lineIndex) {
      (beatIndex + 1).coerceAtLeast(1)
    } else {
      buildKineticBeats(line).size.coerceAtLeast(1)
    }
    val maxBeat = if (li == lineIndex) beatIndex else lineBeatsCount - 1
    for (bi in 0..maxBeat) {
      val maxLen = if (li == lineIndex && bi == beatIndex) 6 else 6
      prevAnchor = selectKineticSpawnSlot(
        lineIndex = li,
        beatIndex = bi,
        maxWordLen = maxLen,
        previousAnchorIndex = prevAnchor
      ).first
    }
  }
  return prevAnchor
}

fun computeKineticSpotlightFrame(
  lyrics: List<LyricLine>,
  activeIndex: Int,
  curSec: Float,
  beats: List<KineticBeat>
): KineticSpotlightFrame {
  if (lyrics.isEmpty() || beats.isEmpty()) {
    return KineticSpotlightFrame(
      showBeat = false,
      beatIndex = 0,
      intensity = 0f,
      anchorIndex = -1,
      slot = KINETIC_INTRO_SLOT,
      spotNormX = 0.5f,
      spotNormY = 0.5f
    )
  }

  val clampedActive = activeIndex.coerceIn(0, lyrics.lastIndex)
  var activeBeatIndex = 0
  for (i in beats.indices) {
    if (curSec >= beats[i].startSec - 0.06f) {
      activeBeatIndex = i
    } else {
      break
    }
  }

  val beat = beats[activeBeatIndex]
  val maxWordLen = beat.words.maxOfOrNull { cleanWordAlphaLen(it.text) } ?: 6
  val prevAnchor = when {
    activeBeatIndex > 0 -> resolveKineticAnchorIndex(lyrics, clampedActive, activeBeatIndex - 1)
    clampedActive > 0 -> {
      val prevBeats = buildKineticBeats(lyrics[clampedActive - 1])
      resolveKineticAnchorIndex(lyrics, clampedActive - 1, (prevBeats.size - 1).coerceAtLeast(0))
    }
    else -> Int.MIN_VALUE
  }
  val (anchorIdx, slot) = selectKineticSpawnSlot(
    lineIndex = clampedActive,
    beatIndex = activeBeatIndex,
    maxWordLen = maxWordLen,
    previousAnchorIndex = prevAnchor
  )

  val spotNormX = (0.5f + slot.biasX * 0.28f).coerceIn(0.22f, 0.78f)
  val spotNormY = (0.5f + slot.biasY * 0.24f).coerceIn(0.24f, 0.76f)

  val enterStart = beat.startSec - 0.10f
  val sustainEnd = beat.endSec + 0.06f
  val fadeOutEnd = beat.endSec + 0.36f

  val showBeat = curSec in enterStart..fadeOutEnd
  val intensity = when {
    !showBeat -> 0f
    curSec < beat.startSec + 0.08f -> {
      val attackSpan = (beat.startSec + 0.08f - enterStart).coerceAtLeast(0.05f)
      ((curSec - enterStart) / attackSpan).coerceIn(0f, 1f)
    }
    curSec <= sustainEnd -> {
      val activeWordHit = beat.words.any { curSec in (it.startSec - 0.05f)..(it.endSec + 0.07f) }
      if (activeWordHit) 1f else 0.62f
    }
    else -> {
      val releaseSpan = (fadeOutEnd - sustainEnd).coerceAtLeast(0.05f)
      (1f - (curSec - sustainEnd) / releaseSpan).coerceIn(0f, 1f)
    }
  }

  return KineticSpotlightFrame(
    showBeat = showBeat,
    beatIndex = activeBeatIndex,
    intensity = intensity,
    anchorIndex = anchorIdx,
    slot = slot,
    spotNormX = spotNormX,
    spotNormY = spotNormY
  )
}

@Composable
fun ClassicLineLyricsStage(
  lyrics: List<LyricLine>,
  activeIndex: Int,
  ls: LyricsSettings,
  fontFamily: FontFamily,
  isLandscape: Boolean,
  isSplitPane: Boolean,
  onSeekToMs: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val listState = rememberLazyListState()
  val clampedActive = activeIndex.coerceIn(0, lyrics.lastIndex)

  LaunchedEffect(clampedActive, lyrics.size) {
    if (lyrics.isNotEmpty() && clampedActive in lyrics.indices) {
      val targetScroll = (clampedActive - 1).coerceAtLeast(0)
      listState.animateScrollToItem(index = targetScroll)
    }
  }

  val highlightColor = Color(ls.classicHighlightColorHex)
  val inactiveColor = Color(ls.classicInactiveColorHex)
  val inactiveAlpha = ls.classicInactiveOpacity.coerceIn(0.15f, 0.80f)
  val align = if (ls.classicCenterAlign) TextAlign.Center else TextAlign.Start
  val colAlign = if (ls.classicCenterAlign) Alignment.CenterHorizontally else Alignment.Start
  val strokeEnabled = ls.strokeEnabled && ls.strokeWidthPx > 0f
  val baseStrokeColor = Color(ls.baseStrokeColorHex)
  val highlightStrokeColor = Color(ls.highlightStrokeColorHex)
  val density = LocalDensity.current
  val activeStrokePx = if (strokeEnabled) with(density) { ls.strokeWidthPx.dp.toPx() } else 0f
  val inactiveStrokePx = if (strokeEnabled) with(density) { (ls.strokeWidthPx * 0.72f).coerceAtLeast(0.8f).dp.toPx() } else 0f
  val baseShadow = if (ls.shadowEnabled) {
    Shadow(
      color = Color(ls.shadowColorHex).copy(alpha = ls.shadowOpacity.coerceIn(0f, 1f)),
      offset = Offset(0f, ls.shadowOffsetYDp * 2f),
      blurRadius = ls.shadowBlurDp * 2f
    )
  } else null

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.Center
  ) {
    val verticalSpacerPad = (maxHeight * 0.24f).coerceIn(48.dp, 160.dp)
    LazyColumn(
      state = listState,
      modifier = Modifier
        .then(if (isLandscape && !isSplitPane) Modifier.widthIn(max = 560.dp) else Modifier)
        .fillMaxSize()
        .testTag("classic_lyrics_list"),
      contentPadding = PaddingValues(
        start = if (isLandscape) 14.dp else 16.dp,
        end = if (isLandscape) 14.dp else 16.dp,
        top = verticalSpacerPad,
        bottom = verticalSpacerPad
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = colAlign
    ) {
      itemsIndexed(
        items = lyrics,
        key = { idx, line -> "classic_${idx}_${line.timeSec}" }
      ) { index, line ->
        val isCurrent = index == clampedActive
        val targetScale = when (ls.classicEffect) {
          ClassicLineEffect.SPOTLIGHT_SCALE -> if (isCurrent) 1.07f else 0.94f
          ClassicLineEffect.SMOOTH_FADE -> if (isCurrent) 1.02f else 0.96f
          ClassicLineEffect.PILL_BAR -> if (isCurrent) 1.03f else 0.96f
          ClassicLineEffect.DEPTH_BLUR -> if (isCurrent) 1.05f else 0.94f
        }
        val lineScale by animateFloatAsState(
          targetValue = targetScale,
          animationSpec = spring(stiffness = 340f, dampingRatio = 0.80f),
          label = "classicLineScale"
        )
        val lineAlpha by animateFloatAsState(
          targetValue = if (isCurrent) 1f else inactiveAlpha,
          animationSpec = tween(240),
          label = "classicLineAlpha"
        )
        val blurRadiusDp: Dp = if (ls.classicEffect == ClassicLineEffect.DEPTH_BLUR && !isCurrent) {
          2.2.dp
        } else {
          0.dp
        }
        val activeShadow = if (isCurrent && ls.classicEffect == ClassicLineEffect.SPOTLIGHT_SCALE) {
          Shadow(
            color = highlightColor.copy(alpha = 0.72f),
            offset = Offset.Zero,
            blurRadius = 24f
          )
        } else {
          baseShadow
        }

        val pillBg = if (isCurrent && ls.classicEffect == ClassicLineEffect.PILL_BAR) {
          highlightColor.copy(alpha = 0.14f)
        } else {
          Color.Transparent
        }
        val pillBorder = if (isCurrent && ls.classicEffect == ClassicLineEffect.PILL_BAR) {
          BorderStroke(1.dp, highlightColor.copy(alpha = 0.30f))
        } else {
          null
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = pillBg,
          border = pillBorder,
          shadowElevation = 0.dp,
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              scaleX = lineScale
              scaleY = lineScale
              alpha = lineAlpha
            }
            .then(
              if (blurRadiusDp > 0.dp) {
                Modifier.blur(radius = blurRadiusDp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
              } else {
                Modifier
              }
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSeekToMs((line.timeSec * 1000f).toLong()) }
            .minimumInteractiveComponentSize()
            .testTag("classic_lyric_line_$index")
        ) {
          val textColor = if (isCurrent) highlightColor else inactiveColor
          val strokeColor = if (isCurrent) highlightStrokeColor else baseStrokeColor
          val strokePx = if (isCurrent) activeStrokePx else inactiveStrokePx
          val fontSize = (if (isCurrent) ls.textSizeSp else (ls.textSizeSp * 0.88f).coerceAtLeast(13f)).sp
          val lineHeight = (fontSize.value * 1.32f).sp
          val weight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Medium

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = if (ls.classicCenterAlign) Alignment.Center else Alignment.CenterStart
          ) {
            if (strokePx > 0f) {
              Text(
                text = line.text,
                style = TextStyle(
                  fontFamily = fontFamily,
                  fontSize = fontSize,
                  fontWeight = weight,
                  lineHeight = lineHeight,
                  color = strokeColor,
                  textAlign = align,
                  drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round)
                ),
                modifier = Modifier.fillMaxWidth()
              )
            }
            Text(
              text = line.text,
              style = TextStyle(
                fontFamily = fontFamily,
                fontSize = fontSize,
                fontWeight = weight,
                lineHeight = lineHeight,
                color = textColor,
                textAlign = align,
                shadow = activeShadow
              ),
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }
  }
}

@Composable
fun KineticSpotlightLyricsStage(
  lyrics: List<LyricLine>,
  activeIndex: Int,
  curSec: Float,
  ls: LyricsSettings,
  fontFamily: FontFamily,
  isLandscape: Boolean,
  onSeekToMs: (Long) -> Unit,
  precomputedBeats: List<KineticBeat>? = null,
  precomputedFrame: KineticSpotlightFrame? = null,
  modifier: Modifier = Modifier
) {
  val clampedActive = activeIndex.coerceIn(0, lyrics.lastIndex)
  val activeLine = lyrics[clampedActive]

  val beats = precomputedBeats ?: remember(activeLine) { buildKineticBeats(activeLine) }
  val frame = precomputedFrame ?: remember(lyrics, clampedActive, curSec, beats) {
    computeKineticSpotlightFrame(lyrics, clampedActive, curSec, beats)
  }

  val textColor = Color(ls.kineticTextColorHex)
  val glowColor = Color(ls.kineticGlowColorHex)
  val glowIntensity = ls.kineticGlowIntensity.coerceIn(0f, 1f)
  val strokeEnabled = ls.strokeEnabled && ls.strokeWidthPx > 0f
  val strokeColor = Color(ls.highlightStrokeColorHex)
  val strokeWidthPx = if (strokeEnabled) {
    with(LocalDensity.current) { (ls.strokeWidthPx * 0.75f).coerceAtLeast(1f).dp.toPx() }
  } else 0f

  val smoothSpotlightIntensity by animateFloatAsState(
    targetValue = frame.intensity,
    animationSpec = tween(durationMillis = if (frame.intensity > 0.4f) 90 else 210),
    label = "kineticStageGlowIntensity"
  )
  val smoothSpotX by animateFloatAsState(
    targetValue = frame.spotNormX,
    animationSpec = tween(durationMillis = 190),
    label = "kineticStageSpotX"
  )
  val smoothSpotY by animateFloatAsState(
    targetValue = frame.spotNormY,
    animationSpec = tween(durationMillis = 190),
    label = "kineticStageSpotY"
  )

  val beatKey = when {
    !frame.showBeat -> "idle_$clampedActive"
    beats.isEmpty() -> "line_$clampedActive"
    else -> "${clampedActive}_${frame.beatIndex}"
  }
  val prevLine = lyrics.getOrNull(clampedActive - 1)
  val nextLine = lyrics.getOrNull(clampedActive + 1)

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = if (isLandscape) 18.dp else 12.dp)
      .testTag("kinetic_spotlight_stage"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    // Subtle previous line tap-back pill
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
      contentAlignment = Alignment.Center
    ) {
      if (prevLine != null) {
        Text(
          text = prevLine.text,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = textColor.copy(alpha = 0.30f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { onSeekToMs((prevLine.timeSec * 1000f).toLong()) }
            .padding(horizontal = 12.dp, vertical = 4.dp)
        )
      }
    }

    // Dynamic Multi-Position Kinetic Spotlight Canvas
    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.Center
    ) {
      val stageMaxWidth = maxWidth
      if (glowIntensity > 0.02f && smoothSpotlightIntensity > 0.01f) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val spotCenter = Offset(size.width * smoothSpotX, size.height * smoothSpotY)
          val radius = size.minDimension * (0.38f + glowIntensity * 0.22f)
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                glowColor.copy(alpha = 0.38f * glowIntensity * smoothSpotlightIntensity),
                glowColor.copy(alpha = 0.14f * glowIntensity * smoothSpotlightIntensity),
                Color.Transparent
              ),
              center = spotCenter,
              radius = radius
            ),
            radius = radius,
            center = spotCenter
          )
        }
      }

      AnimatedContent(
        targetState = beatKey,
        transitionSpec = {
          val enter = scaleIn(
            initialScale = 0.82f,
            animationSpec = spring(stiffness = 540f, dampingRatio = 0.72f)
          ) + fadeIn(animationSpec = tween(130))
          val exit = scaleOut(
            targetScale = 1.07f,
            animationSpec = tween(120)
          ) + fadeOut(animationSpec = tween(110))
          (enter togetherWith exit).using(SizeTransform(clip = false))
        },
        label = "kineticBeatTransition",
        modifier = Modifier.fillMaxSize()
      ) { key ->
        when {
          key.startsWith("idle_") -> {
            Spacer(modifier = Modifier.fillMaxSize())
          }
          key.startsWith("line_") -> {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
              contentAlignment = Alignment.Center
            ) {
              KineticPlainFallbackWord(
                rawText = activeLine.text,
                allCaps = ls.kineticAllCaps,
                textSizeSp = ls.textSizeSp,
                fontFamily = fontFamily,
                textColor = textColor,
                glowColor = glowColor,
                glowIntensity = glowIntensity,
                strokeColor = strokeColor,
                strokeWidthPx = strokeWidthPx
              )
            }
          }
          else -> {
            val parts = key.split("_")
            val targetLineIdx = parts.getOrNull(0)?.toIntOrNull() ?: clampedActive
            val targetBeatIdx = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val targetBeats = if (targetLineIdx == clampedActive) {
              beats
            } else {
              lyrics.getOrNull(targetLineIdx)?.let { buildKineticBeats(it) }.orEmpty()
            }
            val targetBeat = targetBeats.getOrNull(targetBeatIdx)

            if (targetBeat == null) {
              Spacer(modifier = Modifier.fillMaxSize())
            } else {
              val targetMaxLen = targetBeat.words.maxOfOrNull { cleanWordAlphaLen(it.text) } ?: 6
              val prevTargetAnchor = when {
                targetBeatIdx > 0 -> resolveKineticAnchorIndex(lyrics, targetLineIdx, targetBeatIdx - 1)
                targetLineIdx > 0 -> {
                  val pb = buildKineticBeats(lyrics[targetLineIdx - 1])
                  resolveKineticAnchorIndex(lyrics, targetLineIdx - 1, (pb.size - 1).coerceAtLeast(0))
                }
                else -> Int.MIN_VALUE
              }
              val (_, slot) = selectKineticSpawnSlot(
                lineIndex = targetLineIdx,
                beatIndex = targetBeatIdx,
                maxWordLen = targetMaxLen,
                previousAnchorIndex = prevTargetAnchor
              )
              val colAlign = when (slot.textAlign) {
                TextAlign.Start -> Alignment.Start
                TextAlign.End -> Alignment.End
                else -> Alignment.CenterHorizontally
              }
              val stackMaxWidth = stageMaxWidth * if (abs(slot.biasX) > 0.35f) 0.80f else 0.94f

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(
                    horizontal = if (isLandscape) 14.dp else 8.dp,
                    vertical = 10.dp
                  ),
                contentAlignment = BiasAlignment(slot.biasX, slot.biasY)
              ) {
                KineticBeatStack(
                  beat = targetBeat,
                  curSec = curSec,
                  allCaps = ls.kineticAllCaps,
                  baseSizeSp = ls.textSizeSp,
                  fontFamily = fontFamily,
                  textColor = textColor,
                  glowColor = glowColor,
                  glowIntensity = glowIntensity,
                  strokeColor = strokeColor,
                  strokeWidthPx = strokeWidthPx,
                  horizontalAlignment = colAlign,
                  textAlign = slot.textAlign,
                  maxWidthDp = stackMaxWidth
                )
              }
            }
          }
        }
      }
    }

    // Subtle upcoming line tap-forward pill + line progress bar
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (nextLine != null) {
        Text(
          text = nextLine.text,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = textColor.copy(alpha = 0.38f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { onSeekToMs((nextLine.timeSec * 1000f).toLong()) }
            .padding(horizontal = 12.dp, vertical = 4.dp)
        )
      }

      val lineSpan = (activeLine.endSec - activeLine.timeSec).coerceAtLeast(0.4f)
      val lineProgress = ((curSec - activeLine.timeSec) / lineSpan).coerceIn(0f, 1f)
      Box(
        modifier = Modifier
          .widthIn(max = 180.dp)
          .fillMaxWidth(0.45f)
          .height(3.dp)
          .clip(CircleShape)
          .background(textColor.copy(alpha = 0.14f))
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(lineProgress)
            .height(3.dp)
            .clip(CircleShape)
            .background(glowColor.copy(alpha = 0.85f))
        )
      }
    }
  }
}

@Composable
private fun KineticBeatStack(
  beat: KineticBeat,
  curSec: Float,
  allCaps: Boolean,
  baseSizeSp: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float,
  horizontalAlignment: Alignment.Horizontal,
  textAlign: TextAlign,
  maxWidthDp: Dp
) {
  val beforeWords = beat.words.subList(0, beat.focalIndex)
  val focalWord = beat.words[beat.focalIndex]
  val afterWords = if (beat.focalIndex + 1 < beat.words.size) {
    beat.words.subList(beat.focalIndex + 1, beat.words.size)
  } else {
    emptyList()
  }

  val focalBaseSp = (baseSizeSp * 1.44f).coerceIn(26f, 70f)
  val cleanLen = cleanWordAlphaLen(focalWord.text)
  val fittedFocalSp = when {
    cleanLen >= 13 -> (focalBaseSp * 0.66f).coerceAtLeast(22f)
    cleanLen >= 10 -> (focalBaseSp * 0.76f).coerceAtLeast(24f)
    cleanLen >= 8 -> (focalBaseSp * 0.86f).coerceAtLeast(26f)
    else -> focalBaseSp
  }
  val topSizeSp = (fittedFocalSp * 0.48f).coerceIn(14f, 32f)
  val bottomSizeSp = (fittedFocalSp * 0.56f).coerceIn(15f, 36f)

  val boxAlign = when (textAlign) {
    TextAlign.Start -> Alignment.CenterStart
    TextAlign.End -> Alignment.CenterEnd
    else -> Alignment.Center
  }

  Column(
    modifier = Modifier
      .widthIn(max = maxWidthDp)
      .wrapContentSize()
      .padding(horizontal = 4.dp),
    horizontalAlignment = horizontalAlignment,
    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
  ) {
    if (beforeWords.isNotEmpty()) {
      KineticWordRow(
        words = beforeWords,
        curSec = curSec,
        allCaps = allCaps,
        fontSizeSp = topSizeSp,
        fontWeight = FontWeight.Bold,
        letterSpacingSp = 1.4f,
        fontFamily = fontFamily,
        textColor = textColor,
        glowColor = glowColor,
        glowIntensity = glowIntensity,
        strokeColor = strokeColor,
        strokeWidthPx = strokeWidthPx * 0.75f,
        textAlign = textAlign,
        boxAlignment = boxAlign
      )
    }

    KineticFocalWordText(
      word = focalWord,
      curSec = curSec,
      allCaps = allCaps,
      fontSizeSp = fittedFocalSp,
      fontFamily = fontFamily,
      textColor = textColor,
      glowColor = glowColor,
      glowIntensity = glowIntensity,
      strokeColor = strokeColor,
      strokeWidthPx = strokeWidthPx,
      textAlign = textAlign,
      boxAlignment = boxAlign
    )

    if (afterWords.isNotEmpty()) {
      KineticWordRow(
        words = afterWords,
        curSec = curSec,
        allCaps = allCaps,
        fontSizeSp = bottomSizeSp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacingSp = 1.1f,
        fontFamily = fontFamily,
        textColor = textColor,
        glowColor = glowColor,
        glowIntensity = glowIntensity,
        strokeColor = strokeColor,
        strokeWidthPx = strokeWidthPx * 0.8f,
        textAlign = textAlign,
        boxAlignment = boxAlign
      )
    }
  }
}

@Composable
private fun KineticWordRow(
  words: List<WordTiming>,
  curSec: Float,
  allCaps: Boolean,
  fontSizeSp: Float,
  fontWeight: FontWeight,
  letterSpacingSp: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float,
  textAlign: TextAlign,
  boxAlignment: Alignment
) {
  val annotated = remember(words, curSec, allCaps, glowIntensity, textColor, glowColor) {
    buildAnnotatedString {
      words.forEachIndexed { idx, wt ->
        if (idx > 0) append(" ")
        val reached = curSec >= wt.startSec - 0.04f
        val isActive = curSec in (wt.startSec - 0.04f)..(wt.endSec + 0.06f)
        val display = if (allCaps) wt.text.uppercase(Locale.US) else wt.text
        val alpha = when {
          isActive -> 1f
          reached -> 0.92f
          else -> 0.16f
        }
        val shadow = if (isActive && glowIntensity > 0.05f) {
          Shadow(
            color = glowColor.copy(alpha = 0.95f * glowIntensity),
            offset = Offset.Zero,
            blurRadius = 28f * glowIntensity
          )
        } else if (reached && glowIntensity > 0.05f) {
          Shadow(
            color = glowColor.copy(alpha = 0.48f * glowIntensity),
            offset = Offset.Zero,
            blurRadius = 15f * glowIntensity
          )
        } else null

        withStyle(
          SpanStyle(
            color = textColor.copy(alpha = alpha),
            shadow = shadow
          )
        ) {
          append(display)
        }
      }
    }
  }

  val anyReached = words.any { curSec >= it.startSec - 0.04f }
  val popScale by animateFloatAsState(
    targetValue = if (anyReached) 1f else 0.92f,
    animationSpec = spring(stiffness = 480f, dampingRatio = 0.72f),
    label = "kineticSubRowPop"
  )

  Box(
    modifier = Modifier
      .wrapContentWidth()
      .graphicsLayer {
        scaleX = popScale
        scaleY = popScale
      },
    contentAlignment = boxAlignment
  ) {
    if (strokeWidthPx > 0f && anyReached) {
      val plain = words.joinToString(" ") { if (allCaps) it.text.uppercase(Locale.US) else it.text }
      Text(
        text = plain,
        style = TextStyle(
          fontFamily = fontFamily,
          fontSize = fontSizeSp.sp,
          fontWeight = fontWeight,
          letterSpacing = letterSpacingSp.sp,
          lineHeight = (fontSizeSp * 1.08f).sp,
          color = strokeColor.copy(alpha = 0.7f),
          textAlign = textAlign,
          drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round),
          platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
    Text(
      text = annotated,
      style = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        fontWeight = fontWeight,
        letterSpacing = letterSpacingSp.sp,
        lineHeight = (fontSizeSp * 1.08f).sp,
        textAlign = textAlign,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
      ),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun KineticFocalWordText(
  word: WordTiming,
  curSec: Float,
  allCaps: Boolean,
  fontSizeSp: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float,
  textAlign: TextAlign,
  boxAlignment: Alignment
) {
  val reached = curSec >= word.startSec - 0.04f
  val isActive = curSec in (word.startSec - 0.04f)..(word.endSec + 0.08f)
  val popScale by animateFloatAsState(
    targetValue = when {
      isActive -> 1.05f
      reached -> 1.0f
      else -> 0.84f
    },
    animationSpec = spring(stiffness = 520f, dampingRatio = 0.68f),
    label = "kineticFocalPop"
  )
  val alpha by animateFloatAsState(
    targetValue = if (reached) 1f else 0.14f,
    animationSpec = tween(110),
    label = "kineticFocalAlpha"
  )

  val display = if (allCaps) word.text.uppercase(Locale.US) else word.text
  val focalShadow = if (reached && glowIntensity > 0.04f) {
    Shadow(
      color = glowColor.copy(alpha = (if (isActive) 0.98f else 0.68f) * glowIntensity),
      offset = Offset.Zero,
      blurRadius = (if (isActive) 46f else 26f) * glowIntensity
    )
  } else null

  Box(
    modifier = Modifier
      .wrapContentWidth()
      .graphicsLayer {
        scaleX = popScale
        scaleY = popScale
        this.alpha = alpha
      },
    contentAlignment = boxAlignment
  ) {
    if (strokeWidthPx > 0f && reached) {
      Text(
        text = display,
        style = TextStyle(
          fontFamily = fontFamily,
          fontSize = fontSizeSp.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = (-0.5).sp,
          lineHeight = (fontSizeSp * 0.98f).sp,
          color = strokeColor.copy(alpha = 0.72f),
          textAlign = textAlign,
          drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round),
          platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
    Text(
      text = display,
      style = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.5).sp,
        lineHeight = (fontSizeSp * 0.98f).sp,
        color = textColor,
        textAlign = textAlign,
        shadow = focalShadow,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
      ),
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun KineticPlainFallbackWord(
  rawText: String,
  allCaps: Boolean,
  textSizeSp: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float
) {
  val display = if (allCaps) rawText.uppercase(Locale.US) else rawText
  val focalShadow = if (glowIntensity > 0.04f) {
    Shadow(
      color = glowColor.copy(alpha = 0.92f * glowIntensity),
      offset = Offset.Zero,
      blurRadius = 36f * glowIntensity
    )
  } else null
  val sp = (textSizeSp * 1.15f).coerceIn(20f, 52f)
  Box(modifier = Modifier.wrapContentWidth(), contentAlignment = Alignment.Center) {
    if (strokeWidthPx > 0f) {
      Text(
        text = display,
        style = TextStyle(
          fontFamily = fontFamily,
          fontSize = sp.sp,
          fontWeight = FontWeight.Black,
          color = strokeColor.copy(alpha = 0.7f),
          textAlign = TextAlign.Center,
          drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)
        )
      )
    }
    Text(
      text = display,
      style = TextStyle(
        fontFamily = fontFamily,
        fontSize = sp.sp,
        fontWeight = FontWeight.Black,
        color = textColor,
        textAlign = TextAlign.Center,
        shadow = focalShadow
      )
    )
  }
}
