package com.tenri.daftarbelanja.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenri.daftarbelanja.R

private val Rubik = FontFamily(
    Font(R.font.rubik_regular, FontWeight.Normal),
    Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_semibold, FontWeight.SemiBold),
    Font(R.font.rubik_bold, FontWeight.Bold),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        letterSpacing = (-0.75).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Rubik,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.1.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1877F2),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = Color(0xFF174EA6),
    inversePrimary = Color(0xFFA8C7FA),
    secondary = Color(0xFFF7B928),
    onSecondary = Color(0xFF3D2E00),
    secondaryContainer = Color(0xFFFFF3CD),
    onSecondaryContainer = Color(0xFF5C4400),
    tertiary = Color(0xFF31A24C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD9F2E1),
    onTertiaryContainer = Color(0xFF0E3D1C),
    background = Color(0xFFF0F2F5),
    onBackground = Color(0xFF050505),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF050505),
    surfaceVariant = Color(0xFFE4E6EB),
    onSurfaceVariant = Color(0xFF65676B),
    surfaceTint = Color(0xFF1877F2),
    inverseSurface = Color(0xFF1C1E21),
    inverseOnSurface = Color(0xFFF5F6F7),
    error = Color(0xFFE41E3F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE7E9),
    onErrorContainer = Color(0xFF8A1024),
    outline = Color(0xFFCED0D4),
    outlineVariant = Color(0xFFDADDE1),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADDE1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF0F2F5),
    surfaceContainerHigh = Color(0xFFE9EBEE),
    surfaceContainerHighest = Color(0xFFE4E6EB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2D88FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1D3A5F),
    onPrimaryContainer = Color(0xFFA8C7FA),
    inversePrimary = Color(0xFF1877F2),
    secondary = Color(0xFFF7B928),
    onSecondary = Color(0xFF2B1A00),
    secondaryContainer = Color(0xFF4A3A0A),
    onSecondaryContainer = Color(0xFFFDE7B8),
    tertiary = Color(0xFF42B72A),
    onTertiary = Color(0xFF062D0F),
    tertiaryContainer = Color(0xFF14401C),
    onTertiaryContainer = Color(0xFFB7F0C0),
    background = Color(0xFF18191A),
    onBackground = Color(0xFFE4E6EB),
    surface = Color(0xFF242526),
    onSurface = Color(0xFFE4E6EB),
    surfaceVariant = Color(0xFF3A3B3C),
    onSurfaceVariant = Color(0xFFB0B3B8),
    surfaceTint = Color(0xFF2D88FF),
    inverseSurface = Color(0xFFE4E6EB),
    inverseOnSurface = Color(0xFF18191A),
    error = Color(0xFFF02849),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF5B1414),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF3E4042),
    outlineVariant = Color(0xFF2D2F31),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A3B3C),
    surfaceDim = Color(0xFF18191A),
    surfaceContainerLowest = Color(0xFF131415),
    surfaceContainerLow = Color(0xFF1E1F20),
    surfaceContainer = Color(0xFF242526),
    surfaceContainerHigh = Color(0xFF2D2F31),
    surfaceContainerHighest = Color(0xFF3A3B3C),
)

@Composable
fun DaftarBelanjaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
