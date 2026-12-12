package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.conversationIdFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeChatRepositoryTest {

    private val repo = FakeChatRepository()
    private val me = DEMO_USER_ID
    private val huyChat = conversationIdFor(me, "demo_huy")

    @Test
    fun seededConversation_hasMessagesOldestFirst() = runBlocking {
        val messages = repo.messages(huyChat).first()

        assertTrue(messages.size >= 2)
        assertEquals(messages.sortedBy { it.createdAt }, messages)
        assertEquals("demo_huy", repo.conversation(huyChat, me).first()?.otherUser?.uid)
    }

    @Test
    fun unknownConversation_emitsNull() = runBlocking {
        assertNull(repo.conversation("nope", me).first())
        assertNull(repo.conversation(huyChat, "demo_minh").first())
    }

    @Test
    fun send_appendsAtEnd_andUpdatesLastMessage() = runBlocking {
        val result = repo.send(huyChat, me, "  Hẹn 9h nhé  ")

        assertTrue(result is AppResult.Success)
        assertEquals("Hẹn 9h nhé", repo.messages(huyChat).first().last().content)
        assertEquals("Hẹn 9h nhé", repo.conversation(huyChat, me).first()?.conversation?.lastMessage)
    }

    @Test
    fun send_blankIsRejected() = runBlocking {
        val before = repo.messages(huyChat).first().size

        assertTrue(repo.send(huyChat, me, "   ") is AppResult.Error)
        assertEquals(before, repo.messages(huyChat).first().size)
    }

    @Test
    fun send_unknownConversationOrNonParticipantIsRejected() = runBlocking {
        assertTrue(repo.send("nope", me, "hi") is AppResult.Error)
        assertTrue(repo.send(huyChat, "demo_minh", "hi") is AppResult.Error)
    }

    @Test
    fun recall_ownMessage_isMarkedRecalled() = runBlocking {
        val mine = repo.messages(huyChat).first().first { it.senderId == me }

        assertTrue(repo.recall(huyChat, mine.id, me) is AppResult.Success)

        val after = repo.messages(huyChat).first().first { it.id == mine.id }
        assertTrue(after.isRecalled)
        assertEquals("", after.content)
    }

    @Test
    fun recall_othersMessage_isRejected() = runBlocking {
        val theirs = repo.messages(huyChat).first().first { it.senderId == "demo_huy" }

        assertTrue(repo.recall(huyChat, theirs.id, me) is AppResult.Error)
        assertEquals(false, repo.messages(huyChat).first().first { it.id == theirs.id }.isRecalled)
    }

    @Test
    fun getOrCreateConversation_isIdempotentAndOrderIndependent() = runBlocking {
        val a = repo.getOrCreateConversation(me, "demo_minh")
        val b = repo.getOrCreateConversation("demo_minh", me)

        assertEquals(a, b)
        assertTrue(repo.conversation(a, me).first() != null)
        assertTrue(repo.messages(a).first().isEmpty())
    }
}
