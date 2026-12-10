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

val MontserratFontFamily = FontFamily(
  Font(R.font.montserrat, FontWeight.Normal),
  Font(R.font.montserrat, FontWeight.Medium),
  Font(R.font.montserrat, FontWeight.SemiBold),
  Font(R.font.montserrat, FontWeight.Bold),
  Font(R.font.montserrat, FontWeight.ExtraBold),
  Font(R.font.montserrat, FontWeight.Black)
)

val BebasNeueFontFamily = FontFamily(
  Font(R.font.bebas_neue, FontWeight.Normal),
  Font(R.font.bebas_neue, FontWeight.Medium),
  Font(R.font.bebas_neue, FontWeight.SemiBold),
  Font(R.font.bebas_neue, FontWeight.Bold),
  Font(R.font.bebas_neue, FontWeight.ExtraBold),
  Font(R.font.bebas_neue, FontWeight.Black)
)

val OswaldFontFamily = FontFamily(
  Font(R.font.oswald, FontWeight.Normal),
  Font(R.font.oswald, FontWeight.Medium),
  Font(R.font.oswald, FontWeight.SemiBold),
  Font(R.font.oswald, FontWeight.Bold),
  Font(R.font.oswald, FontWeight.ExtraBold),
  Font(R.font.oswald, FontWeight.Black)
)

val CinzelFontFamily = FontFamily(
  Font(R.font.cinzel, FontWeight.Normal),
  Font(R.font.cinzel, FontWeight.Medium),
  Font(R.font.cinzel, FontWeight.SemiBold),
  Font(R.font.cinzel, FontWeight.Bold),
  Font(R.font.cinzel, FontWeight.ExtraBold),
  Font(R.font.cinzel, FontWeight.Black)
)

val SpaceGroteskFontFamily = FontFamily(
  Font(R.font.space_grotesk, FontWeight.Normal),
  Font(R.font.space_grotesk, FontWeight.Medium),
  Font(R.font.space_grotesk, FontWeight.SemiBold),
  Font(R.font.space_grotesk, FontWeight.Bold),
  Font(R.font.space_grotesk, FontWeight.ExtraBold),
  Font(R.font.space_grotesk, FontWeight.Black)
)

val PlusJakartaFontFamily = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold),
  Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Black)
)

val BodoniModaFontFamily = FontFamily(
  Font(R.font.bodoni_moda, FontWeight.Normal),
  Font(R.font.bodoni_moda, FontWeight.Medium),
  Font(R.font.bodoni_moda, FontWeight.SemiBold),
  Font(R.font.bodoni_moda, FontWeight.Bold),
  Font(R.font.bodoni_moda, FontWeight.ExtraBold),
  Font(R.font.bodoni_moda, FontWeight.Black)
)

val InstrumentSerifFontFamily = FontFamily(
  Font(R.font.instrument_serif, FontWeight.Normal),
  Font(R.font.instrument_serif, FontWeight.Medium),
  Font(R.font.instrument_serif, FontWeight.SemiBold),
  Font(R.font.instrument_serif, FontWeight.Bold),
  Font(R.font.instrument_serif, FontWeight.ExtraBold),
  Font(R.font.instrument_serif, FontWeight.Black)
)

fun LyricsFontOption.toFontFamily(): FontFamily =
  when (this) {
    LyricsFontOption.INTER -> InterFontFamily
    LyricsFontOption.POPPINS -> PoppinsFontFamily
    LyricsFontOption.MONTSERRAT -> MontserratFontFamily
    LyricsFontOption.BEBAS_NEUE -> BebasNeueFontFamily
    LyricsFontOption.OSWALD -> OswaldFontFamily
    LyricsFontOption.SPACE_GROTESK -> SpaceGroteskFontFamily
    LyricsFontOption.PLUS_JAKARTA -> PlusJakartaFontFamily
    LyricsFontOption.PLAYFAIR -> PlayfairFontFamily
    LyricsFontOption.CINZEL -> CinzelFontFamily
    LyricsFontOption.BODONI_MODA -> BodoniModaFontFamily
    LyricsFontOption.INSTRUMENT_SERIF -> InstrumentSerifFontFamily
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
    fontFamily = PlusJakartaFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 22.sp,
    lineHeight = 27.sp,
    letterSpacing = (-0.45).sp
  ),
  titleLarge = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.25).sp
  ),
  titleMedium = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 15.5.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.15).sp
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
