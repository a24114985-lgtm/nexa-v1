package com.nexa.assistant.data

const val DEFAULT_MODEL = "gemini-3.8-flash"

data class ModelOption(val id: String, val title: String, val note: String)

val MODELS = listOf(
    ModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", "Smartest free Flash model (recommended)"),
    ModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Lighter and faster"),
    ModelOption("gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite", "Lightest, good for quick replies"),
    ModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Newest generation, free tier")
)

data class Language(val tag: String, val label: String)

val LANGUAGES = listOf(
    Language("en-US", "English"),
    Language("ur-PK", "Urdu (اردو)"),
    Language("hi-IN", "Hindi (हिन्दी)"),
    Language("ar-SA", "Arabic (العربية)"),
    Language("es-ES", "Spanish (Español)"),
    Language("fr-FR", "French (Français)")
)

data class ApiKey(val id: String, val label: String, val value: String) {
    val masked: String
        get() = if (value.length <= 8) "••••" else value.take(4) + "••••••••" + value.takeLast(4)
}

data class DayUsage(
    val requests: Int = 0,
    val tokens: Long = 0L,
    val errors: Int = 0,
    val limited: Boolean = false
)

data class Settings(
    val assistantName: String = "Nexa",
    val userName: String = "",
    val model: String = DEFAULT_MODEL,
    val askConfirm: Boolean = false,
    val autoRotate: Boolean = true,
    val theme: String = "system",
    val dailyLimit: Int = 250,
    val voiceLang: String = "en-US",
    val speakReplies: Boolean = true,
    val caps: Set<String> = emptySet(),
    val keys: List<ApiKey> = emptyList(),
    val activeKeyId: String? = null,
    val usageToday: Map<String, DayUsage> = emptyMap()
)

data class ChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val time: Long,
    val isError: Boolean = false,
    val kind: String = "text",
    val ok: Boolean = true
) {
    val isUser: Boolean get() = role == "user"
    val isAction: Boolean get() = kind == "action"
}

data class ActivityEntry(
    val id: String,
    val time: Long,
    val title: String,
    val detail: String,
    val ok: Boolean
)

data class ConfirmRequest(val title: String, val detail: String)
