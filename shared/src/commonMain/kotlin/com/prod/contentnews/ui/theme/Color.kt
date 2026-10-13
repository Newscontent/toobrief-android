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

/**
 * Pulse System — Ocean Ink primary, mist canvas, Citron win accents only.
 * TOB launcher mark stays [TobMarkRed]; never use red for hubs/nav/CTAs.
 */
val SparkOcean = Color(0xFF0B6E99)
val SparkOceanDark = Color(0xFF5EC4E8)
val AccentSoft = Color(0xFFE0F2FA)
val AccentSoftDark = Color(0xFF0F3040)

/** Launcher / splash TOB tile only — not product chrome. */
val TobMarkRed = Color(0xFFE30613)

/** @deprecated Prefer [SparkOcean]. Name kept so call sites compile. */
val ChargeRed = SparkOcean
/** @deprecated Prefer [SparkOceanDark]. */
val ChargeRedDark = SparkOceanDark

/** Win / streak / learned only — not primary chrome. */
val SparkCitron = Color(0xFFC6F135)
val SparkCitronDark = Color(0xFFA8C92E)

/** @deprecated Use SparkOcean / FeedAccent. Kept for gradual migration. */
val SignalTeal = SparkOcean
/** @deprecated Use SparkOceanDark. */
val SignalTealDark = SparkOceanDark
/** @deprecated Use SparkOcean / FeedAccent. */
val BrandRed = SparkOcean
val BrandRedSoft = AccentSoft
val BrandPinkChip = AccentSoft

/** Feed outer canvas — mist paper / soft black (not flat pure white). */
val FeedCanvasLight = Color(0xFFEEF1F6)
val FeedCanvasDark = Color(0xFF0C0E12)
val FeedCardSurface = Color(0xFFFFFFFF)
val FeedCardSurfaceDark = Color(0xFF14181F)
val FeedCardInk = Color(0xFF12151C)
val FeedCardInkDark = Color(0xFFF2F4F7)
val FeedCardMuted = Color(0xFF5C6570)
val FeedCardMutedDark = Color(0xFFA0A8B4)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SparkOcean
val FeedTapBar = Color(0xFF12151C)
val FeedTapBarDark = Color(0xFF0C0E12)

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
