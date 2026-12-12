package com.example.util

import com.example.model.Track
import kotlin.math.abs

object LyricsOffsetMath {
  const val MIN_OFFSET_MS = -10_000L
  const val MAX_OFFSET_MS = 10_000L

  fun clampOffsetMs(offsetMs: Long): Long =
    offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)

  fun applyOffsetSec(rawPlaybackSec: Float, offsetMs: Long): Float =
    (rawPlaybackSec + offsetMs / 1000f).coerceAtLeast(0f)

  fun computeLineSeekTargetMs(lineTimeSec: Float, offsetMs: Long): Long =
    ((lineTimeSec * 1000f) - offsetMs).toLong().coerceAtLeast(0L)

  fun formatOffsetShort(offsetMs: Long): String {
    if (offsetMs == 0L) return "0.0s"
    val sign = if (offsetMs > 0L) "+" else "-"
    val tenths = (abs(offsetMs) / 100L)
    val whole = tenths / 10L
    val frac = tenths % 10L
    return "$sign$whole.${frac}s"
  }

  fun filterTracksForSubFilter(
    tracks: List<Track>,
    type: String,
    value: String
  ): List<Track> = when (type) {
    "album" -> tracks.filter {
      it.album.ifBlank { "Unknown Album" }.equals(value, ignoreCase = true)
    }
    "artist" -> tracks.filter {
      it.artist.ifBlank { "Unknown Artist" }.equals(value, ignoreCase = true)
    }
    else -> emptyList()
  }
}
