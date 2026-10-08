package com.prod.contentnews.feature.feed

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategorySwipeIntentTest {
    @Test fun diagonalAndVerticalSwipesDoNotChangeCategory() {
        assertFalse(hasHorizontalCategoryIntent(22f, 20f, 8f))
        assertFalse(hasHorizontalCategoryIntent(-22f, -20f, 8f))
        assertFalse(hasHorizontalCategoryIntent(10f, 70f, 8f))
    }
    @Test fun deliberateHorizontalSwipesWorkInBothDirectionsButSmallMovesDoNot() {
        assertTrue(hasHorizontalCategoryIntent(70f, 10f, 8f))
        assertTrue(hasHorizontalCategoryIntent(-70f, 10f, 8f))
        assertFalse(hasHorizontalCategoryIntent(5f, 0f, 8f))
    }
}
