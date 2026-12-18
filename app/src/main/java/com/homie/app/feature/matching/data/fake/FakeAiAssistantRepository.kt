package com.homie.app.feature.matching.data.fake

import com.homie.app.BuildConfig
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.AiChatMessage
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.matching.data.AiAssistantRepository
import com.homie.app.feature.matching.data.AiReplySource
import com.homie.app.feature.matching.data.firestore.AiTextGenerator
import com.homie.app.feature.matching.data.firestore.GeminiRestTextGenerator
import com.homie.app.feature.matching.data.firestore.buildAiTurns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory assistant for FAKE-data mode. Each question goes to [generator] (real Gemini) when one is
 * configured; when it is absent or fails (offline, timeout, non-2xx, empty text) that single question is
 * answered by the offline [engine] instead, with no error. Every reply records its [AiReplySource] so the UI
 * never presents a mock reply as Gemini. History is kept per user id, in memory only.
 */
@Singleton
class FakeAiAssistantRepository internal constructor(
    private val generator: AiTextGenerator?,
    private val engine: AiMockEngine,
    private val mockDelayMs: (replyLength: Int) -> Long,
    private val clock: () -> Long
) : AiAssistantRepository {

    @Inject
    constructor(listings: ListingRepository) : this(
        generator = BuildConfig.GEMINI_API_KEY.takeIf { it.isNotBlank() }?.let { GeminiRestTextGenerator(it) },
        engine = AiMockEngine({ listings.observeActiveListings().first() }),
        mockDelayMs = { length -> (600L + length * 3L).coerceAtMost(1_200L) },
        clock = { System.currentTimeMillis() }
    )

    override val isDemo: Boolean = true

    private val histories = MutableStateFlow<Map<String, List<AiChatMessage>>>(emptyMap())
    private val sources = MutableStateFlow<Map<String, AiReplySource>>(emptyMap())

    override val replySources: Flow<Map<String, AiReplySource>> = sources

    override fun history(userId: String): Flow<List<AiChatMessage>> =
        histories.map { it[userId].orEmpty() }

    override suspend fun ask(userId: String, question: String): AppResult<AiChatMessage> {
        val text = question.trim()
        if (text.isEmpty()) return AppResult.Error("Câu hỏi không được để trống")
        val before = histories.value[userId].orEmpty()
        append(userId, role = "user", content = text)

        var reply: String? = null
        var source = AiReplySource.MOCK
        if (generator != null) {
            try {
                reply = generator.generate(buildAiTurns(before, text)).trim().ifEmpty { null }
                if (reply != null) {
                    source = AiReplySource.GEMINI
                    engine.observe(userId, text)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reply = null // falls back to the offline engine for this question only
            }
        }
        if (reply == null) {
            reply = engine.reply(userId, text)
            delay(mockDelayMs(reply.length))
        }
        return AppResult.Success(append(userId, role = "assistant", content = reply, source = source))
    }

    override suspend fun clearHistory(userId: String) {
        val ids = histories.value[userId].orEmpty().map { it.id }.toSet()
        histories.update { it - userId }
        sources.update { it - ids }
        engine.reset(userId)
    }

    private fun append(userId: String, role: String, content: String, source: AiReplySource? = null): AiChatMessage {
        val message = AiChatMessage(
            id = UUID.randomUUID().toString(),
            sessionId = userId,
            role = role,
            content = content,
            createdAt = clock()
        )
        // Source first, so the UI never shows an assistant message before its label is known.
        if (source != null) sources.update { it + (message.id to source) }
        histories.update { it + (userId to it[userId].orEmpty() + message) }
        return message
    }
}
