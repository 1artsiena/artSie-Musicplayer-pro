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
    val theme = ThemeConfig()
    assertEquals(VoiceListeningMode.OFF, ui.mode)
    assertFalse(settings.talkBackEnabled)
    assertFalse(settings.talkBackAnnounceTracks)
    assertFalse(settings.visualizer.enabled)
    assertFalse(theme.glassEnabled)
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
}
