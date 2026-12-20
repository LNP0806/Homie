package com.homie.app.feature.coliving.domain

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import com.homie.app.feature.coliving.data.Settlement
import com.homie.app.feature.coliving.data.SplitType
import kotlin.math.floor
import kotlin.math.min

data class DebtTransfer(
    val fromUserId: String,
    val toUserId: String,
    val amountVnd: Long
)

/**
 * Pure domain logic for splitting shared household expenses and simplifying member debts.
 */
object ExpenseSplitter {

    /**
     * Computes each member's share in VND so that the sum of shares equals [amountVnd] exactly.
     *
     * - [SplitType.EQUAL]: splits evenly; remainder (+1 VND each) goes to the first members in [memberIds].
     * - [SplitType.RATIO]: splits proportionally by positive weights in [ratios]; rounding delta adjusts the largest weight.
     * - [SplitType.CUSTOM]: validates that [customShares] are non-negative and sum to [amountVnd].
     */
    fun calculateShares(
        amountVnd: Long,
        splitType: String,
        memberIds: List<String>,
        ratios: Map<String, Double> = emptyMap(),
        customShares: Map<String, Long> = emptyMap()
    ): AppResult<Map<String, Long>> {
        if (amountVnd <= 0L) {
            return AppResult.Error("Số tiền phải lớn hơn 0")
        }
        val members = memberIds.distinct()
        if (members.isEmpty()) {
            return AppResult.Error("Cần ít nhất 1 thành viên để chia chi phí")
        }

        return when (splitType) {
            SplitType.EQUAL -> {
                val base = amountVnd / members.size
                val remainder = (amountVnd % members.size).toInt()
                val shares = members.mapIndexed { index, uid ->
                    uid to (base + if (index < remainder) 1L else 0L)
                }.toMap()
                AppResult.Success(shares)
            }

            SplitType.RATIO -> {
                val weights = members.associateWith { ratios[it] ?: 0.0 }
                if (weights.values.any { !it.isFinite() }) {
                    return AppResult.Error("Tỉ lệ chia không hợp lệ")
                }
                if (weights.values.any { it < 0.0 }) {
                    return AppResult.Error("Tỉ lệ chia không được âm")
                }
                val totalWeight = weights.values.sum()
                if (!totalWeight.isFinite() || totalWeight <= 0.0) {
                    return AppResult.Error("Tổng tỉ lệ chia phải lớn hơn 0")
                }
                // Largest Remainder Method guarantees non-negative shares summing strictly to amountVnd.
                data class Allocation(val uid: String, val index: Int, val weight: Double, val floorShare: Long, val remainder: Double)
                val allocations = members.mapIndexed { index, uid ->
                    val w = weights.getValue(uid)
                    val exact = (amountVnd.toDouble() * w) / totalWeight
                    val floored = floor(exact).toLong().coerceAtLeast(0L)
                    Allocation(uid, index, w, floored, exact - floored)
                }
                val shares = allocations.associate { it.uid to it.floorShare }.toMutableMap()
                val diff = (amountVnd - shares.values.sum()).coerceAtLeast(0L)
                if (diff > 0L) {
                    val ordered = allocations.sortedWith(
                        compareByDescending<Allocation> { it.remainder }
                            .thenByDescending { it.weight }
                            .thenBy { it.index }
                    )
                    var left = diff
                    var i = 0
                    while (left > 0L) {
                        val target = ordered[i % ordered.size].uid
                        shares[target] = shares.getValue(target) + 1L
                        left--
                        i++
                    }
                }
                AppResult.Success(shares)
            }

            SplitType.CUSTOM -> {
                val shares = members.associateWith { customShares[it] ?: 0L }
                if (shares.values.any { it < 0L }) {
                    return AppResult.Error("Số tiền chia không được âm")
                }
                val total = shares.values.sum()
                if (total != amountVnd) {
                    return AppResult.Error("Tổng tiền chia ($total) chưa khớp số tiền khoản chi ($amountVnd)")
                }
                AppResult.Success(shares)
            }

            else -> AppResult.Error("Kiểu chia chi phí không hợp lệ")
        }
    }

    /**
     * Computes net balance per user in VND:
     * positive = owed money (creditor), negative = owes money (debtor).
     */
    fun computeNetBalances(
        expenses: List<SharedExpense>,
        settlements: List<Settlement>
    ): Map<String, Long> {
        val balances = mutableMapOf<String, Long>()

        expenses.filterNot { it.isSettled }.forEach { expense ->
            balances[expense.paidByUserId] = (balances[expense.paidByUserId] ?: 0L) + expense.amountVnd
            expense.sharesByUser.forEach { (uid, share) ->
                balances[uid] = (balances[uid] ?: 0L) - share
            }
        }

        settlements.forEach { s ->
            balances[s.fromUserId] = (balances[s.fromUserId] ?: 0L) + s.amountVnd
            balances[s.toUserId] = (balances[s.toUserId] ?: 0L) - s.amountVnd
        }

        return balances.filterValues { it != 0L }
    }

    /**
     * Greedy minimum-transfer debt simplification ("ai nợ ai").
     */
    fun simplifyDebts(netBalances: Map<String, Long>): List<DebtTransfer> {
        val debtors = netBalances
            .filterValues { it < 0L }
            .map { (uid, amount) -> uid to -amount }
            .sortedByDescending { it.second }
            .toMutableList()

        val creditors = netBalances
            .filterValues { it > 0L }
            .map { (uid, amount) -> uid to amount }
            .sortedByDescending { it.second }
            .toMutableList()

        val transfers = mutableListOf<DebtTransfer>()
        var dIdx = 0
        var cIdx = 0

        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (debtorId, debt) = debtors[dIdx]
            val (creditorId, credit) = creditors[cIdx]
            val pay = min(debt, credit)
            if (pay > 0L) {
                transfers += DebtTransfer(
                    fromUserId = debtorId,
                    toUserId = creditorId,
                    amountVnd = pay
                )
            }
            val remDebt = debt - pay
            val remCredit = credit - pay
            if (remDebt == 0L) dIdx++ else debtors[dIdx] = debtorId to remDebt
            if (remCredit == 0L) cIdx++ else creditors[cIdx] = creditorId to remCredit
        }

        return transfers
    }
}
