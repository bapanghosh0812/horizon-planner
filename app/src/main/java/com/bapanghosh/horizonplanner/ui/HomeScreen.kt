@file:OptIn(ExperimentalMaterial3Api::class)

package com.bapanghosh.horizonplanner.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.bapanghosh.horizonplanner.reminders.Reminders
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bapanghosh.horizonplanner.R
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Settings
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.domain.label
import com.bapanghosh.horizonplanner.ui.theme.horizonColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

@Composable
fun HomeScreen(vm: PlannerViewModel, onSettings: () -> Unit) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val now by rememberNow()
    val today = now.toLocalDate()

    var tab by rememberSaveable { mutableStateOf(Horizon.TODAY) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    val month = YearMonth.parse(monthText)
    val selected = LocalDate.ofEpochDay(selectedDay)

    var adding by remember { mutableStateOf<AddRequest?>(null) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var planning by remember { mutableStateOf(false) }
    var dayOpen by remember { mutableStateOf<LocalDate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val groups = remember(tasks, now) { Horizons.group(tasks, now) }

    AskForNotifications(settings, vm)

    val onDelete: (Task) -> Unit = { t ->
        vm.delete(t)
        scope.launch {
            val r = snackbar.showSnackbar("Task deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restore(t)
        }
    }
    val onToggle: (Task) -> Unit = { vm.toggle(it) }
    val onEdit: (Task) -> Unit = { editing = it }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Horizon", fontWeight = FontWeight.Bold)
                        Text(Fmt.dayLong(today), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { planning = true }) {
                        Icon(painterResource(R.drawable.ic_sparkle), contentDescription = "Plan with AI", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    adding = when (tab) {
                        Horizon.TODAY -> AddRequest(today, Scope.DAY)
                        Horizon.MONTH -> AddRequest(if (YearMonth.from(selected) == month) selected else month.atDay(1), Scope.DAY)
                        Horizon.YEAR -> AddRequest(LocalDate.of(year, 12, 31), Scope.YEAR)
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add task") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            HorizonTiles(groups, tab) { tab = it }
            ExactAlarmHint(needed = tasks.any { !it.isDone && it.minute != null && it.remindBefore >= 0 })
            when (tab) {
                Horizon.TODAY -> TodayPane(groups.getValue(Horizon.TODAY), now, onToggle, onEdit, onDelete)
                Horizon.MONTH -> MonthPane(
                    tasks = tasks, now = now, month = month, selected = selected,
                    onMonth = { monthText = it.toString() },
                    onSelect = { selectedDay = it.toEpochDay() },
                    onOpenDay = { dayOpen = it },
                    onAdd = { adding = AddRequest(it, Scope.DAY) },
                    onToggle = onToggle, onEdit = onEdit, onDelete = onDelete,
                )
                Horizon.YEAR -> YearPane(
                    tasks = tasks, coming = groups.getValue(Horizon.YEAR), now = now, year = year,
                    onYear = { year = it },
                    onOpenMonth = { ym ->
                        monthText = ym.toString()
                        selectedDay = (if (YearMonth.from(today) == ym) today else ym.atDay(1)).toEpochDay()
                        tab = Horizon.MONTH
                    },
                    onToggle = onToggle, onEdit = onEdit, onDelete = onDelete,
                )
            }
        }
    }

    adding?.let { req ->
        TaskSheet(request = req, existing = null, prefill = "", settings = settings, onDismiss = { adding = null }, onSave = { list ->
            vm.addAll(list)
            adding = null
        })
    }
    editing?.let { t ->
        TaskSheet(
            request = AddRequest(t.date, t.scope), existing = t, prefill = "", settings = settings,
            onDismiss = { editing = null },
            onSave = { list ->
                list.forEachIndexed { i, task -> if (i == 0) vm.save(task) else vm.save(task.copy(id = 0)) }
                editing = null
            },
            onDelete = {
                editing = null
                onDelete(t)
            },
        )
    }
    if (planning) PlanSheet(groups.getValue(tab), tab, now, settings.ai) { planning = false }
    dayOpen?.let { d -> DaySheet(vm, d, settings) { dayOpen = null } }
}

/** On Android 13+ the app asks once to show reminders. */
@Composable
private fun AskForNotifications(settings: Settings, vm: PlannerViewModel) {
    if (Build.VERSION.SDK_INT < 33 || settings.askedNotifications) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.updateSettings { setAskedNotifications() }
    }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.updateSettings { setAskedNotifications() } else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Android 14+ holds exact alarms back until the user allows them: ask once there are timed tasks. */
@Composable
private fun ExactAlarmHint(needed: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !needed) return
    val context = LocalContext.current
    var exact by remember { mutableStateOf(Reminders.canExact(context)) }
    LifecycleResumeEffect(Unit) {
        exact = Reminders.canExact(context)
        onPauseOrDispose { }
    }
    if (exact) return
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Reminders may come a few minutes late. Allow exact alarms to get them on the minute.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }) { Text("Allow") }
        }
    }
}

