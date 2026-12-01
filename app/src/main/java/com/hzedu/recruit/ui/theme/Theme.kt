package com.hzedu.recruit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RadarRed = Color(0xFFFF2442)
val Teal = Color(0xFFFF2442)
val Amber = Color(0xFFFF8F1F)
val Far = Color(0xFF8C8C8C)
val Ink = Color(0xFF333333)
val Paper = Color(0xFFF7F7F8)
val Card = Color(0xFFFFFFFF)
val Muted = Color(0xFF999999)
val Sage = Color(0xFFFFF0F2)
val ChipFill = Color(0xFFF5F5F5)
private val Body = Color(0xFF666666)

private val AppType = Typography(
    headlineSmall = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp, color = Ink),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

private val LightColors = lightColorScheme(
    primary = RadarRed,
    onPrimary = Color.White,
    primaryContainer = Sage,
    onPrimaryContainer = RadarRed,
    secondary = RadarRed,
    onSecondary = Color.White,
    secondaryContainer = Sage,
    onSecondaryContainer = RadarRed,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = ChipFill,
    onSurfaceVariant = Body,
    outline = Muted,
    outlineVariant = ChipFill,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF6B81),
    onPrimary = Color(0xFF3B2422),
    secondary = Color(0xFFE6B15A),
    onSecondary = Color(0xFF3A2500),
    background = Color(0xFF121816),
    onBackground = Color(0xFFF4F1EA),
    surface = Color(0xFF1C2421),
    onSurface = Color(0xFFF4F1EA),
)

@Composable
fun HzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppType,
        content = content,
    )
}
