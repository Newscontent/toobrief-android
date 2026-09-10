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

/** Danger / breaking only — never for selected hubs or nav. */
val DangerRed = Color(0xFFB42318)
val DangerRedDark = Color(0xFFF97066)
val AlertRed40 = DangerRed

/** Lumen Brief — Signal Teal brand spine. */
val SignalTeal = Color(0xFF216B58)
val SignalTealDark = Color(0xFF8ACDB6)
val AccentSoft = Color(0xFFE6F1EB)
val AccentSoftDark = Color(0xFF203B31)

/** @deprecated Use SignalTeal / FeedAccent. Kept for gradual migration. */
val BrandRed = SignalTeal
/** Soft accent fill for chips / selected surfaces. Prefer accent.copy(alpha) in UI. */
val BrandRedSoft = AccentSoft
val BrandPinkChip = AccentSoft

/** Feed outer canvas — quiet cool paper / near-black. */
val FeedCanvasLight = Color(0xFFF2F4F2)
val FeedCanvasDark = Color(0xFF111412)
val FeedCardSurface = Color(0xFFFFFFFF)
val FeedCardSurfaceDark = Color(0xFF1A1E1B)
val FeedCardInk = Color(0xFF1B211D)
val FeedCardInkDark = Color(0xFFF1F4F1)
val FeedCardMuted = Color(0xFF626C65)
val FeedCardMutedDark = Color(0xFFA5B0A8)
val FeedTopicMuted = FeedCardMuted
val FeedAccent = SignalTeal
val FeedTapBar = Color(0xFF1C4559)
val FeedTapBarDark = Color(0xFF263238)

/** @deprecated Use feedCanvasColor() composable for theme-aware canvas. */
val FeedCanvas = FeedCanvasDark
