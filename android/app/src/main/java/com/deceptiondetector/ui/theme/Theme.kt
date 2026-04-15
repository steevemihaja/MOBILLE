package com.deceptiondetector.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF67E8F9),
    onPrimary = Color(0xFF06202A),
    primaryContainer = Color(0xFF103845),
    onPrimaryContainer = Color(0xFFD9FBFF),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF2D1B00),
    secondaryContainer = Color(0xFF463315),
    onSecondaryContainer = Color(0xFFFFE7B3),
    tertiary = Color(0xFF86EFAC),
    onTertiary = Color(0xFF00210E),
    tertiaryContainer = Color(0xFF123825),
    onTertiaryContainer = Color(0xFFC9F6D6),
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0A0A),
    errorContainer = Color(0xFF5A1616),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF06111E),
    onBackground = Color(0xFFE5EEF8),
    surface = Color(0xFF0C1826),
    onSurface = Color(0xFFE5EEF8),
    surfaceVariant = Color(0xFF142235),
    onSurfaceVariant = Color(0xFFC6D2DF),
    outline = Color(0xFF4A617D),
    outlineVariant = Color(0xFF213346),
    scrim = Color(0xFF000000)
)

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF0E7490),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF042F3A),
    secondary = Color(0xFFD97706),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE1B0),
    onSecondaryContainer = Color(0xFF4A2800),
    tertiary = Color(0xFF15803D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFF7D7),
    onTertiaryContainer = Color(0xFF052E12),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9D6D0),
    onErrorContainer = Color(0xFF410A08),
    background = Color(0xFFF5F8FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6EEF5),
    onSurfaceVariant = Color(0xFF40566D),
    outline = Color(0xFF70839A),
    outlineVariant = Color(0xFFC4D2E0),
    scrim = Color(0xFF000000)
)

@Composable
fun DeceptionDetectorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
