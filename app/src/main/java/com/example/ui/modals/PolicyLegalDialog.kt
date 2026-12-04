package com.example.ui.modals

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.AppIcons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.model.PolicyDocument
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.interactiveTap
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette

@Composable
fun PolicyLegalDialog(
  activeDocument: PolicyDocument?,
  onSelectDocument: (PolicyDocument?) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp

  Dialog(
    onDismissRequest = {
      if (activeDocument != null) {
        onSelectDocument(null)
      } else {
        onDismiss()
      }
    },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    BackHandler(enabled = activeDocument != null) {
      onSelectDocument(null)
    }

    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 14.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(580.dp))
        .testTag("policy_legal_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            if (activeDocument != null) {
              IconButton(
                onClick = { onSelectDocument(null) },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(palette.bg)
                  .border(1.dp, palette.border, CircleShape)
                  .testTag("policy_reader_back_button")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = "Back to Policy Hub",
                  tint = palette.text,
                  modifier = Modifier.size(16.dp)
                )
              }
            } else {
              Icon(
                imageVector = AppIcons.Policy,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(19.dp)
              )
            }
            Text(
              text = activeDocument?.title ?: "Policy & Legal",
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(32.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .border(1.dp, palette.border, CircleShape)
              .testTag("policy_modal_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close Policy Dialog",
              tint = palette.text,
              modifier = Modifier.size(16.dp)
            )
          }
        }

        AnimatedContent(
          targetState = activeDocument,
          transitionSpec = {
            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
          },
          modifier = Modifier.weight(1f, fill = false),
          label = "policyDialogContent"
        ) { doc ->
          if (doc == null) {
            PolicyHubList(onSelectDocument = onSelectDocument)
          } else {
            PolicyDocumentReader(
              document = doc,
              onSelectDocument = onSelectDocument
            )
          }
        }

        HorizontalDivider(
          thickness = 0.7.dp,
          color = palette.border
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .testTag("policy_modal_version_footer"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "artSie Music Player Pro",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text
          )
          Text(
            text = "Version ${BuildConfig.VERSION_NAME}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = palette.muted
          )
        }
      }
    }
  }
}

