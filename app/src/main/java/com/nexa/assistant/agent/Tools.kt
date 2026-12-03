package com.nexa.assistant.agent

import org.json.JSONArray
import org.json.JSONObject

/** One switch in Settings -> Permissions. A tool is only offered to the AI if its capability is ON. */
enum class Capability(val key: String, val title: String, val description: String) {
    CALLS("calls", "Phone calls", "Call a number or a contact."),
    CONTACTS("contacts", "Contacts", "Look up people in your contacts."),
    SMS("sms", "Text messages (SMS)", "Send SMS messages."),
    APPS("apps", "Apps, links & settings", "Open apps, websites, maps, YouTube, camera, email, calendar and phone settings."),
    DEVICE("device", "Device controls", "Flashlight, volume, alarms, timers and clipboard."),
    SCREEN("screen", "Screen control", "Read the screen, tap, type, scroll and press Back/Home. Also used to send WhatsApp messages. Needs Accessibility."),
    NOTIFICATIONS("notifications", "Read notifications", "Read your recent notifications. Needs Notification access.")
}

data class Param(
    val name: String,
    val type: String,
    val description: String,
    val required: Boolean = true,
    val choices: List<String>? = null
)

data class ToolDef(
    val name: String,
    val description: String,
    val cap: Capability?,
    val params: List<Param> = emptyList(),
    val needsConfirm: Boolean = true
)

object Tools {
    private fun s(name: String, d: String, required: Boolean = true, choices: List<String>? = null) =
        Param(name, "STRING", d, required, choices)

    private fun i(name: String, d: String, required: Boolean = true) = Param(name, "INTEGER", d, required)
    private fun b(name: String, d: String, required: Boolean = true) = Param(name, "BOOLEAN", d, required)

