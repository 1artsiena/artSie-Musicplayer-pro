package com.example

import android.media.AudioFormat
import com.example.model.BitPerfectStatus
import com.example.player.MixerFormatCandidate
import com.example.player.computeBitPerfectStatus
import com.example.player.pcmEncodingBitDepthLabel
import com.example.player.selectBestBitPerfectCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BitPerfectAudioTest {

  @Test
  fun selectBestBitPerfectCandidate_prefersExactRateChannelsAndEncoding() {
    val candidates = listOf(
      MixerFormatCandidate(0, 48000, 2, AudioFormat.ENCODING_PCM_16BIT, isBitPerfect = false),
      MixerFormatCandidate(1, 96000, 2, AudioFormat.ENCODING_PCM_24BIT_PACKED, isBitPerfect = true),
      MixerFormatCandidate(2, 96000, 2, AudioFormat.ENCODING_PCM_32BIT, isBitPerfect = true),
      MixerFormatCandidate(3, 44100, 2, AudioFormat.ENCODING_PCM_16BIT, isBitPerfect = true)
    )

    val exact96k24 = selectBestBitPerfectCandidate(
      requestedSampleRateHz = 96000,
      requestedChannelCount = 2,
      requestedEncoding = AudioFormat.ENCODING_PCM_24BIT_PACKED,
      candidates = candidates
    )
    assertNotNull(exact96k24)
    assertEquals(1, exact96k24?.index)

    val exact44k16 = selectBestBitPerfectCandidate(
      requestedSampleRateHz = 44100,
      requestedChannelCount = 2,
      requestedEncoding = AudioFormat.ENCODING_PCM_16BIT,
      candidates = candidates
    )
    assertNotNull(exact44k16)
    assertEquals(3, exact44k16?.index)
  }

  @Test
  fun selectBestBitPerfectCandidate_allowsLosslessZeroPadWideningWhenDacRequiresHigherBitDepth() {
    val dac24Only = listOf(
      MixerFormatCandidate(0, 48000, 2, AudioFormat.ENCODING_PCM_24BIT_PACKED, isBitPerfect = true),
      MixerFormatCandidate(1, 48000, 2, AudioFormat.ENCODING_PCM_32BIT, isBitPerfect = true)
    )

    val matched16To24 = selectBestBitPerfectCandidate(
      requestedSampleRateHz = 48000,
      requestedChannelCount = 2,
      requestedEncoding = AudioFormat.ENCODING_PCM_16BIT,
      candidates = dac24Only
    )
    assertNotNull(matched16To24)
    assertEquals(AudioFormat.ENCODING_PCM_24BIT_PACKED, matched16To24?.encoding)

    // Never falls back to mismatched sample rate (e.g. 192kHz track on 48kHz DAC)
    val unmatchedRate = selectBestBitPerfectCandidate(
      requestedSampleRateHz = 192000,
      requestedChannelCount = 2,
      requestedEncoding = AudioFormat.ENCODING_PCM_24BIT_PACKED,
      candidates = dac24Only
    )
    assertNull(unmatchedRate)
  }

  @Test
  fun selectBestBitPerfectCandidate_ignoresDefaultNonBitPerfectMixers() {
    val defaultOnly = listOf(
      MixerFormatCandidate(0, 48000, 2, AudioFormat.ENCODING_PCM_16BIT, isBitPerfect = false),
      MixerFormatCandidate(1, 96000, 2, AudioFormat.ENCODING_PCM_24BIT_PACKED, isBitPerfect = false)
    )
    assertNull(
      selectBestBitPerfectCandidate(96000, 2, AudioFormat.ENCODING_PCM_24BIT_PACKED, defaultOnly)
    )
  }

  @Test
  fun computeBitPerfectStatus_reportsActiveFallbackMidiAndUnsupportedStatesAccurately() {
    val active = computeBitPerfectStatus(
      preferenceEnabled = true,
      isOsSupported = true,
      isMidiActive = false,
      usbDeviceConnected = true,
      usbDeviceName = "FiiO KA13",
      systemConfirmedBitPerfect = true,
      negotiatedSampleRateHz = 96000,
      negotiatedEncoding = AudioFormat.ENCODING_PCM_24BIT_PACKED,
      negotiatedChannelCount = 2,
      hasTrackConfigured = true,
      fallbackReason = null
    )
    assertTrue(active.isBitPerfectActive)
    assertEquals("96 kHz • 24-bit • Stereo", active.statusDetail)
    assertEquals("BIT-PERFECT • 96k/24b", active.nowPlayingBadgeText)

    val midiBypass = computeBitPerfectStatus(
      preferenceEnabled = true,
      isOsSupported = true,
      isMidiActive = true,
      usbDeviceConnected = true,
      usbDeviceName = "FiiO KA13",
      systemConfirmedBitPerfect = false,
      negotiatedSampleRateHz = 0,
      negotiatedEncoding = -1,
      negotiatedChannelCount = 0,
      hasTrackConfigured = true,
      fallbackReason = null
    )
    assertFalse(midiBypass.isBitPerfectActive)
    assertEquals("USB • STANDARD", midiBypass.nowPlayingBadgeText)
    assertTrue(midiBypass.statusDetail.contains("MIDI"))

    val unsupportedOs = computeBitPerfectStatus(
      preferenceEnabled = true,
      isOsSupported = false,
      isMidiActive = false,
      usbDeviceConnected = false,
      usbDeviceName = "",
      systemConfirmedBitPerfect = false,
      negotiatedSampleRateHz = 0,
      negotiatedEncoding = -1,
      negotiatedChannelCount = 0,
      hasTrackConfigured = false,
      fallbackReason = null
    )
    assertFalse(unsupportedOs.isBitPerfectActive)
    assertTrue(unsupportedOs.statusDetail.contains("Android 14"))
  }

  @Test
  fun bitDepthAndBadgeFormatting_coversStandardFormats() {
    assertEquals("16-bit", pcmEncodingBitDepthLabel(AudioFormat.ENCODING_PCM_16BIT))
    assertEquals("24-bit", pcmEncodingBitDepthLabel(AudioFormat.ENCODING_PCM_24BIT_PACKED))
    assertEquals("32-bit", pcmEncodingBitDepthLabel(AudioFormat.ENCODING_PCM_32BIT))
    assertEquals("32-bit Float", pcmEncodingBitDepthLabel(AudioFormat.ENCODING_PCM_FLOAT))
    assertEquals(
      "BIT-PERFECT • 44.1k/16b",
      BitPerfectStatus(
        preferenceEnabled = true,
        isOsSupported = true,
        usbDeviceConnected = true,
        isBitPerfectActive = true,
        sampleRateHz = 44100,
        bitDepthLabel = "16-bit",
        channelCount = 2
      ).nowPlayingBadgeText
    )
  }
}
