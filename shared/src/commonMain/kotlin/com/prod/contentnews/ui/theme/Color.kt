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
 * Spark System — warm coral and apricot brand palette.
 * TOB launcher mark stays [TobMarkRed]; apricot highlights learning and streaks.
 */
val SparkOcean = Color(0xFFAB4232)
val SparkOceanDark = Color(0xFFFFAE96)
val AccentSoft = Color(0xFFFCE7DF)
val AccentSoftDark = Color(0xFF48271F)

/** Launcher / splash TOB tile only — not product chrome. */
val TobMarkRed = Color(0xFFE30613)

/** @deprecated Prefer [SparkOcean]. Name kept so call sites compile. */
val ChargeRed = SparkOcean
/** @deprecated Prefer [SparkOceanDark]. */
val ChargeRedDark = SparkOceanDark

val SparkCitron = Color(0xFFF1B46C)
val SparkCitronDark = Color(0xFFE7A25F)

/** @deprecated Use SparkOcean / FeedAccent. Kept for gradual migration. */
val SignalTeal = SparkOcean
/** @deprecated Use SparkOceanDark. */
val SignalTealDark = SparkOceanDark
/** @deprecated Use SparkOcean / FeedAccent. */
val BrandRed = SparkOcean
val BrandRedSoft = AccentSoft
val BrandPinkChip = AccentSoft

/** Feed outer canvas — warm paper / deep cocoa (calm baseline for Spark accents). */
val FeedCanvasLight = Color(0xFFFFF5F0)
val FeedCanvasDark = Color(0xFF1D1413)
val FeedCardSurface = Color(0xFFFFFFFF)
val FeedCardSurfaceDark = Color(0xFF2A201E)
val FeedCardInk = Color(0xFF261B18)
val FeedCardInkDark = Color(0xFFFFF3ED)
val FeedCardMuted = Color(0xFF745C55)
val FeedCardMutedDark = Color(0xFFC8AEA4)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SparkOcean
val FeedTapBar = Color(0xFF382720)
val FeedTapBarDark = Color(0xFF352621)

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
