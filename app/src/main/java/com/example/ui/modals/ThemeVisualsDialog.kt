package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.THEME_PRESETS
import com.example.model.ThemeConfig
import com.example.model.ThemePreset
import com.example.ui.components.ColorSwatchButton
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSlider
import com.example.ui.components.StyledSwitch
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeVisualsDialog(
  themeConfig: ThemeConfig,
  onDismiss: () -> Unit,
  onSelectPreset: (ThemePreset) -> Unit,
  onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit,
  onPickWallpaperImage: () -> Unit,
  onPickFallbackCoverImage: () -> Unit,
  onPickBgVideo: () -> Unit,
  onRemoveBgVideo: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp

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
          Text("Theme & Visuals", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(30.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .border(1.dp, palette.border, CircleShape)
              .testTag("theme_modal_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Theme & Visuals", tint = palette.text, modifier = Modifier.size(16.dp))
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          // Theme Presets + Custom Palette in one compact block
          SettingsGroupCard(title = "Presets & Palette") {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              THEME_PRESETS.forEach { preset ->
                val selected = themeConfig.name == preset.name
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.accentSoft else palette.card)
                    .border(
                      width = if (selected) 1.5.dp else 1.dp,
                      color = if (selected) palette.accent else palette.border,
                      shape = CircleShape
                    )
                    .clickable { onSelectPreset(preset) }
                    .testTag("theme_preset_${preset.name.lowercase().replace(" ", "_")}")
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                  Text(
                    text = preset.name,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) palette.accent else palette.text
                  )
                }
              }
            }

            HorizontalDivider(color = palette.border)

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              ColorSwatchButton("BG", themeConfig.bgHex) { hex ->
                onUpdateTheme { it.copy(name = "Custom", bgHex = hex) }
              }
              ColorSwatchButton("Card", themeConfig.cardHex) { hex ->
                onUpdateTheme { it.copy(name = "Custom", cardHex = hex) }
              }
              ColorSwatchButton("Text", themeConfig.textHex) { hex ->
                onUpdateTheme { it.copy(name = "Custom", textHex = hex) }
              }
              ColorSwatchButton("Accent", themeConfig.accentHex) { hex ->
                onUpdateTheme { it.copy(name = "Custom", accentHex = hex) }
              }
              ColorSwatchButton("Teal", themeConfig.tealHex) { hex ->
                onUpdateTheme { it.copy(name = "Custom", tealHex = hex) }
              }
            }
          }

          // Background Image, Cover BG & Default Cover Art combined cleanly
          SettingsGroupCard(title = "Backdrop & Default Cover Art") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Music Cover as Background", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = themeConfig.useCoverBg,
                onCheckedChange = { checked -> onUpdateTheme { it.copy(useCoverBg = checked) } }
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Wallpaper in Landscape Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = themeConfig.showBgInLandscape,
                onCheckedChange = { checked -> onUpdateTheme { it.copy(showBgInLandscape = checked) } },
                modifier = Modifier.testTag("theme_landscape_wallpaper_switch")
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Wallpaper", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillButton(
                  onClick = onPickWallpaperImage,
                  primary = true,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_choose_wallpaper_button")
                ) {
                  Text("Choose", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                PillButton(
                  onClick = { onUpdateTheme { it.copy(customBgPath = "") } },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_clear_wallpaper_button")
                ) {
                  Text("Default", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Video as BGV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                if (themeConfig.customBgVideoPath.isNotBlank()) {
                  Text(
                    text = "Video active",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.teal
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillButton(
                  onClick = onPickBgVideo,
                  primary = true,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_choose_bg_video_button")
                ) {
                  Text("Choose", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                PillButton(
                  onClick = onRemoveBgVideo,
                  enabled = themeConfig.customBgVideoPath.isNotBlank(),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_remove_bg_video_button")
                ) {
                  Text("Remove", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Default Cover", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillButton(
                  onClick = onPickFallbackCoverImage,
                  primary = true,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_upload_cover_button")
                ) {
                  Text("Upload", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                PillButton(
                  onClick = { onUpdateTheme { it.copy(customFallbackCoverPath = "") } },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("theme_use_artsie_logo_button")
                ) {
                  Text("artSie Art", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Blur (${themeConfig.bgBlurDp.roundToInt()}dp)", fontSize = 11.sp, color = palette.muted)
                StyledSlider(
                  value = themeConfig.bgBlurDp,
                  onValueChange = { v -> onUpdateTheme { it.copy(bgBlurDp = v) } },
                  valueRange = 0f..30f
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("Dimmer (${(themeConfig.bgDimAlpha * 100).roundToInt()}%)", fontSize = 11.sp, color = palette.muted)
                StyledSlider(
                  value = themeConfig.bgDimAlpha,
                  onValueChange = { v -> onUpdateTheme { it.copy(bgDimAlpha = v) } },
                  valueRange = 0f..0.85f
                )
              }
            }
          }

          // Frosted Glass Surfaces
          SettingsGroupCard(title = "Frosted Glass Surfaces") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
              StyledSwitch(
                checked = themeConfig.glassEnabled,
                onCheckedChange = { checked -> onUpdateTheme { it.copy(glassEnabled = checked) } }
              )
              Text("Blur", fontSize = 11.sp, color = palette.muted)
              StyledSlider(
                value = themeConfig.glassBlurDp,
                onValueChange = { v -> onUpdateTheme { it.copy(glassBlurDp = v) } },
                valueRange = 0f..32f,
                modifier = Modifier.weight(1f)
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              ColorSwatchButton("Card", themeConfig.glassCardTintHex) { hex ->
                onUpdateTheme { it.copy(glassCardTintHex = hex) }
              }
              Text("${(themeConfig.glassCardOpacity * 100).roundToInt()}%", fontSize = 11.sp, color = palette.muted)
              StyledSlider(
                value = themeConfig.glassCardOpacity,
                onValueChange = { v -> onUpdateTheme { it.copy(glassCardOpacity = v) } },
                valueRange = 0.1f..0.95f,
                modifier = Modifier.weight(1f)
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              ColorSwatchButton("Tile", themeConfig.glassTileTintHex) { hex ->
                onUpdateTheme { it.copy(glassTileTintHex = hex) }
              }
              Text("${(themeConfig.glassTileOpacity * 100).roundToInt()}%", fontSize = 11.sp, color = palette.muted)
              StyledSlider(
                value = themeConfig.glassTileOpacity,
                onValueChange = { v -> onUpdateTheme { it.copy(glassTileOpacity = v) } },
                valueRange = 0.1f..0.95f,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }
      }
    }
  }
}
