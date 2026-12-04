package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.ThemeConfig

@Immutable
data class PlayerPalette(
  val bg: Color = DefaultBg,
  val card: Color = DefaultCard,
  val text: Color = DefaultText,
  val muted: Color = Color(0xFF6B7280),
  val border: Color = Color(0xFFE5E7EB),
  val accent: Color = DefaultAccent,
  val onAccent: Color = Color.White,
  val accentSoft: Color = DefaultAccent.copy(alpha = 0.16f),
  val teal: Color = DefaultTeal,
  val tealSoft: Color = DefaultTeal.copy(alpha = 0.18f),
  val glassCardSurface: Color = Color.White.copy(alpha = 0.56f),
  val glassTileSurface: Color = Color.White.copy(alpha = 0.42f),
  val glassBorder: Color = Color.White.copy(alpha = 0.62f),
  val isDark: Boolean = false
)

@Immutable
data class ModalViewportBounds(
  val portraitBaseWidth: Dp = 390.dp,
  val availableHeight: Dp = 780.dp
) {
  fun modalWidth(fraction: Float = 0.92f, maxWidth: Dp = 420.dp): Dp =
    (portraitBaseWidth * fraction).coerceAtMost(maxWidth)

  fun modalMaxHeight(preferredMax: Dp): Dp =
    (availableHeight * 0.90f).coerceAtMost(preferredMax).coerceAtLeast(240.dp)
}

val LocalPlayerPalette = compositionLocalOf { PlayerPalette() }
val LocalThemeConfig = compositionLocalOf { ThemeConfig() }
val LocalAppSettings = compositionLocalOf { AppSettings() }
val LocalModalViewportBounds = compositionLocalOf { ModalViewportBounds() }

fun ThemeConfig.toPlayerPalette(isLandscape: Boolean = false): PlayerPalette {
  val bgColor = Color(bgHex)
  val cardColor = Color(cardHex)
  val textColor = Color(textHex)
  val accentColor = Color(accentHex)
  val tealColor = Color(tealHex)
  val isDark = bgColor.isDarkColor()
  val hasBackdrop = (useCoverBg || customBgPath.isNotBlank() || customBgVideoPath.isNotBlank()) && (!isLandscape || showBgInLandscape)

  // Avoid applying a bright-white glass tint on dark themes if tint was never customized
  val resolvedCardTint = if (isDark && glassCardTintHex == 0xFFFFFFFFL) cardColor else Color(glassCardTintHex)
  val resolvedTileTint = if (isDark && glassTileTintHex == 0xFFFFFFFFL) {
    Color(
      red = (cardColor.red * 0.65f + bgColor.red * 0.35f),
      green = (cardColor.green * 0.65f + bgColor.green * 0.35f),
      blue = (cardColor.blue * 0.65f + bgColor.blue * 0.35f),
      alpha = 1f
    )
  } else if (!isDark && glassTileTintHex == 0xFFFFFFFFL) {
    Color(0xFFF8FAFC)
  } else {
    Color(glassTileTintHex)
  }

  val glassCard = when {
    !glassEnabled -> cardColor
    hasBackdrop -> resolvedCardTint.copy(alpha = glassCardOpacity.coerceIn(0.18f, 0.96f))
    // Without a wallpaper/cover backdrop, render a crisp opaque card surface so nested layers never bleed or ghost
    else -> cardColor
  }

  val glassTile = when {
    !glassEnabled -> Color(
      red = (cardColor.red * 0.45f + bgColor.red * 0.55f),
      green = (cardColor.green * 0.45f + bgColor.green * 0.55f),
      blue = (cardColor.blue * 0.45f + bgColor.blue * 0.55f),
      alpha = 1f
    )
    hasBackdrop -> resolvedTileTint.copy(alpha = glassTileOpacity.coerceIn(0.16f, 0.92f))
    // Clean subtle contrast tile inside the crisp card (matches reference UI cleanly)
    else -> Color(
      red = (cardColor.red * 0.55f + resolvedTileTint.red * 0.45f),
      green = (cardColor.green * 0.55f + resolvedTileTint.green * 0.45f),
      blue = (cardColor.blue * 0.55f + resolvedTileTint.blue * 0.45f),
      alpha = 1f
    )
  }

  val crispBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFE5E7EB)
  val gBorder = if (glassEnabled && hasBackdrop) {
    if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.62f)
  } else {
    crispBorder
  }

  return PlayerPalette(
    bg = bgColor,
    card = cardColor,
    text = textColor,
    muted = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280),
    border = crispBorder,
    accent = accentColor,
    onAccent = accentColor.contrastOnAccent(),
    accentSoft = accentColor.copy(alpha = 0.16f),
    teal = tealColor,
    tealSoft = tealColor.copy(alpha = 0.18f),
    glassCardSurface = glassCard,
    glassTileSurface = glassTile,
    glassBorder = gBorder,
    isDark = isDark
  )
}

@Composable
fun MyApplicationTheme(
  themeConfig: ThemeConfig = ThemeConfig(),
  appSettings: AppSettings = AppSettings(),
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isLandscape = maxWidth > maxHeight || maxWidth >= 840.dp
    val palette = remember(themeConfig, isLandscape) {
      themeConfig.toPlayerPalette(isLandscape = isLandscape)
    }
    val colorScheme = remember(palette) {
      if (palette.isDark) {
        darkColorScheme(
          primary = palette.accent,
          onPrimary = palette.onAccent,
          secondary = palette.teal,
          background = palette.bg,
          onBackground = palette.text,
          surface = palette.card,
          onSurface = palette.text,
          surfaceVariant = palette.glassTileSurface,
          onSurfaceVariant = palette.muted,
          surfaceContainer = palette.card,
          surfaceContainerLow = palette.card,
          surfaceContainerHigh = palette.card,
          surfaceContainerHighest = palette.card,
          surfaceContainerLowest = palette.card,
          outline = palette.border
        )
      } else {
        lightColorScheme(
          primary = palette.accent,
          onPrimary = palette.onAccent,
          secondary = palette.teal,
          background = palette.bg,
          onBackground = palette.text,
          surface = palette.card,
          onSurface = palette.text,
          surfaceVariant = palette.glassTileSurface,
          onSurfaceVariant = palette.muted,
          surfaceContainer = palette.card,
          surfaceContainerLow = palette.card,
          surfaceContainerHigh = palette.card,
          surfaceContainerHighest = palette.card,
          surfaceContainerLowest = palette.card,
          outline = palette.border
        )
      }
    }

    CompositionLocalProvider(
      LocalPlayerPalette provides palette,
      LocalThemeConfig provides themeConfig,
      LocalAppSettings provides appSettings
    ) {
      MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
      )
    }
  }
}
