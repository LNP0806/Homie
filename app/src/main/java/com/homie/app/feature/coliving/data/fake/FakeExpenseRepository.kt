package com.homie.app.feature.coliving.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.SharedExpense
import com.homie.app.feature.coliving.data.ExpenseCategory
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.Settlement
import com.homie.app.feature.coliving.data.SplitType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeExpenseRepository @Inject constructor() : ExpenseRepository {

    private val seq = AtomicInteger(100)
    private val now = System.currentTimeMillis()
    private val dayMs = 86_400_000L

    private val expenses = MutableStateFlow(
        listOf(
            SharedExpense(
                id = "exp_1",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Tiền phòng tháng này",
                category = ExpenseCategory.RENT,
                amountVnd = 7_500_000L,
                paidByUserId = DEMO_USER_ID,
                splitType = SplitType.EQUAL,
                sharesByUser = mapOf(
                    DEMO_USER_ID to 2_500_000L,
                    "demo_linh" to 2_500_000L,
                    "demo_trang" to 2_500_000L
                ),
                isSettled = false,
                createdAt = now - 3L * dayMs
            ),
            SharedExpense(
                id = "exp_2",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Hoá đơn tiền điện",
                category = ExpenseCategory.ELECTRICITY,
                amountVnd = 660_000L,
                paidByUserId = "demo_linh",
                splitType = SplitType.EQUAL,
                sharesByUser = mapOf(
                    DEMO_USER_ID to 220_000L,
                    "demo_linh" to 220_000L,
                    "demo_trang" to 220_000L
                ),
                isSettled = false,
                createdAt = now - 2L * dayMs
            ),
            SharedExpense(
                id = "exp_3",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Internet FPT + Nước sinh hoạt",
                category = ExpenseCategory.WIFI,
                amountVnd = 390_000L,
                paidByUserId = "demo_trang",
                splitType = SplitType.EQUAL,
                sharesByUser = mapOf(
                    DEMO_USER_ID to 130_000L,
                    "demo_linh" to 130_000L,
                    "demo_trang" to 130_000L
                ),
                isSettled = false,
                createdAt = now - 1L * dayMs
            ),
            SharedExpense(
                id = "exp_4",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Mua gia vị & đồ dùng bếp",
                category = ExpenseCategory.SUPPLIES,
                amountVnd = 240_000L,
                paidByUserId = "demo_linh",
                splitType = SplitType.EQUAL,
                sharesByUser = mapOf(
                    DEMO_USER_ID to 80_000L,
                    "demo_linh" to 80_000L,
                    "demo_trang" to 80_000L
                ),
                isSettled = false,
                createdAt = now - 35L * dayMs
            )
        )
    )

    private val settlements = MutableStateFlow(
        listOf(
            Settlement(
                id = "set_1",
                householdId = DEMO_HOUSEHOLD_ID,
                fromUserId = "demo_linh",
                toUserId = DEMO_USER_ID,
                amountVnd = 1_500_000L,
                settledAt = now - 1L * dayMs
            )
        )
    )

    override fun observeExpenses(householdId: String): Flow<List<SharedExpense>> =
        expenses.map { list ->
            list.filter { it.householdId == householdId }.sortedByDescending { it.createdAt }
        }

    override fun observeSettlements(householdId: String): Flow<List<Settlement>> =
        settlements.map { list ->
            list.filter { it.householdId == householdId }.sortedByDescending { it.settledAt }
        }

    override suspend fun addExpense(
        householdId: String,
        title: String,
        category: String,
        amountVnd: Long,
        paidByUserId: String,
        splitType: String,
        sharesByUser: Map<String, Long>,
        receiptImageUrl: String?
    ): AppResult<SharedExpense> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return AppResult.Error("Tên khoản chi không được để trống")
        if (amountVnd <= 0L) return AppResult.Error("Số tiền phải lớn hơn 0")
        if (sharesByUser.values.sum() != amountVnd) {
            return AppResult.Error("Tổng số tiền chia chưa khớp số tiền khoản chi")
        }
        val created = SharedExpense(
            id = "exp_${seq.incrementAndGet()}",
            householdId = householdId,
            title = cleanTitle,
            category = category,
            amountVnd = amountVnd,
            paidByUserId = paidByUserId,
            splitType = splitType,
            sharesByUser = sharesByUser,
            receiptImageUrl = receiptImageUrl,
            isSettled = false,
            createdAt = System.currentTimeMillis()
        )
        expenses.update { listOf(created) + it }
        return AppResult.Success(created)
    }

    override suspend fun deleteExpense(householdId: String, expenseId: String): AppResult<Unit> {
        expenses.update { list -> list.filterNot { it.id == expenseId && it.householdId == householdId } }
        return AppResult.Success(Unit)
    }

    override suspend fun recordSettlement(
        householdId: String,
        fromUserId: String,
        toUserId: String,
        amountVnd: Long
    ): AppResult<Settlement> {
        if (amountVnd <= 0L) return AppResult.Error("Số tiền thanh toán phải lớn hơn 0")
        if (fromUserId == toUserId) return AppResult.Error("Người trả và người nhận phải khác nhau")
        val created = Settlement(
            id = "set_${seq.incrementAndGet()}",
            householdId = householdId,
            fromUserId = fromUserId,
            toUserId = toUserId,
            amountVnd = amountVnd,
            settledAt = System.currentTimeMillis()
        )
        settlements.update { listOf(created) + it }
        return AppResult.Success(created)
    }
}
