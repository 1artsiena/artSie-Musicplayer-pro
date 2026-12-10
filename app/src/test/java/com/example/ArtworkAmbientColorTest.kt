package com.example

import com.example.ui.theme.computeArtworkAmbientPaletteArgb
import com.example.ui.theme.computeDominantArtworkColorArgb
import com.example.ui.theme.tuneAmbientHighlightArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkAmbientColorTest {

  @Test
  fun `computeDominantArtworkColorArgb skips near white and picks dominant chromatic color`() {
    val fallback = 0xFFF500D6.toInt()
    val white = 0xFFFFFFFF.toInt()
    val coralRed = 0xFFE63946.toInt()
    val teal = 0xFF2A9D8F.toInt()
    val pixels = IntArray(100) { idx ->
      when {
        idx < 60 -> white
        idx < 90 -> coralRed
        else -> teal
      }
    }

    val dominant = computeDominantArtworkColorArgb(pixels, fallback)
    val r = (dominant ushr 16) and 0xFF
    val g = (dominant ushr 8) and 0xFF
    val b = dominant and 0xFF
    assertTrue("Expected coral red to dominate (got r=$r g=$g b=$b)", r > g && r > b)
  }

  @Test
  fun `computeDominantArtworkColorArgb returns fallback for grayscale or empty input`() {
    val fallback = 0xFFF500D6.toInt()
    assertEquals(fallback, computeDominantArtworkColorArgb(intArrayOf(), fallback))

    val grayPixels = IntArray(40) { 0xFF888888.toInt() }
    assertEquals(fallback, computeDominantArtworkColorArgb(grayPixels, fallback))
  }

  @Test
  fun `tuneAmbientHighlightArgb keeps light-theme highlights balanced and readable`() {
    val overlyDarkSeed = 0xFF1A0526.toInt()
    val tunedLight = tuneAmbientHighlightArgb(overlyDarkSeed, isDarkSurface = false)
    val r = ((tunedLight ushr 16) and 0xFF) / 255f
    val g = ((tunedLight ushr 8) and 0xFF) / 255f
    val b = (tunedLight and 0xFF) / 255f
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val l = (maxC + minC) * 0.5f

    assertTrue("Light surface accent lightness ($l) should sit in readable mid range", l in 0.42f..0.62f)
  }

  @Test
  fun `computeArtworkAmbientPaletteArgb extracts distinct primary secondary and dark deep base`() {
    val fallbackPrimary = 0xFFF500D6.toInt()
    val fallbackSecondary = 0xFF00D8FF.toInt()
    val warmCoral = 0xFFE63946.toInt()
    val oceanBlue = 0xFF1D4ED8.toInt()
    val pixels = IntArray(100) { idx ->
      if (idx < 65) warmCoral else oceanBlue
    }

    val palette = computeArtworkAmbientPaletteArgb(pixels, fallbackPrimary, fallbackSecondary)

    val pR = (palette.primaryArgb ushr 16) and 0xFF
    val pB = palette.primaryArgb and 0xFF
    val sR = (palette.secondaryArgb ushr 16) and 0xFF
    val sB = palette.secondaryArgb and 0xFF
    assertTrue("Expected warm primary (r=$pR > b=$pB)", pR > pB)
    assertTrue("Expected cool secondary (b=$sB > r=$sR)", sB > sR)

    val deepR = ((palette.deepBaseArgb ushr 16) and 0xFF) / 255f
    val deepG = ((palette.deepBaseArgb ushr 8) and 0xFF) / 255f
    val deepB = (palette.deepBaseArgb and 0xFF) / 255f
    val deepLightness = (maxOf(deepR, deepG, deepB) + minOf(deepR, deepG, deepB)) * 0.5f
    assertTrue("Expected deep atmospheric base darkness ($deepLightness)", deepLightness < 0.22f)
  }

  @Test
  fun `computeArtworkAmbientPaletteArgb shifts secondary analogously for monochrome cover`() {
    val fallbackPrimary = 0xFFF500D6.toInt()
    val fallbackSecondary = 0xFF00D8FF.toInt()
    val emerald = 0xFF10B981.toInt()
    val pixels = IntArray(60) { emerald }

    val palette = computeArtworkAmbientPaletteArgb(pixels, fallbackPrimary, fallbackSecondary)
    assertNotEquals("Expected secondary stop to differ slightly from primary", palette.primaryArgb, palette.secondaryArgb)
  }
}
