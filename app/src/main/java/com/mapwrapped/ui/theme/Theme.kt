package com.mapwrapped.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF1DB954),
    onPrimary = Color(0xFF0A0A0C),
    secondary = Color(0xFFFF4D8D),
    tertiary = Color(0xFF00D4FF),
    background = Color(0xFF09090D),
    surface = Color(0xFF14141C),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFB6B6C7)
)

@Composable
fun MapWrappedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
