package com.bapanghosh.horizonplanner.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Settings
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.dueAt
import com.bapanghosh.horizonplanner.data.isDone
import java.time.LocalDateTime
import java.time.ZoneId

/** Alarms for task reminders, the morning briefing and the widget's new day. */
object Reminders {
    const val ACTION_REMIND = "com.bapanghosh.horizonplanner.REMIND"
    const val ACTION_DONE = "com.bapanghosh.horizonplanner.DONE"
    const val ACTION_SNOOZE = "com.bapanghosh.horizonplanner.SNOOZE"
    const val ACTION_BRIEFING = "com.bapanghosh.horizonplanner.BRIEFING"
    const val ACTION_MIDNIGHT = "com.bapanghosh.horizonplanner.MIDNIGHT"
    const val EXTRA_ID = "task_id"
    private const val REQ_BRIEFING = -100
    private const val REQ_MIDNIGHT = -101

    private fun alarms(context: Context): AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms(context).canScheduleExactAlarms()

    fun pending(context: Context, action: String, id: Long, request: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            request,
            Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun requestOf(id: Long): Int = (id % 1_000_000L).toInt() + 1000

    fun schedule(context: Context, task: Task) {
        val pi = pending(context, ACTION_REMIND, task.id, requestOf(task.id))
        alarms(context).cancel(pi)
        if (task.isDone || task.remindBefore < 0 || task.scope != Scope.DAY) return
        val due = task.dueAt() ?: return
        val at = due.minusMinutes(task.remindBefore.toLong()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        if (at < now - 60_000L) return
        set(context, maxOf(at, now + 1_000L), pi)
    }

    fun cancel(context: Context, id: Long) {
        alarms(context).cancel(pending(context, ACTION_REMIND, id, requestOf(id)))
    }

    fun snooze(context: Context, id: Long, minutes: Int) {
        set(context, System.currentTimeMillis() + minutes * 60_000L, pending(context, ACTION_REMIND, id, requestOf(id)))
    }

    private fun set(context: Context, at: Long, pi: PendingIntent) {
        val am = alarms(context)
        try {
            if (canExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleDaily(context: Context, settings: Settings) {
        val am = alarms(context)
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()

        val briefing = pending(context, ACTION_BRIEFING, 0, REQ_BRIEFING)
        am.cancel(briefing)
        if (settings.briefing) {
            var at = now.toLocalDate().atTime(settings.briefingMinute / 60, settings.briefingMinute % 60)
            if (!at.isAfter(now)) at = at.plusDays(1)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(zone).toInstant().toEpochMilli(), briefing)
        }

        val midnight = pending(context, ACTION_MIDNIGHT, 0, REQ_MIDNIGHT)
        val next = now.toLocalDate().plusDays(1).atStartOfDay().plusMinutes(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC, next.atZone(zone).toInstant().toEpochMilli(), midnight)
    }
}
