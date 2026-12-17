package com.example.player

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class SpectrumFrame(
  val bins: FloatArray = FloatArray(64),
  val wave: FloatArray = FloatArray(64),
  val bassEnergy: Float = 0f,
  val midEnergy: Float = 0f,
  val bassPeak: Float = 0f,
  val bassImpulse: Float = 0f
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is SpectrumFrame) return false
    return bassEnergy == other.bassEnergy &&
      midEnergy == other.midEnergy &&
      bassPeak == other.bassPeak &&
      bassImpulse == other.bassImpulse &&
      bins.contentEquals(other.bins)
  }

  override fun hashCode(): Int {
    var result = bins.contentHashCode()
    result = 31 * result + bassPeak.hashCode()
    result = 31 * result + bassImpulse.hashCode()
    return result
  }
}

/**
 * Captures real-time PCM samples directly from ExoPlayer's audio pipeline via TeeAudioProcessor.
 * Zero microphone permission required.
 */
@UnstableApi
object SpectrumAudioSink : TeeAudioProcessor.AudioBufferSink {

  private const val FFT_SIZE = 512
  private const val OUT_BINS = 64

  private val _spectrumFlow = MutableStateFlow(SpectrumFrame())
  val spectrumFlow: StateFlow<SpectrumFrame> = _spectrumFlow.asStateFlow()

  private val _isAudioSounding = MutableStateFlow(false)
  val isAudioSounding: StateFlow<Boolean> = _isAudioSounding.asStateFlow()

  private var channelCount = 2
  private var encoding = C.ENCODING_PCM_16BIT

  private val sampleRing = FloatArray(FFT_SIZE)
  private var ringCursor = 0
  private val analyzer = SpectrumAnalyzerEngine()

  private val sinkLock = Any()

  @Volatile private var lastEmitNs = 0L

