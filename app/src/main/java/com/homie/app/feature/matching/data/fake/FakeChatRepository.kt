package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ChatMessage
import com.homie.app.core.model.Conversation
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.ConversationInfo
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** In-memory chat, seeded with a conversation with `demo_huy` and one with `demo_trang`. */
@Singleton
class FakeChatRepository internal constructor(private val clock: () -> Long) : ChatRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private data class State(
        val conversations: Map<String, Conversation>,
        val messages: Map<String, List<ChatMessage>>
    )

    private val state = MutableStateFlow(seed())

    override fun conversation(conversationId: String, userId: String): Flow<ConversationInfo?> =
        state.map { s ->
            val conversation = s.conversations[conversationId]
            if (conversation == null || userId !in conversation.participantIds) {
                null
            } else {
                val otherId = conversation.participantIds.firstOrNull { it != userId }
                ConversationInfo(conversation, otherId?.let(FakeDataset::userById))
            }
        }

    override fun messages(conversationId: String): Flow<List<ChatMessage>> =
        state.map { it.messages[conversationId].orEmpty() }

    override suspend fun send(conversationId: String, senderId: String, text: String): AppResult<ChatMessage> {
        val content = text.trim()
        if (content.isEmpty()) return AppResult.Error("Tin nhắn không được để trống")
        val conversation = state.value.conversations[conversationId]
        if (conversation == null || senderId !in conversation.participantIds) {
            return AppResult.Error("Không tìm thấy cuộc trò chuyện")
        }
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            senderId = senderId,
            content = content,
            seenBy = listOf(senderId),
            createdAt = clock()
        )
        state.update { s ->
            s.copy(
                conversations = s.conversations + (conversationId to conversation.copy(
                    lastMessage = content,
                    lastMessageTimestamp = message.createdAt
                )),
                messages = s.messages + (conversationId to s.messages[conversationId].orEmpty() + message)
            )
        }
        return AppResult.Success(message)
    }

    override suspend fun recall(conversationId: String, messageId: String, userId: String): AppResult<Unit> {
        val message = state.value.messages[conversationId]?.firstOrNull { it.id == messageId }
            ?: return AppResult.Error("Không tìm thấy tin nhắn")
        if (message.type == "call") return AppResult.Error("Không thể thu hồi nhật ký cuộc gọi")
        if (message.senderId != userId) return AppResult.Error("Chỉ thu hồi được tin nhắn của bạn")
        state.update { s ->
            val updated = s.messages[conversationId].orEmpty().map {
                if (it.id == messageId) it.copy(content = "", isRecalled = true) else it
            }
            s.copy(messages = s.messages + (conversationId to updated))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun getOrCreateConversation(userA: String, userB: String): String {
        val id = conversationIdFor(userA, userB)
        state.update { s ->
            if (id in s.conversations) {
                s
            } else {
                s.copy(
                    conversations = s.conversations + (id to Conversation(
                        id = id,
                        participantIds = listOf(userA, userB).sorted(),
                        lastMessageTimestamp = clock()
                    )),
                    messages = s.messages + (id to emptyList())
                )
            }
        }
        return id
    }

    private fun seed(): State {
        val now = clock()
        val minute = 60_000L
        val huyId = conversationIdFor(DEMO_USER_ID, "demo_huy")
        val trangId = conversationIdFor(DEMO_USER_ID, "demo_trang")
        fun msg(conv: String, from: String, text: String, ago: Long) = ChatMessage(
            id = "seed_${conv}_$ago",
            conversationId = conv,
            senderId = from,
            content = text,
            seenBy = listOf(from),
            createdAt = now - ago * minute
        )
        val huyMessages = listOf(
            msg(huyId, "demo_huy", "Chào bạn, mình thấy mình hợp nhau đó!", 120),
            msg(huyId, DEMO_USER_ID, "Chào Huy! Bạn đang tìm phòng ở khu nào?", 110),
            msg(huyId, "demo_huy", "Mình ưu tiên Quận 1 hoặc Thủ Đức, ngân sách khoảng 3 triệu.", 100),
            msg(huyId, DEMO_USER_ID, "Trùng luôn, cuối tuần mình đi xem phòng chung nhé?", 90)
        )
        val trangMessages = listOf(
            msg(trangId, "demo_trang", "Hi, bạn có nuôi thú cưng không?", 300),
            msg(trangId, DEMO_USER_ID, "Chưa nhưng mình thích mèo.", 290)
        )
        fun conv(id: String, other: String, last: ChatMessage) = Conversation(
            id = id,
            participantIds = listOf(DEMO_USER_ID, other).sorted(),
            lastMessage = last.content,
            lastMessageTimestamp = last.createdAt
        )
        return State(
            conversations = mapOf(
                huyId to conv(huyId, "demo_huy", huyMessages.last()),
                trangId to conv(trangId, "demo_trang", trangMessages.last())
            ),
            messages = mapOf(huyId to huyMessages, trangId to trangMessages)
        )
    }
}
