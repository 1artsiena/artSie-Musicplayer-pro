package com.example.player

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import com.example.model.BitPerfectStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer

internal data class MixerFormatCandidate(
  val index: Int,
  val sampleRateHz: Int,
  val channelCount: Int,
  val encoding: Int,
  val isBitPerfect: Boolean
)

internal fun selectBestBitPerfectCandidate(
  requestedSampleRateHz: Int,
  requestedChannelCount: Int,
  requestedEncoding: Int,
  candidates: List<MixerFormatCandidate>
): MixerFormatCandidate? {
  if (requestedSampleRateHz <= 0 || requestedChannelCount <= 0) return null
  val bitPerfectOnly = candidates.filter {
    it.isBitPerfect &&
      it.sampleRateHz == requestedSampleRateHz &&
      it.channelCount == requestedChannelCount
  }
  if (bitPerfectOnly.isEmpty()) return null

  bitPerfectOnly.firstOrNull { it.encoding == requestedEncoding }?.let { return it }

  return when (requestedEncoding) {
    AudioFormat.ENCODING_PCM_16BIT -> {
      bitPerfectOnly.firstOrNull { it.encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED }
        ?: bitPerfectOnly.firstOrNull { it.encoding == AudioFormat.ENCODING_PCM_32BIT }
    }
    AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
      bitPerfectOnly.firstOrNull { it.encoding == AudioFormat.ENCODING_PCM_32BIT }
    }
    else -> null
  }
}

internal fun pcmEncodingBitDepthLabel(encoding: Int): String = when (encoding) {
  AudioFormat.ENCODING_PCM_8BIT -> "8-bit"
  AudioFormat.ENCODING_PCM_16BIT -> "16-bit"
  AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
  AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
  AudioFormat.ENCODING_PCM_FLOAT -> "32-bit Float"
  else -> ""
}

internal fun computeBitPerfectStatus(
  preferenceEnabled: Boolean,
  isOsSupported: Boolean,
  isMidiActive: Boolean,
  usbDeviceConnected: Boolean,
  usbDeviceName: String,
  systemConfirmedBitPerfect: Boolean,
  negotiatedSampleRateHz: Int,
  negotiatedEncoding: Int,
  negotiatedChannelCount: Int,
  hasTrackConfigured: Boolean,
  fallbackReason: String?
): BitPerfectStatus {
  val active = preferenceEnabled &&
    isOsSupported &&
    !isMidiActive &&
    usbDeviceConnected &&
    systemConfirmedBitPerfect &&
    negotiatedSampleRateHz > 0

  val detail = when {
    !isOsSupported -> "Requires Android 14 or higher & a compatible USB DAC"
    !preferenceEnabled && usbDeviceConnected -> "Off • USB DAC ready (${usbDeviceName.ifBlank { "USB Audio" }})"
    !preferenceEnabled -> "Off • Standard Android audio mixer"
    isMidiActive -> "Bypassed during MIDI Synth playback"
    !usbDeviceConnected -> "Waiting for a compatible USB DAC connection"
    active -> {
      val chLabel = when (negotiatedChannelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        else -> if (negotiatedChannelCount > 2) "${negotiatedChannelCount}ch" else ""
      }
      val rateLabel = if (negotiatedSampleRateHz > 0) {
        if (negotiatedSampleRateHz % 1000 == 0) "${negotiatedSampleRateHz / 1000} kHz"
        else "${"%.1f".format(negotiatedSampleRateHz / 1000f)} kHz"
      } else ""
      val depthLabel = pcmEncodingBitDepthLabel(negotiatedEncoding)
      listOf(rateLabel, depthLabel, chLabel).filter { it.isNotEmpty() }.joinToString(" • ")
        .ifEmpty { "Direct USB DAC output active" }
    }
    !hasTrackConfigured -> "USB DAC connected • Ready on next audio playback"
    !fallbackReason.isNullOrBlank() -> fallbackReason
    else -> "Using standard mixer (DAC did not confirm Bit-Perfect for this format)"
  }

  return BitPerfectStatus(
    preferenceEnabled = preferenceEnabled,
    isOsSupported = isOsSupported,
    usbDeviceConnected = usbDeviceConnected,
    usbDeviceName = usbDeviceName,
    isBitPerfectActive = active,
    sampleRateHz = if (active) negotiatedSampleRateHz else 0,
    bitDepthLabel = if (active) pcmEncodingBitDepthLabel(negotiatedEncoding) else "",
    channelCount = if (active) negotiatedChannelCount else 0,
    statusDetail = detail
  )
}

