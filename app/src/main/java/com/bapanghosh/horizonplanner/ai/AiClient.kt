package com.bapanghosh.horizonplanner.ai

import android.content.Context
import com.bapanghosh.horizonplanner.BuildConfig
import com.bapanghosh.horizonplanner.app
import com.bapanghosh.horizonplanner.data.Repeat
import com.bapanghosh.horizonplanner.data.Scope
import com.bapanghosh.horizonplanner.data.Task
import com.bapanghosh.horizonplanner.data.date
import com.bapanghosh.horizonplanner.data.isDone
import com.bapanghosh.horizonplanner.domain.Horizon
import com.bapanghosh.horizonplanner.domain.Horizons
import com.bapanghosh.horizonplanner.domain.Parsed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/**
 * Talks to your own AI server (backend/ in this repo), which holds the Claude API key.
 * The key never ships inside the app. With no server set, the app uses its offline logic.
 */
object AiClient {
    val enabled: Boolean get() = BuildConfig.AI_BASE_URL.startsWith("https://")

    class Result(val tasks: List<Parsed>, val help: String?)

    /** Turns a note into one or more tasks. */
    suspend fun parse(context: Context, text: String, now: LocalDateTime): Result = withContext(Dispatchers.IO) {
        val body = base(now).put("text", text)
        val r = post(context, "/v1/parse", body)
        Result(readTasks(r.optJSONArray("tasks"), now.toLocalDate()), r.optString("help").ifBlank { null })
    }

    /** A short plan for the open tasks of a horizon. */
    suspend fun plan(context: Context, tasks: List<Task>, now: LocalDateTime, horizon: Horizon): String = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        tasks.filter { !it.isDone }.take(40).forEach { arr.put(taskJson(it, now)) }
        val r = post(context, "/v1/plan", base(now).put("horizon", horizon.name.lowercase(Locale.ROOT)).put("tasks", arr))
        r.optString("help").ifBlank { null } ?: r.getString("plan")
    }

    /** Splits a month or year goal into dated steps. */
    suspend fun breakdown(context: Context, goal: Task, now: LocalDateTime): Result = withContext(Dispatchers.IO) {
        val r = post(context, "/v1/breakdown", base(now).put("goal", taskJson(goal, now)))
        Result(readTasks(r.optJSONArray("tasks"), now.toLocalDate()), r.optString("help").ifBlank { null })
    }

    private fun base(now: LocalDateTime): JSONObject = JSONObject()
        .put("now", now.withNano(0).toString())
        .put("weekday", now.dayOfWeek.name.lowercase(Locale.ROOT))
        .put("tz", ZoneId.systemDefault().id)
        .put("locale", Locale.getDefault().toLanguageTag())

    private fun taskJson(t: Task, now: LocalDateTime): JSONObject = JSONObject()
        .put("title", t.title)
        .put("date", t.date.toString())
        .put("time", t.minute?.let { String.format(Locale.ROOT, "%02d:%02d", it / 60, it % 60) } ?: JSONObject.NULL)
        .put("scope", t.scope.name.lowercase(Locale.ROOT))
        .put("important", t.important)
        .put("late", Horizons.isLate(t, now))

    private fun readTasks(arr: JSONArray?, today: LocalDate): List<Parsed> {
        if (arr == null) return emptyList()
        val out = mutableListOf<Parsed>()
        for (i in 0 until minOf(arr.length(), 12)) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title").trim()
            if (title.isEmpty() || title.length > 300) continue
            val scope = when (o.optString("scope")) {
                "month" -> Scope.MONTH
                "year" -> Scope.YEAR
                else -> Scope.DAY
            }
            val raw = runCatching { LocalDate.parse(o.optString("date")) }.getOrNull() ?: today
            val day = if (raw.isBefore(today.minusYears(1)) || raw.isAfter(today.plusYears(10))) today else raw
            val date = when (scope) {
                Scope.DAY -> day
                Scope.MONTH -> YearMonth.from(day).atEndOfMonth()
                Scope.YEAR -> LocalDate.of(day.year, 12, 31)
            }
            val minute = Regex("^(\\d{1,2}):(\\d{2})").find(o.optString("time"))?.let { m ->
                val h = m.groupValues[1].toInt()
                val mm = m.groupValues[2].toInt()
                if (h < 24 && mm < 60) h * 60 + mm else null
            }
            val repeat = runCatching { Repeat.valueOf(o.optString("repeat", "none").uppercase(Locale.ROOT)) }.getOrDefault(Repeat.NONE)
            out += Parsed(
                title = title,
                date = date,
                minute = if (scope == Scope.DAY) minute else null,
                scope = scope,
                important = o.optBoolean("important"),
                repeat = repeat,
                hasDate = true,
                hasTime = minute != null,
            )
        }
        return out
    }

    private suspend fun post(context: Context, path: String, body: JSONObject): JSONObject {
        val device = context.app.settings.deviceId()
        val conn = (URL(BuildConfig.AI_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("X-App-Key", BuildConfig.AI_APP_KEY)
            setRequestProperty("X-Device-Id", device)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 429) throw IOException("Today's AI limit is used up. It resets tomorrow.")
            if (code !in 200..299) throw IOException("AI server error $code")
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }
}

fun Parsed.toTask(remindBefore: Int): Task = Task(
    title = title,
    scope = scope,
    day = date.toEpochDay(),
    minute = if (scope == Scope.DAY) minute else null,
    important = important,
    remindBefore = remindBefore,
    repeat = repeat,
)
