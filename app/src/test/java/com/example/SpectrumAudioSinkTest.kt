package com.example

import com.example.player.SpectrumAudioSink
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpectrumAudioSinkTest {

  @Test
  fun nebulaWaveBassPeakAndImpulseReactSharplyToLowFrequencyHits() {
    val analyzer = SpectrumAudioSink.SpectrumAnalyzerEngine()
    val fftSize = 512
    val sr = 44100
    val ring = FloatArray(fftSize)

    // Warm up slow bass floor with quiet high-frequency shimmer (4500 Hz)
    var baselineFrame = analyzer.analyzeRing(ring, 0)
    for (hop in 0 until 8) {
      for (i in 0 until fftSize) {
        val t = (hop * fftSize + i).toDouble() / sr
        ring[i] = (0.04 * sin(2.0 * PI * 4500.0 * t)).toFloat()
      }
      baselineFrame = analyzer.analyzeRing(ring, 0)
    }

    // Inject a strong 85 Hz sub-bass / kick-drum low-frequency pulse
    for (i in 0 until fftSize) {
      val t = i.toDouble() / sr
      ring[i] = (0.65 * sin(2.0 * PI * 85.0 * t)).toFloat()
    }
    val kickFrame = analyzer.analyzeRing(ring, 0)

    assertTrue(
      "Expected bassPeak to surge sharply on 85 Hz kick hit (baseline=${baselineFrame.bassPeak}, kick=${kickFrame.bassPeak})",
      kickFrame.bassPeak > baselineFrame.bassPeak + 0.45f
    )
    assertTrue(
      "Expected bassImpulse transient trigger > 0.40 on low-frequency hit, got ${kickFrame.bassImpulse}",
      kickFrame.bassImpulse > 0.40f
    )
  }
}
