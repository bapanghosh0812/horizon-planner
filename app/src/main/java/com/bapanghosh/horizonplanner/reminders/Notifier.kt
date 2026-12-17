package com.bapanghosh.horizonplanner.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bapanghosh.horizonplanner.PopupActivity
import com.bapanghosh.horizonplanner.R
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.dueAt
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.ui.Fmt
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

object Notifier {
    const val CH_REMIND = "reminders"
    const val CH_BRIEF = "briefing"
    private const val BRIEFING_ID = 7

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_REMIND, "Task reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "An alert before a task is due"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_BRIEF, "Morning briefing", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A short look at your day, every morning"
            }
        )
    }

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun idOf(taskId: Long): Int = Reminders.requestOf(taskId)

    @SuppressLint("MissingPermission")
    fun showReminder(context: Context, task: Task) {
        if (!canNotify(context) || task.isDone) return
        val nid = idOf(task.id)
        val open = PendingIntent.getActivity(
            context, nid, PopupActivity.intent(context, "day", task.day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val done = Reminders.pending(context, Reminders.ACTION_DONE, task.id, nid)
        val snooze = Reminders.pending(context, Reminders.ACTION_SNOOZE, task.id, nid)
        val due = task.dueAt()
        val text = if (due == null) "Planned for today" else {
            val at = Fmt.time(context, task.minute ?: 0)
            val mins = Duration.between(LocalDateTime.now(), due).toMinutes()
            if (mins <= 0) "Due now · $at" else "Due at $at · in ${Fmt.duration(mins)}"
        }
        val body = if (task.notes.isBlank()) text else "$text\n${task.notes}"
        val n = NotificationCompat.Builder(context, CH_REMIND)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Done", done)
            .addAction(0, "Snooze 10 min", snooze)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(nid, n) }
    }

    fun cancel(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(idOf(taskId))
    }

    @SuppressLint("MissingPermission")
    fun showBriefing(context: Context, tasks: List<Task>) {
        if (!canNotify(context)) return
        val now = LocalDateTime.now()
        val open = Horizons.group(tasks, now).getValue(Horizon.TODAY).filter { !it.isDone }
        if (open.isEmpty()) return
        val late = open.count { Horizons.isLate(it, now) }
        val title = "Today: ${open.size} task" + (if (open.size == 1) "" else "s") + (if (late > 0) " · $late late" else "")
        val lines = open.take(6).joinToString("\n") { t -> "• " + t.title + (t.minute?.let { " — " + Fmt.time(context, it) } ?: "") }
        val more = if (open.size > 6) "\n+${open.size - 6} more" else ""
        val tap = PendingIntent.getActivity(
            context, BRIEFING_ID, PopupActivity.intent(context, "day", LocalDate.now().toEpochDay()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CH_BRIEF)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(open.first().title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines + more))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(BRIEFING_ID, n) }
    }
}
