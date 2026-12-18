package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.youtube.InnerTubeClient
import com.example.data.youtube.YouTubeStreamCache
import com.example.data.youtube.YouTubeStreamPrewarmer
import com.example.model.AttachedMidi
import com.example.model.PlaybackSource
import com.example.model.RepeatMode
import com.example.model.ReplayGainMode
import com.example.model.Track
import com.example.model.VoiceDuckingBehavior
import com.example.model.youTubeVideoId
import com.example.player.midi.MidiSynthEngine
import com.example.util.DiagnosticLogBuffer
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Immutable
data class PlaybackUiState(
  val currentTrackId: String? = null,
  val isPlaying: Boolean = false,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.OFF,
  val playbackSpeed: Float = 1.0f,
  val volume: Float = 1.0f,
  val queueTrackIds: List<String> = emptyList(),
  val upNextTrackIds: List<String> = emptyList(),
  val historyTrackIds: List<String> = emptyList(),
  val activeSource: PlaybackSource = PlaybackSource.AUDIO,
  val hasMidiAttachment: Boolean = false,
  val attachedMidiName: String = "",
  val isBitPerfectActive: Boolean = false,
  val isBuffering: Boolean = false,
  val hasAudioStarted: Boolean = false,
  val isAudioSounding: Boolean = false
)

internal fun isRemoteAudioUri(uriString: String?): Boolean {
  val raw = uriString?.trim().orEmpty()
  if (raw.isEmpty()) return false
  return raw.startsWith("yt://", ignoreCase = true) ||
    raw.startsWith("http://", ignoreCase = true) ||
    raw.startsWith("https://", ignoreCase = true)
}

internal fun computeIsBufferingState(
  playbackState: Int,
  isPlaying: Boolean,
  desiredPlaying: Boolean,
  isRemoteTrack: Boolean,
  hasAudioStarted: Boolean,
  inMidiMode: Boolean,
  isAudioSounding: Boolean = false
): Boolean {
  if (inMidiMode || isPlaying || isAudioSounding || !desiredPlaying) return false
  if (playbackState != Player.STATE_BUFFERING) return false
  return isRemoteTrack || !hasAudioStarted
}

internal fun shouldShowPlayButtonBufferSpinner(
  isBuffering: Boolean,
  isPlaying: Boolean,
  hasAudioStarted: Boolean,
  currentPositionMs: Long,
  isLocalOfflineTrack: Boolean,
  isAudioSounding: Boolean = false
): Boolean {
  if (!isBuffering || isPlaying || isAudioSounding) return false
  if (isLocalOfflineTrack && (hasAudioStarted || currentPositionMs > 0L)) return false
  return true
}

