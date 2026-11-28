package com.tenri.daftarbelanja.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D9488),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF14B8A6),
    onSecondary = Color(0xFF0F172A),
    tertiary = Color(0xFFEA580C),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF0FDFA),
    onBackground = Color(0xFF134E4A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF134E4A),
    surfaceVariant = Color(0xFFE8F1F4),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    tertiary = Color(0xFFFB923C),
    onTertiary = Color(0xFF431407),
    background = Color(0xFF042F2E),
    onBackground = Color(0xFFCCFBF1),
    surface = Color(0xFF115E59),
    onSurface = Color(0xFFCCFBF1),
    surfaceVariant = Color(0xFF134E4A),
    onSurfaceVariant = Color(0xFF99F6E4),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

@Composable
fun DaftarBelanjaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
