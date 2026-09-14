package com.prod.contentnews.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * When true, Spark micro-reward bursts (Brief Spark, Save Pulse) are skipped.
 * Color state (citron check, filled bookmark) still applies.
 * Wire from system reduce-motion when platform API is available; default false.
 */
val LocalSparkReduceMotion = staticCompositionLocalOf { false }
