package com.prod.contentnews.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    secondary = CivicGreen80,
    tertiary = WarmGold80,
    background = FeedCanvasDark,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFD5DCE8),
    outline = Color(0xFF9AA4B2),
    outlineVariant = Color(0xFF3A3A3A),
    error = Color(0xFFFFB4AB),
)

private val LightColorScheme = lightColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    secondary = CivicGreen40,
    tertiary = WarmGold40,
    background = FeedCanvasLight,
    onBackground = Ink90,
    surface = Color.White,
    onSurface = Ink90,
    surfaceVariant = Ink20,
    onSurfaceVariant = Ink80,
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFFD1D5DB),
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

@Composable
fun feedCanvasColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) FeedCanvasDark else FeedCanvasLight

@Composable
fun feedCardSurfaceColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) FeedCardSurfaceDark else FeedCardSurface

@Composable
fun feedCardInkColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) FeedCardInkDark else FeedCardInk

@Composable
fun feedCardMutedColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) FeedCardMutedDark else FeedCardMuted

@Composable
fun Color.relativeLuminance(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}
