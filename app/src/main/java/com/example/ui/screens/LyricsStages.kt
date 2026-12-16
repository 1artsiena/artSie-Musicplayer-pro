package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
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
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClassicLineEffect
import com.example.model.DuetPart
import com.example.model.KineticWordSizeTier
import com.example.model.LyricLine
import com.example.model.LyricsSettings
import com.example.model.WordTiming
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Immutable
data class KineticLineRow(
  val words: List<WordTiming>,
  val startSec: Float = words.first().startSec,
  val endSec: Float = words.last().endSec.coerceAtLeast(startSec + 0.08f)
) {
  val displayText: String get() = words.joinToString(" ") { it.text }
}

@Immutable
data class KineticBeat(
  val words: List<WordTiming>,
  val startSec: Float,
  val endSec: Float,
  val focalIndex: Int,
  val wordTiers: List<KineticWordSizeTier> = emptyList(),
  val lines: List<KineticLineRow> = words.map { KineticLineRow(listOf(it)) }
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

private fun isShortKineticWord(raw: String): Boolean =
  cleanWordAlphaLen(raw) in 1..3

private fun isLongKineticWord(raw: String): Boolean =
  cleanWordAlphaLen(raw) >= 7

private fun rowHasLongWord(row: KineticLineRow): Boolean =
  row.words.any { isLongKineticWord(it.text) }

private fun rowHasMultiCharWord(row: KineticLineRow): Boolean =
  row.words.size > 1 || row.words.any { cleanWordAlphaLen(it.text) >= 2 }

private fun pairShortKineticLines(tokens: List<WordTiming>): List<KineticLineRow> {
  if (tokens.isEmpty()) return emptyList()
  val rows = mutableListOf<KineticLineRow>()
  var i = 0
  while (i < tokens.size) {
    val cur = tokens[i]
    val next = tokens.getOrNull(i + 1)
    val canPairWithNext = next != null &&
      isShortKineticWord(cur.text) &&
      isShortKineticWord(next.text) &&
      (next.startSec - cur.endSec) <= 2.0f
    if (canPairWithNext && next != null) {
      rows += KineticLineRow(
        words = listOf(cur, next),
        startSec = cur.startSec,
        endSec = next.endSec.coerceAtLeast(cur.startSec + 0.12f)
      )
      i += 2
    } else {
      rows += KineticLineRow(
        words = listOf(cur),
        startSec = cur.startSec,
        endSec = cur.endSec.coerceAtLeast(cur.startSec + 0.08f)
      )
      i += 1
    }
  }
  return rows
}

private val KINETIC_3_TIER_PERMUTATIONS = listOf(
  listOf(KineticWordSizeTier.LARGE, KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM),
  listOf(KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE, KineticWordSizeTier.SMALL),
  listOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE),
  listOf(KineticWordSizeTier.LARGE, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.SMALL),
  listOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.LARGE, KineticWordSizeTier.MEDIUM),
  listOf(KineticWordSizeTier.MEDIUM, KineticWordSizeTier.SMALL, KineticWordSizeTier.LARGE)
)

private val KINETIC_2_TIER_PERMUTATIONS = listOf(
  listOf(KineticWordSizeTier.LARGE, KineticWordSizeTier.SMALL),
  listOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.LARGE),
  listOf(KineticWordSizeTier.LARGE, KineticWordSizeTier.MEDIUM),
  listOf(KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE)
)

private fun buildKineticBeatsFromTokens(
  tokens: List<WordTiming>,
  lineIndex: Int = 0
): List<KineticBeat> {
  val lineRows = pairShortKineticLines(tokens)
  if (lineRows.isEmpty()) return emptyList()

  val beats = mutableListOf<KineticBeat>()
  var idx = 0
  var beatIndex = 0
  var previousLargeIndex = -1
  while (idx < lineRows.size) {
    val endIdx = (idx + 3).coerceAtMost(lineRows.size)
    val rowGroup = lineRows.subList(idx, endIdx).toList()
    idx = endIdx

    val tiers = selectKineticRowTiers(
      rows = rowGroup,
      lineIndex = lineIndex,
      beatIndex = beatIndex,
      previousLargeIndex = previousLargeIndex
    )
    val focalIndex = when {
      KineticWordSizeTier.LARGE in tiers -> tiers.indexOf(KineticWordSizeTier.LARGE)
      KineticWordSizeTier.MEDIUM in tiers -> tiers.indexOf(KineticWordSizeTier.MEDIUM)
      else -> beatIndex % rowGroup.size
    }.coerceIn(0, rowGroup.lastIndex)
    previousLargeIndex = tiers.indexOf(KineticWordSizeTier.LARGE)
    beatIndex++
    val flatWords = rowGroup.flatMap { it.words }
    val startSec = flatWords.first().startSec
    val endSec = flatWords.last().endSec.coerceAtLeast(startSec + 0.12f)
    beats += KineticBeat(
      words = flatWords,
      startSec = startSec,
      endSec = endSec,
      focalIndex = focalIndex,
      wordTiers = tiers,
      lines = rowGroup
    )
  }
  return beats
}

fun buildKineticSongBeats(lyrics: List<LyricLine>): List<KineticBeat> {
  if (lyrics.isEmpty()) return emptyList()
  val allTokens = lyrics.flatMap { normalizeKineticTokens(it) }
  return buildKineticBeatsFromTokens(allTokens, lineIndex = 0)
}

