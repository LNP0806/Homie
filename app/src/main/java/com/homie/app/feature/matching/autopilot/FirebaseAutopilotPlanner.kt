package com.homie.app.feature.matching.autopilot

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * Autopilot planner through Firebase AI Logic (FIREBASE mode). API per
 * https://firebase.google.com/docs/ai-logic/function-calling (checked 2026-12-18 through Context7):
 * `generativeModel(modelName, tools = listOf(Tool.functionDeclarations(...)), systemInstruction)` and
 * `response.functionCalls` with `args: Map<String, JsonElement>`.
 */
class FirebaseAutopilotPlanner(
    private val timeoutMs: Long = TIMEOUT_MS,
    private val retryDelayMs: Long = AUTOPILOT_RETRY_DELAY_MS
) : AutopilotPlanner {

    private val model: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = AUTOPILOT_MODEL,
            tools = listOf(Tool.functionDeclarations(AutopilotTools.all.map(::declaration))),
            systemInstruction = content { text(AutopilotCatalog.systemInstruction()) }
        )
    }

    private fun declaration(tool: ToolSpec) = FunctionDeclaration(
        tool.name,
        tool.description,
        tool.params.associate { param ->
            param.name to when {
                param.integer -> Schema.integer(param.description)
                param.enumValues != null -> Schema.enumeration(values = param.enumValues, description = param.description)
                else -> Schema.string(description = param.description)
            }
        },
        optionalParameters = tool.params.filter { !it.required }.map { it.name }
    )

    /** Quota (429 / RESOURCE_EXHAUSTED) is not retried; a transient overload (503 / UNAVAILABLE) is retried once. */
    override suspend fun plan(command: String): PlanResult = planWithRetry(retryDelayMs) {
        withTimeoutOrNull(timeoutMs) {
            val response = model.generateContent(command)
            val calls = response.functionCalls.map { call ->
                AutopilotCall(call.name, call.args.mapValues { (_, value) -> (value as? JsonPrimitive)?.contentOrNull })
            }
            AutopilotCallMapper.map(calls, response.text)
        } ?: PlanResult.Failed
    }

    companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