/**
 * Coordinates Android 14+ (API 34) Bit-Perfect USB audio mixer negotiation and live hardware telemetry.
 */
class BitPerfectAudioCoordinator private constructor(private val appContext: Context) {

  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val lock = Any()
  private val mediaPlatformAttributes: PlatformAudioAttributes = PlatformAudioAttributes.Builder()
    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

  private val _status = MutableStateFlow(
    BitPerfectStatus(isOsSupported = isBitPerfectOsSupported())
  )
  val status: StateFlow<BitPerfectStatus> = _status.asStateFlow()

  @Volatile private var initialized = false
  @Volatile private var preferenceEnabled = false
  @Volatile private var isMidiActive = false
  @Volatile private var connectedUsbDevice: AudioDeviceInfo? = null
  @Volatile private var lastRequestedSampleRateHz = 0
  @Volatile private var lastRequestedChannelCount = 0
  @Volatile private var lastRequestedEncoding = Format.NO_VALUE
  @Volatile private var negotiatedSampleRateHz = 0
  @Volatile private var negotiatedChannelCount = 0
  @Volatile private var negotiatedEncoding = Format.NO_VALUE
  @Volatile private var systemConfirmedBitPerfect = false
  @Volatile private var fallbackReason: String? = null
  @Volatile private var onRebindRequiredListener: (() -> Unit)? = null

