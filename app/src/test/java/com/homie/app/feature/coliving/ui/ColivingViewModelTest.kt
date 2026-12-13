package com.homie.app.feature.coliving.ui

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.ExpenseCategory
import com.homie.app.feature.coliving.data.SplitType
import com.homie.app.feature.coliving.data.fake.FakeAgreementRepository
import com.homie.app.feature.coliving.data.fake.FakeChoreRepository
import com.homie.app.feature.coliving.data.fake.FakeExpenseRepository
import com.homie.app.feature.coliving.data.fake.FakeHouseholdRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColivingViewModelTest {

    private val session = DemoSessionRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun householdBoard_loadsSeededRoomAndAddsRule() = runTest {
        val vm = HouseholdBoardViewModel(session, FakeHouseholdRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertFalse(vm.uiState.value.isLoading)
        assertNotNull(vm.uiState.value.household)

        vm.addRule("Khoá cửa sau 23h")
        assertTrue("Khoá cửa sau 23h" in vm.uiState.value.household!!.pinnedRules)
    }

    @Test
    fun agreement_signingLastMemberActivatesAgreement() = runTest {
        val vm = AgreementViewModel(session, FakeHouseholdRepository(), FakeAgreementRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(AgreementStatus.PENDING_SIGNATURES, vm.uiState.value.selectedAgreement!!.status)
        vm.signCurrentAgreement("0.1,0.5;0.9,0.5")
        assertEquals(AgreementStatus.ACTIVE, vm.uiState.value.selectedAgreement!!.status)
    }

    @Test
    fun splitExpenses_addsExpenseAndComputesTransfers() = runTest {
        val vm = SplitExpensesViewModel(session, FakeHouseholdRepository(), FakeExpenseRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val initialCount = vm.uiState.value.expenses.size
        vm.addExpense(
            title = "Tiền nước uống",
            category = ExpenseCategory.WATER,
            amountVnd = 90_000L,
            paidByUserId = DEMO_USER_ID,
            splitType = SplitType.EQUAL,
            ratios = emptyMap(),
            customShares = emptyMap(),
            receiptImageUrl = null
        )
        assertEquals(initialCount + 1, vm.uiState.value.expenses.size)
        assertTrue(vm.uiState.value.debtTransfers.isNotEmpty())
    }

    @Test
    fun chores_completingChoreRotatesAssigneeAndUpdatesLeaderboard() = runTest {
        val vm = ChoresViewModel(session, FakeHouseholdRepository(), FakeChoreRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val target = vm.uiState.value.chores.first { it.assignedUserId == DEMO_USER_ID }
        val logsBefore = vm.uiState.value.logs.size

        vm.completeChore(target, null)
        assertEquals(logsBefore + 1, vm.uiState.value.logs.size)
        val updated = vm.uiState.value.chores.first { it.id == target.id }
        assertEquals("demo_linh", updated.assignedUserId)
    }
}
