package com.bapanghosh.horizonplanner

import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.domain.SmartParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SmartParserTest {
    /** Thursday, 17 December 2026, 3:30 PM */
    private val now = LocalDateTime.of(2026, 12, 17, 15, 30)
    private fun p(s: String) = SmartParser.parse(s, now)

    @Test fun tomorrowWithPm() {
        val r = p("Dentist tomorrow 5pm")
        assertEquals("Dentist", r.title)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertEquals(17 * 60, r.minute)
        assertEquals(Scope.DAY, r.scope)
    }

    @Test fun hinglishKalBaje() {
        val r = p("gym kal 6 baje")
        assertEquals("Gym", r.title)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertEquals(18 * 60, r.minute)
    }

    @Test fun monthGoal() {
        val r = p("is mahine passport renew")
        assertEquals("Passport renew", r.title)
        assertEquals(Scope.MONTH, r.scope)
        assertEquals(LocalDate.of(2026, 12, 31), r.date)
    }

    @Test fun yearGoal() {
        val r = p("is saal Japan trip")
        assertEquals("Japan trip", r.title)
        assertEquals(Scope.YEAR, r.scope)
        assertEquals(LocalDate.of(2026, 12, 31), r.date)
    }

    @Test fun eveningToday() {
        val r = p("mummy ko call karna shaam 7 baje")
        assertEquals("Mummy ko call karna", r.title)
        assertEquals(LocalDate.of(2026, 12, 17), r.date)
        assertEquals(19 * 60, r.minute)
    }

    @Test fun numericDateAndAm() {
        val r = p("meeting with Rahul on 25/12 at 10:30 am")
        assertEquals("Meeting with Rahul", r.title)
        assertEquals(LocalDate.of(2026, 12, 25), r.date)
        assertEquals(10 * 60 + 30, r.minute)
    }

    @Test fun urgentWithMonthName() {
        val r = p("Bill pay urgent 28 dec")
        assertEquals("Bill pay", r.title)
        assertEquals(LocalDate.of(2026, 12, 28), r.date)
        assertTrue(r.important)
    }

    @Test fun dailyRepeat() {
        val r = p("har din 7 baje paani peena")
        assertEquals("Paani peena", r.title)
        assertEquals(Repeat.DAILY, r.repeat)
        assertEquals(19 * 60, r.minute)
    }

    @Test fun weekdayName() {
        val r = p("Report submit friday")
        assertEquals("Report submit", r.title)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
    }

    @Test fun inMinutes() {
        val r = p("Call bank in 30 min")
        assertEquals("Call bank", r.title)
        assertEquals(LocalDate.of(2026, 12, 17), r.date)
        assertEquals(16 * 60, r.minute)
    }

    @Test fun nextMonthGoal() {
        val r = p("Trip planning next month")
        assertEquals("Trip planning", r.title)
        assertEquals(Scope.MONTH, r.scope)
        assertEquals(LocalDate.of(2027, 1, 31), r.date)
    }

    @Test fun passedTimeMovesToTomorrow() {
        val r = p("Gym 2pm")
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertEquals(14 * 60, r.minute)
    }

    @Test fun pastDateGoesToNextYear() {
        val r = p("Exam on 5 jan")
        assertEquals("Exam", r.title)
        assertEquals(LocalDate.of(2027, 1, 5), r.date)
    }

    @Test fun morningSaidAfterTheTime() {
        val r = p("walk 7 baje subah kal")
        assertEquals("Walk", r.title)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertEquals(7 * 60, r.minute)
    }

    @Test fun plainText() {
        val r = p("Buy milk")
        assertEquals("Buy milk", r.title)
        assertEquals(LocalDate.of(2026, 12, 17), r.date)
        assertNull(r.minute)
    }

    @Test fun hindiScript() {
        val r = p("कल सुबह 9 बजे योगा")
        assertEquals("योगा", r.title)
        assertEquals(LocalDate.of(2026, 12, 18), r.date)
        assertEquals(9 * 60, r.minute)
    }

    @Test fun calendarDayIsKept() {
        val r = SmartParser.parse("Doctor 11 am", now, LocalDate.of(2026, 12, 23))
        assertEquals("Doctor", r.title)
        assertEquals(LocalDate.of(2026, 12, 23), r.date)
        assertEquals(11 * 60, r.minute)
    }
}
