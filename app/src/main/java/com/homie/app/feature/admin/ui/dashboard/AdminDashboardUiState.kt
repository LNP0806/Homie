package com.homie.app.feature.admin.ui

import com.homie.app.feature.admin.data.DashboardMetrics
import com.homie.app.feature.admin.data.TimeRangeFilter

data class AdminDashboardUiState(
    val isLoading: Boolean = true,
    val selectedRange: TimeRangeFilter = TimeRangeFilter.WEEK,
    val metrics: DashboardMetrics = DashboardMetrics(),
    val userMessage: String? = null,
    val errorMessage: String? = null
)
