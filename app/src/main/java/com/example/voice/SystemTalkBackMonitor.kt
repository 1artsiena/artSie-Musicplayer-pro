package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Detects when Android's system TalkBack / accessibility screen reader is actively speaking
 * (AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY) on API 26+, with a short release debounce so
 * multi-part announcements stay smoothly ducked or paused until TalkBack finishes speaking.
 */
class SystemTalkBackMonitor(context: Context) {

  private val appContext = context.applicationContext
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private var releaseJob: Job? = null
  private var startJob: Job? = null
  private var callback: Any? = null
  @Volatile private var released: Boolean = false

  init {
    startJob = scope.launch {
      delay(650L)
      if (!released) {
        start()
      }
    }
  }

  private fun start() {
    if (released || callback != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val am = audioManager ?: return
    val cb = object : AudioManager.AudioPlaybackCallback() {
      override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
        val activeAccessibilitySpeech = configs.any { cfg ->
          cfg.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
        }
        scope.launch {
          handleActiveState(activeAccessibilitySpeech)
        }
      }
    }
    callback = cb
    runCatching {
      am.registerAudioPlaybackCallback(cb, Handler(Looper.getMainLooper()))
      val currentActive = am.activePlaybackConfigurations.any { cfg ->
        cfg.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
      }
      handleActiveState(currentActive)
    }
  }

  private fun handleActiveState(active: Boolean) {
    if (active) {
      releaseJob?.cancel()
      _isSpeaking.value = true
    } else if (_isSpeaking.value) {
      releaseJob?.cancel()
      releaseJob = scope.launch {
        delay(350L)
        _isSpeaking.value = false
      }
    }
  }

  fun release() {
    released = true
    startJob?.cancel()
    releaseJob?.cancel()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val cb = callback as? AudioManager.AudioPlaybackCallback
      if (cb != null) {
        runCatching { audioManager?.unregisterAudioPlaybackCallback(cb) }
      }
    }
    callback = null
    _isSpeaking.value = false
  }
}
