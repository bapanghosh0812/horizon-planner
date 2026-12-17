package com.bapanghosh.horizonplanner.ui

import android.content.Context
import android.text.format.DateFormat
import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.domain.Horizons
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** How dates, times and states read, in one place. */
object Fmt {
    private fun pattern(p: String): DateTimeFormatter = DateTimeFormatter.ofPattern(p, Locale.getDefault())

    fun time(context: Context, minute: Int): String {
        val t = LocalTime.of((minute / 60) % 24, minute % 60)
        return t.format(pattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))
    }

    fun dayLong(d: LocalDate): String = d.format(pattern("EEEE, d MMMM"))
    fun dayShort(d: LocalDate): String = d.format(pattern("EEE, d MMM"))
    fun monthTitle(ym: YearMonth): String = ym.format(pattern("MMMM yyyy"))
    fun monthName(ym: YearMonth): String = ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())

    fun relativeDay(d: LocalDate, today: LocalDate): String {
        return when (val n = (d.toEpochDay() - today.toEpochDay()).toInt()) {
            0 -> "Today"
            1 -> "Tomorrow"
            -1 -> "Yesterday"
            in 2..6 -> d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
            else -> d.format(pattern(if (d.year == today.year) "d MMM" else "d MMM yyyy"))
        }
    }

    /** The second line of a row: when it is due, and whether it is late. */
    fun meta(context: Context, t: Task, now: LocalDateTime): String {
        val today = now.toLocalDate()
        val time = t.minute?.let { time(context, it) }
        val whenText = when (t.scope) {
            Scope.MONTH -> if (YearMonth.from(t.date) == YearMonth.from(today)) "By " + t.date.format(pattern("d MMM")) else monthTitle(YearMonth.from(t.date))
            Scope.YEAR -> if (t.date.year == today.year) "This year" else t.date.year.toString()
            Scope.DAY -> listOfNotNull(if (t.date != today || time == null) relativeDay(t.date, today) else null, time).joinToString(" · ")
        }
        return if (Horizons.isLate(t, now)) "Late · $whenText" else whenText
    }

    fun duration(minutes: Long): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }

    fun repeatLabel(r: Repeat): String = when (r) {
        Repeat.NONE -> "No repeat"
        Repeat.DAILY -> "Every day"
        Repeat.WEEKLY -> "Every week"
        Repeat.MONTHLY -> "Every month"
        Repeat.YEARLY -> "Every year"
    }

    fun remindLabel(m: Int): String = when {
        m < 0 -> "No reminder"
        m == 0 -> "Remind on time"
        m < 60 -> "$m min before"
        else -> "${m / 60} h before"
    }

    val REMIND_CHOICES = listOf(-1, 0, 5, 10, 15, 30, 60, 120)
}
