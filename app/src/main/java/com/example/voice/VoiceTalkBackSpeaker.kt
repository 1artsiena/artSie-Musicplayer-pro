package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.model.AppSettings
import com.example.model.DEFAULT_TALKBACK_VOICE_NAME
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
  val voiceName: String,
  val label: String,
  val isNetworkRequired: Boolean
)

class VoiceTalkBackSpeaker(context: Context) {

  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _availableVoices = MutableStateFlow(
    listOf(TtsVoiceOption("", "System Default (Auto)", false))
  )
  val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private var tts: TextToSpeech? = null
  private var isReady: Boolean = false
  private var isInitializing: Boolean = false
  private var currentSettings: AppSettings = AppSettings()
  private var voiceLookup: Map<String, Voice> = emptyMap()
  private var safetyTimeoutJob: Job? = null
  private var voicesRefreshJob: Job? = null
  private var pendingRefreshVoices: Boolean = false
  private var pendingSpeak: Pair<String, Boolean>? = null
  @Volatile private var voicesLoaded: Boolean = false
  @Volatile private var activeUtteranceId: String? = null

  private fun ensureTtsInitialized() {
    if (tts != null || isInitializing) return
    isInitializing = true
    tts = TextToSpeech(appContext) { status ->
      isInitializing = false
      if (status == TextToSpeech.SUCCESS) {
        isReady = true
        configureTtsAudioAndListeners()
        if (currentSettings.talkBackEnabled || pendingRefreshVoices) {
          pendingRefreshVoices = false
          refreshInstalledVoices()
        }
        val queued = pendingSpeak
        pendingSpeak = null
        if (queued != null) {
          speak(queued.first, forceEvenIfDisabled = queued.second)
        }
      } else {
        isReady = false
        pendingSpeak = null
      }
    }
  }

