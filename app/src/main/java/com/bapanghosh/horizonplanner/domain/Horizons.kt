package com.bapanghosh.horizonplanner.domain

import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.data.isDone
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

enum class Horizon { TODAY, MONTH, YEAR }

val Horizon.label: String
    get() = when (this) {
        Horizon.TODAY -> "Today"
        Horizon.MONTH -> "Month"
        Horizon.YEAR -> "Year"
    }

val Scope.label: String
    get() = when (this) {
        Scope.DAY -> "Day"
        Scope.MONTH -> "Month"
        Scope.YEAR -> "Year"
    }

/**
 * Today: tasks of today and late ones. Month: the rest of this month and its goals.
 * Year: later months, and the year's goals.
 */
object Horizons {
    fun bucket(t: Task, today: LocalDate): Horizon {
        val d = t.date
        return when (t.scope) {
            Scope.YEAR -> Horizon.YEAR
            Scope.MONTH -> if (!YearMonth.from(d).isAfter(YearMonth.from(today))) Horizon.MONTH else Horizon.YEAR
            Scope.DAY -> when {
                !d.isAfter(today) -> Horizon.TODAY
                YearMonth.from(d) == YearMonth.from(today) -> Horizon.MONTH
                else -> Horizon.YEAR
            }
        }
    }

    fun startOfDay(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** A task that was done on a past day has had its day: it shows only in the calendar. */
    fun visible(t: Task, today: LocalDate, startOfToday: Long): Boolean {
        val done = t.doneAt ?: return true
        return done >= startOfToday || !t.date.isBefore(today)
    }

    fun isLate(t: Task, now: LocalDateTime): Boolean {
        if (t.isDone) return false
        val today = now.toLocalDate()
        val d = t.date
        if (d.isBefore(today)) return true
        val m = t.minute ?: return false
        return d == today && m <= now.hour * 60 + now.minute
    }

    /** Minutes until a timed task of today is due, or null. */
    fun minutesLeft(t: Task, now: LocalDateTime): Int? {
        if (t.isDone || t.date != now.toLocalDate()) return null
        val m = t.minute ?: return null
        val left = m - (now.hour * 60 + now.minute)
        return if (left > 0) left else null
    }

    fun sortKey(t: Task, today: LocalDate): Long {
        val longLate = !t.isDone && t.date.isBefore(today.minusDays(14))
        return (if (longLate) 1_000_000_000L else 0L) + t.day * 1440 + (t.minute ?: 1439)
    }

    fun group(tasks: List<Task>, now: LocalDateTime): Map<Horizon, List<Task>> {
        val today = now.toLocalDate()
        val start = startOfDay(today)
        val out = Horizon.entries.associateWith { mutableListOf<Task>() }
        for (t in tasks) if (visible(t, today, start)) out.getValue(bucket(t, today)).add(t)
        return out.mapValues { (_, list) -> list.sortedWith(compareBy<Task>({ sortKey(it, today) }, { it.id })) }
    }
}
