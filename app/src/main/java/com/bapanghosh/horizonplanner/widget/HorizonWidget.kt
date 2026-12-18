package com.bapanghosh.horizonplanner.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bapanghosh.horizonplanner.PopupActivity
import com.bapanghosh.horizonplanner.R
import com.bapanghosh.horizonplanner.app
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.ui.Fmt
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.glance.color.ColorProvider as DayNight

/** Brand colours with a twin for dark mode. */
private object W {
    val bg = DayNight(Color(0xFFF4F6FE), Color(0xFF111A3A))
    val cell = DayNight(Color(0xFFFFFFFF), Color(0xFF1C2750))
    val ink = DayNight(Color(0xFF111B33), Color(0xFFE6EBFA))
    val soft = DayNight(Color(0xFF4A5470), Color(0xFFB3BDD6))
    val accent = DayNight(Color(0xFF1B3D9C), Color(0xFFADC7FF))
    val onAccent = DayNight(Color(0xFFFFFFFF), Color(0xFF0F1E4D))
    val late = DayNight(Color(0xFFB3261E), Color(0xFFFFB4AB))
    val month = DayNight(Color(0xFFFFE08A), Color(0xFF594500))
    val onMonth = DayNight(Color(0xFF261A00), Color(0xFFFFE08A))
    val year = DayNight(Color(0xFFFFD8E6), Color(0xFF7D2750))
    val onYear = DayNight(Color(0xFF3E0021), Color(0xFFFFD8E6))
}

class HorizonWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.app.repo
        val initial = repo.all()
        provideContent {
            val flow = remember { repo.observeAll() }
            val tasks by flow.collectAsState(initial = initial)
            WidgetBody(tasks)
        }
    }

    companion object {
        suspend fun refresh(context: Context) = HorizonWidget().updateAll(context)
    }
}

class HorizonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HorizonWidget()
}

val TaskIdKey = ActionParameters.Key<Long>("task_id")

/** The tick on a widget row: marks the task done or open without opening the app. */
class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskIdKey] ?: return
        context.app.repo.toggle(id)
    }
}

private fun popup(context: Context, mode: String, day: LocalDate): Intent = PopupActivity.intent(context, mode, day.toEpochDay())

@Composable
private fun WidgetBody(tasks: List<Task>) {
    val context = LocalContext.current
    val size = LocalSize.current
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val groups = Horizons.group(tasks, now)
    val todays = groups.getValue(Horizon.TODAY)
    val open = todays.count { !it.isDone }
    val late = todays.count { Horizons.isLate(it, now) }
    val monthOpen = groups.getValue(Horizon.MONTH).count { !it.isDone }
    val yearOpen = groups.getValue(Horizon.YEAR).count { !it.isDone }
    val dateLabel = today.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
    val headline = when {
        todays.isEmpty() -> "Day is free"
        open == 0 -> "All done"
        late > 0 -> "$open left · $late late"
        else -> "$open left"
    }

    Column(
        modifier = GlanceModifier.fillMaxSize().background(W.bg).cornerRadius(24.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(popup(context, "day", today)))) {
                Text(text = "Today · $dateLabel", style = TextStyle(color = W.soft, fontSize = 12.sp), maxLines = 1)
                Text(
                    text = headline,
                    style = TextStyle(color = if (late > 0) W.late else W.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
            Box(
                modifier = GlanceModifier.size(42.dp).cornerRadius(21.dp).background(W.accent)
                    .clickable(actionStartActivity(popup(context, "add", today))),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_add),
                    contentDescription = "Add task",
                    modifier = GlanceModifier.size(22.dp),
                    colorFilter = ColorFilter.tint(W.onAccent),
                )
            }
        }

        if (size.height >= 210.dp) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            WeekStrip(context, today, tasks)
        }
        Spacer(modifier = GlanceModifier.height(6.dp))

        if (todays.isEmpty()) {
            Box(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth().clickable(actionStartActivity(popup(context, "add", today))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nothing planned. Tap + to add.",
                    style = TextStyle(color = W.soft, fontSize = 13.sp, textAlign = TextAlign.Center),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                items(todays, itemId = { it.id }) { task -> TaskLine(context, task, now) }
            }
        }

        if (size.height >= 150.dp) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Pill("Month · $monthOpen", W.month, W.onMonth, popup(context, "month", today), GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(8.dp))
                Pill("Year · $yearOpen", W.year, W.onYear, popup(context, "year", today), GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun TaskLine(context: Context, task: Task, now: LocalDateTime) {
    val late = Horizons.isLate(task, now)
    val meta = Fmt.meta(context, task, now)
    Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        CheckBox(
            checked = task.isDone,
            onCheckedChange = actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to task.id)),
            colors = CheckboxDefaults.colors(checkedColor = W.accent, uncheckedColor = if (late) W.late else W.soft),
        )
        Column(
            modifier = GlanceModifier.defaultWeight().padding(start = 2.dp)
                .clickable(actionStartActivity(popup(context, "day", task.date))),
        ) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = if (task.isDone) W.soft else W.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                ),
                maxLines = 1,
            )
            if (meta.isNotEmpty()) {
                Text(text = meta, style = TextStyle(color = if (late) W.late else W.soft, fontSize = 12.sp), maxLines = 1)
            }
        }
    }
}

/**
 * Today and the next 6 days. Each date opens its own list.
 * Glance keeps at most 10 children in a Row, so the gaps are padding inside each cell, not Spacers.
 */
@Composable
private fun WeekStrip(context: Context, today: LocalDate, tasks: List<Task>) {
    val letter = DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val d = today.plusDays(i.toLong())
            val count = tasks.count { it.scope == Scope.DAY && it.day == d.toEpochDay() && !it.isDone }
            val isToday = i == 0
            val fg: ColorProvider = if (isToday) W.onAccent else W.ink
            Box(modifier = GlanceModifier.defaultWeight().padding(horizontal = 1.5.dp)) {
                Column(
                    modifier = GlanceModifier.fillMaxWidth().cornerRadius(12.dp).background(if (isToday) W.accent else W.cell)
                        .padding(vertical = 4.dp).clickable(actionStartActivity(popup(context, "day", d))),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = d.format(letter), style = TextStyle(color = if (isToday) W.onAccent else W.soft, fontSize = 11.sp, textAlign = TextAlign.Center))
                    Text(text = "${d.dayOfMonth}", style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                    Text(text = if (count > 0) "•".repeat(minOf(count, 3)) else " ", style = TextStyle(color = fg, fontSize = 10.sp, textAlign = TextAlign.Center))
                }
            }
        }
    }
}

@Composable
private fun Pill(label: String, bg: ColorProvider, fg: ColorProvider, intent: Intent, modifier: GlanceModifier) {
    Box(
        modifier = modifier.height(30.dp).cornerRadius(15.dp).background(bg).clickable(actionStartActivity(intent)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}
