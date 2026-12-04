package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.AppIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.AudioExportPackager
import com.example.data.local.TrackExportDraft
import com.example.model.AttachedMidi
import com.example.model.Playlist
import com.example.model.Track
import com.example.player.midi.MidiParser
import com.example.ui.components.PillButton
import com.example.ui.components.formatMillis
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun EditTrackDialog(
  track: Track,
  initialLyrics: String,
  initialMidi: AttachedMidi? = null,
  isExportingCopy: Boolean = false,
  onDismiss: () -> Unit,
  onSave: (title: String, artist: String, album: String, lyrics: String, pendingMidi: AttachedMidi?) -> Unit,
  onImportLrcIntoEdit: ((String) -> Unit) -> Unit,
  onRemoveLrc: () -> Unit,
  onPickMidiIntoEdit: ((AttachedMidi) -> Unit) -> Unit = {},
  onDiscardDraftMidi: (String?) -> Unit = {},
  onExportTrackCopy: (TrackExportDraft) -> Unit = {},
  onDelete: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  var title by remember(track.id) { mutableStateOf(track.title) }
  var artist by remember(track.id) { mutableStateOf(track.artist) }
  var album by remember(track.id) { mutableStateOf(track.album) }
  var lyrics by remember(track.id) { mutableStateOf(initialLyrics) }
  var pendingMidi by remember(track.id) { mutableStateOf(initialMidi) }
  var detectedMidiLyrics by remember(track.id) { mutableStateOf("") }

  LaunchedEffect(pendingMidi?.filePath) {
    val path = pendingMidi?.filePath
    if (path.isNullOrBlank()) {
      detectedMidiLyrics = ""
    } else {
      val extracted = withContext(Dispatchers.IO) {
        MidiParser.extractSyncedLyricsAsLrc(File(path))
      }
      detectedMidiLyrics = extracted
      if (extracted.isNotBlank() && lyrics.isBlank()) {
        lyrics = extracted
      }
    }
  }

  val handleDismiss: () -> Unit = {
    val draft = pendingMidi
    if (draft != null && draft.filePath != initialMidi?.filePath) {
      onDiscardDraftMidi(draft.filePath)
    }
    onDismiss()
  }

  Dialog(
    onDismissRequest = handleDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.1f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(720.dp))
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Edit Track Info", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(
            onClick = handleDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(34.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .testTag("edit_track_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text, modifier = Modifier.size(18.dp))
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_track_title_input")
          )
          OutlinedTextField(
            value = artist,
            onValueChange = { artist = it },
            label = { Text("Artist") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_track_artist_input")
          )
          OutlinedTextField(
            value = album,
            onValueChange = { album = it },
            label = { Text("Album") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_track_album_input")
          )
          OutlinedTextField(
            value = lyrics,
            onValueChange = { lyrics = it },
            label = { Text("Lyrics / .LRC (Optional)") },
            minLines = 3,
            maxLines = 7,
            modifier = Modifier.fillMaxWidth().testTag("edit_track_lyrics_input")
          )

          // Companion MIDI (.MID) Attachment Card
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.bg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = AppIcons.Piano,
                  contentDescription = null,
                  tint = if (pendingMidi != null) palette.accent else palette.muted,
                  modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Companion MIDI (.MID)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.text
                  )
                  Text(
                    text = pendingMidi?.let { midi ->
                      val durLabel = if (midi.durationMs > 0L) " (${formatMillis(midi.durationMs)})" else ""
                      "${midi.displayName}$durLabel"
                    } ?: "None attached — toggle Audio / MIDI in Lyrics tab",
                    fontSize = 10.5.sp,
                    color = if (pendingMidi != null) palette.teal else palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("edit_track_midi_label")
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                PillButton(
                  onClick = {
                    onPickMidiIntoEdit { picked ->
                      val oldDraft = pendingMidi
                      if (oldDraft != null && oldDraft.filePath != initialMidi?.filePath && oldDraft.filePath != picked.filePath) {
                        onDiscardDraftMidi(oldDraft.filePath)
                      }
                      pendingMidi = picked
                    }
                  },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("edit_track_attach_midi_button")
                ) {
                  Text(
                    if (pendingMidi == null) "Attach .MID" else "Replace .MID",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                }
                PillButton(
                  onClick = {
                    val oldDraft = pendingMidi
                    if (oldDraft != null && oldDraft.filePath != initialMidi?.filePath) {
                      onDiscardDraftMidi(oldDraft.filePath)
                    }
                    pendingMidi = null
                  },
                  danger = pendingMidi != null,
                  enabled = pendingMidi != null,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("edit_track_remove_midi_button")
                ) {
                  Text("Remove .MID", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
              if (detectedMidiLyrics.isNotBlank()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    text = "Synced lyrics detected in MIDI",
                    fontSize = 10.5.sp,
                    color = palette.teal,
                    modifier = Modifier.weight(1f).testTag("edit_track_midi_lyrics_status")
                  )
                  if (lyrics.trim() != detectedMidiLyrics.trim()) {
                    PillButton(
                      onClick = { lyrics = detectedMidiLyrics },
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.testTag("edit_track_use_midi_lyrics_button")
                    ) {
                      Text("Use MIDI Lyrics", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }

          // Export Safe Copy (Save As without touching original audio or library)
          val exportDraft = remember(track, title, artist, album, lyrics, pendingMidi) {
            TrackExportDraft(
              track = track,
              title = title,
              artist = artist,
              album = album,
              lyrics = lyrics,
              midi = pendingMidi
            )
          }
          val exportSuggestion = remember(exportDraft) {
            AudioExportPackager.buildSuggestion(exportDraft)
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.bg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = AppIcons.Download,
                contentDescription = null,
                tint = palette.teal,
                modifier = Modifier.size(18.dp)
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Save Edited Copy As...",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.text
                )
                Text(
                  text = exportSuggestion.summaryLabel,
                  fontSize = 10.sp,
                  color = palette.muted,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("edit_track_export_summary")
                )
              }
              PillButton(
                onClick = { onExportTrackCopy(exportDraft) },
                enabled = !isExportingCopy,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("edit_track_export_copy_button")
              ) {
                if (isExportingCopy) {
                  CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = palette.accent,
                    modifier = Modifier.size(14.dp)
                  )
                } else {
                  Text("Download Copy", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        // Bottom .LRC Import / Remove row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = { onImportLrcIntoEdit { loaded -> lyrics = loaded } },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("edit_track_import_lrc_button")
          ) {
            Text("Import .LRC", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = {
              lyrics = ""
              onRemoveLrc()
            },
            danger = lyrics.isNotBlank(),
            enabled = lyrics.isNotBlank(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("edit_track_remove_lrc_button")
          ) {
            Text("Remove .LRC", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          PillButton(
            onClick = {
              val draft = pendingMidi
              if (draft != null && draft.filePath != initialMidi?.filePath) {
                onDiscardDraftMidi(draft.filePath)
              }
              onDelete()
            },
            danger = true,
            modifier = Modifier.testTag("edit_track_delete_button")
          ) {
            Text("Delete Song", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(onClick = handleDismiss) {
              Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            PillButton(
              onClick = { onSave(title, artist, album, lyrics, pendingMidi) },
              primary = true,
              modifier = Modifier.testTag("edit_track_save_button")
            ) {
              Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
fun LyricsEditorDialog(
  track: Track,
  initialLyrics: String,
  onDismiss: () -> Unit,
  onSaveLyrics: (String) -> Unit,
  onImportLrcIntoEditor: ((String) -> Unit) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  var lyricsText by remember(track.id) { mutableStateOf(initialLyrics) }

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
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Karaoke & Duet Lyrics", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.text)
            Text(track.title, fontSize = 12.sp, color = palette.muted)
          }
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

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
              onClick = {
                lyricsText = listOf(
                  "[00:02.00]v1: First verse sings softly on the left",
                  "[00:06.50]v2: Harmony answers back on the right",
                  "[00:11.00]both: Together now in full stereo light",
                  "[00:16.00]v1: <00:16.2>Word <00:17.0>by <00:17.6>word <00:18.4>karaoke <00:19.5>sweep"
                ).joinToString("\n")
              },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("insert_duet_demo_button")
            ) {
              Text("Insert Duet Demo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            PillButton(
              onClick = { onImportLrcIntoEditor { loaded -> lyricsText = loaded } },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("import_lrc_into_editor_button")
            ) {
              Text("Import .LRC File", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }

          OutlinedTextField(
            value = lyricsText,
            onValueChange = { lyricsText = it },
            label = { Text("Paste .LRC or plain lyrics (supports v1:, v2:, both:, [P1]–[P4])") },
            minLines = 4,
            maxLines = 12,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lyrics_editor_input")
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(onClick = onDismiss) {
            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
          Spacer(Modifier.width(8.dp))
          PillButton(
            onClick = { onSaveLyrics(lyricsText) },
            primary = true,
            modifier = Modifier.testTag("save_lyrics_button")
          ) {
            Text("Save & View", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun PlaylistPickerDialog(
  track: Track,
  playlists: List<Playlist>,
  onDismiss: () -> Unit,
  onSelectPlaylist: (Playlist) -> Unit,
  onCreatePlaylistAndAdd: (String) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  var newName by remember { mutableStateOf("") }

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
        .heightIn(max = modalBounds.modalMaxHeight(540.dp))
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Add to Playlist", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.text)
            Text(track.title, fontSize = 12.sp, color = palette.muted)
          }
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

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            placeholder = { Text("Create new playlist...", fontSize = 13.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("picker_new_playlist_input")
          )
          PillButton(
            onClick = {
              if (newName.isNotBlank()) {
                onCreatePlaylistAndAdd(newName)
                onDismiss()
              }
            },
            primary = true,
            modifier = Modifier.testTag("picker_create_playlist_button")
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create and add", modifier = Modifier.size(18.dp))
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          playlists.forEach { pl ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = palette.bg,
              border = BorderStroke(1.dp, palette.border),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelectPlaylist(pl)
                  onDismiss()
                }
                .testTag("picker_playlist_${pl.id}")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(AppIcons.QueueMusic, contentDescription = null, tint = palette.accent)
                Column(modifier = Modifier.weight(1f)) {
                  Text(pl.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.text)
                  Text("${pl.trackSignatures.size} songs", fontSize = 11.sp, color = palette.muted)
                }
              }
            }
          }
        }
      }
    }
  }
}
