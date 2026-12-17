@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.bapanghosh.horizonplanner.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.bapanghosh.horizonplanner.R
import com.bapanghosh.horizonplanner.ai.AiClient
import com.bapanghosh.horizonplanner.ai.toTask
import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Settings
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.domain.Parsed
import com.bapanghosh.horizonplanner.domain.SmartParser
import com.bapanghosh.horizonplanner.domain.label
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

data class AddRequest(val day: LocalDate, val scope: Scope)

@Composable
fun TaskSheet(
    request: AddRequest,
    existing: Task?,
    prefill: String,
    settings: Settings,
    onDismiss: () -> Unit,
    onSave: (List<Task>) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        TaskEditor(request, existing, prefill, settings, onSave, onCancel = onDismiss, onDelete = onDelete)
    }
}

/**
 * Type a task the way you would say it. The chips show what was understood, and each one can be changed by hand.
 * Used in the app and in the half-screen popup.
 */
@Composable
fun TaskEditor(
    request: AddRequest,
    existing: Task?,
    prefill: String,
    settings: Settings,
    onSave: (List<Task>) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val today = LocalDate.now()

    var text by rememberSaveable { mutableStateOf(existing?.title ?: prefill) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: "") }
    var dateSet by remember { mutableStateOf(existing?.date) }
    var timeTouched by remember { mutableStateOf(existing != null) }
    var timeSet by remember { mutableStateOf(existing?.minute) }
    var scopeSet by remember { mutableStateOf(existing?.scope) }
    var importantSet by remember { mutableStateOf(existing?.important) }
    var repeatSet by remember { mutableStateOf(existing?.repeat) }
    var remind by remember { mutableIntStateOf(existing?.remindBefore ?: settings.defaultRemind) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiTasks by remember { mutableStateOf<List<Parsed>?>(null) }
    var aiNote by remember { mutableStateOf<String?>(null) }
    var help by remember { mutableStateOf<String?>(null) }

    val parsed: Parsed? = remember(text) {
        if (existing != null || text.isBlank()) null
        else SmartParser.parse(text, LocalDateTime.now(), request.day.takeIf { it != today }, request.scope)
    }
    val scopeNow = scopeSet ?: parsed?.scope ?: request.scope
    val dateNow = dateSet ?: parsed?.date ?: request.day
    val minuteNow = if (timeTouched) timeSet else parsed?.minute
    val importantNow = importantSet ?: parsed?.important ?: false
    val repeatNow = repeatSet ?: parsed?.repeat ?: Repeat.NONE
    val titleNow = if (existing != null) text.trim() else (parsed?.title ?: text.trim())

    fun build(): Task {
        val day = when (scopeNow) {
            Scope.DAY -> dateNow
            Scope.MONTH -> YearMonth.from(dateNow).atEndOfMonth()
            Scope.YEAR -> LocalDate.of(dateNow.year, 12, 31)
        }
        val base = existing ?: Task(title = "", day = 0)
        return base.copy(
            title = titleNow,
            notes = notes.trim(),
            scope = scopeNow,
            day = day.toEpochDay(),
            minute = if (scopeNow == Scope.DAY) minuteNow else null,
            important = importantNow,
            remindBefore = remind,
            repeat = repeatNow,
        )
    }

    fun save() {
        if (text.isBlank()) return
        onSave(listOf(build()))
    }

    LaunchedEffect(Unit) { if (existing == null) runCatching { focus.requestFocus() } }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Text(if (existing == null) "New task" else "Edit task", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; aiTasks = null },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text("Task") },
            placeholder = { Text("Gym kal 6 baje · Passport is mahine") },
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
        if (parsed != null && parsed.title != text.trim()) {
            Text(
                "Saves as “${parsed.title}”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Scope.entries.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = scopeNow == s,
                    onClick = { scopeSet = s },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = Scope.entries.size),
                ) { Text(s.label) }
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val dateText = when (scopeNow) {
                Scope.DAY -> Fmt.relativeDay(dateNow, today)
                Scope.MONTH -> Fmt.monthTitle(YearMonth.from(dateNow))
                Scope.YEAR -> dateNow.year.toString()
            }
            AssistChip(onClick = { showDate = true }, label = { Text(dateText) }, leadingIcon = { Icon(Icons.Default.DateRange, null, Modifier.size(18.dp)) })
            if (scopeNow == Scope.DAY) {
                AssistChip(
                    onClick = { showTime = true },
                    label = { Text(minuteNow?.let { Fmt.time(context, it) } ?: "Add time") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_notification), null, Modifier.size(18.dp)) },
                )
            }
            FilterChip(
                selected = importantNow,
                onClick = { importantSet = !importantNow },
                label = { Text("Important") },
                leadingIcon = { Icon(Icons.Default.Star, null, Modifier.size(18.dp)) },
            )
            if (scopeNow == Scope.DAY && minuteNow != null) {
                AssistChip(
                    onClick = { remind = Fmt.REMIND_CHOICES[(Fmt.REMIND_CHOICES.indexOf(remind) + 1) % Fmt.REMIND_CHOICES.size] },
                    label = { Text(Fmt.remindLabel(remind)) },
                    leadingIcon = { Icon(Icons.Default.Notifications, null, Modifier.size(18.dp)) },
                )
            }
            AssistChip(
                onClick = { repeatSet = Repeat.entries[(repeatNow.ordinal + 1) % Repeat.entries.size] },
                label = { Text(Fmt.repeatLabel(repeatNow)) },
                leadingIcon = { Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)) },
            )
        }
        if (!compact || existing != null) {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("Notes (optional)") },
                maxLines = 4,
            )
        }

        if (AiClient.enabled && settings.ai) {
            val goal = existing != null && existing.scope != Scope.DAY
            if (existing == null || goal) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    enabled = !aiBusy && text.isNotBlank(),
                    onClick = {
                        aiBusy = true
                        aiNote = null
                        scope.launch {
                            val result = runCatching {
                                if (goal && existing != null) AiClient.breakdown(context, existing, LocalDateTime.now())
                                else AiClient.parse(context, text, LocalDateTime.now())
                            }
                            aiBusy = false
                            result.onSuccess { r ->
                                when {
                                    r.help != null -> { help = r.help }
                                    r.tasks.isEmpty() -> { aiNote = "Claude found no task in that." }
                                    else -> { aiTasks = r.tasks }
                                }
                            }.onFailure { e ->
                                aiNote = e.message ?: "AI is not reachable right now."
                            }
                        }
                    },
                ) {
                    if (aiBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(painterResource(R.drawable.ic_sparkle), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (goal) "Break into steps with AI" else "Let AI read it (many tasks at once)")
                }
            }
        }
        aiNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 4.dp)) }
        aiTasks?.let { list ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(if (list.size == 1) "Claude found 1 task" else "Claude found ${list.size} tasks", fontWeight = FontWeight.SemiBold)
                    list.forEach { p ->
                        val whenText = when (p.scope) {
                            Scope.DAY -> Fmt.relativeDay(p.date, today) + (p.minute?.let { " · " + Fmt.time(context, it) } ?: "")
                            Scope.MONTH -> Fmt.monthTitle(YearMonth.from(p.date))
                            Scope.YEAR -> p.date.year.toString()
                        }
                        Text("• ${p.title} — $whenText", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { aiTasks = null }) { Text("Discard") }
                        Button(onClick = { onSave(list.map { it.toTask(remind) }) }) { Text("Add all") }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onDelete != null) {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { save() }, enabled = text.isNotBlank()) { Text("Save") }
        }
    }

    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = dateNow.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { dateSet = LocalDate.ofEpochDay(it / 86_400_000L) }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = picker) }
    }

    if (showTime) {
        val start = minuteNow ?: ((LocalTime.now().hour + 1) % 24) * 60
        val picker = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60, is24Hour = DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    timeSet = picker.hour * 60 + picker.minute
                    timeTouched = true
                    showTime = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    timeSet = null
                    timeTouched = true
                    showTime = false
                }) { Text("No time") }
            },
            text = { TimePicker(state = picker) },
        )
    }

    help?.let { message ->
        AlertDialog(
            onDismissRequest = { help = null },
            confirmButton = { TextButton(onClick = { help = null }) { Text("Close") } },
            title = { Text("You're not alone") },
            text = { Text(message) },
        )
    }
}
