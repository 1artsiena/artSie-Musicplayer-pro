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
  val muted: Color = Color(0xFF64748B),
  val border: Color = Color(0xFFE2E8F0),
  val accent: Color = DefaultAccent,
  val onAccent: Color = Color.White,
  val accentSoft: Color = DefaultAccent.copy(alpha = 0.16f),
  val teal: Color = DefaultTeal,
  val tealSoft: Color = DefaultTeal.copy(alpha = 0.18f),
  val glassCardSurface: Color = Color.White.copy(alpha = 0.72f),
  val glassTileSurface: Color = Color.White.copy(alpha = 0.56f),
  val glassBorder: Color = Color.White.copy(alpha = 0.72f),
  val elevatedSurfaceTop: Color = Color.White,
  val elevatedSurfaceBottom: Color = Color(0xFFF8FAFC),
  val cardHighlight: Color = Color.White.copy(alpha = 0.85f),
  val softShadowColor: Color = Color(0xFF0F172A).copy(alpha = 0.11f),
  val isGlassActive: Boolean = false,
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
  val hasBackdrop = !isLandscape || showBgInLandscape
  val isGlassActive = glassEnabled && hasBackdrop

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

  val luminousCardLight = Color(
    red = (cardColor.red * 0.95f + 0.05f).coerceIn(0f, 1f),
    green = (cardColor.green * 0.95f + 0.05f).coerceIn(0f, 1f),
    blue = (cardColor.blue * 0.96f + 0.04f).coerceIn(0f, 1f),
    alpha = 1f
  )

  val glassCard = when {
    !glassEnabled -> if (isDark) cardColor else luminousCardLight
    hasBackdrop -> resolvedCardTint.copy(alpha = glassCardOpacity.coerceIn(0.24f, 0.96f))
    // Without a wallpaper/cover backdrop, render a crisp opaque luminous card surface
    else -> if (isDark) cardColor else luminousCardLight
  }

  val glassTile = when {
    !glassEnabled -> if (isDark) {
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
    hasBackdrop -> resolvedTileTint.copy(alpha = glassTileOpacity.coerceIn(0.22f, 0.94f))
    else -> Color(
      red = (cardColor.red * 0.65f + resolvedTileTint.red * 0.35f),
      green = (cardColor.green * 0.65f + resolvedTileTint.green * 0.35f),
      blue = (cardColor.blue * 0.65f + resolvedTileTint.blue * 0.35f),
      alpha = 1f
    )
  }

  val crispBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFE2E8F0)
  val gBorder = if (isGlassActive) {
    if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.82f)
  } else if (!isDark) {
    Color(0xFFE2E8F0)
  } else {
    crispBorder
  }

  val elevatedTop = if (isDark) {
    Color(
      red = (cardColor.red * 1.08f).coerceIn(0f, 1f),
      green = (cardColor.green * 1.08f).coerceIn(0f, 1f),
      blue = (cardColor.blue * 1.08f).coerceIn(0f, 1f),
      alpha = if (isGlassActive) glassTile.alpha else 1f
    )
  } else {
    if (isGlassActive) Color.White.copy(alpha = 0.86f) else Color.White
  }
  val elevatedBottom = if (isDark) {
    glassTile
  } else {
    Color(
      red = (cardColor.red * 0.72f + bgColor.red * 0.28f),
      green = (cardColor.green * 0.72f + bgColor.green * 0.28f),
      blue = (cardColor.blue * 0.72f + bgColor.blue * 0.28f),
      alpha = if (isGlassActive) 0.72f else 1f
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
    glassCardSurface = glassCard,
    glassTileSurface = glassTile,
    glassBorder = gBorder,
    elevatedSurfaceTop = elevatedTop,
    elevatedSurfaceBottom = elevatedBottom,
    cardHighlight = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.88f),
    softShadowColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF0F172A).copy(alpha = 0.10f),
    isGlassActive = isGlassActive,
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
