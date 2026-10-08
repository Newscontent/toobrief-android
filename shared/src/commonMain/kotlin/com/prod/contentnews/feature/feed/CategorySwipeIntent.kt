package com.prod.contentnews.feature.feed

import kotlin.math.abs

/** Leave ambiguous diagonals to the vertical pager; require a deliberate category swipe. */
internal fun hasHorizontalCategoryIntent(dx: Float, dy: Float, touchSlop: Float): Boolean =
    abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.35f
