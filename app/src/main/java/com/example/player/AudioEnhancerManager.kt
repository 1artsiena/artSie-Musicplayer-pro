package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.model.EqSettings
import kotlin.math.roundToInt

/**
 * Enhances hardware audio quality via Equalizer (Bass/Mid/Treble mapped to device bands),
 * BassBoost, and LoudnessEnhancer attached to ExoPlayer's audioSessionId.
 */
class AudioEnhancerManager {
  private var currentSessionId: Int = 0
  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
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
      equalizer = Equalizer(0, audioSessionId).apply { enabled = !isBitPerfectBypassed }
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

        for (band in 0 until numBands) {
          val centerHz = eq.getCenterFreq(band.toShort()) / 1000 // mHz -> Hz
          val targetDb = when {
            centerHz <= 350 -> settings.bassDb
            centerHz <= 2400 -> settings.midDb
            else -> settings.trebleDb
          }
          // Map -12..+12 dB to device millibel range (-1500..+1500 typical)
          val ratio = (targetDb / 12f).coerceIn(-1f, 1f)
          val mb = if (ratio >= 0f) {
            (ratio * maxMb).roundToInt()
          } else {
            (-ratio * minMb).roundToInt()
          }
          eq.setBandLevel(band.toShort(), mb.coerceIn(minMb, maxMb).toShort())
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
  }

  fun release() {
    runCatching { equalizer?.release() }
    runCatching { bassBoost?.release() }
    runCatching { loudnessEnhancer?.release() }
    equalizer = null
    bassBoost = null
    loudnessEnhancer = null
    currentSessionId = 0
    hasAppliedSettings = false
  }
}
