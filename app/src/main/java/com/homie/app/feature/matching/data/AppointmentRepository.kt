package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Appointment
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

/** Values of `Appointment.status` used by this module. */
object AppointmentStatus {
    const val PENDING = "pending"
    const val CONFIRMED = "confirmed"
    const val COMPLETED = "completed"
    const val CANCELLED = "cancelled"
}

data class AppointmentItem(val appointment: Appointment, val otherUser: User?)

/**
 * Viewing appointments. The user who creates one is the guest, the other participant is the host
 * and is the one who can confirm it.
 */
interface AppointmentRepository {
    /** Appointments where [userId] is host or guest, earliest first. */
    fun appointments(userId: String): Flow<List<AppointmentItem>>

    /** Creates a pending appointment with [otherUserId]; [scheduledAt] must be in the future. */
    suspend fun create(
        userId: String,
        otherUserId: String,
        scheduledAt: Long,
        location: String,
        note: String
    ): AppResult<Appointment>

    /** Only the host can confirm, and only a pending appointment. */
    suspend fun confirm(userId: String, appointmentId: String): AppResult<Unit>

    /** Either participant can cancel a pending or confirmed appointment. */
    suspend fun cancel(userId: String, appointmentId: String): AppResult<Unit>

    /** Completes a confirmed appointment; [outcomeNote] must not be blank. */
    suspend fun complete(userId: String, appointmentId: String, outcomeNote: String): AppResult<Unit>
}
