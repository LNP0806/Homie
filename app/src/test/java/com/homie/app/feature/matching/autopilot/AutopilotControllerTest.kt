package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AutopilotControllerTest {

    private class FakePlanner(var result: PlanResult) : AutopilotPlanner {
        var calls = 0
        override suspend fun plan(command: String): PlanResult {
            calls++
            return result
        }
    }

    private class FakeHost : AutopilotHost {
        val visited = mutableListOf<String>()
        var route: String? = HomieRoutes.HOME_FEED
        var canGoBack = true
        var scrolls = mutableListOf<ScrollDirection>()
        var injectedDownTime = 777L
        var restoredRoute: String? = null
        val popped = mutableListOf<String>()
        override fun navigate(route: String) {
            visited += route
            this.route = restoredRoute?.takeIf { route == HomieRoutes.MATCH_EXPLORER } ?: route
        }
        override fun popTo(route: String): Boolean {
            popped += route
            this.route = route
            return true
        }
        override fun currentRoute() = route
        override fun back() = canGoBack
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit): Boolean {
            onGesture(injectedDownTime)
            scrolls += direction
            return true
        }
    }

    /** A Ghép đôi screen with [cards] left; every like/pass removes one. */
    private class FakeScreen(var cards: MutableList<Pair<String, Int>>, var matchOn: String? = null) : ExplorerHandler {
        var ready = true
        val actions = mutableListOf<ExplorerKind>()
        var handleDelayMs = 0L
        var top: String? = null
        override fun isReady() = ready
        override fun topCardId() = top
        override suspend fun handle(kind: ExplorerKind): ExplorerOutcome {
            actions += kind
            if (handleDelayMs > 0) delay(handleDelayMs)
            if (kind == ExplorerKind.UNDO) return ExplorerOutcome.Done("", 0, false)
            val (name, percent) = cards.firstOrNull() ?: return ExplorerOutcome.NoCards
            cards.removeAt(0)
            return ExplorerOutcome.Done(name, percent, matched = name == matchOn)
        }
    }

    private class Env(
        val c: AutopilotController,
        val host: FakeHost,
        val screen: FakeScreen,
        val bus: AutopilotCommandBus,
        val planner: FakePlanner
    ) {
        val texts get() = c.entries.value.map { entryText(it) }
        fun entryText(e: ChatEntry) = when (e) {
            is ChatEntry.User -> e.text
            is ChatEntry.Assistant -> e.text
            is ChatEntry.Step -> e.text
            is ChatEntry.Status -> e.text
            is ChatEntry.Confirm -> e.title
        }
    }

    private fun TestScope.env(
        result: PlanResult,
        cards: List<Pair<String, Int>> = listOf("Thu Hà" to 96, "Quốc Bảo" to 88, "Minh Anh" to 80),
        matchOn: String? = null
    ): Env {
        val planner = FakePlanner(result)
        val host = FakeHost()
        val bus = AutopilotCommandBus()
        val screen = FakeScreen(cards.toMutableList(), matchOn)
        bus.register(Any(), screen)
        return Env(AutopilotController(planner, this, host, bus), host, screen, bus, planner)
    }

    private val ALL_SCREENS = "lịch hẹn, bản đồ, việc nhà, hồ sơ"

    private fun nav(id: String) = AutopilotCatalog.find(id)!!.let { AutopilotAction.Navigate(it.id, it.route, it.label) }
    private fun act(kind: ExplorerKind) = AutopilotAction.ExplorerAct(kind)

    @Test
    fun sendPlansThenRunsStepsAtOnceAndEndsIdle() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("match_explorer"), act(ExplorerKind.LIKE))))
        e.c.send("mở ghép đôi rồi thích người đầu tiên")
        assertEquals(AutopilotRun.Planning("mở ghép đôi rồi thích người đầu tiên"), e.c.run.value)
        runCurrent()
        assertEquals(AutopilotRun.Running(0, 2), e.c.run.value)
        assertEquals(listOf(HomieRoutes.MATCH_EXPLORER), e.host.visited)
        advanceTimeBy(AutopilotController.STEP_GAP_MS)
        runCurrent()
        assertEquals(
            listOf("mở ghép đôi rồi thích người đầu tiên", "✓ Mở Ghép đôi", "✓ Đã thích Thu Hà · 96% hợp"),
            e.texts
        )
        assertEquals(AutopilotRun.Idle, e.c.run.value)
        assertTrue((e.c.entries.value.last() as ChatEntry.Step).undoable)
    }

    @Test
    fun stopDuringFirstStepNeverRunsSecond() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("appointments"), nav("map"), nav("chores"))))
        e.c.send(ALL_SCREENS)
        runCurrent()
        e.c.stop()
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), e.host.visited)
        assertEquals("Đã dừng ở bước 1/3", e.texts.last())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun touchPausesBeforeSecondStepAndResumeContinues() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("appointments"), nav("map"), nav("chores"))))
        e.c.send(ALL_SCREENS)
        runCurrent()
        e.c.onUserTouch()
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), e.host.visited)
        assertEquals(AutopilotRun.Paused(1, 3), e.c.run.value)
        e.c.resume()
        advanceUntilIdle()
        assertEquals(listOf("appointments", "map", "chores").map { AutopilotCatalog.find(it)!!.route }, e.host.visited)
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun stopFromPausedReportsStepsDone() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("appointments"), nav("map"), nav("chores"))))
        e.c.send(ALL_SCREENS)
        runCurrent()
        e.c.onUserTouch()
        advanceUntilIdle()
        e.c.stop()
        runCurrent()
        assertEquals("Đã dừng ở bước 1/3", e.texts.last())
        assertEquals(1, e.host.visited.size)
    }

    @Test
    fun touchWhileNotRunningDoesNotPauseLaterMessage() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("appointments"), nav("map"))))
        e.c.onUserTouch()
        e.c.send(ALL_SCREENS)
        advanceUntilIdle()
        assertEquals(AutopilotRun.Idle, e.c.run.value)
        assertEquals(2, e.host.visited.size)
    }

    @Test
    fun assistantScrollDoesNotPause() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Scroll(ScrollDirection.DOWN), nav("my_profile"))))
        e.c.send(ALL_SCREENS)
        runCurrent()
        // the injected gesture reaches the touch observer while the scroll step is running
        e.c.onUserTouch(e.host.injectedDownTime)
        advanceUntilIdle()
        assertEquals(listOf(ScrollDirection.DOWN), e.host.scrolls)
        assertEquals(listOf(HomieRoutes.MY_PROFILE), e.host.visited)
        assertEquals(AutopilotRun.Idle, e.c.run.value)
        assertTrue("✓ Cuộn xuống" in e.texts)
    }

    @Test
    fun rejectedStepStopsTheRest() = runTest {
        val steps = listOf(nav("appointments"), AutopilotAction.Rejected("admin_dashboard", AutopilotCatalog.REJECTED_REASON), nav("map"))
        val e = env(PlanResult.Planned(steps))
        e.c.send(ALL_SCREENS)
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), e.host.visited)
        assertEquals(
            listOf(ALL_SCREENS, "✓ Mở Lịch hẹn", "Bước không hợp lệ", "Đã dừng ở bước 2/3: Mình chưa thể mở màn này."),
            e.texts
        )
    }

    @Test
    fun likeOnAnotherTabOpensGhepDoiFirst() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.host.route = HomieRoutes.MY_PROFILE
        e.c.send("thích người này")
        advanceUntilIdle()
        assertEquals(listOf(HomieRoutes.MATCH_EXPLORER), e.host.visited)
        assertEquals("✓ Đã thích Thu Hà · 96% hợp", e.texts.last())
    }

    @Test
    fun swipeTwoAddsTwoLinesWithNames() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.PASS), act(ExplorerKind.PASS))))
        e.c.send("lướt 2 người")
        runCurrent()
        advanceTimeBy(AutopilotController.STEP_GAP_MS)
        runCurrent()
        assertEquals(listOf("lướt 2 người", "✓ Bỏ qua Thu Hà · 96% hợp", "✓ Bỏ qua Quốc Bảo · 88% hợp"), e.texts)
        val steps = e.c.entries.value.filterIsInstance<ChatEntry.Step>()
        assertFalse(steps[0].undoable)
        assertTrue(steps[1].undoable)
    }

    @Test
    fun countThreeWithOneCardStopsAtStepTwo() = runTest {
        val e = env(PlanResult.Planned(List(3) { act(ExplorerKind.PASS) }), cards = listOf("Thu Hà" to 96))
        e.c.send("lướt 3 người")
        advanceUntilIdle()
        assertEquals("Đã dừng ở bước 2/3: Hết người để lướt", e.texts.last())
        assertEquals(1, e.texts.count { it.startsWith("✓ Bỏ qua") })
    }

    @Test
    fun screenNotReadyFailsAfterThreeSeconds() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.screen.ready = false
        e.c.send("thích")
        advanceUntilIdle()
        assertEquals("Đã dừng ở bước 1/1: Màn Ghép đôi chưa sẵn sàng", e.texts.last())
        assertTrue(e.screen.actions.isEmpty())
    }

    @Test
    fun matchLineAndNoUndoOnMatchedLike() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.SUPER_LIKE))), matchOn = "Thu Hà")
        e.c.send("siêu thích")
        advanceUntilIdle()
        assertEquals(listOf("siêu thích", "✓ Siêu thích Thu Hà · 96% hợp", "🎉 Ghép đôi với Thu Hà!"), e.texts)
        assertTrue(e.c.entries.value.filterIsInstance<ChatEntry.Step>().none { it.undoable })
    }

    @Test
    fun undoWithinWindowRestoresLineAndExpiresAfterFiveSeconds() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.c.send("thích")
        advanceUntilIdle()
        // advanceUntilIdle ran the 5 s timer to its end: the offer expired
        assertFalse((e.c.entries.value.last() as ChatEntry.Step).undoable)

        val e2 = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e2.c.send("thích")
        advanceTimeBy(2_000)
        runCurrent()
        val line = e2.c.entries.value.last() as ChatEntry.Step
        assertTrue(line.undoable)
        e2.c.undo(line.id)
        runCurrent()
        assertEquals("↶ Đã hoàn tác: Thu Hà", e2.texts.last())
        assertFalse((e2.c.entries.value.last() as ChatEntry.Step).undoable)
        assertEquals(listOf(ExplorerKind.LIKE, ExplorerKind.UNDO), e2.screen.actions)
    }

    @Test
    fun undoOfferEndsAtFiveSecondsExactly() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.c.send("thích")
        runCurrent()
        advanceTimeBy(AutopilotController.UNDO_WINDOW_MS - 1)
        assertTrue((e.c.entries.value.last() as ChatEntry.Step).undoable)
        advanceTimeBy(1)
        runCurrent()
        assertFalse((e.c.entries.value.last() as ChatEntry.Step).undoable)
    }

    @Test
    fun newerCardActionClearsOlderUndo() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE), act(ExplorerKind.PASS))))
        e.c.send("x")
        runCurrent()
        val first = e.c.entries.value.last() as ChatEntry.Step
        assertTrue(first.undoable)
        advanceTimeBy(AutopilotController.STEP_GAP_MS)
        runCurrent()
        val steps = e.c.entries.value.filterIsInstance<ChatEntry.Step>()
        assertFalse(steps[0].undoable)
        assertTrue(steps[1].undoable)
        e.c.undo(first.id)
        runCurrent()
        assertEquals(listOf(ExplorerKind.LIKE, ExplorerKind.PASS), e.screen.actions)
    }

    @Test
    fun undoFailureAddsAssistantBubbleWithError() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.c.send("thích")
        runCurrent()
        val line = e.c.entries.value.last() as ChatEntry.Step
        e.bus.register(Any(), object : ExplorerHandler {
            override fun isReady() = true
            override suspend fun handle(kind: ExplorerKind) = ExplorerOutcome.Failed("Không hoàn tác được")
        })
        e.c.undo(line.id)
        runCurrent()
        assertEquals(ChatEntry.Assistant(e.c.entries.value.last().id, "Không hoàn tác được"), e.c.entries.value.last())
        assertFalse((e.c.entries.value.filterIsInstance<ChatEntry.Step>().last()).undoable)
    }

    @Test
    fun backAtRootFails() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Back)))
        e.host.canGoBack = false
        e.c.send("quay lại")
        advanceUntilIdle()
        assertEquals("Đã dừng ở bước 1/1: Không còn màn để quay lại", e.texts.last())
    }

    @Test
    fun backSucceeds() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Back)))
        e.c.send("quay lại")
        advanceUntilIdle()
        assertEquals("✓ Quay lại", e.texts.last())
    }

    @Test
    fun answerOnlyChangesNoScreen() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Answer("Khoảng 3,5 triệu"))))
        e.c.send("phòng Quận 3 giá bao nhiêu?")
        advanceUntilIdle()
        assertEquals(listOf("phòng Quận 3 giá bao nhiêu?", "Khoảng 3,5 triệu"), e.texts)
        assertTrue(e.host.visited.isEmpty())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun assistantEntryOpensNoScreen() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("ai_assistant"))))
        e.c.send("mở trợ lý AI")
        advanceUntilIdle()
        assertTrue(e.host.visited.isEmpty())
        assertEquals("✓ Đang mở trò chuyện", e.texts.last())
    }

    @Test
    fun secondSendWhileBusyAndBlankAreIgnored() = runTest {
        val e = env(PlanResult.Planned(listOf(nav("appointments"))))
        e.c.send("   ")
        assertEquals(0, e.planner.calls)
        e.c.send("mở lịch hẹn")
        e.c.send("mở lịch hẹn")
        advanceUntilIdle()
        assertEquals(1, e.planner.calls)
        assertEquals(1, e.host.visited.size)
        assertEquals(1, e.texts.count { it == "mở lịch hẹn" })
    }

    @Test
    fun cancelDuringPlanningDiscardsLatePlan() = runTest {
        val slow = AutopilotPlanner {
            delay(5_000)
            PlanResult.Planned(listOf(nav("appointments")))
        }
        val host = FakeHost()
        val c = AutopilotController(slow, this, host, AutopilotCommandBus())
        c.send("x")
        runCurrent()
        assertTrue(c.run.value is AutopilotRun.Planning)
        c.cancel()
        advanceUntilIdle()
        assertEquals(AutopilotRun.Idle, c.run.value)
        assertTrue(host.visited.isEmpty())
    }

    @Test
    fun availabilityMessages() = runTest {
        val e = env(PlanResult.NoAi)
        e.c.send("x")
        advanceUntilIdle()
        assertEquals("Chưa có khoá AI nên mình chưa làm được.", e.texts.last())
        e.planner.result = PlanResult.Quota
        e.c.send("y")
        advanceUntilIdle()
        assertEquals("Hết lượt AI hôm nay, thử lại sau.", e.texts.last())
        assertTrue(e.host.visited.isEmpty())
    }

    @Test
    fun failedOffersRetryChipThatResendsTheMessage() = runTest {
        val e = env(PlanResult.Failed)
        e.c.send("mở lịch hẹn")
        advanceUntilIdle()
        val bubble = e.c.entries.value.last() as ChatEntry.Assistant
        assertEquals("AI đang lỗi, thử lại nhé.", bubble.text)
        assertEquals(listOf(ChatChip("Thử lại", "mở lịch hẹn")), bubble.chips)
        e.planner.result = PlanResult.Planned(listOf(nav("appointments")))
        e.c.send(bubble.chips.single().message)
        advanceUntilIdle()
        assertEquals(2, e.planner.calls)
        assertEquals(listOf(nav("appointments").route), e.host.visited)
    }

    @Test
    fun notUnderstoodShowsThreeExampleChips() = runTest {
        val e = env(PlanResult.NotUnderstood)
        e.c.send("asdf")
        advanceUntilIdle()
        val bubble = e.c.entries.value.last() as ChatEntry.Assistant
        assertEquals("Mình chưa hiểu yêu cầu này.", bubble.text)
        assertEquals(listOf("mở ghép đôi", "thích người này", "lướt 2 người"), bubble.chips.map { it.message })
    }

    @Test
    fun userTouchDuringAssistantScrollStillPauses() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Scroll(ScrollDirection.DOWN), nav("my_profile"))))
        e.c.send("x")
        runCurrent()
        e.c.onUserTouch(e.host.injectedDownTime + 1)
        advanceUntilIdle()
        assertEquals(AutopilotRun.Paused(1, 2), e.c.run.value)
    }

    @Test
    fun stopDuringSlowBusWaitCancelsItAndNoStepLineFollowsTheStopLine() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.screen.ready = false
        e.c.send("thích")
        advanceTimeBy(1_000)
        runCurrent()
        e.c.stop()
        runCurrent()
        assertEquals("Đã dừng ở bước 1/1", e.texts.last())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
        e.screen.ready = true
        advanceUntilIdle()
        assertEquals(listOf("thích", "Đã dừng ở bước 1/1"), e.texts)
        assertTrue(e.screen.actions.isEmpty())
    }

    @Test
    fun stopDuringInFlightCardCommandWaitsForItAndBlocksSend() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE), act(ExplorerKind.LIKE))))
        e.screen.handleDelayMs = 500
        e.c.send("lướt")
        runCurrent()
        e.c.stop()
        assertTrue(e.c.run.value is AutopilotRun.Stopping)
        e.c.send("mở lịch hẹn")
        assertEquals(1, e.planner.calls)
        advanceUntilIdle()
        assertEquals(listOf("lướt", "✓ Đã thích Thu Hà · 96% hợp", "Đã dừng ở bước 1/2"), e.texts)
        assertEquals(AutopilotRun.Idle, e.c.run.value)
        assertEquals(listOf(ExplorerKind.LIKE), e.screen.actions)
    }

    @Test
    fun explorerStepPopsBackWhenTabRestoreLandsOnASubScreen() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.host.route = HomieRoutes.MY_PROFILE
        e.host.restoredRoute = "user_compatibility/u1"
        e.c.send("thích")
        advanceUntilIdle()
        assertEquals(listOf(HomieRoutes.MATCH_EXPLORER), e.host.popped)
        assertEquals("✓ Đã thích Thu Hà · 96% hợp", e.texts.last())
    }

    @Test
    fun explorerStepDoesNotPopWhenAlreadyOnTheTab() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.host.route = HomieRoutes.MY_PROFILE
        e.c.send("thích")
        advanceUntilIdle()
        assertTrue(e.host.popped.isEmpty())
    }

    @Test
    fun manualSwipeAfterTheChatActionClearsTheUndoOffer() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE))))
        e.screen.top = "card-2"
        e.c.send("thích")
        runCurrent()
        assertTrue((e.c.entries.value.last() as ChatEntry.Step).undoable)
        e.screen.top = "card-3" // the user swiped by hand
        advanceTimeBy(AutopilotController.UNDO_POLL_MS)
        runCurrent()
        val line = e.c.entries.value.last() as ChatEntry.Step
        assertFalse(line.undoable)
        e.c.undo(line.id)
        runCurrent()
        assertEquals(listOf(ExplorerKind.LIKE), e.screen.actions)
    }

    @Test
    fun undoIsIgnoredWhileAnotherMessageIsRunning() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.LIKE), nav("appointments"))))
        e.c.send("x")
        runCurrent()
        val line = e.c.entries.value.last() as ChatEntry.Step
        assertTrue(e.c.run.value is AutopilotRun.Running)
        e.c.undo(line.id)
        runCurrent()
        assertEquals(listOf(ExplorerKind.LIKE), e.screen.actions)
    }

    @Test
    fun planUndoLineNamesTheRestoredPerson() = runTest {
        val e = env(PlanResult.Planned(listOf(act(ExplorerKind.UNDO))))
        e.bus.register(Any(), object : ExplorerHandler {
            override fun isReady() = true
            override suspend fun handle(kind: ExplorerKind) = ExplorerOutcome.Done("Thu Hà", 96, false)
        })
        e.c.send("hoàn tác")
        advanceUntilIdle()
        assertEquals("↶ Đã hoàn tác: Thu Hà", e.texts.last())
    }
}
