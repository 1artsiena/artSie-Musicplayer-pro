package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSlider
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
  remainingSec: Long?,
  endOfTrack: Boolean,
  onDismiss: () -> Unit,
  onStartMinutes: (Int) -> Unit,
  onStartEndOfTrack: () -> Unit,
  onCancelTimer: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp
  var customMinutes by remember { mutableFloatStateOf(25f) }
  val presets = listOf(5, 10, 15, 30, 45, 60, 90)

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
        .width(modalBounds.modalWidth(0.90f))
        .heightIn(max = modalBounds.modalMaxHeight(520.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(AppIcons.Bedtime, contentDescription = null, tint = palette.accent, modifier = Modifier.size(19.dp))
            Text("Sleep Timer", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(30.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .border(1.dp, palette.border, CircleShape)
              .testTag("sleep_timer_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Sleep Timer", tint = palette.text, modifier = Modifier.size(16.dp))
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        // Active Countdown Banner
        if (remainingSec != null || endOfTrack) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.accentSoft,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Text(
                  text = if (endOfTrack) "Stopping after current track" else "Fade & pause in ${formatCountdown(remainingSec ?: 0L)}",
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.accent
                )
                Text("Smooth 5s audio fade-out enabled", fontSize = 10.5.sp, color = palette.muted)
              }
              PillButton(
                onClick = onCancelTimer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.testTag("sleep_timer_cancel_button")
              ) {
                Text("Off", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = DangerRed)
              }
            }
          }
        }

        // Quick Presets
        SettingsGroupCard(title = "Quick Presets") {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            presets.forEach { min ->
              PillButton(
                onClick = { onStartMinutes(min) },
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                modifier = Modifier.testTag("sleep_preset_${min}m")
              ) {
                Text("${min}m", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }
            }
            PillButton(
              onClick = onStartEndOfTrack,
              primary = endOfTrack,
              contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
              modifier = Modifier.testTag("sleep_preset_end_of_track")
            ) {
              Icon(AppIcons.MusicNote, contentDescription = null, modifier = Modifier.size(13.dp))
              Spacer(Modifier.width(3.dp))
              Text("End of Song", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        // Custom Duration Slider
        SettingsGroupCard(title = "Custom Duration") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "${customMinutes.roundToInt()} min",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = palette.accent
            )
            StyledSlider(
              value = customMinutes,
              onValueChange = { customMinutes = it },
              valueRange = 1f..180f,
              modifier = Modifier.weight(1f)
            )
            PillButton(
              onClick = { onStartMinutes(customMinutes.roundToInt()) },
              primary = true,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
              modifier = Modifier.testTag("sleep_custom_start_button")
            ) {
              Text("Start", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
        }
      }
    }
  }
}

fun formatCountdown(totalSeconds: Long): String {
  val clamped = totalSeconds.coerceAtLeast(0L)
  val h = clamped / 3600L
  val m = (clamped % 3600L) / 60L
  val s = clamped % 60L
  return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
