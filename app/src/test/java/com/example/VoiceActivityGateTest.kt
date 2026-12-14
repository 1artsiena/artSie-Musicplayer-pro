package com.example

import android.media.AudioManager
import com.example.model.AppSettings
import com.example.model.ThemeConfig
import com.example.voice.RecognitionAudioFocusPolicy
import com.example.voice.VoiceListeningMode
import com.example.voice.VoiceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VoiceActivityGateTest {

  @Test
  fun voiceAndVisualDefaultsStartOff() {
    val ui = VoiceUiState()
    val settings = AppSettings()
    assertEquals(VoiceListeningMode.OFF, ui.mode)
    assertFalse(settings.talkBackEnabled)
    assertFalse(settings.talkBackAnnounceTracks)
    assertEquals(setOf(VoiceListeningMode.OFF, VoiceListeningMode.ONE_SHOT), VoiceListeningMode.entries.toSet())
  }

  @Test
  fun recognitionAudioFocusNeverRequestsFocusFromOtherApps() {
    assertEquals(
      AudioManager.AUDIOFOCUS_NONE,
      RecognitionAudioFocusPolicy.FOCUS_GAIN_TYPE
    )
    assertFalse(
      "Off mode must not request audio focus",
      RecognitionAudioFocusPolicy.shouldRequestAudioFocus(
        mode = VoiceListeningMode.OFF,
        isListeningSessionActive = false
      )
    )
    assertFalse(
      "One-shot command window must not request audio focus from other apps",
      RecognitionAudioFocusPolicy.shouldRequestAudioFocus(
        mode = VoiceListeningMode.ONE_SHOT,
        isListeningSessionActive = true
      )
    )
  }

  @Test
  fun defaultThemeIsDeepSpace() {
    val defaultTheme = ThemeConfig()
    assertEquals("Deep Space", defaultTheme.name)
    assertEquals(0xFF090A0FL, defaultTheme.bgHex)
    assertEquals(0xFF131622L, defaultTheme.cardHex)
    assertEquals(0xFFE2E8F0L, defaultTheme.textHex)
    assertEquals(0xFF818CF8L, defaultTheme.accentHex)
    assertEquals(0xFF34D399L, defaultTheme.tealHex)
  }
}