    val all: List<ToolDef> = listOf(
        // ---- always available (harmless) ----
        ToolDef("get_datetime", "Get the current date, time and time zone of the phone.", null, needsConfirm = false),
        ToolDef("get_battery", "Get the battery percentage and whether the phone is charging.", null, needsConfirm = false),
        ToolDef(
            "wait_seconds", "Wait a few seconds so an app can finish loading (max 8).", null,
            listOf(i("seconds", "Seconds to wait, 1-8")), needsConfirm = false
        ),

        // ---- contacts & calls & sms ----
        ToolDef(
            "find_contact", "Search the user's contacts by name and return matching names and phone numbers.",
            Capability.CONTACTS, listOf(s("name", "Name or part of a name")), needsConfirm = false
        ),
        ToolDef(
            "make_call", "Call a phone number or a contact name.", Capability.CALLS,
            listOf(s("target", "A phone number or a contact name"))
        ),
        ToolDef(
            "send_sms", "Send an SMS text message to a phone number or contact name.", Capability.SMS,
            listOf(s("to", "A phone number or a contact name"), s("message", "The text to send"))
        ),

        // ---- apps, links, settings ----
        ToolDef(
            "open_app", "Open an installed app by its name (for example WhatsApp, Camera, Settings, YouTube).",
            Capability.APPS, listOf(s("app_name", "The app's name"))
        ),
        ToolDef(
            "open_url", "Open a web address in the browser.", Capability.APPS,
            listOf(s("url", "The web address"))
        ),
        ToolDef(
            "search_web", "Search Google for something and show the results.", Capability.APPS,
            listOf(s("query", "What to search for"))
        ),
        ToolDef(
            "youtube_search", "Search YouTube for videos.", Capability.APPS,
            listOf(s("query", "What to search for"))
        ),
        ToolDef(
            "navigate_to", "Start navigation or show a place in Google Maps.", Capability.APPS,
            listOf(s("place", "Address or place name"))
        ),
        ToolDef(
            "open_settings",
            "Open a page of the phone's Settings. Note: apps cannot flip Wi-Fi/Bluetooth switches directly; " +
                "to toggle them use press_key quick_settings then tap_text, if screen control is available.",
            Capability.APPS,
            listOf(
                s(
                    "section", "Which settings page",
                    choices = listOf(
                        "main", "wifi", "bluetooth", "display", "sound", "battery", "location", "apps",
                        "airplane", "nfc", "storage", "accessibility", "date", "language", "network"
                    )
                )
            )
        ),
        ToolDef("open_camera", "Open the camera app.", Capability.APPS),
        ToolDef(
            "compose_email", "Open the email app with a drafted message (the user presses send).", Capability.APPS,
            listOf(
                s("to", "Recipient email address", required = false),
                s("subject", "Subject line", required = false),
                s("body", "Message text", required = false)
            )
        ),
        ToolDef(
            "add_calendar_event", "Open the calendar with a new event filled in (the user taps Save).", Capability.APPS,
            listOf(
                s("title", "Event title"),
                s("start", "Start time as yyyy-MM-dd HH:mm (24 hour, phone's time zone)"),
                s("description", "Notes", required = false)
            )
        ),
        ToolDef(
            "share_text", "Open the share sheet to send some text through any app.", Capability.APPS,
            listOf(s("text", "Text to share"))
        ),

        // ---- device ----
        ToolDef(
            "set_alarm", "Set an alarm clock.", Capability.DEVICE,
            listOf(i("hour", "Hour 0-23"), i("minute", "Minute 0-59"), s("label", "Alarm name", required = false))
        ),
        ToolDef(
            "set_timer", "Start a countdown timer.", Capability.DEVICE,
            listOf(i("seconds", "Length in seconds"), s("label", "Timer name", required = false))
        ),
        ToolDef(
            "set_flashlight", "Turn the flashlight on or off.", Capability.DEVICE,
            listOf(b("on", "true to turn on, false to turn off"))
        ),
        ToolDef(
            "set_volume", "Set a volume level as a percentage.", Capability.DEVICE,
            listOf(
                i("percent", "0-100"),
                s("stream", "Which volume", required = false, choices = listOf("media", "ring", "alarm", "call", "notification"))
            )
        ),
        ToolDef(
            "copy_to_clipboard", "Copy text to the clipboard.", Capability.DEVICE,
            listOf(s("text", "Text to copy"))
        ),

        // ---- screen control ----
        ToolDef(
            "read_screen",
            "Read what is currently on the phone screen: visible texts, buttons and input fields with their positions. " +
                "Use it to see where you are and to check that an action worked.",
            Capability.SCREEN, needsConfirm = false
        ),
        ToolDef(
            "tap_text", "Tap the button or item on screen that has this text or label.", Capability.SCREEN,
            listOf(s("text", "Visible text or content description of the item"))
        ),
        ToolDef(
            "tap_xy", "Tap a point on the screen using pixel coordinates (from read_screen).", Capability.SCREEN,
            listOf(i("x", "X pixel"), i("y", "Y pixel"))
        ),
        ToolDef(
            "type_text", "Type text into the focused (or first) input field on screen.", Capability.SCREEN,
            listOf(s("text", "Text to type"), b("append", "true to add to existing text", required = false))
        ),
        ToolDef(
            "scroll", "Scroll the current screen.", Capability.SCREEN,
            listOf(s("direction", "down shows content further down; up goes back up", choices = listOf("down", "up")))
        ),
        ToolDef(
            "swipe", "Swipe a finger across the screen (for example to change pages).", Capability.SCREEN,
            listOf(s("direction", "Direction the finger moves", choices = listOf("left", "right", "up", "down")))
        ),
        ToolDef(
            "press_key", "Press a system button or open a system panel.", Capability.SCREEN,
            listOf(
                s(
                    "action", "What to press",
                    choices = listOf("back", "home", "recents", "notifications", "quick_settings", "lock_screen", "screenshot")
                )
            )
        ),
        ToolDef(
            "send_whatsapp_message",
            "Send a WhatsApp message to a contact or phone number. Opens the chat and presses Send.",
            Capability.SCREEN,
            listOf(s("contact", "Contact name or phone number"), s("message", "The message text"))
        ),

        // ---- notifications ----
        ToolDef(
            "read_notifications", "Read the most recent notifications on the phone.", Capability.NOTIFICATIONS,
            listOf(i("limit", "How many to return, default 10", required = false)), needsConfirm = false
        )
    )

