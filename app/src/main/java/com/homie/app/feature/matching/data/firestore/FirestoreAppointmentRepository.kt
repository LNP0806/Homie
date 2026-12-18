package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Filter
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Appointment
import com.homie.app.feature.matching.data.AppointmentItem
import com.homie.app.feature.matching.data.AppointmentRepository
import com.homie.app.feature.matching.data.AppointmentStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Cloud Firestore appointments; the guest creates, the host confirms (enforced by firestore.rules too). */
class FirestoreAppointmentRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AppointmentRepository {

    private fun appointments() = db.collection(FirestoreCollections.APPOINTMENTS)

    override fun appointments(userId: String): Flow<List<AppointmentItem>> = flow {
        val cache = UserCache(db)
        emitAll(
            appointments()
                .where(Filter.or(Filter.equalTo("hostUserId", userId), Filter.equalTo("guestUserId", userId)))
                .asFlow<Appointment>()
                .map { found ->
                    fun otherId(a: Appointment) = if (a.hostUserId == userId) a.guestUserId else a.hostUserId
                    val others = cache.resolve(found.map(::otherId))
                    found.sortedBy { it.scheduledAt }.map { AppointmentItem(it, others[otherId(it)]) }
                }
        )
    }

    override suspend fun create(
        userId: String,
        otherUserId: String,
        scheduledAt: Long,
        location: String,
        note: String
    ): AppResult<Appointment> = cloudCall {
        if (otherUserId == userId || db.loadUsers(listOf(otherUserId))[otherUserId] == null) {
            fail("Người tham gia không hợp lệ")
        }
        if (location.isBlank()) fail("Vui lòng nhập địa điểm")
        if (scheduledAt <= clock()) fail("Thời gian hẹn phải ở tương lai")
        val ref = appointments().document()
        val appointment = Appointment(
            id = ref.id,
            hostUserId = otherUserId,
            guestUserId = userId,
            scheduledAt = scheduledAt,
            location = location.trim(),
            note = note.trim(),
            status = AppointmentStatus.PENDING
        )
        ref.set(
            mapOf(
                "id" to appointment.id,
                "listingId" to appointment.listingId,
                "hostUserId" to appointment.hostUserId,
                "guestUserId" to appointment.guestUserId,
                "scheduledAt" to appointment.scheduledAt,
                "location" to appointment.location,
                "note" to appointment.note,
                "status" to appointment.status,
                "checkedIn" to false,
                "outcomeNote" to ""
            )
        ).awaitAck()
        appointment
    }

    override suspend fun confirm(userId: String, appointmentId: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            when {
                appointment.hostUserId != userId -> fail("Chỉ người nhận lời hẹn mới xác nhận được")
                appointment.status != AppointmentStatus.PENDING -> fail("Lịch hẹn không ở trạng thái chờ")
                else -> mapOf("status" to AppointmentStatus.CONFIRMED)
            }
        }

    override suspend fun cancel(userId: String, appointmentId: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            if (appointment.status != AppointmentStatus.PENDING && appointment.status != AppointmentStatus.CONFIRMED) {
                fail("Không thể huỷ lịch hẹn này")
            }
            mapOf("status" to AppointmentStatus.CANCELLED)
        }

    override suspend fun complete(userId: String, appointmentId: String, outcomeNote: String): AppResult<Unit> =
        change(appointmentId, userId) { appointment ->
            when {
                appointment.status != AppointmentStatus.CONFIRMED -> fail("Chỉ lịch đã xác nhận mới hoàn tất được")
                outcomeNote.isBlank() -> fail("Vui lòng nhập ghi chú kết quả")
                else -> mapOf("status" to AppointmentStatus.COMPLETED, "outcomeNote" to outcomeNote.trim())
            }
        }

    /** Reads the appointment, lets [fieldsFor] validate it and return the fields to change, and writes them atomically. */
    private suspend fun change(
        appointmentId: String,
        userId: String,
        fieldsFor: (Appointment) -> Map<String, Any>
    ): AppResult<Unit> = cloudCall {
        val ref = appointments().document(appointmentId)
        db.runTransaction { tx ->
            val appointment = tx.get(ref).toObject(Appointment::class.java)
            if (appointment == null || (userId != appointment.hostUserId && userId != appointment.guestUserId)) {
                fail("Không tìm thấy lịch hẹn")
            }
            tx.update(ref, fieldsFor(appointment))
            Unit
        }.await()
    }
}
