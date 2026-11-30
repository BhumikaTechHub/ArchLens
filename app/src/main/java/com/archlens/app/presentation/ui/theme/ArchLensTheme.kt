package com.archlens.app.presentation.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B5CE2),
    onPrimary = Color.White,
    secondary = Color(0xFF64748B),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF171923),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171923),
    surfaceVariant = Color(0xFFF0F1F7),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE5E7EB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B8CFF),
    onPrimary = Color(0xFF171638),
    secondary = Color(0xFFA0AEC0),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF151C2E),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF202A40),
    onSurfaceVariant = Color(0xFFA0AEC0),
    outline = Color(0xFF293247)
)

@Composable
fun ArchLensTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
