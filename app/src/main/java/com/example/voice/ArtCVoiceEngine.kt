package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal object RecognitionAudioFocusPolicy {
  const val FOCUS_GAIN_TYPE = AudioManager.AUDIOFOCUS_NONE

  fun shouldRequestAudioFocus(
    mode: VoiceListeningMode,
    isListeningSessionActive: Boolean
  ): Boolean = false
}

enum class VoiceListeningMode {
  OFF,
  ONE_SHOT
}

@Immutable
data class VoiceUiState(
  val mode: VoiceListeningMode = VoiceListeningMode.OFF,
  val isSpeechAvailable: Boolean = true,
  val permissionDenied: Boolean = false,
  val liveTranscript: String = "",
  val statusBannerMessage: String? = null,
  val isBannerError: Boolean = false
)

data class DispatchedVoiceCommand(
  val command: VoiceCommand,
  val rawText: String,
  val fromTapMic: Boolean = true
)

class ArtCVoiceCoordinator(private val appContext: Context) {

  private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _voiceState = MutableStateFlow(
    VoiceUiState(isSpeechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
  )
  val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

  private val _commands = MutableSharedFlow<DispatchedVoiceCommand>(extraBufferCapacity = 8)
  val commands: SharedFlow<DispatchedVoiceCommand> = _commands.asSharedFlow()

  private val _duckPlayback = MutableStateFlow(false)
  val duckPlayback: StateFlow<Boolean> = _duckPlayback.asStateFlow()

  private var speechRecognizer: SpeechRecognizer? = null
  private var bannerClearJob: Job? = null
  private var handledCurrentSessionResult: Boolean = false

  fun hasRecordAudioPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
      appContext,
      Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun onPermissionResult(granted: Boolean) {
    mainScope.launch {
      _voiceState.update { it.copy(permissionDenied = !granted) }
      if (!granted) {
        showBanner("Microphone permission required for voice commands", isError = true, durationMs = 3200L)
      }
    }
  }

  fun startOneShotCommand() {
    mainScope.launch {
      if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
        _voiceState.update { it.copy(isSpeechAvailable = false) }
        showBanner("Speech recognition unavailable on this device", isError = true, durationMs = 3000L)
        return@launch
      }
      if (!hasRecordAudioPermission()) {
        _voiceState.update { it.copy(permissionDenied = true) }
        return@launch
      }

      stopRecognitionInternal()
      _voiceState.update {
        it.copy(
          mode = VoiceListeningMode.ONE_SHOT,
          isSpeechAvailable = true,
          permissionDenied = false,
          liveTranscript = "",
          statusBannerMessage = "Listening… say a song, artist, or command",
          isBannerError = false
        )
      }
      _duckPlayback.value = true
      startRecognizerSession()
    }
  }

  fun cancelOneShotOrActive() {
    mainScope.launch {
      stopRecognitionInternal()
      _duckPlayback.value = false
      _voiceState.update {
        it.copy(
          mode = VoiceListeningMode.OFF,
          liveTranscript = "",
          statusBannerMessage = null,
          isBannerError = false
        )
      }
    }
  }

  fun showCommandConfirmation(message: String, isSuccess: Boolean) {
    mainScope.launch {
      showBanner(message, isError = !isSuccess, durationMs = 2600L)
    }
  }

  fun clearBanner() {
    mainScope.launch {
      bannerClearJob?.cancel()
      _voiceState.update { it.copy(statusBannerMessage = null, isBannerError = false) }
    }
  }

  private fun showBanner(message: String, isError: Boolean, durationMs: Long) {
    bannerClearJob?.cancel()
    _voiceState.update {
      it.copy(statusBannerMessage = message, isBannerError = isError)
    }
    bannerClearJob = mainScope.launch {
      delay(durationMs)
      _voiceState.update { state ->
        if (state.mode == VoiceListeningMode.ONE_SHOT) {
          state
        } else {
          state.copy(statusBannerMessage = null, isBannerError = false)
        }
      }
    }
  }

  private fun ensureRecognizer(): SpeechRecognizer {
    val existing = speechRecognizer
    if (existing != null) return existing
    val created = SpeechRecognizer.createSpeechRecognizer(appContext)
    created.setRecognitionListener(listener)
    speechRecognizer = created
    return created
  }

  private fun destroyRecognizer() {
    runCatching { speechRecognizer?.destroy() }
    speechRecognizer = null
    markInternalSpeechCaptureFinished()
  }

  private fun stopRecognitionInternal() {
    runCatching { speechRecognizer?.cancel() }
    markInternalSpeechCaptureFinished()
    _duckPlayback.value = false
  }

