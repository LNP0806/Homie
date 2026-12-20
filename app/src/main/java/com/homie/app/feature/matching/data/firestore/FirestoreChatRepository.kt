package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ChatMessage
import com.homie.app.core.model.Conversation
import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.ConversationInfo
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Cloud Firestore chat: `conversations/{id}` with a realtime `messages` subcollection. */
class FirestoreChatRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ChatRepository {

    private fun conversations() = db.collection(FirestoreCollections.CONVERSATIONS)

    private fun messagesOf(conversationId: String) =
        conversations().document(conversationId).collection(FirestoreCollections.MESSAGES)

    override fun conversation(conversationId: String, userId: String): Flow<ConversationInfo?> = flow {
        val cache = UserCache(db)
        emitAll(
            conversations().document(conversationId).asSnapshotFlow().map { it.toConversation() }.map { conversation ->
                if (conversation == null || userId !in conversation.participantIds) {
                    null
                } else {
                    val otherId = conversation.participantIds.firstOrNull { it != userId }
                    val other: User? = otherId?.let { cache.resolve(listOf(it))[it] }
                    ConversationInfo(conversation, other)
                }
            }
        )
    }

    override fun messages(conversationId: String): Flow<List<ChatMessage>> =
        messagesOf(conversationId).orderBy("createdAt", Query.Direction.ASCENDING).asSnapshotFlow()
            .map { docs -> docs.mapNotNull { it.toChatMessage() } }

    override suspend fun send(conversationId: String, senderId: String, text: String): AppResult<ChatMessage> =
        cloudCall {
            val content = text.trim()
            if (content.isEmpty()) fail("Tin nhắn không được để trống")
            val conversationRef = conversations().document(conversationId)
            val conversation = conversationRef.get().await().toConversation()
            if (conversation == null || senderId !in conversation.participantIds) fail("Không tìm thấy cuộc trò chuyện")

            val messageRef = messagesOf(conversationId).document()
            val now = clock()
            val message = ChatMessage(
                id = messageRef.id,
                conversationId = conversationId,
                senderId = senderId,
                content = content,
                seenBy = listOf(senderId),
                createdAt = now
            )
            val batch = db.batch()
            batch.set(
                messageRef,
                mapOf(
                    "id" to message.id,
                    "conversationId" to conversationId,
                    "senderId" to senderId,
                    "type" to message.type,
                    "content" to content,
                    "mediaUrl" to null,
                    "sharedListingId" to null,
                    "isRecalled" to false,
                    "seenBy" to message.seenBy,
                    "createdAt" to now
                )
            )
            batch.update(conversationRef, mapOf("lastMessage" to content, "lastMessageTimestamp" to now))
            batch.commit().awaitAck()
            message
        }

    override suspend fun recall(conversationId: String, messageId: String, userId: String): AppResult<Unit> =
        cloudCall {
            val ref = messagesOf(conversationId).document(messageId)
            val message = ref.get().await().toChatMessage() ?: fail("Không tìm thấy tin nhắn")
            if (message.type == "call") fail("Không thể thu hồi nhật ký cuộc gọi")
            if (message.senderId != userId) fail("Chỉ thu hồi được tin nhắn của bạn")
            ref.update(mapOf("isRecalled" to true, "content" to "")).awaitAck()
        }

    /**
     * Returns the id of the 1-1 conversation. The conversation is created together with the match, so when it is
     * missing it is created only if the match exists (the rules reject a conversation without one).
     */
    override suspend fun getOrCreateConversation(userA: String, userB: String): String {
        val id = conversationIdFor(userA, userB)
        val ref = conversations().document(id)
        val matchRef = db.collection(FirestoreCollections.MATCHES).document(matchIdFor(userA, userB))
        db.runTransaction { tx ->
            if (!tx.get(ref).exists() && tx.get(matchRef).exists()) {
                tx.set(ref, conversationMap(userA, userB, clock()))
            }
        }.await()
        return id
    }
}
