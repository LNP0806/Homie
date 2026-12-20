package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HeavyActionsTest {

    private class Gateway(val people: List<PersonRef>) : MatchingGateway {
        val written = mutableListOf<Pair<HeavyRequest, PersonRef>>()
        var fail: String? = null
        override suspend fun candidates(kind: HeavyKind) = people
        override suspend fun execute(request: HeavyRequest, person: PersonRef): GatewayResult {
            fail?.let { return GatewayResult.Failed(it) }
            written += request to person
            return GatewayResult.Done("Đã gửi tin cho ${person.name}")
        }
    }

    private class Planner(var result: PlanResult) : AutopilotPlanner {
        var calls = 0
        override suspend fun plan(command: String): PlanResult { calls++; return result }
    }

    private class Host : AutopilotHost {
        val visited = mutableListOf<String>()
        override fun navigate(route: String) { visited += route }
        override fun currentRoute(): String? = HomieRoutes.HOME_FEED
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    private class Env(val c: AutopilotController, val gateway: Gateway, val planner: Planner, val host: Host) {
        val cards get() = c.entries.value.filterIsInstance<ChatEntry.Confirm>()
        val lastAssistant get() = c.entries.value.filterIsInstance<ChatEntry.Assistant>().last()
    }

    private val ha = PersonRef("u1", "Thu Hà", matchId = "m1", conversationId = "c1")
    private val hanh = PersonRef("u2", "Hạnh", matchId = "m2", conversationId = "c2")
    private val haLinh = PersonRef("u3", "Hà Linh", matchId = "m3", conversationId = "c3")

    private fun TestScope.env(steps: List<AutopilotAction>, people: List<PersonRef> = listOf(ha, hanh)): Env {
        val gateway = Gateway(people)
        val planner = Planner(PlanResult.Planned(steps))
        val host = Host()
        return Env(AutopilotController(planner, this, host, AutopilotCommandBus(), gateway), gateway, planner, host)
    }

    private fun send(person: String, text: String) =
        AutopilotAction.Heavy(HeavyRequest(HeavyKind.SEND_MESSAGE, person, text))

    @Test
    fun cardIsShownAndNothingIsWrittenBeforeGui() = runTest {
        val e = env(listOf(send("Thu Hà", "mai xem phòng nhé")))
        e.c.send("nhắn cho Thu Hà là mai xem phòng nhé")
        advanceUntilIdle()
        val card = e.cards.single()
        assertEquals("Gửi tin nhắn cho Thu Hà", card.title)
        assertEquals("“mai xem phòng nhé”", card.body)
        assertEquals(ConfirmState.PENDING, card.state)
        assertTrue(e.gateway.written.isEmpty())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun guiWritesOnceAndMarksTheCardDone() = runTest {
        val e = env(listOf(send("Thu Hà", "mai xem phòng nhé")))
        e.c.send("nhắn cho Thu Hà là mai xem phòng nhé")
        advanceUntilIdle()
        val id = e.cards.single().id
        e.c.confirm(id)
        e.c.confirm(id)
        advanceUntilIdle()
        assertEquals(1, e.gateway.written.size)
        assertEquals("c1", e.gateway.written.single().second.conversationId)
        assertEquals(ConfirmState.DONE, e.cards.single().state)
        assertEquals("✓ Đã gửi tin cho Thu Hà", e.cards.single().note)
    }

    @Test
    fun huyWritesNothingAndGuiAfterwardsDoesNothing() = runTest {
        val e = env(listOf(send("Thu Hà", "hi")))
        e.c.send("nhắn cho Thu Hà là hi")
        advanceUntilIdle()
        val id = e.cards.single().id
        e.c.dismiss(id)
        e.c.confirm(id)
        advanceUntilIdle()
        assertTrue(e.gateway.written.isEmpty())
        assertEquals(ConfirmState.CANCELLED, e.cards.single().state)
    }

    @Test
    fun failedWriteKeepsTheCardForRetry() = runTest {
        val e = env(listOf(send("Thu Hà", "hi")))
        e.gateway.fail = "Mất mạng"
        e.c.send("nhắn cho Thu Hà là hi")
        advanceUntilIdle()
        e.c.confirm(e.cards.single().id)
        advanceUntilIdle()
        assertEquals(ConfirmState.FAILED, e.cards.single().state)
        assertEquals("Mất mạng", e.cards.single().note)
        e.gateway.fail = null
        e.c.confirm(e.cards.single().id)
        advanceUntilIdle()
        assertEquals(ConfirmState.DONE, e.cards.single().state)
        assertEquals(1, e.gateway.written.size)
    }

    @Test
    fun ambiguousNameAsksWhichOneWithChipsAndWritesNothing() = runTest {
        val e = env(listOf(send("Hà", "hi")), people = listOf(ha, haLinh, hanh))
        e.c.send("nhắn cho Hà là hi")
        advanceUntilIdle()
        assertTrue(e.cards.isEmpty())
        assertEquals("Bạn muốn nói Hà nào?", e.lastAssistant.text)
        assertEquals(listOf("Thu Hà", "Hà Linh"), e.lastAssistant.chips.map { it.label })
        assertEquals("nhắn cho Hà Linh là hi", e.lastAssistant.chips[1].message)
        assertTrue(e.gateway.written.isEmpty())
    }

    @Test
    fun nameWithoutDiacriticsFindsTheUniquePerson() = runTest {
        val e = env(listOf(send("hanh", "hi")))
        e.c.send("nhan cho hanh la hi")
        advanceUntilIdle()
        assertEquals("Gửi tin nhắn cho Hạnh", e.cards.single().title)
    }

    @Test
    fun unknownNameSaysSoWithoutACard() = runTest {
        val e = env(listOf(send("Minh", "hi")))
        e.c.send("nhắn Minh")
        advanceUntilIdle()
        assertTrue(e.cards.isEmpty())
        assertEquals("Mình không thấy Minh trong danh sách ghép đôi.", e.lastAssistant.text)
    }

    @Test
    fun pastAppointmentTimeIsRefusedBeforeAnyCard() = runTest {
        val e = env(listOf(AutopilotAction.Heavy(HeavyRequest(HeavyKind.CREATE_APPOINTMENT, "Thu Hà", date = "01/01/2020", time = "09:00", location = "Quận 5"))))
        e.c.send("hẹn Thu Hà")
        advanceUntilIdle()
        assertTrue(e.cards.isEmpty())
        assertTrue((e.c.entries.value.last() as ChatEntry.Status).isError)
    }

    @Test
    fun acceptShowsACardToo() = runTest {
        val e = env(listOf(AutopilotAction.Heavy(HeavyRequest(HeavyKind.ACCEPT_REQUEST, "Thu Hà"))))
        e.c.send("chấp nhận lời mời của Thu Hà")
        advanceUntilIdle()
        assertEquals("Chấp nhận lời mời của Thu Hà", e.cards.single().title)
        assertTrue(e.gateway.written.isEmpty())
    }

    @Test
    fun forbiddenAsksAreRefusedWithoutPlanningOrNavigating() = runTest {
        val e = env(listOf(AutopilotAction.Navigate("settings", HomieRoutes.SETTINGS_PRIVACY, "Cài đặt")))
        listOf("xoá tài khoản", "xoa tai khoan cua toi", "đổi mật khẩu", "thanh toán tiền phòng", "delete my account").forEach { cmd ->
            e.c.send(cmd)
            advanceUntilIdle()
            assertEquals(ForbiddenZone.REFUSAL, e.lastAssistant.text)
        }
        assertEquals(0, e.planner.calls)
        assertTrue(e.host.visited.isEmpty())
        assertEquals(AutopilotRun.Idle, e.c.run.value)
    }

    @Test
    fun ordinaryCommandsAreNotForbidden() {
        assertFalse(ForbiddenZone.matches("tắt chế độ tối"))
        assertFalse(ForbiddenZone.matches("nhắn cho Hà là mai xem phòng nhé"))
    }

    @Test
    fun mapperTurnsCallsIntoRequestsOrQuestions() {
        fun plan(vararg args: Pair<String, String?>) =
            (AutopilotCallMapper.map(listOf(AutopilotCall("matching_action", mapOf(*args)))) as PlanResult.Planned).steps.single()
        assertEquals(
            AutopilotAction.Heavy(HeavyRequest(HeavyKind.SEND_MESSAGE, "Hà", text = "hi")),
            plan("kind" to "send_message", "person" to "Hà", "text" to "hi")
        )
        assertEquals(AutopilotAction.Answer("Bạn muốn nhắn gì cho Hà?"), plan("kind" to "send_message", "person" to "Hà"))
        assertEquals(
            AutopilotAction.Answer("Mình cần thêm giờ, địa điểm để hẹn Hà."),
            plan("kind" to "create_appointment", "person" to "Hà", "date" to "20/12/2026")
        )
        assertEquals(
            AutopilotAction.Heavy(HeavyRequest(HeavyKind.WRITE_REVIEW, "Hà", text = "tốt", rating = 5)),
            plan("kind" to "write_review", "person" to "Hà", "text" to "tốt", "rating" to "5")
        )
        assertTrue(plan("kind" to "write_review", "person" to "Hà") is AutopilotAction.Answer)
        assertTrue(plan("kind" to "delete_all", "person" to "Hà") is AutopilotAction.Rejected)
    }

    @Test
    fun resolverPrefersExactAndNeverGuessesPartialWords() {
        assertEquals(PersonResolver.Resolution.One(ha), PersonResolver.resolve("thu ha", listOf(ha, haLinh)))
        assertEquals(PersonResolver.Resolution.None, PersonResolver.resolve("ha", listOf(hanh)))
        assertNull((PersonResolver.resolve("", listOf(ha)) as? PersonResolver.Resolution.One))
    }
}
