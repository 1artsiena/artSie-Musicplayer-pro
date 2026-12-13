package com.example.util

/**
 * Coordinates auto-pausing active playback while an online lyrics search is running for the
 * current track, and automatically resuming playback as soon as the search finishes.
 */
class LyricsSearchPlaybackCoordinator {

  enum class Action {
    NONE,
    PAUSE,
    RESUME
  }

  private var pausedForSearchSig: String? = null
  private var manualOverrideSig: String? = null

  fun onSearchStateChanged(
    trackSignature: String?,
    isAutoSearching: Boolean,
    isPlaybackActiveOrPending: Boolean
  ): Action {
    if (trackSignature.isNullOrBlank()) {
      pausedForSearchSig = null
      manualOverrideSig = null
      return Action.NONE
    }

    if (manualOverrideSig != null && manualOverrideSig != trackSignature) {
      manualOverrideSig = null
    }
    if (pausedForSearchSig != null && pausedForSearchSig != trackSignature) {
      pausedForSearchSig = null
    }

    return if (isAutoSearching) {
      if (pausedForSearchSig != trackSignature &&
        manualOverrideSig != trackSignature &&
        isPlaybackActiveOrPending
      ) {
        pausedForSearchSig = trackSignature
        Action.PAUSE
      } else {
        Action.NONE
      }
    } else {
      if (pausedForSearchSig == trackSignature) {
        pausedForSearchSig = null
        Action.RESUME
      } else {
        Action.NONE
      }
    }
  }

  fun onManualTogglePlay(trackSignature: String?, currentlyPaused: Boolean) {
    if (trackSignature.isNullOrBlank()) return
    if (currentlyPaused && pausedForSearchSig == trackSignature) {
      pausedForSearchSig = null
      manualOverrideSig = trackSignature
    } else if (!currentlyPaused) {
      if (pausedForSearchSig == trackSignature) {
        pausedForSearchSig = null
      }
      manualOverrideSig = null
    }
  }

  fun resetForExplicitTrackSwitch() {
    pausedForSearchSig = null
    manualOverrideSig = null
  }
}
