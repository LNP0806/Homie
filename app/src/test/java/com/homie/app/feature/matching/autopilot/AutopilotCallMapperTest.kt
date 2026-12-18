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
        assertTrue(result.steps.single() is AutopilotAction.Rejected)
    }
}
