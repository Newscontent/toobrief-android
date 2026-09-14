package com.prod.contentnews.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

class ThemeContrastTest {
    @Test
    fun lightThemeTextMeetsNormalTextContrast() {
        assertTextContrast(LightColorScheme)
    }

    @Test
    fun darkThemeTextMeetsNormalTextContrast() {
        assertTextContrast(DarkColorScheme)
    }

    private fun assertTextContrast(colors: ColorScheme) {
        val pairs = listOf(
            Triple("body", colors.onSurface, colors.surface),
            Triple("metadata", colors.onSurfaceVariant, colors.surface),
            Triple("canvas metadata", colors.onSurfaceVariant, colors.background),
            Triple("primary button", colors.onPrimary, colors.primary),
            Triple("selected control", colors.onPrimaryContainer, colors.primaryContainer),
            Triple("secondary button", colors.onSecondary, colors.secondary),
            Triple("error", colors.error, colors.surface),
            Triple("error container", colors.onErrorContainer, colors.errorContainer),
            Triple("reward container", colors.onTertiaryContainer, colors.tertiaryContainer),
            Triple("on reward", colors.onTertiary, colors.tertiary),
        )
        pairs.forEach { (name, foreground, background) ->
            val foregroundLuminance = luminance(foreground)
            val backgroundLuminance = luminance(background)
            val ratio = (max(foregroundLuminance, backgroundLuminance) + 0.05) /
                (min(foregroundLuminance, backgroundLuminance) + 0.05)
            assertTrue(ratio >= 4.5, "$name contrast was $ratio; expected at least 4.5:1")
        }
    }

    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double = if (channel <= 0.04045f) {
            channel.toDouble() / 12.92
        } else {
            ((channel.toDouble() + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }
}