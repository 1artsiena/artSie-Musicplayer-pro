package com.example.player.midi

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.player.SpectrumAudioSink
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

@OptIn(UnstableApi::class)
class MidiSynthEngine(
  private val onPositionChanged: (positionMs: Long, durationMs: Long) -> Unit,
  private val onIsPlayingChanged: (Boolean) -> Unit,
  private val onCompleted: () -> Unit,
  private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {

  private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)

  @Volatile private var song: MidiSong? = null
  @Volatile private var soundFont: SoundFontBank? = null
  @Volatile private var loadedMidiPath: String? = null
  @Volatile private var loadedSf2Path: String = ""

  @Volatile private var isPlayingFlag: Boolean = false
  @Volatile private var currentPosMs: Long = 0L
  @Volatile private var songDurationMs: Long = 0L
  @Volatile private var masterVolume: Float = 1.0f
  @Volatile private var playbackSpeed: Float = 1.0f
  @Volatile private var soundFontRevision: Int = 0
  @Volatile private var seekRevision: Int = 0

  private var renderJob: Job? = null
  private val renderLock = Any()

  internal class RenderCursorState(
    var posFractionMs: Double,
    var lastAppliedSeekRevision: Int,
    var lastUiReportMs: Long = -1L
  )

  private class ChannelState {
    var bankMsb = 0
    var bankLsb = 0
    var program = 0
    var volume = 100
    var expression = 127
    var pan = 64
    var sustain = false
    var pitchBendSemis = 0f

    fun effectiveBank(channel: Int): Int = if (channel == 9) 128 else bankMsb
    fun channelGain(): Float = (volume / 127f) * (expression / 127f)
  }

  private enum class SynthFamily {
    PIANO,
    ORGAN,
    GUITAR_BASS,
    STRINGS_PAD,
    BRASS_PIPE,
    LEAD,
    PERCUSSION
  }

  private enum class EnvStage {
    ATTACK,
    DECAY,
    SUSTAIN,
    RELEASE,
    DEAD
  }

  private class Voice {
    var active = false
    var channel = 0
    var note = 60
    var velocity = 100
    var sustainedOff = false
    var program = 0
    var ageSamples = 0L

    var zone: Sf2Zone? = null
    var samplePos = 0.0
    var phase = 0.0
    var baseFreqHz = 440.0
    var pitchSemisOffset = 0f
    var leftGain = 0.7f
    var rightGain = 0.7f
    var noteGain = 0.5f

    var envStage = EnvStage.DEAD
    var envLevel = 0f
    var attackStep = 0.02f
    var decayFactor = 0.999f
    var sustainLevel = 0.7f
    var releaseFactor = 0.995f

    // Built-in synth parameters
    var family = SynthFamily.PIANO
    var noiseState = 1337
    var drumFreq = 120.0
  }

  private val channels = Array(16) { ChannelState() }
  private val voices = Array(MAX_VOICES) { Voice() }
  private var voiceAgeCounter = 0L
  private var eventCursor = 0

  fun isPlaying(): Boolean = isPlayingFlag
  fun currentPositionMs(): Long = currentPosMs
  fun durationMs(): Long = songDurationMs
  fun loadedPath(): String? = loadedMidiPath

  fun loadMidi(filePath: String): Long {
    if (filePath == loadedMidiPath && song != null) {
      return songDurationMs
    }
    if (isPlayingFlag || renderJob != null) {
      pause(resetSpectrum = false)
    }
    val parsed = MidiParser.parseFile(File(filePath))
    synchronized(renderLock) {
      song = parsed
      loadedMidiPath = if (parsed != null) filePath else null
      songDurationMs = parsed?.durationMs ?: 0L
      currentPosMs = 0L
      seekRevision++
      resetSynthState()
    }
    onPositionChanged(0L, songDurationMs)
    return songDurationMs
  }

  fun clearMidi() {
    pause()
    synchronized(renderLock) {
      song = null
      loadedMidiPath = null
      songDurationMs = 0L
      currentPosMs = 0L
      seekRevision++
      resetSynthState()
    }
  }

  fun loadSoundFontAsync(filePath: String, onLoaded: ((String?) -> Unit)? = null) {
    val clean = filePath.trim()
    if (clean == loadedSf2Path) {
      onLoaded?.invoke(soundFont?.name)
      return
    }
    if (clean.isEmpty()) {
      synchronized(renderLock) {
        soundFont = null
        loadedSf2Path = ""
        soundFontRevision++
        killAllVoices()
      }
      onLoaded?.invoke(null)
      return
    }
    scope.launch(Dispatchers.IO) {
      val bank = SoundFontBank.loadFromFile(File(clean))
      synchronized(renderLock) {
        if (bank != null) {
          soundFont = bank
          loadedSf2Path = clean
        } else {
          soundFont = null
          loadedSf2Path = ""
        }
        soundFontRevision++
        killAllVoices()
      }
      scope.launch(Dispatchers.Main.immediate) {
        onLoaded?.invoke(bank?.name)
      }
    }
  }

  fun setVolume(volume: Float) {
    masterVolume = volume.coerceIn(0f, 1f)
  }

  fun setSpeed(speed: Float) {
    playbackSpeed = speed.coerceIn(0.5f, 2.0f)
  }

  fun seekTo(positionMs: Long) {
    val activeSong = song ?: return
    val clamped = positionMs.coerceIn(0L, activeSong.durationMs.coerceAtLeast(0L))
    synchronized(renderLock) {
      resetSynthState()
      val events = activeSong.events
      var idx = 0
      while (idx < events.size && events[idx].timeMs <= clamped) {
        val cmd = events[idx].command
        when (cmd) {
          is MidiCommand.ProgramChange,
          is MidiCommand.ControlChange,
          is MidiCommand.PitchBend -> applyChannelCommand(cmd, allowNotes = false)
          is MidiCommand.NoteOn,
          is MidiCommand.NoteOff -> Unit
        }
        idx++
      }
      eventCursor = idx
      currentPosMs = clamped
      seekRevision++
    }
    onPositionChanged(clamped, activeSong.durationMs)
  }

  fun play() {
    val activeSong = song ?: return
    if (isPlayingFlag) return
    if (currentPosMs >= activeSong.durationMs && activeSong.durationMs > 0L) {
      seekTo(0L)
    }
    isPlayingFlag = true
    onIsPlayingChanged(true)
    startRenderLoop()
  }

  fun pause(resetSpectrum: Boolean = true) {
    if (!isPlayingFlag && renderJob == null) return
    isPlayingFlag = false
    renderJob?.cancel()
    renderJob = null
    synchronized(renderLock) {
      killAllVoices()
    }
    if (resetSpectrum) {
      SpectrumAudioSink.reset()
    }
    onIsPlayingChanged(false)
  }

  fun release() {
    pause()
    scope.cancel()
  }

  private fun startRenderLoop() {
    renderJob?.cancel()
    renderJob = scope.launch(Dispatchers.Default) {
      val minBuf = AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_16BIT
      ).coerceAtLeast(BLOCK_FRAMES * 4)

      val track = runCatching {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()
          )
          .setBufferSizeInBytes(minBuf * 2)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      }.getOrNull() ?: run {
        scope.launch(Dispatchers.Main.immediate) { pause() }
        return@launch
      }

      SpectrumAudioSink.flush(SAMPLE_RATE, 2, C.ENCODING_PCM_16BIT)

      val pcmShorts = ShortArray(BLOCK_FRAMES * 2)
      val pcmBytes = ByteArray(BLOCK_FRAMES * 4)
      val byteBuffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
      val mixL = FloatArray(BLOCK_FRAMES)
      val mixR = FloatArray(BLOCK_FRAMES)

      val cursor = synchronized(renderLock) {
        RenderCursorState(
          posFractionMs = currentPosMs.toDouble(),
          lastAppliedSeekRevision = seekRevision
        )
      }
      val blockMsBase = (BLOCK_FRAMES * 1000.0) / SAMPLE_RATE
      var smoothedGain = masterVolume.coerceIn(0f, 1f)

      try {
        track.play()
        while (isActive && isPlayingFlag) {
          val activeSong = song ?: break
          val (didSeek, iterSeekRevision) = renderMixedBlockLocked(
            cursor = cursor,
            activeSong = activeSong,
            mixL = mixL,
            mixR = mixR,
            frames = BLOCK_FRAMES
          )

          if (didSeek) {
            runCatching {
              track.pause()
              track.flush()
              track.play()
            }
            smoothedGain = masterVolume.coerceIn(0f, 1f)
          }

          val targetGain = masterVolume.coerceIn(0f, 1f)
          val gainStep = (targetGain - smoothedGain) / BLOCK_FRAMES.toFloat()
          for (i in 0 until BLOCK_FRAMES) {
            val sampleGain = (smoothedGain + gainStep * i).coerceIn(0f, 1f)
            val l = (tanh((mixL[i] * sampleGain * 0.85f).toDouble()) * 32760.0).toInt().coerceIn(-32768, 32767)
            val r = (tanh((mixR[i] * sampleGain * 0.85f).toDouble()) * 32760.0).toInt().coerceIn(-32768, 32767)
            val idx = i * 2
            pcmShorts[idx] = l.toShort()
            pcmShorts[idx + 1] = r.toShort()
            byteBuffer.putShort(idx * 2, pcmShorts[idx])
            byteBuffer.putShort(idx * 2 + 2, pcmShorts[idx + 1])
          }
          smoothedGain = targetGain

          if (seekRevision != iterSeekRevision) {
            continue
          }

          byteBuffer.position(0)
          byteBuffer.limit(pcmBytes.size)
          SpectrumAudioSink.handleBuffer(byteBuffer)

          track.write(pcmShorts, 0, pcmShorts.size)

          if (seekRevision != iterSeekRevision) {
            continue
          }

          val (reportedNow, finishedSong) = advanceCursorAfterBlock(
            cursor = cursor,
            activeSong = activeSong,
            blockMs = blockMsBase * playbackSpeed.toDouble()
          )
          if (finishedSong || (activeSong.durationMs > 0L && reportedNow >= activeSong.durationMs + 450L)) {
            isPlayingFlag = false
            scope.launch(mainDispatcher) {
              SpectrumAudioSink.reset()
              onIsPlayingChanged(false)
              onCompleted()
            }
            break
          }
        }
      } finally {
        runCatching {
          track.pause()
          track.flush()
          track.release()
        }
      }
    }
  }

  internal fun createCursorStateForTest(): RenderCursorState = synchronized(renderLock) {
    RenderCursorState(
      posFractionMs = currentPosMs.toDouble(),
      lastAppliedSeekRevision = seekRevision
    )
  }

  internal fun currentSeekRevisionForTest(): Int = seekRevision

  internal fun renderMixedBlockLocked(
    cursor: RenderCursorState,
    activeSong: MidiSong,
    mixL: FloatArray,
    mixR: FloatArray,
    frames: Int
  ): Pair<Boolean, Int> {
    val events = activeSong.events
    var didSeek = false
    val iterSeekRevision: Int
    synchronized(renderLock) {
      if (cursor.lastAppliedSeekRevision != seekRevision) {
        cursor.lastAppliedSeekRevision = seekRevision
        cursor.posFractionMs = currentPosMs.toDouble()
        cursor.lastUiReportMs = -1L
        didSeek = true
      }
      iterSeekRevision = cursor.lastAppliedSeekRevision
      val targetPosMs = cursor.posFractionMs.toLong()
      while (eventCursor < events.size && events[eventCursor].timeMs <= targetPosMs) {
        applyChannelCommand(events[eventCursor].command, allowNotes = true)
        eventCursor++
      }
      mixBlock(mixL, mixR, frames)
      currentPosMs = targetPosMs.coerceIn(0L, activeSong.durationMs.coerceAtLeast(0L))
    }
    return didSeek to iterSeekRevision
  }

  internal fun advanceCursorAfterBlock(
    cursor: RenderCursorState,
    activeSong: MidiSong,
    blockMs: Double
  ): Pair<Long, Boolean> {
    cursor.posFractionMs += blockMs
    val reportedNow = cursor.posFractionMs.toLong().coerceIn(0L, activeSong.durationMs.coerceAtLeast(0L))
    if (reportedNow != cursor.lastUiReportMs) {
      cursor.lastUiReportMs = reportedNow
      onPositionChanged(reportedNow, activeSong.durationMs)
    }
    val finishedSong = synchronized(renderLock) {
      eventCursor >= activeSong.events.size &&
        reportedNow >= activeSong.durationMs &&
        !hasAudibleActiveVoices()
    }
    return reportedNow to finishedSong
  }

  private fun hasAudibleActiveVoices(): Boolean {
    for (v in voices) {
      if (v.active && v.envLevel > 0.008f) return true
    }
    return false
  }

  private fun resetSynthState() {
    for (ch in channels) {
      ch.bankMsb = 0
      ch.bankLsb = 0
      ch.program = 0
      ch.volume = 100
      ch.expression = 127
      ch.pan = 64
      ch.sustain = false
      ch.pitchBendSemis = 0f
    }
    eventCursor = 0
    killAllVoices()
  }

  private fun killAllVoices() {
    for (v in voices) {
      v.active = false
      v.envStage = EnvStage.DEAD
      v.envLevel = 0f
      v.zone = null
    }
  }

  private fun applyChannelCommand(cmd: MidiCommand, allowNotes: Boolean) {
    when (cmd) {
      is MidiCommand.ProgramChange -> {
        channels[cmd.channel and 0xF].program = cmd.program
      }
      is MidiCommand.ControlChange -> {
        val chIdx = cmd.channel and 0xF
        val ch = channels[chIdx]
        when (cmd.controller) {
          0 -> ch.bankMsb = cmd.value
          32 -> ch.bankLsb = cmd.value
          7 -> ch.volume = cmd.value
          10 -> ch.pan = cmd.value
          11 -> ch.expression = cmd.value
          64 -> {
            val down = cmd.value >= 64
            if (ch.sustain && !down) {
              releaseSustainedVoices(chIdx)
            }
            ch.sustain = down
          }
          120, 123 -> releaseChannelVoices(chIdx, immediate = cmd.controller == 120)
        }
      }
      is MidiCommand.PitchBend -> {
        val ch = channels[cmd.channel and 0xF]
        ch.pitchBendSemis = ((cmd.value14Bit - 8192) / 8192f) * 2.0f
      }
      is MidiCommand.NoteOn -> {
        if (allowNotes) startNote(cmd.channel and 0xF, cmd.note, cmd.velocity)
      }
      is MidiCommand.NoteOff -> {
        if (allowNotes) stopNote(cmd.channel and 0xF, cmd.note)
      }
    }
  }

  private fun startNote(channel: Int, note: Int, velocity: Int) {
    val ch = channels[channel]
    val bank = ch.effectiveBank(channel)
    val sf = soundFont
    val matchedZones = sf?.findZones(bank, ch.program, note, velocity).orEmpty()

    if (matchedZones.isNotEmpty()) {
      // Trigger up to 2 layered zones per note to preserve polyphony headroom
      val layers = if (matchedZones.size > 2) matchedZones.take(2) else matchedZones
      for (zone in layers) {
        allocateVoice(channel, ch, note, velocity, zone)
      }
    } else {
      allocateVoice(channel, ch, note, velocity, null)
    }
  }

  private fun allocateVoice(
    channel: Int,
    ch: ChannelState,
    note: Int,
    velocity: Int,
    zone: Sf2Zone?
  ) {
    var slot = voices.firstOrNull { !it.active }
    if (slot == null) {
      slot = voices.minByOrNull { it.ageSamples } ?: voices[0]
    }

    slot.active = true
    slot.channel = channel
    slot.note = note
    slot.velocity = velocity
    slot.sustainedOff = false
    slot.program = ch.program
    slot.ageSamples = ++voiceAgeCounter
    slot.zone = zone
    slot.phase = 0.0

    val velNorm = (velocity / 127f).pow(1.4f)
    val chGain = ch.channelGain()
    val chPan = ((ch.pan - 64) / 64f).coerceIn(-1f, 1f)

    if (zone != null) {
      val combinedPan = (chPan * 0.5f + zone.pan * 0.8f).coerceIn(-1f, 1f)
      val angle = ((combinedPan + 1f) * 0.25f) * PI.toFloat()
      slot.leftGain = cos(angle)
      slot.rightGain = sin(angle)
      slot.noteGain = velNorm * chGain * zone.gainScale * 0.72f
      slot.samplePos = zone.sampleStart.toDouble()
      val baseNoteDiff = (note - zone.rootKey) * (zone.scaleTuning / 100f)
      slot.pitchSemisOffset = baseNoteDiff + zone.coarseTune + (zone.fineTune - zone.pitchCorrectionCents) / 100f
      slot.attackStep = 1f / (zone.attackSec * SAMPLE_RATE).coerceAtLeast(24f)
      slot.decayFactor = (0.001).pow(1.0 / (zone.decaySec * SAMPLE_RATE).coerceAtLeast(64f)).toFloat()
      slot.sustainLevel = zone.sustainLevel
      slot.releaseFactor = (0.001).pow(1.0 / (zone.releaseSec * SAMPLE_RATE).coerceAtLeast(180f)).toFloat()
      slot.envStage = EnvStage.ATTACK
      slot.envLevel = 0f
    } else {
      val angle = ((chPan + 1f) * 0.25f) * PI.toFloat()
      slot.leftGain = cos(angle)
      slot.rightGain = sin(angle)
      slot.baseFreqHz = 440.0 * 2.0.pow((note - 69) / 12.0)
      val fam = if (channel == 9) SynthFamily.PERCUSSION else classifyProgram(ch.program)
      slot.family = fam
      slot.noiseState = (note * 1103515245 + velocity * 12345) xor 0x5A5A5A5A
      slot.drumFreq = when (note) {
        35, 36 -> 135.0
        38, 40 -> 210.0
        41, 43, 45, 47, 48, 50 -> 90.0 + (note - 41) * 14.0
        else -> 320.0
      }

      val (atkSec, decSec, sus, relSec, famGain) = when (fam) {
        SynthFamily.PIANO -> EnvelopeSpec(0.003f, 0.95f, 0.22f, 0.28f, 0.34f)
        SynthFamily.ORGAN -> EnvelopeSpec(0.012f, 0.20f, 0.85f, 0.14f, 0.26f)
        SynthFamily.GUITAR_BASS -> EnvelopeSpec(0.002f, 0.65f, 0.14f, 0.22f, 0.34f)
        SynthFamily.STRINGS_PAD -> EnvelopeSpec(0.090f, 0.35f, 0.82f, 0.42f, 0.24f)
        SynthFamily.BRASS_PIPE -> EnvelopeSpec(0.032f, 0.28f, 0.78f, 0.20f, 0.28f)
        SynthFamily.LEAD -> EnvelopeSpec(0.008f, 0.32f, 0.68f, 0.18f, 0.28f)
        SynthFamily.PERCUSSION -> {
          val drumDecay = when (note) {
            35, 36 -> 0.20f // kick
            42, 44 -> 0.07f // closed hh
            46, 49, 51, 57 -> 0.42f // open hh / crash
            else -> 0.16f
          }
          EnvelopeSpec(0.001f, drumDecay, 0.0f, 0.05f, 0.42f)
        }
      }
      slot.noteGain = velNorm * chGain * famGain
      slot.attackStep = 1f / (atkSec * SAMPLE_RATE).coerceAtLeast(16f)
      slot.decayFactor = (0.004).pow(1.0 / (decSec * SAMPLE_RATE).coerceAtLeast(48f)).toFloat()
      slot.sustainLevel = sus
      slot.releaseFactor = (0.002).pow(1.0 / (relSec * SAMPLE_RATE).coerceAtLeast(120f)).toFloat()
      slot.envStage = EnvStage.ATTACK
      slot.envLevel = 0f
    }
  }

  private data class EnvelopeSpec(
    val atk: Float,
    val dec: Float,
    val sus: Float,
    val rel: Float,
    val gain: Float
  )

  private fun classifyProgram(program: Int): SynthFamily = when (program) {
    in 0..15 -> SynthFamily.PIANO
    in 16..23 -> SynthFamily.ORGAN
    in 24..39 -> SynthFamily.GUITAR_BASS
    in 40..55, in 88..103 -> SynthFamily.STRINGS_PAD
    in 56..79 -> SynthFamily.BRASS_PIPE
    else -> SynthFamily.LEAD
  }

  private fun stopNote(channel: Int, note: Int) {
    val sustainDown = channels[channel].sustain
    for (v in voices) {
      if (v.active && v.channel == channel && v.note == note && v.envStage != EnvStage.RELEASE) {
        if (sustainDown && v.family != SynthFamily.PERCUSSION) {
          v.sustainedOff = true
        } else {
          v.envStage = EnvStage.RELEASE
        }
      }
    }
  }

  private fun releaseSustainedVoices(channel: Int) {
    for (v in voices) {
      if (v.active && v.channel == channel && v.sustainedOff) {
        v.sustainedOff = false
        v.envStage = EnvStage.RELEASE
      }
    }
  }

  private fun releaseChannelVoices(channel: Int, immediate: Boolean) {
    for (v in voices) {
      if (v.active && v.channel == channel) {
        if (immediate) {
          v.active = false
          v.envStage = EnvStage.DEAD
        } else {
          v.envStage = EnvStage.RELEASE
        }
      }
    }
  }

  private fun mixBlock(outL: FloatArray, outR: FloatArray, frames: Int) {
    outL.fill(0f)
    outR.fill(0f)
    val sfSamples = soundFont?.samples

    for (v in voices) {
      if (!v.active) continue
      val ch = channels[v.channel]
      val bendSemis = ch.pitchBendSemis
      val zone = v.zone

      if (zone != null && sfSamples != null) {
        val ratio = (2.0.pow((v.pitchSemisOffset + bendSemis) / 12.0)) * (zone.sampleRate.toDouble() / SAMPLE_RATE)
        val endBound = zone.sampleEnd - 1
        for (i in 0 until frames) {
          val env = stepEnvelope(v)
          if (!v.active) break

          val idx0 = v.samplePos.toInt()
          if (idx0 >= endBound) {
            if (zone.loopEnabled) {
              val loopLen = (zone.loopEnd - zone.loopStart).coerceAtLeast(1)
              v.samplePos = zone.loopStart + ((v.samplePos - zone.loopStart) % loopLen)
            } else {
              v.active = false
              break
            }
          }

          val curIdx = v.samplePos.toInt().coerceIn(zone.sampleStart, endBound)
          val nextIdx = if (curIdx + 1 <= endBound) curIdx + 1 else if (zone.loopEnabled) zone.loopStart else curIdx
          val frac = (v.samplePos - curIdx).toFloat().coerceIn(0f, 1f)
          val s0 = sfSamples[curIdx] / 32768f
          val s1 = sfSamples[nextIdx] / 32768f
          val sample = (s0 + (s1 - s0) * frac) * env * v.noteGain
          outL[i] += sample * v.leftGain
          outR[i] += sample * v.rightGain

          v.samplePos += ratio
          if (zone.loopEnabled && v.samplePos >= zone.loopEnd) {
            val loopLen = (zone.loopEnd - zone.loopStart).coerceAtLeast(1)
            v.samplePos = zone.loopStart + ((v.samplePos - zone.loopStart) % loopLen)
          }
        }
      } else {
        val bendRatio = if (v.family == SynthFamily.PERCUSSION) 1.0 else 2.0.pow(bendSemis / 12.0)
        val baseInc = (v.baseFreqHz * bendRatio) / SAMPLE_RATE
        for (i in 0 until frames) {
          val env = stepEnvelope(v)
          if (!v.active) break

          val raw = renderBuiltInSample(v, baseInc)
          val sample = raw * env * v.noteGain
          outL[i] += sample * v.leftGain
          outR[i] += sample * v.rightGain
        }
      }
    }
  }

  private fun renderBuiltInSample(v: Voice, phaseInc: Double): Float {
    if (v.family == SynthFamily.PERCUSSION) {
      v.noiseState = v.noiseState * 1664525 + 1013904223
      val noise = ((v.noiseState ushr 16) / 32768f) - 1f
      return when (v.note) {
        35, 36 -> {
          v.drumFreq = (v.drumFreq * 0.9968).coerceAtLeast(46.0)
          v.phase = (v.phase + v.drumFreq / SAMPLE_RATE) % 1.0
          sin(2.0 * PI * v.phase).toFloat() * 1.15f + noise * 0.08f
        }
        38, 40 -> {
          v.drumFreq = (v.drumFreq * 0.9985).coerceAtLeast(135.0)
          v.phase = (v.phase + v.drumFreq / SAMPLE_RATE) % 1.0
          sin(2.0 * PI * v.phase).toFloat() * 0.42f + noise * 0.65f
        }
        42, 44, 46, 49, 51, 57 -> noise * 0.55f
        else -> {
          v.drumFreq = (v.drumFreq * 0.9982).coerceAtLeast(65.0)
          v.phase = (v.phase + v.drumFreq / SAMPLE_RATE) % 1.0
          sin(2.0 * PI * v.phase).toFloat() * 0.78f + noise * 0.22f
        }
      }
    }

    v.phase = (v.phase + phaseInc) % 1.0
    val p = v.phase
    val twoPi = 2.0 * PI * p
    return when (v.family) {
      SynthFamily.PIANO -> {
        (0.65 * sin(twoPi) + 0.26 * sin(twoPi * 2.0) + 0.11 * sin(twoPi * 3.0) + 0.05 * sin(twoPi * 4.0)).toFloat()
      }
      SynthFamily.ORGAN -> {
        (0.55 * sin(twoPi) + 0.30 * sin(twoPi * 2.0) + 0.18 * sin(twoPi * 3.0) + 0.10 * sin(twoPi * 4.0)).toFloat()
      }
      SynthFamily.GUITAR_BASS -> {
        val tri = 1.0 - 4.0 * kotlin.math.abs(p - 0.5)
        (0.58 * sin(twoPi) + 0.32 * tri + 0.14 * sin(twoPi * 2.0)).toFloat()
      }
      SynthFamily.STRINGS_PAD -> {
        val saw = 2.0 * p - 1.0
        val detuned = sin(twoPi * 1.003)
        (0.45 * saw + 0.40 * sin(twoPi) + 0.20 * detuned).toFloat()
      }
      SynthFamily.BRASS_PIPE -> {
        val saw = 2.0 * p - 1.0
        (0.52 * sin(twoPi) + 0.38 * saw + 0.12 * cos(twoPi * 3.0)).toFloat()
      }
      SynthFamily.LEAD, SynthFamily.PERCUSSION -> {
        val sq = if (p < 0.5) 0.65f else -0.65f
        (0.55f * sin(twoPi).toFloat() + 0.35f * sq)
      }
    }
  }

  private fun stepEnvelope(v: Voice): Float {
    when (v.envStage) {
      EnvStage.ATTACK -> {
        v.envLevel += v.attackStep
        if (v.envLevel >= 1f) {
          v.envLevel = 1f
          v.envStage = EnvStage.DECAY
        }
      }
      EnvStage.DECAY -> {
        v.envLevel *= v.decayFactor
        if (v.envLevel <= v.sustainLevel) {
          v.envLevel = v.sustainLevel
          v.envStage = if (v.family == SynthFamily.PERCUSSION && v.zone == null) EnvStage.RELEASE else EnvStage.SUSTAIN
        }
      }
      EnvStage.SUSTAIN -> Unit
      EnvStage.RELEASE -> {
        v.envLevel *= v.releaseFactor
        if (v.envLevel <= 0.002f) {
          v.envLevel = 0f
          v.envStage = EnvStage.DEAD
          v.active = false
        }
      }
      EnvStage.DEAD -> {
        v.active = false
        v.envLevel = 0f
      }
    }
    return v.envLevel
  }

  companion object {
    private const val SAMPLE_RATE = 44_100
    private const val BLOCK_FRAMES = 512
    private const val MAX_VOICES = 48
  }
}