fun buildKineticBeats(line: LyricLine, lineIndex: Int = 0): List<KineticBeat> {
  val tokens = normalizeKineticTokens(line)
  return buildKineticBeatsFromTokens(tokens, lineIndex = lineIndex)
}

private fun selectKineticRowTiers(
  rows: List<KineticLineRow>,
  lineIndex: Int = 0,
  beatIndex: Int = 0,
  previousLargeIndex: Int = -1
): List<KineticWordSizeTier> {
  if (rows.isEmpty()) return emptyList()
  val allowedScaleIndices = rows.indices.filter { !rowHasLongWord(rows[it]) }.toSet()
  val longRowCount = rows.size - allowedScaleIndices.size
  if (rows.size <= 1) {
    return listOf(
      if (allowedScaleIndices.isEmpty()) KineticWordSizeTier.SMALL else KineticWordSizeTier.LARGE
    )
  }

  var hash = (lineIndex * 131 + beatIndex * 313 + 29) and 0x7FFFFFFF
  rows.forEachIndexed { idx, row ->
    hash = ((hash * 33) xor (row.displayText.hashCode() + idx * 17)) and 0x7FFFFFFF
  }

  if (rows.size == 2) {
    if (allowedScaleIndices.size == 1) {
      val shortIdx = allowedScaleIndices.first()
      val shortTier = if (shortIdx != previousLargeIndex) {
        KineticWordSizeTier.LARGE
      } else {
        KineticWordSizeTier.MEDIUM
      }
      return List(2) { idx -> if (idx == shortIdx) shortTier else KineticWordSizeTier.SMALL }
    }
    // When both lines have 7+ letters, apply random tiered sizing instead of collapsing all lines to 1x
    val candidateIndices = if (allowedScaleIndices.isEmpty()) rows.indices.toSet() else allowedScaleIndices
    val validLarge = candidateIndices.filter { rowHasMultiCharWord(rows[it]) }.toSet()
      .ifEmpty { candidateIndices }
    val nonOneChar = KINETIC_2_TIER_PERMUTATIONS.filter {
      it.indexOf(KineticWordSizeTier.LARGE) in validLarge
    }.ifEmpty { KINETIC_2_TIER_PERMUTATIONS }
    val varied = nonOneChar.filter {
      it.indexOf(KineticWordSizeTier.LARGE) != previousLargeIndex
    }.ifEmpty { nonOneChar }
    return varied[hash % varied.size]
  }

  // 3 rows:
  // If only 1 long line exists (longRowCount == 1), keep that single 7+ letter line SMALL
  // and give the remaining 2 shorter lines LARGE & MEDIUM.
  if (longRowCount == 1) {
    val scaleCompliant = KINETIC_3_TIER_PERMUTATIONS.filter { perm ->
      perm.indices.all { idx ->
        idx in allowedScaleIndices || perm[idx] == KineticWordSizeTier.SMALL
      }
    }.ifEmpty { KINETIC_3_TIER_PERMUTATIONS }

    val validLargeIndices = allowedScaleIndices
      .filter { rowHasMultiCharWord(rows[it]) }
      .ifEmpty { allowedScaleIndices.toList() }
      .toSet()

    val nonOneCharPerms = scaleCompliant.filter { perm ->
      perm.indexOf(KineticWordSizeTier.LARGE) in validLargeIndices
    }.ifEmpty { scaleCompliant }

    val variedPerms = nonOneCharPerms.filter { perm ->
      perm.indexOf(KineticWordSizeTier.LARGE) != previousLargeIndex
    }.ifEmpty { nonOneCharPerms }

    return variedPerms[hash % variedPerms.size]
  }

  // When 2 or 3 lines in a 3-line beat have 7+ letters (or when 0 lines do),
  // apply random 3-size (SMALL, MEDIUM, LARGE) across all 3 lines so it won't collapse to 1x for all lines.
  val preferredLargeCandidates = if (allowedScaleIndices.isNotEmpty()) {
    allowedScaleIndices
  } else {
    rows.indices.filter { rowHasMultiCharWord(rows[it]) }.toSet().ifEmpty { rows.indices.toSet() }
  }
  val nonOneCharPerms = KINETIC_3_TIER_PERMUTATIONS.filter { perm ->
    perm.indexOf(KineticWordSizeTier.LARGE) in preferredLargeCandidates
  }.ifEmpty { KINETIC_3_TIER_PERMUTATIONS }

  val variedPerms = nonOneCharPerms.filter { perm ->
    perm.indexOf(KineticWordSizeTier.LARGE) != previousLargeIndex
  }.ifEmpty { nonOneCharPerms }

  return variedPerms[hash % variedPerms.size]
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
  val spotNormY: Float,
  val expandScale: Float = 1.0f
)

fun computeKineticBeatExpandScale(beat: KineticBeat): Float {
  val rows = beat.lines.ifEmpty { beat.words.map { KineticLineRow(listOf(it)) } }
  val lineCount = rows.size.coerceIn(1, 3)
  val hasPairedWords = rows.any { it.words.size >= 2 }
  val hasLargeOrMed = beat.wordTiers.any {
    it == KineticWordSizeTier.LARGE || it == KineticWordSizeTier.MEDIUM
  }
  val lineFactor = when (lineCount) {
    1 -> 1.0f
    2 -> 1.18f
    else -> 1.36f
  }
  val widthBonus = if (hasPairedWords) 0.10f else 0f
  val scaleBonus = if (hasLargeOrMed && lineCount >= 2) 0.06f else 0f
  return (lineFactor + widthBonus + scaleBonus).coerceIn(1.0f, 1.55f)
}