@Composable
private fun PolicyHubList(
  onSelectDocument: (PolicyDocument) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val innerRadius = (settings.cornerRadiusDp * 0.68f).coerceAtLeast(8f).dp

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Surface(
      shape = RoundedCornerShape(innerRadius),
      color = palette.bg,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        PolicyDocument.entries.forEachIndexed { index, doc ->
          if (index > 0) {
            HorizontalDivider(
              thickness = 0.8.dp,
              color = palette.border,
              modifier = Modifier.padding(horizontal = 12.dp)
            )
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .interactiveTap { onSelectDocument(doc) }
              .padding(horizontal = 14.dp, vertical = 14.dp)
              .testTag("policy_item_${doc.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Text(
                text = doc.title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text
              )
              Text(
                text = doc.subtitle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = palette.muted
              )
            }
            Icon(
              imageVector = AppIcons.ChevronRight,
              contentDescription = "Open ${doc.title}",
              tint = palette.muted,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }

    Text(
      text = "Built-in offline disclosures • Local media & Voice Commands",
      fontSize = 11.sp,
      color = palette.muted,
      modifier = Modifier.padding(horizontal = 4.dp)
    )
  }
}

@Composable
private fun PolicyDocumentReader(
  document: PolicyDocument,
  onSelectDocument: (PolicyDocument) -> Unit
) {
  val palette = LocalPlayerPalette.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    when (document) {
      PolicyDocument.PRIVACY_POLICY -> {
        PolicyBadgeBanner(
          icon = AppIcons.Shield,
          title = "Offline-First Privacy Notice",
          subtitle = "No cloud accounts, no analytics trackers, and no audio or mic uploads."
        )
        PolicySectionCard(
          title = "1. Local Audio, MIDI & Visual Media",
          body = "Music Player Pro reads audio files, embedded artwork, .lrc lyrics, .mid/.kar MIDI accompaniments, and optional .sf2 SoundFonts strictly from device folders and files you select via Android audio permissions, the Storage Access Framework (SAF), or the Android Photo Picker. Wallpapers, background videos (BGV), and custom fallback covers are stored locally in app storage."
        )
        PolicySectionCard(
          title = "2. Voice Commands (Tap Mic & TalkBack)",
          body = "Microphone access is activated only when you explicitly tap the mic button to speak a single command, handled by your device's Android SpeechRecognizer service. There is no always-on listening, passive wake gate, or background recording, and raw microphone audio is never saved to files or sent to remote servers by this app. Spoken Voice TalkBack confirmations and track announcements use your device's built-in Text-to-Speech (TTS) engine offline."
        )
        PolicySectionCard(
          title = "3. Full Microphone & Voice Control",
          body = "You can toggle Voice TalkBack replies, song announcements, music ducking, pitch, speed, and TTS voice selection anytime inside Settings -> Voice. You can also revoke microphone permission in Android system settings while continuing to use all music, MIDI, and lyrics features."
        )
        PolicySectionCard(
          title = "4. On-Device Storage & Playback Notifications",
          body = "Playlists, favorites, custom lyrics, attached MIDI files, SoundFont selections, EQ presets, and visual themes are stored locally on your device. Notification and media playback foreground service permissions are used solely to keep playback running smoothly and display media controls."
        )
      }

      PolicyDocument.TERMS_OF_SERVICE -> {
        PolicyBadgeBanner(
          icon = AppIcons.Description,
          title = "Offline Usage & Responsibilities",
          subtitle = "Applies to local playback, MIDI/SoundFont tools, tag edits, and Voice Commands."
        )
        PolicySectionCard(
          title = "1. Personal Media, MIDI & Asset Rights",
          body = "Music Player Pro is an offline audio and karaoke player utility. You are responsible for ensuring you own or hold valid rights to play, organize, import, or edit any MP3, M4A, FLAC, WAV, OGG, .mid/.kar MIDI, .sf2 SoundFont, .lrc lyric, image, or video background files from your device."
        )
        PolicySectionCard(
          title = "2. Voice Commands (Tap Mic & TalkBack) Safety",
          body = "Tap-to-speak voice commands (such as Play, Pause, Next, Previous, and Volume) and Voice TalkBack audio ducking are provided for convenience. Background noise, speaker volume, or device speech services may affect recognition accuracy—never allow voice prompts or visual adjustments to distract you in safety-critical situations."
        )
        PolicySectionCard(
          title = "3. Local Library, Exports & Metadata Edits",
          body = "Changes to track titles, artists, albums, playlists, attached MIDI tracks, and lyrics are saved in the app's local database on your device. Safe Copy exports write a new file or bundle to the folder you choose while leaving your original source audio files untouched. Uninstalling the app removes app-stored preferences, imports, and playlists."
        )
        PolicySectionCard(
          title = "4. Open-Source Components",
          body = "This application incorporates standard Android Jetpack Compose, Material Design 3, Media3/ExoPlayer, Room, DataStore, and Coil libraries along with built-in General MIDI and SoundFont (.sf2) synthesis components provided under their respective Apache License 2.0 and open-source license terms."
        )
      }

      PolicyDocument.OFFICIAL_POLICY_HOME -> {
        PolicyBadgeBanner(
          icon = AppIcons.VerifiedUser,
          title = "Music Player Pro • Policy Home",
          subtitle = "Transparent offline architecture summary for local media and Voice Commands (Tap Mic & TalkBack)."
        )
        SettingsGroupCard(title = "Privacy Posture Summary") {
          PolicyChecklistRow(
            "Local-Only Library & Assets",
            "Audio files, playlists, lyrics, MIDI/SoundFont banks, and BGV assets stay on your device."
          )
          PolicyChecklistRow(
            "On-Demand Tap Mic Only",
            "Microphone activates only when you tap the mic button—no always-on or background listening."
          )
          PolicyChecklistRow(
            "Explicit User Control",
            "Configure Voice TalkBack, linked SAF folders, and permissions anytime in Settings."
          )
          PolicyChecklistRow(
            "Zero Ad or Cloud SDKs",
            "No sign-in walls, no telemetry beacons, and no remote audio or data uploads."
          )
        }
        SettingsGroupCard(title = "App Permissions Transparency") {
          PolicyPermissionRow(
            icon = AppIcons.FolderOpen,
            name = "Local Audio, SAF Folders & Pickers",
            detail = "Reads device audio or linked SAF folders and imports user-selected MIDI, .sf2 SoundFont, .lrc, wallpaper, and BGV video files without broad image/video storage permissions."
          )
          PolicyPermissionRow(
            icon = AppIcons.Mic,
            name = "Microphone (Voice Commands)",
            detail = "Powers on-demand Tap-to-Speak command recognition via Android SpeechRecognizer—never active in standby."
          )
          PolicyPermissionRow(
            icon = AppIcons.NotificationsNone,
            name = "Playback Service & Notifications",
            detail = "Keeps audio and MIDI playback running smoothly and shows active media controls in the notification shade."
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = { onSelectDocument(PolicyDocument.PRIVACY_POLICY) },
            primary = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("policy_home_open_privacy")
          ) {
            Text("Privacy Policy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = { onSelectDocument(PolicyDocument.TERMS_OF_SERVICE) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("policy_home_open_terms")
          ) {
            Text("Terms of Service", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
          }
        }
      }
    }
  }
}

@Composable
private fun PolicyBadgeBanner(
  icon: ImageVector,
  title: String,
  subtitle: String
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val radius = (settings.cornerRadiusDp * 0.6f).coerceAtLeast(6f).dp

  Surface(
    shape = RoundedCornerShape(radius),
    color = palette.accentSoft,
    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 11.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(20.dp)
      )
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = palette.text
        )
        Text(
          text = subtitle,
          fontSize = 11.5.sp,
          lineHeight = 15.5.sp,
          color = palette.muted
        )
      }
    }
  }
}

@Composable
private fun PolicySectionCard(
  title: String,
  body: String
) {
  val palette = LocalPlayerPalette.current
  SettingsGroupCard(title = title) {
    Text(
      text = body,
      fontSize = 12.5.sp,
      lineHeight = 18.sp,
      color = palette.text
    )
  }
}

@Composable
private fun PolicyChecklistRow(
  title: String,
  detail: String
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Icon(
      imageVector = Icons.Rounded.CheckCircle,
      contentDescription = null,
      tint = palette.teal,
      modifier = Modifier
        .padding(top = 2.dp)
        .size(15.dp)
    )
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
      Text(detail, fontSize = 11.5.sp, lineHeight = 16.sp, color = palette.muted)
    }
  }
}

@Composable
private fun PolicyPermissionRow(
  icon: ImageVector,
  name: String,
  detail: String
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = palette.accent,
      modifier = Modifier
        .padding(top = 2.dp)
        .size(15.dp)
    )
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
      Text(detail, fontSize = 11.5.sp, lineHeight = 16.sp, color = palette.muted)
    }
  }
}
