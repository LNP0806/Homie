package com.homie.app.feature.admin.ui

import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest

enum class ModerationTab(val label: String) {
    KYC("Duyệt KYC"),
    REPORTS("Báo cáo")
}

data class AdminModerationUiState(
    val isLoading: Boolean = true,
    val selectedTab: ModerationTab = ModerationTab.KYC,
    val verifications: List<VerificationRequest> = emptyList(),
    val reports: List<Report> = emptyList(),
    val rejectingVerification: VerificationRequest? = null,
    val resolvingReport: Report? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val pendingKycCount: Int get() = verifications.count { it.status == "pending" }
    val openReportCount: Int get() = reports.count { it.status == "open" || it.status == "reviewing" }
}
