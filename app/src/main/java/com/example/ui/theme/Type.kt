package com.example.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LyricsFontOption
import com.example.model.LyricsSettings
import java.io.File
import java.util.concurrent.ConcurrentHashMap

val InterFontFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
  Font(R.font.inter, FontWeight.Bold),
  Font(R.font.inter, FontWeight.ExtraBold)
)

val PoppinsFontFamily = FontFamily(
  Font(R.font.poppins, FontWeight.Normal),
  Font(R.font.poppins, FontWeight.SemiBold),
  Font(R.font.poppins, FontWeight.Bold)
)

val PlayfairFontFamily = FontFamily(
  Font(R.font.playfair_display, FontWeight.SemiBold),
  Font(R.font.playfair_display, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Medium),
  Font(R.font.jetbrains_mono, FontWeight.Bold)
)

fun LyricsFontOption.toFontFamily(): FontFamily =
  when (this) {
    LyricsFontOption.INTER -> InterFontFamily
    LyricsFontOption.POPPINS -> PoppinsFontFamily
    LyricsFontOption.PLAYFAIR -> PlayfairFontFamily
    LyricsFontOption.SERIF -> FontFamily.Serif
    LyricsFontOption.MONO -> JetBrainsMonoFontFamily
  }

private val customFontCache = ConcurrentHashMap<String, FontFamily>()

fun resolveLyricsFontFamily(ls: LyricsSettings): FontFamily {
  val customId = ls.activeCustomFontId
  if (customId.isNotBlank()) {
    val entry = ls.customFonts.firstOrNull { it.id == customId }
    if (entry != null && entry.filePath.isNotBlank()) {
      customFontCache[entry.filePath]?.let { return it }
      val loaded = runCatching {
        val file = File(entry.filePath)
        if (file.exists() && file.isFile && file.length() > 0L) {
          FontFamily(Typeface.createFromFile(file))
        } else {
          null
        }
      }.getOrNull()
      if (loaded != null) {
        customFontCache[entry.filePath] = loaded
        return loaded
      }
    }
  }
  return ls.font.toFontFamily()
}

fun evictCachedCustomFont(filePath: String) {
  if (filePath.isNotBlank()) {
    customFontCache.remove(filePath)
  }
}

fun activeLyricsFontLabel(ls: LyricsSettings): String {
  if (ls.activeCustomFontId.isNotBlank()) {
    val match = ls.customFonts.firstOrNull { it.id == ls.activeCustomFontId }
    if (match != null) return match.name
  }
  return ls.font.label
}

val Typography = Typography(
  headlineSmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.3).sp
  ),
  titleLarge = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 24.sp
  ),
  titleMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 15.sp,
    lineHeight = 20.sp
  ),
  bodyLarge = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 21.sp
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp
  ),
  labelMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp
  ),
  labelSmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp
  )
)
