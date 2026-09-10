package com.prod.contentnews.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val DarkColorScheme = darkColorScheme(
    primary = SignalTealDark,
    onPrimary = Color(0xFF0B0D10),
    primaryContainer = AccentSoftDark,
    onPrimaryContainer = SignalTealDark,
    inversePrimary = SignalTeal,
    secondary = FeedCardMutedDark,
    onSecondary = FeedCanvasDark,
    secondaryContainer = Color(0xFF303332),
    onSecondaryContainer = FeedCardInkDark,
    tertiary = SignalTealDark,
    onTertiary = FeedCanvasDark,
    tertiaryContainer = AccentSoftDark,
    onTertiaryContainer = SignalTealDark,
    background = FeedCanvasDark,
    onBackground = FeedCardInkDark,
    surface = FeedCardSurfaceDark,
    onSurface = FeedCardInkDark,
    surfaceVariant = Color(0xFF252827),
    onSurfaceVariant = FeedCardMutedDark,
    outline = FeedCardMutedDark,
    outlineVariant = Color(0xFF343836),
    surfaceDim = FeedCanvasDark,
    surfaceBright = Color(0xFF383C3A),
    surfaceContainerLowest = Color(0xFF0D0F0E),
    surfaceContainerLow = FeedCardSurfaceDark,
    surfaceContainer = Color(0xFF202321),
    surfaceContainerHigh = Color(0xFF292C2A),
    surfaceContainerHighest = Color(0xFF343836),
    surfaceTint = Color.Transparent,
    inverseSurface = FeedCardInkDark,
    inverseOnSurface = FeedCanvasDark,
    error = DangerRedDark,
    onError = Color(0xFF380B08),
    errorContainer = Color(0xFF51231F),
    onErrorContainer = Color(0xFFFFDAD5),
)

internal val LightColorScheme = lightColorScheme(
    primary = SignalTeal,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = SignalTeal,
    inversePrimary = SignalTealDark,
    secondary = FeedCardMuted,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9ECEA),
    onSecondaryContainer = FeedCardInk,
    tertiary = SignalTeal,
    onTertiary = Color.White,
    tertiaryContainer = AccentSoft,
    onTertiaryContainer = SignalTeal,
    background = FeedCanvasLight,
    onBackground = FeedCardInk,
    surface = FeedCardSurface,
    onSurface = FeedCardInk,
    surfaceVariant = Color(0xFFEDF0EE),
    onSurfaceVariant = FeedCardMuted,
    outline = FeedCardMuted,
    outlineVariant = Color(0xFFDDE2DE),
    surfaceDim = Color(0xFFE1E5E2),
    surfaceBright = FeedCardSurface,
    surfaceContainerLowest = FeedCardSurface,
    surfaceContainerLow = Color(0xFFF8FAF8),
    surfaceContainer = FeedCanvasLight,
    surfaceContainerHigh = Color(0xFFEBEEEB),
    surfaceContainerHighest = Color(0xFFE4E8E4),
    surfaceTint = Color.Transparent,
    inverseSurface = FeedCardInk,
    inverseOnSurface = FeedCardSurface,
    error = DangerRed,
    onError = Color.White,
    errorContainer = Color(0xFFFCEAE7),
    onErrorContainer = Color(0xFF81251D),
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
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(6.dp),
            medium = RoundedCornerShape(8.dp),
            large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(16.dp),
        ),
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
