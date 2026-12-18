package com.homie.app.feature.matching.autopilot

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.homie.app.feature.matching.data.firestore.GeminiTextGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * Autopilot planner through Firebase AI Logic (FIREBASE mode). API per
 * https://firebase.google.com/docs/ai-logic/function-calling (checked 2026-12-18 through Context7):
 * `generativeModel(modelName, tools = listOf(Tool.functionDeclarations(...)), systemInstruction)` and
 * `response.functionCalls` with `args: Map<String, JsonElement>`.
 */
class FirebaseAutopilotPlanner(private val timeoutMs: Long = TIMEOUT_MS) : AutopilotPlanner {

    private val model: GenerativeModel by lazy {
        val navigate = FunctionDeclaration(
            AutopilotCatalog.FUNCTION_NAVIGATE,
            AutopilotCatalog.NAVIGATE_DESCRIPTION,
            mapOf(
                AutopilotCatalog.ARG_SCREEN to Schema.enumeration(
                    values = AutopilotCatalog.screens.map { it.id },
                    description = "Mã màn hình cần mở."
                )
            )
        )
        val answer = FunctionDeclaration(
            AutopilotCatalog.FUNCTION_ANSWER,
            AutopilotCatalog.ANSWER_DESCRIPTION,
            mapOf(AutopilotCatalog.ARG_TEXT to Schema.string(description = "Câu trả lời ngắn bằng tiếng Việt."))
        )
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = GeminiTextGenerator.GEMINI_MODEL,
            tools = listOf(Tool.functionDeclarations(listOf(navigate, answer))),
            systemInstruction = content { text(AutopilotCatalog.SYSTEM_INSTRUCTION) }
        )
    }

    override suspend fun plan(command: String): PlanResult = try {
        withTimeoutOrNull(timeoutMs) {
            val response = model.generateContent(command)
            val calls = response.functionCalls.map { call -> AutopilotCall(call.name, call.args.mapValues { (_, value) -> (value as? JsonPrimitive)?.contentOrNull }) }
            AutopilotCallMapper.map(calls, response.text)
        } ?: PlanResult.Failed
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlanResult.Failed
    }

    companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
