package com.prod.contentnews.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppWindowWidth {
    Compact,
    Medium,
    Expanded,
}

data class ContentLayout(
    val windowWidth: AppWindowWidth,
    val useNavigationRail: Boolean,
    val expandedLayout: Boolean,
    val horizontalPadding: Dp,
) {
    companion object {
        fun fromWidth(maxWidth: Dp): ContentLayout {
            val windowWidth = when {
                maxWidth < 600.dp -> AppWindowWidth.Compact
                maxWidth < 840.dp -> AppWindowWidth.Medium
                else -> AppWindowWidth.Expanded
            }
            return ContentLayout(
                windowWidth = windowWidth,
                useNavigationRail = windowWidth == AppWindowWidth.Expanded,
                expandedLayout = windowWidth != AppWindowWidth.Compact,
                horizontalPadding = when (windowWidth) {
                    AppWindowWidth.Compact -> Dimens.ScreenHorizontal
                    AppWindowWidth.Medium -> Dimens.ScreenHorizontalWide
                    AppWindowWidth.Expanded -> 24.dp
                },
            )
        }
    }
}

@Composable
fun rememberContentLayout(maxWidth: Dp): ContentLayout =
    remember(maxWidth) { ContentLayout.fromWidth(maxWidth) }
