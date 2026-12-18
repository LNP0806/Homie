package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.feature.matching.data.Candidate
import com.homie.app.feature.matching.ui.MatchExplorerUiState
import com.homie.app.feature.matching.ui.MatchFound
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorerCommandHandlerTest {

    private fun candidate(index: Int, percent: Int) =
        Candidate(FakeDataset.users[index], percent, emptyList())

    private class Screen(var state: MatchExplorerUiState) {
        val calls = mutableListOf<String>()
        var opened: String? = null
        var onSwipe: (Screen) -> Unit = { it.state = it.state.copy(candidates = it.state.candidates.drop(1), canUndo = true) }
        fun stateWithoutTop(extra: MatchExplorerUiState.() -> MatchExplorerUiState = { this }) {
            state = state.copy(candidates = state.candidates.drop(1)).extra()
        }
        fun handler() = ExplorerCommandHandler(
            state = { state },
            like = { calls += "like"; onSwipe(this) },
            pass = { calls += "pass"; onSwipe(this) },
            superLike = { calls += "super"; onSwipe(this) },
            undo = { calls += "undo"; state = state.copy(canUndo = false) },
            openProfile = { opened = it }
        )
    }

    @Test
    fun likeReportsNameAndPercentOfTheShownCard() = runTest {
        val a = candidate(0, 96)
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(a, candidate(1, 80))))
        val outcome = screen.handler().handle(ExplorerKind.LIKE)
        assertEquals(ExplorerOutcome.Done(a.user.displayName, 96, false), outcome)
        assertEquals(listOf("like"), screen.calls)
    }

    @Test
    fun noCardsAndNotReady() = runTest {
        val empty = Screen(MatchExplorerUiState(isLoading = false))
        assertEquals(ExplorerOutcome.NoCards, empty.handler().handle(ExplorerKind.PASS))
        assertTrue(empty.calls.isEmpty())
        assertFalse(Screen(MatchExplorerUiState(isLoading = true)).handler().isReady())
        assertFalse(Screen(MatchExplorerUiState(isLoading = false, errorMessage = "x")).handler().isReady())
    }

    @Test
    fun matchIsDetectedWithinTheWait() = runTest {
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(candidate(0, 90))))
        screen.onSwipe = { it.stateWithoutTop { copy(matchFound = MatchFound("x", "c1"), canUndo = false) } }
        val outcome = screen.handler().handle(ExplorerKind.SUPER_LIKE) as ExplorerOutcome.Done
        assertTrue(outcome.matched)
    }

    @Test
    fun swipeErrorIsFailed() = runTest {
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(candidate(0, 90))))
        screen.onSwipe = { it.state = it.state.copy(userMessage = "Lỗi mạng") }
        assertEquals(ExplorerOutcome.Failed("Lỗi mạng"), screen.handler().handle(ExplorerKind.LIKE))
    }

    @Test
    fun undoNeedsSomethingToUndoAndOpenProfileUsesTheCardUid() = runTest {
        val a = candidate(0, 90)
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(a)))
        assertEquals(
            ExplorerOutcome.Failed(ExplorerCommandHandler.NOTHING_TO_UNDO),
            screen.handler().handle(ExplorerKind.UNDO)
        )
        screen.handler().handle(ExplorerKind.OPEN_PROFILE)
        assertEquals(a.user.uid, screen.opened)
        screen.state = screen.state.copy(canUndo = true)
        assertTrue(screen.handler().handle(ExplorerKind.UNDO) is ExplorerOutcome.Done)
        assertEquals(listOf("undo"), screen.calls)
    }

    @Test
    fun staleMatchDialogIsNotAMatchForTheNextCommand() = runTest {
        val a = candidate(0, 96)
        val b = candidate(1, 80)
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(a, b, candidate(2, 70))))
        val handler = screen.handler()
        screen.onSwipe = { it.stateWithoutTop { copy(matchFound = MatchFound("A", "c1"), canUndo = false) } }
        assertTrue((handler.handle(ExplorerKind.LIKE) as ExplorerOutcome.Done).matched)
        // the dialog is still open; the second like produces no new match
        screen.onSwipe = { it.stateWithoutTop { copy(canUndo = true) } }
        val second = handler.handle(ExplorerKind.LIKE) as ExplorerOutcome.Done
        assertFalse(second.matched)
        assertEquals(b.user.displayName, second.name)
        assertEquals(2, screen.calls.size)
    }

    @Test
    fun matchThatLandsAfterTheCardLeftIsStillDetected() = runTest {
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(candidate(0, 96), candidate(1, 80))))
        screen.onSwipe = {
            it.stateWithoutTop()
            this@runTest.launch {
                delay(400)
                it.state = it.state.copy(matchFound = MatchFound("A", "c1"))
            }
        }
        assertTrue((screen.handler().handle(ExplorerKind.SUPER_LIKE) as ExplorerOutcome.Done).matched)
    }

    @Test
    fun swipeThatNeverLeavesTheListFailsInsteadOfReportingDone() = runTest {
        val screen = Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(candidate(0, 96))))
        screen.onSwipe = { }
        assertEquals(ExplorerOutcome.Failed(ExplorerCommandHandler.SWIPE_TIMEOUT), screen.handler().handle(ExplorerKind.LIKE))
    }

    @Test
    fun topCardIdFollowsTheShownCard() {
        val a = candidate(0, 96)
        assertEquals(a.user.uid, Screen(MatchExplorerUiState(isLoading = false, candidates = listOf(a))).handler().topCardId())
    }
}
