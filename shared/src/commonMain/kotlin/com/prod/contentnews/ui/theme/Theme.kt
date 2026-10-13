package com.prod.contentnews.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val DarkColorScheme = darkColorScheme(
    primary = ChargeRedDark,
    onPrimary = Color(0xFF041820),
    primaryContainer = AccentSoftDark,
    onPrimaryContainer = ChargeRedDark,
    inversePrimary = ChargeRed,
    secondary = FeedCardMutedDark,
    onSecondary = FeedCanvasDark,
    secondaryContainer = Color(0xFF1C222B),
    onSecondaryContainer = FeedCardInkDark,
    tertiary = SparkCitronDark,
    onTertiary = Color(0xFF1A2208),
    tertiaryContainer = Color(0xFF2A3210),
    onTertiaryContainer = SparkCitronDark,
    background = FeedCanvasDark,
    onBackground = FeedCardInkDark,
    surface = FeedCardSurfaceDark,
    onSurface = FeedCardInkDark,
    surfaceVariant = Color(0xFF1C222B),
    onSurfaceVariant = FeedCardMutedDark,
    outline = FeedCardMutedDark,
    outlineVariant = Color(0xFF2A313C),
    surfaceDim = FeedCanvasDark,
    surfaceBright = Color(0xFF2A313C),
    surfaceContainerLowest = Color(0xFF080A0D),
    surfaceContainerLow = FeedCardSurfaceDark,
    surfaceContainer = Color(0xFF181C24),
    surfaceContainerHigh = Color(0xFF1C222B),
    surfaceContainerHighest = Color(0xFF262C36),
    surfaceTint = Color.Transparent,
    inverseSurface = FeedCardInkDark,
    inverseOnSurface = FeedCanvasDark,
    error = DangerRedDark,
    onError = Color(0xFF380B08),
    errorContainer = Color(0xFF51231F),
    onErrorContainer = Color(0xFFFFDAD5),
)

internal val LightColorScheme = lightColorScheme(
    primary = ChargeRed,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = ChargeRed,
    inversePrimary = ChargeRedDark,
    secondary = FeedCardMuted,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E8EF),
    onSecondaryContainer = FeedCardInk,
    tertiary = SparkCitron,
    onTertiary = Color(0xFF1A2208),
    tertiaryContainer = Color(0xFFEEF8C4),
    onTertiaryContainer = Color(0xFF3A4A0C),
    background = FeedCanvasLight,
    onBackground = FeedCardInk,
    surface = FeedCardSurface,
    onSurface = FeedCardInk,
    surfaceVariant = Color(0xFFE4E8EF),
    onSurfaceVariant = FeedCardMuted,
    outline = FeedCardMuted,
    outlineVariant = Color(0xFFCDD3DC),
    surfaceDim = Color(0xFFD8DDE6),
    surfaceBright = FeedCardSurface,
    surfaceContainerLowest = FeedCardSurface,
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = FeedCanvasLight,
    surfaceContainerHigh = Color(0xFFE4E8EF),
    surfaceContainerHighest = Color(0xFFD8DDE6),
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
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalSparkReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (useLatinFonts) sparkTypography(textScale) else scaledTypography(textScale),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(6.dp),
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
                extraLarge = RoundedCornerShape(24.dp),
            ),
            content = content,
        )
    }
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
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) ChargeRedDark else ChargeRed

@Composable
fun accentSoftColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) AccentSoftDark else AccentSoft

/** Citron reward accent — streaks, learned sparks, ritual complete only. */
@Composable
fun sparkRewardColor(): Color =
    if (MaterialTheme.colorScheme.background.relativeLuminance() < 0.5f) SparkCitronDark else SparkCitron

@Composable
fun Color.relativeLuminance(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}
