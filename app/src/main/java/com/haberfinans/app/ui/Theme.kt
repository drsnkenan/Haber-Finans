package com.haberfinans.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.haberfinans.app.data.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF0B6E77), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EEF0), onPrimaryContainer = Color(0xFF00363B),
    background = Color(0xFFF6F7F9), onBackground = Color(0xFF151A22),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF151A22),
    surfaceVariant = Color(0xFFEDEFF2), onSurfaceVariant = Color(0xFF4F5866),
    outline = Color(0xFFD5D9E0), outlineVariant = Color(0xFFE3E6EB),
    error = Color(0xFFB42318),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5CC6CF), onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF163A3F), onPrimaryContainer = Color(0xFFD5EEF0),
    background = Color(0xFF0F1318), onBackground = Color(0xFFE8ECF1),
    surface = Color(0xFF181D24), onSurface = Color(0xFFE8ECF1),
    surfaceVariant = Color(0xFF232A33), onSurfaceVariant = Color(0xFFA9B2BF),
    outline = Color(0xFF3A434F), outlineVariant = Color(0xFF2A313B),
    error = Color(0xFFFF8A80),
)

@Composable
fun HaberTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
