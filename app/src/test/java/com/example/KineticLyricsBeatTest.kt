package com.example

import com.example.model.ClassicLineEffect
import com.example.model.DuetPart
import com.example.model.LyricLine
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsSettings
import com.example.model.WordTiming
import com.example.ui.screens.buildKineticBeats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    assertEquals(ClassicLineEffect.SPOTLIGHT_SCALE, defaults.classicEffect)
    assertTrue(defaults.kineticAllCaps)
  }

  @Test
  fun buildKineticBeatsChunksShortPhrasesAndSelectsContentFocalWord() {
    val line = LyricLine(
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

    val beats = buildKineticBeats(line)
    assertTrue(beats.size >= 3)
    assertEquals(listOf("Who", "made"), beats.first().words.map { it.text })
    assertEquals(1, beats.first().focalIndex)

    // Long content words ("incompetence", "prerequisite") stay prominent without crowding
    val allWords = beats.flatMap { it.words }.map { it.text }
    assertEquals(listOf("Who", "made", "incompetence", "a", "prerequisite"), allWords)
    assertTrue(beats.all { it.words.size in 1..3 && it.focalIndex in it.words.indices })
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
    assertTrue(beats.isNotEmpty())
    assertEquals(20f, beats.first().startSec, 0.01f)
    assertEquals(24f, beats.last().endSec, 0.01f)
    val words = beats.flatMap { it.words }.map { it.text }
    assertEquals(listOf("Every", "asinine", "decision"), words)
  }
}
