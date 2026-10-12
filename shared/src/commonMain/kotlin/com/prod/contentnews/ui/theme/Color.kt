package com.prod.contentnews.ui.theme

import androidx.compose.ui.graphics.Color

val NewsBlue80 = Color(0xFF9BCBFF)
val CivicGreen80 = Color(0xFFA6DDB3)
val WarmGold80 = Color(0xFFFFD98A)
val Ink10 = Color(0xFFF7F9FC)
val Ink20 = Color(0xFFE7ECF3)
val Ink80 = Color(0xFF263241)
val Ink90 = Color(0xFF111827)

val NewsBlue40 = Color(0xFF1267B3)
val CivicGreen40 = Color(0xFF1E7D3F)
val WarmGold40 = Color(0xFF9B6200)

/** Danger / breaking only — never for selected hubs, nav, or primary CTAs. */
val DangerRed = Color(0xFFB42318)
val DangerRedDark = Color(0xFFF97066)
val AlertRed40 = DangerRed

/**
 * Spark System — muted ink-teal palette (calm, print-like; no neon accents).
 * TOB launcher mark stays [TobMarkRed]; soft amber for streaks only.
 */
val SparkOcean = Color(0xFF2A6F6A)
val SparkOceanDark = Color(0xFF8FB9B4)
val AccentSoft = Color(0xFFE4EFED)
val AccentSoftDark = Color(0xFF243C3A)

/** Launcher / splash TOB tile only — not product chrome. */
val TobMarkRed = Color(0xFFE30613)

/** @deprecated Prefer [SparkOcean]. Name kept so call sites compile. */
val ChargeRed = SparkOcean
/** @deprecated Prefer [SparkOceanDark]. */
val ChargeRedDark = SparkOceanDark

val SparkCitron = Color(0xFFC9954A)
val SparkCitronDark = Color(0xFFD4AE6E)

/** @deprecated Use SparkOcean / FeedAccent. Kept for gradual migration. */
val SignalTeal = SparkOcean
/** @deprecated Use SparkOceanDark. */
val SignalTealDark = SparkOceanDark
/** @deprecated Use SparkOcean / FeedAccent. */
val BrandRed = SparkOcean
val BrandRedSoft = AccentSoft
val BrandPinkChip = AccentSoft

/** Feed outer canvas — quiet paper / true black (avoid pure-white AI landing look). */
val FeedCanvasLight = Color(0xFFF5F6F7)
val FeedCanvasDark = Color(0xFF000000)
val FeedCardSurface = Color(0xFFFAFAFA)
val FeedCardSurfaceDark = Color(0xFF0A0A0A)
val FeedCardInk = Color(0xFF000000)
val FeedCardInkDark = Color(0xFFFFFFFF)
val FeedCardMuted = Color(0xFF4A4A4A)
val FeedCardMutedDark = Color(0xFFB0B0B0)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SparkOcean
val FeedTapBar = Color(0xFF000000)
val FeedTapBarDark = Color(0xFF000000)

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
