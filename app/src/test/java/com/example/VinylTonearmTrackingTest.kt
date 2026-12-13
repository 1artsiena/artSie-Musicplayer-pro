package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.WordTiming
import com.example.ui.components.TONEARM_REST_WAND_FRACTION
import com.example.ui.components.buildNowPlayingKaraokeAnnotatedText
import com.example.ui.components.computeKaraokeLineProgress
import com.example.ui.components.computeTonearmParkDeltaDeg
import com.example.ui.components.computeTonearmRestSpec
import com.example.ui.components.computeTonearmScrubArcSpec
import com.example.ui.components.computeTonearmScrubProgressFromPoint
import com.example.ui.components.computeTonearmSweepDeltaDeg
import com.example.ui.components.isPointOnTonearmScrubArc
import com.example.ui.components.isPointOnTonearmScrubZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class VinylTonearmTrackingTest {

  private fun rotateOffsetAround(pt: Offset, pivot: Offset, deg: Float): Offset {
    val rad = Math.toRadians(deg.toDouble())
    val dx = pt.x - pivot.x
    val dy = pt.y - pivot.y
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return Offset(
      x = pivot.x + dx * c - dy * s,
      y = pivot.y + dx * s + dy * c
    )
  }

  @Test
  fun tonearm_tracks_from_outer_vinyl_edge_to_artwork_label_rim() {
    val width = 412f
    val discRadius = (width * 1.48f) / 2f
    val discCenter = Offset(x = width * 0.87f - discRadius, y = discRadius - 14f)
    val pivot = Offset(x = width * 0.905f, y = 48f + width * 0.082f)
    val outerStartR = discRadius * 0.945f
    val innerEndR = discRadius * 0.542f
    val grooveAngleRad = Math.toRadians(32.0)
    val outerAnchor = Offset(
      x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
      y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
    )
    val armLen = hypot((outerAnchor.x - pivot.x).toDouble(), (outerAnchor.y - pivot.y).toDouble()).toFloat()

    // Start of track (0f): zero delta, needle rests at outer edge of black vinyl
    val startDeg = computeTonearmSweepDeltaDeg(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = 0f
    )
    assertEquals(0f, startDeg, 0.05f)

    // Midpoint (0.5f): sweeps inward monotonically
    val midDeg = computeTonearmSweepDeltaDeg(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = 0.5f
    )
    val midTip = rotateOffsetAround(outerAnchor, pivot, midDeg)
    val midR = hypot((midTip.x - discCenter.x).toDouble(), (midTip.y - discCenter.y).toDouble()).toFloat()
    assertEquals((outerStartR + innerEndR) / 2f, midR, 0.5f)
    assertTrue("Tonearm must swing inward during playback", midDeg > startDeg)

    // End of track (1.0f): needle reaches exact border of center artwork label while keeping rigid arm length
    val endDeg = computeTonearmSweepDeltaDeg(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = 1f
    )
    val endTip = rotateOffsetAround(outerAnchor, pivot, endDeg)
    val endR = hypot((endTip.x - discCenter.x).toDouble(), (endTip.y - discCenter.y).toDouble()).toFloat()
    val endArmLen = hypot((endTip.x - pivot.x).toDouble(), (endTip.y - pivot.y).toDouble()).toFloat()
    assertEquals(innerEndR, endR, 0.5f)
    assertEquals(armLen, endArmLen, 0.5f)
    assertTrue("End angle must exceed midpoint inward sweep", endDeg > midDeg)
  }

  @Test
  fun paused_tonearm_parks_outside_black_vinyl_and_inside_screen_bounds() {
    val widths = listOf(320f, 390f, 412f, 480f)
    val sizeScales = listOf(0.60f, 1.00f, 1.30f)

    for (width in widths) {
      for (scale in sizeScales) {
        val discDp = (width * 1.48f * scale).coerceIn(180f, width * 1.64f)
        val discRadius = discDp / 2f
        val discCenter = Offset(x = width * 0.87f - discRadius, y = discRadius - 14f)
        val pivot = Offset(x = width * 0.905f, y = 48f + width * 0.082f)
        val outerStartR = discRadius * 0.945f
        val grooveAngleRad = Math.toRadians(32.0)
        val outerAnchor = Offset(
          x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
          y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
        )
        val armLen = hypot((outerAnchor.x - pivot.x).toDouble(), (outerAnchor.y - pivot.y).toDouble()).toFloat()
        val rightMargin = 26f

        val parkDelta = computeTonearmParkDeltaDeg(
          pivot = pivot,
          discCenter = discCenter,
          outerAnchorPt = outerAnchor,
          armLen = armLen,
          discRadiusPx = discRadius,
          viewportWidthPx = width,
          rightMarginPx = rightMargin
        )
        val parkTip = rotateOffsetAround(outerAnchor, pivot, parkDelta)
        val parkDistFromCenter = hypot((parkTip.x - discCenter.x).toDouble(), (parkTip.y - discCenter.y).toDouble()).toFloat()

        assertTrue(
          "Paused tonearm tip must stay outside black vinyl rim (width=$width scale=$scale): dist=$parkDistFromCenter vs R=$discRadius",
          parkDistFromCenter > discRadius * 1.02f
        )
        assertTrue(
          "Paused tonearm tip must stay inside viewport width (width=$width scale=$scale): tipX=${parkTip.x}",
          parkTip.x <= width - rightMargin + 0.5f && parkTip.x >= 0f
        )
      }
    }
  }

  @Test
  fun now_playing_karaoke_ribbon_sweeps_word_and_character_one_by_one() {
    val active = Color(0xFFFF5CE1)
    val bright = Color(0xFFFFB8F2)
    val unsung = Color(0x75FFFFFF)

    val wordTimedLine = LyricLine(
      timeSec = 10f,
      endSec = 14f,
      text = "Hello world",
      part = DuetPart.V1,
      wordTimings = listOf(
        WordTiming(10.0f, 12.0f, "Hello "),
        WordTiming(12.0f, 14.0f, "world")
      )
    )
    val midFirstWord = buildNowPlayingKaraokeAnnotatedText(
      line = wordTimedLine,
      curSec = 11.0f,
      activeColor = active,
      brightEdgeColor = bright,
      unsungColor = unsung,
      baseFontSizeSp = 13.5f
    )
    assertEquals("Hello world", midFirstWord.text)
    assertTrue("Active character sweep should create distinct span styles", midFirstWord.spanStyles.size >= 3)
    assertEquals(unsung, midFirstWord.spanStyles.last().item.color)

    val lineSynced = LyricLine(
      timeSec = 20f,
      endSec = 24f,
      text = "Sing",
      part = DuetPart.CENTER
    )
    val halfLine = buildNowPlayingKaraokeAnnotatedText(
      line = lineSynced,
      curSec = 22.0f,
      activeColor = active,
      brightEdgeColor = bright,
      unsungColor = unsung,
      baseFontSizeSp = 13.5f
    )
    assertEquals("Sing", halfLine.text)
    assertEquals(active, halfLine.spanStyles.first().item.color)
    assertEquals(unsung, halfLine.spanStyles.last().item.color)
    assertEquals(0.5f, computeKaraokeLineProgress(lineSynced, 22.0f), 0.01f)
  }

  @Test
  fun tonearm_middle_grip_hit_zone_and_scrub_progress_map_accurately() {
    val width = 412f
    val discRadius = (width * 1.48f) / 2f
    val discCenter = Offset(x = width * 0.87f - discRadius, y = discRadius - 14f)
    val pivot = Offset(x = width * 0.905f, y = 48f + width * 0.082f)
    val outerStartR = discRadius * 0.945f
    val innerEndR = discRadius * 0.542f
    val grooveAngleRad = Math.toRadians(32.0)
    val outerAnchor = Offset(
      x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
      y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
    )
    val rawDx = outerAnchor.x - pivot.x
    val rawDy = outerAnchor.y - pivot.y
    val armLen = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
    val u = Offset(rawDx / armLen, rawDy / armLen)
    val n = Offset(-u.y, u.x)
    val unrotatedMidGrip = pivot + u * (armLen * 0.50f) - n * (armLen * 0.026f)

    // Middle grip collar at 35% track sweep is detected inside scrub zone; vinyl center platter is excluded
    val armDegAt35 = computeTonearmSweepDeltaDeg(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = 0.35f
    )
    val rotatedMidAt35 = rotateOffsetAround(unrotatedMidGrip, pivot, armDegAt35)
    assertTrue(
      "Middle grip sleeve must trigger tonearm scrubbing",
      isPointOnTonearmScrubZone(
        pt = rotatedMidAt35,
        pivot = pivot,
        needleTarget = outerAnchor,
        armLen = armLen,
        armAngleDeg = armDegAt35,
        middleRadiusPx = 40f,
        wandRadiusPx = 30f
      )
    )
    assertFalse(
      "Center artwork label must stay clear for horizontal vinyl prev/next swipe",
      isPointOnTonearmScrubZone(
        pt = discCenter,
        pivot = pivot,
        needleTarget = outerAnchor,
        armLen = armLen,
        armAngleDeg = armDegAt35,
        middleRadiusPx = 40f,
        wandRadiusPx = 30f
      )
    )

    // Dragging the middle grip collar round-trips accurately across 0%, 50%, and 100%
    for (target in floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1.0f)) {
      val sweepDeg = computeTonearmSweepDeltaDeg(
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        outerStartR = outerStartR,
        innerEndR = innerEndR,
        playbackProgress = target
      )
      val midGripAtTarget = rotateOffsetAround(unrotatedMidGrip, pivot, sweepDeg)
      val computed = computeTonearmScrubProgressFromPoint(
        pointer = midGripAtTarget,
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        outerStartR = outerStartR,
        innerEndR = innerEndR
      )
      assertEquals("Middle grip scrub should map cleanly for progress=$target", target, computed, 0.025f)
    }

    // Dragging past outer parked zone or past inner label clamps safely to [0f, 1f]
    val beyondOuter = rotateOffsetAround(unrotatedMidGrip, pivot, -18f)
    assertEquals(
      0f,
      computeTonearmScrubProgressFromPoint(
        pointer = beyondOuter,
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        outerStartR = outerStartR,
        innerEndR = innerEndR
      ),
      0.001f
    )
    val beyondInner = rotateOffsetAround(unrotatedMidGrip, pivot, 42f)
    assertEquals(
      1f,
      computeTonearmScrubProgressFromPoint(
        pointer = beyondInner,
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        outerStartR = outerStartR,
        innerEndR = innerEndR
      ),
      0.001f
    )
  }

  @Test
  fun tiny_tonearm_scrub_arc_aligns_with_needle_path_and_hit_testing() {
    val width = 412f
    val discRadius = (width * 1.48f) / 2f
    val discCenter = Offset(x = width * 0.87f - discRadius, y = discRadius - 14f)
    val pivot = Offset(x = width * 0.905f, y = 48f + width * 0.082f)
    val outerStartR = discRadius * 0.945f
    val innerEndR = discRadius * 0.542f
    val grooveAngleRad = Math.toRadians(32.0)
    val outerAnchor = Offset(
      x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
      y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
    )
    val rawDx = outerAnchor.x - pivot.x
    val rawDy = outerAnchor.y - pivot.y
    val armLen = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()

    val arcSpec = computeTonearmScrubArcSpec(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      outerStartR = outerStartR,
      innerEndR = innerEndR,
      playbackProgress = 0.6f
    )

    assertEquals("Needle-path scrub arc radius must equal tonearm length", armLen, arcSpec.radiusPx, 0.5f)
    assertTrue("Sweep angle must span positively inward", arcSpec.sweepAngleDeg > 10f)
    assertTrue(
      "Current delta must track inside [0, sweepAngleDeg]",
      arcSpec.currentDeltaDeg in 0f..arcSpec.sweepAngleDeg
    )

    // Thumb point computed along the arc must match rotated stylus needle position at currentDeltaDeg
    val thumbRad = Math.toRadians((arcSpec.startAngleDeg + arcSpec.currentDeltaDeg).toDouble())
    val arcThumbPt = Offset(
      pivot.x + (arcSpec.radiusPx * cos(thumbRad)).toFloat(),
      pivot.y + (arcSpec.radiusPx * sin(thumbRad)).toFloat()
    )
    val expectedNeedlePt = rotateOffsetAround(outerAnchor, pivot, arcSpec.currentDeltaDeg)
    assertEquals(expectedNeedlePt.x, arcThumbPt.x, 0.5f)
    assertEquals(expectedNeedlePt.y, arcThumbPt.y, 0.5f)

    // Points along the needle scrub arc register as hits; center vinyl platter does not
    assertTrue(
      isPointOnTonearmScrubArc(
        pt = arcThumbPt,
        pivot = pivot,
        arcSpec = arcSpec,
        hitHalfWidthPx = 22f
      )
    )
    assertFalse(
      isPointOnTonearmScrubArc(
        pt = discCenter,
        pivot = pivot,
        arcSpec = arcSpec,
        hitHalfWidthPx = 22f
      )
    )
  }

  @Test
  fun tonearm_rest_placeholder_aligns_with_parked_wand_and_stays_in_bounds() {
    val width = 412f
    val discRadius = (width * 1.48f) / 2f
    val discCenter = Offset(x = width * 0.87f - discRadius, y = discRadius - 14f)
    val pivot = Offset(x = width * 0.905f, y = 48f + width * 0.082f)
    val outerStartR = discRadius * 0.945f
    val grooveAngleRad = Math.toRadians(32.0)
    val outerAnchor = Offset(
      x = discCenter.x + (outerStartR * cos(grooveAngleRad)).toFloat(),
      y = discCenter.y + (outerStartR * sin(grooveAngleRad)).toFloat()
    )
    val rawDx = outerAnchor.x - pivot.x
    val rawDy = outerAnchor.y - pivot.y
    val armLen = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
    val u = Offset(rawDx / armLen, rawDy / armLen)
    val n = Offset(-u.y, u.x)

    val parkDelta = computeTonearmParkDeltaDeg(
      pivot = pivot,
      discCenter = discCenter,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      discRadiusPx = discRadius,
      viewportWidthPx = width,
      rightMarginPx = 26f
    )
    val restSpec = computeTonearmRestSpec(
      pivot = pivot,
      outerAnchorPt = outerAnchor,
      armLen = armLen,
      parkDeltaDeg = parkDelta
    )

    val bendSlope = 0.038f / 0.73f
    val localWandAnchor = pivot + u * (armLen * TONEARM_REST_WAND_FRACTION) -
      n * (armLen * TONEARM_REST_WAND_FRACTION * bendSlope)
    val expectedRestPt = rotateOffsetAround(localWandAnchor, pivot, parkDelta)

    assertEquals(expectedRestPt.x, restSpec.center.x, 0.5f)
    assertEquals(expectedRestPt.y, restSpec.center.y, 0.5f)
    val distFromCenter = hypot((restSpec.center.x - discCenter.x).toDouble(), (restSpec.center.y - discCenter.y).toDouble()).toFloat()
    assertTrue("Tonearm placeholder must sit outside the vinyl platter rim", distFromCenter > discRadius)
    assertTrue("Tonearm placeholder must sit inside screen width", restSpec.center.x in 0f..width)
  }

  @Test
  fun landscape_full_bleed_tonearm_sweeps_cleanly_and_parks_clear_of_right_controls() {
    val landscapeSizes = listOf(880f to 396f, 640f to 360f, 960f to 540f)
    for ((stageW, stageH) in landscapeSizes) {
      val discSize = (stageH * 1.15f).coerceIn(stageH * 0.78f, minOf(stageH * 1.24f, stageW * 0.62f))
      val discRadius = discSize / 2f
      val rightEdgeTarget = minOf(stageW * 0.415f, discRadius * 1.45f)
      val discCenter = Offset(x = rightEdgeTarget - discRadius, y = stageH * 0.50f)

      val vinylRightX = discCenter.x + discRadius
      val minPivotX = vinylRightX + 48f
      val maxPivotX = (stageW * 0.485f).coerceAtLeast(minPivotX)
      val pivot = Offset(
        x = (vinylRightX + stageW * 0.088f).coerceIn(minPivotX, maxPivotX),
        y = (24f + stageH * 0.14f).coerceIn(54f, stageH * 0.25f)
      )

      val outerStartR = discRadius * 0.945f
      val innerEndR = discRadius * 0.542f
      val grooveRad = Math.toRadians(40.0)
      val outerAnchor = Offset(
        x = discCenter.x + (outerStartR * cos(grooveRad)).toFloat(),
        y = discCenter.y + (outerStartR * sin(grooveRad)).toFloat()
      )
      val armLen = hypot((outerAnchor.x - pivot.x).toDouble(), (outerAnchor.y - pivot.y).toDouble()).toFloat()

      val parkDelta = computeTonearmParkDeltaDeg(
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        discRadiusPx = discRadius,
        viewportWidthPx = stageW * 0.50f,
        rightMarginPx = 10f
      )
      val parkTip = rotateOffsetAround(outerAnchor, pivot, parkDelta)
      val parkDist = hypot((parkTip.x - discCenter.x).toDouble(), (parkTip.y - discCenter.y).toDouble()).toFloat()
      assertTrue(
        "Paused landscape tonearm must clear vinyl rim ($stageW x $stageH): dist=$parkDist vs R=$discRadius",
        parkDist > discRadius * 1.02f
      )
      assertTrue(
        "Paused landscape tonearm must stay clear of right controls pane ($stageW x $stageH): tipX=${parkTip.x}",
        parkTip.x <= stageW * 0.50f - 9f
      )

      val arcSpec = computeTonearmScrubArcSpec(
        pivot = pivot,
        discCenter = discCenter,
        outerAnchorPt = outerAnchor,
        armLen = armLen,
        outerStartR = outerStartR,
        innerEndR = innerEndR,
        playbackProgress = 0.5f
      )
      assertTrue("Landscape scrub arc must have clear travel range", arcSpec.sweepAngleDeg > 8f)
    }
  }
}
