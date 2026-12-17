package com.bapanghosh.horizonplanner.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bapanghosh.horizonplanner.app
import kotlinx.coroutines.launch

/** Alarms are lost on a restart, an update or a new clock: set them all again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        context.app.appScope.launch {
            try {
                context.app.repo.rescheduleAll()
            } finally {
                result.finish()
            }
        }
    }
}