    val byName: Map<String, ToolDef> = all.associateBy { it.name }

    /** The tool list that is sent to Gemini: only tools whose capability the user switched ON. */
    fun declarations(enabled: Set<String>): JSONArray {
        val arr = JSONArray()
        for (t in all) {
            val cap = t.cap
            if (cap != null && cap.key !in enabled) continue
            val o = JSONObject().put("name", t.name).put("description", t.description)
            if (t.params.isNotEmpty()) {
                val props = JSONObject()
                val req = JSONArray()
                for (p in t.params) {
                    val po = JSONObject().put("type", p.type).put("description", p.description)
                    val ch = p.choices
                    if (ch != null) po.put("enum", JSONArray(ch))
                    props.put(p.name, po)
                    if (p.required) req.put(p.name)
                }
                val schema = JSONObject().put("type", "OBJECT").put("properties", props)
                if (req.length() > 0) schema.put("required", req)
                o.put("parameters", schema)
            }
            arr.put(o)
        }
        return arr
    }

    /** Short human sentence for the confirmation dialog, the chat card and the activity log. */
    fun describe(name: String, a: JSONObject): String = when (name) {
        "make_call" -> "Call ${a.optString("target")}"
        "send_sms" -> "Send SMS to ${a.optString("to")}: \"${a.optString("message").take(80)}\""
        "find_contact" -> "Look up contact \"${a.optString("name")}\""
        "open_app" -> "Open ${a.optString("app_name")}"
        "open_url" -> "Open ${a.optString("url")}"
        "search_web" -> "Search the web for \"${a.optString("query")}\""
        "youtube_search" -> "Search YouTube for \"${a.optString("query")}\""
        "navigate_to" -> "Navigate to ${a.optString("place")}"
        "open_settings" -> "Open ${a.optString("section")} settings"
        "open_camera" -> "Open the camera"
        "compose_email" -> "Draft an email to ${a.optString("to").ifBlank { "(nobody yet)" }}"
        "add_calendar_event" -> "Add calendar event \"${a.optString("title")}\" at ${a.optString("start")}"
        "share_text" -> "Share text"
        "set_alarm" -> "Set alarm for %02d:%02d".format(a.optInt("hour"), a.optInt("minute"))
        "set_timer" -> "Start a ${a.optInt("seconds")}-second timer"
        "set_flashlight" -> if (a.optBoolean("on")) "Turn the flashlight on" else "Turn the flashlight off"
        "set_volume" -> "Set ${a.optString("stream").ifBlank { "media" }} volume to ${a.optInt("percent")}%"
        "copy_to_clipboard" -> "Copy text to the clipboard"
        "read_screen" -> "Read the screen"
        "tap_text" -> "Tap \"${a.optString("text")}\""
        "tap_xy" -> "Tap at (${a.optInt("x")}, ${a.optInt("y")})"
        "type_text" -> "Type \"${a.optString("text").take(60)}\""
        "scroll" -> "Scroll ${a.optString("direction")}"
        "swipe" -> "Swipe ${a.optString("direction")}"
        "press_key" -> "Press ${a.optString("action")}"
        "send_whatsapp_message" -> "WhatsApp ${a.optString("contact")}: \"${a.optString("message").take(80)}\""
        "read_notifications" -> "Read notifications"
        "get_battery" -> "Check the battery"
        "get_datetime" -> "Check date and time"
        "wait_seconds" -> "Wait ${a.optInt("seconds")}s"
        else -> name
    }
}
