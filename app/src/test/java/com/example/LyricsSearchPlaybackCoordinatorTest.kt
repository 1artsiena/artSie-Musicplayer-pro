package com.example

import com.example.util.LyricsSearchPlaybackCoordinator
import com.example.util.LyricsSearchPlaybackCoordinator.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsSearchPlaybackCoordinatorTest {

  @Test
  fun pausesActivePlaybackWhenSearchStartsAndResumesWhenDone() {
    val coordinator = LyricsSearchPlaybackCoordinator()

    val startAction = coordinator.onSearchStateChanged(
      trackSignature = "sig_1",
      isAutoSearching = true,
      isPlaybackActiveOrPending = true
    )
    assertEquals(Action.PAUSE, startAction)

    // Repeated emission while still searching should not re-trigger pause
    val stillSearching = coordinator.onSearchStateChanged(
      trackSignature = "sig_1",
      isAutoSearching = true,
      isPlaybackActiveOrPending = false
    )
    assertEquals(Action.NONE, stillSearching)

    // Search finishes -> resumes playback automatically
    val finishAction = coordinator.onSearchStateChanged(
      trackSignature = "sig_1",
      isAutoSearching = false,
      isPlaybackActiveOrPending = false
    )
    assertEquals(Action.RESUME, finishAction)

    // Subsequent idle updates stay NONE
    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_1",
        isAutoSearching = false,
        isPlaybackActiveOrPending = true
      )
    )
  }

  @Test
  fun doesNotPauseOrResumeWhenUserWasAlreadyPaused() {
    val coordinator = LyricsSearchPlaybackCoordinator()

    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_2",
        isAutoSearching = true,
        isPlaybackActiveOrPending = false
      )
    )
    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_2",
        isAutoSearching = false,
        isPlaybackActiveOrPending = false
      )
    )
  }

  @Test
  fun manualPlayDuringSearchClearsAutoPauseAndPreventsDoubleToggle() {
    val coordinator = LyricsSearchPlaybackCoordinator()

    assertEquals(
      Action.PAUSE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_3",
        isAutoSearching = true,
        isPlaybackActiveOrPending = true
      )
    )

    // User manually hits Play while searching
    coordinator.onManualTogglePlay(trackSignature = "sig_3", currentlyPaused = true)

    // Even if searching continues, manualOverride prevents re-pausing
    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_3",
        isAutoSearching = true,
        isPlaybackActiveOrPending = true
      )
    )

    // When search finishes, playback is already running manually -> NONE
    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_3",
        isAutoSearching = false,
        isPlaybackActiveOrPending = true
      )
    )
  }

  @Test
  fun switchingTrackClearsPriorSearchPauseState() {
    val coordinator = LyricsSearchPlaybackCoordinator()

    assertEquals(
      Action.PAUSE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_a",
        isAutoSearching = true,
        isPlaybackActiveOrPending = true
      )
    )

    coordinator.resetForExplicitTrackSwitch()

    // Old track finishing no longer emits RESUME
    assertEquals(
      Action.NONE,
      coordinator.onSearchStateChanged(
        trackSignature = "sig_b",
        isAutoSearching = false,
        isPlaybackActiveOrPending = true
      )
    )
  }
}