fun computeKineticSpotlightRadiusPx(
  minDimensionPx: Float,
  active: Float,
  clearAreaScale: Float,
  expandScale: Float,
  lyricsWidthPx: Float = 0f,
  lyricsHeightPx: Float = 0f
): Float {
  val clampedActive = active.coerceIn(0f, 1f)
  val areaScale = clearAreaScale.coerceIn(0.35f, 1.85f)
  val contentExpand = expandScale.coerceIn(1.0f, 1.60f)
  val baseRadius = minDimensionPx * (0.36f + 0.18f * clampedActive) * areaScale * contentExpand
  if (lyricsWidthPx <= 0f || lyricsHeightPx <= 0f) {
    return baseRadius.coerceAtLeast(32f)
  }
  val contentHalfDiag = hypot(lyricsWidthPx * 0.52f, lyricsHeightPx * 0.58f)
  val contentMinBeam = contentHalfDiag * (1.28f + 0.52f * areaScale) * (0.72f + 0.28f * clampedActive)
  return maxOf(baseRadius, contentMinBeam).coerceAtLeast(32f)
}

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
  // Keep stack centered enough that wide top/mid/bottom words stay balanced without clipping
  val xScale = when {
    maxWordLen >= 12 -> 0.14f
    maxWordLen >= 9 -> 0.36f
    else -> 0.62f
  }
  val scaledBiasX = (base.biasX * xScale).coerceIn(-0.56f, 0.56f)
  return anchorIdx to KineticSpawnSlot(
    biasX = scaledBiasX,
    biasY = base.biasY,
    textAlign = TextAlign.Center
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
      buildKineticBeats(line, li).size.coerceAtLeast(1)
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

fun resolveKineticSongAnchorIndex(beatIndex: Int): Int {
  if (beatIndex <= 0) return -1
  var prevAnchor = -1
  for (bi in 1..beatIndex) {
    prevAnchor = selectKineticSpawnSlot(
      lineIndex = 0,
      beatIndex = bi,
      maxWordLen = 6,
      previousAnchorIndex = prevAnchor
    ).first
  }
  return prevAnchor
}

fun computeKineticSongSpotlightFrame(
  beats: List<KineticBeat>,
  curSec: Float
): KineticSpotlightFrame {
  if (beats.isEmpty()) {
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

  var activeBeatIndex = 0
  for (i in beats.indices) {
    if (curSec >= beats[i].startSec - 0.06f) {
      activeBeatIndex = i
    } else {
      break
    }
  }

  val beat = beats[activeBeatIndex]
  val maxWordLen = beat.lines.maxOfOrNull { it.displayText.length } ?: 6
  val prevAnchor = if (activeBeatIndex > 0) {
    resolveKineticSongAnchorIndex(activeBeatIndex - 1)
  } else {
    Int.MIN_VALUE
  }
  val (anchorIdx, slot) = selectKineticSpawnSlot(
    lineIndex = 0,
    beatIndex = activeBeatIndex,
    maxWordLen = maxWordLen,
    previousAnchorIndex = prevAnchor
  )

  val spotNormX = (0.5f + slot.biasX * 0.34f).coerceIn(0.20f, 0.80f)
  val spotNormY = (0.5f + slot.biasY * 0.30f).coerceIn(0.22f, 0.78f)
  val expandScale = computeKineticBeatExpandScale(beat)

  val enterStart = beat.startSec - 0.10f
  val sustainEnd = beat.endSec + 0.06f
  val fadeOutEnd = beat.endSec + 0.36f
  val inInternalLongPause = beat.words.zipWithNext().any { (prevW, nextW) ->
    (nextW.startSec - prevW.endSec) > 3.5f &&
      curSec > (prevW.endSec + 0.36f) &&
      curSec < (nextW.startSec - 0.10f)
  }

  val showBeat = curSec in enterStart..fadeOutEnd && !inInternalLongPause
  val intensity = computeKineticBeatIntensity(beat, curSec, showBeat)

  return KineticSpotlightFrame(
    showBeat = showBeat,
    beatIndex = activeBeatIndex,
    intensity = intensity,
    anchorIndex = anchorIdx,
    slot = slot,
    spotNormX = spotNormX,
    spotNormY = spotNormY,
    expandScale = expandScale
  )
}

internal fun computeKineticBeatIntensity(
  beat: KineticBeat,
  curSec: Float,
  showBeat: Boolean = curSec in (beat.startSec - 0.10f)..(beat.endSec + 0.36f)
): Float {
  if (!showBeat) return 0f
  val enterStart = beat.startSec - 0.10f
  val sustainEnd = beat.endSec + 0.06f
  val fadeOutEnd = beat.endSec + 0.36f
  return when {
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
      val prevBeats = buildKineticBeats(lyrics[clampedActive - 1], clampedActive - 1)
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

  val spotNormX = (0.5f + slot.biasX * 0.34f).coerceIn(0.20f, 0.80f)
  val spotNormY = (0.5f + slot.biasY * 0.30f).coerceIn(0.22f, 0.78f)
  val expandScale = computeKineticBeatExpandScale(beat)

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
    spotNormY = spotNormY,
    expandScale = expandScale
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

  var didInitialSnap by remember(lyrics) { mutableStateOf(false) }

  LaunchedEffect(clampedActive, lyrics.size) {
    if (lyrics.isNotEmpty() && clampedActive in lyrics.indices) {
      val targetScroll = (clampedActive - 1).coerceAtLeast(0)
      if (!didInitialSnap) {
        listState.scrollToItem(index = targetScroll)
        didInitialSnap = true
      } else {
        listState.animateScrollToItem(index = targetScroll)
      }
    }
  }

  val highlightColor = Color(ls.classicHighlightColorHex)
  val inactiveColor = Color(ls.classicInactiveColorHex)
  val v1Color = Color(ls.v1ColorHex)
  val v2Color = Color(ls.v2ColorHex)
  val duetColor = Color(ls.duetColorHex)
  val inactiveAlpha = ls.classicInactiveOpacity.coerceIn(0.15f, 0.80f)
  val align = if (ls.classicCenterAlign) TextAlign.Center else TextAlign.Start
  val colAlign = if (ls.classicCenterAlign) Alignment.CenterHorizontally else Alignment.Start
  val strokeEnabled = ls.strokeEnabled && ls.strokeWidthPx > 0f
  val baseStrokeColor = Color(ls.baseStrokeColorHex)
  val highlightStrokeColor = Color(ls.highlightStrokeColorHex)
  val density = LocalDensity.current
  val activeStrokePx = if (strokeEnabled) with(density) { ls.strokeWidthPx.dp.toPx() } else 0f
  val inactiveStrokePx = if (strokeEnabled) with(density) { (ls.strokeWidthPx * 0.72f).coerceAtLeast(0.8f).dp.toPx() } else 0f
  val baseShadow = remember(ls.shadowEnabled, ls.shadowColorHex, ls.shadowOpacity, ls.shadowOffsetYDp, ls.shadowBlurDp) {
    if (ls.shadowEnabled) {
      Shadow(
        color = Color(ls.shadowColorHex).copy(alpha = ls.shadowOpacity.coerceIn(0f, 1f)),
        offset = Offset(0f, ls.shadowOffsetYDp * 2f),
        blurRadius = ls.shadowBlurDp * 2f
      )
    } else null
  }
  val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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
        key = { idx, line -> "classic_${idx}_${line.timeSec}" },
        contentType = { _, _ -> "classic_lyric_line" }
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
        val blurRadiusDp: Dp = if (supportsHardwareBlur && ls.classicEffect == ClassicLineEffect.DEPTH_BLUR && !isCurrent) {
          2.0.dp
        } else {
          0.dp
        }
        val lineHighlightColor = when (line.part) {
          DuetPart.V1 -> v1Color
          DuetPart.V2 -> v2Color
          DuetPart.BOTH -> duetColor
          DuetPart.CENTER -> highlightColor
        }
        val lineInactiveColor = if (line.part != DuetPart.CENTER) {
          lerp(inactiveColor, lineHighlightColor, 0.45f)
        } else {
          inactiveColor
        }
        val activeShadow = if (isCurrent && ls.classicEffect == ClassicLineEffect.SPOTLIGHT_SCALE) {
          Shadow(
            color = lineHighlightColor.copy(alpha = 0.72f),
            offset = Offset.Zero,
            blurRadius = 24f
          )
        } else {
          baseShadow
        }

        val pillBg = if (isCurrent && ls.classicEffect == ClassicLineEffect.PILL_BAR) {
          lineHighlightColor.copy(alpha = 0.14f)
        } else {
          Color.Transparent
        }
        val pillBorder = if (isCurrent && ls.classicEffect == ClassicLineEffect.PILL_BAR) {
          BorderStroke(1.dp, lineHighlightColor.copy(alpha = 0.30f))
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
                Modifier.blur(radius = blurRadiusDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
              } else {
                Modifier
              }
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSeekToMs((line.timeSec * 1000f).toLong()) }
            .minimumInteractiveComponentSize()
            .testTag("classic_lyric_line_$index")
        ) {
          val textColor = if (isCurrent) lineHighlightColor else lineInactiveColor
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

@Immutable
internal data class KineticBeatTarget(
  val showBeat: Boolean,
  val beatIndex: Int,
  val spotNormX: Float,
  val spotNormY: Float,
  val expandScale: Float
)

@Composable
fun KineticSpotlightLyricsStage(
  lyrics: List<LyricLine>,
  activeIndex: Int,
  curSec: Float = 0f,
  curSecState: State<Float>? = null,
  ls: LyricsSettings,
  fontFamily: FontFamily,
  isLandscape: Boolean,
  onSeekToMs: (Long) -> Unit,
  precomputedBeats: List<KineticBeat> = emptyList(),
  precomputedFrame: KineticSpotlightFrame? = null,
  onLyricsBoundsPositioned: (Offset, IntSize) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier
) {
  val clockState = curSecState ?: rememberUpdatedState(curSec)
  val clampedActive = activeIndex.coerceIn(0, lyrics.lastIndex)
  val activeLine = lyrics[clampedActive]

  val beats = if (precomputedBeats.isNotEmpty()) precomputedBeats else remember(lyrics) { buildKineticSongBeats(lyrics) }
  val beatTarget by remember(beats, precomputedFrame) {
    derivedStateOf {
      val f = precomputedFrame ?: computeKineticSongSpotlightFrame(beats, clockState.value)
      KineticBeatTarget(
        showBeat = f.showBeat,
        beatIndex = f.beatIndex,
        spotNormX = f.spotNormX,
        spotNormY = f.spotNormY,
        expandScale = f.expandScale
      )
    }
  }

  val textColor = Color(ls.kineticTextColorHex)
  val glowColor = Color(ls.kineticGlowColorHex)
  val glowIntensity = ls.kineticGlowIntensity.coerceIn(0f, 1f)
  val strokeEnabled = ls.kineticStrokeEnabled && ls.strokeWidthPx > 0f
  val strokeColor = Color(ls.highlightStrokeColorHex)
  val strokeWidthPx = if (strokeEnabled) {
    with(LocalDensity.current) { (ls.strokeWidthPx * 0.75f).coerceAtLeast(1f).dp.toPx() }
  } else 0f

  val smoothSpotX by animateFloatAsState(
    targetValue = beatTarget.spotNormX,
    animationSpec = tween(durationMillis = 190),
    label = "kineticStageSpotX"
  )
  val smoothSpotY by animateFloatAsState(
    targetValue = beatTarget.spotNormY,
    animationSpec = tween(durationMillis = 190),
    label = "kineticStageSpotY"
  )
  var stageOriginInRoot by remember { mutableStateOf(Offset.Zero) }
  var stageSizePx by remember { mutableStateOf(IntSize.Zero) }
  var activeLyricsCenterInRoot by remember { mutableStateOf<Offset?>(null) }
  var activeLyricsSizePx by remember { mutableStateOf(IntSize.Zero) }

  val targetStageSpotCenter = if (activeLyricsCenterInRoot != null && stageSizePx.width > 0 && stageSizePx.height > 0) {
    val local = activeLyricsCenterInRoot!! - stageOriginInRoot
    Offset(
      x = local.x.coerceIn(0f, stageSizePx.width.toFloat()),
      y = local.y.coerceIn(0f, stageSizePx.height.toFloat())
    )
  } else {
    Offset(stageSizePx.width * smoothSpotX, stageSizePx.height * smoothSpotY)
  }
  val smoothStageSpotCenter by animateOffsetAsState(
    targetValue = targetStageSpotCenter,
    animationSpec = tween(durationMillis = 150),
    label = "kineticStageCenter"
  )
  val smoothExpandScale by animateFloatAsState(
    targetValue = beatTarget.expandScale,
    animationSpec = tween(durationMillis = 160),
    label = "kineticStageExpandScale"
  )
  val smoothLyricsWidthPx by animateFloatAsState(
    targetValue = activeLyricsSizePx.width.toFloat(),
    animationSpec = tween(durationMillis = 160),
    label = "kineticStageLyricsW"
  )
  val smoothLyricsHeightPx by animateFloatAsState(
    targetValue = activeLyricsSizePx.height.toFloat(),
    animationSpec = tween(durationMillis = 160),
    label = "kineticStageLyricsH"
  )

  val beatKey = when {
    !beatTarget.showBeat -> "idle"
    beats.isEmpty() -> "line_$clampedActive"
    else -> "beat_${beatTarget.beatIndex}"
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
        .fillMaxWidth()
        .onGloballyPositioned { coords ->
          if (coords.isAttached) {
            val origin = coords.positionInRoot()
            if (abs(origin.x - stageOriginInRoot.x) > 0.5f || abs(origin.y - stageOriginInRoot.y) > 0.5f) {
              stageOriginInRoot = origin
            }
            if (coords.size != stageSizePx) {
              stageSizePx = coords.size
            }
          }
        }
        .onSizeChanged { if (it != stageSizePx) stageSizePx = it },
      contentAlignment = Alignment.Center
    ) {
      val stageMaxWidth = maxWidth
      val stageMaxHeight = maxHeight
      if (glowIntensity > 0.02f && beatTarget.showBeat) {
        val clearAreaScale = ls.kineticSpotlightClearScale.coerceIn(0.35f, 1.85f)
        val activeBeatForGlow = beats.getOrNull(beatTarget.beatIndex)
        Canvas(modifier = Modifier.fillMaxSize()) {
          val liveIntensity = if (activeBeatForGlow != null) {
            computeKineticBeatIntensity(activeBeatForGlow, clockState.value, showBeat = true)
          } else 0f
          if (liveIntensity <= 0.01f) return@Canvas
          val spotCenter = if (stageSizePx.width > 0 && stageSizePx.height > 0) {
            smoothStageSpotCenter
          } else {
            Offset(size.width * smoothSpotX, size.height * smoothSpotY)
          }
          val radius = computeKineticSpotlightRadiusPx(
            minDimensionPx = size.minDimension,
            active = liveIntensity,
            clearAreaScale = clearAreaScale,
            expandScale = smoothExpandScale,
            lyricsWidthPx = smoothLyricsWidthPx,
            lyricsHeightPx = smoothLyricsHeightPx
          ) * 0.88f
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                glowColor.copy(alpha = 0.38f * glowIntensity * liveIntensity),
                glowColor.copy(alpha = 0.14f * glowIntensity * liveIntensity),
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
          key == "idle" || key.startsWith("idle_") -> {
            Spacer(modifier = Modifier.fillMaxSize())
          }
          key.startsWith("line_") -> {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
              contentAlignment = Alignment.Center
            ) {
              Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                  if (beats.isEmpty() && coords.isAttached) {
                    val center = coords.boundsInRoot().center
                    val sz = coords.size
                    val prevC = activeLyricsCenterInRoot
                    val moved = prevC == null || abs(center.x - prevC.x) > 0.5f || abs(center.y - prevC.y) > 0.5f
                    if (moved || sz != activeLyricsSizePx) {
                      activeLyricsCenterInRoot = center
                      activeLyricsSizePx = sz
                      onLyricsBoundsPositioned(center, sz)
                    }
                  }
                }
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
          }
          else -> {
            val targetBeatIdx = key.removePrefix("beat_").toIntOrNull() ?: 0
            val targetBeat = beats.getOrNull(targetBeatIdx)

            if (targetBeat == null) {
              Spacer(modifier = Modifier.fillMaxSize())
            } else {
              val isCurrentActiveBeat = targetBeatIdx == beatTarget.beatIndex
              val targetMaxLen = targetBeat.lines.maxOfOrNull { it.displayText.length } ?: 6
              val prevTargetAnchor = if (targetBeatIdx > 0) {
                resolveKineticSongAnchorIndex(targetBeatIdx - 1)
              } else {
                Int.MIN_VALUE
              }
              val (_, slot) = selectKineticSpawnSlot(
                lineIndex = 0,
                beatIndex = targetBeatIdx,
                maxWordLen = targetMaxLen,
                previousAnchorIndex = prevTargetAnchor
              )
              val stackMaxWidth = stageMaxWidth * 0.94f

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(
                    horizontal = if (isLandscape) 14.dp else 8.dp,
                    vertical = 8.dp
                  ),
                contentAlignment = BiasAlignment(slot.biasX, slot.biasY)
              ) {
                KineticBeatStack(
                  beat = targetBeat,
                  curSecState = clockState,
                  allCaps = ls.kineticAllCaps,
                  smallSizeSp = ls.kineticSmallSizeSp,
                  mediumScale = ls.kineticMediumScale,
                  largeScale = ls.kineticLargeScale,
                  fontFamily = fontFamily,
                  textColor = textColor,
                  glowColor = glowColor,
                  glowIntensity = glowIntensity,
                  strokeColor = strokeColor,
                  strokeWidthPx = strokeWidthPx,
                  maxWidthDp = stackMaxWidth,
                  maxHeightDp = stageMaxHeight,
                  modifier = Modifier.onGloballyPositioned { coords ->
                    if (isCurrentActiveBeat && coords.isAttached) {
                      val center = coords.boundsInRoot().center
                      val sz = coords.size
                      val prevC = activeLyricsCenterInRoot
                      val moved = prevC == null || abs(center.x - prevC.x) > 0.5f || abs(center.y - prevC.y) > 0.5f
                      if (moved || sz != activeLyricsSizePx) {
                        activeLyricsCenterInRoot = center
                        activeLyricsSizePx = sz
                        onLyricsBoundsPositioned(center, sz)
                      }
                    }
                  }
                )
              }
            }
          }
        }
      }
    }

    // Subtle upcoming line tap-forward pill + draw-phase line progress bar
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

      val lineStartSec = activeLine.timeSec
      val lineSpan = (activeLine.endSec - lineStartSec).coerceAtLeast(0.4f)
      val barBgColor = textColor.copy(alpha = 0.14f)
      val barFillColor = glowColor.copy(alpha = 0.85f)
      Canvas(
        modifier = Modifier
          .widthIn(max = 180.dp)
          .fillMaxWidth(0.45f)
          .height(3.dp)
          .clip(CircleShape)
      ) {
        drawRect(color = barBgColor)
        val frac = ((clockState.value - lineStartSec) / lineSpan).coerceIn(0f, 1f)
        if (frac > 0f) {
          drawRect(
            color = barFillColor,
            size = androidx.compose.ui.geometry.Size(width = size.width * frac, height = size.height)
          )
        }
      }
    }
  }
}

