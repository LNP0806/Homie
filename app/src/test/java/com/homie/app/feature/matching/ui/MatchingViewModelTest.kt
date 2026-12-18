package com.homie.app.feature.matching.ui

import androidx.lifecycle.SavedStateHandle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.feature.matching.data.conversationIdFor
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.matching.data.fake.AiMockEngine
import com.homie.app.feature.matching.data.fake.FakeAiAssistantRepository
import com.homie.app.feature.matching.data.fake.FakeChatRepository
import com.homie.app.feature.matching.data.fake.FakeMatchRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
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
class MatchingViewModelTest {

    private val session = DemoSessionRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun explorer_mutualLikeShowsMatchWithConversation() = runTest {
        val vm = MatchExplorerViewModel(session, FakeMatchRepository(FakeChatRepository()))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        // best candidate for demo_me is first; demo_linh liked me already, make her the current card
        repeat(10) { if (vm.uiState.value.current?.user?.uid != "demo_linh") vm.pass() }

        vm.like()

        val found = vm.uiState.value.matchFound
        assertNotNull(found)
        assertEquals(conversationIdFor(DEMO_USER_ID, "demo_linh"), found!!.conversationId)
        assertFalse(vm.uiState.value.canUndo)
        vm.dismissMatch()
        assertNull(vm.uiState.value.matchFound)
    }

    @Test
    fun explorer_undoShowsPassedCandidateAgain() = runTest {
        val vm = MatchExplorerViewModel(session, FakeMatchRepository(FakeChatRepository()))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val first = vm.uiState.value.current!!.user.uid

        vm.pass()
        assertTrue(vm.uiState.value.canUndo)
        vm.undo()

        assertEquals(first, vm.uiState.value.current!!.user.uid)
        assertFalse(vm.uiState.value.canUndo)
    }

    @Test
    fun chat_unknownConversationShowsErrorState() = runTest {
        val vm = ChatViewModel(SavedStateHandle(mapOf("conversationId" to "nope")), session, FakeChatRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertNotNull(vm.uiState.value.errorMessage)
        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test
    fun chat_sendClearsInputAndAppendsMessage() = runTest {
        val id = conversationIdFor(DEMO_USER_ID, "demo_huy")
        val vm = ChatViewModel(SavedStateHandle(mapOf("conversationId" to id)), session, FakeChatRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val before = vm.uiState.value.messages.size

        vm.onInputChange("Hẹn 9h nhé")
        vm.send()

        assertEquals("Gia Huy", vm.uiState.value.title)
        assertEquals("", vm.uiState.value.input)
        assertEquals(before + 1, vm.uiState.value.messages.size)
        assertEquals("Hẹn 9h nhé", vm.uiState.value.messages.last().content)
    }

    @Test
    fun chatWith_createsConversationOnceAndReusesIt() = runTest {
        val repo = FakeChatRepository()
        val id = conversationIdFor(DEMO_USER_ID, "demo_linh")

        val first = ChatViewModel(SavedStateHandle(mapOf("userId" to "demo_linh")), session, repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { first.uiState.collect {} }
        assertNull(first.uiState.value.errorMessage)
        first.onInputChange("Chào Linh")
        first.send()
        assertEquals(1, first.uiState.value.messages.size)

        val second = ChatViewModel(SavedStateHandle(mapOf("userId" to "demo_linh")), session, repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { second.uiState.collect {} }
        assertEquals(1, second.uiState.value.messages.size)
        assertEquals(id, repo.getOrCreateConversation(DEMO_USER_ID, "demo_linh"))
    }

    @Test
    fun chatWith_seededUserOpensExistingMessages() = runTest {
        val vm = ChatViewModel(SavedStateHandle(mapOf("userId" to "demo_huy")), session, FakeChatRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals("Gia Huy", vm.uiState.value.title)
        assertEquals(4, vm.uiState.value.messages.size)
    }

    @Test
    fun chatWith_repositoryThrows_showsErrorAndSendDoesNotCrash() = runTest {
        val failing = object : com.homie.app.feature.matching.data.ChatRepository by FakeChatRepository() {
            override suspend fun getOrCreateConversation(userA: String, userB: String): String =
                throw IllegalStateException("transaction failed")
        }
        val vm = ChatViewModel(SavedStateHandle(mapOf("userId" to "demo_linh")), session, failing)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals("transaction failed", vm.uiState.value.errorMessage)
        vm.onInputChange("Chào")
        vm.send()
        vm.recall("m1")
    }

    @Test
    fun chatWith_ownUserId_isRefused() = runTest {
        val vm = ChatViewModel(SavedStateHandle(mapOf("userId" to DEMO_USER_ID)), session, FakeChatRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals("Không thể nhắn tin cho chính mình", vm.uiState.value.errorMessage)
    }

    @Test
    fun ai_sendAddsQuestionAndDemoReply_thenClear() = runTest {
        val vm = AiAssistantViewModel(session, FakeAiAssistantRepository(null, AiMockEngine({ FakeListingRepository().observeActiveListings().first() }), { 0L }) { 1L }, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.onInputChange("Quận 7 giá phòng bao nhiêu?")
        vm.send()

        val state = vm.uiState.value
        assertTrue(state.isDemo)
        assertFalse(state.isTyping)
        assertEquals(listOf("user", "assistant"), state.messages.map { it.role })

        vm.clearHistory()
        assertTrue(vm.uiState.value.messages.isEmpty())
    }
}
