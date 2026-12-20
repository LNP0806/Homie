package com.homie.app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.ModerationAction
import com.homie.app.feature.identity.data.IdentityProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdminModerationViewModel @Inject constructor(
    private val session: SessionRepository,
    private val profileRepository: IdentityProfileRepository,
    private val repository: AdminModerationRepository
) : ViewModel() {

    private data class Local(
        val selectedTab: ModerationTab = ModerationTab.KYC,
        val onlyPendingKyc: Boolean = false,
        val onlyOpenReports: Boolean = false,
        val isSubmitting: Boolean = false,
        val rejectingVerification: VerificationRequest? = null,
        val resolvingReport: Report? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)
    private var inFlight = false
    private var authorizedAdminId: String? = null

    val uiState: StateFlow<AdminModerationUiState> =
        reload.flatMapLatest {
            observeAdminAccess(session, profileRepository).flatMapLatest { access ->
                when (access) {
                    AdminAccess.SignedOut -> {
                        authorizedAdminId = null
                        flowOf(AdminModerationUiState(isLoading = false, errorMessage = ADMIN_SIGNED_OUT_MESSAGE))
                    }
                    AdminAccess.Forbidden -> {
                        authorizedAdminId = null
                        flowOf(AdminModerationUiState(isLoading = false, errorMessage = ADMIN_FORBIDDEN_MESSAGE))
                    }
                    is AdminAccess.Allowed -> {
                        authorizedAdminId = access.adminUid
                        combine(
                            repository.observeVerifications(),
                            repository.observeReports(),
                            local
                        ) { verifications, reports, l ->
                            AdminModerationUiState(
                                isLoading = false,
                                isSubmitting = l.isSubmitting,
                                selectedTab = l.selectedTab,
                                onlyPendingKyc = l.onlyPendingKyc,
                                onlyOpenReports = l.onlyOpenReports,
                                verifications = verifications,
                                reports = reports,
                                rejectingVerification = l.rejectingVerification,
                                resolvingReport = l.resolvingReport,
                                userMessage = l.userMessage
                            )
                        }.catch {
                            emit(
                                AdminModerationUiState(
                                    isLoading = false,
                                    errorMessage = it.message ?: "Không tải được hàng đợi kiểm duyệt"
                                )
                            )
                        }
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminModerationUiState())

    fun selectTab(tab: ModerationTab) = local.update { it.copy(selectedTab = tab) }

    fun setOnlyPendingKyc(onlyPending: Boolean) = local.update { it.copy(onlyPendingKyc = onlyPending) }

    fun setOnlyOpenReports(onlyOpen: Boolean) = local.update { it.copy(onlyOpenReports = onlyOpen) }

    fun openRejectDialog(request: VerificationRequest) = local.update { it.copy(rejectingVerification = request) }

    fun dismissRejectDialog() = local.update { it.copy(rejectingVerification = null) }

    fun openResolveDialog(report: Report) = local.update { it.copy(resolvingReport = report) }

    fun dismissResolveDialog() = local.update { it.copy(resolvingReport = null) }

    fun approveKyc(verificationId: String) {
        val adminId = requireAdminId() ?: return
        if (inFlight) return
        inFlight = true
        local.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = repository.approveVerification(verificationId, adminId)) {
                    is AppResult.Success -> local.update { it.copy(userMessage = "Đã duyệt KYC và gửi thông báo") }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
                local.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun rejectKyc(verificationId: String, reason: String) {
        val adminId = requireAdminId() ?: return
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            local.update { it.copy(userMessage = "Vui lòng nhập lý do từ chối") }
            return
        }
        if (inFlight) return
        inFlight = true
        local.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = repository.rejectVerification(verificationId, adminId, cleanReason)) {
                    is AppResult.Success -> local.update {
                        it.copy(rejectingVerification = null, userMessage = "Đã từ chối KYC kèm lý do")
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
                local.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun resolveReport(reportId: String, action: ModerationAction, note: String) {
        val adminId = requireAdminId() ?: return
        if (inFlight) return
        inFlight = true
        local.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = repository.resolveReport(reportId, action, note, adminId)) {
                    is AppResult.Success -> local.update {
                        it.copy(resolvingReport = null, userMessage = "Đã xử lý báo cáo: ${action.label}")
                    }
                    is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                    AppResult.Loading -> Unit
                }
            } finally {
                inFlight = false
                local.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun requireAdminId(): String? {
        val uid = authorizedAdminId ?: session.currentUserIdOrNull()
        if (uid == null || authorizedAdminId == null) {
            local.update { it.copy(userMessage = ADMIN_FORBIDDEN_MESSAGE) }
            return null
        }
        return uid
    }
}