  private val deviceCallback = object : AudioDeviceCallback() {
    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
      val prevId = connectedUsbDevice?.id
      refreshUsbDeviceState()
      val newId = connectedUsbDevice?.id
      if (newId != prevId && preferenceEnabled && !isMidiActive) {
        onRebindRequiredListener?.invoke()
      }
    }

    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
      val prevId = connectedUsbDevice?.id
      refreshUsbDeviceState()
      val newId = connectedUsbDevice?.id
      if (prevId != null && newId != prevId) {
        if (newId == null) {
          clearPreferredMixerInternal()
        } else if (preferenceEnabled && !isMidiActive) {
          onRebindRequiredListener?.invoke()
        }
      }
    }
  }

  private var preferredListener: Any? = null

  fun initialize() {
    synchronized(lock) {
      if (initialized) return
      initialized = true
      audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        registerPreferredMixerListenerApi34()
      }
      refreshUsbDeviceState()
    }
  }

  fun setOnRebindRequiredListener(listener: (() -> Unit)?) {
    onRebindRequiredListener = listener
  }

  fun setPreferenceEnabled(enabled: Boolean) {
    val changed: Boolean
    synchronized(lock) {
      changed = preferenceEnabled != enabled
      preferenceEnabled = enabled
      if (!enabled) {
        clearPreferredMixerInternal()
      } else {
        refreshUsbDeviceStateLocked()
      }
      publishStatusLocked()
    }
    if (changed && !isMidiActive && connectedUsbDevice != null && isBitPerfectOsSupported()) {
      onRebindRequiredListener?.invoke()
    }
  }

  fun setMidiPlaybackActive(active: Boolean) {
    val changed: Boolean
    synchronized(lock) {
      changed = isMidiActive != active
      isMidiActive = active
      if (active) {
        clearPreferredMixerInternal()
      } else {
        refreshUsbDeviceStateLocked()
      }
      publishStatusLocked()
    }
    if (changed && preferenceEnabled && connectedUsbDevice != null && isBitPerfectOsSupported()) {
      onRebindRequiredListener?.invoke()
    }
  }

  /**
   * Resolves the PCM encoding to pass from [BitPerfectPcmPadProcessor] to [DefaultAudioSink]
   * so that the downstream AudioTrack matches a BIT_PERFECT USB DAC format if lossless widening is needed.
   */
  fun resolveTargetEncodingForAudioProcessor(
    sampleRateHz: Int,
    channelCount: Int,
    inputEncoding: Int
  ): Int {
    synchronized(lock) {
      if (!preferenceEnabled || isMidiActive || !isBitPerfectOsSupported()) return inputEncoding
      val usb = refreshUsbDeviceStateLocked() ?: return inputEncoding
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return inputEncoding
      val matched = findMatchingBitPerfectMixerApi34(usb, sampleRateHz, channelCount, inputEncoding)
        ?: return inputEncoding
      return matched.second.encoding
    }
  }

  /**
   * Called right before ExoPlayer's DefaultAudioSink creates/configures its AudioTrack.
   */
  fun preparePreferredMixerForStream(
    sampleRateHz: Int,
    channelCount: Int,
    encoding: Int
  ) {
    synchronized(lock) {
      lastRequestedSampleRateHz = sampleRateHz
      lastRequestedChannelCount = channelCount
      lastRequestedEncoding = encoding
      fallbackReason = null

      val usb = refreshUsbDeviceStateLocked()
      if (!preferenceEnabled || isMidiActive || !isBitPerfectOsSupported() || usb == null) {
        clearPreferredMixerInternal()
        publishStatusLocked()
        return
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        applyPreferredMixerApi34Locked(usb, sampleRateHz, channelCount, encoding)
      }
      publishStatusLocked()
    }
  }

  fun clearActiveStreamNegotiation() {
    synchronized(lock) {
      lastRequestedSampleRateHz = 0
      lastRequestedChannelCount = 0
      lastRequestedEncoding = Format.NO_VALUE
      clearPreferredMixerInternal()
      publishStatusLocked()
    }
  }

  fun refreshUsbDeviceState() {
    synchronized(lock) {
      refreshUsbDeviceStateLocked()
      publishStatusLocked()
    }
  }

  private fun refreshUsbDeviceStateLocked(): AudioDeviceInfo? {
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val usb = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE }
      ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
    connectedUsbDevice = usb
    if (usb == null) {
      systemConfirmedBitPerfect = false
      negotiatedSampleRateHz = 0
      negotiatedChannelCount = 0
      negotiatedEncoding = Format.NO_VALUE
    }
    return usb
  }

  private fun clearPreferredMixerInternal() {
    val usb = connectedUsbDevice
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && usb != null) {
      runCatching {
        audioManager.clearPreferredMixerAttributes(mediaPlatformAttributes, usb)
      }
    }
    systemConfirmedBitPerfect = false
    negotiatedSampleRateHz = 0
    negotiatedChannelCount = 0
    negotiatedEncoding = Format.NO_VALUE
  }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private fun registerPreferredMixerListenerApi34() {
    val listener = AudioManager.OnPreferredMixerAttributesChangedListener { attributes, device, mixerAttributes ->
      if (attributes.usage != PlatformAudioAttributes.USAGE_MEDIA) return@OnPreferredMixerAttributesChangedListener
      synchronized(lock) {
        val currentUsb = connectedUsbDevice
        if (currentUsb == null || device.id != currentUsb.id) return@synchronized
        val isBp = mixerAttributes?.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        systemConfirmedBitPerfect = isBp && preferenceEnabled && !isMidiActive
        if (systemConfirmedBitPerfect && mixerAttributes != null) {
          val fmt = mixerAttributes.format
          negotiatedSampleRateHz = fmt.sampleRate
          negotiatedChannelCount = fmt.channelCount
          negotiatedEncoding = fmt.encoding
          fallbackReason = null
        } else if (!isBp) {
          negotiatedSampleRateHz = 0
          negotiatedChannelCount = 0
          negotiatedEncoding = Format.NO_VALUE
        }
        publishStatusLocked()
      }
    }
    preferredListener = listener
    runCatching {
      audioManager.addOnPreferredMixerAttributesChangedListener(
        ContextCompat.getMainExecutor(appContext),
        listener
      )
    }
  }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private fun findMatchingBitPerfectMixerApi34(
    usb: AudioDeviceInfo,
    sampleRateHz: Int,
    channelCount: Int,
    encoding: Int
  ): Pair<AudioMixerAttributes, MixerFormatCandidate>? {
    val supported = runCatching { audioManager.getSupportedMixerAttributes(usb) }.getOrNull().orEmpty()
    if (supported.isEmpty()) return null
    val candidates = supported.mapIndexedNotNull { idx, attr ->
      val fmt = attr.format
      MixerFormatCandidate(
        index = idx,
        sampleRateHz = fmt.sampleRate,
        channelCount = fmt.channelCount,
        encoding = fmt.encoding,
        isBitPerfect = attr.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
      )
    }
    val chosen = selectBestBitPerfectCandidate(sampleRateHz, channelCount, encoding, candidates) ?: return null
    return supported[chosen.index] to chosen
  }

  @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  private fun applyPreferredMixerApi34Locked(
    usb: AudioDeviceInfo,
    sampleRateHz: Int,
    channelCount: Int,
    encoding: Int
  ) {
    val supported = runCatching { audioManager.getSupportedMixerAttributes(usb) }.getOrNull().orEmpty()
    if (supported.isEmpty()) {
      clearPreferredMixerInternal()
      fallbackReason = "This USB DAC does not advertise Bit-Perfect mixer modes on this device"
      return
    }
    val match = findMatchingBitPerfectMixerApi34(usb, sampleRateHz, channelCount, encoding)
    if (match == null) {
      clearPreferredMixerInternal()
      val rateStr = if (sampleRateHz > 0) "${sampleRateHz} Hz" else "track format"
      fallbackReason = "USB DAC does not support Bit-Perfect at $rateStr (${pcmEncodingBitDepthLabel(encoding).ifEmpty { "PCM" }})"
      return
    }

    val (mixerAttr, chosen) = match
    val applied = runCatching {
      audioManager.setPreferredMixerAttributes(mediaPlatformAttributes, usb, mixerAttr)
    }.getOrDefault(false)

    if (applied) {
      systemConfirmedBitPerfect = true
      negotiatedSampleRateHz = chosen.sampleRateHz
      negotiatedChannelCount = chosen.channelCount
      negotiatedEncoding = chosen.encoding
      fallbackReason = null
    } else {
      systemConfirmedBitPerfect = false
      negotiatedSampleRateHz = 0
      negotiatedChannelCount = 0
      negotiatedEncoding = Format.NO_VALUE
      fallbackReason = "System audio service declined Bit-Perfect mixer for this stream"
    }
  }

  private fun publishStatusLocked() {
    val usb = connectedUsbDevice
    val usbName = usb?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
      ?: if (usb != null) "USB Audio DAC" else ""
    _status.value = computeBitPerfectStatus(
      preferenceEnabled = preferenceEnabled,
      isOsSupported = isBitPerfectOsSupported(),
      isMidiActive = isMidiActive,
      usbDeviceConnected = usb != null,
      usbDeviceName = usbName,
      systemConfirmedBitPerfect = systemConfirmedBitPerfect,
      negotiatedSampleRateHz = negotiatedSampleRateHz,
      negotiatedEncoding = negotiatedEncoding,
      negotiatedChannelCount = negotiatedChannelCount,
      hasTrackConfigured = lastRequestedSampleRateHz > 0,
      fallbackReason = fallbackReason
    )
  }

  companion object {
    @Volatile private var instance: BitPerfectAudioCoordinator? = null

    fun isBitPerfectOsSupported(): Boolean =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    fun getInstance(context: Context): BitPerfectAudioCoordinator {
      return instance ?: synchronized(this) {
        instance ?: BitPerfectAudioCoordinator(context.applicationContext).also {
          instance = it
        }
      }
    }
  }
}

