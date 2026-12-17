package com.bapanghosh.horizonplanner.domain

import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.isDone
import java.time.LocalDateTime

data class PlanStep(val task: Task, val why: String)

/** A plan that works offline: late first, then important, then by the clock. */
object Planner {
    fun steps(tasks: List<Task>, now: LocalDateTime, timeText: (Int) -> String): List<PlanStep> {
        val open = tasks.filter { !it.isDone }
        val late = open.filter { Horizons.isLate(it, now) }.sortedBy { it.day * 1440 + (it.minute ?: 0) }
        val rest = open.filterNot { it in late }
        val important = rest.filter { it.important && it.minute == null }
        val timed = rest.filter { it.minute != null }.sortedBy { it.day * 1440 + (it.minute ?: 0) }
        val other = rest.filter { !it.important && it.minute == null }
        return late.map { PlanStep(it, "Late: clear it first") } +
            important.map { PlanStep(it, "Important") } +
            timed.map { PlanStep(it, "At " + timeText(it.minute ?: 0) + if (it.important) " · important" else "") } +
            other.map { PlanStep(it, "Any time") }
    }
}
