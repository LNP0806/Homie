package com.homie.app.feature.matching.ui

import com.homie.app.core.model.ChatMessage

const val RECALLED_MESSAGE_TEXT = "Tin nhắn đã được thu hồi"

data class ChatUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val currentUserId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isSending: Boolean = false,
    /** Non-null when trying to message a user who is not matched yet. */
    val unmatchedUserId: String? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Send is disabled while the input is blank or a send is in flight. */
    val canSend: Boolean get() = input.isNotBlank() && !isSending

    /** Only the current user's own, not yet recalled non-call messages can be recalled. */
    fun canRecall(message: ChatMessage): Boolean =
        message.senderId == currentUserId && !message.isRecalled && message.type != "call"
}
