package com.bapanghosh.horizonplanner

import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.domain.Recurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HorizonsTest {
    private val now = LocalDateTime.of(2026, 12, 17, 15, 30)
    private val today = now.toLocalDate()

    private fun task(day: LocalDate, scope: Scope = Scope.DAY, minute: Int? = null, repeat: Repeat = Repeat.NONE) =
        Task(title = "x", day = day.toEpochDay(), scope = scope, minute = minute, repeat = repeat)

    @Test fun buckets() {
        assertEquals(Horizon.TODAY, Horizons.bucket(task(today), today))
        assertEquals(Horizon.TODAY, Horizons.bucket(task(today.minusDays(3)), today))
        assertEquals(Horizon.MONTH, Horizons.bucket(task(today.plusDays(5)), today))
        assertEquals(Horizon.YEAR, Horizons.bucket(task(LocalDate.of(2027, 2, 1)), today))
        assertEquals(Horizon.MONTH, Horizons.bucket(task(LocalDate.of(2026, 12, 31), Scope.MONTH), today))
        assertEquals(Horizon.YEAR, Horizons.bucket(task(LocalDate.of(2027, 3, 31), Scope.MONTH), today))
        assertEquals(Horizon.YEAR, Horizons.bucket(task(LocalDate.of(2026, 12, 31), Scope.YEAR), today))
    }

    @Test fun lateness() {
        assertTrue(Horizons.isLate(task(today, minute = 14 * 60), now))
        assertFalse(Horizons.isLate(task(today, minute = 16 * 60), now))
        assertTrue(Horizons.isLate(task(today.minusDays(1)), now))
        assertFalse(Horizons.isLate(task(today), now))
        assertEquals(30, Horizons.minutesLeft(task(today, minute = 16 * 60), now))
    }

    @Test fun repeatsNeverLandInThePast() {
        val next = Recurrence.next(task(today.minusDays(10), repeat = Repeat.WEEKLY), today)
        assertTrue(next != null && !LocalDate.ofEpochDay(next.day).isBefore(today))
        val daily = Recurrence.next(task(today, repeat = Repeat.DAILY), today)
        assertEquals(today.plusDays(1).toEpochDay(), daily?.day)
    }
}
