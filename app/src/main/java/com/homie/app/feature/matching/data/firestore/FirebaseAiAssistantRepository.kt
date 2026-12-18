package com.homie.app.feature.matching.data.firestore

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AiChatMessage
import com.homie.app.feature.matching.data.AiAssistantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Assistant answered by [generator] (Gemini through Firebase AI Logic), history in `ai_chats/{uid}/messages`.
 * The question is stored before the model is called and the reply after it; a failed call keeps the question.
 */
class FirebaseAiAssistantRepository(
    private val db: FirebaseFirestore,
    private val generator: AiTextGenerator,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AiAssistantRepository {

    override val isDemo: Boolean = false

    private fun messages(userId: String) =
        db.collection(FirestoreCollections.AI_CHATS).document(userId).collection(FirestoreCollections.MESSAGES)

    override fun history(userId: String): Flow<List<AiChatMessage>> =
        messages(userId).orderBy("createdAt", Query.Direction.ASCENDING).asFlow<AiChatMessage>()

    override suspend fun ask(userId: String, question: String): AppResult<AiChatMessage> = cloudCall {
        val text = question.trim()
        if (text.isEmpty()) fail("Câu hỏi không được để trống")

        // Context is read before the question is written so the question is not sent twice.
        val recent = messages(userId).orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(AI_CONTEXT_MESSAGES.toLong()).get().await()
            .toObjects(AiChatMessage::class.java).reversed()
        save(userId, role = "user", content = text)

        val reply = try {
            generator.generate(buildAiTurns(recent, text))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw MatchingException("Trợ lý chưa trả lời được, vui lòng kiểm tra mạng và thử lại").initCause(e)
        }
        if (reply.isBlank()) fail("Trợ lý chưa có câu trả lời, vui lòng hỏi lại")
        save(userId, role = "assistant", content = reply.trim())
    }

    override suspend fun clearHistory(userId: String) {
        try {
            val documents = messages(userId).get().await().documents
            documents.chunked(DELETE_BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().awaitAck()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The interface cannot report a failure; the history simply stays and can be cleared again.
            Log.w(TAG, "Could not clear assistant history", e)
        }
    }

    private suspend fun save(userId: String, role: String, content: String): AiChatMessage {
        val ref = messages(userId).document()
        val message = AiChatMessage(id = ref.id, sessionId = userId, role = role, content = content, createdAt = clock())
        ref.set(
            mapOf(
                "id" to message.id,
                "sessionId" to userId,
                "role" to role,
                "content" to content,
                "createdAt" to message.createdAt
            )
        ).awaitAck()
        return message
    }

    private companion object {
        const val TAG = "FirebaseAiAssistant"
        const val DELETE_BATCH_SIZE = 400
    }
}
