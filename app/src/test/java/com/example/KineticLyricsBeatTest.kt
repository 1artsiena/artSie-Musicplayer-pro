package com.example

import com.example.model.ClassicLineEffect
import com.example.model.DuetPart
import com.example.model.KineticWordSizeTier
import com.example.model.LyricLine
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsFontOption
import com.example.model.LyricsSettings
import com.example.model.ThemeConfig
import com.example.model.WordTiming
import com.example.ui.screens.buildKineticBeats
import com.example.ui.screens.computeKineticSpotlightFrame
import com.example.ui.screens.selectKineticSpawnSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KineticLyricsBeatTest {

  @Test
  fun kineticStyleAndClassicEffectFlagsAreSeparatedCleanly() {
    assertTrue(LyricsAnimStyle.SWIPE.usesKaraokeDuetStyle)
    assertTrue(LyricsAnimStyle.GLOW.usesKaraokeDuetStyle)
    assertTrue(LyricsAnimStyle.POP.usesKaraokeDuetStyle)
    assertFalse(LyricsAnimStyle.CLASSIC.usesKaraokeDuetStyle)
    assertFalse(LyricsAnimStyle.KINETIC_SPOTLIGHT.usesKaraokeDuetStyle)

    val defaults = LyricsSettings()
    assertEquals(LyricsAnimStyle.KINETIC_SPOTLIGHT, defaults.style)
    assertEquals(ClassicLineEffect.SPOTLIGHT_SCALE, defaults.classicEffect)
    assertTrue(defaults.kineticAllCaps)
    assertEquals(0.55f, defaults.kineticSpotlightClearScale, 0.001f)
    assertEquals(16f, defaults.kineticSmallSizeSp, 0.001f)
    assertEquals(2.0f, defaults.kineticMediumScale, 0.001f)
    assertEquals(3.0f, defaults.kineticLargeScale, 0.001f)

    val themeDefaults = ThemeConfig()
    assertEquals(0f, themeDefaults.bgBlurDp, 0.001f)
    assertEquals(0f, themeDefaults.bgDimAlpha, 0.001f)

    assertTrue(LyricsFontOption.entries.size >= 13)
    assertTrue(
      LyricsFontOption.entries.containsAll(
        listOf(
          LyricsFontOption.MONTSERRAT,
          LyricsFontOption.BEBAS_NEUE,
          LyricsFontOption.OSWALD,
          LyricsFontOption.SPACE_GROTESK,
          LyricsFontOption.PLUS_JAKARTA,
          LyricsFontOption.CINZEL,
          LyricsFontOption.BODONI_MODA,
          LyricsFontOption.INSTRUMENT_SERIF
        )
      )
    )
  }

  @Test
  fun buildKineticBeatsAlwaysGroupsThreeWordsWhenAvailableWithOneToThreeRemainder() {
    val line5 = LyricLine(
      timeSec = 10f,
      endSec = 14f,
      text = "Who made incompetence a prerequisite",
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(10.0f, 10.4f, "Who "),
        WordTiming(10.4f, 11.0f, "made "),
        WordTiming(11.0f, 12.2f, "incompetence "),
        WordTiming(12.2f, 12.4f, "a "),
        WordTiming(12.4f, 14.0f, "prerequisite")
      )
    )

    val beats5 = buildKineticBeats(line5, lineIndex = 0)
    assertEquals(2, beats5.size)
    assertEquals(listOf("Who", "made", "incompetence"), beats5[0].words.map { it.text })
    assertTrue(beats5[0].focalIndex in 0..2)
    assertEquals(listOf("a", "prerequisite"), beats5[1].words.map { it.text })
    assertEquals(1, beats5[1].focalIndex)

    val line6 = LyricLine(
      timeSec = 30f,
      endSec = 35f,
      text = "One two three four five six",
      part = DuetPart.CENTER
    )
    val beats6 = buildKineticBeats(line6, lineIndex = 1)
    assertEquals(2, beats6.size)
    assertEquals(3, beats6[0].words.size)
    assertEquals(3, beats6[1].words.size)
    assertEquals(
      setOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE),
      beats6[0].wordTiers.toSet()
    )
    assertEquals(
      setOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE),
      beats6[1].wordTiers.toSet()
    )
    assertNotEquals(beats6[0].focalIndex, beats6[1].focalIndex)

    val variedFocalSlots = (0..5).flatMap { li ->
      buildKineticBeats(line6, lineIndex = li).map { it.focalIndex }
    }.toSet()
    assertTrue("Expected oversized focal word to vary across top/mid/bottom", variedFocalSlots.size >= 2)
  }

  @Test
  fun buildKineticBeatsSynthesizesTimingsWhenWordTimingsAreEmpty() {
    val line = LyricLine(
      timeSec = 20f,
      endSec = 24f,
      text = "Every asinine decision",
      part = DuetPart.CENTER,
      wordTimings = emptyList()
    )

    val beats = buildKineticBeats(line)
    assertEquals(1, beats.size)
    assertEquals(20f, beats.first().startSec, 0.01f)
    assertEquals(24f, beats.last().endSec, 0.01f)
    val words = beats.flatMap { it.words }.map { it.text }
    assertEquals(listOf("Every", "asinine", "decision"), words)
  }

  @Test
  fun kineticBeatsSpawnInVariedNonRepeatingPositionsAfterOpeningBeat() {
    val (introIdx, introSlot) = selectKineticSpawnSlot(lineIndex = 0, beatIndex = 0)
    assertEquals(-1, introIdx)
    assertEquals(0f, introSlot.biasX, 0.01f)

    var prevAnchor = introIdx
    val distinctAnchors = mutableSetOf<Int>()
    for (lineIdx in 0..4) {
      for (beatIdx in 0..2) {
        if (lineIdx == 0 && beatIdx == 0) continue
        val (anchorIdx, slot) = selectKineticSpawnSlot(
          lineIndex = lineIdx,
          beatIndex = beatIdx,
          maxWordLen = 6,
          previousAnchorIndex = prevAnchor
        )
        assertNotEquals("Consecutive beats must not reuse anchor $anchorIdx", prevAnchor, anchorIdx)
        assertTrue(slot.biasX in -0.88f..0.88f)
        assertTrue(slot.biasY in -0.88f..0.88f)
        assertEquals(androidx.compose.ui.text.style.TextAlign.Center, slot.textAlign)
        distinctAnchors += anchorIdx
        prevAnchor = anchorIdx
      }
    }
    assertTrue("Expected varied stage spawn positions across phrases", distinctAnchors.size >= 4)
  }

  @Test
  fun spotlightIntensityTurnsClearDuringWordHitAndBackToDarkAfterward() {
    val line0 = LyricLine(
      timeSec = 10f,
      endSec = 14f,
      text = "Who made incompetence a prerequisite",
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(10.0f, 10.5f, "Who "),
        WordTiming(10.5f, 11.2f, "made "),
        WordTiming(11.2f, 12.2f, "incompetence "),
        WordTiming(12.2f, 12.6f, "a "),
        WordTiming(12.6f, 14.0f, "prerequisite")
      )
    )
    val line1 = LyricLine(
      timeSec = 18f,
      endSec = 20f,
      text = "Watch it shine",
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(18.0f, 18.6f, "Watch "),
        WordTiming(18.6f, 19.2f, "it "),
        WordTiming(19.2f, 20.0f, "shine")
      )
    )
    val lyrics = listOf(line0, line1)
    val beats0 = buildKineticBeats(line0)

    // Before first lyric starts: dark blackout, no beat shown
    val beforeFrame = computeKineticSpotlightFrame(lyrics, activeIndex = 0, curSec = 4.0f, beats = beats0)
    assertFalse(beforeFrame.showBeat)
    assertEquals(0f, beforeFrame.intensity, 0.01f)

    // During active first 3-word beat: spotlight clear at center intro
    val activeBeat0 = computeKineticSpotlightFrame(lyrics, activeIndex = 0, curSec = 10.8f, beats = beats0)
    assertTrue(activeBeat0.showBeat)
    assertEquals(0, activeBeat0.beatIndex)
    assertEquals(1.0f, activeBeat0.intensity, 0.05f)

    // During second beat after the 3 words finish: spawns away from intro center and shifts spotlight center
    val activeBeat1 = computeKineticSpotlightFrame(lyrics, activeIndex = 0, curSec = 13.0f, beats = beats0)
    assertTrue(activeBeat1.showBeat)
    assertEquals(1, activeBeat1.beatIndex)
    assertEquals(1.0f, activeBeat1.intensity, 0.05f)
    assertNotEquals(activeBeat0.anchorIndex, activeBeat1.anchorIndex)

    // During silent instrumental gap after beat finishes: fades back to black
    val gapFrame = computeKineticSpotlightFrame(lyrics, activeIndex = 0, curSec = 16.0f, beats = beats0)
    assertFalse(gapFrame.showBeat)
    assertEquals(0f, gapFrame.intensity, 0.01f)
  }
}
