package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AutopilotCommandBusTest {

    private class Handler(var ready: Boolean, val tag: String) : ExplorerHandler {
        override fun isReady() = ready
        override suspend fun handle(kind: ExplorerKind) = ExplorerOutcome.Done(tag, 1, false)
    }

    @Test
    fun noHandlerIsNotReadyAfterThreeSeconds() = runTest {
        val bus = AutopilotCommandBus()
        assertEquals(ExplorerOutcome.NotReady, bus.send(ExplorerKind.LIKE))
        assertEquals(AutopilotCommandBus.SEND_TIMEOUT_MS, currentTime)
    }

    @Test
    fun handlerThatBecomesReadyWithinTimeoutIsUsed() = runTest {
        val bus = AutopilotCommandBus()
        val handler = Handler(ready = false, tag = "a")
        bus.register(Any(), handler)
        var outcome: ExplorerOutcome? = null
        launch { outcome = bus.send(ExplorerKind.LIKE) }
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(null, outcome)
        handler.ready = true
        advanceUntilIdle()
        assertEquals(ExplorerOutcome.Done("a", 1, false), outcome)
    }

    @Test
    fun latestRegistrationWinsAndOlderDisposeKeepsIt() = runTest {
        val bus = AutopilotCommandBus()
        val old = Any()
        val new = Any()
        bus.register(old, Handler(true, "old"))
        bus.register(new, Handler(true, "new"))
        bus.unregister(old)
        assertEquals(ExplorerOutcome.Done("new", 1, false), bus.send(ExplorerKind.PASS))
        bus.unregister(new)
        assertEquals(ExplorerOutcome.NotReady, bus.send(ExplorerKind.PASS))
    }
}
