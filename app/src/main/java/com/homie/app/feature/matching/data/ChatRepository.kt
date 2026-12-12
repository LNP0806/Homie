package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ChatMessage
import com.homie.app.core.model.Conversation
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

/** A conversation plus the other participant, resolved for the viewer. */
data class ConversationInfo(val conversation: Conversation, val otherUser: User?)

/** Id of the 1-1 conversation between two users, the same whichever order they are given. */
fun conversationIdFor(userA: String, userB: String): String =
    "conv_" + listOf(userA, userB).sorted().joinToString("_")

interface ChatRepository {
    /** Emits null when the conversation does not exist or [userId] is not a participant. */
    fun conversation(conversationId: String, userId: String): Flow<ConversationInfo?>

    /** Messages oldest first; recalled messages stay in the list with `isRecalled = true`. */
    fun messages(conversationId: String): Flow<List<ChatMessage>>

    suspend fun send(conversationId: String, senderId: String, text: String): AppResult<ChatMessage>

    /** Only the sender can recall a message. */
    suspend fun recall(conversationId: String, messageId: String, userId: String): AppResult<Unit>

    /** Returns the id of the 1-1 conversation of the two users, creating it if needed. */
    suspend fun getOrCreateConversation(userA: String, userB: String): String
}
