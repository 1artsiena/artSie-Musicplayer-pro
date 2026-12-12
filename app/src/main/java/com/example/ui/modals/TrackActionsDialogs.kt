package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AttachedMidi
import com.example.model.LyricLine
import com.example.model.Track
import com.example.player.PlaybackUiState
import com.example.ui.components.CoverArtImage
import com.example.ui.components.PillButton
import com.example.ui.components.formatMillis
import com.example.ui.icons.AppIcons
import com.example.ui.screens.findActiveLyricIndex
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import com.example.util.AudioFileTechInfo
import com.example.util.AudioTechInspector
import com.example.util.LyricsOffsetMath
import com.example.viewmodel.ActiveLyricsSourceMeta
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SongInfoDialog(
  track: Track,
  attachedMidi: AttachedMidi?,
  lyricsMeta: ActiveLyricsSourceMeta,
  lyricsOffsetMs: Long,
  onCopyInfo: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val context = LocalContext.current

  val techInfo by produceState<AudioFileTechInfo?>(
    initialValue = null,
    track.id,
    track.uriString,
    attachedMidi?.filePath
  ) {
    value = AudioTechInspector.inspect(context, track, attachedMidi)
  }

  val sampleRateLabel = techInfo?.let { info ->
    if (info.sampleRateHz > 0) {
      val khz = info.sampleRateHz / 1000.0
      if (info.sampleRateHz % 1000 == 0) "${info.sampleRateHz / 1000} kHz"
      else String.format(Locale.US, "%.1f kHz", khz)
    } else "—"
  } ?: "Inspecting..."

  val bitrateLabel = techInfo?.let { info ->
    if (info.bitrateBps > 0) "${info.bitrateBps / 1000} kbps" else "—"
  } ?: "Inspecting..."

  val channelsLabel = techInfo?.let { info ->
    when (info.channelCount) {
      1 -> "Mono (1 ch)"
      2 -> "Stereo (2 ch)"
      in 3..16 -> "${info.channelCount} channels"
      else -> "—"
    }
  } ?: "Inspecting..."

  val sizeLabel = techInfo?.let { info ->
    formatByteCount(info.fileSizeBytes)
  } ?: "Inspecting..."

  val formatLabel = techInfo?.formatLabel?.ifBlank { "—" } ?: "Inspecting..."
  val codecLabel = techInfo?.codecLabel?.ifBlank { "—" } ?: "Inspecting..."
  val locationLabel = techInfo?.localDisplayPath?.ifBlank { track.uriString } ?: track.uriString
  val durationLabel = if (track.durationMs > 0L) formatMillis(track.durationMs) else "—"
  val lyricsLabel = buildString {
    append(lyricsMeta.sourceLabel.ifBlank { "None" })
    if (lyricsOffsetMs != 0L) {
      append(" (Offset ${LyricsOffsetMath.formatOffsetShort(lyricsOffsetMs)})")
    }
  }
  val midiLabel = attachedMidi?.displayName ?: "None"

  val copyText = remember(
    track,
    formatLabel,
    codecLabel,
    sampleRateLabel,
    bitrateLabel,
    channelsLabel,
    durationLabel,
    sizeLabel,
    locationLabel,
    lyricsLabel,
    midiLabel
  ) {
    buildString {
      appendLine("Title: ${track.title}")
      appendLine("Artist: ${track.artist.ifBlank { "Unknown Artist" }}")
      appendLine("Album: ${track.album.ifBlank { "Unknown Album" }}")
      appendLine("Duration: $durationLabel")
      appendLine("Format: $formatLabel")
      appendLine("Codec: $codecLabel")
      appendLine("Sample Rate: $sampleRateLabel")
      appendLine("Bitrate: $bitrateLabel")
      appendLine("Channels: $channelsLabel")
      appendLine("File Size: $sizeLabel")
      appendLine("File Name: ${track.fileName}")
      appendLine("Lyrics: $lyricsLabel")
      appendLine("Companion MIDI: $midiLabel")
      append("Location: $locationLabel")
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.1f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(680.dp))
        .testTag("song_info_dialog")
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = AppIcons.InfoOutline,
              contentDescription = null,
              tint = palette.accent,
              modifier = Modifier.size(20.dp)
            )
            Text(
              text = "Song Info",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(34.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .testTag("song_info_close_icon")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text, modifier = Modifier.size(18.dp))
          }
        }

        // Artwork + Title Header Card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.bg,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            CoverArtImage(
              artworkPath = track.artworkPath,
              contentDescription = track.title,
              modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = track.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = track.artist.ifBlank { "Unknown Artist" },
                fontSize = 12.5.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = track.album.ifBlank { "Unknown Album" },
                fontSize = 11.5.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            if (techInfo == null) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = palette.accent,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.bg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
              SongInfoRow("Duration", durationLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Format", formatLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Codec", codecLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Sample Rate", sampleRateLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Bitrate", bitrateLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Channels", channelsLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("File Size", sizeLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Lyrics", lyricsLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Companion MIDI", midiLabel)
              HorizontalDivider(thickness = 0.5.dp, color = palette.border)
              SongInfoRow("Location", locationLabel, maxValueLines = 3)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = { onCopyInfo(copyText) },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.testTag("song_info_copy_button")
          ) {
            Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Info", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onDismiss,
            primary = true,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            modifier = Modifier.testTag("song_info_done_button")
          ) {
            Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun SongInfoRow(
  label: String,
  value: String,
  maxValueLines: Int = 2
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top
  ) {
    Text(
      text = label,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      color = palette.muted,
      modifier = Modifier.width(102.dp)
    )
    Text(
      text = value,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      color = palette.text,
      maxLines = maxValueLines,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
fun LyricsOffsetDialog(
  track: Track,
  currentOffsetMs: Long,
  lyrics: List<LyricLine>,
  playbackState: PlaybackUiState,
  positionMsProvider: () -> Long,
  onOffsetChange: (Long) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val latestPosProvider by rememberUpdatedState(positionMsProvider)

  var rawPlaybackSec by remember(track.id) {
    mutableFloatStateOf(latestPosProvider().coerceAtLeast(0L) / 1000f)
  }

  LaunchedEffect(track.id, playbackState.isPlaying, playbackState.playbackSpeed) {
    rawPlaybackSec = latestPosProvider().coerceAtLeast(0L) / 1000f
    while (isActive) {
      delay(60L)
      rawPlaybackSec = latestPosProvider().coerceAtLeast(0L) / 1000f
    }
  }

  val shiftedSec = remember(rawPlaybackSec, currentOffsetMs) {
    LyricsOffsetMath.applyOffsetSec(rawPlaybackSec, currentOffsetMs)
  }
  val activeIdx = remember(lyrics, shiftedSec) {
    if (lyrics.isEmpty()) -1 else findActiveLyricIndex(lyrics, shiftedSec)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.1f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(580.dp))
        .testTag("lyrics_offset_dialog")
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Lyrics Offset",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
            Text(
              text = track.title,
              fontSize = 12.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(34.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .testTag("lyrics_offset_close_icon")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text, modifier = Modifier.size(18.dp))
          }
        }

        // Offset Value Readout Card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.bg,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              text = LyricsOffsetMath.formatOffsetShort(currentOffsetMs),
              fontSize = 26.sp,
              fontWeight = FontWeight.ExtraBold,
              color = if (currentOffsetMs == 0L) palette.text else palette.accent,
              modifier = Modifier.testTag("lyrics_offset_value")
            )
            Text(
              text = "Use + if lyrics appear too late, - if lyrics appear too early",
              fontSize = 11.sp,
              color = palette.muted
            )
          }
        }

        // Quick Nudge Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = { onOffsetChange(LyricsOffsetMath.clampOffsetMs(currentOffsetMs - 500L)) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("lyrics_offset_minus_500")
          ) {
            Text("-0.5s", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = { onOffsetChange(LyricsOffsetMath.clampOffsetMs(currentOffsetMs - 100L)) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("lyrics_offset_minus_100")
          ) {
            Text("-0.1s", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onReset,
            enabled = currentOffsetMs != 0L,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("lyrics_offset_reset")
          ) {
            Text("Reset", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = { onOffsetChange(LyricsOffsetMath.clampOffsetMs(currentOffsetMs + 100L)) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("lyrics_offset_plus_100")
          ) {
            Text("+0.1s", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = { onOffsetChange(LyricsOffsetMath.clampOffsetMs(currentOffsetMs + 500L)) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("lyrics_offset_plus_500")
          ) {
            Text("+0.5s", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
        }

        // Fine Slider (-5.0s .. +5.0s)
        Column(modifier = Modifier.fillMaxWidth()) {
          Slider(
            value = currentOffsetMs.coerceIn(-5000L, 5000L).toFloat(),
            onValueChange = { raw ->
              val snapped = (raw / 50f).roundToInt() * 50L
              onOffsetChange(LyricsOffsetMath.clampOffsetMs(snapped))
            },
            valueRange = -5000f..5000f,
            colors = SliderDefaults.colors(
              thumbColor = palette.accent,
              activeTrackColor = palette.accent,
              inactiveTrackColor = palette.border
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lyrics_offset_slider")
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("-5.0s", fontSize = 10.5.sp, color = palette.muted)
            Text("0.0s", fontSize = 10.5.sp, color = palette.muted)
            Text("+5.0s", fontSize = 10.5.sp, color = palette.muted)
          }
        }

        // Live Lyric Sync Preview
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = palette.bg,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              text = "LIVE SYNC PREVIEW",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
              color = palette.muted
            )
            if (lyrics.isEmpty()) {
              Text(
                text = "No lyrics loaded for this track yet.",
                fontSize = 12.sp,
                color = palette.muted
              )
            } else {
              val activeLine = lyrics.getOrNull(activeIdx.coerceAtLeast(0))
              val nextLine = lyrics.getOrNull((activeIdx + 1).coerceAtLeast(1))
              Text(
                text = activeLine?.text ?: "",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              if (nextLine != null && nextLine !== activeLine) {
                Text(
                  text = nextLine.text,
                  fontSize = 12.sp,
                  color = palette.muted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          PillButton(
            onClick = onDismiss,
            primary = true,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            modifier = Modifier.testTag("lyrics_offset_done_button")
          ) {
            Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun ConfirmTrackActionDialog(
  title: String,
  track: Track,
  message: String,
  confirmLabel: String,
  isDanger: Boolean,
  testTagPrefix: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.1f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.90f))
        .testTag("${testTagPrefix}_dialog")
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text,
            modifier = Modifier.weight(1f)
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(34.dp)
              .clip(CircleShape)
              .background(palette.bg)
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text, modifier = Modifier.size(18.dp))
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = palette.bg,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CoverArtImage(
              artworkPath = track.artworkPath,
              contentDescription = track.title,
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = track.artist.ifBlank { "Unknown Artist" },
                fontSize = 12.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        Text(
          text = message,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = palette.muted
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = onDismiss,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier.testTag("${testTagPrefix}_cancel_button")
          ) {
            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          PillButton(
            onClick = onConfirm,
            danger = isDanger,
            primary = !isDanger,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier.testTag("${testTagPrefix}_confirm_button")
          ) {
            Text(confirmLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private fun formatByteCount(bytes: Long): String {
  if (bytes < 0L) return "—"
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
  val gb = mb / 1024.0
  return String.format(Locale.US, "%.2f GB", gb)
}
