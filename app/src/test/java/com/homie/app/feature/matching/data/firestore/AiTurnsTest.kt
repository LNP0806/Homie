package com.homie.app.feature.matching.data.firestore

import com.homie.app.core.model.AiChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class AiTurnsTest {

    private fun msg(role: String, text: String) = AiChatMessage(role = role, content = text)

    @Test
    fun emptyHistory_sendsOnlyTheQuestion() {
        assertEquals(listOf(AiTurn("user", "Q7?")), buildAiTurns(emptyList(), "Q7?"))
    }

    @Test
    fun history_mapsAssistantToModelAndEndsWithTheQuestion() {
        val turns = buildAiTurns(
            listOf(msg("user", "Quận 7 giá?"), msg("assistant", "2,5 - 4 triệu")),
            "Còn Quận 1?"
        )

        assertEquals(
            listOf(AiTurn("user", "Quận 7 giá?"), AiTurn("model", "2,5 - 4 triệu"), AiTurn("user", "Còn Quận 1?")),
            turns
        )
    }

    @Test
    fun history_isCutToTheLast20MessagesAndDropsALeadingModelTurn() {
        val history = (1..30).map { msg(if (it % 2 == 1) "user" else "assistant", "m$it") }

        val turns = buildAiTurns(history, "q")

        // last 20 are m11..m30; m11 is a user turn, so nothing is dropped: 20 stored + the question
        assertEquals(21, turns.size)
        assertEquals("m11", turns.first().text)
        val odd = buildAiTurns(history.drop(1), "q") // starts with an assistant message m2
        assertEquals("user", odd.first().role)
    }

    @Test
    fun unansweredQuestion_isMergedWithTheNewOne() {
        val turns = buildAiTurns(listOf(msg("user", "Xin chào")), "Quận 7 giá?")

        assertEquals(listOf(AiTurn("user", "Xin chào\nQuận 7 giá?")), turns)
    }
}
