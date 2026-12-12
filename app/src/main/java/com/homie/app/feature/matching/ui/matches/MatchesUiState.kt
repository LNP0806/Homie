package com.homie.app.feature.matching.ui

import com.homie.app.feature.matching.data.MatchItem
import com.homie.app.feature.matching.data.MatchRequestItem

enum class MatchesTab(val label: String) {
    MATCHED("Đã ghép"),
    RECEIVED("Nhận"),
    SENT("Đã gửi")
}

data class MatchesUiState(
    val isLoading: Boolean = true,
    val selectedTab: MatchesTab = MatchesTab.MATCHED,
    val matches: List<MatchItem> = emptyList(),
    val received: List<MatchRequestItem> = emptyList(),
    val sent: List<MatchRequestItem> = emptyList(),
    val userMessage: String? = null,
    val errorMessage: String? = null
)
