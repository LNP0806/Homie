package com.homie.app.feature.matching.ui

import com.homie.app.core.model.ChatMessage

const val RECALLED_MESSAGE_TEXT = "Tin nhắn đã được thu hồi"

data class ChatUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val currentUserId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Send is disabled while the input is blank. */
    val canSend: Boolean get() = input.isNotBlank()

    /** Only the current user's own, not yet recalled messages can be recalled. */
    fun canRecall(message: ChatMessage): Boolean =
        message.senderId == currentUserId && !message.isRecalled
}
