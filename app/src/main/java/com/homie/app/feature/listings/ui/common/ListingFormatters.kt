package com.homie.app.feature.listings.ui.common

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.data.session.SessionState
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

internal const val NOT_SIGNED_IN_MESSAGE = "Bạn chưa đăng nhập"

internal fun SessionRepository.userIdFlow(): Flow<String?> =
    state.map { (it as? SessionState.SignedIn)?.uid }.distinctUntilChanged()

object ListingFormatters {

    fun formatVndPerMonth(amountVnd: Long): String =
        if (amountVnd <= 0L) "Thỏa thuận" else "${formatVndCompact(amountVnd)}/tháng"

    fun formatVndCompact(amountVnd: Long): String {
        if (amountVnd <= 0L) return "Thỏa thuận"
        return when {
            amountVnd >= 1_000_000L -> {
                val tenths = (amountVnd / 100_000.0).roundToLong()
                if (tenths % 10L == 0L) {
                    "${tenths / 10L} tr"
                } else {
                    "${tenths / 10L}.${tenths % 10L} tr"
                }
            }
            amountVnd >= 1_000L -> "${amountVnd / 1_000L} k"
            else -> "$amountVnd đ"
        }
    }

    fun formatMarkerPrice(amountVnd: Long): String {
        if (amountVnd <= 0L) return "?"
        return when {
            amountVnd >= 1_000_000L -> {
                val tenths = (amountVnd / 100_000.0).roundToLong()
                if (tenths % 10L == 0L) "${tenths / 10L}tr" else "${tenths / 10L}.${tenths % 10L}tr"
            }
            amountVnd >= 1_000L -> "${amountVnd / 1_000L}k"
            else -> "${amountVnd}đ"
        }
    }

    fun formatDistanceAndTime(distanceKm: Double?, estimatedMinutes: Int?): String? {
        if (distanceKm == null) return null
        val distText = String.format(Locale.US, "%.1f km", distanceKm)
        return if (estimatedMinutes != null) "$distText • ~$estimatedMinutes phút" else distText
    }

    fun formatTypeLabel(type: String): String = when (type) {
        ListingType.HAS_ROOM -> "Có phòng"
        ListingType.SEEKING_ROOM -> "Tìm phòng"
        else -> "Tin đăng"
    }

    fun formatGenderPreference(gender: String): String = when (gender) {
        "male" -> "Nam"
        "female" -> "Nữ"
        else -> "Không yêu cầu"
    }

    fun formatStatusLabel(status: String): String = when (status) {
        ListingStatus.ACTIVE -> "Đang hiển thị"
        ListingStatus.DRAFT -> "Nháp"
        ListingStatus.HIDDEN -> "Đã ẩn"
        ListingStatus.MATCHED -> "Đã tìm được"
        else -> status
    }

    fun formatReportStatusLabel(status: String): String = when (status) {
        "open" -> "Đã tiếp nhận"
        "reviewing" -> "Đang xử lý"
        "resolved" -> "Đã xử lý"
        "dismissed" -> "Đã đóng"
        else -> status
    }

    fun formatDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))
        return formatter.format(Date(epochMillis))
    }
}
