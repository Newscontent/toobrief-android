package com.prod.contentnews.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.prod.contentnews.shared.generated.resources.Res
import com.prod.contentnews.shared.generated.resources.manrope_bold
import com.prod.contentnews.shared.generated.resources.manrope_medium
import com.prod.contentnews.shared.generated.resources.manrope_regular
import com.prod.contentnews.shared.generated.resources.manrope_semibold
import com.prod.contentnews.shared.generated.resources.newsreader_bold
import com.prod.contentnews.shared.generated.resources.newsreader_medium
import com.prod.contentnews.shared.generated.resources.newsreader_regular
import com.prod.contentnews.shared.generated.resources.newsreader_semibold
import org.jetbrains.compose.resources.Font

/** @deprecated Pulse uses Manrope everywhere; kept for binary compatibility. */
@Composable
fun lumenSerifFamily(): FontFamily = FontFamily(
    Font(Res.font.newsreader_regular, weight = FontWeight.Normal),
    Font(Res.font.newsreader_medium, weight = FontWeight.Medium),
    Font(Res.font.newsreader_semibold, weight = FontWeight.SemiBold),
    Font(Res.font.newsreader_bold, weight = FontWeight.Bold),
)

@Composable
fun lumenSansFamily(): FontFamily = FontFamily(
    Font(Res.font.manrope_regular, weight = FontWeight.Normal),
    Font(Res.font.manrope_medium, weight = FontWeight.Medium),
    Font(Res.font.manrope_semibold, weight = FontWeight.SemiBold),
    Font(Res.font.manrope_bold, weight = FontWeight.Bold),
)

/** Editorial type: expressive Newsreader headings, compact Manrope controls and body. */
@Composable
fun sparkTypography(scale: Float = 1f): Typography = lumenTypography(scale)

/** @deprecated Prefer [sparkTypography]. */
@Composable
fun lumenTypography(scale: Float = 1f): Typography {
    val sans = lumenSansFamily()
    val editorial = lumenSerifFamily()
    return remember(sans, editorial, scale) {
        val s = scale.coerceIn(0.85f, 1.4f)
        Typography(
            headlineMedium = TextStyle(
                fontFamily = editorial,
                fontWeight = FontWeight.Bold,
                fontSize = (28 * s).sp,
                lineHeight = (34 * s).sp,
                letterSpacing = (-0.2).sp,
            ),
            headlineSmall = TextStyle(
                fontFamily = editorial,
                fontWeight = FontWeight.Bold,
                fontSize = (24 * s).sp,
                lineHeight = (30 * s).sp,
                letterSpacing = (-0.15).sp,
            ),
            titleLarge = TextStyle(
                fontFamily = editorial,
                fontWeight = FontWeight.Bold,
                fontSize = (22 * s).sp,
                lineHeight = (28 * s).sp,
                letterSpacing = (-0.1).sp,
            ),
            titleMedium = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Bold,
                fontSize = (18 * s).sp,
                lineHeight = (24 * s).sp,
            ),
            titleSmall = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = (14 * s).sp,
                lineHeight = (20 * s).sp,
            ),
            bodyLarge = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Normal,
                fontSize = (16.5f * s).sp,
                lineHeight = (25 * s).sp,
                letterSpacing = 0.sp,
            ),
            bodyMedium = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Normal,
                fontSize = (15 * s).sp,
                lineHeight = (22 * s).sp,
                letterSpacing = 0.sp,
            ),
            bodySmall = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Medium,
                fontSize = (12.5f * s).sp,
                lineHeight = (18 * s).sp,
            ),
            labelLarge = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = (14 * s).sp,
                lineHeight = (20 * s).sp,
            ),
            labelMedium = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Medium,
                fontSize = (12 * s).sp,
                lineHeight = (16 * s).sp,
            ),
            labelSmall = TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.Medium,
                fontSize = (11 * s).sp,
                lineHeight = (14 * s).sp,
            ),
        )
    }
}

/** Fallback non-composable typography (system) for previews / tests that cannot load Res fonts. */
val Typography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.5.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
)

fun scaledTypography(scale: Float): Typography {
    if (scale == 1f) return Typography
    return Typography.copy(
        headlineMedium = Typography.headlineMedium.copy(fontSize = (28 * scale).sp, lineHeight = (34 * scale).sp),
        headlineSmall = Typography.headlineSmall.copy(fontSize = (24 * scale).sp, lineHeight = (30 * scale).sp),
        titleLarge = Typography.titleLarge.copy(fontSize = (22 * scale).sp, lineHeight = (28 * scale).sp),
        titleMedium = Typography.titleMedium.copy(fontSize = (18 * scale).sp, lineHeight = (24 * scale).sp),
        bodyLarge = Typography.bodyLarge.copy(fontSize = (16.5f * scale).sp, lineHeight = (25 * scale).sp),
        bodyMedium = Typography.bodyMedium.copy(fontSize = (15 * scale).sp, lineHeight = (22 * scale).sp),
    )
}
