package com.homie.app.feature.matching.ui

import com.homie.app.core.model.AiChatMessage

data class AiAssistantUiState(
    val isLoading: Boolean = true,
    val messages: List<AiChatMessage> = emptyList(),
    val input: String = "",
    /** True while the assistant reply is pending. */
    val isTyping: Boolean = false,
    /** Replies are canned, so the UI labels them "Demo". */
    val isDemo: Boolean = true,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Send is disabled while the input is blank or a reply is still pending. */
    val canSend: Boolean get() = input.isNotBlank() && !isTyping
}
