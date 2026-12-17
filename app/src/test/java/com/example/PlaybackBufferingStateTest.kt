package com.example

import androidx.media3.common.Player
import com.example.model.Track
import com.example.model.isRemoteAudio
import com.example.player.computeIsBufferingState
import com.example.player.isRemoteAudioUri
import com.example.player.shouldShowPlayButtonBufferSpinner
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackBufferingStateTest {

  private fun sampleTrack(uriString: String) = Track(
    id = "t1",
    signature = "sig1",
    uriString = uriString,
    fileName = "song.mp3",
    title = "Song",
    artist = "Artist",
    album = "Album",
    genre = "Pop",
    durationMs = 180_000L,
    addedAt = 1L
  )

  @Test
  fun remoteVsOfflineTrackClassification() {
    assertFalse(isRemoteAudioUri("content://media/external/audio/media/42"))
    assertFalse(isRemoteAudioUri("file:///storage/emulated/0/Music/song.flac"))
    assertFalse(isRemoteAudioUri(""))
    assertFalse(sampleTrack("content://media/external/audio/media/42").isRemoteAudio)
    assertFalse(sampleTrack("file:///music/local.mp3").isRemoteAudio)

    assertTrue(isRemoteAudioUri("yt://abc123"))
    assertTrue(isRemoteAudioUri("https://example.com/audio.m4a"))
    assertTrue(sampleTrack("yt://abc123").isRemoteAudio)
    assertTrue(sampleTrack("http://example.com/stream.mp3").isRemoteAudio)
  }

  @Test
  fun computeIsBufferingState_clearsImmediatelyWhenAudioStartsOrReady() {
    // Offline track before audio starts while player reports STATE_BUFFERING
    assertTrue(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = false,
        desiredPlaying = true,
        isRemoteTrack = false,
        hasAudioStarted = false,
        inMidiMode = false
      )
    )

    // As soon as isPlaying becomes true, buffering stops even if playbackState hasn't flipped yet
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = true,
        desiredPlaying = true,
        isRemoteTrack = false,
        hasAudioStarted = true,
        inMidiMode = false
      )
    )

    // As soon as audio has started on an offline/local track, buffering remains false
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = false,
        desiredPlaying = true,
        isRemoteTrack = false,
        hasAudioStarted = true,
        inMidiMode = false
      )
    )

    // STATE_READY clears buffering immediately
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_READY,
        isPlaying = false,
        desiredPlaying = true,
        isRemoteTrack = false,
        hasAudioStarted = false,
        inMidiMode = false
      )
    )

    // Pausing (desiredPlaying = false) or MIDI mode clears buffering immediately
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = false,
        desiredPlaying = false,
        isRemoteTrack = true,
        hasAudioStarted = false,
        inMidiMode = false
      )
    )
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = false,
        desiredPlaying = true,
        isRemoteTrack = false,
        hasAudioStarted = false,
        inMidiMode = true
      )
    )
  }

  @Test
  fun shouldShowPlayButtonBufferSpinner_stopsForOfflineAudioStartAndAllowsRemoteRebuffer() {
    // Offline/local track stops spinning as soon as audio starts (isPlaying, hasAudioStarted, or pos > 0)
    assertFalse(
      shouldShowPlayButtonBufferSpinner(
        isBuffering = true,
        isPlaying = true,
        hasAudioStarted = false,
        currentPositionMs = 0L,
        isLocalOfflineTrack = true
      )
    )
    assertFalse(
      shouldShowPlayButtonBufferSpinner(
        isBuffering = true,
        isPlaying = false,
        hasAudioStarted = true,
        currentPositionMs = 0L,
        isLocalOfflineTrack = true
      )
    )
    assertFalse(
      shouldShowPlayButtonBufferSpinner(
        isBuffering = true,
        isPlaying = false,
        hasAudioStarted = false,
        currentPositionMs = 150L,
        isLocalOfflineTrack = true
      )
    )

    // Remote track still allows mid-song rebuffer spinner when paused for buffering
    assertTrue(
      shouldShowPlayButtonBufferSpinner(
        isBuffering = true,
        isPlaying = false,
        hasAudioStarted = true,
        currentPositionMs = 12_000L,
        isLocalOfflineTrack = false
      )
    )

    // As soon as live PCM audio sound is outputting (isAudioSounding = true), spinner stops immediately
    // even for remote tracks or when MediaController IPC hasn't flipped isPlaying yet
    assertFalse(
      shouldShowPlayButtonBufferSpinner(
        isBuffering = true,
        isPlaying = false,
        hasAudioStarted = false,
        currentPositionMs = 0L,
        isLocalOfflineTrack = false,
        isAudioSounding = true
      )
    )
    assertFalse(
      computeIsBufferingState(
        playbackState = Player.STATE_BUFFERING,
        isPlaying = false,
        desiredPlaying = true,
        isRemoteTrack = true,
        hasAudioStarted = false,
        inMidiMode = false,
        isAudioSounding = true
      )
    )
  }

  @Test
  fun spectrumAudioSink_marksAudioSoundingImmediatelyAndResetsCleanly() {
    com.example.player.SpectrumAudioSink.reset()
    assertFalse(com.example.player.SpectrumAudioSink.isAudioSounding.value)

    com.example.player.SpectrumAudioSink.flush(48_000, 2, androidx.media3.common.C.ENCODING_PCM_24BIT)
    val pcmBuffer = java.nio.ByteBuffer.allocate(64)
    com.example.player.SpectrumAudioSink.handleBuffer(pcmBuffer)
    assertTrue(com.example.player.SpectrumAudioSink.isAudioSounding.value)

    com.example.player.SpectrumAudioSink.clearSoundingSignal()
    assertFalse(com.example.player.SpectrumAudioSink.isAudioSounding.value)

    com.example.player.SpectrumAudioSink.handleBuffer(java.nio.ByteBuffer.allocate(64))
    assertTrue(com.example.player.SpectrumAudioSink.isAudioSounding.value)

    com.example.player.SpectrumAudioSink.reset()
    assertFalse(com.example.player.SpectrumAudioSink.isAudioSounding.value)
  }
}
