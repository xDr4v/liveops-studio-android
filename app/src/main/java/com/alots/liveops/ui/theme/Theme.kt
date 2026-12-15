package com.alots.liveops.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.alots.liveops.R

// Paleta tomada de public/styles.css del LiveOpsDashboard ("Forest Canopy & Brass Chrome").
object Palette {
    val Forest950 = Color(0xFF0A1510)
    val Forest900 = Color(0xFF102119)
    val Forest850 = Color(0xFF162C21)
    val Forest800 = Color(0xFF1E3B2D)
    val Forest700 = Color(0xFF28503D)
    val Forest600 = Color(0xFF33664E)
    val Forest500 = Color(0xFF458264)

    val Canvas = Color(0xFFF3ECDC)
    val Card = Color(0xFFFCF8EF)
    val Elevated = Color(0xFFFFFDF8)
    val Sunken = Color(0xFFEDE3CE)
    val Tint = Color(0xFFF6EFE0)

    val Ink900 = Color(0xFF261A13)
    val Ink700 = Color(0xFF4A372B)
    val Ink500 = Color(0xFF735C4D)
    val Ink400 = Color(0xFF967F6E)
    val Border = Color(0x2666472F)
    val BorderStrong = Color(0x4766472F)

    val Brass500 = Color(0xFFD59F42)
    val Brass400 = Color(0xFFEBB95E)
    val Brass300 = Color(0xFFF7D996)
    val Brass700 = Color(0xFF8F6219)
    val Amber600 = Color(0xFFCF6F2B)
    val Amber500 = Color(0xFFE0823D)
    val Crimson600 = Color(0xFFB33C34)
    val Crimson700 = Color(0xFF8F2922)
    val Emerald500 = Color(0xFF3D8B5E)
    val Sky500 = Color(0xFF4B7EB5)
    val Wisteria500 = Color(0xFF866BB8)
    val Rose500 = Color(0xFFCC6D7E)
}

val Fredoka = FontFamily(
    Font(R.font.fredoka, FontWeight.Normal),
    Font(R.font.fredoka, FontWeight.Medium),
    Font(R.font.fredoka, FontWeight.SemiBold),
    Font(R.font.fredoka, FontWeight.Bold),
)

private val colors = lightColorScheme(
    primary = Palette.Forest700,
    onPrimary = Color.White,
    primaryContainer = Palette.Forest800,
    onPrimaryContainer = Palette.Brass300,
    secondary = Palette.Brass500,
    onSecondary = Palette.Ink900,
    tertiary = Palette.Wisteria500,
    background = Palette.Canvas,
    onBackground = Palette.Ink900,
    surface = Palette.Card,
    onSurface = Palette.Ink900,
    surfaceVariant = Palette.Sunken,
    onSurfaceVariant = Palette.Ink500,
    surfaceContainerHighest = Palette.Sunken,
    surfaceContainerHigh = Palette.Tint,
    surfaceContainer = Palette.Card,
    surfaceContainerLow = Palette.Card,
    outline = Palette.BorderStrong,
    outlineVariant = Palette.Border,
    error = Palette.Crimson600,
    onError = Color.White,
)

private val typography = Typography().let { t ->
    t.copy(
        headlineMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
        headlineSmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp),
        titleLarge = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
        labelSmall = t.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
    )
}

@Composable
fun LiveOpsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
