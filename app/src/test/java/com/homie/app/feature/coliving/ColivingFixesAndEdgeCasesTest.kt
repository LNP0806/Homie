package com.homie.app.feature.coliving

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.coliving.data.SplitType
import com.homie.app.feature.coliving.data.fake.FakeChoreRepository
import com.homie.app.feature.coliving.data.fake.FakeHouseholdRepository
import com.homie.app.feature.coliving.domain.ExpenseSplitter
import com.homie.app.feature.coliving.ui.ChoresViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColivingFixesAndEdgeCasesTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun expenseSplitter_rejectsNanAndInfinityRatios() {
        val nanRes = ExpenseSplitter.calculateShares(
            amountVnd = 100_000L,
            splitType = SplitType.RATIO,
            memberIds = listOf("a", "b"),
            ratios = mapOf("a" to Double.NaN, "b" to 1.0)
        )
        assertTrue(nanRes is AppResult.Error)

        val infRes = ExpenseSplitter.calculateShares(
            amountVnd = 100_000L,
            splitType = SplitType.RATIO,
            memberIds = listOf("a", "b"),
            ratios = mapOf("a" to Double.POSITIVE_INFINITY, "b" to 1.0)
        )
        assertTrue(infRes is AppResult.Error)
    }

    @Test
    fun expenseSplitter_largestRemainderPreservesExactSumAndNonNegativeShares() {
        // Previously 2L split 1:1:1:1 could produce negative share via rounding delta!
        val res2 = ExpenseSplitter.calculateShares(
            amountVnd = 2L,
            splitType = SplitType.RATIO,
            memberIds = listOf("a", "b", "c", "d"),
            ratios = mapOf("a" to 1.0, "b" to 1.0, "c" to 1.0, "d" to 1.0)
        )
        assertTrue(res2 is AppResult.Success)
        val shares2 = (res2 as AppResult.Success).data
        assertEquals(2L, shares2.values.sum())
        assertTrue(shares2.values.all { it >= 0L })

        val res1 = ExpenseSplitter.calculateShares(
            amountVnd = 1L,
            splitType = SplitType.RATIO,
            memberIds = listOf("a", "b", "c"),
            ratios = mapOf("a" to 1.0, "b" to 1.0, "c" to 1.0)
        )
        assertTrue(res1 is AppResult.Success)
        val shares1 = (res1 as AppResult.Success).data
        assertEquals(1L, shares1.values.sum())
        assertTrue(shares1.values.all { it >= 0L })

        val res100 = ExpenseSplitter.calculateShares(
            amountVnd = 100L,
            splitType = SplitType.RATIO,
            memberIds = listOf("a", "b", "c"),
            ratios = mapOf("a" to 1.0, "b" to 1.0, "c" to 1.0)
        )
        val shares100 = (res100 as AppResult.Success).data
        assertEquals(100L, shares100.values.sum())
        assertEquals(34L, shares100["a"])
        assertEquals(33L, shares100["b"])
        assertEquals(33L, shares100["c"])
    }

    @Test
    fun choresViewModel_completingOtherMembersChoreCreditsCurrentUser() = runTest {
        val vm = ChoresViewModel(
            session = DemoSessionRepository(),
            householdRepository = FakeHouseholdRepository(),
            choreRepository = FakeChoreRepository()
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val otherMembersChore = vm.uiState.value.chores.first { it.assignedUserId != DEMO_USER_ID }
        vm.completeChore(otherMembersChore, null)

        val latestLog = vm.uiState.value.logs.first()
        assertEquals(otherMembersChore.id, latestLog.choreId)
        assertEquals(DEMO_USER_ID, latestLog.completedByUserId)
    }
}
