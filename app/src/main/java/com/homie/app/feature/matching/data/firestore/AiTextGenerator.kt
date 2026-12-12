package com.homie.app.feature.matching.data.firestore

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.homie.app.core.model.AiChatMessage

/** One turn sent to the model; [role] is `user` or `model`. */
data class AiTurn(val role: String, val text: String)

/** Produces the assistant reply for a conversation whose last turn is the user's question. */
fun interface AiTextGenerator {
    suspend fun generate(turns: List<AiTurn>): String
}

/** How many of the most recent stored messages are sent to the model as context. */
const val AI_CONTEXT_MESSAGES = 20

/**
 * Turns the stored history (oldest first) plus the new [question] into the turns sent to the model:
 * the last [AI_CONTEXT_MESSAGES] messages, `assistant` mapped to `model`, no leading model turn and no two
 * consecutive turns of the same role (an unanswered earlier question is merged with the new one).
 */
fun buildAiTurns(history: List<AiChatMessage>, question: String): List<AiTurn> {
    val turns = history.takeLast(AI_CONTEXT_MESSAGES)
        .map { AiTurn(if (it.role == "assistant") "model" else "user", it.content) }
        .dropWhile { it.role == "model" } + AiTurn("user", question)
    return turns.fold(emptyList()) { merged, turn ->
        val last = merged.lastOrNull()
        if (last != null && last.role == turn.role) {
            merged.dropLast(1) + AiTurn(turn.role, last.text + "\n" + turn.text)
        } else {
            merged + turn
        }
    }
}

/** Gemini through Firebase AI Logic (Gemini Developer API backend). */
class GeminiTextGenerator : AiTextGenerator {

    private val model: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = GEMINI_MODEL,
            systemInstruction = content { text(SYSTEM_INSTRUCTION) }
        )
    }

    override suspend fun generate(turns: List<AiTurn>): String {
        val contents = turns.map { turn -> content(role = turn.role) { text(turn.text) } }
        return model.generateContent(contents).text.orEmpty()
    }

    companion object {
        /**
         * Stable general-use model of the Gemini Developer API without a billing requirement, per
         * https://firebase.google.com/docs/ai-logic/models (checked 2026-12-12); `gemini-2.5-flash` is rerouted
         * from 2026-12-01 and `gemini-2.0-*` is shut down.
         */
        const val GEMINI_MODEL = "gemini-3.8-flash"

        const val SYSTEM_INSTRUCTION =
            "Bạn là trợ lý của ứng dụng Homie, giúp sinh viên và người đi làm tìm bạn ở ghép và phòng trọ. " +
                "Luôn trả lời bằng tiếng Việt, ngắn gọn, thân thiện. Chỉ tư vấn về tìm bạn ở ghép, khu vực, " +
                "giá phòng, an toàn khi thuê trọ và cách làm quen; từ chối lịch sự các chủ đề khác."
    }
}
