package com.bapanghosh.horizonplanner.data

import org.json.JSONArray
import org.json.JSONObject

/** Plain JSON backup, so people can move their plans to a new phone or keep a copy. */
object Backup {
    private const val FORMAT = "horizon-planner"

    fun toJson(tasks: List<Task>): String {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("title", t.title)
                    .put("notes", t.notes)
                    .put("scope", t.scope.name)
                    .put("day", t.day)
                    .put("minute", t.minute ?: JSONObject.NULL)
                    .put("important", t.important)
                    .put("remindBefore", t.remindBefore)
                    .put("repeat", t.repeat.name)
                    .put("doneAt", t.doneAt ?: JSONObject.NULL)
                    .put("createdAt", t.createdAt)
            )
        }
        return JSONObject().put("format", FORMAT).put("version", 1).put("tasks", arr).toString(2)
    }

    fun fromJson(text: String): List<Task> {
        val root = JSONObject(text)
        require(root.optString("format") == FORMAT) { "Not a Horizon Planner backup" }
        val arr = root.getJSONArray("tasks")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Task(
                title = o.getString("title"),
                notes = o.optString("notes"),
                scope = runCatching { Scope.valueOf(o.optString("scope")) }.getOrDefault(Scope.DAY),
                day = o.getLong("day"),
                minute = if (o.isNull("minute")) null else o.getInt("minute"),
                important = o.optBoolean("important"),
                remindBefore = o.optInt("remindBefore", 10),
                repeat = runCatching { Repeat.valueOf(o.optString("repeat")) }.getOrDefault(Repeat.NONE),
                doneAt = if (o.isNull("doneAt")) null else o.getLong("doneAt"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }
    }
}