/**
 * Lossless integer zero-padding processor used ONLY when Bit-Perfect mode is enabled and the connected
 * USB DAC exclusively advertises 24-bit or 32-bit PCM for the track's exact sample rate.
 * Passes audio untouched (NOT_SET) in all other situations.
 */
@UnstableApi
class BitPerfectPcmPadProcessor(
  private val coordinator: BitPerfectAudioCoordinator
) : BaseAudioProcessor() {

  private var conversionMode: Int = MODE_NONE

  override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    conversionMode = MODE_NONE
    val targetEncoding = coordinator.resolveTargetEncodingForAudioProcessor(
      sampleRateHz = inputAudioFormat.sampleRate,
      channelCount = inputAudioFormat.channelCount,
      inputEncoding = inputAudioFormat.encoding
    )
    if (targetEncoding == inputAudioFormat.encoding) {
      return AudioProcessor.AudioFormat.NOT_SET
    }

    conversionMode = when {
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && targetEncoding == C.ENCODING_PCM_24BIT -> MODE_16_TO_24
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && targetEncoding == C.ENCODING_PCM_32BIT -> MODE_16_TO_32
      inputAudioFormat.encoding == C.ENCODING_PCM_24BIT && targetEncoding == C.ENCODING_PCM_32BIT -> MODE_24_TO_32
      else -> MODE_NONE
    }
    if (conversionMode == MODE_NONE) {
      return AudioProcessor.AudioFormat.NOT_SET
    }
    return AudioProcessor.AudioFormat(
      inputAudioFormat.sampleRate,
      inputAudioFormat.channelCount,
      targetEncoding
    )
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    var pos = inputBuffer.position()
    val limit = inputBuffer.limit()
    val remaining = limit - pos
    if (remaining <= 0) return

    val outBytes = when (conversionMode) {
      MODE_16_TO_24 -> (remaining / 2) * 3
      MODE_16_TO_32 -> remaining * 2
      MODE_24_TO_32 -> (remaining / 3) * 4
      else -> remaining
    }
    val out = replaceOutputBuffer(outBytes)

    when (conversionMode) {
      MODE_16_TO_24 -> {
        while (pos + 1 < limit) {
          out.put(0x00)
          out.put(inputBuffer.get(pos))
          out.put(inputBuffer.get(pos + 1))
          pos += 2
        }
      }
      MODE_16_TO_32 -> {
        while (pos + 1 < limit) {
          out.put(0x00)
          out.put(0x00)
          out.put(inputBuffer.get(pos))
          out.put(inputBuffer.get(pos + 1))
          pos += 2
        }
      }
      MODE_24_TO_32 -> {
        while (pos + 2 < limit) {
          out.put(0x00)
          out.put(inputBuffer.get(pos))
          out.put(inputBuffer.get(pos + 1))
          out.put(inputBuffer.get(pos + 2))
          pos += 3
        }
      }
      else -> {
        out.put(inputBuffer)
      }
    }
    inputBuffer.position(limit)
    out.flip()
  }

  override fun onReset() {
    conversionMode = MODE_NONE
  }

  private companion object {
    const val MODE_NONE = 0
    const val MODE_16_TO_24 = 1
    const val MODE_16_TO_32 = 2
    const val MODE_24_TO_32 = 3
  }
}

/**
 * Delegates all playback sink operations to ExoPlayer's [AudioSink] while configuring Android 14+
 * Bit-Perfect USB mixer attributes synchronously right before AudioTrack allocation.
 */
@UnstableApi
class BitPerfectAwareAudioSink(
  private val delegate: AudioSink,
  private val coordinator: BitPerfectAudioCoordinator
) : AudioSink by delegate {

  override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
    val targetEncoding = coordinator.resolveTargetEncodingForAudioProcessor(
      sampleRateHz = inputFormat.sampleRate,
      channelCount = inputFormat.channelCount,
      inputEncoding = inputFormat.pcmEncoding
    )
    coordinator.preparePreferredMixerForStream(
      sampleRateHz = inputFormat.sampleRate,
      channelCount = inputFormat.channelCount,
      encoding = targetEncoding
    )
    delegate.configure(inputFormat, specifiedBufferSize, outputChannels)
  }

  override fun release() {
    coordinator.clearActiveStreamNegotiation()
    delegate.release()
  }
}
