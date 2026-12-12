package com.homie.app.feature.matching.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AiChatMessage
import com.homie.app.feature.matching.data.AiAssistantRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** In-memory assistant with canned replies chosen by keyword; history is kept per user id. */
@Singleton
class FakeAiAssistantRepository internal constructor(
    private val replyDelayMs: Long,
    private val clock: () -> Long
) : AiAssistantRepository {

    @Inject
    constructor() : this(replyDelayMs = 900L, clock = { System.currentTimeMillis() })

    override val isDemo: Boolean = true

    private val histories = MutableStateFlow<Map<String, List<AiChatMessage>>>(emptyMap())

    override fun history(userId: String): Flow<List<AiChatMessage>> =
        histories.map { it[userId].orEmpty() }

    override suspend fun ask(userId: String, question: String): AppResult<AiChatMessage> {
        val text = question.trim()
        if (text.isEmpty()) return AppResult.Error("Câu hỏi không được để trống")
        append(userId, role = "user", content = text)
        delay(replyDelayMs)
        return AppResult.Success(append(userId, role = "assistant", content = cannedReply(text)))
    }

    override suspend fun clearHistory(userId: String) {
        histories.update { it - userId }
    }

    private fun append(userId: String, role: String, content: String): AiChatMessage {
        val message = AiChatMessage(
            id = UUID.randomUUID().toString(),
            sessionId = userId,
            role = role,
            content = content,
            createdAt = clock()
        )
        histories.update { it + (userId to it[userId].orEmpty() + message) }
        return message
    }

    private fun cannedReply(question: String): String {
        val q = question.lowercase()
        return when {
            "quận 7" in q || "q7" in q ->
                "Phòng ghép ở Quận 7 thường khoảng 2,5 - 4 triệu/người/tháng, gần Phú Mỹ Hưng giá nhỉnh hơn."
            "giá" in q ->
                "Giá phòng phụ thuộc khu vực và diện tích. Bạn cho mình biết quận và ngân sách để gợi ý chi tiết nhé."
            "lừa đảo" in q || "cọc" in q ->
                "Hãy xem phòng trực tiếp, không chuyển cọc khi chưa có hợp đồng và chủ nhà chưa xác minh danh tính."
            "làm quen" in q || "tin nhắn" in q ->
                "Gợi ý mở đầu: \"Chào bạn, mình thấy mình có lịch sinh hoạt khá giống nhau, bạn đang tìm phòng ở khu nào?\""
            else ->
                "Mình có thể tư vấn khu vực, giá phòng, dấu hiệu lừa đảo hoặc soạn tin nhắn làm quen. Bạn muốn hỏi gì?"
        }
    }
}
