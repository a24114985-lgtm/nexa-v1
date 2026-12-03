package com.nexa.assistant.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Stores all app settings, the (encrypted) API keys and the daily usage counters.
 * Google resets Gemini daily limits at midnight Pacific Time, so usage days follow that clock.
 */
class SettingsRepo(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("nexa_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    // ---------- date helpers ----------
    private fun fmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("America/Los_Angeles")
    }

    private fun today(): String = fmt().format(Date())

    private fun cutoff(daysAgo: Int): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return fmt().format(cal.time)
    }

    // ---------- keys ----------
    private fun readKeys(): List<ApiKey> {
        val raw = sp.getString("keys", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val value = Crypto.decrypt(o.getString("enc")) ?: return@mapNotNull null
                ApiKey(o.getString("id"), o.getString("label"), value)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeKeys(keys: List<ApiKey>) {
        val arr = JSONArray()
        keys.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("label", it.label)
                    .put("enc", Crypto.encrypt(it.value))
            )
        }
        sp.edit().putString("keys", arr.toString()).apply()
    }

    // ---------- usage ----------
    private fun readUsageAll(): Map<String, DayUsage> {
        val raw = sp.getString("usage", null) ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            val out = mutableMapOf<String, DayUsage>()
            val names = o.keys()
            while (names.hasNext()) {
                val k = names.next()
                val u = o.getJSONObject(k)
                out[k] = DayUsage(
                    requests = u.optInt("r", 0),
                    tokens = u.optLong("t", 0L),
                    errors = u.optInt("e", 0),
                    limited = u.optBoolean("l", false)
                )
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun writeUsageAll(map: Map<String, DayUsage>) {
        val o = JSONObject()
        map.forEach { (k, u) ->
            o.put(
                k,
                JSONObject().put("r", u.requests).put("t", u.tokens).put("e", u.errors).put("l", u.limited)
            )
        }
        sp.edit().putString("usage", o.toString()).apply()
    }

    private fun updateUsage(keyId: String, change: (DayUsage) -> DayUsage) {
        val all = readUsageAll().toMutableMap()
        val k = "$keyId|${today()}"
        all[k] = change(all[k] ?: DayUsage())
        val limit = cutoff(14)
        writeUsageAll(all.filterKeys { it.substringAfter('|') >= limit })
        refresh()
    }

    fun recordUsage(keyId: String, tokens: Int) =
        updateUsage(keyId) { it.copy(requests = it.requests + 1, tokens = it.tokens + tokens) }

    fun recordError(keyId: String, limited: Boolean) =
        updateUsage(keyId) { it.copy(errors = it.errors + 1, limited = it.limited || limited) }

    // ---------- load ----------
    private fun load(): Settings {
        val keys = readKeys()
        var active = sp.getString("activeKeyId", null)
        if (keys.none { it.id == active }) active = keys.firstOrNull()?.id
        val t = today()
        val usage = readUsageAll()
        val todayMap = keys.associate { it.id to (usage["${it.id}|$t"] ?: DayUsage()) }
        return Settings(
            assistantName = sp.getString("assistantName", "Nexa").orEmpty().ifBlank { "Nexa" },
            userName = sp.getString("userName", "").orEmpty(),
            model = sp.getString("model", DEFAULT_MODEL).orEmpty().ifBlank { DEFAULT_MODEL },
            askConfirm = sp.getBoolean("askConfirm", false),
            autoRotate = sp.getBoolean("autoRotate", true),
            theme = sp.getString("theme", "system").orEmpty(),
            dailyLimit = sp.getInt("dailyLimit", 250),
            voiceLang = sp.getString("voiceLang", "en-US").orEmpty().ifBlank { "en-US" },
            speakReplies = sp.getBoolean("speakReplies", true),
            caps = sp.getStringSet("caps", emptySet())?.toSet() ?: emptySet(),
            keys = keys,
            activeKeyId = active,
            usageToday = todayMap
        )
    }

    fun refresh() {
        _state.value = load()
    }

    /** Keys in the order they should be tried: active first, keys that already hit today's limit last. */
    fun orderedKeys(): List<ApiKey> {
        val s = _state.value
        val active = s.keys.firstOrNull { it.id == s.activeKeyId }
        val rest = s.keys.filter { it.id != s.activeKeyId }
        val ordered = listOfNotNull(active) + rest
        val (fresh, limited) = ordered.partition { s.usageToday[it.id]?.limited != true }
        return fresh + limited
    }

    // ---------- setters ----------
    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
        refresh()
    }

    fun setAssistantName(v: String) = edit { putString("assistantName", v) }
    fun setUserName(v: String) = edit { putString("userName", v) }
    fun setModel(v: String) = edit { putString("model", v.trim().removePrefix("models/")) }
    fun setAskConfirm(v: Boolean) = edit { putBoolean("askConfirm", v) }
    fun setAutoRotate(v: Boolean) = edit { putBoolean("autoRotate", v) }
    fun setTheme(v: String) = edit { putString("theme", v) }
    fun setDailyLimit(v: Int) = edit { putInt("dailyLimit", v.coerceIn(1, 1_000_000)) }
    fun setActive(id: String) = edit { putString("activeKeyId", id) }
    fun setVoiceLang(v: String) = edit { putString("voiceLang", v) }
    fun setSpeakReplies(v: Boolean) = edit { putBoolean("speakReplies", v) }

    fun setCap(key: String, on: Boolean) {
        val now = (sp.getStringSet("caps", emptySet()) ?: emptySet()).toMutableSet()
        if (on) now.add(key) else now.remove(key)
        edit { putStringSet("caps", HashSet(now)) }
    }

    fun addKey(label: String, value: String) {
        val clean = value.trim()
        if (clean.isEmpty()) return
        val keys = readKeys()
        if (keys.any { it.value == clean }) return
        val newKey = ApiKey(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "Key ${keys.size + 1}" },
            value = clean
        )
        writeKeys(keys + newKey)
        if (keys.isEmpty()) sp.edit().putString("activeKeyId", newKey.id).apply()
        refresh()
    }

    fun removeKey(id: String) {
        writeKeys(readKeys().filter { it.id != id })
        refresh()
    }
}
