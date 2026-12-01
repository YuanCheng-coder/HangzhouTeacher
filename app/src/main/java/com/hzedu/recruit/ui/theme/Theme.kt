package com.hzedu.recruit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
        content = content,
    )
}
