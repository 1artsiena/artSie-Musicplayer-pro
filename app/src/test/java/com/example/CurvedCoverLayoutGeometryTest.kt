package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.screens.computeArcProgressFromPoint
import com.example.ui.screens.computeInlineLyricsWindowStart
import com.example.ui.screens.computeLandscapeCoverBezier
import com.example.ui.screens.computePortraitCoverBezier
import com.example.ui.screens.interpolatePointAlongArc
import com.example.ui.screens.sampleCurvedScrubArcPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurvedCoverLayoutGeometryTest {

  @Test
  fun portrait_cover_bezier_and_scrub_arc_slope_and_round_trip_accurately() {
    val width = 412f
    val height = 915f
    val spec = computePortraitCoverBezier(width, height, isCompactHeight = false)

    // Left edge rests lower than right edge, creating the sweeping concave arc
    assertTrue("Left bottom of portrait cover must sit below right edge", spec.p0.y > spec.p2.y)
    assertEquals(0f, spec.p0.x, 0.01f)
    assertEquals(width, spec.p2.x, 0.01f)

    val arcGapPx = 15f
    val arcPoints = sampleCurvedScrubArcPoints(
      spec = spec,
      outwardNormalSign = 1f,
      offsetPx = arcGapPx,
      tStart = 0.045f,
      tEnd = 0.960f,
      segments = 60
    )

    // Scrub arc sits cleanly below the artwork curve across the full horizontal sweep
    assertTrue(arcPoints.first().x > 0f && arcPoints.last().x < width)
    assertTrue(arcPoints.first().y > spec.eval(0.045f).y)
    assertTrue(arcPoints.last().y > spec.eval(0.960f).y)
    assertTrue("Arc progresses left-to-right monotonically", arcPoints.zipWithNext().all { (a, b) -> b.x > a.x })

    for (target in floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1.0f)) {
      val pt = interpolatePointAlongArc(arcPoints, target)
      val (dist, computed) = computeArcProgressFromPoint(pt, arcPoints)
      assertEquals(0f, dist, 0.05f)
      assertEquals("Progress round-trip mismatch at $target", target, computed, 0.01f)
    }

    // Touching far below the curve registers large distance outside hit threshold
    val (farDist, _) = computeArcProgressFromPoint(Offset(width * 0.5f, height * 0.85f), arcPoints)
    assertTrue("Far tap should not match curved scrub arc", farDist > 150f)
  }

  @Test
  fun landscape_cover_bezier_and_scrub_arc_align_with_right_curve() {
    val width = 880f
    val height = 396f
    val spec = computeLandscapeCoverBezier(width, height)

    assertEquals(0f, spec.p0.y, 0.01f)
    assertEquals(height, spec.p2.y, 0.01f)
    assertTrue("Top of landscape artwork extends farther right than bottom", spec.p0.x > spec.p2.x)

    val arcGapPx = 15f
    val arcPoints = sampleCurvedScrubArcPoints(
      spec = spec,
      outwardNormalSign = -1f,
      offsetPx = arcGapPx,
      tStart = 0.085f,
      tEnd = 0.915f,
      segments = 60
    )

    // Scrub arc sits rightward of artwork edge and progresses top-to-bottom monotonically
    assertTrue(arcPoints.first().x > spec.eval(0.085f).x)
    assertTrue(arcPoints.last().x > spec.eval(0.915f).x)
    assertTrue("Landscape scrub arc progresses top-to-bottom", arcPoints.zipWithNext().all { (a, b) -> b.y > a.y })

    for (target in floatArrayOf(0f, 0.30f, 0.65f, 1.0f)) {
      val pt = interpolatePointAlongArc(arcPoints, target)
      val (dist, computed) = computeArcProgressFromPoint(pt, arcPoints)
      assertEquals(0f, dist, 0.05f)
      assertEquals("Landscape progress round-trip mismatch at $target", target, computed, 0.01f)
    }
  }

  @Test
  fun inline_lyrics_window_scroll_clamps_cleanly_around_active_line() {
    assertEquals(0, computeInlineLyricsWindowStart(totalLines = 3, activeIndex = 2, visibleCount = 5))
    assertEquals(0, computeInlineLyricsWindowStart(totalLines = 10, activeIndex = 0, visibleCount = 5))
    assertEquals(0, computeInlineLyricsWindowStart(totalLines = 10, activeIndex = 1, visibleCount = 5))
    assertEquals(2, computeInlineLyricsWindowStart(totalLines = 10, activeIndex = 3, visibleCount = 5))
    assertEquals(5, computeInlineLyricsWindowStart(totalLines = 10, activeIndex = 9, visibleCount = 5))
  }
}
