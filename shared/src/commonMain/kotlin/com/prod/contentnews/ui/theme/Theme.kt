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
    onPrimary = Color(0xFF102447),
    primaryContainer = AccentSoftDark,
    onPrimaryContainer = ChargeRedDark,
    inversePrimary = ChargeRed,
    secondary = FeedCardMutedDark,
    onSecondary = FeedCanvasDark,
    secondaryContainer = Color(0xFF2A3548),
    onSecondaryContainer = FeedCardInkDark,
    tertiary = SparkCitronDark,
    onTertiary = Color(0xFF2B1C08),
    tertiaryContainer = Color(0xFF4A331A),
    onTertiaryContainer = Color(0xFFFFD992),
    background = FeedCanvasDark,
    onBackground = FeedCardInkDark,
    surface = FeedCardSurfaceDark,
    onSurface = FeedCardInkDark,
    surfaceVariant = Color(0xFF2A3548),
    onSurfaceVariant = FeedCardMutedDark,
    outline = FeedCardMutedDark,
    outlineVariant = Color(0xFF40516B),
    surfaceDim = FeedCanvasDark,
    surfaceBright = Color(0xFF35445B),
    surfaceContainerLowest = Color(0xFF0C111A),
    surfaceContainerLow = FeedCardSurfaceDark,
    surfaceContainer = Color(0xFF222D3E),
    surfaceContainerHigh = Color(0xFF2A3548),
    surfaceContainerHighest = Color(0xFF35445B),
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
    secondaryContainer = Color(0xFFE5EDFF),
    onSecondaryContainer = FeedCardInk,
    tertiary = SparkCitron,
    onTertiary = Color(0xFF2B1C08),
    tertiaryContainer = Color(0xFFFFE7B8),
    onTertiaryContainer = Color(0xFF63410B),
    background = FeedCanvasLight,
    onBackground = FeedCardInk,
    surface = FeedCardSurface,
    onSurface = FeedCardInk,
    surfaceVariant = Color(0xFFEAF0F9),
    onSurfaceVariant = FeedCardMuted,
    outline = FeedCardMuted,
    outlineVariant = Color(0xFFCCD6E6),
    surfaceDim = Color(0xFFDCE4F0),
    surfaceBright = FeedCardSurface,
    surfaceContainerLowest = FeedCardSurface,
    surfaceContainerLow = Color(0xFFFAFBFF),
    surfaceContainer = FeedCanvasLight,
    surfaceContainerHigh = Color(0xFFEAF0F9),
    surfaceContainerHighest = Color(0xFFDCE4F0),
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
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(22.dp),
                extraLarge = RoundedCornerShape(28.dp),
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
