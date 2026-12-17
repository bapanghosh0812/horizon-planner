package com.bapanghosh.horizonplanner.domain

import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import java.time.LocalDate

object Recurrence {
    /** The next open copy of a repeating task, never in the past. */
    fun next(task: Task, today: LocalDate = LocalDate.now()): Task? {
        if (task.repeat == Repeat.NONE) return null
        var d = step(task.date, task)
        var guard = 0
        while (d.isBefore(today) && guard++ < 1000) d = step(d, task)
        return task.copy(id = 0, day = d.toEpochDay(), doneAt = null, createdAt = System.currentTimeMillis())
    }

    private fun step(d: LocalDate, task: Task): LocalDate = when (task.repeat) {
        Repeat.NONE -> d
        Repeat.DAILY -> d.plusDays(1)
        Repeat.WEEKLY -> d.plusWeeks(1)
        Repeat.MONTHLY -> if (task.scope == Scope.MONTH) d.plusMonths(1).let { it.withDayOfMonth(it.lengthOfMonth()) } else d.plusMonths(1)
        Repeat.YEARLY -> d.plusYears(1)
    }
}
