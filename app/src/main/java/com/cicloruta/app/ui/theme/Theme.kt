package com.cicloruta.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF00E676),
    onPrimary = Color(0xFF00220E),
    secondary = Color(0xFF00E5FF),
    onSecondary = Color(0xFF00232B),
    background = Color(0xFF0B0F12),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF12181D),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1F2A31),
    onSurfaceVariant = Color(0xFFCFD8DC),
    error = Color(0xFFFF5252),
    onError = Color(0xFF1A0000)
)

@Composable
fun CicloRutaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
