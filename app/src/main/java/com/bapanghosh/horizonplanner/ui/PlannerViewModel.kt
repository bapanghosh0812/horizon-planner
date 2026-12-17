package com.bapanghosh.horizonplanner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bapanghosh.horizonplanner.HorizonApp
import com.bapanghosh.horizonplanner.data.Settings
import com.bapanghosh.horizonplanner.data.SettingsStore
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.TaskRepository
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.reminders.Reminders
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlannerViewModel(application: Application) : AndroidViewModel(application) {
    private val horizon = application as HorizonApp
    val repo: TaskRepository = horizon.repo
    private val store: SettingsStore = horizon.settings

    val tasks: StateFlow<List<Task>> = repo.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<Settings> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    fun addAll(list: List<Task>) {
        viewModelScope.launch { list.forEach { repo.add(it) } }
    }

    fun save(task: Task) {
        viewModelScope.launch { if (task.id == 0L) repo.add(task) else repo.update(task) }
    }

    fun toggle(task: Task) {
        viewModelScope.launch { repo.setDone(task, !task.isDone) }
    }

    fun delete(task: Task) {
        viewModelScope.launch { repo.delete(task) }
    }

    /** Puts a deleted task back, with its own id. */
    fun restore(task: Task) {
        viewModelScope.launch { repo.add(task) }
    }

    fun clearDone() {
        viewModelScope.launch { repo.clearDone() }
    }

    fun updateSettings(block: suspend SettingsStore.() -> Unit) {
        viewModelScope.launch {
            store.block()
            Reminders.scheduleDaily(getApplication<Application>(), store.current())
        }
    }
}
