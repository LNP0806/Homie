package com.homie.app.feature.matching

import androidx.lifecycle.SavedStateHandle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ChatMessage
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.ConversationInfo
import com.homie.app.feature.matching.data.SwipeAction
import com.homie.app.feature.matching.data.conversationIdFor
import com.homie.app.feature.matching.data.fake.FakeChatRepository
import com.homie.app.feature.matching.data.fake.FakeMatchRepository
import com.homie.app.feature.matching.ui.ChatUiState
import com.homie.app.feature.matching.ui.ChatViewModel
import com.homie.app.feature.matching.ui.parseAppointmentTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MatchingFixesAndEdgeCasesTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun parseAppointmentTime_enforcesStrictFormatAndCalendarValidity() {
        assertNotNull(parseAppointmentTime("25/12/2027", "14:30"))
        assertNull(parseAppointmentTime("25/12/2027abc", "14:30"))
        assertNull(parseAppointmentTime("25/12/20271", "14:30"))
        assertNull(parseAppointmentTime("5/12/2027", "14:30"))
        assertNull(parseAppointmentTime("30/02/2027", "14:30"))
        assertNull(parseAppointmentTime("25/12/2027", "25:00"))
        assertNull(parseAppointmentTime("25/12/2027", "14:30xyz"))
    }

    @Test
    fun chatViewModel_unmatchedChatWith_neverSubscribesToMessagesAndExposesGate() = runTest {
        var messagesSubscribed = false
        val spyRepo = object : ChatRepository {
            override fun conversation(conversationId: String, userId: String): Flow<ConversationInfo?> = flowOf(null)
            override fun messages(conversationId: String): Flow<List<ChatMessage>> {
                messagesSubscribed = true
                return flowOf(emptyList())
            }
            override suspend fun getOrCreateConversation(userA: String, userB: String): String =
                conversationIdFor(userA, userB)
            override suspend fun send(conversationId: String, senderId: String, text: String): AppResult<ChatMessage> =
                AppResult.Error("unused")
            override suspend fun recall(conversationId: String, messageId: String, userId: String): AppResult<Unit> =
                AppResult.Error("unused")
        }

        val vm = ChatViewModel(
            savedStateHandle = SavedStateHandle(mapOf("userId" to "unmatched_user")),
            session = DemoSessionRepository(),
            repository = spyRepo
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertFalse(messagesSubscribed)
        assertEquals("unmatched_user", vm.uiState.value.unmatchedUserId)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun chatRecall_blocksCallLogMessagesAndOtherUsersMessages() = runTest {
        val state = ChatUiState(currentUserId = DEMO_USER_ID)
        val textMsg = ChatMessage(id = "m1", senderId = DEMO_USER_ID, type = "text", content = "Hi")
        val callMsg = ChatMessage(id = "c1", senderId = DEMO_USER_ID, type = "call", content = "Cuộc gọi thoại")
        val otherMsg = ChatMessage(id = "m2", senderId = "demo_huy", type = "text", content = "Hello")

        assertTrue(state.canRecall(textMsg))
        assertFalse(state.canRecall(callMsg))
        assertFalse(state.canRecall(otherMsg))
    }

    @Test
    fun matchRepository_swipeDoesNotAutoMatchDeclinedReverseRequest() = runTest {
        val matchRepo = FakeMatchRepository(FakeChatRepository())
        val incoming = matchRepo.receivedRequests(DEMO_USER_ID).first()
        val linhReq = incoming.firstOrNull { it.request.fromUserId == "demo_linh" }
        assertNotNull(linhReq)
        val declined = matchRepo.declineRequest(DEMO_USER_ID, linhReq!!.request.id)
        assertTrue(declined is AppResult.Success)

        // Swiping LIKE on demo_linh must NOT auto-match using her previously declined request
        val swipeRes = matchRepo.swipe(DEMO_USER_ID, "demo_linh", SwipeAction.LIKE)
        assertTrue(swipeRes is AppResult.Success)
        assertFalse((swipeRes as AppResult.Success).data.matchCreated)
    }
}
