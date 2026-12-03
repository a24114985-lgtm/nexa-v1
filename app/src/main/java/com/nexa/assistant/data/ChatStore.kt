package com.nexa.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps the last chat messages on the phone so they survive closing the app. */
class ChatStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "chat.json")

    fun load(): List<ChatMessage> {
        return try {
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    id = o.getString("id"),
                    role = o.getString("role"),
                    text = o.getString("text"),
                    time = o.getLong("time"),
                    isError = o.optBoolean("err", false),
                    kind = o.optString("kind", "text"),
                    ok = o.optBoolean("ok", true)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(list: List<ChatMessage>) {
        try {
            val arr = JSONArray()
            list.takeLast(200).forEach {
                arr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("role", it.role)
                        .put("text", it.text)
                        .put("time", it.time)
                        .put("err", it.isError)
                        .put("kind", it.kind)
                        .put("ok", it.ok)
                )
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
