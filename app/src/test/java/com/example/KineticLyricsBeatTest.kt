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
import com.example.ui.screens.buildKineticSongBeats
import com.example.ui.screens.computeKineticBeatExpandScale
import com.example.ui.screens.computeKineticSongSpotlightFrame
import com.example.ui.screens.computeKineticSpotlightFrame
import com.example.ui.screens.computeKineticSpotlightRadiusPx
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
    assertFalse(defaults.kineticStrokeEnabled)
    assertTrue(defaults.strokeEnabled)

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
  fun buildKineticBeatsAlwaysGroupsThreeLinesAndRestrictsLongWordsToSmall() {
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
    // "incompetence" has 12 letters (>= 7) so it must stay SMALL (1x), never 2x/3x
    assertEquals(KineticWordSizeTier.SMALL, beats5[0].wordTiers[2])
    assertTrue(beats5[0].focalIndex in 0..1)
    assertEquals(listOf("a", "prerequisite"), beats5[1].words.map { it.text })
    // "prerequisite" has 12 letters (>= 7) so it must stay SMALL (1x)
    assertEquals(KineticWordSizeTier.SMALL, beats5[1].wordTiers[1])
    assertEquals(0, beats5[1].focalIndex)

    val line6 = LyricLine(
      timeSec = 30f,
      endSec = 35f,
      text = "Glow into dark blue neon skies",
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
      text = "Every bright spark",
      part = DuetPart.CENTER,
      wordTimings = emptyList()
    )

    val beats = buildKineticBeats(line)
    assertEquals(1, beats.size)
    assertEquals(20f, beats.first().startSec, 0.01f)
    assertEquals(24f, beats.last().endSec, 0.01f)
    val words = beats.flatMap { it.words }.map { it.text }
    assertEquals(listOf("Every", "bright", "spark"), words)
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

  @Test
  fun buildKineticSongBeatsAlwaysShowsThreeWordsAndOnlyLastOneOrTwoAtEnd() {
    val line0 = LyricLine(
      timeSec = 10f,
      endSec = 14f,
      text = "Who made incompetence a prerequisite", // 5 words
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
      timeSec = 14.1f,
      endSec = 18.0f,
      text = "Watch love shine tonight", // 4 words (total 9 -> 3, 3, 3)
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(14.1f, 15.0f, "Watch "),
        WordTiming(15.0f, 15.8f, "love "),
        WordTiming(15.8f, 16.8f, "shine "),
        WordTiming(16.8f, 18.0f, "tonight")
      )
    )
    val line2 = LyricLine(
      timeSec = 18.1f,
      endSec = 20.0f,
      text = "Right away", // +2 words = 11 total -> 3, 3, 3, 2!
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(18.1f, 19.0f, "Right "),
        WordTiming(19.0f, 20.0f, "away")
      )
    )

    val songBeats = buildKineticSongBeats(listOf(line0, line1, line2))
    assertEquals(4, songBeats.size)
    assertEquals(listOf("Who", "made", "incompetence"), songBeats[0].words.map { it.text })
    assertEquals(listOf("a", "prerequisite", "Watch"), songBeats[1].words.map { it.text })
    assertEquals(listOf("love", "shine", "tonight"), songBeats[2].words.map { it.text })
    assertEquals(listOf("Right", "away"), songBeats[3].words.map { it.text })

    // All beats except the very last must contain 3 lines
    assertTrue(songBeats.dropLast(1).all { it.lines.size == 3 })
    // "tonight" has 7 letters, so it must stay SMALL (1x)
    assertEquals(KineticWordSizeTier.SMALL, songBeats[2].wordTiers[2])

    val beforeStart = computeKineticSongSpotlightFrame(songBeats, curSec = 4.0f)
    assertFalse(beforeStart.showBeat)
    assertEquals(0f, beforeStart.intensity, 0.01f)

    val crossLineBeat = computeKineticSongSpotlightFrame(songBeats, curSec = 14.3f)
    assertTrue(crossLineBeat.showBeat)
    assertEquals(1, crossLineBeat.beatIndex)
    assertEquals(1.0f, crossLineBeat.intensity, 0.05f)

    val finalTailBeat = computeKineticSongSpotlightFrame(songBeats, curSec = 19.2f)
    assertTrue(finalTailBeat.showBeat)
    assertEquals(3, finalTailBeat.beatIndex)
    assertEquals(1.0f, finalTailBeat.intensity, 0.05f)
  }

  @Test
  fun consecutiveShortWordsPairOntoOneLineAndLongWordsStaySmall() {
    val line = LyricLine(
      timeSec = 5f,
      endSec = 11f,
      text = "I am in the dark forever",
      part = DuetPart.CENTER,
      wordTimings = listOf(
        WordTiming(5.0f, 5.4f, "I"),
        WordTiming(5.4f, 5.8f, "am"),
        WordTiming(5.8f, 6.2f, "in"),
        WordTiming(6.2f, 6.6f, "the"),
        WordTiming(6.6f, 7.6f, "dark"),
        WordTiming(7.6f, 11.0f, "forever") // 7 letters -> must stay SMALL
      )
    )
    val beats = buildKineticSongBeats(listOf(line))
    // Paired rows: ["I am", "in the", "dark", "forever"] -> Beat 0 has 3 rows, Beat 1 has 1 trailing row
    assertEquals(2, beats.size)
    assertEquals(listOf("I am", "in the", "dark"), beats[0].lines.map { it.displayText })
    assertEquals(listOf("forever"), beats[1].lines.map { it.displayText })
    // Trailing 1-line beat with a single 7+ letter word ("forever") still stays SMALL
    assertEquals(listOf(KineticWordSizeTier.SMALL), beats[1].wordTiers)

    // Beat where ALL 3 lines have 7+ letters -> applies random 3-size (SMALL, MEDIUM, LARGE), NOT 1x for all lines
    val allLong = LyricLine(
      timeSec = 12f,
      endSec = 16f,
      text = "tonight forevermore beautifully",
      part = DuetPart.CENTER
    )
    val longBeats = buildKineticSongBeats(listOf(allLong))
    assertEquals(1, longBeats.size)
    assertEquals(
      setOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE),
      longBeats[0].wordTiers.toSet()
    )

    // Beat where 2 of 3 lines have 7+ letters -> applies all 3 sizes (never collapses to 1x)
    val twoLongOfThree = LyricLine(
      timeSec = 17f,
      endSec = 20f,
      text = "calling waiting now",
      part = DuetPart.CENTER
    )
    val twoLongBeats = buildKineticSongBeats(listOf(twoLongOfThree))
    assertEquals(1, twoLongBeats.size)
    assertEquals(
      setOf(KineticWordSizeTier.SMALL, KineticWordSizeTier.MEDIUM, KineticWordSizeTier.LARGE),
      twoLongBeats[0].wordTiers.toSet()
    )

    // Beat where 2 of 2 lines have 7+ letters -> mixed sizing with LARGE highlight (not [SMALL, SMALL])
    val allLongTwoLines = LyricLine(
      timeSec = 21f,
      endSec = 24f,
      text = "tonight forever",
      part = DuetPart.CENTER
    )
    val twoLineLongBeats = buildKineticSongBeats(listOf(allLongTwoLines))
    assertEquals(1, twoLineLongBeats.size)
    assertTrue(KineticWordSizeTier.LARGE in twoLineLongBeats[0].wordTiers)
    assertTrue(twoLineLongBeats[0].wordTiers.toSet().size >= 2)

    // Consecutive 1-3 letter words separated by a long >2s silence do NOT merge onto one line
    val gapShort0 = LyricLine(timeSec = 1f, endSec = 2f, text = "you", part = DuetPart.CENTER)
    val gapShort1 = LyricLine(timeSec = 6f, endSec = 7f, text = "me", part = DuetPart.CENTER)
    val gapBeats = buildKineticSongBeats(listOf(gapShort0, gapShort1))
    assertEquals(1, gapBeats.size)
    assertEquals(listOf("you", "me"), gapBeats[0].lines.map { it.displayText })
  }

  @Test
  fun spotlightExpandsClearRadiusForTwoWordsAndTwoOrThreeLines() {
    val oneWordBeat = buildKineticBeats(
      LyricLine(timeSec = 1f, endSec = 2f, text = "Glow", part = DuetPart.CENTER)
    ).first()
    val twoWordOneLineBeat = buildKineticBeats(
      LyricLine(timeSec = 2f, endSec = 3f, text = "In the", part = DuetPart.CENTER)
    ).first()
    val twoLineBeat = buildKineticBeats(
      LyricLine(timeSec = 3f, endSec = 5f, text = "Dark skies", part = DuetPart.CENTER)
    ).first()
    val threeLineBeat = buildKineticBeats(
      LyricLine(timeSec = 5f, endSec = 8f, text = "Every bright spark", part = DuetPart.CENTER)
    ).first()

    val expand1W = computeKineticBeatExpandScale(oneWordBeat)
    val expand2W = computeKineticBeatExpandScale(twoWordOneLineBeat)
    val expand2L = computeKineticBeatExpandScale(twoLineBeat)
    val expand3L = computeKineticBeatExpandScale(threeLineBeat)

    assertTrue("2 words on 1 line should expand spotlight", expand2W > expand1W)
    assertTrue("2 lines should expand spotlight", expand2L > expand1W)
    assertTrue("3 lines should expand spotlight more than 2 lines", expand3L > expand2L)

    val smallRadius = computeKineticSpotlightRadiusPx(
      minDimensionPx = 1080f,
      active = 1f,
      clearAreaScale = 0.55f,
      expandScale = expand1W,
      lyricsWidthPx = 220f,
      lyricsHeightPx = 90f
    )
    val pairedRadius = computeKineticSpotlightRadiusPx(
      minDimensionPx = 1080f,
      active = 1f,
      clearAreaScale = 0.55f,
      expandScale = expand2W,
      lyricsWidthPx = 580f,
      lyricsHeightPx = 110f
    )
    val threeLineRadius = computeKineticSpotlightRadiusPx(
      minDimensionPx = 1080f,
      active = 1f,
      clearAreaScale = 0.55f,
      expandScale = expand3L,
      lyricsWidthPx = 640f,
      lyricsHeightPx = 420f
    )

    assertTrue("Paired 2-word layout must expand spotlight radius", pairedRadius > smallRadius)
    assertTrue("3-line layout must expand spotlight radius past 2-word layout", threeLineRadius > pairedRadius)
  }
}
