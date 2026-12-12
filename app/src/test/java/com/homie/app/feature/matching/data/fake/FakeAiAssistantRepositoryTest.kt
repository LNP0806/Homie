package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAiAssistantRepositoryTest {

    private val repo = FakeAiAssistantRepository(replyDelayMs = 0L) { 1L }
    private val me = DEMO_USER_ID

    @Test
    fun replies_areFlaggedAsDemo() {
        assertTrue(repo.isDemo)
    }

    @Test
    fun ask_appendsQuestionThenAssistantReply() = runBlocking {
        val result = repo.ask(me, "Quận 7 giá phòng bao nhiêu?")

        val history = repo.history(me).first()
        assertEquals(listOf("user", "assistant"), history.map { it.role })
        assertEquals("Quận 7 giá phòng bao nhiêu?", history[0].content)
        assertEquals((result as AppResult.Success).data, history[1])
        assertTrue(history[1].content.contains("Quận 7"))
    }

    @Test
    fun ask_blankIsRejected() = runBlocking {
        assertTrue(repo.ask(me, "  ") is AppResult.Error)
        assertTrue(repo.history(me).first().isEmpty())
    }

    @Test
    fun history_isPerUser() = runBlocking {
        repo.ask(me, "Xin chào")

        assertTrue(repo.history("demo_linh").first().isEmpty())
    }

    @Test
    fun clearHistory_emptiesConversation() = runBlocking {
        repo.ask(me, "Xin chào")

        repo.clearHistory(me)

        assertTrue(repo.history(me).first().isEmpty())
    }
}
