package com.example.ui.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ReplayStatsSnapshot
import com.example.data.youtube.CachedSongEntry
import com.example.model.AppLanguageOption
import com.example.model.AppSettings
import com.example.model.NetworkTransportType
import com.example.model.YouTubeAudioQuality
import com.example.player.EqBandMeta
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSlider
import com.example.ui.components.StyledSwitch
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import java.util.Locale
import kotlin.math.roundToInt

private data class EqStudioPresetSpec(
  val name: String,
  val curve10: List<Int>
)

private val EQ_STUDIO_PRESETS = listOf(
  EqStudioPresetSpec("Flat", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
  EqStudioPresetSpec("Bass Boost", listOf(600, 500, 350, 150, 0, 0, 0, 100, 150, 200)),
  EqStudioPresetSpec("Vocal", listOf(-250, -150, 50, 300, 450, 450, 300, 100, 0, -100)),
  EqStudioPresetSpec("Rock", listOf(400, 300, 100, -100, -150, 50, 250, 350, 400, 450)),
  EqStudioPresetSpec("Electronic", listOf(500, 400, 150, -100, -150, 100, 300, 400, 450, 350)),
  EqStudioPresetSpec("Acoustic", listOf(250, 200, 150, 100, 200, 250, 200, 150, 250, 200)),
  EqStudioPresetSpec("Classical", listOf(200, 150, 50, 0, 0, 0, 150, 250, 300, 350))
)

private fun scalePresetCurveToBands(curve10: List<Int>, bandCount: Int): List<Int> {
  if (bandCount <= 0) return emptyList()
  if (bandCount == curve10.size) return curve10
  return List(bandCount) { i ->
    val pos = if (bandCount == 1) 0.5f else i.toFloat() / (bandCount - 1).toFloat()
    val srcIdx = (pos * (curve10.size - 1)).roundToInt().coerceIn(0, curve10.lastIndex)
    curve10[srcIdx]
  }
}

private fun formatHzLabel(hz: Int): String =
  if (hz >= 1000) {
    val k = hz / 1000f
    if (hz % 1000 == 0) "${hz / 1000}k" else String.format(Locale.US, "%.1fk", k)
  } else {
    "$hz"
  }

@Composable
fun EqStudioDialog(
  settings: AppSettings,
  bandsMeta: List<EqBandMeta>,
  isHardwareAttached: Boolean,
  onSelectPreset: (String, List<Int>) -> Unit,
  onUpdateBand: (Int, Int) -> Unit,
  onUpdateBalance: (Float) -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current
  val effectiveBands = remember(bandsMeta) {
    bandsMeta.ifEmpty {
      listOf(60, 230, 910, 3600, 14000).mapIndexed { i, hz ->
        EqBandMeta(i, hz, -1500, 1500)
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f, maxWidth = 460.dp))
        .heightIn(max = modalBounds.modalMaxHeight(620.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.equalizerLabel,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
            Text(
              text = "${effectiveBands.size} bands • ${if (isHardwareAttached) "Hardware AudioFX" else "ISO Studio Curve"}",
              fontSize = 11.sp,
              color = palette.muted
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("eq_studio_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Preset selector strip
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            EQ_STUDIO_PRESETS.forEach { preset ->
              val selected = settings.eq.eqPresetName.equals(preset.name, ignoreCase = true)
              PillButton(
                onClick = {
                  onSelectPreset(preset.name, scalePresetCurveToBands(preset.curve10, effectiveBands.size))
                },
                primary = selected,
                minHeight = 36.dp,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("eq_preset_${preset.name.lowercase().replace(" ", "_")}")
              ) {
                Text(preset.name, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          // Multi-band sliders
          SettingsGroupCard(
            title = "Multi-Band EQ (${settings.eq.eqPresetName})",
            trailing = {
              PillButton(
                onClick = { onSelectPreset("Flat", List(effectiveBands.size) { 0 }) },
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("eq_studio_reset_button")
              ) {
                Text("Reset", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          ) {
            effectiveBands.forEach { band ->
              val currentMb = settings.eq.bandLevelsMb.getOrNull(band.index)
                ?: when {
                  band.centerHz <= 250 -> (settings.eq.bassDb * 100f).roundToInt()
                  band.centerHz >= 3000 -> (settings.eq.trebleDb * 100f).roundToInt()
                  else -> (settings.eq.midDb * 100f).roundToInt()
                }
              val clampedMb = currentMb.coerceIn(band.minMb, band.maxMb)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "${formatHzLabel(band.centerHz)} Hz",
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = palette.text,
                  modifier = Modifier.width(56.dp)
                )
                StyledSlider(
                  value = clampedMb.toFloat(),
                  onValueChange = { v -> onUpdateBand(band.index, v.roundToInt()) },
                  valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("eq_band_slider_${band.index}")
                )
                Text(
                  text = "%+.1f dB".format(clampedMb / 100f),
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.accent,
                  modifier = Modifier.width(52.dp)
                )
              }
            }
          }

          // L/R Stereo Balance
          SettingsGroupCard(
            title = "Stereo L / R Balance",
            trailing = {
              PillButton(
                onClick = { onUpdateBalance(0f) },
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("eq_balance_center_button")
              ) {
                Text("Center", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
              }
            }
          ) {
            val balPct = (settings.eq.stereoBalance * 100f).roundToInt()
            val balLabel = when {
              balPct < -2 -> "Left ${-balPct}%"
              balPct > 2 -> "Right $balPct%"
              else -> "Centered"
            }
            Text(balLabel, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
            StyledSlider(
              value = settings.eq.stereoBalance,
              onValueChange = onUpdateBalance,
              valueRange = -1f..1f,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("eq_stereo_balance_slider")
            )
          }

          // Spatial Audio + Tone Clarity
          SettingsGroupCard(title = "Spatial Audio & Tone") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(strings.spatialAudio, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = settings.eq.spatialAudioEnabled,
                onCheckedChange = { checked ->
                  onUpdateSettings { it.copy(eq = it.eq.copy(spatialAudioEnabled = checked)) }
                },
                modifier = Modifier.testTag("eq_spatial_switch")
              )
            }
            if (settings.eq.spatialAudioEnabled) {
              Text(
                text = "Spatial width (${(settings.eq.spatialAudioStrength / 10f).roundToInt()}%)",
                fontSize = 11.sp,
                color = palette.muted
              )
              StyledSlider(
                value = settings.eq.spatialAudioStrength.toFloat(),
                onValueChange = { v ->
                  onUpdateSettings { it.copy(eq = it.eq.copy(spatialAudioStrength = v.roundToInt())) }
                },
                valueRange = 0f..1000f,
                modifier = Modifier.fillMaxWidth()
              )
            }
            Text(
              text = "Bass Boost (${(settings.eq.bassBoostStrength / 10f).roundToInt()}%)",
              fontSize = 11.sp,
              color = palette.muted
            )
            StyledSlider(
              value = settings.eq.bassBoostStrength.toFloat(),
              onValueChange = { v ->
                onUpdateSettings { it.copy(eq = it.eq.copy(bassBoostStrength = v.roundToInt())) }
              },
              valueRange = 0f..1000f,
              modifier = Modifier.fillMaxWidth()
            )
            Text(
              text = "Loudness Gain (+${"%.1f".format(settings.eq.loudnessGainMb / 100f)} dB)",
              fontSize = 11.sp,
              color = palette.muted
            )
            StyledSlider(
              value = settings.eq.loudnessGainMb.toFloat(),
              onValueChange = { v ->
                onUpdateSettings { it.copy(eq = it.eq.copy(loudnessGainMb = v.roundToInt())) }
              },
              valueRange = 0f..1000f,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }
  }
}

@Composable
fun ReplayStatsDialog(
  stats: ReplayStatsSnapshot,
  onResetStats: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabLabels = listOf("Top Songs", "Artists", "Albums", "Genres")

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f, maxWidth = 440.dp))
        .heightIn(max = modalBounds.modalMaxHeight(580.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.replayStatsTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
            Text(
              text = "${stats.totalPlays} plays • ${formatDurationLong(stats.totalListenMs)}",
              fontSize = 11.5.sp,
              color = palette.accent,
              fontWeight = FontWeight.SemiBold
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("replay_stats_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          tabLabels.forEachIndexed { idx, label ->
            PillButton(
              onClick = { selectedTab = idx },
              primary = selectedTab == idx,
              minHeight = 36.dp,
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        LazyColumn(
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          when (selectedTab) {
            0 -> {
              if (stats.topSongs.isEmpty()) {
                item {
                  Text("Play songs to build your listening stats.", fontSize = 12.sp, color = palette.muted)
                }
              } else {
                items(stats.topSongs, key = { it.signature }) { item ->
                  ReplayStatRow(
                    title = item.title,
                    subtitle = item.artist,
                    metric = "${item.playCount} plays • ${formatDurationLong(item.totalMs)}"
                  )
                }
              }
            }
            else -> {
              val groups = when (selectedTab) {
                1 -> stats.topArtists
                2 -> stats.topAlbums
                else -> stats.topGenres
              }
              if (groups.isEmpty()) {
                item {
                  Text("No listening history in this category yet.", fontSize = 12.sp, color = palette.muted)
                }
              } else {
                items(groups, key = { it.name }) { group ->
                  ReplayStatRow(
                    title = group.name,
                    subtitle = formatDurationLong(group.totalMs),
                    metric = "${group.playCount} plays"
                  )
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          PillButton(
            onClick = onResetStats,
            danger = true,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("replay_stats_reset_button")
          ) {
            Text(strings.resetStats, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onDismiss,
            primary = true,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Text(strings.closeLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun ReplayStatRow(title: String, subtitle: String, metric: String) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(palette.bg.copy(alpha = 0.45f))
      .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(subtitle, fontSize = 11.sp, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(metric, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.accent)
  }
}

private fun formatDurationLong(ms: Long): String {
  val mins = (ms / 60_000L).coerceAtLeast(0L)
  val hrs = mins / 60L
  return if (hrs > 0L) "${hrs}h ${mins % 60L}m" else "${mins}m"
}

@Composable
fun DiagnosticsReportDialog(
  reportText: String,
  onDismiss: () -> Unit,
  onCopied: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current
  val context = LocalContext.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.94f, maxWidth = 480.dp))
        .heightIn(max = modalBounds.modalMaxHeight(600.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(strings.diagnosticsTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }
        Box(
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bg.copy(alpha = 0.72f))
            .border(1.dp, palette.subtleBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .verticalScroll(rememberScrollState())
        ) {
          Text(
            text = reportText,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            color = palette.text
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
          PillButton(
            onClick = {
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cm?.setPrimaryClip(ClipData.newPlainText("artSie Diagnostics", reportText))
              onCopied()
            },
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text("Copy", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = {
              val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "artSie Music pro Diagnostics")
                putExtra(Intent.EXTRA_TEXT, reportText)
              }
              context.startActivity(Intent.createChooser(intent, "Share Diagnostics"))
            },
            primary = true,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text("Share", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun YtQualityPickerDialog(
  mode: String,
  settings: AppSettings,
  networkTransport: NetworkTransportType,
  onSelect: (YouTubeAudioQuality) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current

  val (title, activeSelection, footerNote) = when (mode) {
    "wifi" -> Triple(
      strings.onWifi,
      settings.ytWifiAudioQuality,
      if (networkTransport == NetworkTransportType.WIFI_UNMETERED) "While on Wi-Fi (${strings.inUseBadge})" else "While on Wi-Fi"
    )
    "mobile" -> Triple(
      strings.onMobileData,
      settings.ytMobileAudioQuality,
      if (networkTransport == NetworkTransportType.MOBILE_METERED) "While on mobile data (${strings.inUseBadge})" else "While on mobile data"
    )
    else -> Triple(strings.downloadQuality, settings.downloadQuality, "Used for offline saved tracks")
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.90f, maxWidth = 420.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }
        YouTubeAudioQuality.entries.forEachIndexed { idx, quality ->
          if (idx > 0) HorizontalDivider(color = palette.subtleBorder.copy(alpha = 0.4f))
          val selected = quality == activeSelection
          val desc = when (quality) {
            YouTubeAudioQuality.AUTO_BEST -> "Best available adaptive stream • Auto rate"
            YouTubeAudioQuality.M4A_HIGH -> "AAC / M4A up to 256 kbps • Wide compatibility"
            YouTubeAudioQuality.OPUS_MAX -> "Opus / WebM ~160 kbps • Crisp efficiency"
            YouTubeAudioQuality.DATA_SAVER -> "~64 kbps • Smallest data footprint"
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable {
                onSelect(quality)
                onDismiss()
              }
              .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(quality.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              Text(desc, fontSize = 11.sp, color = palette.muted)
            }
            if (selected) {
              Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accent)
            }
          }
        }
        Text(footerNote, fontSize = 11.sp, color = palette.muted)
      }
    }
  }
}

@Composable
fun LanguagePickerDialog(
  selectedCode: String,
  onSelect: (AppLanguageOption) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current
  val activeOption = AppLanguageOption.fromCode(selectedCode)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.90f, maxWidth = 400.dp))
        .heightIn(max = modalBounds.modalMaxHeight(540.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(strings.appLanguageTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }
        LazyColumn(
          modifier = Modifier.weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          items(AppLanguageOption.entries, key = { it.name }) { lang ->
            val selected = lang == activeOption
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) palette.accentSoft else palette.bg.copy(alpha = 0.35f))
                .clickable {
                  onSelect(lang)
                  onDismiss()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("lang_option_${lang.code.ifBlank { "system" }}"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Text(lang.nativeLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                if (lang.label != lang.nativeLabel) {
                  Text(lang.label, fontSize = 10.5.sp, color = palette.muted)
                }
              }
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.accent)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun CachedSongsDialog(
  cachedSongs: List<CachedSongEntry>,
  totalBytes: Long,
  onEvictSong: (String) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f, maxWidth = 440.dp))
        .heightIn(max = modalBounds.modalMaxHeight(560.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Cached Songs", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
            Text(
              text = "${cachedSongs.size} entries • ${formatMb(totalBytes)}",
              fontSize = 11.sp,
              color = palette.muted
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text)
          }
        }
        if (cachedSongs.isEmpty()) {
          Text(
            text = "No cached online tracks right now.",
            fontSize = 12.sp,
            color = palette.muted,
            modifier = Modifier.padding(vertical = 16.dp)
          )
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(cachedSongs, key = { it.cacheKey }) { entry ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(palette.bg.copy(alpha = 0.45f))
                  .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                  Text(entry.title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(
                    text = "${entry.artist.ifBlank { "Online" }} • ${formatMb(entry.cachedBytes)}",
                    fontSize = 10.5.sp,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                IconButton(onClick = { onEvictSong(entry.cacheKey) }) {
                  Icon(AppIcons.DeleteOutline, contentDescription = "Remove cached track", tint = palette.muted)
                }
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          PillButton(
            onClick = onClearAll,
            danger = true,
            enabled = cachedSongs.isNotEmpty(),
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Text(strings.clearSongCache, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onDismiss,
            primary = true,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Text(strings.closeLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

internal fun formatMb(bytes: Long): String {
  val mb = bytes / (1024.0 * 1024.0)
  return if (mb < 0.1 && bytes > 0L) {
    "${(bytes / 1024L).coerceAtLeast(1L)} KB"
  } else {
    String.format(Locale.US, "%.1f MB", mb)
  }
}
