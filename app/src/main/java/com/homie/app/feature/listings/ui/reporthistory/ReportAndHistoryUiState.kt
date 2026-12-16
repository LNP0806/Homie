package com.homie.app.feature.listings.ui

import com.homie.app.core.model.Listing
import com.homie.app.core.model.Report

enum class ReportHistoryTab { VIEW_HISTORY, REPORT_LISTING }

data class ViewHistoryItem(
    val listing: Listing,
    val viewedAt: Long
)

data class ReportAndHistoryUiState(
    val isLoading: Boolean = true,
    val selectedTab: ReportHistoryTab = ReportHistoryTab.VIEW_HISTORY,
    val historyItems: List<ViewHistoryItem> = emptyList(),
    val availableListings: List<Listing> = emptyList(),
    val selectedListingId: String = "",
    val selectedReason: String = ReportReasons.defaultReason,
    val description: String = "",
    val evidenceUris: List<String> = emptyList(),
    val myReports: List<Report> = emptyList(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val userMessage: String? = null
)

object ReportReasons {
    val items: List<String> = listOf(
        "Nghi ngờ lừa đảo / yêu cầu chuyển cọc trước",
        "Tin giả / ảnh trùng lặp",
        "Sai giá thuê hoặc thông tin phòng",
        "Nội dung phản cảm / spam"
    )
    val defaultReason: String = items.first()
}
