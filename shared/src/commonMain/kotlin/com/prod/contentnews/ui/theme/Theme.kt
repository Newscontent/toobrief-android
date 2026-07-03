package com.prod.contentnews.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = NewsBlue80,
    onPrimary = Ink90,
    secondary = CivicGreen80,
    tertiary = WarmGold80,
    background = Ink90,
    surface = Color(0xFF172033),
    surfaceVariant = Color(0xFF233047),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFD5DCE8),
    error = Color(0xFFFFB4AB),
)

private val LightColorScheme = lightColorScheme(
    primary = NewsBlue40,
    onPrimary = Color.White,
    secondary = CivicGreen40,
    tertiary = WarmGold40,
    background = Ink10,
    surface = Color.White,
    surfaceVariant = Ink20,
    onSurface = Ink90,
    onSurfaceVariant = Ink80,
    error = AlertRed40,
)

@Composable
fun ContentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = scaledTypography(textScale),
        content = content,
    )
}
