package com.bapanghosh.horizonplanner

import android.app.Application
import android.content.Context
import com.bapanghosh.horizonplanner.data.AppDatabase
import com.bapanghosh.horizonplanner.data.SettingsStore
import com.bapanghosh.horizonplanner.data.TaskRepository
import com.bapanghosh.horizonplanner.reminders.Notifier
import com.bapanghosh.horizonplanner.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HorizonApp : Application() {
    /** Work that must outlive a screen: reminders, widget refreshes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var settings: SettingsStore
        private set
    lateinit var repo: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        repo = TaskRepository(this, AppDatabase.get(this).tasks(), settings)
        Notifier.createChannels(this)
        appScope.launch { Reminders.scheduleDaily(this@HorizonApp, settings.current()) }
    }
}

val Context.app: HorizonApp get() = applicationContext as HorizonApp
