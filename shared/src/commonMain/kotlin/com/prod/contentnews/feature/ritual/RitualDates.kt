package com.prod.contentnews.feature.ritual

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

private fun todayLocalDate(): LocalDate =
    Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date

fun ritualTodayIso(): String = todayLocalDate().toString()

/** Oldest → newest: (weekday initial, ISO date) for the last 7 calendar days including today. */
fun ritualLast7DaySnapshot(): List<Pair<String, String>> {
    val today = todayLocalDate()
    val start = today.minus(6, DateTimeUnit.DAY)
    return (0..6).map { offset ->
        val day: LocalDate = start.plus(offset, DateTimeUnit.DAY)
        day.dayOfWeek.name.first().toString() to day.toString()
    }
}
