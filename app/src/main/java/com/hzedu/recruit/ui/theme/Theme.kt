package com.hzedu.recruit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF0E6B56)
val Amber = Color(0xFF9A5B00)
val Ink = Color(0xFF1B2838)
val Paper = Color(0xFFF4F1EA)
val Card = Color(0xFFFFFCF7)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    secondary = Amber,
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8ED9C8),
    onPrimary = Color(0xFF08352B),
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
