package com.homie.app.feature.coliving.domain

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import com.homie.app.feature.coliving.data.Settlement
import com.homie.app.feature.coliving.data.SplitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseSplitterTest {

    private val members = listOf("u1", "u2", "u3")

    @Test
    fun equalSplit_distributesRemainderToFirstMembers() {
        val result = ExpenseSplitter.calculateShares(100L, SplitType.EQUAL, members)
        assertTrue(result is AppResult.Success)
        val shares = (result as AppResult.Success).data
        assertEquals(mapOf("u1" to 34L, "u2" to 33L, "u3" to 33L), shares)
        assertEquals(100L, shares.values.sum())
    }

    @Test
    fun ratioSplit_sumsExactlyToTotal() {
        val result = ExpenseSplitter.calculateShares(
            amountVnd = 1_000_000L,
            splitType = SplitType.RATIO,
            memberIds = members,
            ratios = mapOf("u1" to 2.0, "u2" to 1.0, "u3" to 1.0)
        )
        assertTrue(result is AppResult.Success)
        val shares = (result as AppResult.Success).data
        assertEquals(mapOf("u1" to 500_000L, "u2" to 250_000L, "u3" to 250_000L), shares)
    }

    @Test
    fun customSplit_rejectsMismatchedTotal() {
        val result = ExpenseSplitter.calculateShares(
            amountVnd = 500_000L,
            splitType = SplitType.CUSTOM,
            memberIds = members,
            customShares = mapOf("u1" to 200_000L, "u2" to 200_000L, "u3" to 50_000L)
        )
        assertTrue(result is AppResult.Error)
    }

    @Test
    fun computeAndSimplifyDebts_reducesMultiMemberTransfers() {
        val expenses = listOf(
            SharedExpense(
                id = "e1",
                amountVnd = 900_000L,
                paidByUserId = "u1",
                sharesByUser = mapOf("u1" to 300_000L, "u2" to 300_000L, "u3" to 300_000L)
            ),
            SharedExpense(
                id = "e2",
                amountVnd = 300_000L,
                paidByUserId = "u2",
                sharesByUser = mapOf("u1" to 100_000L, "u2" to 100_000L, "u3" to 100_000L)
            )
        )
        // Net: u1 = +500k, u2 = -100k, u3 = -400k
        val balances = ExpenseSplitter.computeNetBalances(expenses, emptyList())
        assertEquals(mapOf("u1" to 500_000L, "u2" to -100_000L, "u3" to -400_000L), balances)

        val transfers = ExpenseSplitter.simplifyDebts(balances)
        assertEquals(
            listOf(
                DebtTransfer("u3", "u1", 400_000L),
                DebtTransfer("u2", "u1", 100_000L)
            ),
            transfers
        )

        // After u3 settles 400k, only u2 -> u1 100k remains
        val afterSettle = ExpenseSplitter.computeNetBalances(
            expenses,
            listOf(Settlement(id = "s1", fromUserId = "u3", toUserId = "u1", amountVnd = 400_000L))
        )
        assertEquals(listOf(DebtTransfer("u2", "u1", 100_000L)), ExpenseSplitter.simplifyDebts(afterSettle))
    }
}
