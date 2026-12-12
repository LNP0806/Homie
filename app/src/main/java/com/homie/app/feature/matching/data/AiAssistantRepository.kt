package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AiChatMessage
import kotlinx.coroutines.flow.Flow

interface AiAssistantRepository {
    /** True while replies are canned, so the UI labels them "Demo". */
    val isDemo: Boolean

    /** Conversation history, oldest first. */
    fun history(userId: String): Flow<List<AiChatMessage>>

    /** Appends the question, then the assistant reply (after a short delay); returns the reply. */
    suspend fun ask(userId: String, question: String): AppResult<AiChatMessage>

    suspend fun clearHistory(userId: String)
}
