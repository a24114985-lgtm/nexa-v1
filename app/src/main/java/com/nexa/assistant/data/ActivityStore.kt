package com.nexa.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** The Activity Log: a record of everything the assistant did on the phone. */
class ActivityStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "activity.json")

    fun load(): List<ActivityEntry> {
        return try {
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ActivityEntry(
                    id = o.getString("id"),
                    time = o.getLong("time"),
                    title = o.getString("title"),
                    detail = o.optString("detail", ""),
                    ok = o.optBoolean("ok", true)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(list: List<ActivityEntry>) {
        try {
            val arr = JSONArray()
            list.takeLast(300).forEach {
                arr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("time", it.time)
                        .put("title", it.title)
                        .put("detail", it.detail)
                        .put("ok", it.ok)
                )
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
