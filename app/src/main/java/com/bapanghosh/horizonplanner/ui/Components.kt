@file:OptIn(ExperimentalMaterial3Api::class)

package com.bapanghosh.horizonplanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizons
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** The clock for the screen: it moves on each minute and when the app comes back. */
@Composable
fun rememberNow(): State<LocalDateTime> {
    val state = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L + 200L)
            state.value = LocalDateTime.now()
        }
    }
    LifecycleResumeEffect(Unit) {
        state.value = LocalDateTime.now()
        onPauseOrDispose { }
    }
    return state
}

@Composable
fun SectionTitle(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun EmptyNote(title: String, body: String? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One task: a tick, its title, when it is due, and marks for important and repeating. */
@Composable
fun TaskRow(task: Task, now: LocalDateTime, onToggle: () -> Unit, onClick: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val late = Horizons.isLate(task, now)
    val left = Horizons.minutesLeft(task, now)
    val soon = left != null && left <= 60
    val meta = Fmt.meta(context, task, now) + if (soon && left != null) " · in " + Fmt.duration(left.toLong()) else ""
    Surface(onClick = onClick, color = c.background) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = task.isDone,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(uncheckedColor = if (late) c.error else c.onSurfaceVariant),
            )
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                    color = if (task.isDone) c.onSurfaceVariant else c.onSurface,
                )
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            late -> c.error
                            soon -> c.primary
                            else -> c.onSurfaceVariant
                        },
                        fontWeight = if (late || soon) FontWeight.SemiBold else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (task.repeat != Repeat.NONE) {
                Icon(Icons.Default.Refresh, contentDescription = "Repeats", tint = c.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(18.dp))
            }
            if (task.important) {
                Icon(Icons.Default.Star, contentDescription = "Important", tint = c.secondary, modifier = Modifier.padding(start = 6.dp).size(20.dp))
            }
        }
    }
}

/** A row that also deletes with a swipe to the left. */
@Composable
fun TaskItem(task: Task, now: LocalDateTime, onToggle: (Task) -> Unit, onEdit: (Task) -> Unit, onDelete: (Task) -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete(task)
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        TaskRow(task, now, onToggle = { onToggle(task) }, onClick = { onEdit(task) })
    }
}

private val WEEK = DayOfWeek.values().toList()

/** A month as a grid of days, Monday first. Every date can be tapped. */
@Composable
fun CalendarGrid(month: YearMonth, selected: LocalDate, now: LocalDateTime, byDay: Map<Long, List<Task>>, onSelect: (LocalDate) -> Unit) {
    val today = now.toLocalDate()
    val lead = month.atDay(1).dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (lead + days + 6) / 7
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            WEEK.forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - lead + 1
                    if (n < 1 || n > days) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val d = month.atDay(n)
                        DayCell(d, d == selected, d == today, byDay[d.toEpochDay()].orEmpty(), now, Modifier.weight(1f), onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(d: LocalDate, selected: Boolean, isToday: Boolean, list: List<Task>, now: LocalDateTime, modifier: Modifier, onSelect: (LocalDate) -> Unit) {
    val c = MaterialTheme.colorScheme
    val bg = when {
        selected -> c.primary
        isToday -> c.primaryContainer
        else -> Color.Transparent
    }
    val fg = when {
        selected -> c.onPrimary
        isToday -> c.onPrimaryContainer
        d.isBefore(now.toLocalDate()) -> c.onSurfaceVariant
        else -> c.onSurface
    }
    val open = list.count { !it.isDone }
    Box(
        modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable { onSelect(d) }
            .semantics { contentDescription = Fmt.dayLong(d) + ", " + (if (list.isEmpty()) "no tasks" else "${list.size} tasks, $open open") },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${d.dayOfMonth}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = fg,
            )
            Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                list.take(3).forEach { t ->
                    val dot = when {
                        selected -> c.onPrimary
                        t.isDone -> c.outline
                        Horizons.isLate(t, now) -> c.error
                        t.important -> c.secondary
                        else -> c.primary
                    }
                    Box(Modifier.size(5.dp).clip(CircleShape).background(dot))
                }
            }
        }
    }
}

/** Seven days around a date, for quick jumps. */
@Composable
fun WeekRow(selected: LocalDate, now: LocalDateTime, tasks: List<Task>, onSelect: (LocalDate) -> Unit) {
    val monday = selected.minusDays((selected.dayOfWeek.value - 1).toLong())
    val byDay = remember(tasks) { tasks.filter { it.scope == Scope.DAY }.groupBy { it.day } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        for (i in 0 until 7) {
            val d = monday.plusDays(i.toLong())
            DayCell(d, d == selected, d == now.toLocalDate(), byDay[d.toEpochDay()].orEmpty(), now, Modifier.weight(1f), onSelect)
        }
    }
}

fun Task.onDay(d: LocalDate): Boolean = scope == Scope.DAY && date == d
