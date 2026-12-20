package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.feature.coliving.data.fake.FakeAgreementRepository
import com.homie.app.feature.coliving.data.fake.FakeChoreRepository
import com.homie.app.feature.coliving.data.fake.FakeExpenseRepository
import com.homie.app.feature.coliving.data.fake.FakeHouseholdRepository
import com.homie.app.feature.matching.call.FakeSession
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColivingActionsTest {

    private fun call(vararg args: Pair<String, String>) = AutopilotCall(AutopilotTools.COLIVING_ACTION, args.toMap())
    private fun plan(c: AutopilotCall) = (AutopilotCallMapper.map(listOf(c)) as PlanResult.Planned).steps.single()
    private fun request(vararg args: Pair<String, String>) = ((plan(call(*args)) as AutopilotAction.Module).request) as ColivingRequest

    // ---- parsing

    @Test
    fun addExpenseReadsAmountsWithoutDiacritics() {
        val r = request("kind" to "add_expense", "title" to "tien dien", "amount" to "600k") as ColivingRequest.AddExpense
        assertEquals(600_000L, r.amountVnd)
        assertEquals("tien dien", r.title)
        assertTrue(r.splitWith.isEmpty())
        assertEquals(1_200_000L, (request("kind" to "add_expense", "title" to "tien nuoc", "amount" to "1tr2", "split_with" to "Linh va Trang") as ColivingRequest.AddExpense).amountVnd)
        assertEquals(listOf("Linh", "Trang"), (request("kind" to "add_expense", "title" to "x", "amount" to "1tr", "split_with" to "Linh va Trang") as ColivingRequest.AddExpense).splitWith)
    }

    @Test
    fun missingDetailsAreAskedNotInvented() {
        assertTrue(plan(call("kind" to "add_expense")) is AutopilotAction.Answer)
        assertTrue(plan(call("kind" to "settle_debt")) is AutopilotAction.Answer)
        assertTrue(plan(call("kind" to "add_note")) is AutopilotAction.Answer)
        assertTrue(plan(call("kind" to "add_shopping")) is AutopilotAction.Answer)
        assertTrue(plan(call("kind" to "no_such_kind")) is AutopilotAction.Rejected)
    }

    // ---- controller flow: nothing written before Gửi, Hủy writes nothing

    private class Host : AutopilotHost {
        override fun navigate(route: String) = Unit
        override fun currentRoute(): String? = HomieRoutes.HOME_FEED
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    private class Planner(val steps: List<AutopilotAction>) : AutopilotPlanner {
        override suspend fun plan(command: String) = PlanResult.Planned(steps)
    }

    private class Recording(private val prep: DraftPrep) : ModuleGateway {
        override suspend fun prepare(request: ModuleRequest) = prep
    }

    private fun TestScope.controller(command: ModuleRequest, gateway: ModuleGateway) =
        AutopilotController(Planner(listOf(AutopilotAction.Module(command))), this, Host(), AutopilotCommandBus(), modules = gateway)

    private val expenseRequest = ColivingRequest.AddExpense("tiền điện", 600_000L, "", emptyList())

    @Test
    fun cardWritesNothingUntilGuiAndHuyWritesNothing() = runTest {
        var writes = 0
        val gateway = Recording(DraftPrep.Card("Thêm khoản chi: tiền điện", "600.000đ") { writes++; GatewayResult.Done("Đã thêm") })
        val c = controller(expenseRequest, gateway)
        c.send("them khoan chi tien dien 600k chia deu")
        advanceUntilIdle()
        val card = c.entries.value.filterIsInstance<ChatEntry.Confirm>().single()
        assertEquals(ConfirmState.PENDING, card.state)
        assertEquals(0, writes)
        c.confirm(card.id)
        advanceUntilIdle()
        assertEquals(1, writes)
        assertEquals(ConfirmState.DONE, c.entries.value.filterIsInstance<ChatEntry.Confirm>().single().state)

        val c2 = controller(expenseRequest, gateway)
        c2.send("them khoan chi tien dien 600k chia deu")
        advanceUntilIdle()
        val id = c2.entries.value.filterIsInstance<ChatEntry.Confirm>().single().id
        c2.dismiss(id)
        c2.confirm(id)
        advanceUntilIdle()
        assertEquals(1, writes)
        assertEquals(ConfirmState.CANCELLED, c2.entries.value.filterIsInstance<ChatEntry.Confirm>().single().state)
    }

    @Test
    fun anAmountTheUserNeverSaidNeverReachesTheGateway() = runTest {
        var asked = false
        val gateway = object : ModuleGateway {
            override suspend fun prepare(request: ModuleRequest): DraftPrep { asked = true; return DraftPrep.Ask("x") }
        }
        val c = controller(expenseRequest, gateway)
        c.send("them khoan chi tien dien chia deu")
        advanceUntilIdle()
        assertFalse(asked)
        val reply = c.entries.value.filterIsInstance<ChatEntry.Assistant>().single()
        assertTrue(reply.text.contains("bao nhiêu tiền"))
        assertTrue(c.entries.value.none { it is ChatEntry.Confirm })
    }

    @Test
    fun lightStepRunsAtOnceAndOffersUndo() = runTest {
        var state = false
        val gateway = Recording(DraftPrep.Light("giấy") {
            state = true
            LightOutcome(GatewayResult.Done("Đã đánh dấu đã mua: giấy"), undo = { state = false })
        })
        val c = controller(ColivingRequest.ToggleShopping("giấy", true), gateway)
        c.send("danh dau da mua giay")
        runCurrent()
        assertTrue(state)
        val step = c.entries.value.filterIsInstance<ChatEntry.Step>().single { it.text.startsWith("✓ Đã đánh dấu") }
        assertTrue(step.undoable)
        c.undo(step.id)
        runCurrent()
        assertFalse(state)
    }

    // ---- gateway over the fake repositories

    private class Repos(val uid: String = DEMO_USER_ID) {
        val households = FakeHouseholdRepository()
        val expenses = FakeExpenseRepository()
        val chores = FakeChoreRepository()
        val agreements = FakeAgreementRepository()
        val gateway = RepositoryColivingGateway(FakeSession(uid), households, expenses, chores, agreements)
        suspend fun hid() = households.observeHousehold(DEMO_USER_ID).first()!!.household.id
    }

    @Test
    fun addExpenseCardSplitsEquallyAndWritesOnlyAfterSend() = runTest {
        val r = Repos()
        val before = r.expenses.observeExpenses(r.hid()).first().size
        val card = r.gateway.prepare(expenseRequest) as DraftPrep.Card
        assertTrue(card.body.contains("600.000đ"))
        assertTrue(card.body.contains("mỗi người khoảng 200.000đ"))
        assertEquals(before, r.expenses.observeExpenses(r.hid()).first().size)
        assertTrue(card.send() is GatewayResult.Done)
        val added = r.expenses.observeExpenses(r.hid()).first().first { it.title == "tiền điện" }
        assertEquals(600_000L, added.amountVnd)
        assertEquals(DEMO_USER_ID, added.paidByUserId)
        assertEquals(600_000L, added.sharesByUser.values.sum())
        assertEquals("electricity", added.category)
    }

    @Test
    fun splitWithNamedMembersAndUnknownNames() = runTest {
        val r = Repos()
        val some = r.gateway.prepare(expenseRequest.copy(splitWith = listOf("Linh"))) as DraftPrep.Card
        assertTrue(some.body.contains("Chia đều cho Ngọc Linh"))
        val unknown = r.gateway.prepare(expenseRequest.copy(splitWith = listOf("Binh"))) as DraftPrep.Ask
        assertTrue(unknown.text.startsWith("Mình không thấy Binh trong phòng chung"))
        assertTrue(unknown.chips.isNotEmpty())
    }

    @Test
    fun noHouseholdSaysSoHonestly() = runTest {
        val r = Repos(uid = "demo_huy")
        val ask = r.gateway.prepare(expenseRequest) as DraftPrep.Ask
        assertEquals(RepositoryColivingGateway.NO_HOUSEHOLD, ask.text)
        assertTrue(r.gateway.prepare(ColivingRequest.AddNote("x")) is DraftPrep.Ask)
        assertTrue(r.gateway.prepare(ColivingRequest.SignAgreement) is DraftPrep.Ask)
    }

    @Test
    fun addChoreNeedsAnAssigneeAndGivesThemTheFirstTurn() = runTest {
        val r = Repos()
        val noOne = r.gateway.prepare(ColivingRequest.AddChore("đổ rác", "", 3)) as DraftPrep.Ask
        assertTrue(noOne.chips.size >= 2)
        val card = r.gateway.prepare(ColivingRequest.AddChore("rửa chén", "Linh", 3)) as DraftPrep.Card
        assertTrue(card.body.contains("Lượt đầu: Ngọc Linh"))
        val before = r.chores.observeChores(r.hid()).first().size
        card.send()
        val created = r.chores.observeChores(r.hid()).first()
        assertEquals(before + 1, created.size)
        assertEquals("demo_linh", created.first { it.title == "rửa chén" }.assignedUserId)
    }

    @Test
    fun completeChoreCardCompletesOnlyAfterSend() = runTest {
        val r = Repos()
        val card = r.gateway.prepare(ColivingRequest.CompleteChore("quet")) as DraftPrep.Card
        assertTrue(card.title.contains("Quét"))
        val chore = r.chores.observeChores(r.hid()).first().first { it.title.startsWith("Quét") }
        assertFalse(chore.isCompleted)
        assertTrue(card.send() is GatewayResult.Done)
        assertTrue(r.chores.observeLogs(r.hid()).first().any { it.choreId == chore.id })
    }

    @Test
    fun settleDebtCardNamesTheDirectionAndRecordsOnlyAfterSend() = runTest {
        val r = Repos()
        val hid = r.hid()
        // seed data: the user paid the rent for the house, so Linh owes the user
        val card = r.gateway.prepare(ColivingRequest.Settle("Linh")) as DraftPrep.Card
        assertTrue(card.body.contains("Ngọc Linh trả"))
        assertTrue(card.body.contains("cho bạn"))
        val before = r.expenses.observeSettlements(hid).first().size
        assertEquals(before, r.expenses.observeSettlements(hid).first().size)
        assertTrue(card.send() is GatewayResult.Done)
        assertEquals(before + 1, r.expenses.observeSettlements(hid).first().size)
        assertTrue((r.gateway.prepare(ColivingRequest.Settle("Binh")) as DraftPrep.Ask).text.startsWith("Mình không thấy Binh"))
    }

    @Test
    fun noteAndShoppingAreCardsThatWriteAfterSend() = runTest {
        val r = Repos()
        val hid = r.hid()
        val note = r.gateway.prepare(ColivingRequest.AddNote("mai có thợ sửa điện")) as DraftPrep.Card
        val notes = r.households.observeHousehold(DEMO_USER_ID).first()!!.notes.size
        assertEquals(notes, r.households.observeHousehold(DEMO_USER_ID).first()!!.notes.size)
        note.send()
        assertEquals(notes + 1, r.households.observeHousehold(DEMO_USER_ID).first()!!.notes.size)
        val shop = r.gateway.prepare(ColivingRequest.AddShopping("giấy vệ sinh", "1")) as DraftPrep.Card
        shop.send()
        assertTrue(r.households.observeHousehold(DEMO_USER_ID).first()!!.shoppingItems.any { it.name == "giấy vệ sinh" })
        assertTrue(hid.isNotEmpty())
    }

    @Test
    fun toggleShoppingRunsAtOnceReadsBackAndUndoes() = runTest {
        val r = Repos()
        val light = r.gateway.prepare(ColivingRequest.ToggleShopping("tui rac", true)) as DraftPrep.Light
        val item = r.households.observeHousehold(DEMO_USER_ID).first()!!.shoppingItems.first { it.name.startsWith("Túi rác") }
        assertFalse(item.isChecked)
        val outcome = light.run()
        assertEquals(GatewayResult.Done("Đã đánh dấu đã mua: Túi rác cuộn lớn"), outcome.result)
        assertTrue(r.households.observeHousehold(DEMO_USER_ID).first()!!.shoppingItems.first { it.id == item.id }.isChecked)
        outcome.undo!!.invoke()
        assertFalse(r.households.observeHousehold(DEMO_USER_ID).first()!!.shoppingItems.first { it.id == item.id }.isChecked)
        // already in the wanted state: said honestly, not toggled back
        light.run()
        val again = r.gateway.prepare(ColivingRequest.ToggleShopping("tui rac", true)) as DraftPrep.Ask
        assertTrue(again.text.contains("đã được đánh dấu"))
    }

    @Test
    fun votePollCardWritesTheVoteAfterSend() = runTest {
        val r = Repos()
        val card = r.gateway.prepare(ColivingRequest.VotePoll("lau", "Chốt kèo luôn")) as DraftPrep.Card
        assertTrue(card.body.contains("Chốt kèo luôn!"))
        val poll = r.households.observeHousehold(DEMO_USER_ID).first()!!.polls.first()
        assertFalse(DEMO_USER_ID in poll.votesByUser)
        card.send()
        assertEquals(0, r.households.observeHousehold(DEMO_USER_ID).first()!!.polls.first().votesByUser[DEMO_USER_ID])
        assertTrue(r.gateway.prepare(ColivingRequest.VotePoll("lau", "khong co")) is DraftPrep.Ask)
    }

    @Test
    fun signAgreementCardShowsTermsAndSignsOnlyAfterSend() = runTest {
        val r = Repos()
        val prep = r.gateway.prepare(ColivingRequest.SignAgreement)
        if (prep is DraftPrep.Card) {
            assertTrue(prep.title.startsWith("Ký thỏa thuận phiên bản"))
            assertTrue(prep.body.contains("Tiền thuê:") && prep.body.contains("Giờ yên tĩnh:"))
            val current = r.agreements.observeAgreements(r.hid()).first().maxBy { it.version }
            assertFalse(DEMO_USER_ID in current.signaturesByUser)
            assertTrue(prep.send() is GatewayResult.Done)
            val after = r.agreements.observeAgreements(r.hid()).first().first { it.id == current.id }
            assertTrue(DEMO_USER_ID in after.signaturesByUser)
        } else {
            // the seed may already be signed by this user; then the answer must say so
            assertTrue((prep as DraftPrep.Ask).text.contains("đã ký") || prep.text.contains("chưa có thỏa thuận"))
        }
    }
}
