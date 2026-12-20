package com.homie.app.feature.matching.autopilot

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
    private val retryDelayMs: Long = AUTOPILOT_RETRY_DELAY_MS,
    private val newCall: () -> BlockingCall
) : AutopilotPlanner {

    constructor(
        apiKey: String,
        model: String = AUTOPILOT_MODEL,
        timeoutMs: Int = TIMEOUT_MS
    ) : this(timeoutMs, AUTOPILOT_RETRY_DELAY_MS, { HttpCall(apiKey, model, timeoutMs) })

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
    override suspend fun plan(command: String): PlanResult = planWithRetry(retryDelayMs) { attempt(command) }

    /** One request; throws on an HTTP or I/O failure so [planWithRetry] can classify it. */
    private suspend fun attempt(command: String): PlanResult {
        val call = newCall()
        val work = CoroutineScope(Dispatchers.IO).async { parse(call.execute(requestBody(command))) }
        return try {
            withTimeoutOrNull(timeoutMs.toLong()) { work.await() } ?: PlanResult.Failed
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
            if (code !in 200..299) throw IOException("Gemini HTTP $code")  // classified by planWithRetry from the code in the message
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
            val declarations = JSONArray()
            AutopilotTools.all.forEach { declarations.put(declaration(it)) }
            return JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", AutopilotCatalog.systemInstruction())))
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", command)))
                    )
                )
                .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
                .toString()
        }

        private fun declaration(tool: ToolSpec): JSONObject {
            val json = JSONObject().put("name", tool.name).put("description", tool.description)
            if (tool.params.isNotEmpty()) {
                val properties = JSONObject()
                tool.params.forEach { param ->
                    val schema = JSONObject()
                        .put("type", if (param.integer) "INTEGER" else "STRING")
                        .put("description", param.description)
                    param.enumValues?.let { schema.put("enum", JSONArray(it)) }
                    properties.put(param.name, schema)
                }
                json.put(
                    "parameters",
                    JSONObject().put("type", "OBJECT").put("properties", properties)
                        .put("required", JSONArray(tool.params.filter { it.required }.map { it.name }))
                )
            }
            return json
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
