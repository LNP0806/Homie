package com.homie.app.feature.matching.data.firestore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gemini Developer API called directly over HTTPS with an API key (no Firebase project needed), used by the
 * FAKE-data assistant. Request/response format and model id follow
 * https://ai.google.dev/gemini-api/docs/generate-content/text-generation (checked 2026-12-18 through Context7):
 * `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`, header
 * `x-goog-api-key`, body `{systemInstruction:{parts:[{text}]}, contents:[{role:user|model, parts:[{text}]}]}`,
 * reply text at `candidates[0].content.parts[*].text`. Model id is [GeminiTextGenerator.GEMINI_MODEL]
 * (`gemini-3.8-flash`, the id used in those docs' examples).
 *
 * The key travels only in the header and is never logged or put in an exception message.
 */
class GeminiRestTextGenerator(
    private val apiKey: String,
    private val model: String = GeminiTextGenerator.GEMINI_MODEL,
    private val timeoutMs: Int = TIMEOUT_MS
) : AiTextGenerator {

    /**
     * Total wait is bounded by [timeoutMs]: connect and read timeouts are each half of it, and the coroutine
     * deadline is a second guard. Cancellation interrupts the blocking call (runInterruptible) and the
     * connection is disconnected in `finally`.
     */
    override suspend fun generate(turns: List<AiTurn>): String =
        withTimeoutOrNull(timeoutMs.toLong()) {
            runInterruptible(Dispatchers.IO) { call(requestBody(turns)) }
        } ?: throw IOException("Gemini request timed out")

    private fun call(body: String): String {
        val url = URL("$ENDPOINT/$model:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = timeoutMs / 2
            connection.readTimeout = timeoutMs / 2
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Gemini HTTP $code")
            val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseReplyText(json)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        const val TIMEOUT_MS = 15_000

        internal fun requestBody(turns: List<AiTurn>): String {
            val contents = JSONArray()
            turns.forEach { turn ->
                contents.put(
                    JSONObject()
                        .put("role", turn.role)
                        .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                )
            }
            return JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", GeminiTextGenerator.SYSTEM_INSTRUCTION)))
                )
                .put("contents", contents)
                .toString()
        }

        /** Concatenated text parts of the first candidate; empty when the model returned none. */
        internal fun parseReplyText(json: String): String {
            val parts = JSONObject(json).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
            return buildString { for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty()) }
        }
    }
}
