package com.bapanghosh.horizonplanner.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Day: a task for a date. Month: a goal for a month. Year: a goal for a year. */
enum class Scope { DAY, MONTH, YEAR }

enum class Repeat { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val scope: Scope = Scope.DAY,
    /** LocalDate.toEpochDay(). A month goal keeps the last day of its month, a year goal Dec 31. */
    val day: Long,
    /** Minutes after midnight, or null when the task has no time. */
    val minute: Int? = null,
    val important: Boolean = false,
    /** Minutes before the time to remind; -1 for no reminder. */
    val remindBefore: Int = 10,
    val repeat: Repeat = Repeat.NONE,
    val doneAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

val Task.date: LocalDate get() = LocalDate.ofEpochDay(day)
val Task.time: LocalTime? get() = minute?.let { LocalTime.of(it / 60, it % 60) }
val Task.isDone: Boolean get() = doneAt != null
fun Task.dueAt(): LocalDateTime? = time?.let { date.atTime(it) }
