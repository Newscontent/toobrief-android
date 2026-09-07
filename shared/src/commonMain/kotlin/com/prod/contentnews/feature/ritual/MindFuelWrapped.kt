package com.prod.contentnews.feature.ritual

import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL
import com.prod.contentnews.core.model.UserNewsPreferences
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class MindFuelWrapped(
    val weekKey: String,
    val cardsLearnedApprox: Int,
    val streakDays: Int,
    val shareCaption: String,
)

fun currentWeekKey(
    nowEpochMs: Long = Clock.System.now().toEpochMilliseconds(),
): String {
    val local = Instant.fromEpochMilliseconds(nowEpochMs)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    // Simple year-week bucket (ISO-ish): year + day-of-year/7
    val week = ((local.dayOfYear - 1) / 7) + 1
    return "${local.year}-W${week.toString().padStart(2, '0')}"
}

fun buildMindFuelWrapped(preferences: UserNewsPreferences): MindFuelWrapped {
    val weekKey = currentWeekKey()
    val streak = preferences.learnedStreakDays.coerceAtLeast(0)
    val today = preferences.learnedCountToday.coerceAtLeast(0)
    // Approximate weekly volume from streak + today's progress (device-local until sync).
    val approx = ((streak.coerceAtMost(7) * DAILY_RITUAL_GOAL) + today).coerceAtLeast(today)
    val caption = buildString {
        append("My Mind Fuel Wrapped ⚡\n")
        append("~$approx briefs learned this stretch\n")
        if (streak > 0) {
            append(if (streak == 1) "1-day streak\n" else "$streak-day streak\n")
        }
        append("Replace doomscroll with 8 minutes of learning.\n")
        append("https://toobrief.com/?utm_source=toobrief_app&utm_medium=share&utm_campaign=wrapped&utm_content=$weekKey")
    }
    return MindFuelWrapped(
        weekKey = weekKey,
        cardsLearnedApprox = approx,
        streakDays = streak,
        shareCaption = caption,
    )
}
