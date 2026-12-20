package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AutopilotActionsTest {

    private class Host : AutopilotHost {
        val visited = mutableListOf<String>()
        var route: String? = HomieRoutes.HOME_FEED
        override fun navigate(route: String) { visited += route; this.route = route }
        override fun currentRoute() = route
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    private class Screen(var dark: String = "on") : ScreenHandler {
        var ready = true
        val commands = mutableListOf<ScreenCommand>()
        override fun isReady() = ready
        override suspend fun handle(command: ScreenCommand): ScreenOutcome {
            commands += command
            val before = dark
            dark = (command as ScreenCommand.SetSetting).value
            return ScreenOutcome.Done("Đã tắt chế độ tối", undo = { dark = before })
        }
    }

    private class Planner(var result: PlanResult) : AutopilotPlanner {
        override suspend fun plan(command: String) = result
    }

    private class Env(val c: AutopilotController, val host: Host, val screen: Screen, val bus: AutopilotCommandBus) {
        val texts get() = c.entries.value.map {
            when (it) {
                is ChatEntry.User -> it.text
                is ChatEntry.Assistant -> it.text
                is ChatEntry.Step -> it.text
                is ChatEntry.Status -> it.text
                is ChatEntry.Confirm -> it.title
            }
        }
    }

    private fun TestScope.env(result: PlanResult): Env {
        val host = Host()
        val bus = AutopilotCommandBus()
        val screen = Screen()
        bus.registerScreen(Any(), HomieRoutes.SETTINGS_PRIVACY, screen)
        return Env(AutopilotController(Planner(result), this, host, bus), host, screen, bus)
    }

    private val settings = AutopilotCatalog.find("settings")!!.let { AutopilotAction.Navigate(it.id, it.route, it.label) }
    private val darkOff = AutopilotAction.Screen(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "off"))

    @Test
    fun navigatedButUnsupportedAskIsAnsweredHonestlyWithoutACheckForTheAction() = runTest {
        val e = env(PlanResult.Planned(listOf(settings, AutopilotAction.Unsupported("đổi tên hiển thị"))))
        e.c.send("đổi tên hiển thị của tôi")
        advanceUntilIdle()
        assertEquals(
            listOf("đổi tên hiển thị của tôi", "✓ Mở Cài đặt & quyền riêng tư", "Mình đã mở Cài đặt & quyền riêng tư nhưng chưa tự đổi tên hiển thị được."),
            e.texts
        )
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun unsupportedAskWithoutNavigationSaysSo() = runTest {
        val e = env(PlanResult.Planned(listOf(AutopilotAction.Unsupported("đổi tên hiển thị"))))
        e.c.send("đổi tên")
        advanceUntilIdle()
        assertEquals("Mình chưa tự đổi tên hiển thị được.", e.texts.last())
        assertTrue(e.host.visited.isEmpty())
    }

    @Test
    fun settingStepOpensScreenRunsCommandAndOffersUndo() = runTest {
        val e = env(PlanResult.Planned(listOf(darkOff)))
        e.c.send("tắt chế độ tối")
        runCurrent()
        assertEquals(listOf(HomieRoutes.SETTINGS_PRIVACY), e.host.visited)
        assertEquals(listOf<ScreenCommand>(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "off")), e.screen.commands)
        val line = e.c.entries.value.last() as ChatEntry.Step
        assertEquals("✓ Đã tắt chế độ tối", line.text)
        assertTrue(line.undoable)
        e.c.undo(line.id)
        runCurrent()
        assertEquals("on", e.screen.dark)
        assertEquals("↶ Đã hoàn tác: Tắt chế độ tối", (e.c.entries.value.last() as ChatEntry.Step).text)
        assertFalse((e.c.entries.value.last() as ChatEntry.Step).undoable)
    }

    @Test
    fun screenThatNeverGetsReadyStopsTheRunWithAReason() = runTest {
        val e = env(PlanResult.Planned(listOf(darkOff)))
        e.screen.ready = false
        e.c.send("tắt chế độ tối")
        advanceUntilIdle()
        assertTrue((e.c.entries.value.last() as ChatEntry.Status).isError)
        assertTrue(e.screen.commands.isEmpty())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }
}
