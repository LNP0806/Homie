package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.matching.data.firestore.GeminiTextGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Autopilot planner over the Gemini Developer API (FAKE mode with `GEMINI_API_KEY`). Function calling per
 * https://ai.google.dev/gemini-api/docs/function-calling: body `tools:[{functionDeclarations:[...]}]`, reply parts
 * `candidates[0].content.parts[*].functionCall{name,args}` or `.text`. One round trip: the calls are the plan.
 * The key travels only in the `x-goog-api-key` header and is never logged or put in an exception message.
 */
class GeminiRestAutopilotPlanner internal constructor(
    private val timeoutMs: Int,
    private val newCall: () -> BlockingCall
) : AutopilotPlanner {

    constructor(
        apiKey: String,
        model: String = GeminiTextGenerator.GEMINI_MODEL,
        timeoutMs: Int = TIMEOUT_MS
    ) : this(timeoutMs, { HttpCall(apiKey, model, timeoutMs) })

    /** One blocking HTTP exchange that another thread can abort. */
    internal interface BlockingCall {
        fun execute(body: String): String

        /** Unblocks [execute] from any thread; it then throws. */
        fun abort()
    }

    /**
     * The 15 s bound holds for blocking I/O: the exchange runs on an IO thread and the caller only awaits it.
     * On timeout or cancellation [BlockingCall.abort] (HttpURLConnection.disconnect) is called from this side,
     * which makes the blocked read throw and frees the thread; `plan` itself returns [PlanResult.Failed] at the bound.
     */
    override suspend fun plan(command: String): PlanResult {
        val call = newCall()
        val work = CoroutineScope(Dispatchers.IO).async { parse(call.execute(requestBody(command))) }
        return try {
            withTimeoutOrNull(timeoutMs.toLong()) { work.await() } ?: PlanResult.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PlanResult.Failed
        } finally {
            call.abort()
            work.cancel()
        }
    }

    private class HttpCall(private val apiKey: String, private val model: String, private val timeoutMs: Int) : BlockingCall {
        @Volatile private var connection: HttpURLConnection? = null

        override fun execute(body: String): String {
            val opened = URL("$ENDPOINT/$model:generateContent").openConnection() as HttpURLConnection
            connection = opened
            opened.requestMethod = "POST"
            opened.connectTimeout = timeoutMs / 2
            opened.readTimeout = timeoutMs / 2
            opened.doOutput = true
            opened.setRequestProperty("Content-Type", "application/json")
            opened.setRequestProperty("x-goog-api-key", apiKey)
            opened.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = opened.responseCode
            if (code !in 200..299) throw IOException("Gemini HTTP $code")
            return opened.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }

        override fun abort() {
            connection?.disconnect()
        }
    }

    companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        const val TIMEOUT_MS = 15_000

        internal fun requestBody(command: String): String {
            val screenSchema = JSONObject()
                .put("type", "STRING")
                .put("description", "Mã màn hình cần mở.")
                .put("enum", JSONArray(AutopilotCatalog.screens.map { it.id }))
            val navigate = JSONObject()
                .put("name", AutopilotCatalog.FUNCTION_NAVIGATE)
                .put("description", AutopilotCatalog.NAVIGATE_DESCRIPTION)
                .put(
                    "parameters",
                    JSONObject().put("type", "OBJECT")
                        .put("properties", JSONObject().put(AutopilotCatalog.ARG_SCREEN, screenSchema))
                        .put("required", JSONArray().put(AutopilotCatalog.ARG_SCREEN))
                )
            val answer = JSONObject()
                .put("name", AutopilotCatalog.FUNCTION_ANSWER)
                .put("description", AutopilotCatalog.ANSWER_DESCRIPTION)
                .put(
                    "parameters",
                    JSONObject().put("type", "OBJECT")
                        .put(
                            "properties",
                            JSONObject().put(
                                AutopilotCatalog.ARG_TEXT,
                                JSONObject().put("type", "STRING").put("description", "Câu trả lời ngắn bằng tiếng Việt.")
                            )
                        )
                        .put("required", JSONArray().put(AutopilotCatalog.ARG_TEXT))
                )
            return JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", AutopilotCatalog.SYSTEM_INSTRUCTION)))
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", command)))
                    )
                )
                .put(
                    "tools",
                    JSONArray().put(JSONObject().put("functionDeclarations", JSONArray().put(navigate).put(answer)))
                )
                .toString()
        }

        /** Never throws: malformed JSON is [PlanResult.Failed]; no candidates or parts is [PlanResult.NotUnderstood]. */
        internal fun parse(json: String): PlanResult = try {
            val parts = JSONObject(json).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
            val calls = mutableListOf<AutopilotCall>()
            val text = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val functionCall = part.optJSONObject("functionCall")
                    if (functionCall != null) {
                        val args = functionCall.optJSONObject("args")
                        val map = args?.keys()?.asSequence()?.associateWith { key ->
                            if (args.isNull(key)) null else args.optString(key)
                        }.orEmpty()
                        calls += AutopilotCall(functionCall.optString("name"), map)
                    } else {
                        text.append(part.optString("text"))
                    }
                }
            }
            AutopilotCallMapper.map(calls, text.toString())
        } catch (e: JSONException) {
            PlanResult.Failed
        }
    }
}
