package com.hzedu.recruit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val RadarRed = Color(0xFFC4716A)
val Teal = Color(0xFF5E8F86)
val Amber = Color(0xFFC4925A)
val Ink = Color(0xFF3E3A36)
val Paper = Color(0xFFF6F1EC)
val Card = Color(0xFFFFFBF8)
val Muted = Color(0xFF9A918A)

private val LightColors = lightColorScheme(
    primary = RadarRed,
    onPrimary = Color.White,
    secondary = Amber,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE7B2AC),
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
