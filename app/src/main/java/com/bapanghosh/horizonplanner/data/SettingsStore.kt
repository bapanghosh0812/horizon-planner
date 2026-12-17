package com.bapanghosh.horizonplanner.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val defaultRemind: Int = 10,
    val briefing: Boolean = true,
    val briefingMinute: Int = 8 * 60,
    /** 0 follows the phone, 1 light, 2 dark. */
    val theme: Int = 0,
    val ai: Boolean = true,
    val askedNotifications: Boolean = false,
)

class SettingsStore(private val context: Context) {
    private val remindKey = intPreferencesKey("default_remind")
    private val briefingKey = booleanPreferencesKey("briefing")
    private val briefingMinuteKey = intPreferencesKey("briefing_minute")
    private val themeKey = intPreferencesKey("theme")
    private val aiKey = booleanPreferencesKey("ai")
    private val askedKey = booleanPreferencesKey("asked_notifications")
    private val deviceKey = stringPreferencesKey("device_id")

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            defaultRemind = p[remindKey] ?: 10,
            briefing = p[briefingKey] ?: true,
            briefingMinute = p[briefingMinuteKey] ?: (8 * 60),
            theme = p[themeKey] ?: 0,
            ai = p[aiKey] ?: true,
            askedNotifications = p[askedKey] ?: false,
        )
    }

    suspend fun current(): Settings = flow.first()

    private suspend fun change(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setDefaultRemind(minutes: Int) = change { it[remindKey] = minutes }
    suspend fun setBriefing(on: Boolean) = change { it[briefingKey] = on }
    suspend fun setBriefingMinute(minute: Int) = change { it[briefingMinuteKey] = minute }
    suspend fun setTheme(theme: Int) = change { it[themeKey] = theme }
    suspend fun setAi(on: Boolean) = change { it[aiKey] = on }
    suspend fun setAskedNotifications() = change { it[askedKey] = true }

    /** A random id for this install, so the AI server can keep a fair daily limit. No personal data. */
    suspend fun deviceId(): String {
        val saved = context.dataStore.data.first()[deviceKey]
        if (!saved.isNullOrEmpty()) return saved
        val id = UUID.randomUUID().toString()
        change { it[deviceKey] = id }
        return id
    }
}