@Composable
private fun KineticBeatStack(
  beat: KineticBeat,
  curSecState: State<Float>,
  allCaps: Boolean,
  smallSizeSp: Float,
  mediumScale: Float,
  largeScale: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float,
  maxWidthDp: Dp,
  maxHeightDp: Dp,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val maxLineWidthPx = with(density) { (maxWidthDp - 14.dp).toPx().coerceAtLeast(80f) }
  val heightFactor = (maxHeightDp.value / 390f).coerceIn(0.65f, 1.0f)
  val smallTargetSp = (smallSizeSp.coerceIn(12f, 26f) * heightFactor).coerceIn(11f, 26f)
  val mediumTargetSp = (smallTargetSp * mediumScale.coerceIn(1.3f, 2.8f)).coerceIn(smallTargetSp * 1.2f, 64f)
  val largeTargetSp = (smallTargetSp * largeScale.coerceIn(2.0f, 4.2f)).coerceIn(mediumTargetSp * 1.15f, 92f)
  val rowGapDp = (smallTargetSp * 0.10f).coerceIn(1f, 2.5f).dp

  // 1 word per line normally, or 2 consecutive 1-3 letter words per line; 7+ letter words stay at 1x
  Column(
    modifier = modifier
      .widthIn(max = maxWidthDp)
      .wrapContentSize()
      .padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(rowGapDp, Alignment.CenterVertically)
  ) {
    val displayRows = beat.lines.ifEmpty { beat.words.map { KineticLineRow(listOf(it)) } }
    displayRows.forEachIndexed { idx, row ->
      val tier = beat.wordTiers.getOrElse(idx) {
        if (rowHasLongWord(row) && displayRows.size <= 1) {
          KineticWordSizeTier.SMALL
        } else if (idx == beat.focalIndex) {
          KineticWordSizeTier.LARGE
        } else {
          KineticWordSizeTier.MEDIUM
        }
      }
      val isFocal = idx == beat.focalIndex
      val targetSp = when (tier) {
        KineticWordSizeTier.SMALL -> smallTargetSp
        KineticWordSizeTier.MEDIUM -> mediumTargetSp
        KineticWordSizeTier.LARGE -> largeTargetSp
      }
      val rowWeight = when (tier) {
        KineticWordSizeTier.SMALL -> FontWeight.SemiBold
        KineticWordSizeTier.MEDIUM -> FontWeight.ExtraBold
        KineticWordSizeTier.LARGE -> FontWeight.Black
      }
      val letterSpacing = when (tier) {
        KineticWordSizeTier.SMALL -> 1.4f
        KineticWordSizeTier.MEDIUM -> 0.5f
        KineticWordSizeTier.LARGE -> -0.6f
      }
      val displayRowText = if (allCaps) row.displayText.uppercase(Locale.US) else row.displayText
      val measuredWidthPx = remember(displayRowText, targetSp, fontFamily, rowWeight, letterSpacing) {
        textMeasurer.measure(
          text = displayRowText,
          style = TextStyle(
            fontFamily = fontFamily,
            fontSize = targetSp.sp,
            fontWeight = rowWeight,
            letterSpacing = letterSpacing.sp
          ),
          maxLines = 1,
          softWrap = false
        ).size.width.toFloat()
      }
      val allowedWidthPx = when (tier) {
        KineticWordSizeTier.SMALL -> maxLineWidthPx * 0.86f
        KineticWordSizeTier.MEDIUM -> maxLineWidthPx * 0.92f
        KineticWordSizeTier.LARGE -> maxLineWidthPx
      }
      val fittedSp = if (measuredWidthPx > allowedWidthPx && measuredWidthPx > 0f) {
        val minSp = when (tier) {
          KineticWordSizeTier.SMALL -> 10f
          KineticWordSizeTier.MEDIUM -> 14f
          KineticWordSizeTier.LARGE -> 18f
        }
        (targetSp * (allowedWidthPx / measuredWidthPx) * 0.96f).coerceIn(minSp, targetSp)
      } else {
        targetSp
      }
      val rowStrokePx = when (tier) {
        KineticWordSizeTier.SMALL -> strokeWidthPx * 0.58f
        KineticWordSizeTier.MEDIUM -> strokeWidthPx * 0.78f
        KineticWordSizeTier.LARGE -> strokeWidthPx
      }

      val heightStretch = when (tier) {
        KineticWordSizeTier.SMALL -> 1.0f
        KineticWordSizeTier.MEDIUM -> 1.18f
        KineticWordSizeTier.LARGE -> 1.32f
      }
      val widthScale = when (tier) {
        KineticWordSizeTier.SMALL -> 1.0f
        KineticWordSizeTier.MEDIUM -> 0.94f
        KineticWordSizeTier.LARGE -> 0.90f
      }

      if (row.words.size <= 1) {
        KineticSingleWordLine(
          word = row.words.first(),
          isFocal = isFocal,
          curSecState = curSecState,
          allCaps = allCaps,
          fontSizeSp = fittedSp,
          fontWeight = rowWeight,
          letterSpacingSp = letterSpacing,
          heightStretch = heightStretch,
          widthScale = widthScale,
          fontFamily = fontFamily,
          textColor = textColor,
          glowColor = glowColor,
          glowIntensity = glowIntensity,
          strokeColor = strokeColor,
          strokeWidthPx = rowStrokePx,
          textAlign = TextAlign.Center,
          boxAlignment = Alignment.Center
        )
      } else {
        KineticPairedWordsLine(
          words = row.words,
          isFocal = isFocal,
          curSecState = curSecState,
          allCaps = allCaps,
          fontSizeSp = fittedSp,
          fontWeight = rowWeight,
          letterSpacingSp = letterSpacing,
          heightStretch = heightStretch,
          widthScale = widthScale,
          fontFamily = fontFamily,
          textColor = textColor,
          glowColor = glowColor,
          glowIntensity = glowIntensity,
          strokeColor = strokeColor,
          strokeWidthPx = rowStrokePx
        )
      }
    }
  }
}

