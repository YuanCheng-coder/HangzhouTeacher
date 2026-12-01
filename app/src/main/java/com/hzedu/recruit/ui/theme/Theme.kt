package com.hzedu.recruit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RadarRed = Color(0xFFFF2442)
val Teal = Color(0xFFFF2442)
val Amber = Color(0xFFFF8F1F)
val Far = Color(0xFF8C8C8C)
val Ink = Color(0xFFF2F2F2)
val Paper = Color(0xFF121212)
val Card = Color(0xFF1E1E1E)
val Muted = Color(0xFF8E8E8E)
val Sage = Color(0xFF3A2228)
val ChipFill = Color(0xFF2A2A2A)
private val Body = Color(0xFFC7C7C7)
private val Divider = Color(0xFF2C2C2C)

private val AppType = Typography(
    headlineSmall = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp, color = Ink),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

private val DarkColors = darkColorScheme(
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
    outline = Divider,
    outlineVariant = Divider,
    surfaceTint = Color.Transparent,
)

@Composable
fun HzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppType,
        content = content,
    )
}
