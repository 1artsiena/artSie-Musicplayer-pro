package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppSettings
import com.example.model.LinkedFolder
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSwitch
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LocalSyncDialog(
  trackCount: Int,
  mediaStoreTrackCount: Int,
  hasAudioPermission: Boolean,
  linkedFolders: List<LinkedFolder>,
  settings: AppSettings,
  onDismiss: () -> Unit,
  onSyncNow: () -> Unit,
  onToggleMediaStoreScan: (Boolean) -> Unit,
  onRequestAudioPermission: () -> Unit,
  onLinkFolder: () -> Unit,
  onUnlinkFolder: (String) -> Unit,
  onReauthorizeFolder: () -> Unit,
  onPickAudioFiles: () -> Unit,
  onClearLibrary: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp
  val lastSyncLabel = remember(settings.lastSyncAt) {
    if (settings.lastSyncAt <= 0L) "Never synced"
    else "Synced: " + SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(settings.lastSyncAt))
  }
  val deviceScanStatus = when {
    settings.mediaStoreAutoScanEnabled && hasAudioPermission -> "Device scan active ($mediaStoreTrackCount)"
    settings.mediaStoreAutoScanEnabled && !hasAudioPermission -> "Audio permission needed"
    else -> "Device scan off"
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 14.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(580.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Compact Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Local Files Sync", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(30.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .border(1.dp, palette.border, CircleShape)
              .testTag("sync_modal_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Synchronize", tint = palette.text, modifier = Modifier.size(16.dp))
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          // Compact Summary Card
          Surface(
            shape = RoundedCornerShape((settings.cornerRadiusDp * 0.6f).coerceAtLeast(6f).dp),
            color = palette.bg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  Text(
                    text = "$deviceScanStatus • ${linkedFolders.size} Folder${if (linkedFolders.size == 1) "" else "s"}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(lastSyncLabel, fontSize = 10.5.sp, color = palette.muted)
                }
                PillButton(
                  onClick = onSyncNow,
                  primary = true,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                  modifier = Modifier.testTag("sync_now_button")
                ) {
                  Text("Sync Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                StatTile("$trackCount", "In Library", palette.accent, Modifier.weight(1f))
                StatTile("${linkedFolders.size}", "Folders", palette.teal, Modifier.weight(1f))
                StatTile(settings.lastSyncDiff, "Last Diff", palette.text, Modifier.weight(1f))
              }
            }
          }

          // Device Auto-Scan (MediaStore)
          SettingsGroupCard(
            title = "Device Auto-Scan (MediaStore)",
            trailing = if ((settings.mediaStoreAutoScanEnabled && hasAudioPermission) || linkedFolders.any { it.hasPermission }) {
              {
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF10B981).copy(alpha = 0.14f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .testTag("background_monitor_active_badge")
                ) {
                  Text("Live + BG", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                }
              }
            } else null
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Scan Device Audio Automatically", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Text("Monitors Music folder & linked folders automatically; Sync Now indexes all folders", fontSize = 10.sp, color = palette.muted)
              }
              StyledSwitch(
                checked = settings.mediaStoreAutoScanEnabled && hasAudioPermission,
                onCheckedChange = onToggleMediaStoreScan,
                modifier = Modifier.testTag("sync_mediastore_toggle")
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Skip Short Clips (< 15s)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Text("Ignore ringtones, notifications & short sound effects", fontSize = 10.sp, color = palette.muted)
              }
              StyledSwitch(
                checked = settings.skipShortClipsUnder15s,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(skipShortClipsUnder15s = checked) } },
                modifier = Modifier.testTag("sync_skip_short_clips_toggle")
              )
            }

            if (!hasAudioPermission) {
              Surface(
                shape = RoundedCornerShape(9.dp),
                color = palette.accentSoft,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    text = "Grant audio permission to scan device storage automatically",
                    fontSize = 10.5.sp,
                    color = palette.text,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                  )
                  PillButton(
                    onClick = onRequestAudioPermission,
                    primary = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("sync_grant_audio_permission_button")
                  ) {
                    Text("Grant", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }

          // Linked Music Folders
          SettingsGroupCard(
            title = "Linked Folders",
            trailing = {
              PillButton(
                onClick = onLinkFolder,
                primary = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("link_folder_button")
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(2.dp))
                Text("Link", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          ) {
            if (linkedFolders.isEmpty()) {
              Text(
                text = "Link specific folders for zero-permission offline sync (great for .nomedia or SD folders).",
                fontSize = 11.sp,
                color = palette.muted,
                lineHeight = 15.sp
              )
            } else {
              linkedFolders.forEach { folder ->
                Surface(
                  shape = RoundedCornerShape(9.dp),
                  color = palette.card,
                  border = BorderStroke(1.dp, palette.border),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = AppIcons.Folder,
                      contentDescription = null,
                      tint = Color(0xFFF59E0B),
                      modifier = Modifier.size(17.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = folder.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(folder.addedAt)),
                        fontSize = 10.sp,
                        color = palette.muted
                      )
                    }

                    if (folder.hasPermission) {
                      Box(
                        modifier = Modifier
                          .clip(CircleShape)
                          .background(Color(0xFF10B981).copy(alpha = 0.14f))
                          .border(1.dp, Color(0xFF10B981).copy(alpha = 0.45f), CircleShape)
                          .padding(horizontal = 8.dp, vertical = 2.dp)
                      ) {
                        Text("Active", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                      }
                    } else {
                      PillButton(
                        onClick = onReauthorizeFolder,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                        modifier = Modifier.testTag("reauthorize_folder_${folder.id}")
                      ) {
                        Text("Re-auth", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                      }
                    }

                    IconButton(
                      onClick = { onUnlinkFolder(folder.id) },
                      modifier = Modifier
                        .size(26.dp)
                        .testTag("unlink_folder_${folder.id}")
                    ) {
                      Icon(Icons.Rounded.Close, contentDescription = "Unlink folder", tint = DangerRed, modifier = Modifier.size(14.dp))
                    }
                  }
                }
              }
            }
          }

          // Sync Behavior & Quick Manual Import
          SettingsGroupCard(title = "Sync Behavior & Manual Import") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Auto-Sync on Startup & Resume", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = settings.autoSyncOnStart,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(autoSyncOnStart = checked) } }
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Remove Deleted Files (Mirror Sync)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = settings.pruneDeletedOnSync,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(pruneDeletedOnSync = checked) } }
              )
            }

            HorizontalDivider(color = palette.border)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              PillButton(
                onClick = onPickAudioFiles,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                modifier = Modifier.weight(1f).testTag("sync_add_audio_files_button")
              ) {
                Text("+ Audio Files", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
              PillButton(
                onClick = onLinkFolder,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                modifier = Modifier.weight(1f).testTag("sync_add_folder_button")
              ) {
                Text("+ Folder", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
              PillButton(
                onClick = onClearLibrary,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                modifier = Modifier.testTag("sync_clear_library_button")
              ) {
                Text("Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DangerRed)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatTile(
  value: String,
  label: String,
  valueColor: Color,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  Surface(
    shape = RoundedCornerShape(9.dp),
    color = palette.card,
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
      Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
      Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, color = palette.muted)
    }
  }
}
