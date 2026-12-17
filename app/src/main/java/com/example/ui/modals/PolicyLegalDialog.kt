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
            text = "artSie Music pro",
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
      text = "Built-in disclosures • Local storage, USB DAC, YT music beta, Cover Art, lyrics & Voice",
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
          title = "Privacy-First Media & Streaming Notice",
          subtitle = "No analytics trackers, no ad SDKs, and no background mic recording."
        )
        PolicySectionCard(
          title = "1. Local Audio, MIDI, Photo Picker & artSie/music",
          body = "artSie Music pro scans local audio files, embedded artwork, .lrc lyrics, .mid/.kar MIDI accompaniments, and optional .sf2 SoundFonts from audio libraries and Storage Access Framework (SAF) folders you approve (using READ_MEDIA_AUDIO on Android 13+ or READ_EXTERNAL_STORAGE on Android 12 and below). Wallpapers, background videos (BGV), and fallback covers are selected strictly through the zero-permission Android Photo Picker without broad photo or video storage permissions. Offline audio saved from YT music beta is stored in Music/artSie/music via Scoped Storage (MediaStore)."
        )
        PolicySectionCard(
          title = "2. YT music beta, Cover Art Search & Optional Sign-In",
          body = "When you browse charts, search tracks, stream audio, download M4A/Opus files in YT music beta, or use Search Cover Art, the app sends only your query or track metadata directly to YouTube / YouTube Music and media CDN servers. Selected replacement cover art is cached privately in app storage. Signing in via the YT music beta WebView is optional; any session cookies stay strictly in local app storage and are cleared when you tap Sign Out."
        )
        PolicySectionCard(
          title = "3. Online Auto-Synced Lyrics Providers",
          body = "When playing tracks or viewing Lyrics, artSie Music pro can query supported lyrics providers (YouLyPlus / LyricsPlus, BetterLyrics, SimpMusic, LRCLIB, YouTube Music, NetEase, and YouTube Subtitles / Captions) using only song metadata—such as title, artist, album, duration, or YouTube video ID—to load line and word-synced lyrics. Fetched lyrics and per-track timing offsets are cached locally on your device for offline replay."
        )
        PolicySectionCard(
          title = "4. Voice Commands (Tap Mic & TalkBack)",
          body = "Microphone access (RECORD_AUDIO) activates only when you explicitly tap the Voice mic button to speak a command via your device's Android SpeechRecognizer service. There is no always-on listening, passive wake-word monitoring, or background recording, and raw microphone audio is never saved to files by this app. Optional Voice TalkBack announcements use your device's Text-to-Speech (TTS) engine."
        )
        PolicySectionCard(
          title = "5. USB DAC Audio, Local Data & Notifications",
          body = "Playlists, favorites, excluded folders, custom lyrics, timing offsets, attached MIDI tracks, SoundFont choices, EQ presets, and visual themes remain strictly on-device. When Bit-Perfect USB mode is active on supported Android 14+ devices, audio is routed locally to your connected USB DAC without external telemetry. Playback foreground service, wake lock, and notification permissions are used solely for uninterrupted audio and lock-screen media controls."
        )
      }

      PolicyDocument.TERMS_OF_SERVICE -> {
        PolicyBadgeBanner(
          icon = AppIcons.Description,
          title = "Usage Terms & Responsibilities",
          subtitle = "Applies to local playback, USB DAC audio, YT music beta, Cover Art, lyrics & Voice."
        )
        PolicySectionCard(
          title = "1. Personal Media, Cover Art, MIDI & Asset Rights",
          body = "artSie Music pro is a personal audio, lyrics, and karaoke player utility. You are responsible for ensuring you own or hold valid rights to play, organize, import, replace artwork for, or edit any MP3, M4A, FLAC, WAV, OGG, Opus, .mid/.kar MIDI, .sf2 SoundFont, .lrc lyric, image, or video background files on your device."
        )
        PolicySectionCard(
          title = "2. YT music beta, Cover Art & Online Lyrics Services",
          body = "YT music beta streaming, offline saves to Music/artSie/music, Cover Art search, and multi-provider online lyrics lookup connect to third-party services independent of artSie Music pro. Service availability, regional access, and metadata accuracy depend on those providers, and you agree to use streamed or saved media solely in accordance with applicable copyright laws and provider terms."
        )
        PolicySectionCard(
          title = "3. Bit-Perfect USB Volume, Hearing & Voice Safety",
          body = "Bit-Perfect USB DAC playback bypasses standard Android software mixing and sends audio directly to external hardware, which may output at full line/DAC level—always lower your external amplifier or DAC volume before enabling Bit-Perfect mode. Tap-to-speak Voice commands and Voice TalkBack ducking are provided for convenience and may be affected by ambient noise; never let controls distract you in safety-critical situations."
        )
        PolicySectionCard(
          title = "4. Library Edits, Deletion, Safe Copy & Open-Source Licenses",
          body = "Tag edits, playlists, attached MIDI tracks, cached online lyrics, timing offsets, and custom .lrc lyrics are stored locally. 'Remove from Library' leaves device files untouched, whereas 'Delete from Device' permanently erases the underlying audio file only after confirmation; Safe Copy exports write a new copy without altering source files. Built with Jetpack Compose, Material Design 3, Media3/ExoPlayer, Room, DataStore, Coil, and General MIDI / SoundFont (.sf2) synthesis under their respective licenses."
        )
      }

      PolicyDocument.OFFICIAL_POLICY_HOME -> {
        PolicyBadgeBanner(
          icon = AppIcons.VerifiedUser,
          title = "artSie Music pro • Policy Home",
          subtitle = "Transparent architecture summary for local media, USB DAC, YT music beta, lyrics & Voice."
        )
        SettingsGroupCard(title = "Privacy Posture Summary") {
          PolicyChecklistRow(
            "Local Library, Scoped Storage & Photo Picker",
            "Playlists, tags, lyrics offsets, MIDI/SoundFonts, and BGV assets stay on-device; YT downloads save to Music/artSie/music and media pickers use zero broad image/video permissions."
          )
          PolicyChecklistRow(
            "Direct Metadata-Only Online Lookups",
            "YT music beta, Cover Art search, and synced lyrics queries (YouLyPlus, BetterLyrics, SimpMusic, LRCLIB, YT Music, NetEase, YT Captions) connect directly without ad trackers."
          )
          PolicyChecklistRow(
            "On-Demand Tap Mic Only",
            "Microphone activates only when you tap Voice—no always-on or background listening."
          )
          PolicyChecklistRow(
            "Local USB DAC Routing & Zero Ads",
            "No advertising SDKs or telemetry beacons. Bit-Perfect USB audio stays strictly local; sign out of YT music beta, manage SAF folders, or toggle TalkBack anytime."
          )
        }
        SettingsGroupCard(title = "App Permissions Transparency") {
          PolicyPermissionRow(
            icon = AppIcons.FolderOpen,
            name = "Local Audio (READ_MEDIA_AUDIO / SAF) & Photo Picker",
            detail = "Reads device audio or linked SAF folders, saves YT downloads to Music/artSie/music, and picks wallpapers, BGVs, MIDI, .sf2, or .lrc files via system pickers with zero broad image/video permissions."
          )
          PolicyPermissionRow(
            icon = AppIcons.Podcasts,
            name = "Internet & Network State",
            detail = "Powers YT music beta search/streaming/downloads, Cover Art search, and automatic multi-provider synced lyrics lookup."
          )
          PolicyPermissionRow(
            icon = AppIcons.Mic,
            name = "Microphone (RECORD_AUDIO)",
            detail = "Powers on-demand Tap-to-Speak command recognition via Android SpeechRecognizer—never active in standby."
          )
          PolicyPermissionRow(
            icon = AppIcons.NotificationsNone,
            name = "Media Playback Service, Notifications & Wake Lock",
            detail = "Keeps local, USB DAC, YouTube, and MIDI audio running seamlessly in the background with lock-screen media controls."
          )
          PolicyPermissionRow(
            icon = AppIcons.Usb,
            name = "USB DAC Audio Output (Hardware)",
            detail = "Routes Bit-Perfect PCM audio directly to attached USB DACs on supported Android 14+ devices."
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
