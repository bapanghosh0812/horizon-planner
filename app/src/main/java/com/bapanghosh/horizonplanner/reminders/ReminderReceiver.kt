package com.bapanghosh.horizonplanner.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bapanghosh.horizonplanner.app
import com.bapanghosh.horizonplanner.data.isDone
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.app
        app.appScope.launch {
            try {
                val id = intent.getLongExtra(Reminders.EXTRA_ID, 0L)
                val repo = app.repo
                when (intent.action) {
                    Reminders.ACTION_REMIND -> repo.get(id)?.let { if (!it.isDone) Notifier.showReminder(context, it) }
                    Reminders.ACTION_DONE -> {
                        Notifier.cancel(context, id)
                        repo.get(id)?.let { repo.setDone(it, true) }
                    }
                    Reminders.ACTION_SNOOZE -> {
                        Notifier.cancel(context, id)
                        Reminders.snooze(context, id, 10)
                    }
                    Reminders.ACTION_BRIEFING -> {
                        Notifier.showBriefing(context, repo.all())
                        Reminders.scheduleDaily(context, app.settings.current())
                    }
                    Reminders.ACTION_MIDNIGHT -> {
                        repo.refreshWidgets()
                        Reminders.scheduleDaily(context, app.settings.current())
                    }
                }
            } finally {
                result.finish()
            }
        }
    }
}
