package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutopilotCallMapperTest {

    private fun nav(id: String?) = AutopilotCall("navigate", mapOf("screen" to id))

    @Test
    fun singleNavigate() {
        val result = AutopilotCallMapper.map(listOf(nav("appointments")))
        assertEquals(
            PlanResult.Planned(listOf(AutopilotAction.Navigate("appointments", HomieRoutes.APPOINTMENTS, "Lịch hẹn"))),
            result
        )
    }

    @Test
    fun twoNavigatesKeepOrder() {
        val result = AutopilotCallMapper.map(listOf(nav("ai_assistant"), nav("match_explorer"))) as PlanResult.Planned
        assertEquals(listOf("ai_assistant", "match_explorer"), result.steps.map { (it as AutopilotAction.Navigate).screenId })
    }

    @Test
    fun answerCall() {
        val result = AutopilotCallMapper.map(listOf(AutopilotCall("answer", mapOf("text" to " Xin chào "))))
        assertEquals(PlanResult.Planned(listOf(AutopilotAction.Answer("Xin chào"))), result)
    }

    @Test
    fun textOnlyIsAnswer() {
        assertEquals(PlanResult.Planned(listOf(AutopilotAction.Answer("Chào bạn"))), AutopilotCallMapper.map(emptyList(), "Chào bạn"))
    }

    @Test
    fun nothingIsNotUnderstood() {
        assertEquals(PlanResult.NotUnderstood, AutopilotCallMapper.map(emptyList(), null))
        assertEquals(PlanResult.NotUnderstood, AutopilotCallMapper.map(emptyList(), "  "))
    }

    @Test
    fun unknownScreenIsRejectedNotDropped() {
        val result = AutopilotCallMapper.map(listOf(nav("appointments"), nav("admin_dashboard"))) as PlanResult.Planned
        assertTrue(result.steps[0] is AutopilotAction.Navigate)
        assertEquals(AutopilotAction.Rejected("admin_dashboard", AutopilotCatalog.REJECTED_REASON), result.steps[1])
        assertEquals("Bước không hợp lệ", result.steps[1].title())
    }

    @Test
    fun unknownFunctionIsRejected() {
        val result = AutopilotCallMapper.map(listOf(AutopilotCall("delete_account", emptyMap()))) as PlanResult.Planned
        assertEquals(AutopilotAction.Rejected("delete_account", AutopilotCatalog.REJECTED_STEP_REASON), result.steps.single())
    }

    private fun explorer(action: String?, count: String? = null) =
        AutopilotCall("explorer_action", mapOf("action" to action, "count" to count))

    @Test
    fun explorerActionCountExpandsIntoSteps() {
        val result = AutopilotCallMapper.map(listOf(explorer("pass", "3"))) as PlanResult.Planned
        assertEquals(List(3) { AutopilotAction.ExplorerAct(ExplorerKind.PASS) }, result.steps)
    }

    @Test
    fun explorerActionCountDefaultsToOneAndAcceptsEveryAction() {
        AutopilotTools.actionNames.forEach { (name, kind) ->
            assertEquals(
                PlanResult.Planned(listOf(AutopilotAction.ExplorerAct(kind))),
                AutopilotCallMapper.map(listOf(explorer(name)))
            )
        }
        assertEquals(
            PlanResult.Planned(List(10) { AutopilotAction.ExplorerAct(ExplorerKind.LIKE) }),
            AutopilotCallMapper.map(listOf(explorer("like", "10.0")))
        )
    }

    @Test
    fun explorerActionInvalidArgumentsAreOneRejectedStep() {
        listOf(explorer("like", "50"), explorer("like", "0"), explorer("like", "-1"), explorer("like", "2.5"),
            explorer("like", "abc"), explorer("delete_account"), explorer(null)).forEach { call ->
            val result = AutopilotCallMapper.map(listOf(call)) as PlanResult.Planned
            assertTrue("$call", result.steps.single() is AutopilotAction.Rejected)
        }
    }

    @Test
    fun scrollAndBack() {
        assertEquals(
            PlanResult.Planned(listOf(AutopilotAction.Scroll(ScrollDirection.DOWN), AutopilotAction.Scroll(ScrollDirection.UP), AutopilotAction.Back)),
            AutopilotCallMapper.map(
                listOf(
                    AutopilotCall("scroll", mapOf("direction" to "down")),
                    AutopilotCall("scroll", mapOf("direction" to "up")),
                    AutopilotCall("go_back", emptyMap())
                )
            )
        )
        val bad = AutopilotCallMapper.map(listOf(AutopilotCall("scroll", mapOf("direction" to "left")))) as PlanResult.Planned
        assertTrue(bad.steps.single() is AutopilotAction.Rejected)
    }

    @Test
    fun setSettingNeedsAValueThatFitsTheKey() {
        fun plan(setting: String, value: String) =
            AutopilotCallMapper.map(listOf(AutopilotCall("set_setting", mapOf("setting" to setting, "value" to value))))
        assertEquals(
            PlanResult.Planned(listOf(AutopilotAction.Screen(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "off")))),
            plan("dark_mode", "off")
        )
        assertEquals(
            PlanResult.Planned(listOf(AutopilotAction.Screen(ScreenCommand.SetSetting(SettingKey.LANGUAGE, "en")))),
            plan("language", "en")
        )
        assertTrue((plan("dark_mode", "en") as PlanResult.Planned).steps.single() is AutopilotAction.Rejected)
        assertTrue((plan("language", "on") as PlanResult.Planned).steps.single() is AutopilotAction.Rejected)
        assertTrue((plan("wifi", "on") as PlanResult.Planned).steps.single() is AutopilotAction.Rejected)
    }

    @Test
    fun searchRoomsBuildsAFilterAndAnEmptySearchOnlyOpensTheScreen() {
        val planned = AutopilotCallMapper.map(
            listOf(AutopilotCall("search_rooms", mapOf("district" to "quan 5", "max_price_vnd" to "4000000", "room_type" to null)))
        ) as PlanResult.Planned
        val command = (planned.steps.single() as AutopilotAction.Screen).command as ScreenCommand.SearchRooms
        assertEquals(listOf("Quận 5"), command.spec.districts)
        assertEquals(4_000_000L, command.spec.maxPriceVnd)
        val empty = AutopilotCallMapper.map(listOf(AutopilotCall("search_rooms", emptyMap()))) as PlanResult.Planned
        assertEquals(HomieRoutes.SEARCH_FILTER, (empty.steps.single() as AutopilotAction.Navigate).route)
    }

    @Test
    fun cannotDoBecomesAnUnsupportedStep() {
        val planned = AutopilotCallMapper.map(
            listOf(AutopilotCall("cannot_do", mapOf("what" to "đổi tên hiển thị")))
        ) as PlanResult.Planned
        assertEquals(AutopilotAction.Unsupported("đổi tên hiển thị"), planned.steps.single())
    }
}
