package com.homie.app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Report
import com.homie.app.core.model.VerificationRequest
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.ModerationAction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdminModerationViewModel @Inject constructor(
    private val session: SessionRepository,
    private val repository: AdminModerationRepository
) : ViewModel() {

    private data class Local(
        val selectedTab: ModerationTab = ModerationTab.KYC,
        val rejectingVerification: VerificationRequest? = null,
        val resolvingReport: Report? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AdminModerationUiState> =
        reload.flatMapLatest {
            combine(
                repository.observeVerifications(),
                repository.observeReports(),
                local
            ) { verifications, reports, l ->
                AdminModerationUiState(
                    isLoading = false,
                    selectedTab = l.selectedTab,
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
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminModerationUiState())

    fun selectTab(tab: ModerationTab) = local.update { it.copy(selectedTab = tab) }

    fun openRejectDialog(request: VerificationRequest) = local.update { it.copy(rejectingVerification = request) }

    fun dismissRejectDialog() = local.update { it.copy(rejectingVerification = null) }

    fun openResolveDialog(report: Report) = local.update { it.copy(resolvingReport = report) }

    fun dismissResolveDialog() = local.update { it.copy(resolvingReport = null) }

    fun approveKyc(verificationId: String) {
        val adminId = session.currentUserIdOrNull() ?: "admin"
        viewModelScope.launch {
            when (val res = repository.approveVerification(verificationId, adminId)) {
                is AppResult.Success -> local.update { it.copy(userMessage = "Đã duyệt KYC và gửi thông báo") }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun rejectKyc(verificationId: String, reason: String) {
        val adminId = session.currentUserIdOrNull() ?: "admin"
        viewModelScope.launch {
            when (val res = repository.rejectVerification(verificationId, adminId, reason)) {
                is AppResult.Success -> local.update {
                    it.copy(rejectingVerification = null, userMessage = "Đã từ chối KYC kèm lý do")
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun resolveReport(reportId: String, action: ModerationAction, note: String) {
        val adminId = session.currentUserIdOrNull() ?: "admin"
        viewModelScope.launch {
            when (val res = repository.resolveReport(reportId, action, note, adminId)) {
                is AppResult.Success -> local.update {
                    it.copy(resolvingReport = null, userMessage = "Đã xử lý báo cáo: ${action.label}")
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}
