package com.prod.contentnews.ui.theme

import androidx.compose.ui.graphics.Color

val NewsBlue80 = Color(0xFF9BCBFF)
val CivicGreen80 = Color(0xFFA6DDB3)
val WarmGold80 = Color(0xFFFFD98A)
val Ink10 = Color(0xFFF7F9FC)
val Ink20 = Color(0xFFE7ECF3)
val Ink80 = Color(0xFF263241)
val Ink90 = Color(0xFF12151C)

val NewsBlue40 = Color(0xFF1267B3)
val CivicGreen40 = Color(0xFF1E7D3F)
val WarmGold40 = Color(0xFF9B6200)

/** Danger / breaking only — never for selected hubs, nav, or primary CTAs. */
val DangerRed = Color(0xFFB42318)
val DangerRedDark = Color(0xFFF97066)
val AlertRed40 = DangerRed

/** Editorial coral: warm reading surfaces, lively actions and restrained reward color. */
val SparkOcean = Color(0xFFB43F2E)
val SparkOceanDark = Color(0xFFFF927C)
val AccentSoft = Color(0xFFFFE6DC)
val AccentSoftDark = Color(0xFF442820)

/** Launcher / splash TOB tile only — not product chrome. */
val TobMarkRed = Color(0xFFE30613)

/** @deprecated Prefer [SparkOcean]. Name kept so call sites compile. */
val ChargeRed = SparkOcean
/** @deprecated Prefer [SparkOceanDark]. */
val ChargeRedDark = SparkOceanDark

/** Win / streak / learned only — not primary chrome. */
val SparkCitron = Color(0xFFF2B84B)
val SparkCitronDark = Color(0xFFFFCA69)

/** @deprecated Use SparkOcean / FeedAccent. Kept for gradual migration. */
val SignalTeal = SparkOcean
/** @deprecated Use SparkOceanDark. */
val SignalTealDark = SparkOceanDark
/** @deprecated Use SparkOcean / FeedAccent. */
val BrandRed = SparkOcean
val BrandRedSoft = AccentSoft
val BrandPinkChip = AccentSoft

/** Feed outer canvas — mist paper / soft black (not flat pure white). */
val FeedCanvasLight = Color(0xFFFFF6F1)
val FeedCanvasDark = Color(0xFF140F10)
val FeedCardSurface = Color(0xFFFFFFFF)
val FeedCardSurfaceDark = Color(0xFF21191A)
val FeedCardInk = Color(0xFF271B19)
val FeedCardInkDark = Color(0xFFFFF5F0)
val FeedCardMuted = Color(0xFF695B57)
val FeedCardMutedDark = Color(0xFFB9AAA5)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SparkOcean
val FeedTapBar = FeedCardInk
val FeedTapBarDark = FeedCanvasDark

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
