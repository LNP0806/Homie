package com.homie.app.feature.admin.data

import com.google.firebase.firestore.PropertyName

enum class TimeRangeFilter(val label: String, val days: Int) {
    DAY("Hôm nay", 1),
    WEEK("7 ngày", 7),
    MONTH("30 ngày", 30)
}

data class TrendPoint(
    val label: String,
    val count: Int
)

data class DistrictListingCount(
    val district: String,
    val count: Int
)

data class DashboardMetrics(
    val range: TimeRangeFilter = TimeRangeFilter.WEEK,
    val newUsers: Int = 0,
    val newListings: Int = 0,
    val totalMatches: Int = 0,
    val openReports: Int = 0,
    val pendingKyc: Int = 0,
    val verifiedUsers: Int = 0,
    val totalUsers: Int = 0,
    val activityTrend: List<TrendPoint> = emptyList(),
    val topDistricts: List<DistrictListingCount> = emptyList()
) {
    val verificationRatePercent: Int
        get() = if (totalUsers == 0) 0 else ((verifiedUsers * 100.0) / totalUsers).toInt()
}

enum class ModerationAction(val label: String) {
    HIDE_LISTING("Ẩn tin đăng"),
    WARN_USER("Gửi cảnh cáo"),
    SUSPEND_USER("Khoá tạm thời"),
    BAN_USER("Khoá vĩnh viễn"),
    DISMISS("Bỏ qua báo cáo")
}

object CategoryType {
    const val AMENITY = "amenity"
    const val DISTRICT = "district"
    const val LIFESTYLE_QUESTION = "lifestyle_question"

    val all: List<String> = listOf(AMENITY, DISTRICT, LIFESTYLE_QUESTION)
}

data class AdminCategory(
    val id: String = "",
    val type: String = CategoryType.AMENITY,
    val name: String = "",
    @get:PropertyName("isActive") @set:PropertyName("isActive") var isActive: Boolean = true
)

data class AdminAgreementTemplate(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val defaultUtilitySplitRule: String = "Chia đều theo đầu người",
    val defaultQuietHours: String = "22:30 - 06:30",
    val defaultOvernightGuestPolicy: String = "Báo trước tối thiểu 24 giờ",
    val defaultPetPolicy: String = "Không nuôi thú cưng"
)