  override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
    synchronized(sinkLock) {
      this.channelCount = channelCount.coerceAtLeast(1)
      this.encoding = encoding
    }
  }

  override fun handleBuffer(buffer: ByteBuffer) {
    synchronized(sinkLock) {
      processBufferInternal(buffer)
    }
  }

  private fun processBufferInternal(buffer: ByteBuffer) {
    if (buffer.hasRemaining() && !_isAudioSounding.value) {
      _isAudioSounding.value = true
    }
    if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) return

    val dup = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
    val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
    val frameBytes = bytesPerSample * channelCount
    val availableFrames = dup.remaining() / frameBytes
    if (availableFrames < 16) return

    // Always append incoming mono-summed frames into the 512-sample rolling ring
    // so small AudioTrack/ExoPlayer chunks still give full 512-pt low-bass FFT resolution.
    val ch = channelCount
    for (f in 0 until availableFrames) {
      val frameOffset = f * frameBytes
      var sum = 0f
      for (c in 0 until ch) {
        val sampleOffset = frameOffset + c * bytesPerSample
        val s = if (encoding == C.ENCODING_PCM_FLOAT) {
          dup.getFloat(sampleOffset).coerceIn(-1f, 1f)
        } else {
          dup.getShort(sampleOffset) / 32768f
        }
        sum += s
      }
      sampleRing[ringCursor] = sum / ch.toFloat()
      ringCursor = (ringCursor + 1) % FFT_SIZE
    }

    val now = System.nanoTime()
    // Throttle FFT emissions to ~45fps to stay buttery and battery-friendly
    if (now - lastEmitNs < 22_000_000L) return
    lastEmitNs = now

    _spectrumFlow.value = analyzer.analyzeRing(sampleRing, ringCursor)
  }

  fun clearSoundingSignal() {
    _isAudioSounding.value = false
  }

  fun reset() {
    synchronized(sinkLock) {
      sampleRing.fill(0f)
      ringCursor = 0
      lastEmitNs = 0L
      analyzer.reset()
      _spectrumFlow.value = SpectrumFrame()
      _isAudioSounding.value = false
    }
  }

  /**
   * Deterministic FFT + low-frequency peak/transient analyzer exposed for JVM unit testing.
   */
  class SpectrumAnalyzerEngine {
    private val real = DoubleArray(FFT_SIZE)
    private val imag = DoubleArray(FFT_SIZE)
    private val smoothedBins = FloatArray(OUT_BINS)
    private var bassPeakEnv = 0f
    private var bassSlowFloor = 0f
    private var bassImpulseEnv = 0f

    private val hannWindow = DoubleArray(FFT_SIZE) { i ->
      0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
    }

    fun reset() {
      smoothedBins.fill(0f)
      bassPeakEnv = 0f
      bassSlowFloor = 0f
      bassImpulseEnv = 0f
    }

    fun analyzeRing(ring: FloatArray, cursor: Int): SpectrumFrame {
      val waveOut = FloatArray(OUT_BINS)
      for (i in 0 until FFT_SIZE) {
        val idx = (cursor + i) % FFT_SIZE
        real[i] = ring[idx] * hannWindow[i]
        imag[i] = 0.0
      }

      for (wIdx in 0 until OUT_BINS) {
        val offset = (wIdx * FFT_SIZE) / OUT_BINS
        val idx = (cursor + offset) % FFT_SIZE
        waveOut[wIdx] = ring[idx]
      }

      fft(real, imag)

      val outBins = FloatArray(OUT_BINS)
      val halfFft = FFT_SIZE / 2
      val maxUsableBin = (halfFft * 0.56f).toInt().coerceIn(OUT_BINS / 2, halfFft - 1)
      var bassSum = 0f
      var midSum = 0f
      var subBassMax = 0f

      val minDb = -86.0
      val maxDb = -20.0
      val dbRange = maxDb - minDb
      val logSpan = ln(maxUsableBin.toDouble())

      for (b in 0 until OUT_BINS) {
        val frac0 = b.toDouble() / OUT_BINS.toDouble()
        val frac1 = (b + 1).toDouble() / OUT_BINS.toDouble()
        val k0Log = kotlin.math.exp(frac0 * logSpan)
        val k1Log = kotlin.math.exp(frac1 * logSpan)
        val k0Lin = 1.0 + frac0 * (maxUsableBin - 1.0)
        val k1Lin = 1.0 + frac1 * (maxUsableBin - 1.0)
        val startBin = (0.55 * k0Log + 0.45 * k0Lin).toInt().coerceIn(1, halfFft - 1)
        val endBin = max(startBin + 1, (0.55 * k1Log + 0.45 * k1Lin).toInt()).coerceAtMost(halfFft)

        var peakMag = 0.0
        for (k in startBin until endBin) {
          val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]) / (FFT_SIZE * 0.5)
          if (mag > peakMag) peakMag = mag
        }

        val tiltGain = 1.0 + (b / OUT_BINS.toDouble()).pow(0.85) * 0.45
        val db = 20.0 * kotlin.math.log10((peakMag * tiltGain).coerceAtLeast(1e-7))
        val normalized = ((db - minDb) / dbRange).toFloat().coerceIn(0f, 1.35f)

        val prev = smoothedBins[b]
        val coeff = if (normalized > prev) 0.44f else 0.26f
        val smooth = prev * (1f - coeff) + normalized * coeff
        smoothedBins[b] = smooth
        outBins[b] = smooth

        if (b < 8) {
          bassSum += smooth
          if (b < 6 && normalized > subBassMax) subBassMax = normalized
        } else if (b in 12..34) {
          midSum += smooth
        }
      }

      val bassEnergy = (bassSum / 8f).coerceIn(0f, 1.25f)
      val midEnergy = (midSum / 23f).coerceIn(0f, 1.25f)

      // Dedicated low-frequency peak envelope & kick transient impulse detector
      val rawBassPeak = (subBassMax * 0.68f + bassEnergy * 0.32f).coerceIn(0f, 1.35f)
      val peakCoeff = if (rawBassPeak > bassPeakEnv) 0.86f else 0.18f
      bassPeakEnv += (rawBassPeak - bassPeakEnv) * peakCoeff

      val floorCoeff = if (rawBassPeak > bassSlowFloor) 0.08f else 0.03f
      bassSlowFloor += (rawBassPeak - bassSlowFloor) * floorCoeff

      val risingSurge = ((rawBassPeak - bassSlowFloor) - 0.05f).coerceAtLeast(0f)
      val rawImpulse = (risingSurge * 2.85f).coerceIn(0f, 1.0f)
      bassImpulseEnv = if (rawImpulse > bassImpulseEnv) {
        rawImpulse
      } else {
        (bassImpulseEnv * 0.80f).coerceAtLeast(0f)
      }

      return SpectrumFrame(
        bins = outBins,
        wave = waveOut,
        bassEnergy = bassEnergy,
        midEnergy = midEnergy,
        bassPeak = bassPeakEnv.coerceIn(0f, 1.35f),
        bassImpulse = bassImpulseEnv.coerceIn(0f, 1.0f)
      )
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
      val n = re.size
      var j = 0
      for (i in 1 until n) {
        var bit = n shr 1
        while (j and bit != 0) {
          j = j xor bit
          bit = bit shr 1
        }
        j = j xor bit
        if (i < j) {
          val tr = re[i]; re[i] = re[j]; re[j] = tr
          val ti = im[i]; im[i] = im[j]; im[j] = ti
        }
      }
      var len = 2
      while (len <= n) {
        val ang = -2.0 * PI / len
        val wlenR = cos(ang)
        val wlenI = sin(ang)
        var i = 0
        while (i < n) {
          var wR = 1.0
          var wI = 0.0
          for (k in 0 until len / 2) {
            val uR = re[i + k]
            val uI = im[i + k]
            val vR = re[i + k + len / 2] * wR - im[i + k + len / 2] * wI
            val vI = re[i + k + len / 2] * wI + im[i + k + len / 2] * wR
            re[i + k] = uR + vR
            im[i + k] = uI + vI
            re[i + k + len / 2] = uR - vR
            im[i + k + len / 2] = uI - vI
            val nextWR = wR * wlenR - wI * wlenI
            wI = wR * wlenI + wI * wlenR
            wR = nextWR
          }
          i += len
        }
        len = len shl 1
      }
    }
  }
}