@Composable
private fun KineticPairedWordsLine(
  words: List<WordTiming>,
  isFocal: Boolean,
  curSecState: State<Float>,
  allCaps: Boolean,
  fontSizeSp: Float,
  fontWeight: FontWeight,
  letterSpacingSp: Float,
  heightStretch: Float,
  widthScale: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float
) {
  val stretchPadDp = (fontSizeSp * (heightStretch - 1f).coerceAtLeast(0f) * 0.10f).dp
  val wordGapDp = (fontSizeSp * 0.28f).coerceIn(3f, 12f).dp

  Row(
    modifier = Modifier
      .wrapContentWidth()
      .padding(vertical = stretchPadDp)
      .graphicsLayer {
        scaleX = widthScale
        scaleY = heightStretch
      },
    horizontalArrangement = Arrangement.spacedBy(wordGapDp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically
  ) {
    words.forEach { word ->
      val wordPhase by remember(word, curSecState) {
        derivedStateOf {
          val t = curSecState.value
          when {
            t in (word.startSec - 0.04f)..(word.endSec + 0.08f) -> 2
            t >= word.startSec - 0.04f -> 1
            else -> 0
          }
        }
      }
      val reached = wordPhase >= 1
      val isActive = wordPhase == 2
      val wordPop by animateFloatAsState(
        targetValue = when {
          isActive -> if (isFocal) 1.05f else 1.03f
          reached -> 1.0f
          else -> 0.88f
        },
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.70f),
        label = "kineticPairedWordPop"
      )
      val wordAlpha by animateFloatAsState(
        targetValue = when {
          isActive -> 1f
          reached -> if (isFocal) 0.98f else 0.92f
          else -> 0f
        },
        animationSpec = tween(100),
        label = "kineticPairedWordAlpha"
      )
      val display = remember(word.text, allCaps) {
        if (allCaps) word.text.uppercase(Locale.US) else word.text
      }
      val wordShadow = remember(wordPhase, isFocal, glowColor, glowIntensity) {
        if (wordPhase >= 1 && glowIntensity > 0.04f) {
          Shadow(
            color = glowColor.copy(
              alpha = when {
                wordPhase == 2 && isFocal -> 0.98f
                wordPhase == 2 -> 0.92f
                isFocal -> 0.68f
                else -> 0.44f
              } * glowIntensity
            ),
            offset = Offset.Zero,
            blurRadius = when {
              wordPhase == 2 && isFocal -> 42f
              wordPhase == 2 -> 28f
              isFocal -> 24f
              else -> 16f
            } * glowIntensity
          )
        } else null
      }

      Box(
        modifier = Modifier.graphicsLayer {
          scaleX = wordPop
          scaleY = wordPop
          alpha = wordAlpha
        },
        contentAlignment = Alignment.Center
      ) {
        if (strokeWidthPx > 0f && reached) {
          Text(
            text = display,
            style = TextStyle(
              fontFamily = fontFamily,
              fontSize = fontSizeSp.sp,
              fontWeight = fontWeight,
              letterSpacing = letterSpacingSp.sp,
              lineHeight = (fontSizeSp * 0.86f).sp,
              color = strokeColor.copy(alpha = 0.72f),
              textAlign = TextAlign.Center,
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
            fontWeight = fontWeight,
            letterSpacing = letterSpacingSp.sp,
            lineHeight = (fontSizeSp * 0.86f).sp,
            color = textColor,
            textAlign = TextAlign.Center,
            shadow = wordShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
          ),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun KineticSingleWordLine(
  word: WordTiming,
  isFocal: Boolean,
  curSecState: State<Float>,
  allCaps: Boolean,
  fontSizeSp: Float,
  fontWeight: FontWeight,
  letterSpacingSp: Float,
  heightStretch: Float,
  widthScale: Float,
  fontFamily: FontFamily,
  textColor: Color,
  glowColor: Color,
  glowIntensity: Float,
  strokeColor: Color,
  strokeWidthPx: Float,
  textAlign: TextAlign,
  boxAlignment: Alignment
) {
  val wordPhase by remember(word, curSecState) {
    derivedStateOf {
      val t = curSecState.value
      when {
        t in (word.startSec - 0.04f)..(word.endSec + 0.08f) -> 2
        t >= word.startSec - 0.04f -> 1
        else -> 0
      }
    }
  }
  val reached = wordPhase >= 1
  val isActive = wordPhase == 2
  val popScale by animateFloatAsState(
    targetValue = when {
      isActive -> if (isFocal) 1.07f else 1.04f
      reached -> 1.0f
      else -> 0.86f
    },
    animationSpec = spring(stiffness = 520f, dampingRatio = 0.68f),
    label = "kineticWordPop"
  )
  val alpha by animateFloatAsState(
    targetValue = when {
      isActive -> 1f
      reached -> if (isFocal) 0.98f else 0.92f
      else -> 0f
    },
    animationSpec = tween(100),
    label = "kineticWordAlpha"
  )

  val display = remember(word.text, allCaps) {
    if (allCaps) word.text.uppercase(Locale.US) else word.text
  }
  val wordShadow = remember(wordPhase, isFocal, glowColor, glowIntensity) {
    if (wordPhase >= 1 && glowIntensity > 0.04f) {
      Shadow(
        color = glowColor.copy(
          alpha = when {
            wordPhase == 2 && isFocal -> 0.98f
            wordPhase == 2 -> 0.92f
            isFocal -> 0.68f
            else -> 0.44f
          } * glowIntensity
        ),
        offset = Offset.Zero,
        blurRadius = when {
          wordPhase == 2 && isFocal -> 46f
          wordPhase == 2 -> 30f
          isFocal -> 26f
          else -> 16f
        } * glowIntensity
      )
    } else null
  }

  val stretchPadDp = (fontSizeSp * (heightStretch - 1f).coerceAtLeast(0f) * 0.10f).dp

  Box(
    modifier = Modifier
      .wrapContentWidth()
      .padding(vertical = stretchPadDp)
      .graphicsLayer {
        scaleX = popScale * widthScale
        scaleY = popScale * heightStretch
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
          fontWeight = fontWeight,
          letterSpacing = letterSpacingSp.sp,
          lineHeight = (fontSizeSp * 0.86f).sp,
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
        fontWeight = fontWeight,
        letterSpacing = letterSpacingSp.sp,
        lineHeight = (fontSizeSp * 0.86f).sp,
        color = textColor,
        textAlign = textAlign,
        shadow = wordShadow,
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
