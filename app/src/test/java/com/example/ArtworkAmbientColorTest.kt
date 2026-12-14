package com.example

import com.example.model.BitPerfectStatus
import com.example.model.Track
import com.example.ui.screens.buildEditorialHeadlineAnnotated
import com.example.ui.theme.computeArtworkAmbientPaletteArgb
import com.example.ui.theme.computeDominantArtworkColorArgb
import com.example.ui.theme.computeOnAmbientTextColorsArgb
import com.example.ui.theme.tuneAmbientHighlightArgb
import com.example.util.AudioFileTechInfo
import com.example.util.AudioTechSummaryCache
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

  @Test
  fun `computeOnAmbientTextColorsArgb preserves hue on chromatic covers and stays bright`() {
    val (redPrimary, redSecondary) = computeOnAmbientTextColorsArgb(0xFFE63946.toInt())
    val pr = (redPrimary ushr 16) and 0xFF
    val pg = (redPrimary ushr 8) and 0xFF
    val pb = redPrimary and 0xFF
    val sr = (redSecondary ushr 16) and 0xFF
    val sg = (redSecondary ushr 8) and 0xFF
    assertTrue("Expected warm pastel primary text (r=$pr > g=$pg, b=$pb)", pr > pg && pr > pb)
    assertTrue("Expected primary lighter than secondary ($pr vs $sr)", pr > sr && pg > sg)

    val (grayPrimary, graySecondary) = computeOnAmbientTextColorsArgb(0xFF777777.toInt())
    val gr = (grayPrimary ushr 16) and 0xFF
    val srGray = (graySecondary ushr 16) and 0xFF
    assertTrue("Expected crisp near-white text for monochrome cover (r=$gr)", gr > 220)
    assertTrue("Expected secondary dimmer than primary ($srGray < $gr)", srGray < gr)
  }

  @Test
  fun `formatSpecLine and buildEditorialHeadlineAnnotated format track info cleanly`() {
    val track = Track(
      id = "t1",
      signature = "sig_t1",
      uriString = "file:///music/song.mp3",
      fileName = "song.mp3",
      title = "Ako Ang Bagyo - Ai Scusta",
      artist = "Unknown Artist",
      album = "Songs",
      genre = "Pop",
      durationMs = 310_000L,
      addedAt = 1_000L
    )
    val info = AudioFileTechInfo(
      formatLabel = "MP3 • audio/mpeg",
      codecLabel = "MPEG",
      sampleRateHz = 44100,
      channelCount = 2,
      bitrateBps = 64000
    )
    val spec = AudioTechSummaryCache.formatSpecLine(info, track, BitPerfectStatus())
    assertEquals("MP3 • 44.1 kHz • 64 kbps • Stereo", spec)

    val headline = buildEditorialHeadlineAnnotated("Ako Ang Bagyo")
    assertEquals("Ako Ang Bagyo", headline.text)
    assertEquals(2, headline.spanStyles.size)
  }
}