class PlayerController(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null

  private val _playbackState = MutableStateFlow(PlaybackUiState())
  val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

  private var currentQueue: List<Track> = emptyList()
  private var knownTracksById: Map<String, Track> = emptyMap()
  private var midiAttachmentsBySignature: Map<String, AttachedMidi> = emptyMap()
  private var midiCheckJob: Job? = null

  private var positionJob: Job? = null
  private var rampJob: Job? = null
  private var pauseFadeJob: Job? = null
  private var replayGainJob: Job? = null
  private var sourceSwitchJob: Job? = null
  private var duckAnimJob: Job? = null
  private var unduckJob: Job? = null
  private var crossfadeEnabled: Boolean = true
  private var crossfadeDurationSec: Float = 3f
  private var playPauseFadeMs: Int = 180
  private var replayGainMode: ReplayGainMode = ReplayGainMode.OFF
  private var loudnessNormalizationEnabled: Boolean = false
  private var playResetsShuffle: Boolean = false
  private var continueToNextAlbum: Boolean = false
  private var dontRepeatInSession: Boolean = false
  @Volatile private var replayGainMultiplier: Float = 1.0f
  @Volatile private var trackCrossfadeFactor: Float = 1.0f
  @Volatile private var activeAudioFadeFactor: Float = 1.0f
  @Volatile private var activeMidiFadeFactor: Float = 1.0f
  @Volatile private var targetSpeed: Float = 1.0f
  @Volatile private var userVolume: Float = 1.0f
  @Volatile private var sleepFadeMultiplier: Float = 1.0f
  @Volatile private var voiceDuckMultiplier: Float = 1.0f
  private val sessionPlayedIds = LinkedHashSet<String>()
  private val trackHistoryIds = ArrayDeque<String>(25)
  private var currentDuckBehavior: VoiceDuckingBehavior = VoiceDuckingBehavior.LOWER_VOLUME
  private var currentDuckLevel: Float = 0.20f
  private var isVoiceDuckRequested: Boolean = false
  private var desiredPlaying: Boolean = false
  private var pausedByVoiceDuck: Boolean = false
  private var pendingPlayTrackId: String? = null
  private var pendingAutoPlay: Boolean = false
  private var restoredTrackId: String? = null
  private var restoredPositionMs: Long = 0L
  private var restoredShuffle: Boolean? = null
  private var restoredRepeat: RepeatMode? = null
  private var queueSyncJob: Job? = null
  private var queuePrepareJob: Job? = null
  private var streamRecoveryJob: Job? = null
  private var activeRecoveryAttemptedTrackId: String? = null
  private var lastSyncedTimeline: Timeline? = null
  private var lastAllIdsTimeline: Timeline? = null
  private var lastSyncedShuffle: Boolean? = null
  private var lastSyncedCurrIdx: Int = C.INDEX_UNSET
  private var lastMetadataTracks: List<Track>? = null
  private val bitPerfectCoordinator = BitPerfectAudioCoordinator.getInstance(context)
  @Volatile private var isBitPerfectActive: Boolean = false
  private var bitPerfectObserveJob: Job? = null
  private var audioSoundingObserveJob: Job? = null
  var onPlaybackError: ((String) -> Unit)? = null
  var onYouTubeBotCheckRequired: ((Track?) -> Unit)? = null
  var onQueueEndedNeedsNextAlbum: ((Track?) -> Boolean)? = null

  private fun isAudioBitPerfectActive(): Boolean =
    isBitPerfectActive && _playbackState.value.activeSource == PlaybackSource.AUDIO

  private fun effectiveAudioSpeed(): Float =
    if (isAudioBitPerfectActive()) 1.0f else targetSpeed

  private val midiSynth: MidiSynthEngine = MidiSynthEngine(
    onPositionChanged = { posMs, durMs ->
      if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
        _playbackState.update {
          it.copy(
            currentPositionMs = posMs,
            durationMs = if (durMs > 0L) durMs else it.durationMs
          )
        }
      }
    },
    onIsPlayingChanged = { playing ->
      if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
        if (playing) {
          desiredPlaying = true
          pausedByVoiceDuck = false
        } else if (!pausedByVoiceDuck) {
          desiredPlaying = false
        }
        _playbackState.update {
          it.copy(
            isPlaying = playing,
            hasAudioStarted = it.hasAudioStarted || playing
          )
        }
      }
    },
    onCompleted = {
      if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
        handleMidiTrackCompleted()
      }
    }
  )

  private fun findTrackById(trackId: String?): Track? {
    if (trackId.isNullOrBlank()) return null
    return currentQueue.find { it.id == trackId } ?: knownTracksById[trackId]
  }

  private fun findValidMidiForTrack(trackId: String?): AttachedMidi? {
    val track = findTrackById(trackId) ?: return null
    return midiAttachmentsBySignature[track.signature]
  }

  private fun refreshCurrentTrackMidiMeta(trackId: String? = _playbackState.value.currentTrackId) {
    val attached = findValidMidiForTrack(trackId)
    _playbackState.update {
      it.copy(
        hasMidiAttachment = attached != null,
        attachedMidiName = attached?.displayName.orEmpty()
      )
    }
  }

  fun updateMidiAttachments(attachments: Map<String, AttachedMidi>, allTracks: List<Track> = emptyList()) {
    if (allTracks.isNotEmpty()) {
      knownTracksById = allTracks.associateBy { it.id }
    }
    midiCheckJob?.cancel()
    midiCheckJob = scope.launch {
      val verified = withContext(Dispatchers.IO) {
        attachments.filterValues { it.filePath.isNotBlank() && File(it.filePath).exists() }
      }
      midiAttachmentsBySignature = verified
      val currId = _playbackState.value.currentTrackId
      val attached = findValidMidiForTrack(currId)
      val wasMidi = _playbackState.value.activeSource == PlaybackSource.MIDI

      _playbackState.update {
        it.copy(
          hasMidiAttachment = attached != null,
          attachedMidiName = attached?.displayName.orEmpty()
        )
      }

      if (wasMidi && attached == null) {
        switchPlaybackSource(PlaybackSource.AUDIO)
      } else if (wasMidi && attached != null && attached.filePath != midiSynth.loadedPath()) {
        val wasPlaying = midiSynth.isPlaying()
        val pos = midiSynth.currentPositionMs()
        val dur = withContext(Dispatchers.IO) { midiSynth.loadMidi(attached.filePath) }
        midiSynth.setVolume(effectiveVolume())
        midiSynth.setSpeed(targetSpeed)
        if (dur > 0L) {
          midiSynth.seekTo(pos.coerceIn(0L, dur))
        }
        if (wasPlaying) midiSynth.play()
      }
    }
  }

  fun loadSoundFont(filePath: String, onLoaded: ((String?) -> Unit)? = null) {
    midiSynth.loadSoundFontAsync(filePath, onLoaded)
  }

  private fun cancelSourceCrossfade() {
    val wasActive = sourceSwitchJob?.isActive == true
    sourceSwitchJob?.cancel()
    sourceSwitchJob = null
    activeAudioFadeFactor = 1.0f
    activeMidiFadeFactor = 1.0f
    if (wasActive) {
      if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
        mediaController?.pause()
      } else {
        midiSynth.pause(resetSpectrum = false)
      }
      syncVolumesToEngines()
    }
  }

  fun switchPlaybackSource(target: PlaybackSource): Boolean {
    val state = _playbackState.value
    if (target == state.activeSource) return true

    val switchingMidFade = sourceSwitchJob?.isActive == true
    val prevAudioRatio = if (switchingMidFade) activeAudioFadeFactor.coerceIn(0f, 1f) else 1f
    val prevMidiRatio = if (switchingMidFade) activeMidiFadeFactor.coerceIn(0f, 1f) else 1f
    sourceSwitchJob?.cancel()
    sourceSwitchJob = null

    if (target == PlaybackSource.MIDI) {
      val attached = findValidMidiForTrack(state.currentTrackId) ?: return false
      val controller = mediaController
      val exactPosMs = if (controller != null) {
        controller.currentPosition.coerceAtLeast(0L)
      } else {
        state.currentPositionMs.coerceAtLeast(0L)
      }
      val wasPlaying = (controller?.isPlaying == true) || state.isPlaying

      rampJob?.cancel()

      val midiDur = midiSynth.loadMidi(attached.filePath)
      if (midiDur <= 0L && midiSynth.loadedPath() == null) {
        if (switchingMidFade) {
          activeAudioFadeFactor = 1f
          activeMidiFadeFactor = 1f
          syncVolumesToEngines()
        }
        return false
      }
      midiSynth.setSpeed(targetSpeed)
      val clampedPos = if (midiDur > 0L) exactPosMs.coerceIn(0L, midiDur) else exactPosMs
      if (!midiSynth.isPlaying() || abs(midiSynth.currentPositionMs() - clampedPos) > 140L) {
        midiSynth.seekTo(clampedPos)
      }

      bitPerfectCoordinator.setMidiPlaybackActive(true)
      _playbackState.update {
        it.copy(
          activeSource = PlaybackSource.MIDI,
          hasMidiAttachment = true,
          attachedMidiName = attached.displayName,
          currentPositionMs = clampedPos,
          durationMs = if (midiDur > 0L) midiDur else it.durationMs,
          isPlaying = wasPlaying,
          playbackSpeed = targetSpeed,
          volume = userVolume,
          isBitPerfectActive = false,
          isBuffering = false
        )
      }
      stopPositionPolling()
      if (wasPlaying) {
        desiredPlaying = true
        pausedByVoiceDuck = false
        val startMidiRatio = if (switchingMidFade && midiSynth.isPlaying()) prevMidiRatio else 0f
        val startAudioRatio = if (controller?.isPlaying == true) prevAudioRatio else 0f
        activeMidiFadeFactor = startMidiRatio
        activeAudioFadeFactor = startAudioRatio
        midiSynth.setVolume(effectiveVolume() * startMidiRatio)
        if (!midiSynth.isPlaying()) {
          midiSynth.play()
        }
        if (controller != null && controller.isPlaying) {
          sourceSwitchJob = scope.launch {
            val steps = 13
            val stepDelayMs = 20L
            // Brief warm-up if starting MIDI AudioTrack from cold so fade-in starts smoothly
            if (startMidiRatio == 0f) delay(16L)
            for (i in 1..steps) {
              if (!isActive) break
              val t = i.toFloat() / steps.toFloat()
              val inCurve = sin(t * (PI / 2.0)).toFloat()
              val outCurve = cos(t * (PI / 2.0)).toFloat()
              activeMidiFadeFactor = startMidiRatio + (1f - startMidiRatio) * inCurve
              activeAudioFadeFactor = startAudioRatio * outCurve
              val vol = effectiveVolume()
              midiSynth.setVolume(vol * activeMidiFadeFactor)
              controller.volume = vol * activeAudioFadeFactor
              if (i < steps) delay(stepDelayMs)
            }
            activeMidiFadeFactor = 1f
            activeAudioFadeFactor = 1f
            controller.pause()
            controller.volume = effectiveVolume()
            midiSynth.setVolume(effectiveVolume())
            sourceSwitchJob = null
          }
        } else {
          activeMidiFadeFactor = 1f
          activeAudioFadeFactor = 1f
          controller?.pause()
          syncVolumesToEngines()
        }
      } else {
        desiredPlaying = false
        activeMidiFadeFactor = 1f
        activeAudioFadeFactor = 1f
        controller?.pause()
        syncVolumesToEngines()
      }
      return true
    } else {
      val exactPosMs = midiSynth.currentPositionMs().coerceAtLeast(0L)
      val wasPlaying = midiSynth.isPlaying() || state.isPlaying
      val controller = mediaController
      val trackDur = findTrackById(state.currentTrackId)?.durationMs ?: 0L
      val audioDur = controller?.duration?.takeIf { it > 0L } ?: trackDur.takeIf { it > 0L } ?: state.durationMs
      val clampedPos = if (audioDur > 0L) exactPosMs.coerceIn(0L, audioDur) else exactPosMs

      rampJob?.cancel()
      if (controller != null && (!controller.isPlaying || abs(controller.currentPosition - clampedPos) > 140L)) {
        controller.seekTo(clampedPos)
      }

      bitPerfectCoordinator.setMidiPlaybackActive(false)
      val audioTrackIsRemote = isRemoteAudioUri(findTrackById(state.currentTrackId)?.uriString)
      val soundingNow = SpectrumAudioSink.isAudioSounding.value
      val audioBuffering = controller != null && computeIsBufferingState(
        playbackState = controller.playbackState,
        isPlaying = controller.isPlaying || wasPlaying,
        desiredPlaying = wasPlaying,
        isRemoteTrack = audioTrackIsRemote,
        hasAudioStarted = state.hasAudioStarted || clampedPos > 0L || wasPlaying || soundingNow,
        inMidiMode = false,
        isAudioSounding = soundingNow
      )
      _playbackState.update {
        it.copy(
          activeSource = PlaybackSource.AUDIO,
          currentPositionMs = clampedPos,
          durationMs = audioDur,
          isPlaying = wasPlaying,
          playbackSpeed = effectiveAudioSpeed(),
          volume = effectiveVolume(),
          isBitPerfectActive = isBitPerfectActive,
          isBuffering = audioBuffering,
          isAudioSounding = soundingNow
        )
      }

      if (wasPlaying && controller != null) {
        desiredPlaying = true
        pausedByVoiceDuck = false
        val startAudioRatio = if (switchingMidFade && controller.isPlaying) prevAudioRatio else 0f
        val startMidiRatio = if (midiSynth.isPlaying()) prevMidiRatio else 0f
        activeAudioFadeFactor = startAudioRatio
        activeMidiFadeFactor = startMidiRatio
        controller.volume = effectiveVolume() * startAudioRatio
        if (!controller.isPlaying) {
          controller.play()
        }
        startPositionPolling()

        if (midiSynth.isPlaying()) {
          sourceSwitchJob = scope.launch {
            val steps = 13
            val stepDelayMs = 20L
            for (i in 1..steps) {
              if (!isActive) break
              val t = i.toFloat() / steps.toFloat()
              val inCurve = sin(t * (PI / 2.0)).toFloat()
              val outCurve = cos(t * (PI / 2.0)).toFloat()
              activeAudioFadeFactor = startAudioRatio + (1f - startAudioRatio) * inCurve
              activeMidiFadeFactor = startMidiRatio * outCurve
              val vol = effectiveVolume()
              controller.volume = vol * activeAudioFadeFactor
              midiSynth.setVolume(vol * activeMidiFadeFactor)
              if (i < steps) delay(stepDelayMs)
            }
            activeAudioFadeFactor = 1f
            activeMidiFadeFactor = 1f
            midiSynth.pause(resetSpectrum = false)
            midiSynth.setVolume(effectiveVolume())
            controller.volume = effectiveVolume()
            sourceSwitchJob = null
          }
        } else {
          activeAudioFadeFactor = 1f
          activeMidiFadeFactor = 1f
          rampPlay(controller)
        }
      } else {
        desiredPlaying = false
        activeAudioFadeFactor = 1f
        activeMidiFadeFactor = 1f
        midiSynth.pause(resetSpectrum = !wasPlaying)
        controller?.pause()
        syncVolumesToEngines()
      }
      return true
    }
  }

  private fun handleMidiTrackCompleted() {
    val state = _playbackState.value
    when (state.repeatMode) {
      RepeatMode.ONE -> {
        midiSynth.seekTo(0L)
        midiSynth.play()
      }
      RepeatMode.ALL -> {
        next()
      }
      RepeatMode.OFF -> {
        val controller = mediaController
        if (controller != null && controller.hasNextMediaItem()) {
          next()
        } else if (continueToNextAlbum && onQueueEndedNeedsNextAlbum?.invoke(findTrackById(state.currentTrackId)) == true) {
          return
        } else {
          desiredPlaying = false
          _playbackState.update { it.copy(isPlaying = false) }
        }
      }
    }
  }

  private fun transitionMidiOrRevertToAudio(newTrackId: String?, autoPlay: Boolean) {
    cancelSourceCrossfade()
    val attached = findValidMidiForTrack(newTrackId)
    val controller = mediaController
    if (attached != null) {
      bitPerfectCoordinator.setMidiPlaybackActive(true)
      controller?.pause()
      val dur = midiSynth.loadMidi(attached.filePath)
      midiSynth.setVolume(effectiveVolume())
      midiSynth.setSpeed(targetSpeed)
      midiSynth.seekTo(0L)
      _playbackState.update {
        it.copy(
          activeSource = PlaybackSource.MIDI,
          hasMidiAttachment = true,
          attachedMidiName = attached.displayName,
          currentPositionMs = 0L,
          durationMs = if (dur > 0L) dur else it.durationMs,
          isPlaying = autoPlay,
          playbackSpeed = targetSpeed,
          volume = userVolume,
          isBitPerfectActive = false,
          isBuffering = false,
          hasAudioStarted = autoPlay
        )
      }
      if (autoPlay) {
        desiredPlaying = true
        pausedByVoiceDuck = false
        midiSynth.play()
      } else {
        desiredPlaying = false
        midiSynth.pause()
      }
    } else {
      bitPerfectCoordinator.setMidiPlaybackActive(false)
      midiSynth.clearMidi()
      val isRemoteTrack = isRemoteAudioUri(findTrackById(newTrackId)?.uriString)
      val soundingNow = SpectrumAudioSink.isAudioSounding.value
      val audioBuffering = controller != null && computeIsBufferingState(
        playbackState = controller.playbackState,
        isPlaying = controller.isPlaying,
        desiredPlaying = autoPlay,
        isRemoteTrack = isRemoteTrack,
        hasAudioStarted = soundingNow,
        inMidiMode = false,
        isAudioSounding = soundingNow
      )
      _playbackState.update {
        it.copy(
          activeSource = PlaybackSource.AUDIO,
          hasMidiAttachment = false,
          attachedMidiName = "",
          playbackSpeed = effectiveAudioSpeed(),
          volume = effectiveVolume(),
          isBitPerfectActive = isBitPerfectActive,
          isBuffering = audioBuffering,
          isAudioSounding = soundingNow
        )
      }
      if (autoPlay && controller != null) {
        desiredPlaying = true
        pausedByVoiceDuck = false
        rampPlay(controller)
        startPositionPolling()
      } else {
        desiredPlaying = false
        controller?.pause()
      }
    }
  }

  fun restoreSessionState(
    volume: Float,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    lastTrackId: String?,
    lastPositionMs: Long
  ) {
    val clampedVol = volume.coerceIn(0f, 1f)
    userVolume = clampedVol
    restoredTrackId = lastTrackId?.takeIf { it.isNotBlank() }
    restoredPositionMs = lastPositionMs.coerceAtLeast(0L)
    restoredShuffle = shuffleEnabled
    restoredRepeat = repeatMode

    midiSynth.setVolume(effectiveVolume())
    val controller = mediaController
    if (controller == null || (controller.mediaItemCount == 0 && !controller.isPlaying)) {
      _playbackState.update {
        it.copy(
          volume = clampedVol,
          shuffleEnabled = shuffleEnabled,
          repeatMode = repeatMode
        )
      }
      controller?.let {
        it.volume = effectiveVolume()
        it.shuffleModeEnabled = shuffleEnabled
        it.repeatMode = repeatMode.toPlayerRepeatMode()
      }
    } else {
      controller.volume = effectiveVolume()
      _playbackState.update { it.copy(volume = clampedVol) }
    }
  }

  private fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
  }

  fun isConnected(): Boolean = mediaController != null

  fun connect() {
    if (bitPerfectObserveJob == null) {
      bitPerfectCoordinator.initialize()
      bitPerfectObserveJob = scope.launch {
        bitPerfectCoordinator.status
          .map { it.isBitPerfectActive }
          .distinctUntilChanged()
          .collect { active ->
            val wasActive = isBitPerfectActive
            isBitPerfectActive = active
            if (active && _playbackState.value.activeSource == PlaybackSource.AUDIO) {
              rampJob?.cancel()
              duckAnimJob?.cancel()
              voiceDuckMultiplier = 1.0f
              mediaController?.setPlaybackParameters(PlaybackParameters(1.0f))
              mediaController?.volume = 1.0f
              _playbackState.update {
                it.copy(
                  isBitPerfectActive = true,
                  playbackSpeed = 1.0f,
                  volume = 1.0f
                )
              }
            } else if (!active && wasActive) {
              if (_playbackState.value.activeSource == PlaybackSource.AUDIO) {
                mediaController?.setPlaybackParameters(PlaybackParameters(targetSpeed))
              }
              syncVolumesToEngines()
              _playbackState.update {
                it.copy(
                  isBitPerfectActive = false,
                  playbackSpeed = targetSpeed,
                  volume = effectiveVolume()
                )
              }
            }
          }
      }
    }
    if (audioSoundingObserveJob == null) {
      audioSoundingObserveJob = scope.launch {
        SpectrumAudioSink.isAudioSounding.collect { sounding ->
          if (sounding && desiredPlaying && _playbackState.value.activeSource == PlaybackSource.AUDIO) {
            _playbackState.update { prev ->
              if (prev.isAudioSounding && prev.isPlaying && !prev.isBuffering && prev.hasAudioStarted) {
                prev
              } else {
                prev.copy(
                  isPlaying = true,
                  isBuffering = false,
                  hasAudioStarted = true,
                  isAudioSounding = true
                )
              }
            }
            if (positionJob == null) {
              startPositionPolling()
            }
          } else if (!sounding && _playbackState.value.isAudioSounding) {
            _playbackState.update { it.copy(isAudioSounding = false) }
          }
        }
      }
    }
    if (controllerFuture != null) return
    val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener({
      runCatching {
        val controller = future.get()
        mediaController = controller
        if (controller.mediaItemCount == 0) {
          restoredShuffle?.let { controller.shuffleModeEnabled = it }
          restoredRepeat?.let { controller.repeatMode = it.toPlayerRepeatMode() }
        }
        attachListener(controller)
        controller.setPlaybackParameters(PlaybackParameters(effectiveAudioSpeed()))
        controller.volume = effectiveVolume()
        pendingPlayTrackId?.let { id ->
          val auto = pendingAutoPlay
          pendingPlayTrackId = null
          pendingAutoPlay = false
          playTrackById(id, currentQueue, auto)
        }
      }
    }, ContextCompat.getMainExecutor(context))
  }

  private fun attachListener(controller: MediaController) {
    controller.addListener(object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (_playbackState.value.activeSource == PlaybackSource.MIDI) return
        if (sourceSwitchJob?.isActive == true && !isPlaying) return
        if (isPlaying) {
          desiredPlaying = true
          pausedByVoiceDuck = false
        } else if (!pausedByVoiceDuck) {
          desiredPlaying = false
        }
        val trackIsRemote = isRemoteAudioUri(findTrackById(_playbackState.value.currentTrackId)?.uriString)
        val soundingNow = SpectrumAudioSink.isAudioSounding.value && desiredPlaying
        _playbackState.update {
          val started = it.hasAudioStarted || isPlaying || soundingNow
          val effectivePlaying = isPlaying || soundingNow
          it.copy(
            isPlaying = effectivePlaying,
            isBuffering = computeIsBufferingState(
              playbackState = controller.playbackState,
              isPlaying = effectivePlaying,
              desiredPlaying = desiredPlaying,
              isRemoteTrack = trackIsRemote,
              hasAudioStarted = started,
              inMidiMode = false,
              isAudioSounding = soundingNow
            ),
            hasAudioStarted = started,
            isAudioSounding = soundingNow
          )
        }
        if (isPlaying || soundingNow) {
          startPositionPolling()
          triggerBackgroundNextPrefetch()
        } else {
          stopPositionPolling()
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val id = mediaItem?.mediaId
        val prevId = _playbackState.value.currentTrackId
        if (id != null && id != activeRecoveryAttemptedTrackId) {
          activeRecoveryAttemptedTrackId = null
        }
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
          dontRepeatInSession &&
          id != null &&
          id != prevId &&
          id in sessionPlayedIds
        ) {
          val unplayedId = _playbackState.value.upNextTrackIds.firstOrNull { it != id && it !in sessionPlayedIds }
          if (unplayedId != null) {
            recordTrackTransitionHistory(prevId, null)
            skipToQueueTrack(unplayedId)
            return
          }
        }
        recordTrackTransitionHistory(prevId, id)
        recomputeReplayGain(id ?: prevId)
        if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
          _playbackState.update {
            it.copy(
              currentTrackId = id ?: it.currentTrackId,
              currentPositionMs = 0L,
              isBuffering = false,
              hasAudioStarted = false,
              isAudioSounding = false
            )
          }
          syncQueueFromController(controller)
          if (id != null && id != prevId) {
            transitionMidiOrRevertToAudio(id, autoPlay = desiredPlaying || midiSynth.isPlaying())
          } else {
            refreshCurrentTrackMidiMeta(id)
          }
          return
        }
        val transitionedTrack = findTrackById(id)
        if (!controller.isPlaying && reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
          SpectrumAudioSink.clearSoundingSignal()
        }
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
          crossfadeEnabled &&
          crossfadeDurationSec >= 0.5f &&
          !isAudioBitPerfectActive()
        ) {
          animateCrossfadeEntry()
        } else {
          trackCrossfadeFactor = 1.0f
        }
        val soundingNow = SpectrumAudioSink.isAudioSounding.value && desiredPlaying
        val startedNow = controller.isPlaying || soundingNow || controller.currentPosition > 0L
        val pos = if (startedNow) controller.currentPosition.coerceAtLeast(0L) else 0L
        val dur = controller.duration.takeIf { it > 0 } ?: 0L
        val effectivePlaying = controller.isPlaying || soundingNow
        val bufferingNow = computeIsBufferingState(
          playbackState = controller.playbackState,
          isPlaying = effectivePlaying,
          desiredPlaying = desiredPlaying,
          isRemoteTrack = isRemoteAudioUri(transitionedTrack?.uriString),
          hasAudioStarted = startedNow,
          inMidiMode = false,
          isAudioSounding = soundingNow
        )
        _playbackState.update {
          it.copy(
            currentTrackId = id ?: it.currentTrackId,
            currentPositionMs = pos,
            durationMs = dur,
            isPlaying = effectivePlaying,
            isBuffering = bufferingNow,
            hasAudioStarted = startedNow,
            isAudioSounding = soundingNow
          )
        }
        refreshCurrentTrackMidiMeta(id ?: _playbackState.value.currentTrackId)
        syncQueueFromController(controller)
        transitionedTrack?.let { transitioned ->
          DiagnosticLogBuffer.log("Player", "Track transition: ${transitioned.title} — ${transitioned.artist} (reason=$reason)")
        }
      }

      override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        syncQueueFromController(controller)
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (_playbackState.value.activeSource == PlaybackSource.MIDI) return
        if (playbackState == Player.STATE_ENDED &&
          _playbackState.value.repeatMode == RepeatMode.OFF &&
          continueToNextAlbum
        ) {
          val endedTrack = findTrackById(_playbackState.value.currentTrackId)
          if (onQueueEndedNeedsNextAlbum?.invoke(endedTrack) == true) {
            return
          }
        }
        val dur = controller.duration.takeIf { it > 0 } ?: _playbackState.value.durationMs
        val rawPos = controller.currentPosition.coerceAtLeast(0L)
        val soundingNow = SpectrumAudioSink.isAudioSounding.value && desiredPlaying
        val playingNow = controller.isPlaying || soundingNow
        val audioReadyPlaying = playingNow || (playbackState == Player.STATE_READY && rawPos > 0L)
        val trackIsRemote = isRemoteAudioUri(findTrackById(_playbackState.value.currentTrackId)?.uriString)
        _playbackState.update { prev ->
          val started = prev.hasAudioStarted || audioReadyPlaying
          val emittedPos = if (!started && desiredPlaying) 0L else rawPos
          prev.copy(
            durationMs = dur,
            currentPositionMs = emittedPos,
            isPlaying = playingNow,
            isBuffering = computeIsBufferingState(
              playbackState = playbackState,
              isPlaying = playingNow,
              desiredPlaying = desiredPlaying,
              isRemoteTrack = trackIsRemote,
              hasAudioStarted = started,
              inMidiMode = false,
              isAudioSounding = soundingNow
            ),
            hasAudioStarted = started,
            isAudioSounding = soundingNow
          )
        }
        if (playbackState == Player.STATE_READY && playingNow) {
          triggerBackgroundNextPrefetch()
        }
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        syncQueueFromController(controller)
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        val mapped = when (repeatMode) {
          Player.REPEAT_MODE_ALL -> RepeatMode.ALL
          Player.REPEAT_MODE_ONE -> RepeatMode.ONE
          else -> RepeatMode.OFF
        }
        _playbackState.update { it.copy(repeatMode = mapped) }
      }

      override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        val currentId = _playbackState.value.currentTrackId
        val track = findTrackById(currentId)
        val uriString = track?.uriString.orEmpty()
        if (uriString.startsWith("yt://") && track != null) {
          val videoId = uriString.removePrefix("yt://").substringBefore("?").substringBefore("/").trim()
          val detail = extractPlaybackErrorDetail(error)
          val isBotCheck = detail.contains("LOGIN_REQUIRED", ignoreCase = true) ||
            detail.contains("Session expired", ignoreCase = true)
          val isMidStreamFormatSwitch = detail.contains("Stream format changed mid-stream", ignoreCase = true)
          val canAttemptAutoRecovery = !isBotCheck &&
            videoId.isNotBlank() &&
            activeRecoveryAttemptedTrackId != track.id &&
            isRecoverableStreamError(detail, error)

          if (canAttemptAutoRecovery) {
            activeRecoveryAttemptedTrackId = track.id
            val resumePosMs = max(controller.currentPosition, _playbackState.value.currentPositionMs).coerceAtLeast(0L)
            val shouldResumePlay = desiredPlaying || controller.playWhenReady
            val targetIdx = controller.currentMediaItemIndex
            YouTubeStreamCache.registerTrackHint(videoId, track.title, track.artist)
            YouTubeStreamCache.evict(context, videoId)
            if (!isMidStreamFormatSwitch) {
              InnerTubeClient.reportStreamFailure(videoId, null, 403)
            }
            _playbackState.update { it.copy(isBuffering = true) }
            streamRecoveryJob?.cancel()
            streamRecoveryJob = scope.launch {
              val resolved = withContext(Dispatchers.IO) {
                InnerTubeClient.resolveAudioStreamBlocking(
                  videoId = videoId,
                  quality = YouTubeStreamCache.getActiveQuality(),
                  excludedUrls = if (isMidStreamFormatSwitch) emptySet() else setOf("__recover_tier2__"),
                  verifyPlayback = true,
                  fallbackTitle = track.title,
                  fallbackArtist = track.artist
                )
              }
              val liveController = mediaController
              if (resolved != null && liveController != null && _playbackState.value.currentTrackId == track.id) {
                val safeIdx = if (targetIdx in 0 until liveController.mediaItemCount) {
                  targetIdx
                } else {
                  (0 until liveController.mediaItemCount).firstOrNull { i ->
                    liveController.getMediaItemAt(i).mediaId == track.id
                  } ?: C.INDEX_UNSET
                }
                if (safeIdx != C.INDEX_UNSET) {
                  liveController.seekTo(safeIdx, resumePosMs)
                } else {
                  liveController.seekTo(resumePosMs)
                }
                liveController.prepare()
                if (shouldResumePlay) {
                  liveController.play()
                }
                return@launch
              }

              val finalDetail = InnerTubeClient.getLastFailureReason(videoId)
                ?.takeIf { it.isNotBlank() }
                ?: detail
              emitYouTubePlaybackFailure(track, finalDetail)
            }
            return
          }

          if (videoId.isNotBlank()) {
            InnerTubeClient.invalidateStream(videoId)
            YouTubeStreamCache.evict(context, videoId)
          }
          emitYouTubePlaybackFailure(track, detail)
          return
        }

        val errDetail = extractPlaybackErrorDetail(error).ifBlank { error.errorCodeName }
        DiagnosticLogBuffer.log("PlayerError", "Track=${track?.title ?: "unknown"} ($errDetail)")
        _playbackState.update { it.copy(isBuffering = false) }
        onPlaybackError?.invoke("Playback error for \"${track?.title ?: "track"}\"")
      }

      private fun isRecoverableStreamError(
        detail: String,
        error: androidx.media3.common.PlaybackException
      ): Boolean {
        if (detail.contains("Network offline or timed out", ignoreCase = true)) return false
        if (detail.contains("HTTP 403", ignoreCase = true) ||
          detail.contains("HTTP 404", ignoreCase = true) ||
          detail.contains("HTTP 410", ignoreCase = true) ||
          detail.contains("HTTP 416", ignoreCase = true) ||
          detail.contains("HTTP 429", ignoreCase = true) ||
          detail.contains("Stream format changed mid-stream", ignoreCase = true) ||
          detail.contains("Stream blocked", ignoreCase = true)
        ) {
          return true
        }
        return error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
          error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
          error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
      }

      private fun emitYouTubePlaybackFailure(track: Track?, detail: String) {
        val isBotCheck = detail.contains("LOGIN_REQUIRED", ignoreCase = true) ||
          detail.contains("Session expired", ignoreCase = true)
        if (isBotCheck) {
          onYouTubeBotCheckRequired?.invoke(track)
        }
        val msg = when {
          detail.contains("LOGIN_REQUIRED", ignoreCase = true) ->
            "YouTube bot check on this network — sign in to stream."
          detail.contains("Session expired", ignoreCase = true) ->
            "YouTube session expired — please sign in again."
          detail.isNotBlank() ->
            "Unable to stream \"${track?.title ?: "track"}\" ($detail)."
          else ->
            "Unable to stream \"${track?.title ?: "track"}\". Check connection or retry."
        }
        DiagnosticLogBuffer.log("YouTubeError", "${track?.title ?: "track"}: $detail")
        _playbackState.update { it.copy(isBuffering = false) }
        onPlaybackError?.invoke(msg)
      }

      private fun extractPlaybackErrorDetail(error: Throwable): String {
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 8) {
          when (cursor) {
            is HttpDataSource.InvalidResponseCodeException -> {
              return "HTTP ${cursor.responseCode}"
            }
            is java.net.UnknownHostException,
            is java.net.SocketTimeoutException -> {
              return "Network offline or timed out"
            }
            is java.io.IOException -> {
              val msg = cursor.message?.trim().orEmpty()
              if (msg.isNotBlank() && !msg.startsWith("Source error", ignoreCase = true)) {
                return msg.take(72)
              }
            }
          }
          cursor = cursor.cause
          depth++
        }
        return ""
      }
    })

    val currId = controller.currentMediaItem?.mediaId
    val inMidiMode = _playbackState.value.activeSource == PlaybackSource.MIDI
    val initialTrackIsRemote = isRemoteAudioUri(findTrackById(currId ?: _playbackState.value.currentTrackId)?.uriString)
    val soundingNow = !inMidiMode && SpectrumAudioSink.isAudioSounding.value && desiredPlaying
    val initialPlaying = if (inMidiMode) midiSynth.isPlaying() else (controller.isPlaying || soundingNow)
    _playbackState.update {
      it.copy(
        currentTrackId = currId ?: it.currentTrackId,
        isPlaying = initialPlaying,
        currentPositionMs = if (inMidiMode) midiSynth.currentPositionMs() else controller.currentPosition.coerceAtLeast(0L),
        durationMs = if (inMidiMode) midiSynth.durationMs() else (controller.duration.takeIf { d -> d > 0 } ?: it.durationMs),
        isBuffering = computeIsBufferingState(
          playbackState = controller.playbackState,
          isPlaying = initialPlaying,
          desiredPlaying = desiredPlaying,
          isRemoteTrack = initialTrackIsRemote,
          hasAudioStarted = it.hasAudioStarted || initialPlaying || soundingNow,
          inMidiMode = inMidiMode,
          isAudioSounding = soundingNow
        ),
        hasAudioStarted = it.hasAudioStarted || initialPlaying || soundingNow,
        isAudioSounding = soundingNow,
        shuffleEnabled = controller.shuffleModeEnabled,
        repeatMode = when (controller.repeatMode) {
          Player.REPEAT_MODE_ALL -> RepeatMode.ALL
          Player.REPEAT_MODE_ONE -> RepeatMode.ONE
          else -> RepeatMode.OFF
        }
      )
    }
    refreshCurrentTrackMidiMeta(currId ?: _playbackState.value.currentTrackId)
    syncQueueFromController(controller)
    if (!inMidiMode && (controller.isPlaying || soundingNow)) startPositionPolling()
  }

  private fun syncQueueFromController(controller: MediaController) {
    val timeline = controller.currentTimeline
    if (timeline.isEmpty) {
      queueSyncJob?.cancel()
      lastSyncedTimeline = timeline
      lastAllIdsTimeline = timeline
      lastSyncedShuffle = null
      lastSyncedCurrIdx = C.INDEX_UNSET
      _playbackState.update { it.copy(queueTrackIds = emptyList(), upNextTrackIds = emptyList()) }
      return
    }
    val shuffleOn = controller.shuffleModeEnabled
    val currIdx = controller.currentMediaItemIndex
    if (timeline == lastSyncedTimeline && shuffleOn == lastSyncedShuffle && currIdx == lastSyncedCurrIdx) {
      return
    }
    lastSyncedTimeline = timeline
    lastSyncedShuffle = shuffleOn
    lastSyncedCurrIdx = currIdx

    val reuseAllIds = timeline == lastAllIdsTimeline && _playbackState.value.queueTrackIds.isNotEmpty()
    val cachedAllIds = if (reuseAllIds) _playbackState.value.queueTrackIds else null

    queueSyncJob?.cancel()
    queueSyncJob = scope.launch {
      val (allIds, upNext) = withContext(Dispatchers.Default) {
        val window = Timeline.Window()
        val count = timeline.windowCount
        val resolvedAllIds = if (cachedAllIds != null) {
          cachedAllIds
        } else {
          ArrayList<String>(count).apply {
            for (i in 0 until count) {
              val id = timeline.getWindow(i, window).mediaItem.mediaId
              if (id.isNotBlank()) add(id)
            }
          }
        }

        val resolvedUpNext = ArrayList<String>(count)
        val visited = HashSet<Int>(count)
        var cursor = if (currIdx in 0 until count) {
          visited.add(currIdx)
          timeline.getNextWindowIndex(currIdx, Player.REPEAT_MODE_OFF, shuffleOn)
        } else {
          timeline.getFirstWindowIndex(shuffleOn)
        }
        while (cursor != C.INDEX_UNSET && cursor in 0 until count && visited.add(cursor)) {
          val id = timeline.getWindow(cursor, window).mediaItem.mediaId
          if (id.isNotBlank()) resolvedUpNext.add(id)
          cursor = timeline.getNextWindowIndex(cursor, Player.REPEAT_MODE_OFF, shuffleOn)
        }
        resolvedAllIds to resolvedUpNext
      }
      lastAllIdsTimeline = timeline
      _playbackState.update {
        it.copy(
          queueTrackIds = allIds,
          upNextTrackIds = upNext
        )
      }
      if (_playbackState.value.hasAudioStarted || controller.isPlaying) {
        triggerBackgroundNextPrefetch()
      }
    }
  }

  private fun triggerBackgroundNextPrefetch() {
    val state = _playbackState.value
    val activeVideoId = findTrackById(state.currentTrackId)?.youTubeVideoId
    val nextVideoIds = state.upNextTrackIds.asSequence()
      .mapNotNull { id -> findTrackById(id)?.youTubeVideoId }
      .take(3)
      .toList()
    if (activeVideoId != null || nextVideoIds.isNotEmpty()) {
      YouTubeStreamPrewarmer.prioritizeForQueue(activeVideoId, nextVideoIds)
    }
  }

  fun setCrossfadeEnabled(enabled: Boolean) {
    crossfadeEnabled = enabled
    if (!enabled) {
      trackCrossfadeFactor = 1.0f
      syncVolumesToEngines()
    }
  }

  fun setCrossfadeDurationSec(seconds: Float) {
    crossfadeDurationSec = seconds.coerceIn(0f, 12f)
    if (crossfadeDurationSec <= 0f) {
      trackCrossfadeFactor = 1.0f
      syncVolumesToEngines()
    }
  }

  fun setPlayPauseFadeMs(ms: Int) {
    playPauseFadeMs = ms.coerceIn(0, 1500)
  }

  fun setReplayGainSettings(mode: ReplayGainMode, loudnessNormalization: Boolean) {
    if (replayGainMode == mode && loudnessNormalizationEnabled == loudnessNormalization) return
    replayGainMode = mode
    loudnessNormalizationEnabled = loudnessNormalization
    recomputeReplayGain(_playbackState.value.currentTrackId)
  }

  fun setPlayResetsShuffle(enabled: Boolean) {
    playResetsShuffle = enabled
  }

  fun setContinueToNextAlbum(enabled: Boolean) {
    continueToNextAlbum = enabled
  }

  fun setDontRepeatInSession(enabled: Boolean) {
    dontRepeatInSession = enabled
  }

  fun clearSessionPlayedHistory() {
    sessionPlayedIds.clear()
    trackHistoryIds.clear()
    _playbackState.update { it.copy(historyTrackIds = emptyList()) }
  }

  fun setPlaybackSpeed(speed: Float) {
    targetSpeed = speed.coerceIn(0.5f, 2.0f)
    midiSynth.setSpeed(targetSpeed)
    if (!isAudioBitPerfectActive()) {
      mediaController?.setPlaybackParameters(PlaybackParameters(targetSpeed))
      _playbackState.update { it.copy(playbackSpeed = targetSpeed) }
    }
  }

  fun updateQueueMetadata(tracks: List<Track>) {
    val controller = mediaController
    if (tracks === lastMetadataTracks && (controller == null || controller.mediaItemCount > 0)) {
      return
    }
    lastMetadataTracks = tracks
    tracks.forEach { t ->
      t.youTubeVideoId?.let { vid -> YouTubeStreamCache.registerTrackHint(vid, t.title, t.artist) }
    }
    val pendingId = pendingPlayTrackId
    val mergedKnown = LinkedHashMap<String, Track>(tracks.size + currentQueue.size)
    tracks.forEach { mergedKnown[it.id] = it }
    currentQueue.forEach { mergedKnown.putIfAbsent(it.id, it) }
    knownTracksById = mergedKnown

    if (controller == null) {
      if (pendingId != null && currentQueue.any { it.id == pendingId }) {
        val existingIds = currentQueue.map { it.id }.toHashSet()
        val merged = currentQueue.toMutableList()
        tracks.forEach { t -> if (t.id !in existingIds) merged.add(t) }
        currentQueue = merged
      } else {
        currentQueue = tracks
      }
      return
    }
    val existingIds = currentQueue.map { it.id }.toHashSet()
    val merged = currentQueue.toMutableList()
    tracks.forEach { t -> if (t.id !in existingIds) merged.add(t) }
    currentQueue = if (merged.isEmpty()) tracks else merged

    if (pendingId != null) {
      return
    }

    if (controller.mediaItemCount == 0 && tracks.isNotEmpty()) {
      currentQueue = tracks
      val targetIdx = restoredTrackId
        ?.let { savedId -> tracks.indexOfFirst { it.id == savedId } }
        ?.takeIf { it >= 0 }
        ?: 0
      val targetTrack = tracks[targetIdx]
      val targetPos = if (targetTrack.id == restoredTrackId && restoredPositionMs > 0L) {
        restoredPositionMs.coerceIn(0L, targetTrack.durationMs.coerceAtLeast(restoredPositionMs))
      } else {
        0L
      }
      restoredTrackId = null
      restoredPositionMs = 0L

      restoredShuffle?.let { controller.shuffleModeEnabled = it }
      restoredRepeat?.let { controller.repeatMode = it.toPlayerRepeatMode() }
      controller.volume = effectiveVolume()

      _playbackState.update {
        it.copy(
          currentTrackId = targetTrack.id,
          currentPositionMs = targetPos,
          durationMs = targetTrack.durationMs,
          volume = userVolume
        )
      }
      refreshCurrentTrackMidiMeta(targetTrack.id)

      queuePrepareJob?.cancel()
      queuePrepareJob = scope.launch {
        delay(320L)
        val items = withContext(Dispatchers.Default) {
          tracks.map { it.toMediaItem() }
        }
        val activeController = mediaController ?: return@launch
        if (activeController.mediaItemCount == 0) {
          activeController.setMediaItems(items, targetIdx, targetPos)
          activeController.prepare()
          syncQueueFromController(activeController)
        }
      }
    } else {
      refreshCurrentTrackMidiMeta()
    }
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  fun playTrackById(
    trackId: String,
    queue: List<Track>,
    autoPlay: Boolean = true,
    startPositionMs: Long = 0L
  ) {
    queuePrepareJob?.cancel()
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    cancelSourceCrossfade()
    restoredTrackId = null
    restoredPositionMs = 0L
    currentQueue = queue
    if (queue.isNotEmpty()) {
      val updatedKnown = knownTracksById.toMutableMap()
      queue.forEach { updatedKnown[it.id] = it }
      knownTracksById = updatedKnown
    }
    val idx = queue.indexOfFirst { it.id == trackId }
    if (idx == -1) return
    val track = queue[idx]
    track.youTubeVideoId?.let { vid ->
      YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(vid)
      YouTubeStreamCache.registerTrackHint(vid, track.title, track.artist)
      InnerTubeClient.prefetchStreamUrlAsync(
        videoId = vid,
        quality = YouTubeStreamCache.getActiveQuality(),
        fallbackTitle = track.title,
        fallbackArtist = track.artist
      )
    }

    val isRemoteTrack = isRemoteAudioUri(track.uriString)
    SpectrumAudioSink.clearSoundingSignal()
    val controller = mediaController
    if (controller == null) {
      pendingPlayTrackId = trackId
      pendingAutoPlay = autoPlay
      desiredPlaying = autoPlay
      _playbackState.update {
        it.copy(
          currentTrackId = trackId,
          currentPositionMs = if (startPositionMs > 0L) startPositionMs else 0L,
          durationMs = track.durationMs,
          hasAudioStarted = startPositionMs > 0L,
          isBuffering = autoPlay && isRemoteTrack,
          isAudioSounding = false
        )
      }
      connect()
      return
    }

    val prevId = _playbackState.value.currentTrackId
    recordTrackTransitionHistory(prevId, trackId)
    recomputeReplayGain(trackId)
    trackCrossfadeFactor = 1.0f

    val stayInMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    val mediaItems = queue.map { it.toMediaItem() }
    val exoIdx = mediaItems.indexOfFirst { it.mediaId == trackId }.coerceAtLeast(0)
    val clampedStart = if (startPositionMs > 0L) {
      startPositionMs.coerceIn(0L, track.durationMs.coerceAtLeast(startPositionMs))
    } else {
      0L
    }
    if (playResetsShuffle && controller.shuffleModeEnabled) {
      controller.shuffleModeEnabled = false
    }
    desiredPlaying = autoPlay
    _playbackState.update {
      it.copy(
        currentTrackId = trackId,
        currentPositionMs = clampedStart,
        durationMs = track.durationMs,
        shuffleEnabled = if (playResetsShuffle) false else it.shuffleEnabled,
        hasAudioStarted = clampedStart > 0L,
        isBuffering = autoPlay && !stayInMidi && isRemoteTrack,
        isAudioSounding = false
      )
    }
    controller.setMediaItems(mediaItems, exoIdx, clampedStart)
    controller.prepare()
    controller.setPlaybackParameters(PlaybackParameters(effectiveAudioSpeed()))
    syncQueueFromController(controller)

    if (stayInMidi) {
      controller.pause()
      transitionMidiOrRevertToAudio(trackId, autoPlay)
      return
    }

    refreshCurrentTrackMidiMeta(trackId)
    if (autoPlay) {
      pausedByVoiceDuck = false
      rampPlay(controller)
    } else {
      pausedByVoiceDuck = false
      controller.pause()
    }
  }

  @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
  fun playShuffled(queue: List<Track>, autoPlay: Boolean = true) {
    if (queue.isEmpty()) return
    queuePrepareJob?.cancel()
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    cancelSourceCrossfade()
    val shuffled = queue.shuffled()
    val firstTrack = shuffled.first()
    val firstIsRemote = isRemoteAudioUri(firstTrack.uriString)
    SpectrumAudioSink.clearSoundingSignal()
    val controller = mediaController
    if (controller == null) {
      currentQueue = shuffled
      pendingPlayTrackId = firstTrack.id
      pendingAutoPlay = autoPlay
      desiredPlaying = autoPlay
      _playbackState.update {
        it.copy(
          currentTrackId = firstTrack.id,
          currentPositionMs = 0L,
          durationMs = firstTrack.durationMs,
          shuffleEnabled = true,
          hasAudioStarted = false,
          isBuffering = autoPlay && firstIsRemote,
          isAudioSounding = false
        )
      }
      connect()
      return
    }

    val stayInMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    currentQueue = shuffled
    controller.shuffleModeEnabled = true
    firstTrack.youTubeVideoId?.let { vid ->
      YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(vid)
      YouTubeStreamCache.registerTrackHint(vid, firstTrack.title, firstTrack.artist)
      InnerTubeClient.prefetchStreamUrlAsync(vid, YouTubeStreamCache.getActiveQuality(), firstTrack.title, firstTrack.artist)
    }
    desiredPlaying = autoPlay
    _playbackState.update {
      it.copy(
        currentTrackId = firstTrack.id,
        currentPositionMs = 0L,
        durationMs = firstTrack.durationMs,
        shuffleEnabled = true,
        hasAudioStarted = false,
        isBuffering = autoPlay && !stayInMidi && firstIsRemote,
        isAudioSounding = false
      )
    }
    val mediaItems = shuffled.map { it.toMediaItem() }
    controller.setMediaItems(mediaItems, 0, 0L)
    controller.prepare()
    controller.setPlaybackParameters(PlaybackParameters(effectiveAudioSpeed()))
    syncQueueFromController(controller)

    if (stayInMidi) {
      controller.pause()
      transitionMidiOrRevertToAudio(firstTrack.id, autoPlay)
      return
    }

    refreshCurrentTrackMidiMeta(firstTrack.id)
    if (autoPlay) {
      pausedByVoiceDuck = false
      rampPlay(controller)
    } else {
      pausedByVoiceDuck = false
      controller.pause()
    }
  }

  fun reshuffleUpNext(fallbackLibrary: List<Track>) {
    val controller = mediaController ?: return
    if (controller.mediaItemCount <= 1) {
      if (fallbackLibrary.isNotEmpty()) {
        playShuffled(fallbackLibrary, autoPlay = true)
      }
      return
    }
    if (controller.shuffleModeEnabled) {
      controller.shuffleModeEnabled = false
      controller.shuffleModeEnabled = true
    } else {
      controller.shuffleModeEnabled = true
    }
    _playbackState.update { it.copy(shuffleEnabled = true) }
    syncQueueFromController(controller)
  }

  fun skipToQueueTrack(trackId: String) {
    val controller = mediaController ?: return
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    val targetIdx = (0 until controller.mediaItemCount).firstOrNull { i ->
      controller.getMediaItemAt(i).mediaId == trackId
    } ?: return
    val targetTrack = findTrackById(trackId)
    targetTrack?.let { t ->
      t.youTubeVideoId?.let { vid ->
        YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(vid)
        YouTubeStreamCache.registerTrackHint(vid, t.title, t.artist)
        InnerTubeClient.prefetchStreamUrlAsync(vid, YouTubeStreamCache.getActiveQuality(), t.title, t.artist)
      }
    }
    val stayInMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    val targetIsRemote = isRemoteAudioUri(targetTrack?.uriString)
    SpectrumAudioSink.clearSoundingSignal()
    desiredPlaying = true
    _playbackState.update {
      it.copy(
        currentTrackId = trackId,
        currentPositionMs = 0L,
        hasAudioStarted = false,
        isBuffering = !stayInMidi && targetIsRemote && !controller.isPlaying,
        isAudioSounding = false
      )
    }
    controller.seekToDefaultPosition(targetIdx)
    syncQueueFromController(controller)
    if (stayInMidi) {
      controller.pause()
      transitionMidiOrRevertToAudio(trackId, autoPlay = true)
    } else {
      refreshCurrentTrackMidiMeta(trackId)
      pausedByVoiceDuck = false
      rampPlay(controller)
    }
  }

  fun playTrackNextInQueue(trackId: String, allTracks: List<Track>) {
    val controller = mediaController ?: return
    val currIdx = controller.currentMediaItemIndex
    val count = controller.mediaItemCount
    if (currIdx !in 0 until count) return

    val upNextIds = _playbackState.value.upNextTrackIds
    if (trackId !in upNextIds) return

    val trackById = (currentQueue + allTracks).associateBy { it.id }
    val reorderedIds = listOf(trackId) + upNextIds.filter { it != trackId }
    val reorderedTracks = reorderedIds.mapNotNull { trackById[it] }
    if (reorderedTracks.isEmpty()) return

    if (currIdx + 1 < count) {
      controller.removeMediaItems(currIdx + 1, count)
    }
    if (currIdx > 0) {
      controller.removeMediaItems(0, currIdx)
    }
    controller.shuffleModeEnabled = false
    controller.addMediaItems(reorderedTracks.map { it.toMediaItem() })
    val currTrack = trackById[controller.currentMediaItem?.mediaId]
    currentQueue = listOfNotNull(currTrack) + reorderedTracks
    _playbackState.update { it.copy(shuffleEnabled = false) }
    syncQueueFromController(controller)
  }

  fun reorderUpNextQueue(orderedTrackIds: List<String>, allTracks: List<Track>) {
    val controller = mediaController ?: return
    val currIdx = controller.currentMediaItemIndex
    val count = controller.mediaItemCount
    if (currIdx !in 0 until count) return

    val trackById = (currentQueue + allTracks).associateBy { it.id }
    val reorderedTracks = orderedTrackIds.mapNotNull { trackById[it] }
    if (reorderedTracks.isEmpty()) return

    if (currIdx + 1 < count) {
      controller.removeMediaItems(currIdx + 1, count)
    }
    if (currIdx > 0) {
      controller.removeMediaItems(0, currIdx)
    }
    controller.shuffleModeEnabled = false
    controller.addMediaItems(reorderedTracks.map { it.toMediaItem() })
    val currTrack = trackById[controller.currentMediaItem?.mediaId]
    currentQueue = listOfNotNull(currTrack) + reorderedTracks
    _playbackState.update { it.copy(shuffleEnabled = false) }
    syncQueueFromController(controller)
  }

  fun removeFromQueue(trackId: String) {
    val controller = mediaController ?: return
    val currIdx = controller.currentMediaItemIndex
    val targetIdx = (0 until controller.mediaItemCount).firstOrNull { i ->
      i != currIdx && controller.getMediaItemAt(i).mediaId == trackId
    } ?: return
    controller.removeMediaItem(targetIdx)
    syncQueueFromController(controller)
  }

  fun addTracksToQueue(tracksToAdd: List<Track>) {
    if (tracksToAdd.isEmpty()) return
    val controller = mediaController ?: return
    if (controller.mediaItemCount == 0) {
      playTrackById(tracksToAdd.first().id, tracksToAdd, autoPlay = true)
      return
    }
    val existingUpNext = _playbackState.value.upNextTrackIds.toHashSet()
    val currId = controller.currentMediaItem?.mediaId
    tracksToAdd.forEach { t ->
      t.youTubeVideoId?.let { vid -> YouTubeStreamCache.registerTrackHint(vid, t.title, t.artist) }
    }
    val fresh = tracksToAdd.filter { it.id != currId && it.id !in existingUpNext }
    val toAppend = fresh.ifEmpty { tracksToAdd.take(3) }
    controller.addMediaItems(toAppend.map { it.toMediaItem() })
    currentQueue = (currentQueue + toAppend).distinctBy { it.id }
    syncQueueFromController(controller)
  }

  fun clearUpNextQueue() {
    val controller = mediaController ?: return
    val count = controller.mediaItemCount
    val currIdx = controller.currentMediaItemIndex
    if (count == 0 || currIdx !in 0 until count) return
    if (currIdx + 1 < count) {
      controller.removeMediaItems(currIdx + 1, count)
    }
    if (currIdx > 0) {
      controller.removeMediaItems(0, currIdx)
    }
    syncQueueFromController(controller)
  }

  fun togglePlayPause() {
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      if (midiSynth.isPlaying()) pause() else play()
      return
    }
    val controller = mediaController ?: run {
      connect()
      return
    }
    if (controller.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
      val resumeId = _playbackState.value.currentTrackId?.takeIf { id -> currentQueue.any { it.id == id } }
        ?: currentQueue.first().id
      val resumePos = if (resumeId == _playbackState.value.currentTrackId) _playbackState.value.currentPositionMs else 0L
      playTrackById(resumeId, currentQueue, true, startPositionMs = resumePos)
      return
    }
    if (controller.isPlaying) {
      pause()
    } else {
      play()
    }
  }

  fun play() {
    pauseFadeJob?.cancel()
    pauseFadeJob = null
    cancelSourceCrossfade()
    trackCrossfadeFactor = 1.0f
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      unduckJob?.cancel()
      pausedByVoiceDuck = false
      desiredPlaying = true
      mediaController?.pause()
      midiSynth.setVolume(effectiveVolume())
      midiSynth.setSpeed(targetSpeed)
      midiSynth.play()
      return
    }
    val controller = mediaController ?: run {
      connect()
      return
    }
    if (controller.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
      val resumeId = _playbackState.value.currentTrackId?.takeIf { id -> currentQueue.any { it.id == id } }
        ?: currentQueue.first().id
      val resumePos = if (resumeId == _playbackState.value.currentTrackId) _playbackState.value.currentPositionMs else 0L
      playTrackById(resumeId, currentQueue, true, startPositionMs = resumePos)
      return
    }
    unduckJob?.cancel()
    pausedByVoiceDuck = false
    desiredPlaying = true
    if (!controller.isPlaying) {
      rampPlay(controller)
    } else {
      syncVolumesToEngines()
    }
  }

  fun pause() {
    cancelSourceCrossfade()
    unduckJob?.cancel()
    rampJob?.cancel()
    pauseFadeJob?.cancel()
    pausedByVoiceDuck = false
    desiredPlaying = false
    SpectrumAudioSink.clearSoundingSignal()
    val fadeMs = playPauseFadeMs
    val inMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    val controller = mediaController
    val activelySounding = if (inMidi) midiSynth.isPlaying() else (controller?.isPlaying == true)
    if (fadeMs >= 60 && activelySounding && !isAudioBitPerfectActive()) {
      _playbackState.update { it.copy(isPlaying = false, isBuffering = false, isAudioSounding = false) }
      val startVol = effectiveVolume()
      pauseFadeJob = scope.launch {
        val steps = (fadeMs / 20).coerceIn(4, 30)
        val stepDelay = (fadeMs / steps).toLong().coerceAtLeast(15L)
        for (i in 1..steps) {
          if (!isActive || desiredPlaying) return@launch
          val frac = 1f - (i.toFloat() / steps.toFloat())
          val v = (startVol * frac).coerceIn(0f, 1f)
          if (inMidi) midiSynth.setVolume(v) else controller?.volume = v
          if (i < steps) delay(stepDelay)
        }
        if (!desiredPlaying) {
          if (inMidi) midiSynth.pause() else controller?.pause()
          syncVolumesToEngines()
        }
        pauseFadeJob = null
      }
    } else {
      midiSynth.pause()
      controller?.pause()
      syncVolumesToEngines()
      _playbackState.update { it.copy(isPlaying = false, isBuffering = false, isAudioSounding = false) }
    }
  }

  fun isPlaybackActiveOrPending(): Boolean {
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      return midiSynth.isPlaying() || desiredPlaying
    }
    val controller = mediaController
    return _playbackState.value.isPlaying ||
      desiredPlaying ||
      (controller?.isPlaying == true) ||
      (controller?.playWhenReady == true)
  }

  private fun effectiveVolume(): Float {
    if (isAudioBitPerfectActive()) return 1.0f
    return (userVolume *
      sleepFadeMultiplier *
      voiceDuckMultiplier *
      replayGainMultiplier *
      trackCrossfadeFactor).coerceIn(0f, 1f)
  }

  private fun syncVolumesToEngines() {
    val vol = effectiveVolume()
    if (sourceSwitchJob?.isActive == true) {
      mediaController?.volume = if (isAudioBitPerfectActive()) 1.0f else vol * activeAudioFadeFactor
      midiSynth.setVolume(vol * activeMidiFadeFactor)
    } else {
      mediaController?.volume = vol
      midiSynth.setVolume(vol)
    }
  }

  fun setVolume(vol: Float) {
    val clamped = vol.coerceIn(0f, 1f)
    if (isAudioBitPerfectActive()) {
      mediaController?.volume = 1.0f
      _playbackState.update { it.copy(volume = 1.0f) }
      return
    }
    userVolume = clamped
    syncVolumesToEngines()
    _playbackState.update { it.copy(volume = clamped) }
  }

  fun setSleepFadeMultiplier(multiplier: Float) {
    sleepFadeMultiplier = if (isAudioBitPerfectActive()) 1.0f else multiplier.coerceIn(0f, 1f)
    syncVolumesToEngines()
  }

  fun setVoiceDucking(
    ducked: Boolean,
    behavior: VoiceDuckingBehavior = currentDuckBehavior,
    duckLevel: Float = currentDuckLevel
  ) {
    currentDuckBehavior = behavior
    currentDuckLevel = duckLevel.coerceIn(0.05f, 0.70f)
    isVoiceDuckRequested = ducked

    if (behavior == VoiceDuckingBehavior.OFF) {
      unduckJob?.cancel()
      animateVoiceDuckMultiplier(1.0f, durationMs = 220L)
      if (pausedByVoiceDuck) {
        pausedByVoiceDuck = false
        desiredPlaying = true
        resumeActiveEngineAfterDuck()
      }
      return
    }

    if (ducked) {
      unduckJob?.cancel()
      applyDuckEngaged()
    } else {
      unduckJob?.cancel()
      unduckJob = scope.launch {
        delay(180L)
        if (!isVoiceDuckRequested) {
          applyDuckReleased()
        }
      }
    }
  }

  private fun resumeActiveEngineAfterDuck() {
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      midiSynth.setVolume(effectiveVolume())
      midiSynth.play()
    } else {
      mediaController?.let { rampPlay(it) }
    }
  }

  private fun applyDuckEngaged() {
    val inMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    val controller = mediaController
    when (currentDuckBehavior) {
      VoiceDuckingBehavior.PAUSE_AND_RESUME -> {
        animateVoiceDuckMultiplier(1.0f, durationMs = 80L)
        val wasPlaying = if (inMidi) {
          midiSynth.isPlaying() || desiredPlaying
        } else {
          (controller?.isPlaying == true) || desiredPlaying
        }
        if (wasPlaying && !pausedByVoiceDuck) {
          pausedByVoiceDuck = true
          rampJob?.cancel()
          if (inMidi) midiSynth.pause() else controller?.pause()
        }
      }
      VoiceDuckingBehavior.LOWER_VOLUME -> {
        if (pausedByVoiceDuck) {
          pausedByVoiceDuck = false
          desiredPlaying = true
          resumeActiveEngineAfterDuck()
        }
        if (isAudioBitPerfectActive()) {
          animateVoiceDuckMultiplier(1.0f, durationMs = 80L)
        } else {
          animateVoiceDuckMultiplier(currentDuckLevel, durationMs = 140L)
        }
      }
      VoiceDuckingBehavior.OFF -> Unit
    }
  }

  private fun applyDuckReleased() {
    animateVoiceDuckMultiplier(1.0f, durationMs = 280L)
    if (pausedByVoiceDuck) {
      pausedByVoiceDuck = false
      desiredPlaying = true
      resumeActiveEngineAfterDuck()
    }
  }

  private fun animateVoiceDuckMultiplier(targetMultiplier: Float, durationMs: Long) {
    val target = targetMultiplier.coerceIn(0.05f, 1.0f)
    duckAnimJob?.cancel()
    val start = voiceDuckMultiplier
    if (kotlin.math.abs(start - target) < 0.01f) {
      voiceDuckMultiplier = target
      syncVolumesToEngines()
      return
    }
    val steps = (durationMs / 20L).toInt().coerceIn(3, 16)
    val stepDelay = (durationMs / steps).coerceAtLeast(14L)
    duckAnimJob = scope.launch {
      for (i in 1..steps) {
        if (!isActive) break
        val t = i.toFloat() / steps.toFloat()
        voiceDuckMultiplier = start + (target - start) * t
        syncVolumesToEngines()
        if (i < steps) delay(stepDelay)
      }
      voiceDuckMultiplier = target
      syncVolumesToEngines()
    }
  }

  private fun recordTrackTransitionHistory(prevId: String?, newId: String?) {
    if (!prevId.isNullOrBlank() && prevId != newId) {
      if (trackHistoryIds.lastOrNull() != prevId) {
        trackHistoryIds.addLast(prevId)
        while (trackHistoryIds.size > 25) {
          trackHistoryIds.removeFirst()
        }
        _playbackState.update { it.copy(historyTrackIds = trackHistoryIds.toList().reversed()) }
      }
    }
    if (!newId.isNullOrBlank()) {
      sessionPlayedIds.add(newId)
      if (sessionPlayedIds.size > 1500) {
        sessionPlayedIds.iterator().let { iter ->
          repeat(250) { if (iter.hasNext()) { iter.next(); iter.remove() } }
        }
      }
    }
  }

  private fun recomputeReplayGain(trackId: String?) {
    replayGainJob?.cancel()
    val track = findTrackById(trackId)
    val bitPerfect = isAudioBitPerfectActive()
    val mode = replayGainMode
    val loudnessNorm = loudnessNormalizationEnabled
    if (track == null || bitPerfect || (mode == ReplayGainMode.OFF && !loudnessNorm)) {
      replayGainMultiplier = 1.0f
      syncVolumesToEngines()
      return
    }
    replayGainJob = scope.launch {
      val mult = withContext(Dispatchers.IO) {
        ReplayGainAnalyzer.resolveMultiplier(
          context = context,
          track = track,
          mode = mode,
          loudnessNormalizationEnabled = loudnessNorm,
          isBitPerfectActive = bitPerfect
        )
      }
      if (_playbackState.value.currentTrackId == track.id) {
        replayGainMultiplier = mult
        syncVolumesToEngines()
      }
    }
  }

  private fun animateCrossfadeEntry() {
    rampJob?.cancel()
    trackCrossfadeFactor = 0.22f
    syncVolumesToEngines()
    val entryDurationMs = minOf((crossfadeDurationSec * 500f).toLong(), 1500L).coerceAtLeast(180L)
    val steps = (entryDurationMs / 25L).toInt().coerceIn(5, 32)
    val stepDelay = (entryDurationMs / steps).coerceAtLeast(16L)
    rampJob = scope.launch {
      for (i in 1..steps) {
        if (!isActive) break
        val t = i.toFloat() / steps.toFloat()
        trackCrossfadeFactor = 0.22f + 0.78f * t
        syncVolumesToEngines()
        if (i < steps) delay(stepDelay)
      }
      trackCrossfadeFactor = 1.0f
      syncVolumesToEngines()
    }
  }

  private fun rampPlay(controller: MediaController) {
    pauseFadeJob?.cancel()
    pauseFadeJob = null
    rampJob?.cancel()
    trackCrossfadeFactor = 1.0f
    val target = effectiveVolume()
    val fadeMs = when {
      isAudioBitPerfectActive() -> 0
      playPauseFadeMs > 0 -> playPauseFadeMs
      crossfadeEnabled && crossfadeDurationSec > 0f -> 180
      else -> 0
    }
    if (fadeMs >= 40 && target > 0.05f) {
      val start = min(0.15f * target, target)
      controller.volume = start
      controller.play()
      rampJob = scope.launch {
        val steps = (fadeMs / 20).coerceIn(4, 40)
        val stepDelay = (fadeMs / steps).toLong().coerceAtLeast(16L)
        for (i in 1..steps) {
          if (!isActive) break
          val frac = i.toFloat() / steps.toFloat()
          val liveTarget = effectiveVolume()
          controller.volume = (start + (liveTarget - start) * frac).coerceIn(0f, 1f)
          if (i < steps) delay(stepDelay)
        }
        controller.volume = effectiveVolume()
      }
    } else {
      controller.volume = target
      controller.play()
    }
  }

  fun next() {
    pauseFadeJob?.cancel()
    pauseFadeJob = null
    trackCrossfadeFactor = 1.0f
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    cancelSourceCrossfade()
    val controller = mediaController ?: return
    val stayInMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    desiredPlaying = true
    pausedByVoiceDuck = false
    if (dontRepeatInSession) {
      val unplayedNext = _playbackState.value.upNextTrackIds.firstOrNull { it !in sessionPlayedIds }
      if (unplayedNext != null && _playbackState.value.upNextTrackIds.firstOrNull() != unplayedNext) {
        recordTrackTransitionHistory(_playbackState.value.currentTrackId, null)
        skipToQueueTrack(unplayedNext)
        return
      }
    }
    if (controller.hasNextMediaItem()) {
      SpectrumAudioSink.clearSoundingSignal()
      controller.seekToNextMediaItem()
      val nextId = controller.currentMediaItem?.mediaId
      val nextTrack = findTrackById(nextId)
      nextTrack?.let { t ->
        t.youTubeVideoId?.let { vid ->
          YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(vid)
          InnerTubeClient.prefetchStreamUrlAsync(vid, YouTubeStreamCache.getActiveQuality(), t.title, t.artist)
        }
      }
      val nextBuffering = computeIsBufferingState(
        playbackState = controller.playbackState,
        isPlaying = controller.isPlaying,
        desiredPlaying = true,
        isRemoteTrack = isRemoteAudioUri(nextTrack?.uriString),
        hasAudioStarted = false,
        inMidiMode = stayInMidi,
        isAudioSounding = false
      )
      _playbackState.update {
        it.copy(
          currentTrackId = nextId ?: it.currentTrackId,
          currentPositionMs = 0L,
          isPlaying = if (stayInMidi) it.isPlaying else controller.isPlaying,
          hasAudioStarted = false,
          isBuffering = nextBuffering,
          isAudioSounding = false
        )
      }
      syncQueueFromController(controller)
      if (stayInMidi) {
        controller.pause()
        transitionMidiOrRevertToAudio(nextId, autoPlay = true)
      } else {
        refreshCurrentTrackMidiMeta(nextId)
        if (crossfadeEnabled && !isAudioBitPerfectActive()) {
          rampPlay(controller)
        } else {
          controller.volume = effectiveVolume()
          controller.play()
        }
      }
    } else if (continueToNextAlbum && onQueueEndedNeedsNextAlbum?.invoke(findTrackById(_playbackState.value.currentTrackId)) == true) {
      return
    } else if (currentQueue.isNotEmpty()) {
      playTrackById(currentQueue.first().id, currentQueue, true)
    }
  }

  fun previous(forceSkip: Boolean = false) {
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    cancelSourceCrossfade()
    val controller = mediaController ?: return
    val stayInMidi = _playbackState.value.activeSource == PlaybackSource.MIDI
    val currentPos = if (stayInMidi) midiSynth.currentPositionMs() else controller.currentPosition
    if (!forceSkip && currentPos > 3500L) {
      seekTo(0L)
      return
    }
    desiredPlaying = true
    pausedByVoiceDuck = false
    if (controller.hasPreviousMediaItem()) {
      SpectrumAudioSink.clearSoundingSignal()
      controller.seekToPreviousMediaItem()
      val prevId = controller.currentMediaItem?.mediaId
      val prevTrack = findTrackById(prevId)
      prevTrack?.let { t ->
        t.youTubeVideoId?.let { vid ->
          YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(vid)
          InnerTubeClient.prefetchStreamUrlAsync(vid, YouTubeStreamCache.getActiveQuality(), t.title, t.artist)
        }
      }
      val prevBuffering = computeIsBufferingState(
        playbackState = controller.playbackState,
        isPlaying = controller.isPlaying,
        desiredPlaying = true,
        isRemoteTrack = isRemoteAudioUri(prevTrack?.uriString),
        hasAudioStarted = false,
        inMidiMode = stayInMidi,
        isAudioSounding = false
      )
      _playbackState.update {
        it.copy(
          currentTrackId = prevId ?: it.currentTrackId,
          currentPositionMs = 0L,
          isPlaying = if (stayInMidi) it.isPlaying else controller.isPlaying,
          hasAudioStarted = false,
          isBuffering = prevBuffering,
          isAudioSounding = false
        )
      }
      syncQueueFromController(controller)
      if (stayInMidi) {
        controller.pause()
        transitionMidiOrRevertToAudio(prevId, autoPlay = true)
      } else {
        refreshCurrentTrackMidiMeta(prevId)
        if (crossfadeEnabled && !isAudioBitPerfectActive()) {
          rampPlay(controller)
        } else {
          controller.volume = effectiveVolume()
          controller.play()
        }
      }
    } else if (currentQueue.isNotEmpty()) {
      playTrackById(currentQueue.last().id, currentQueue, true)
    }
  }

  fun seekTo(positionMs: Long) {
    cancelSourceCrossfade()
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      val dur = midiSynth.durationMs().takeIf { it > 0L } ?: _playbackState.value.durationMs
      val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else max(0L, positionMs)
      midiSynth.seekTo(clamped)
      _playbackState.update { it.copy(currentPositionMs = clamped) }
      return
    }
    val controller = mediaController ?: return
    val dur = controller.duration.takeIf { it > 0 } ?: _playbackState.value.durationMs
    val clamped = if (dur > 0) positionMs.coerceIn(0L, dur) else max(0L, positionMs)
    controller.seekTo(clamped)
    _playbackState.update { it.copy(currentPositionMs = clamped) }
  }

  fun seekBy(deltaMs: Long) {
    if (_playbackState.value.activeSource == PlaybackSource.MIDI) {
      seekTo(midiSynth.currentPositionMs() + deltaMs)
      return
    }
    val controller = mediaController ?: return
    seekTo(controller.currentPosition + deltaMs)
  }

  fun toggleShuffle() {
    val controller = mediaController ?: return
    val next = !controller.shuffleModeEnabled
    controller.shuffleModeEnabled = next
    _playbackState.update { it.copy(shuffleEnabled = next) }
    syncQueueFromController(controller)
  }

  fun setShuffleEnabled(enabled: Boolean) {
    val controller = mediaController ?: return
    controller.shuffleModeEnabled = enabled
    _playbackState.update { it.copy(shuffleEnabled = enabled) }
    syncQueueFromController(controller)
  }

  fun cycleRepeat() {
    val next = _playbackState.value.repeatMode.next()
    setRepeatMode(next)
  }

  fun setRepeatMode(mode: RepeatMode) {
    mediaController?.repeatMode = when (mode) {
      RepeatMode.OFF -> Player.REPEAT_MODE_OFF
      RepeatMode.ALL -> Player.REPEAT_MODE_ALL
      RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }
    _playbackState.update { it.copy(repeatMode = mode) }
  }

  fun clearPlayback() {
    queuePrepareJob?.cancel()
    queueSyncJob?.cancel()
    streamRecoveryJob?.cancel()
    activeRecoveryAttemptedTrackId = null
    lastSyncedTimeline = null
    lastAllIdsTimeline = null
    cancelSourceCrossfade()
    unduckJob?.cancel()
    rampJob?.cancel()
    pausedByVoiceDuck = false
    desiredPlaying = false
    SpectrumAudioSink.clearSoundingSignal()
    bitPerfectCoordinator.setMidiPlaybackActive(false)
    midiSynth.clearMidi()
    mediaController?.stop()
    mediaController?.clearMediaItems()
    _playbackState.update {
      it.copy(
        currentTrackId = null,
        isPlaying = false,
        currentPositionMs = 0L,
        durationMs = 0L,
        queueTrackIds = emptyList(),
        upNextTrackIds = emptyList(),
        activeSource = PlaybackSource.AUDIO,
        hasMidiAttachment = false,
        attachedMidiName = "",
        isBitPerfectActive = false,
        isBuffering = false,
        hasAudioStarted = false,
        isAudioSounding = false
      )
    }
  }

  private fun startPositionPolling() {
    positionJob?.cancel()
    positionJob = scope.launch {
      while (isActive) {
        if (_playbackState.value.activeSource == PlaybackSource.AUDIO) {
          val controller = mediaController
          val controllerPlaying = controller != null && controller.isPlaying
          val soundingNow = SpectrumAudioSink.isAudioSounding.value && desiredPlaying
          if (controller != null && (controllerPlaying || soundingNow)) {
            val pos = controller.currentPosition.coerceAtLeast(0L)
            val dur = controller.duration.takeIf { it > 0 } ?: _playbackState.value.durationMs
            val crossfadeTailMs = if (
              crossfadeEnabled &&
              crossfadeDurationSec >= 0.5f &&
              !isAudioBitPerfectActive() &&
              _playbackState.value.repeatMode != RepeatMode.ONE &&
              dur > 10_000L &&
              controller.hasNextMediaItem()
            ) {
              (crossfadeDurationSec * 1000f).toLong().coerceAtMost(dur / 3L)
            } else 0L
            if (crossfadeTailMs > 0L && dur - pos in 1L..crossfadeTailMs) {
              val remainingFraction = (dur - pos).toFloat() / crossfadeTailMs.toFloat()
              val nextFactor = (0.18f + 0.82f * remainingFraction).coerceIn(0.18f, 1f)
              if (kotlin.math.abs(trackCrossfadeFactor - nextFactor) > 0.02f) {
                trackCrossfadeFactor = nextFactor
                syncVolumesToEngines()
              }
            } else if (trackCrossfadeFactor < 0.99f && rampJob?.isActive != true) {
              trackCrossfadeFactor = 1.0f
              syncVolumesToEngines()
            }
            _playbackState.update { prev ->
              val started = prev.hasAudioStarted || controllerPlaying || soundingNow || pos > 0L
              prev.copy(
                currentPositionMs = pos,
                durationMs = dur,
                isPlaying = controllerPlaying || soundingNow,
                isBuffering = false,
                hasAudioStarted = started,
                isAudioSounding = soundingNow
              )
            }
          }
        }
        delay(24L) // ~40fps smooth updates for waveform & 60fps karaoke lyrics interpolation
      }
    }
  }

  private fun stopPositionPolling() {
    positionJob?.cancel()
    positionJob = null
  }

  fun release() {
    bitPerfectObserveJob?.cancel()
    bitPerfectObserveJob = null
    audioSoundingObserveJob?.cancel()
    audioSoundingObserveJob = null
    stopPositionPolling()
    queuePrepareJob?.cancel()
    queueSyncJob?.cancel()
    streamRecoveryJob?.cancel()
    sourceSwitchJob?.cancel()
    unduckJob?.cancel()
    duckAnimJob?.cancel()
    rampJob?.cancel()
    midiSynth.release()
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    mediaController = null
  }

  fun updateTrackArtworkInQueue(trackId: String, newArtworkPath: String) {
    currentQueue = currentQueue.map { item ->
      if (item.id == trackId) item.copy(artworkPath = newArtworkPath) else item
    }
  }

  private fun Track.toMediaItem(): MediaItem {
    val artUri = artworkPath?.takeIf { it.isNotBlank() }?.let { path ->
      when {
        path.startsWith("http://", true) || path.startsWith("https://", true) -> null
        path.startsWith("msthumb://", true) -> null
        path.startsWith("content://") || path.startsWith("file://") -> Uri.parse(path)
        else -> Uri.fromFile(File(path))
      }
    }
    val metadata = MediaMetadata.Builder()
      .setTitle(title)
      .setArtist(artist)
      .setAlbumTitle(album)
      .setGenre(genre)
      .setArtworkUri(artUri)
      .build()
    return MediaItem.Builder()
      .setMediaId(id)
      .setUri(Uri.parse(uriString))
      .setMediaMetadata(metadata)
      .build()
  }
}
