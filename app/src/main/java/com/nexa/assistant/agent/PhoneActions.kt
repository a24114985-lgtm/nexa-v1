package com.nexa.assistant.agent

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.nexa.assistant.services.NexaAccessibilityService
import com.nexa.assistant.services.NexaNotificationListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.net.URLEncoder
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class ToolResult(val ok: Boolean, val message: String)

/** Does the real work on the phone for every tool the AI can call. */
class PhoneActions(context: Context) {
    private val app = context.applicationContext

    private val noScreen =
        "Screen control is not active. Ask the user to turn on Nexa in Android Settings -> Accessibility."

    private fun svc() = NexaAccessibilityService.instance

    private fun start(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ctx: Context = svc() ?: app
        ctx.startActivity(intent)
    }

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    // ------------------------------------------------------------------ dispatcher

    suspend fun execute(name: String, a: JSONObject): ToolResult {
        return try {
            when (name) {
                "get_datetime" -> dateTime()
                "get_battery" -> battery()
                "wait_seconds" -> {
                    val s = a.optInt("seconds", 2).coerceIn(1, 8)
                    delay(s * 1000L)
                    ToolResult(true, "Waited $s seconds.")
                }
                "find_contact" -> findContact(a.optString("name"))
                "make_call" -> makeCall(a.optString("target"))
                "send_sms" -> sendSms(a.optString("to"), a.optString("message"))
                "open_app" -> openApp(a.optString("app_name"))
                "open_url" -> openUrl(a.optString("url"))
                "search_web" -> viewUri("https://www.google.com/search?q=" + enc(a.optString("query")), "Showing search results.")
                "youtube_search" -> viewUri(
                    "https://www.youtube.com/results?search_query=" + enc(a.optString("query")),
                    "Showing YouTube results."
                )
                "navigate_to" -> navigate(a.optString("place"))
                "open_settings" -> openSettings(a.optString("section"))
                "open_camera" -> {
                    start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                    ToolResult(true, "Camera opened.")
                }
                "compose_email" -> composeEmail(a.optString("to"), a.optString("subject"), a.optString("body"))
                "add_calendar_event" -> addEvent(a.optString("title"), a.optString("start"), a.optString("description"))
                "share_text" -> shareText(a.optString("text"))
                "set_alarm" -> setAlarm(a.optInt("hour", -1), a.optInt("minute", -1), a.optString("label"))
                "set_timer" -> setTimer(a.optInt("seconds", -1), a.optString("label"))
                "set_flashlight" -> flashlight(a.optBoolean("on"))
                "set_volume" -> volume(a.optInt("percent", -1), a.optString("stream"))
                "copy_to_clipboard" -> clipboard(a.optString("text"))
                "read_screen" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    ToolResult(true, s.readScreen())
                }
                "tap_text" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    val t = a.optString("text")
                    if (s.tapText(t)) {
                        delay(700)
                        ToolResult(true, "Tapped \"$t\".")
                    } else ToolResult(false, "Could not find \"$t\" on the screen. Use read_screen to see what is there.")
                }
                "tap_xy" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    if (s.tap(a.optDouble("x").toFloat(), a.optDouble("y").toFloat())) {
                        delay(700)
                        ToolResult(true, "Tapped.")
                    } else ToolResult(false, "The tap did not go through.")
                }
                "type_text" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    if (s.typeText(a.optString("text"), a.optBoolean("append", false))) {
                        delay(400)
                        ToolResult(true, "Typed the text.")
                    } else ToolResult(false, "No input field found. Tap a text box first, then try again.")
                }
                "scroll" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    // scrolling DOWN means the finger moves UP
                    val finger = if (a.optString("direction") == "up") "down" else "up"
                    if (s.swipe(finger)) {
                        delay(500)
                        ToolResult(true, "Scrolled ${a.optString("direction")}.")
                    } else ToolResult(false, "Scrolling failed.")
                }
                "swipe" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    if (s.swipe(a.optString("direction"))) {
                        delay(500)
                        ToolResult(true, "Swiped ${a.optString("direction")}.")
                    } else ToolResult(false, "The swipe failed.")
                }
                "press_key" -> {
                    val s = svc() ?: return ToolResult(false, noScreen)
                    val k = a.optString("action")
                    if (s.global(k)) {
                        delay(600)
                        ToolResult(true, "Pressed $k.")
                    } else ToolResult(false, "Could not press $k on this phone.")
                }
                "send_whatsapp_message" -> whatsapp(a.optString("contact"), a.optString("message"))
                "read_notifications" -> notifications(a.optInt("limit", 10))
                else -> ToolResult(false, "Unknown tool: $name")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            ToolResult(false, "Android blocked this action (permission missing). ${e.message.orEmpty()}")
        } catch (e: ActivityNotFoundException) {
            ToolResult(false, "No app on this phone can do that.")
        } catch (e: Exception) {
            ToolResult(false, "Failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    // ------------------------------------------------------------------ info

    private fun dateTime(): ToolResult {
        val tz = TimeZone.getDefault()
        val f = SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale.US).apply { timeZone = tz }
        return ToolResult(true, "${f.format(Date())} (${tz.id})")
    }

    private fun battery(): ToolResult {
        val i = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return ToolResult(false, "Battery information is not available.")
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else -1
        return ToolResult(true, "Battery $pct%, ${if (charging) "charging" else "not charging"}.")
    }

    private fun notifications(limit: Int): ToolResult {
        if (!NexaNotificationListener.connected) {
            return ToolResult(false, "Notification access is not active. Ask the user to allow it in Settings -> Permissions.")
        }
        val items = NexaNotificationListener.recent.toList().takeLast(limit.coerceIn(1, 30)).reversed()
        if (items.isEmpty()) return ToolResult(true, "There are no recent notifications.")
        val tf = DateFormat.getTimeInstance(DateFormat.SHORT)
        return ToolResult(
            true,
            items.joinToString("\n") { "- [${tf.format(Date(it.time))}] ${it.app}: ${it.title} - ${it.text}".take(300) }
        )
    }

    // ------------------------------------------------------------------ contacts / calls / sms

    private data class Contact(val name: String, val number: String)

    private fun digits(s: String) = s.filter { it.isDigit() }

    private fun searchContacts(q: String): List<Contact> {
        val out = mutableListOf<Contact>()
        app.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            "${Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$q%"),
            "${Phone.DISPLAY_NAME} ASC"
        )?.use { c ->
            while (c.moveToNext() && out.size < 60) {
                out.add(Contact(c.getString(0).orEmpty(), c.getString(1).orEmpty()))
            }
        }
        return out.distinctBy { digits(it.number) }
    }

    private fun findContact(name: String): ToolResult {
        if (!has(Manifest.permission.READ_CONTACTS)) {
            return ToolResult(false, "Contacts access is not granted. Ask the user to enable it in Settings -> Permissions.")
        }
        val found = searchContacts(name.trim()).take(8)
        if (found.isEmpty()) return ToolResult(false, "No contact found matching \"$name\".")
        return ToolResult(true, found.joinToString("\n") { "- ${it.name}: ${it.number}" })
    }

    private sealed class Resolved {
        class Ok(val label: String, val number: String) : Resolved()
        class Fail(val message: String) : Resolved()
    }

    private val numberRegex = Regex("""^[+]?[0-9 ()\-]{5,}$""")

    private fun resolve(target: String): Resolved {
        val t = target.trim()
        if (t.isEmpty()) return Resolved.Fail("No contact or number was given.")
        if (numberRegex.matches(t)) return Resolved.Ok(t, t)
        if (!has(Manifest.permission.READ_CONTACTS)) {
            return Resolved.Fail(
                "Contacts access is not granted, so \"$t\" can't be looked up. Use a phone number, " +
                    "or ask the user to enable Contacts in Settings -> Permissions."
            )
        }
        val found = searchContacts(t)
        if (found.isEmpty()) return Resolved.Fail("No contact found matching \"$t\".")
        val names = found.map { it.name }.distinct()
        val exact = found.filter { it.name.equals(t, ignoreCase = true) }
        val pick = when {
            exact.isNotEmpty() -> exact
            names.size == 1 -> found
            else -> null
        } ?: return Resolved.Fail("Several contacts match: ${names.take(5).joinToString()}. Ask the user which one they mean.")
        val c = pick.first()
        return Resolved.Ok(c.name, c.number)
    }

    private fun makeCall(target: String): ToolResult {
        val r = resolve(target)
        if (r is Resolved.Fail) return ToolResult(false, r.message)
        r as Resolved.Ok
        val clean = r.number.filter { it.isDigit() || it == '+' }
        val uri = Uri.fromParts("tel", clean, null)
        return if (has(Manifest.permission.CALL_PHONE)) {
            start(Intent(Intent.ACTION_CALL, uri))
            ToolResult(true, "Calling ${r.label} (${r.number}).")
        } else {
            start(Intent(Intent.ACTION_DIAL, uri))
            ToolResult(true, "Phone permission is not granted, so the dialer was opened with ${r.label}'s number; the user must press call.")
        }
    }

    @Suppress("DEPRECATION")
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) app.getSystemService(SmsManager::class.java) ?: SmsManager.getDefault()
        else SmsManager.getDefault()

    private fun sendSms(to: String, message: String): ToolResult {
        if (message.isBlank()) return ToolResult(false, "The message is empty.")
        if (!has(Manifest.permission.SEND_SMS)) {
            return ToolResult(false, "SMS permission is not granted. Ask the user to enable Text messages in Settings -> Permissions.")
        }
        val r = resolve(to)
        if (r is Resolved.Fail) return ToolResult(false, r.message)
        r as Resolved.Ok
        val number = r.number.filter { it.isDigit() || it == '+' }
        val sm = smsManager()
        val parts = sm.divideMessage(message)
        if (parts.size > 1) sm.sendMultipartTextMessage(number, null, parts, null, null)
        else sm.sendTextMessage(number, null, message, null, null)
        return ToolResult(true, "SMS sent to ${r.label} (${r.number}).")
    }

    private suspend fun whatsapp(contact: String, message: String): ToolResult {
        val s = svc() ?: return ToolResult(false, noScreen)
        if (message.isBlank()) return ToolResult(false, "The message is empty.")
        val r = resolve(contact)
        if (r is Resolved.Fail) return ToolResult(false, r.message)
        r as Resolved.Ok
        val tm = app.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val iso = tm?.simCountryIso?.uppercase().takeUnless { it.isNullOrBlank() } ?: Locale.getDefault().country
        val e164 = PhoneNumberUtils.formatNumberToE164(r.number, iso)
            ?: return ToolResult(false, "Could not understand the phone number for ${r.label}. Use the full number with country code.")
        val url = "https://wa.me/${digits(e164)}?text=${enc(message)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp")
        try {
            start(intent)
        } catch (e: ActivityNotFoundException) {
            return ToolResult(false, "WhatsApp is not installed on this phone.")
        }
        delay(4000)
        return if (s.clickWhatsAppSend()) {
            delay(500)
            ToolResult(true, "WhatsApp message sent to ${r.label}.")
        } else {
            ToolResult(false, "Opened the chat with ${r.label} and typed the message, but could not press Send. Use read_screen and tap_text \"Send\".")
        }
    }

    // ------------------------------------------------------------------ apps / links

    private fun openApp(name: String): ToolResult {
        val pm = app.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val apps = pm.queryIntentActivities(main, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
        val q = name.trim().lowercase()
        if (q.isEmpty()) return ToolResult(false, "No app name was given.")
        val match = apps.firstOrNull { it.first.lowercase() == q }
            ?: apps.firstOrNull { it.first.lowercase().startsWith(q) }
            ?: apps.firstOrNull { it.first.lowercase().contains(q) }
            ?: apps.firstOrNull { it.first.length >= 3 && q.contains(it.first.lowercase()) }
            ?: return ToolResult(
                false,
                "No app named \"$name\" found. Installed apps include: " +
                    apps.map { it.first }.distinct().sorted().take(50).joinToString()
            )
        val launch = pm.getLaunchIntentForPackage(match.second)
            ?: return ToolResult(false, "${match.first} cannot be launched.")
        start(launch)
        return ToolResult(true, "Opened ${match.first}.")
    }

    private fun viewUri(uri: String, okMessage: String): ToolResult {
        start(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        return ToolResult(true, okMessage)
    }

    private fun openUrl(raw: String): ToolResult {
        var u = raw.trim()
        if (u.isEmpty()) return ToolResult(false, "No web address was given.")
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        return viewUri(u, "Opened $u.")
    }

    private fun navigate(place: String): ToolResult {
        if (place.isBlank()) return ToolResult(false, "No place was given.")
        return try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${enc(place)}"))
                .setPackage("com.google.android.apps.maps")
            start(i)
            ToolResult(true, "Navigation to $place started in Google Maps.")
        } catch (e: ActivityNotFoundException) {
            viewUri("https://www.google.com/maps/search/?api=1&query=${enc(place)}", "Showing $place on the map.")
        }
    }

    private fun openSettings(section: String): ToolResult {
        val action = when (section.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "nfc" -> Settings.ACTION_NFC_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "language" -> Settings.ACTION_LOCALE_SETTINGS
            "network" -> Settings.ACTION_WIRELESS_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        start(Intent(action))
        return ToolResult(true, "Opened ${section.ifBlank { "main" }} settings.")
    }

    private fun composeEmail(to: String, subject: String, body: String): ToolResult {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        if (to.isNotBlank()) i.putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
        i.putExtra(Intent.EXTRA_SUBJECT, subject)
        i.putExtra(Intent.EXTRA_TEXT, body)
        start(i)
        return ToolResult(true, "Email draft opened. The user must press send.")
    }

    private fun addEvent(title: String, startText: String, description: String): ToolResult {
        val f = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val begin = try {
            f.parse(startText.trim())?.time
        } catch (e: Exception) {
            null
        } ?: return ToolResult(false, "Could not read the start time \"$startText\". Use yyyy-MM-dd HH:mm.")
        val i = Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.Events.DESCRIPTION, description)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 60 * 60 * 1000L)
        start(i)
        return ToolResult(true, "Calendar event opened. The user must tap Save.")
    }

    private fun shareText(text: String): ToolResult {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        start(Intent.createChooser(send, null))
        return ToolResult(true, "Share sheet opened.")
    }

    // ------------------------------------------------------------------ device

    private fun setAlarm(hour: Int, minute: Int, label: String): ToolResult {
        if (hour !in 0..23 || minute !in 0..59) return ToolResult(false, "Invalid time.")
        val i = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        start(i)
        return ToolResult(true, "Alarm set for %02d:%02d.".format(hour, minute))
    }

    private fun setTimer(seconds: Int, label: String): ToolResult {
        if (seconds !in 1..86400) return ToolResult(false, "Timer length must be between 1 second and 24 hours.")
        val i = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        start(i)
        return ToolResult(true, "Timer started for $seconds seconds.")
    }

    private fun flashlight(on: Boolean): ToolResult {
        val cm = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ToolResult(false, "This phone has no flashlight.")
        cm.setTorchMode(id, on)
        return ToolResult(true, if (on) "Flashlight is on." else "Flashlight is off.")
    }

    private fun volume(percent: Int, stream: String): ToolResult {
        if (percent !in 0..100) return ToolResult(false, "Volume must be between 0 and 100.")
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val s = when (stream.lowercase()) {
            "ring" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "call" -> AudioManager.STREAM_VOICE_CALL
            "notification" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        val max = am.getStreamMaxVolume(s)
        val v = (percent * max / 100.0).roundToInt()
        am.setStreamVolume(s, v, AudioManager.FLAG_SHOW_UI)
        return ToolResult(true, "Volume set to $percent%.")
    }

    private fun clipboard(text: String): ToolResult {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Nexa", text))
        return ToolResult(true, "Copied to the clipboard.")
    }
}
