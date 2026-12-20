package com.homie.app.feature.matching.ui

import com.homie.app.core.model.User
import com.homie.app.feature.matching.data.AppointmentItem
import com.homie.app.feature.matching.data.AppointmentStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CreateAppointmentDialogState(val error: String? = null)

data class AppointmentsUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val items: List<AppointmentItem> = emptyList(),
    /** Matched users the viewer can invite to a viewing. */
    val partners: List<User> = emptyList(),
    /** Non-null while the create dialog is open. */
    val createDialog: CreateAppointmentDialogState? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Only the host (the other participant) confirms a pending appointment. */
    fun canConfirm(item: AppointmentItem): Boolean =
        item.appointment.status == AppointmentStatus.PENDING && item.appointment.hostUserId == currentUserId

    fun canCancel(item: AppointmentItem): Boolean =
        item.appointment.status == AppointmentStatus.PENDING || item.appointment.status == AppointmentStatus.CONFIRMED

    fun canComplete(item: AppointmentItem): Boolean = item.appointment.status == AppointmentStatus.CONFIRMED
}

private const val DATE_PATTERN = "dd/MM/yyyy"
private const val TIME_PATTERN = "HH:mm"
private val STRICT_DATE_REGEX = Regex("""^\d{2}/\d{2}/\d{4}$""")
private val STRICT_TIME_REGEX = Regex("""^\d{2}:\d{2}$""")

/** Parses strict "dd/MM/yyyy" + "HH:mm" in the device time zone; null when malformed or invalid. */
fun parseAppointmentTime(date: String, time: String): Long? {
    val cleanDate = date.trim()
    val cleanTime = time.trim()
    if (!STRICT_DATE_REGEX.matches(cleanDate) || !STRICT_TIME_REGEX.matches(cleanTime)) return null
    val combined = "$cleanDate $cleanTime"
    val pos = java.text.ParsePosition(0)
    val parsed = SimpleDateFormat("$DATE_PATTERN $TIME_PATTERN", Locale.US)
        .apply { isLenient = false }
        .parse(combined, pos)
    if (parsed == null || pos.index != combined.length || pos.errorIndex != -1) return null
    return parsed.time
}

fun formatAppointmentDate(millis: Long): String = SimpleDateFormat(DATE_PATTERN, Locale.US).format(Date(millis))

fun formatAppointmentTime(millis: Long): String = SimpleDateFormat(TIME_PATTERN, Locale.US).format(Date(millis))

fun formatAppointmentDateTime(millis: Long): String = "${formatAppointmentTime(millis)} ${formatAppointmentDate(millis)}"

fun statusLabelOf(status: String): String = when (status) {
    AppointmentStatus.PENDING -> "Chờ xác nhận"
    AppointmentStatus.CONFIRMED -> "Đã xác nhận"
    AppointmentStatus.COMPLETED -> "Đã hoàn tất"
    AppointmentStatus.CANCELLED -> "Đã huỷ"
    else -> status
}
