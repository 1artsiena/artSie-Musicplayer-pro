package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

object VoiceChimePlayer {

  enum class Tone {
    WAKE,
    SUCCESS,
    NOT_FOUND
  }

  private const val SAMPLE_RATE = 22050

  fun play(tone: Tone) {
    thread(isDaemon = true, name = "artc-chime") {
      runCatching {
        val pcm = when (tone) {
          Tone.WAKE -> synthesizeNotes(
            floatArrayOf(587.33f, 880.0f),
            intArrayOf(75, 110),
            peakGain = 0.22f
          )
          Tone.SUCCESS -> synthesizeNotes(
            floatArrayOf(659.25f, 987.77f),
            intArrayOf(70, 125),
            peakGain = 0.20f
          )
          Tone.NOT_FOUND -> synthesizeNotes(
            floatArrayOf(415.30f, 329.63f),
            intArrayOf(85, 130),
            peakGain = 0.18f
          )
        }

        val attrs = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

        val format = AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build()

        val track = AudioTrack.Builder()
          .setAudioAttributes(attrs)
          .setAudioFormat(format)
          .setBufferSizeInBytes(pcm.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        val totalMs = (pcm.size * 1000L) / SAMPLE_RATE
        Thread.sleep(totalMs + 40L)
        track.stop()
        track.release()
      }
    }
  }

  private fun synthesizeNotes(
    frequenciesHz: FloatArray,
    durationsMs: IntArray,
    peakGain: Float
  ): ShortArray {
    val gapSamples = (SAMPLE_RATE * 18) / 1000
    val sampleCounts = IntArray(frequenciesHz.size) { idx ->
      (SAMPLE_RATE * durationsMs[idx]) / 1000
    }
    val totalSamples = sampleCounts.sum() + gapSamples * (frequenciesHz.size - 1).coerceAtLeast(0)
    val buffer = ShortArray(totalSamples)

    var cursor = 0
    for (n in frequenciesHz.indices) {
      val count = sampleCounts[n]
      val freq = frequenciesHz[n]
      val attack = (count * 0.14f).coerceAtLeast(1f)
      val release = (count * 0.45f).coerceAtLeast(1f)
      for (i in 0 until count) {
        val env = when {
          i < attack -> i / attack
          i > count - release -> ((count - i) / release).coerceIn(0f, 1f)
          else -> 1f
        }
        val phase = 2.0 * PI * freq * i / SAMPLE_RATE
        val sample = (sin(phase) * env * peakGain * Short.MAX_VALUE).toInt()
          .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        buffer[cursor++] = sample.toShort()
      }
      if (n < frequenciesHz.lastIndex) {
        cursor += gapSamples
      }
    }
    return buffer
  }
}
