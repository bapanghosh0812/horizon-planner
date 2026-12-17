@file:OptIn(ExperimentalMaterial3Api::class)

package com.bapanghosh.horizonplanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Settings
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.domain.label
import com.bapanghosh.horizonplanner.ui.theme.HorizonTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/** mode: "day", "add", "month" or "year". text: words shared from another app. */
data class PopupStart(val mode: String, val day: LocalDate, val text: String?)

/** The half-screen sheet that the widget, a reminder or a share opens over any app. */
@Composable
fun PopupRoot(start: PopupStart, onClose: () -> Unit, onOpenApp: () -> Unit) {
    val vm: PlannerViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    HorizonTheme(settings.theme) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
        ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
            key(start) { PopupContent(vm, start, settings, close, onOpenApp, showTabs = true) }
        }
    }
}

/** The same sheet inside the app: a date tapped in the calendar opens its day here. */
@Composable
fun DaySheet(vm: PlannerViewModel, day: LocalDate, settings: Settings, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
        key(day) { PopupContent(vm, PopupStart("day", day, null), settings, close, onOpenApp = null, showTabs = false) }
    }
}

@Composable
private fun PopupContent(
    vm: PlannerViewModel,
    start: PopupStart,
    settings: Settings,
    onClose: () -> Unit,
    onOpenApp: (() -> Unit)?,
    showTabs: Boolean,
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val now by rememberNow()
    val today = now.toLocalDate()
    var view by remember {
        mutableStateOf(
            when (start.mode) {
                "month" -> Horizon.MONTH
                "year" -> Horizon.YEAR
                else -> Horizon.TODAY
            }
        )
    }
    var day by remember { mutableStateOf(start.day) }
    var adding by remember { mutableStateOf(start.mode == "add") }
    var editing by remember { mutableStateOf<Task?>(null) }
    val groups = remember(tasks, now) { Horizons.group(tasks, now) }

    val edit = editing
    if (adding || edit != null) {
        fun closeEditor() {
            if (start.mode == "add" && edit == null) {
                onClose()
            } else {
                adding = false
                editing = null
            }
        }
        TaskEditor(
            request = AddRequest(
                if (view == Horizon.TODAY) day else today,
                when (view) {
                    Horizon.TODAY -> Scope.DAY
                    Horizon.MONTH -> Scope.MONTH
                    Horizon.YEAR -> Scope.YEAR
                },
            ),
            existing = edit,
            prefill = if (edit == null) start.text.orEmpty() else "",
            settings = settings,
            onSave = { list ->
                list.forEach { vm.save(it) }
                closeEditor()
            },
            onCancel = { closeEditor() },
            onDelete = edit?.let { t ->
                {
                    vm.delete(t)
                    editing = null
                }
            },
            compact = true,
        )
        return
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        if (showTabs) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Horizon.entries.forEachIndexed { i, h ->
                    val open = groups.getValue(h).count { !it.isDone }
                    SegmentedButton(
                        selected = view == h,
                        onClick = { view = h },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = Horizon.entries.size),
                    ) { Text(if (open > 0) "${h.label} $open" else h.label) }
                }
            }
        }
        if (view == Horizon.TODAY) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { day = day.minusDays(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Day before")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.relativeDay(day, today), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(Fmt.dayShort(day), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { day = day.plusDays(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                }
            }
            WeekRow(day, now, tasks) { day = it }
        }
        val list = when (view) {
            Horizon.TODAY -> if (day == today) groups.getValue(Horizon.TODAY) else tasks.filter { it.onDay(day) }.sortedBy { it.minute ?: 1440 }
            Horizon.MONTH -> groups.getValue(Horizon.MONTH)
            Horizon.YEAR -> groups.getValue(Horizon.YEAR)
        }
        if (list.isEmpty()) {
            EmptyNote(
                when (view) {
                    Horizon.TODAY -> if (day == today) "Your day is free" else "Nothing on this day"
                    Horizon.MONTH -> "Nothing more this month"
                    Horizon.YEAR -> "No goals for this year yet"
                },
                "Tap Add task and write it your way.",
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                items(list, key = { it.id }) { t -> TaskRow(t, now, onToggle = { vm.toggle(t) }, onClick = { editing = t }) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onOpenApp ?: onClose, modifier = Modifier.weight(1f)) { Text(if (onOpenApp != null) "Open app" else "Close") }
            Button(onClick = { adding = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add task")
            }
        }
    }
}
