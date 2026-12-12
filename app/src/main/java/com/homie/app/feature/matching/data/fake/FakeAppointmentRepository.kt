package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Appointment
import com.homie.app.feature.matching.data.AppointmentItem
import com.homie.app.feature.matching.data.AppointmentRepository
import com.homie.app.feature.matching.data.AppointmentStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory appointments. Seed for `demo_me`: a pending one to confirm (as host), a confirmed
 * one to complete (as guest) and a completed one with an outcome note.
 */
@Singleton
class FakeAppointmentRepository internal constructor(private val clock: () -> Long) : AppointmentRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private val state = MutableStateFlow(seed())

    override fun appointments(userId: String): Flow<List<AppointmentItem>> = state.map { list ->
        list.filter { userId == it.hostUserId || userId == it.guestUserId }
            .sortedBy { it.scheduledAt }
            .map { appointment ->
                val otherId = if (appointment.hostUserId == userId) appointment.guestUserId else appointment.hostUserId
                AppointmentItem(appointment, FakeDataset.userById(otherId))
            }
    }

    override suspend fun create(
        userId: String,
        otherUserId: String,
        scheduledAt: Long,
        location: String,
        note: String
    ): AppResult<Appointment> {
        if (otherUserId == userId || FakeDataset.userById(otherUserId) == null) {
            return AppResult.Error("Người tham gia không hợp lệ")
        }
        if (location.isBlank()) return AppResult.Error("Vui lòng nhập địa điểm")
        if (scheduledAt <= clock()) return AppResult.Error("Thời gian hẹn phải ở tương lai")
        val appointment = Appointment(
            id = UUID.randomUUID().toString(),
            hostUserId = otherUserId,
            guestUserId = userId,
            scheduledAt = scheduledAt,
            location = location.trim(),
            note = note.trim(),
            status = AppointmentStatus.PENDING
        )
        state.update { it + appointment }
        return AppResult.Success(appointment)
    }

    override suspend fun confirm(userId: String, appointmentId: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            when {
                appointment.hostUserId != userId -> AppResult.Error("Chỉ người nhận lời hẹn mới xác nhận được")
                appointment.status != AppointmentStatus.PENDING -> AppResult.Error("Lịch hẹn không ở trạng thái chờ")
                else -> AppResult.Success(appointment.copy(status = AppointmentStatus.CONFIRMED))
            }
        }

    override suspend fun cancel(userId: String, appointmentId: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            if (appointment.status != AppointmentStatus.PENDING && appointment.status != AppointmentStatus.CONFIRMED) {
                AppResult.Error("Không thể huỷ lịch hẹn này")
            } else {
                AppResult.Success(appointment.copy(status = AppointmentStatus.CANCELLED))
            }
        }

    override suspend fun complete(userId: String, appointmentId: String, outcomeNote: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            when {
                appointment.status != AppointmentStatus.CONFIRMED -> AppResult.Error("Chỉ lịch đã xác nhận mới hoàn tất được")
                outcomeNote.isBlank() -> AppResult.Error("Vui lòng nhập ghi chú kết quả")
                else -> AppResult.Success(
                    appointment.copy(status = AppointmentStatus.COMPLETED, outcomeNote = outcomeNote.trim())
                )
            }
        }

    private fun change(
        appointmentId: String,
        userId: String,
        transform: (Appointment) -> AppResult<Appointment>
    ): AppResult<Unit> {
        val appointment = state.value.firstOrNull {
            it.id == appointmentId && (userId == it.hostUserId || userId == it.guestUserId)
        } ?: return AppResult.Error("Không tìm thấy lịch hẹn")
        return when (val result = transform(appointment)) {
            is AppResult.Success -> {
                state.update { list -> list.map { if (it.id == appointmentId) result.data else it } }
                AppResult.Success(Unit)
            }
            is AppResult.Error -> result
            AppResult.Loading -> AppResult.Loading
        }
    }

    private fun seed(): List<Appointment> {
        val now = clock()
        val day = 24 * 60 * 60_000L
        return listOf(
            Appointment(
                id = "seed_appt_pending",
                hostUserId = DEMO_USER_ID,
                guestUserId = "demo_linh",
                scheduledAt = now + 2 * day,
                location = "Chung cư Sunrise, Quận 7",
                note = "Xem phòng 2 người, mang theo CCCD.",
                status = AppointmentStatus.PENDING
            ),
            Appointment(
                id = "seed_appt_confirmed",
                hostUserId = "demo_huy",
                guestUserId = DEMO_USER_ID,
                scheduledAt = now + day,
                location = "Nhà trọ Hẻm 12 Nguyễn Văn Cừ, Quận 5",
                status = AppointmentStatus.CONFIRMED
            ),
            Appointment(
                id = "seed_appt_done",
                hostUserId = DEMO_USER_ID,
                guestUserId = "demo_trang",
                scheduledAt = now - 3 * day,
                location = "KTX Thủ Đức",
                status = AppointmentStatus.COMPLETED,
                outcomeNote = "Phòng sạch, giá hợp lý, đã đặt cọc."
            )
        )
    }
}
