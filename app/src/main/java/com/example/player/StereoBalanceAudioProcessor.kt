package com.example.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Real-time stereo L/R balance processor inserted into DefaultAudioSink's processor chain.
 * Supports stereo 16-bit PCM and 32-bit float PCM and acts as zero-overhead pass-through when
 * balance == 0f or Bit-Perfect bypass is active.
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

  @Volatile private var balance: Float = 0f
  @Volatile private var bypass: Boolean = false
  private var activeMode: Int = MODE_PASSTHROUGH

  fun setBalance(value: Float) {
    balance = value.coerceIn(-1f, 1f)
  }

  fun setBypass(disabled: Boolean) {
    bypass = disabled
  }

  override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    activeMode = when {
      inputAudioFormat.channelCount != 2 -> MODE_PASSTHROUGH
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT -> MODE_PCM_16
      inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT -> MODE_PCM_FLOAT
      else -> MODE_PASSTHROUGH
    }
    return if (activeMode == MODE_PASSTHROUGH) {
      AudioProcessor.AudioFormat.NOT_SET
    } else {
      inputAudioFormat
    }
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val pos = inputBuffer.position()
    val limit = inputBuffer.limit()
    val remaining = limit - pos
    if (remaining <= 0) return

    val currentBalance = balance
    val isNeutral = bypass || abs(currentBalance) < 0.005f
    val out = replaceOutputBuffer(remaining)
    if (isNeutral || activeMode == MODE_PASSTHROUGH) {
      out.put(inputBuffer)
      out.flip()
      return
    }

    val (leftGain, rightGain) = computeChannelGains(currentBalance)
    when (activeMode) {
      MODE_PCM_16 -> {
        var cursor = pos
        while (cursor + 3 < limit) {
          val lLow = inputBuffer.get(cursor).toInt() and 0xFF
          val lHigh = inputBuffer.get(cursor + 1).toInt()
          val leftSample = (lHigh shl 8) or lLow

          val rLow = inputBuffer.get(cursor + 2).toInt() and 0xFF
          val rHigh = inputBuffer.get(cursor + 3).toInt()
          val rightSample = (rHigh shl 8) or rLow

          val scaledL = (leftSample * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
          val scaledR = (rightSample * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

          out.put((scaledL and 0xFF).toByte())
          out.put(((scaledL shr 8) and 0xFF).toByte())
          out.put((scaledR and 0xFF).toByte())
          out.put(((scaledR shr 8) and 0xFF).toByte())
          cursor += 4
        }
        while (cursor < limit) {
          out.put(inputBuffer.get(cursor))
          cursor++
        }
        inputBuffer.position(limit)
      }

      MODE_PCM_FLOAT -> {
        var cursor = pos
        while (cursor + 7 < limit) {
          val left = java.lang.Float.intBitsToFloat(readIntLittleEndian(inputBuffer, cursor))
          val right = java.lang.Float.intBitsToFloat(readIntLittleEndian(inputBuffer, cursor + 4))
          val scaledL = (left * leftGain).coerceIn(-1f, 1f)
          val scaledR = (right * rightGain).coerceIn(-1f, 1f)
          writeIntLittleEndian(out, java.lang.Float.floatToRawIntBits(scaledL))
          writeIntLittleEndian(out, java.lang.Float.floatToRawIntBits(scaledR))
          cursor += 8
        }
        while (cursor < limit) {
          out.put(inputBuffer.get(cursor))
          cursor++
        }
        inputBuffer.position(limit)
      }

      else -> {
        out.put(inputBuffer)
      }
    }
    out.flip()
  }

  override fun onReset() {
    activeMode = MODE_PASSTHROUGH
  }

  private fun readIntLittleEndian(buf: ByteBuffer, index: Int): Int {
    val b0 = buf.get(index).toInt() and 0xFF
    val b1 = (buf.get(index + 1).toInt() and 0xFF) shl 8
    val b2 = (buf.get(index + 2).toInt() and 0xFF) shl 16
    val b3 = (buf.get(index + 3).toInt() and 0xFF) shl 24
    return b0 or b1 or b2 or b3
  }

  private fun writeIntLittleEndian(buf: ByteBuffer, value: Int) {
    buf.put((value and 0xFF).toByte())
    buf.put(((value shr 8) and 0xFF).toByte())
    buf.put(((value shr 16) and 0xFF).toByte())
    buf.put(((value shr 24) and 0xFF).toByte())
  }

  companion object {
    private const val MODE_PASSTHROUGH = 0
    private const val MODE_PCM_16 = 1
    private const val MODE_PCM_FLOAT = 2

    fun computeChannelGains(balance: Float): Pair<Float, Float> {
      val b = balance.coerceIn(-1f, 1f)
      val left = if (b > 0f) (1f - b).coerceIn(0f, 1f) else 1f
      val right = if (b < 0f) (1f + b).coerceIn(0f, 1f) else 1f
      return left to right
    }
  }
}
