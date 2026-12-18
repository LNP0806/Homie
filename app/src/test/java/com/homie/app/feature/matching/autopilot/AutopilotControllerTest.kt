package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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

    private fun nav(id: String) = AutopilotCatalog.find(id)!!.let { AutopilotAction.Navigate(it.id, it.route, it.label) }

    private fun TestScope.controller(planner: AutopilotPlanner, visited: MutableList<String>) =
        AutopilotController(planner, this, { visited += it })

    @Test
    fun happyPathNavigatesAllStepsInOrder() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("ai_assistant"), nav("match_explorer")))), visited)
        c.submit("mở trợ lý AI rồi ghép đôi")
        advanceTimeBy(AutopilotController.PLAN_WINDOW_MS)
        runCurrent()
        assertEquals(listOf(nav("ai_assistant").route), visited)
        assertEquals(AutopilotState.Running(listOf(nav("ai_assistant"), nav("match_explorer")), 0), c.state.value)
        advanceTimeBy(AutopilotController.STEP_GAP_MS)
        runCurrent()
        advanceUntilIdle()
        assertEquals(listOf(nav("ai_assistant").route, nav("match_explorer").route), visited)
        assertTrue(c.state.value is AutopilotState.Done)
    }

    @Test
    fun stopDuringFirstStepNeverRunsSecond() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("appointments"), nav("map")))), visited)
        c.submit("x")
        runCurrent()
        c.runNow()
        runCurrent()
        c.stop()
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), visited)
        assertEquals(1, (c.state.value as AutopilotState.Stopped).doneCount)
        assertEquals(2, (c.state.value as AutopilotState.Stopped).steps.size)
    }

    @Test
    fun touchPausesBeforeSecondStepAndResumeContinues() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("appointments"), nav("map"), nav("chores")))), visited)
        c.submit("x")
        runCurrent()
        c.runNow()
        runCurrent()
        c.onUserTouch()
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), visited)
        assertEquals(1, (c.state.value as AutopilotState.Paused).next)
        c.resume()
        advanceUntilIdle()
        assertEquals(listOf("appointments", "map", "chores").map { AutopilotCatalog.find(it)!!.route }, visited)
        assertTrue(c.state.value is AutopilotState.Done)
    }

    @Test
    fun touchOutsideRunningDoesNotPauseLaterCommand() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("appointments"), nav("map")))), visited)
        c.onUserTouch()
        c.submit("x")
        advanceUntilIdle()
        assertTrue(c.state.value is AutopilotState.Done)
        assertEquals(2, visited.size)
    }

    @Test
    fun rejectedSecondStepFailsThereAndThirdDoesNotRun() = runTest {
        val visited = mutableListOf<String>()
        val steps = listOf(nav("appointments"), AutopilotAction.Rejected("admin_dashboard", AutopilotCatalog.REJECTED_REASON), nav("map"))
        val c = controller(FakePlanner(PlanResult.Planned(steps)), visited)
        c.submit("x")
        advanceUntilIdle()
        assertEquals(listOf(nav("appointments").route), visited)
        val failed = c.state.value as AutopilotState.Failed
        assertEquals(1, failed.atIndex)
        assertEquals("Mình chưa thể mở màn này.", failed.reason)
    }

    @Test
    fun noAiAndFailedExecuteNothing() = runTest {
        val visited = mutableListOf<String>()
        val planner = FakePlanner(PlanResult.NoAi)
        val c = controller(planner, visited)
        c.submit("x")
        advanceUntilIdle()
        assertEquals(AutopilotState.NoAi, c.state.value)
        c.dismiss()
        planner.result = PlanResult.Failed
        c.submit("mở lịch hẹn")
        advanceUntilIdle()
        assertEquals(AutopilotState.AiError("mở lịch hẹn"), c.state.value)
        assertTrue(visited.isEmpty())
    }

    @Test
    fun retryResendsSameCommand() = runTest {
        val visited = mutableListOf<String>()
        val planner = FakePlanner(PlanResult.Failed)
        val c = controller(planner, visited)
        c.submit("mở lịch hẹn")
        advanceUntilIdle()
        planner.result = PlanResult.Planned(listOf(nav("appointments")))
        c.retry()
        advanceUntilIdle()
        assertEquals(2, planner.calls)
        assertEquals(listOf(nav("appointments").route), visited)
    }

    @Test
    fun doubleSubmitPlansOnce() = runTest {
        val visited = mutableListOf<String>()
        val planner = FakePlanner(PlanResult.Planned(listOf(nav("appointments"))))
        val c = controller(planner, visited)
        c.submit("mở lịch hẹn")
        c.submit("mở lịch hẹn")
        advanceUntilIdle()
        assertEquals(1, planner.calls)
        assertEquals(1, visited.size)
    }

    @Test
    fun blankSubmitIgnoredAndAnswerChangesNoScreen() = runTest {
        val visited = mutableListOf<String>()
        val planner = FakePlanner(PlanResult.Planned(listOf(AutopilotAction.Answer("Chào"))))
        val c = controller(planner, visited)
        c.submit("   ")
        assertEquals(0, planner.calls)
        c.submit("xin chào")
        advanceUntilIdle()
        assertEquals(AutopilotState.Answered("Chào"), c.state.value)
        assertTrue(visited.isEmpty())
    }

    @Test
    fun notUnderstood() = runTest {
        val c = controller(FakePlanner(PlanResult.NotUnderstood), mutableListOf())
        c.submit("asdf")
        advanceUntilIdle()
        assertEquals(AutopilotState.NotUnderstood, c.state.value)
    }

    @Test
    fun planIsShownAndNothingNavigatesBeforeTheWindowEnds() = runTest {
        val visited = mutableListOf<String>()
        val steps = listOf(nav("appointments"))
        val c = controller(FakePlanner(PlanResult.Planned(steps)), visited)
        c.submit("mở lịch hẹn")
        runCurrent()
        assertEquals(AutopilotState.PlanShown(steps, "mở lịch hẹn"), c.state.value)
        advanceTimeBy(AutopilotController.PLAN_WINDOW_MS - 1)
        runCurrent()
        assertTrue(visited.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(nav("appointments").route), visited)
    }

    @Test
    fun runNowNavigatesAtOnce() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("appointments")))), visited)
        c.submit("x")
        runCurrent()
        c.runNow()
        runCurrent()
        assertEquals(listOf(nav("appointments").route), visited)
        advanceUntilIdle()
        assertEquals(1, visited.size)
    }

    @Test
    fun cancelAndEditRunNothing() = runTest {
        val visited = mutableListOf<String>()
        val c = controller(FakePlanner(PlanResult.Planned(listOf(nav("appointments")))), visited)
        c.submit("mở lịch hẹn")
        runCurrent()
        c.cancel()
        advanceUntilIdle()
        assertEquals(AutopilotState.Idle, c.state.value)
        c.submit("mở lịch hẹn")
        runCurrent()
        c.edit()
        advanceUntilIdle()
        assertEquals(AutopilotState.Typing(prefill = "mở lịch hẹn"), c.state.value)
        assertTrue(visited.isEmpty())
    }

    @Test
    fun cancelDuringPlanningDiscardsLatePlan() = runTest {
        val visited = mutableListOf<String>()
        val slow = AutopilotPlanner {
            delay(5_000)
            PlanResult.Planned(listOf(nav("appointments")))
        }
        val c = controller(slow, visited)
        c.submit("x")
        runCurrent()
        assertTrue(c.state.value is AutopilotState.Planning)
        c.cancel()
        advanceUntilIdle()
        assertEquals(AutopilotState.Idle, c.state.value)
        assertTrue(visited.isEmpty())
    }

    @Test
    fun abortListeningLeavesListening() = runTest {
        val c = controller(FakePlanner(PlanResult.NotUnderstood), mutableListOf())
        c.show(AutopilotState.Listening)
        c.abortListening()
        assertEquals(AutopilotState.Idle, c.state.value)
    }
}