  private fun startRecognizerSession() {
    if (!hasRecordAudioPermission() || !SpeechRecognizer.isRecognitionAvailable(appContext)) {
      _duckPlayback.value = false
      _voiceState.update { it.copy(mode = VoiceListeningMode.OFF) }
      return
    }
    handledCurrentSessionResult = false
    runCatching {
      val recognizer = ensureRecognizer()
      val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 350L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1040L)
      }
      markInternalSpeechCaptureStarting()
      recognizer.startListening(intent)
    }.onFailure {
      _duckPlayback.value = false
      destroyRecognizer()
      _voiceState.update { it.copy(mode = VoiceListeningMode.OFF, liveTranscript = "") }
      showCommandConfirmation("Voice recognition unavailable right now", isSuccess = false)
    }
  }

  private fun isFastTerminalCommand(cmd: VoiceCommand): Boolean = when (cmd) {
    VoiceCommand.Pause,
    VoiceCommand.Next,
    VoiceCommand.Previous,
    VoiceCommand.Mute,
    VoiceCommand.Unmute,
    VoiceCommand.ShuffleAll,
    VoiceCommand.ShuffleFavorites,
    VoiceCommand.PlayFavorites,
    VoiceCommand.FavoriteCurrent,
    VoiceCommand.AnnounceVolume -> true
    else -> false
  }

  private fun finishEarlySession() {
    handledCurrentSessionResult = true
    _duckPlayback.value = false
    stopRecognitionInternal()
    _voiceState.update {
      it.copy(
        mode = VoiceListeningMode.OFF,
        liveTranscript = ""
      )
    }
  }

  private val listener = object : RecognitionListener {
    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() = Unit

    override fun onPartialResults(partialResults: Bundle?) {
      if (handledCurrentSessionResult) return
      if (_voiceState.value.mode != VoiceListeningMode.ONE_SHOT) return
      val text = partialResults
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()
      if (text.isEmpty()) return

      _voiceState.update { it.copy(liveTranscript = text) }
      val commandRaw = resolveDirectOrPrefixedCommand(text)
      if (commandRaw.isNotBlank()) {
        val parsed = VoiceCommandParser.parseCommand(commandRaw)
        if (isFastTerminalCommand(parsed)) {
          finishEarlySession()
          _commands.tryEmit(
            DispatchedVoiceCommand(
              command = parsed,
              rawText = commandRaw,
              fromTapMic = true
            )
          )
        }
      }
    }

    override fun onResults(results: Bundle?) {
      markInternalSpeechCaptureFinished()
      _duckPlayback.value = false
      if (handledCurrentSessionResult) {
        handledCurrentSessionResult = false
        return
      }
      if (_voiceState.value.mode != VoiceListeningMode.ONE_SHOT) return

      val primary = results
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull { it.isNotBlank() }
        .orEmpty()
      val commandRaw = resolveDirectOrPrefixedCommand(primary)
      _voiceState.update {
        it.copy(
          mode = VoiceListeningMode.OFF,
          liveTranscript = ""
        )
      }
      if (commandRaw.isNotBlank()) {
        val parsed = VoiceCommandParser.parseCommand(commandRaw)
        _commands.tryEmit(
          DispatchedVoiceCommand(
            command = parsed,
            rawText = commandRaw,
            fromTapMic = true
          )
        )
      } else {
        showCommandConfirmation("Didn't hear a command", isSuccess = false)
      }
    }

    override fun onError(error: Int) {
      markInternalSpeechCaptureFinished()
      _duckPlayback.value = false
      if (handledCurrentSessionResult) {
        handledCurrentSessionResult = false
        return
      }
      if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
        _voiceState.update {
          it.copy(
            mode = VoiceListeningMode.OFF,
            permissionDenied = true,
            liveTranscript = ""
          )
        }
        showBanner("Microphone permission required for voice control", isError = true, durationMs = 3200L)
        return
      }
      if (_voiceState.value.mode == VoiceListeningMode.ONE_SHOT) {
        _voiceState.update {
          it.copy(
            mode = VoiceListeningMode.OFF,
            liveTranscript = ""
          )
        }
        val msg = if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
          "Didn't catch that — tap mic to try again"
        } else {
          "Voice recognition unavailable right now"
        }
        showCommandConfirmation(msg, isSuccess = false)
      }
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
  }

  private fun resolveDirectOrPrefixedCommand(transcript: String): String {
    return when (val ext = VoiceCommandParser.extractWakeWord(transcript)) {
      is WakeExtraction.WakeWithCommand -> ext.commandText
      is WakeExtraction.WakeOnly -> ""
      is WakeExtraction.NoWake -> ext.rawText
    }
  }

  fun release() {
    mainScope.launch {
      bannerClearJob?.cancel()
      destroyRecognizer()
      _duckPlayback.value = false
      _voiceState.update { it.copy(mode = VoiceListeningMode.OFF, liveTranscript = "") }
    }
  }

  companion object {
    private const val INTERNAL_FOCUS_GRACE_MS = 1_200L

    @Volatile
    private var INSTANCE: ArtCVoiceCoordinator? = null

    @Volatile
    private var internalSpeechCaptureActive: Boolean = false

    @Volatile
    private var internalSpeechGraceUntilElapsedMs: Long = 0L

    fun markInternalSpeechCaptureStarting() {
      internalSpeechCaptureActive = true
      internalSpeechGraceUntilElapsedMs = SystemClock.elapsedRealtime() + 8_000L
    }

    fun markInternalSpeechCaptureFinished() {
      internalSpeechCaptureActive = false
      internalSpeechGraceUntilElapsedMs = SystemClock.elapsedRealtime() + INTERNAL_FOCUS_GRACE_MS
    }

    fun isInternalRecognitionActive(): Boolean {
      return internalSpeechCaptureActive ||
        SystemClock.elapsedRealtime() < internalSpeechGraceUntilElapsedMs
    }

    fun getInstance(context: Context): ArtCVoiceCoordinator {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: ArtCVoiceCoordinator(context.applicationContext).also { INSTANCE = it }
      }
    }
  }
}
