package com.homie.app.feature.admin.ui

import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus

enum class ModerationTab(val label: String) {
    KYC("Duyệt KYC"),
    REPORTS("Báo cáo")
}

data class AdminModerationUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val selectedTab: ModerationTab = ModerationTab.KYC,
    val onlyPendingKyc: Boolean = false,
    val onlyOpenReports: Boolean = false,
    val verifications: List<VerificationRequest> = emptyList(),
    val reports: List<Report> = emptyList(),
    val rejectingVerification: VerificationRequest? = null,
    val resolvingReport: Report? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val pendingKycCount: Int get() = verifications.count { it.status == VerificationStatus.PENDING }
    val openReportCount: Int get() = reports.count { it.status == "open" || it.status == "reviewing" }
    val visibleVerifications: List<VerificationRequest>
        get() = if (onlyPendingKyc) verifications.filter { it.status == VerificationStatus.PENDING } else verifications
    val visibleReports: List<Report>
        get() = if (onlyOpenReports) reports.filter { it.status == "open" || it.status == "reviewing" } else reports
}
