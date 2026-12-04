package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val DefaultBg = Color(0xFFF3F4F6)
val DefaultCard = Color(0xFFFFFFFF)
val DefaultText = Color(0xFF111827)
val DefaultAccent = Color(0xFFF500D6)
val DefaultTeal = Color(0xFF00D8FF)

val DarkPlayerTop = Color(0xFF5E4B7D)
val DarkPlayerMid = Color(0xFF3D3456)
val DarkPlayerBottom = Color(0xFF28213B)
val ArtSieNavy = Color(0xFF15192B)
val ArtSieCyan = Color(0xFF3FE0D0)
val ArtSieBlue = Color(0xFF53A8E2)
val ArtSieViolet = Color(0xFF7B61FF)
val DangerRed = Color(0xFFEF4444)
val FavoritePink = Color(0xFFFF4D8D)

fun Color.isDarkColor(): Boolean = luminance() < 0.45f
fun Color.contrastOnAccent(): Color = if (luminance() > 0.65f) Color(0xFF111827) else Color.White
