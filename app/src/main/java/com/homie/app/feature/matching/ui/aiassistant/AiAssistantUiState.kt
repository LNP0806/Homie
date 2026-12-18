package com.homie.app.feature.matching.ui

import com.homie.app.core.model.AiChatMessage
import com.homie.app.feature.matching.data.AiReplySource

data class AiAssistantUiState(
    val isLoading: Boolean = true,
    val messages: List<AiChatMessage> = emptyList(),
    val input: String = "",
    /** True while the assistant reply is pending. */
    val isTyping: Boolean = false,
    /** True when replies may be offline samples (FAKE mode). */
    val isDemo: Boolean = true,
    /** Source (Gemini or offline mock) per assistant message id; a missing id gets no label. */
    val replySources: Map<String, AiReplySource> = emptyMap(),
    /** Id of the newest assistant reply that is still being revealed word by word. */
    val revealingId: String? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Send is disabled while the input is blank while a reply is pending (the reveal is purely visual). */
    val canSend: Boolean get() = input.isNotBlank() && !isTyping
}
