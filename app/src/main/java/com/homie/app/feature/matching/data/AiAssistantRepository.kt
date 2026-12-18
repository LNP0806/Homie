package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AiChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Where an assistant reply came from; only [GEMINI] replies may be labelled as the real model. */
enum class AiReplySource { GEMINI, MOCK }

interface AiAssistantRepository {
    /** True while the repository may answer with canned/offline replies (FAKE mode). */
    val isDemo: Boolean

    /** Source of each assistant message id; empty when the implementation does not track it (cloud mode). */
    val replySources: Flow<Map<String, AiReplySource>> get() = flowOf(emptyMap())

    /** Conversation history, oldest first. */
    fun history(userId: String): Flow<List<AiChatMessage>>

    /** Appends the question, then the assistant reply (after a short delay); returns the reply. */
    suspend fun ask(userId: String, question: String): AppResult<AiChatMessage>

    suspend fun clearHistory(userId: String)
}
