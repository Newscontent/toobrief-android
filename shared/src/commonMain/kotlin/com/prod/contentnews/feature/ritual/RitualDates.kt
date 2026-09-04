package com.prod.contentnews.feature.ritual

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

fun ritualTodayIso(): String =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()

/** Oldest → newest: (weekday initial, ISO date) for the last 7 calendar days including today. */
fun ritualLast7DaySnapshot(): List<Pair<String, String>> {
    val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    val start = today.minus(6, DateTimeUnit.DAY)
    return (0..6).map { offset ->
        val day: LocalDate = start.plus(offset, DateTimeUnit.DAY)
        day.dayOfWeek.name.first().toString() to day.toString()
    }
}
