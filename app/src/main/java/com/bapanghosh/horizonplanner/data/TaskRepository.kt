package com.bapanghosh.horizonplanner.data

import android.content.Context
import com.bapanghosh.horizonplanner.domain.Recurrence
import com.bapanghosh.horizonplanner.reminders.Reminders
import com.bapanghosh.horizonplanner.widget.HorizonWidget
import kotlinx.coroutines.flow.Flow

/** The one place that changes tasks. Every change also updates reminders and the home-screen widget. */
class TaskRepository(
    private val context: Context,
    private val dao: TaskDao,
    private val settings: SettingsStore,
) {
    fun observeAll(): Flow<List<Task>> = dao.observeAll()
    suspend fun all(): List<Task> = dao.all()
    suspend fun get(id: Long): Task? = dao.get(id)

    suspend fun add(task: Task): Long {
        val id = dao.insert(task)
        changed(task.copy(id = id))
        return id
    }

    suspend fun update(task: Task) {
        dao.update(task)
        changed(task)
    }

    suspend fun delete(task: Task) {
        dao.delete(task)
        Reminders.cancel(context, task.id)
        refreshWidgets()
    }

    suspend fun setDone(task: Task, done: Boolean) {
        if (task.isDone == done) return
        val updated = task.copy(doneAt = if (done) System.currentTimeMillis() else null)
        dao.update(updated)
        changed(updated)
        if (done && task.repeat != Repeat.NONE) {
            val next = Recurrence.next(task) ?: return
            val exists = dao.all().any { it.title == next.title && it.day == next.day && it.repeat == next.repeat && !it.isDone }
            if (!exists) add(next)
        }
    }

    suspend fun toggle(id: Long) {
        val task = dao.get(id) ?: return
        setDone(task, !task.isDone)
    }

    suspend fun clearDone(): Int {
        val n = dao.deleteDone()
        refreshWidgets()
        return n
    }

    suspend fun rescheduleAll() {
        dao.all().forEach { Reminders.schedule(context, it) }
        Reminders.scheduleDaily(context, settings.current())
        refreshWidgets()
    }

    suspend fun refreshWidgets() {
        runCatching { HorizonWidget.refresh(context) }
    }

    suspend fun exportJson(): String = Backup.toJson(dao.all())

    /** Adds the tasks of a backup to the ones already here. Returns how many came in. */
    suspend fun importJson(text: String): Int {
        val list = Backup.fromJson(text)
        list.forEach { dao.insert(it.copy(id = 0)) }
        rescheduleAll()
        return list.size
    }

    private suspend fun changed(task: Task) {
        Reminders.schedule(context, task)
        refreshWidgets()
    }
}