/** Today, Month and Year: each tile counts what is open there, and picks the view. */
@Composable
private fun HorizonTiles(groups: Map<Horizon, List<Task>>, selected: Horizon, onSelect: (Horizon) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Horizon.entries.forEach { h ->
            val open = groups.getValue(h).count { !it.isDone }
            val colors = horizonColors(h)
            val isSel = h == selected
            Surface(
                onClick = { onSelect(h) },
                modifier = Modifier.weight(1f).height(78.dp).semantics { this.selected = isSel },
                shape = RoundedCornerShape(20.dp),
                color = colors.container,
                contentColor = colors.content,
                border = if (isSel) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(h.label, style = MaterialTheme.typography.labelLarge, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$open", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(4.dp))
                        Text("open", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayPane(list: List<Task>, now: LocalDateTime, onToggle: (Task) -> Unit, onEdit: (Task) -> Unit, onDelete: (Task) -> Unit) {
    val today = now.toLocalDate()
    val late = list.filter { it.date.isBefore(today) && !it.isDone }
    val todays = list.filterNot { it in late }
    val done = list.count { it.isDone }
    val next = todays.filter { Horizons.minutesLeft(it, now) != null }.minByOrNull { it.minute ?: 0 }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item { Summary(done, list.size, next, now) }
        if (late.isNotEmpty()) {
            item { SectionTitle("Late", color = MaterialTheme.colorScheme.error) }
            items(late, key = { "l" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
        }
        item { SectionTitle("Today") }
        if (todays.isEmpty()) {
            item { EmptyNote("Your day is free", "Tap Add task and write it your way, like “gym kal 6 baje”.") }
        }
        items(todays, key = { "t" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
    }
}

@Composable
private fun Summary(done: Int, total: Int, next: Task?, now: LocalDateTime) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { if (total == 0) 0f else done / total.toFloat() },
                    modifier = Modifier.size(56.dp),
                    strokeWidth = 6.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text("$done/$total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                val headline = when {
                    total == 0 -> "Nothing planned yet"
                    done == total -> "All done for today"
                    else -> "${total - done} left today"
                }
                Text(headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (next != null) {
                    val left = Horizons.minutesLeft(next, now) ?: 0
                    Text(
                        "Next: ${next.title} · ${Fmt.time(context, next.minute ?: 0)} (in ${Fmt.duration(left.toLong())})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthPane(
    tasks: List<Task>,
    now: LocalDateTime,
    month: YearMonth,
    selected: LocalDate,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
) {
    val today = now.toLocalDate()
    val byDay = remember(tasks) { tasks.filter { it.scope == Scope.DAY }.groupBy { it.day } }
    val dayList = byDay[selected.toEpochDay()].orEmpty()
    val goals = tasks.filter { it.scope == Scope.MONTH && YearMonth.from(it.date) == month }
    val inMonth = tasks.filter { it.scope == Scope.DAY && YearMonth.from(it.date) == month }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonth(month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.monthTitle(month), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${inMonth.count { it.isDone }} of ${inMonth.size} done", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onMonth(month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
        }
        if (YearMonth.from(today) != month) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { onMonth(YearMonth.from(today)); onSelect(today) }) { Text("Back to today") }
                }
            }
        }
        item {
            CalendarGrid(month, selected, now, byDay) { d ->
                onSelect(d)
                onOpenDay(d)
            }
        }
        item {
            SectionTitle(Fmt.relativeDay(selected, today) + if (selected != today) " · " + Fmt.dayShort(selected) else "", action = "Add") { onAdd(selected) }
        }
        if (dayList.isEmpty()) item { EmptyNote("Nothing on this day", "Tap Add to plan something for it.") }
        items(dayList, key = { "d" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
        item { SectionTitle("Goals for " + Fmt.monthName(month)) }
        if (goals.isEmpty()) item { EmptyNote("No goals for this month", "Add one with “is mahine …” or pick Month when you add.") }
        items(goals, key = { "g" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
    }
}

@Composable
private fun YearPane(
    tasks: List<Task>,
    coming: List<Task>,
    now: LocalDateTime,
    year: Int,
    onYear: (Int) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onToggle: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
) {
    val today = now.toLocalDate()
    val goals = tasks.filter { it.scope == Scope.YEAR && it.date.year == year }
    val later = coming.filter { it.scope != Scope.YEAR }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onYear(year - 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year") }
                Text("$year", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { onYear(year + 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year") }
            }
        }
        item { MonthCards(tasks, year, today, onOpenMonth) }
        item { SectionTitle("Goals for $year") }
        if (goals.isEmpty()) item { EmptyNote("No goals for $year yet", "Write “is saal …” or pick Year when you add.") }
        items(goals, key = { "y" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
        if (year == today.year && later.isNotEmpty()) {
            item { SectionTitle("Coming up later") }
            items(later, key = { "c" + it.id }) { TaskItem(it, now, onToggle, onEdit, onDelete) }
        }
    }
}

/** Twelve months; each shows what is open, and opens its calendar. */
@Composable
private fun MonthCards(tasks: List<Task>, year: Int, today: LocalDate, onOpenMonth: (YearMonth) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0 until 4) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 3) {
                    val ym = YearMonth.of(year, row * 3 + col + 1)
                    val inside = tasks.filter { it.scope != Scope.YEAR && YearMonth.from(it.date) == ym }
                    val open = inside.count { !it.isDone }
                    val isNow = ym == YearMonth.from(today)
                    Surface(
                        onClick = { onOpenMonth(ym) },
                        modifier = Modifier.weight(1f).height(72.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (isNow) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text(Fmt.monthName(ym).take(3), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    inside.isEmpty() -> "Free"
                                    open == 0 -> "All done"
                                    else -> "$open open"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (inside.isNotEmpty()) {
                                LinearProgressIndicator(
                                    progress = { inside.count { it.isDone } / inside.size.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    drawStopIndicator = {},
                                )
                            } else {
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