  private fun configureTtsAudioAndListeners() {
    val engine = tts ?: return
    runCatching {
      engine.setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANT)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
      )
    }
    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
      override fun onStart(utteranceId: String?) {
        scope.launch {
          if (utteranceId == null || utteranceId == activeUtteranceId) {
            _isSpeaking.value = true
          }
        }
      }

      override fun onDone(utteranceId: String?) {
        scope.launch {
          if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeUtteranceId = null
            safetyTimeoutJob?.cancel()
            _isSpeaking.value = false
          }
        }
      }

      @Deprecated("Deprecated in Java")
      override fun onError(utteranceId: String?) {
        scope.launch {
          if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeUtteranceId = null
            safetyTimeoutJob?.cancel()
            _isSpeaking.value = false
          }
        }
      }

      override fun onError(utteranceId: String?, errorCode: Int) {
        scope.launch {
          if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeUtteranceId = null
            safetyTimeoutJob?.cancel()
            _isSpeaking.value = false
          }
        }
      }

      override fun onStop(utteranceId: String?, interrupted: Boolean) {
        scope.launch {
          if (utteranceId == null || utteranceId == activeUtteranceId) {
            activeUtteranceId = null
            safetyTimeoutJob?.cancel()
            _isSpeaking.value = false
          }
        }
      }
    })
  }

  fun refreshInstalledVoices() {
    val engine = tts
    if (engine == null || !isReady) {
      pendingRefreshVoices = true
      ensureTtsInitialized()
      return
    }
    if (voicesRefreshJob?.isActive == true) return
    voicesRefreshJob = scope.launch {
      val computed = withContext(Dispatchers.Default) {
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (rawVoices.isEmpty()) return@withContext null

        val defaultLang = Locale.getDefault().language
        val sorted = rawVoices
          .sortedWith(
            compareBy<Voice>(
              { it.locale.language != defaultLang },
              { it.isNetworkConnectionRequired },
              { it.locale.toLanguageTag() },
              { it.name }
            )
          )

        val lookup = sorted.associateBy { it.name }
        val formatted = buildList(sorted.size + 1) {
          add(TtsVoiceOption("", "System Default (Auto)", false))
          sorted.forEachIndexed { idx, voice ->
            add(
              TtsVoiceOption(
                voiceName = voice.name,
                label = formatVoiceLabel(voice, idx + 1),
                isNetworkRequired = voice.isNetworkConnectionRequired
              )
            )
          }
        }
        lookup to formatted
      } ?: return@launch

      voiceLookup = computed.first
      _availableVoices.value = computed.second
      voicesLoaded = true
    }
  }

  private fun formatVoiceLabel(voice: Voice, index: Int): String {
    val langTag = voice.locale.toLanguageTag()
    val rawShort = voice.name
      .substringAfterLast('#')
      .substringAfterLast('-')
      .removeSuffix("-local")
      .removeSuffix("-network")
      .replace('_', ' ')
      .trim()
      .ifBlank { "Voice $index" }
    val modeTag = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
    val qualityTag = when {
      voice.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
      voice.quality >= Voice.QUALITY_HIGH -> "HQ"
      else -> ""
    }
    val suffix = listOfNotNull(
      qualityTag.takeIf { it.isNotEmpty() },
      modeTag
    ).joinToString(" • ")
    return "$langTag • ${rawShort.uppercase(Locale.ROOT)} ($suffix)"
  }

  fun updateConfig(settings: AppSettings) {
    currentSettings = settings
    if (settings.talkBackEnabled) {
      if (!isReady) {
        ensureTtsInitialized()
      } else if (!voicesLoaded) {
        refreshInstalledVoices()
      }
    }
  }

  private fun resolvePreferredVoice(voiceName: String): Voice? {
    if (voiceName.isBlank()) return null
    voiceLookup[voiceName]?.let { return it }
    voiceLookup.values.firstOrNull { it.name.equals(voiceName, ignoreCase = true) }?.let { return it }
    if (voiceName == DEFAULT_TALKBACK_VOICE_NAME) {
      val voices = voiceLookup.values
      return voices.firstOrNull {
        it.locale.toLanguageTag().equals("fil-PH", ignoreCase = true) &&
          !it.isNetworkConnectionRequired &&
          it.name.contains("language", ignoreCase = true)
      } ?: voices.firstOrNull {
        it.locale.toLanguageTag().equals("fil-PH", ignoreCase = true) &&
          !it.isNetworkConnectionRequired &&
          it.quality >= Voice.QUALITY_HIGH
      } ?: voices.firstOrNull {
        it.locale.toLanguageTag().equals("fil-PH", ignoreCase = true) &&
          !it.isNetworkConnectionRequired
      } ?: voices.firstOrNull {
        it.locale.language.equals("fil", ignoreCase = true) ||
          it.locale.language.equals("tl", ignoreCase = true)
      }
    }
    return null
  }

  fun speak(text: String, forceEvenIfDisabled: Boolean = false) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    val s = currentSettings
    if (!forceEvenIfDisabled && !s.talkBackEnabled) return

    val volume = s.talkBackVolume.coerceIn(0f, 1f)
    if (volume <= 0.01f) return

    val engine = tts
    if (engine == null || !isReady) {
      pendingSpeak = clean to forceEvenIfDisabled
      ensureTtsInitialized()
      return
    }
    scope.launch {
      if (!voicesLoaded && s.talkBackVoiceName.isNotBlank()) {
        val loaded = withContext(Dispatchers.Default) {
          runCatching { engine.voices }.getOrNull().orEmpty().associateBy { it.name }
        }
        if (loaded.isNotEmpty()) {
          voiceLookup = loaded
        }
      }
      runCatching {
        val selectedVoice = resolvePreferredVoice(s.talkBackVoiceName)
        if (selectedVoice != null) {
          engine.voice = selectedVoice
        } else {
          engine.defaultVoice?.let { def ->
            engine.voice = def
          }
        }
        engine.setPitch(s.talkBackPitch.coerceIn(0.6f, 1.6f))
        engine.setSpeechRate(s.talkBackSpeed.coerceIn(0.7f, 1.6f))

        val params = Bundle().apply {
          putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }
        val utteranceId = "artc_${UUID.randomUUID()}"
        activeUtteranceId = utteranceId
        _isSpeaking.value = true
        safetyTimeoutJob?.cancel()
        safetyTimeoutJob = scope.launch {
          delay(10_000L)
          if (activeUtteranceId == utteranceId) {
            activeUtteranceId = null
            _isSpeaking.value = false
          }
        }
        val queued = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (queued != TextToSpeech.SUCCESS) {
          activeUtteranceId = null
          safetyTimeoutJob?.cancel()
          _isSpeaking.value = false
        }
      }.onFailure {
        activeUtteranceId = null
        safetyTimeoutJob?.cancel()
        _isSpeaking.value = false
      }
    }
  }

  fun speakSamplePreview() {
    val presetName = currentSettings.talkBackPreset.label
    speak(
      text = "art C Voice TalkBack ready. Currently using $presetName voice.",
      forceEvenIfDisabled = true
    )
  }

  fun stop() {
    activeUtteranceId = null
    safetyTimeoutJob?.cancel()
    runCatching { tts?.stop() }
    _isSpeaking.value = false
  }

  fun release() {
    activeUtteranceId = null
    pendingSpeak = null
    pendingRefreshVoices = false
    isInitializing = false
    safetyTimeoutJob?.cancel()
    voicesRefreshJob?.cancel()
    runCatching {
      tts?.stop()
      tts?.shutdown()
    }
    tts = null
    isReady = false
    voicesLoaded = false
    _isSpeaking.value = false
  }
}
