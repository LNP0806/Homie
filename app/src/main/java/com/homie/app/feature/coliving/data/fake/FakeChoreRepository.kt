package com.homie.app.feature.coliving.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Chore
import com.homie.app.feature.coliving.data.ChoreLog
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.domain.ChoreRotator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeChoreRepository @Inject constructor() : ChoreRepository {

    private val seq = AtomicInteger(100)
    private val now = System.currentTimeMillis()
    private val dayMs = 86_400_000L

    private val defaultRotation = listOf(DEMO_USER_ID, "demo_linh", "demo_trang")

    private val chores = MutableStateFlow(
        listOf(
            Chore(
                id = "chore_1",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Quét & lau sàn phòng chung",
                assignedUserId = DEMO_USER_ID,
                rotationOrder = defaultRotation,
                dayOfWeek = 1,
                isCompleted = false,
                updatedAt = now - 2L * dayMs
            ),
            Chore(
                id = "chore_2",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Đổ rác & thay túi rác",
                assignedUserId = "demo_linh",
                rotationOrder = defaultRotation,
                dayOfWeek = 3,
                isCompleted = false,
                updatedAt = now - 1L * dayMs
            ),
            Chore(
                id = "chore_3",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Cọ rửa nhà vệ sinh",
                assignedUserId = "demo_trang",
                rotationOrder = defaultRotation,
                dayOfWeek = 6,
                isCompleted = false,
                updatedAt = now - 1L * dayMs
            ),
            Chore(
                id = "chore_4",
                householdId = DEMO_HOUSEHOLD_ID,
                title = "Vệ sinh tủ lạnh & khu bếp",
                assignedUserId = DEMO_USER_ID,
                rotationOrder = defaultRotation,
                dayOfWeek = 7,
                isCompleted = false,
                updatedAt = now - 3L * dayMs
            )
        )
    )

    private val logs = MutableStateFlow(
        listOf(
            ChoreLog(
                id = "log_1",
                householdId = DEMO_HOUSEHOLD_ID,
                choreId = "chore_1",
                choreTitle = "Quét & lau sàn phòng chung",
                completedByUserId = "demo_linh",
                completedAt = now - 4L * dayMs
            ),
            ChoreLog(
                id = "log_2",
                householdId = DEMO_HOUSEHOLD_ID,
                choreId = "chore_2",
                choreTitle = "Đổ rác & thay túi rác",
                completedByUserId = DEMO_USER_ID,
                completedAt = now - 3L * dayMs
            ),
            ChoreLog(
                id = "log_3",
                householdId = DEMO_HOUSEHOLD_ID,
                choreId = "chore_3",
                choreTitle = "Cọ rửa nhà vệ sinh",
                completedByUserId = "demo_linh",
                completedAt = now - 2L * dayMs
            ),
            ChoreLog(
                id = "log_4",
                householdId = DEMO_HOUSEHOLD_ID,
                choreId = "chore_2",
                choreTitle = "Đổ rác & thay túi rác",
                completedByUserId = "demo_trang",
                completedAt = now - 1L * dayMs
            )
        )
    )

    override fun observeChores(householdId: String): Flow<List<Chore>> =
        chores.map { list ->
            list.filter { it.householdId == householdId }.sortedWith(compareBy<Chore> { it.dayOfWeek }.thenBy { it.title })
        }

    override fun observeLogs(householdId: String): Flow<List<ChoreLog>> =
        logs.map { list ->
            list.filter { it.householdId == householdId }.sortedByDescending { it.completedAt }
        }

    override suspend fun createChore(
        householdId: String,
        title: String,
        dayOfWeek: Int,
        rotationOrder: List<String>
    ): AppResult<Chore> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return AppResult.Error("Tên việc nhà không được để trống")
        if (dayOfWeek !in 1..7) return AppResult.Error("Ngày trong tuần phải từ Thứ 2 (1) đến Chủ nhật (7)")
        val order = rotationOrder.distinct()
        if (order.isEmpty()) return AppResult.Error("Cần chọn ít nhất 1 thành viên luân phiên")

        val created = Chore(
            id = "chore_${seq.incrementAndGet()}",
            householdId = householdId,
            title = cleanTitle,
            assignedUserId = order.first(),
            rotationOrder = order,
            dayOfWeek = dayOfWeek,
            isCompleted = false,
            updatedAt = System.currentTimeMillis()
        )
        chores.update { it + created }
        return AppResult.Success(created)
    }

    override suspend fun deleteChore(householdId: String, choreId: String): AppResult<Unit> {
        chores.update { list -> list.filterNot { it.id == choreId && it.householdId == householdId } }
        return AppResult.Success(Unit)
    }

    override suspend fun completeChore(
        householdId: String,
        choreId: String,
        completedByUserId: String,
        proofImageUrl: String?
    ): AppResult<Chore> {
        val existing = chores.value.firstOrNull { it.id == choreId && it.householdId == householdId }
            ?: return AppResult.Error("Không tìm thấy việc nhà")

        val timestamp = System.currentTimeMillis()
        val nextUser = ChoreRotator.nextAssignee(existing.assignedUserId, existing.rotationOrder)
        val updated = existing.copy(
            assignedUserId = nextUser,
            isCompleted = false,
            proofImageUrl = proofImageUrl,
            updatedAt = timestamp
        )
        val log = ChoreLog(
            id = "log_${seq.incrementAndGet()}",
            householdId = householdId,
            choreId = existing.id,
            choreTitle = existing.title,
            completedByUserId = completedByUserId,
            proofImageUrl = proofImageUrl,
            completedAt = timestamp
        )

        chores.update { list -> list.map { if (it.id == choreId) updated else it } }
        logs.update { listOf(log) + it }
        return AppResult.Success(updated)
    }
}
