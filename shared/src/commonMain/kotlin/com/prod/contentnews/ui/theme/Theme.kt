package com.prod.contentnews.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SignalTealDark,
    onPrimary = Color(0xFF0B0D10),
    secondary = CivicGreen80,
    tertiary = WarmGold80,
    background = FeedCanvasDark,
    onBackground = FeedCardInkDark,
    surface = FeedCardSurfaceDark,
    onSurface = FeedCardInkDark,
    surfaceVariant = Color(0xFF1E242B),
    onSurfaceVariant = FeedCardMutedDark,
    outline = FeedCardMutedDark,
    outlineVariant = Color(0xFF2A3138),
    error = DangerRedDark,
)

private val LightColorScheme = lightColorScheme(
    primary = SignalTeal,
    onPrimary = Color.White,
    secondary = CivicGreen40,
    tertiary = WarmGold40,
    background = FeedCanvasLight,
    onBackground = FeedCardInk,
    surface = FeedCardSurface,
    onSurface = FeedCardInk,
    surfaceVariant = Color(0xFFE6E8EC),
    onSurfaceVariant = FeedCardMuted,
    outline = FeedCardMuted,
    outlineVariant = Color(0xFFD0D3D8),
    error = DangerRed,
)

@Composable
fun ContentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    textScale: Float = 1f,
    useLatinFonts: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = if (useLatinFonts) lumenTypography(textScale) else scaledTypography(textScale),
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
fun feedAccentColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) SignalTealDark else SignalTeal

@Composable
fun accentSoftColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) AccentSoftDark else AccentSoft

@Composable
fun Color.relativeLuminance(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}
