package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.WordTiming
import com.example.ui.components.buildNowPlayingKaraokeAnnotatedText
import com.example.ui.components.computeKaraokeLineProgress
import com.example.ui.components.computeTonearmParkDeltaDeg
import com.example.ui.components.computeTonearmSweepDeltaDeg
import org.junit.Assert.assertEquals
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
}
