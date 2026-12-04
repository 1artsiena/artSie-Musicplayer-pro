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
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppSettings
import com.example.ui.components.PillButton
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette

@Composable
fun WelcomeSyncDialog(
  settings: AppSettings,
  onScanDeviceMusic: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = settings.cornerRadiusDp.coerceAtLeast(14f).dp
  val innerRadius = (settings.cornerRadiusDp * 0.65f).coerceAtLeast(10f).dp

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f, maxWidth = 440.dp))
        .heightIn(max = modalBounds.modalMaxHeight(600.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                listOf(
                  palette.accent.copy(alpha = 0.22f),
                  palette.teal.copy(alpha = 0.22f)
                )
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = AppIcons.LibraryMusic,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(28.dp)
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = "Sync Your Local Music",
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.text,
            textAlign = TextAlign.Center
          )
          Text(
            text = "Automatically find offline songs stored on your device whenever you open the app.",
            fontSize = 12.5.sp,
            color = palette.muted,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
          )
        }

        Surface(
          shape = RoundedCornerShape(innerRadius),
          color = palette.bg,
          border = BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            WelcomeFeatureRow(
              icon = AppIcons.Sync,
              iconTint = palette.accent,
              title = "MediaStore Auto-Scan",
              subtitle = "Discovers MP3, FLAC, M4A & WAV files with ID3 covers and .LRC lyrics."
            )
            WelcomeFeatureRow(
              icon = AppIcons.Timer,
              iconTint = palette.teal,
              title = "Skips Clips Under 15s",
              subtitle = "Filters out short ringtones, alerts, and brief voice clips automatically."
            )
            WelcomeFeatureRow(
              icon = AppIcons.FolderOpen,
              iconTint = Color(0xFFF59E0B),
              title = "Linked Folders Supported",
              subtitle = "Prefer folder-only access? Link specific directories anytime with zero broad permission."
            )
          }
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = onScanDeviceMusic,
            primary = true,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("welcome_scan_device_button")
          ) {
            Icon(AppIcons.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text("Scan Device Music", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
          }

          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("welcome_not_now_button")
          ) {
            Text(
              text = "Not Now",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.muted
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WelcomeFeatureRow(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Box(
      modifier = Modifier
        .size(30.dp)
        .clip(CircleShape)
        .background(iconTint.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(16.dp)
      )
    }
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
      Text(
        text = title,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = palette.text
      )
      Text(
        text = subtitle,
        fontSize = 11.sp,
        color = palette.muted,
        lineHeight = 14.5.sp
      )
    }
  }
}
