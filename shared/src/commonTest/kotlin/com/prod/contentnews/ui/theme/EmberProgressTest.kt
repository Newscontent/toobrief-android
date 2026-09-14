package com.prod.contentnews.ui.theme

import kotlin.test.Test
import kotlin.test.assertTrue

class EmberProgressTest {
    @Test
    fun emberProgressIsMonotonicAndBounded() {
        var previous = -1f
        listOf(0f, 0.2f, 0.5f, 0.7f, 0.85f, 1f).forEach { raw ->
            val visual = emberProgressVisual(raw)
            assertTrue(visual in 0f..1f, "visual $visual out of range for raw $raw")
            assertTrue(visual >= previous - 0.001f, "non-monotonic at $raw")
            previous = visual
        }
        // Goal-gradient: late progress should jump more than early (visual at 1 > visual at 0.5 * 2 roughly)
        val mid = emberProgressVisual(0.5f)
        val late = emberProgressVisual(0.9f)
        assertTrue(late > mid, "late progress should exceed mid")
    }
}
