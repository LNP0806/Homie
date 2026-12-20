package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TabsAndNavigationTest {

    private class Host : AutopilotHost {
        val visited = mutableListOf<String>()
        var route: String? = HomieRoutes.HOME_FEED
        override fun navigate(route: String) { visited += route; this.route = route }
        override fun currentRoute() = route
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    /** The tab state of a screen; [applies] false simulates a tap the screen ignores. */
    private class Tabs(var selected: String = "matched", var applies: Boolean = true) {
        val writes = mutableListOf<String>()
        fun handler() = TabCommandHandler(
            ready = { true },
            read = { selected },
            write = { writes += it; if (applies) selected = it },
            settleWaitMs = 200
        )
    }

    private class Planner(var result: PlanResult) : AutopilotPlanner {
        override suspend fun plan(command: String) = result
    }

    private class Env(val c: AutopilotController, val host: Host, val tabs: Tabs) {
        val steps get() = c.entries.value.filterIsInstance<ChatEntry.Step>().map { it.text }
        val assistant get() = c.entries.value.filterIsInstance<ChatEntry.Assistant>()
    }

    private fun TestScope.env(steps: List<AutopilotAction>): Env {
        val host = Host()
        val bus = AutopilotCommandBus()
        val tabs = Tabs()
        bus.registerScreen(Any(), HomieRoutes.MATCHES_AND_REQUESTS, tabs.handler())
        return Env(AutopilotController(Planner(PlanResult.Planned(steps)), this, host, bus), host, tabs)
    }

    private fun nav(id: String, asked: String? = null) =
        AutopilotCatalog.find(id)!!.let { AutopilotAction.Navigate(it.id, it.route, it.label, asked) }

    private val sentTab = AutopilotAction.Screen(ScreenCommand.SelectTab(TabCatalog.find("matches_sent")!!))

    // ---- misroute honesty (Master's screenshot: «chuyen qua tab da gui» opened Nhóm thuê chung with a ✓)

    @Test
    fun misroutedNavigateOpensNothingAndShowsNoTick() = runTest {
        val e = env(listOf(nav("squad")))
        e.c.send("chuyen qua tab da gui di")
        advanceUntilIdle()
        assertTrue(e.host.visited.isEmpty())
        assertTrue(e.steps.none { it.startsWith("✓") })
        val reply = e.assistant.single()
        assertTrue(reply.text.contains("chưa chắc «Nhóm thuê chung»"))
        assertEquals("Mở Nhóm thuê chung", reply.chips.single().message)
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun misroutedNavigateIsCaughtAgainstTheTargetPhraseToo() = runTest {
        val e = env(listOf(nav("squad", asked = "tab da gui")))
        e.c.send("chuyen qua tab da gui di")
        advanceUntilIdle()
        assertTrue(e.host.visited.isEmpty())
    }

    @Test
    fun navigateThatMatchesTheRequestStillOpensWithATick() = runTest {
        val e = env(listOf(nav("squad")))
        e.c.send("mo nhom thue chung")
        advanceUntilIdle()
        assertEquals(listOf(HomieRoutes.SQUAD), e.host.visited)
        assertEquals(listOf("✓ Mở Nhóm thuê chung"), e.steps)
    }

    @Test
    fun chipRetryOfTheMisroutedScreenOpensIt() = runTest {
        val e = env(listOf(nav("squad", asked = "Mở Nhóm thuê chung")))
        e.c.send("Mở Nhóm thuê chung")
        advanceUntilIdle()
        assertEquals(listOf(HomieRoutes.SQUAD), e.host.visited)
    }

    @Test
    fun relatedScreenBesideACannotDoIsStillOpenedAndAnnounced() = runTest {
        val e = env(listOf(nav("settings"), AutopilotAction.Unsupported("đổi tên")))
        e.c.send("doi ten hien thi cua toi")
        advanceUntilIdle()
        assertEquals(listOf(HomieRoutes.SETTINGS_PRIVACY), e.host.visited)
        assertEquals("Mình đã mở Cài đặt & quyền riêng tư nhưng chưa tự đổi tên được.", e.assistant.single().text)
    }

    @Test
    fun everyCatalogScreenIsReachableByItsOwnLabelWithoutDiacritics() {
        AutopilotCatalog.screens.forEach {
            assertTrue(it.id, RequestCheck.screenAsked(it, "mo ${it.label.foldVi()}"))
        }
    }

    // ---- select_tab

    @Test
    fun selectTabIsReadBackBeforeTheTick() = runTest {
        val e = env(listOf(sentTab))
        e.c.send("chuyen qua tab da gui")
        runCurrent()
        assertEquals(listOf(HomieRoutes.MATCHES_AND_REQUESTS), e.host.visited)
        assertEquals("sent", e.tabs.selected)
        val line = e.c.entries.value.filterIsInstance<ChatEntry.Step>().single()
        assertEquals("✓ Đã chuyển sang tab Đã gửi (Nhắn tin)", line.text)
        assertTrue(line.undoable)
        e.c.undo(line.id)
        assertEquals("matched", e.tabs.selected)
    }

    @Test
    fun tabTheScreenIgnoresIsReportedAsFailureNotATick() = runTest {
        val e = env(listOf(sentTab))
        e.tabs.applies = false
        e.c.send("chuyen qua tab da gui")
        advanceUntilIdle()
        assertTrue(e.steps.none { it.startsWith("✓") })
        val status = e.c.entries.value.filterIsInstance<ChatEntry.Status>().single()
        assertTrue(status.isError)
        assertTrue(status.text.contains("Chưa chuyển được sang tab Đã gửi"))
    }

    @Test
    fun wrongTabForTheRequestIsNotSwitched() = runTest {
        val e = env(listOf(sentTab))
        e.c.send("chuyen qua tab da nhan")
        advanceUntilIdle()
        assertTrue(e.tabs.writes.isEmpty())
        assertTrue(e.host.visited.isEmpty())
        assertTrue(e.assistant.single().text.contains("chưa chắc bạn muốn tab «Đã gửi»"))
    }

    @Test
    fun alreadyOnTheTabChangesNothing() = runTest {
        val tabs = Tabs(selected = "sent")
        val outcome = tabs.handler().handle(ScreenCommand.SelectTab(TabCatalog.find("matches_sent")!!)) as ScreenOutcome.Done
        assertEquals("Đang ở tab Đã gửi rồi.", outcome.text)
        assertNull(outcome.undo)
        assertTrue(tabs.writes.isEmpty())
    }

    @Test
    fun mapperTurnsTabIdIntoACommandAndRejectsUnknownOnes() {
        val ok = AutopilotCallMapper.map(listOf(AutopilotCall("select_tab", mapOf("tab" to "matches_sent")))) as PlanResult.Planned
        assertEquals(ScreenCommand.SelectTab(TabCatalog.find("matches_sent")!!), (ok.steps.single() as AutopilotAction.Screen).command)
        val bad = AutopilotCallMapper.map(listOf(AutopilotCall("select_tab", mapOf("tab" to "squad_sent")))) as PlanResult.Planned
        assertTrue(bad.steps.single() is AutopilotAction.Rejected)
    }

    @Test
    fun navigateKeepsTheTargetPhrase() {
        val r = AutopilotCallMapper.map(listOf(AutopilotCall("navigate", mapOf("screen" to "matches", "target" to " nhan tin ")))) as PlanResult.Planned
        assertEquals("nhan tin", (r.steps.single() as AutopilotAction.Navigate).asked)
    }

    @Test
    fun everyTabBelongsToACatalogScreenAndIsFindableBySaying() {
        TabCatalog.tabs.forEach { assertNotNull(it.id, TabCatalog.route(it)) }
        assertEquals(TabCatalog.tabs.size, TabCatalog.tabs.map { it.id }.toSet().size)
        assertTrue(RequestCheck.tabAsked(TabCatalog.find("expenses_summary")!!, "xem cong no"))
        assertFalse(RequestCheck.tabAsked(TabCatalog.find("matches_sent")!!, "chuyen qua tab nhan"))
    }

    // ---- save listing

    private class Saved(var saved: Boolean = false, var applies: Boolean = true) {
        fun handler() = ListingSaveHandler(ready = { true }, isSaved = { saved }, toggle = { if (applies) saved = !saved }, settleWaitMs = 200)
    }

    @Test
    fun saveIsReadBackAndUndoUnsaves() = runTest {
        val s = Saved()
        val outcome = s.handler().handle(ScreenCommand.SaveListing(true)) as ScreenOutcome.Done
        assertEquals("Đã lưu tin này", outcome.text)
        assertTrue(s.saved)
        outcome.undo!!.invoke()
        assertFalse(s.saved)
    }

    @Test
    fun saveThatDoesNotStickFails() = runTest {
        val s = Saved(applies = false)
        assertTrue(s.handler().handle(ScreenCommand.SaveListing(true)) is ScreenOutcome.Failed)
    }

    @Test
    fun saveOutsideAListingDetailAsksToOpenOneFirst() = runTest {
        val host = Host()
        val c = AutopilotController(Planner(PlanResult.Planned(listOf(AutopilotAction.Screen(ScreenCommand.SaveListing(true))))), this, host, AutopilotCommandBus())
        c.send("luu tin nay")
        advanceUntilIdle()
        assertTrue(host.visited.isEmpty())
        assertTrue(c.entries.value.filterIsInstance<ChatEntry.Status>().single().text.contains(AutopilotController.OPEN_LISTING_FIRST))
    }

    @Test
    fun saveOnTheDetailScreenGetsATickAndUndo() = runTest {
        val host = Host().apply { route = HomieRoutes.LISTING_DETAIL }
        val bus = AutopilotCommandBus()
        val s = Saved()
        bus.registerScreen(Any(), HomieRoutes.LISTING_DETAIL, s.handler())
        val c = AutopilotController(Planner(PlanResult.Planned(listOf(AutopilotAction.Screen(ScreenCommand.SaveListing(true))))), this, host, bus)
        c.send("luu tin nay")
        runCurrent()
        val line = c.entries.value.filterIsInstance<ChatEntry.Step>().single()
        assertEquals("✓ Đã lưu tin này", line.text)
        assertTrue(line.undoable)
        assertTrue(s.saved)
    }
}
