package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.model.EqSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class EqBandMeta(
  val index: Int,
  val centerHz: Int,
  val minMb: Int,
  val maxMb: Int
)

object AudioDspHardwareRegistry {
  val DEFAULT_ISO_CENTERS_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

  private val _bandsMeta = MutableStateFlow(
    DEFAULT_ISO_CENTERS_HZ.mapIndexed { idx, hz ->
      EqBandMeta(index = idx, centerHz = hz, minMb = -1500, maxMb = 1500)
    }
  )
  val bandsMeta: StateFlow<List<EqBandMeta>> = _bandsMeta.asStateFlow()

  private val _isHardwareAttached = MutableStateFlow(false)
  val isHardwareAttached: StateFlow<Boolean> = _isHardwareAttached.asStateFlow()

  internal fun updateHardwareBands(bands: List<EqBandMeta>, hardwareAttached: Boolean) {
    if (bands.isNotEmpty()) {
      _bandsMeta.value = bands
      _isHardwareAttached.value = hardwareAttached
    } else if (!hardwareAttached) {
      _isHardwareAttached.value = false
    }
  }
}

/**
 * Enhances hardware audio quality via multi-band Equalizer, BassBoost, LoudnessEnhancer,
 * and Spatial Audio (Virtualizer) attached to ExoPlayer's audioSessionId.
 */
class AudioEnhancerManager {
  private var currentSessionId: Int = 0
  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var virtualizer: Virtualizer? = null
  private var lastSettings: EqSettings = EqSettings()
  private var hasAppliedSettings: Boolean = false
  private var isBitPerfectBypassed: Boolean = false

  fun setBitPerfectBypass(bypass: Boolean) {
    if (isBitPerfectBypassed == bypass) return
    isBitPerfectBypassed = bypass
    if (bypass) {
      disableAllEffects()
    } else if (currentSessionId != 0) {
      applySettings(lastSettings, force = true)
    }
  }

  private fun disableAllEffects() {
    runCatching { equalizer?.enabled = false }
    runCatching { bassBoost?.enabled = false }
    runCatching { loudnessEnhancer?.enabled = false }
    runCatching { virtualizer?.enabled = false }
  }

  fun attachToAudioSession(audioSessionId: Int, settings: EqSettings) {
    if (audioSessionId == 0) {
      lastSettings = settings
      return
    }
    if (audioSessionId == currentSessionId && equalizer != null) {
      applySettings(settings)
      return
    }
    release()
    lastSettings = settings
    currentSessionId = audioSessionId

    runCatching {
      equalizer = Equalizer(0, audioSessionId).apply {
        enabled = !isBitPerfectBypassed
        val numBands = numberOfBands.toInt()
        val levelRange = bandLevelRange
        val minMb = levelRange[0].toInt()
        val maxMb = levelRange[1].toInt()
        val meta = (0 until numBands).map { b ->
          EqBandMeta(
            index = b,
            centerHz = (getCenterFreq(b.toShort()) / 1000).coerceAtLeast(20),
            minMb = minMb,
            maxMb = maxMb
          )
        }
        AudioDspHardwareRegistry.updateHardwareBands(meta, hardwareAttached = true)
      }
    }
    runCatching {
      bassBoost = BassBoost(0, audioSessionId).apply {
        enabled = !isBitPerfectBypassed && settings.studioClarityEnabled
      }
    }
    runCatching {
      loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
        enabled = !isBitPerfectBypassed && settings.studioClarityEnabled
      }
    }
    runCatching {
      virtualizer = Virtualizer(0, audioSessionId).apply {
        enabled = !isBitPerfectBypassed && settings.spatialAudioEnabled
      }
    }
    applySettings(settings, force = true)
  }

  fun applySettings(settings: EqSettings, force: Boolean = false) {
    if (!force && hasAppliedSettings && settings == lastSettings) return
    lastSettings = settings
    hasAppliedSettings = true

    if (isBitPerfectBypassed) {
      disableAllEffects()
      return
    }

    equalizer?.let { eq ->
      runCatching {
        eq.enabled = true
        val numBands = eq.numberOfBands.toInt()
        val levelRange = eq.bandLevelRange
        val minMb = levelRange[0].toInt()
        val maxMb = levelRange[1].toInt()

        val hasCustomBands = settings.bandLevelsMb.isNotEmpty()
        for (band in 0 until numBands) {
          val targetMb = if (hasCustomBands) {
            if (settings.bandLevelsMb.size == numBands) {
              settings.bandLevelsMb[band]
            } else {
              // Interpolate from stored UI bands (e.g. 10 ISO bands) onto hardware band index
              val centerHz = (eq.getCenterFreq(band.toShort()) / 1000).coerceAtLeast(20)
              interpolateBandLevelMb(settings.bandLevelsMb, centerHz)
            }
          } else {
            val centerHz = eq.getCenterFreq(band.toShort()) / 1000
            val targetDb = when {
              centerHz <= 350 -> settings.bassDb
              centerHz <= 2400 -> settings.midDb
              else -> settings.trebleDb
            }
            val ratio = (targetDb / 12f).coerceIn(-1f, 1f)
            if (ratio >= 0f) (ratio * maxMb).roundToInt() else (-ratio * minMb).roundToInt()
          }
          eq.setBandLevel(band.toShort(), targetMb.coerceIn(minMb, maxMb).toShort())
        }
      }
    }

    bassBoost?.let { bb ->
      runCatching {
        bb.enabled = settings.studioClarityEnabled && settings.bassBoostStrength > 0
        if (bb.strengthSupported) {
          val strength = settings.bassBoostStrength.coerceIn(0, 1000).toShort()
          bb.setStrength(strength)
        }
      }
    }

    loudnessEnhancer?.let { le ->
      runCatching {
        le.enabled = settings.studioClarityEnabled && settings.loudnessGainMb > 0
        le.setTargetGain(settings.loudnessGainMb.coerceIn(0, 1200))
      }
    }

    virtualizer?.let { virt ->
      runCatching {
        virt.enabled = settings.spatialAudioEnabled && settings.spatialAudioStrength > 0
        if (virt.strengthSupported) {
          val strength = settings.spatialAudioStrength.coerceIn(0, 1000).toShort()
          virt.setStrength(strength)
        }
      }
    }
  }

  private fun interpolateBandLevelMb(storedLevels: List<Int>, centerHz: Int): Int {
    if (storedLevels.isEmpty()) return 0
    val refCenters = AudioDspHardwareRegistry.DEFAULT_ISO_CENTERS_HZ
    val count = minOf(storedLevels.size, refCenters.size)
    if (count == 1) return storedLevels[0]
    var closestIdx = 0
    var minDiff = Int.MAX_VALUE
    for (i in 0 until count) {
      val diff = kotlin.math.abs(refCenters[i] - centerHz)
      if (diff < minDiff) {
        minDiff = diff
        closestIdx = i
      }
    }
    return storedLevels[closestIdx]
  }

  fun release() {
    runCatching { equalizer?.release() }
    runCatching { bassBoost?.release() }
    runCatching { loudnessEnhancer?.release() }
    runCatching { virtualizer?.release() }
    equalizer = null
    bassBoost = null
    loudnessEnhancer = null
    virtualizer = null
    currentSessionId = 0
    hasAppliedSettings = false
    AudioDspHardwareRegistry.updateHardwareBands(emptyList(), hardwareAttached = false)
  }
}
