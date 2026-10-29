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

/** Editorial blue with a soft, readable accent surface. */
val SparkOcean = Color(0xFF2456A6)
val SparkOceanDark = Color(0xFFAAC7FF)
val AccentSoft = Color(0xFFE1EAFF)
val AccentSoftDark = Color(0xFF292929)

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
val FeedCanvasLight = Color(0xFFF3F6FC)
val FeedCanvasDark = Color(0xFF090909)
val FeedCardSurface = Color(0xFFFFFFFF)
val FeedCardSurfaceDark = Color(0xFF171717)
val FeedCardInk = Color(0xFF172438)
val FeedCardInkDark = Color(0xFFF4F4F4)
val FeedCardMuted = Color(0xFF526276)
val FeedCardMutedDark = Color(0xFFBDBDBD)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SparkOcean
val FeedTapBar = FeedCardInk
val FeedTapBarDark = FeedCanvasDark

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
