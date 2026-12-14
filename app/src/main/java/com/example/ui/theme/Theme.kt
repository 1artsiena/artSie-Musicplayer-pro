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
  val muted: Color = Color(0xFF94A3B8),
  val border: Color = Color.White.copy(alpha = 0.14f),
  val accent: Color = DefaultAccent,
  val onAccent: Color = Color.White,
  val accentSoft: Color = DefaultAccent.copy(alpha = 0.18f),
  val teal: Color = DefaultTeal,
  val tealSoft: Color = DefaultTeal.copy(alpha = 0.18f),
  val tileSurface: Color = Color(0xFF0E1019),
  val subtleBorder: Color = Color.White.copy(alpha = 0.14f),
  val elevatedSurfaceTop: Color = Color(0xFF151825),
  val elevatedSurfaceBottom: Color = Color(0xFF0E1019),
  val cardHighlight: Color = Color.White.copy(alpha = 0.12f),
  val softShadowColor: Color = Color.Black.copy(alpha = 0.35f),
  val isDark: Boolean = true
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
  val hasBackdrop = !isLandscape || showBgInLandscape

  val resolvedTileSurface = if (isDark) {
    Color(
      red = (cardColor.red * 0.55f + bgColor.red * 0.45f),
      green = (cardColor.green * 0.55f + bgColor.green * 0.45f),
      blue = (cardColor.blue * 0.55f + bgColor.blue * 0.45f),
      alpha = 1f
    )
  } else {
    Color(
      red = (cardColor.red * 0.80f + bgColor.red * 0.20f),
      green = (cardColor.green * 0.80f + bgColor.green * 0.20f),
      blue = (cardColor.blue * 0.80f + bgColor.blue * 0.20f),
      alpha = 1f
    )
  }

  val crispBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFE2E8F0)

  val elevatedTop = if (isDark) {
    Color(
      red = (cardColor.red * 1.08f).coerceIn(0f, 1f),
      green = (cardColor.green * 1.08f).coerceIn(0f, 1f),
      blue = (cardColor.blue * 1.08f).coerceIn(0f, 1f),
      alpha = 1f
    )
  } else {
    Color.White
  }
  val elevatedBottom = if (isDark) {
    resolvedTileSurface
  } else {
    Color(
      red = (cardColor.red * 0.72f + bgColor.red * 0.28f),
      green = (cardColor.green * 0.72f + bgColor.green * 0.28f),
      blue = (cardColor.blue * 0.72f + bgColor.blue * 0.28f),
      alpha = 1f
    )
  }

  return PlayerPalette(
    bg = bgColor,
    card = cardColor,
    text = textColor,
    muted = if (isDark) Color(0xFF94A3B8) else if (hasBackdrop) Color(0xFF475569) else Color(0xFF64748B),
    border = crispBorder,
    accent = accentColor,
    onAccent = accentColor.contrastOnAccent(),
    accentSoft = accentColor.copy(alpha = if (isDark) 0.18f else 0.13f),
    teal = tealColor,
    tealSoft = tealColor.copy(alpha = if (isDark) 0.18f else 0.14f),
    tileSurface = resolvedTileSurface,
    subtleBorder = crispBorder,
    elevatedSurfaceTop = elevatedTop,
    elevatedSurfaceBottom = elevatedBottom,
    cardHighlight = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.88f),
    softShadowColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF0F172A).copy(alpha = 0.10f),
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
    val isLandscape = maxWidth > maxHeight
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
          surfaceVariant = palette.tileSurface,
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
          surfaceVariant = palette.tileSurface,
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
