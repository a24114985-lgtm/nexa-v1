package com.nexa.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class RateLimitedException(message: String) : Exception(message)
class InvalidKeyException(message: String) : Exception(message)
class GeminiException(message: String) : Exception(message)

data class FunctionCall(val name: String, val args: JSONObject)

/**
 * [content] is the model's reply exactly as Gemini sent it (including any hidden "thought signatures"),
 * so it can be sent back untouched during multi-step tool use.
 */
data class RawResult(
    val content: JSONObject,
    val text: String,
    val calls: List<FunctionCall>,
    val totalTokens: Int
)

/** Talks to the Google AI Studio (Gemini) REST API directly - no extra libraries needed. */
class GeminiClient {

    companion object {
        fun textContent(role: String, text: String): JSONObject =
            JSONObject()
                .put("role", role)
                .put("parts", JSONArray().put(JSONObject().put("text", text)))
    }

    suspend fun generate(
        apiKey: String,
        model: String,
        systemPrompt: String,
        contents: JSONArray,
        tools: JSONArray?
    ): RawResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put("contents", contents)
        if (tools != null && tools.length() > 0) body.put("tools", tools)

        val modelId = URLEncoder.encode(model.trim().removePrefix("models/"), "UTF-8")
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 120_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("x-goog-api-key", apiKey)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code in 200..299) parse(text) else throw mapError(code, text)
        } catch (e: IOException) {
            throw GeminiException("No internet or the server could not be reached. Please check your connection.")
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(text: String): RawResult {
        val root = JSONObject(text)
        val total = root.optJSONObject("usageMetadata")?.optInt("totalTokenCount", 0) ?: 0
        val candidates = root.optJSONArray("candidates")
        val content = if (candidates != null && candidates.length() > 0) {
            candidates.getJSONObject(0).optJSONObject("content")
        } else null

        val sb = StringBuilder()
        val calls = mutableListOf<FunctionCall>()
        val parts = content?.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                val fc = p.optJSONObject("functionCall")
                if (fc != null) {
                    calls.add(FunctionCall(fc.optString("name"), fc.optJSONObject("args") ?: JSONObject()))
                } else if (!p.optBoolean("thought", false)) {
                    sb.append(p.optString("text", ""))
                }
            }
        }
        if (content == null || (sb.isBlank() && calls.isEmpty())) {
            val reason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            throw GeminiException(
                if (reason.isNotBlank()) "The request was blocked ($reason)." else "The model returned an empty reply."
            )
        }
        content.put("role", "model")
        return RawResult(content, sb.toString().trim(), calls, total)
    }

    private fun mapError(code: Int, text: String): Exception {
        val msg = try {
            JSONObject(text).optJSONObject("error")?.optString("message").orEmpty()
        } catch (e: Exception) {
            ""
        }
        return when {
            code == 429 -> RateLimitedException(msg.ifBlank { "Rate limit reached." })
            code == 401 || code == 403 -> InvalidKeyException(msg.ifBlank { "The API key was rejected." })
            code == 400 && msg.contains("API key", ignoreCase = true) -> InvalidKeyException(msg)
            code == 404 -> GeminiException("Model not found. Pick another model in Settings. ($msg)")
            else -> GeminiException("Error $code: ${msg.ifBlank { "Something went wrong." }}")
        }
    }
}
