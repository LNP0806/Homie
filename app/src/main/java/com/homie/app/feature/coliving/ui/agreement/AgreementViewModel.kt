package com.homie.app.feature.coliving.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.AgreementTemplate
import com.homie.app.feature.coliving.data.HouseholdRepository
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
class AgreementViewModel @Inject constructor(
    private val session: SessionRepository,
    private val householdRepository: HouseholdRepository,
    private val agreementRepository: AgreementRepository
) : ViewModel() {

    private data class Local(
        val selectedAgreementId: String? = null,
        val dialog: AgreementDialog? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AgreementUiState> =
        combine(session.colivingUserIdFlow(), reload) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(AgreementUiState(isLoading = false, errorMessage = COLIVING_NOT_SIGNED_IN))
                } else {
                    householdRepository.observeHousehold(uid).flatMapLatest { snapshot ->
                        if (snapshot == null) {
                            flowOf(AgreementUiState(isLoading = false, currentUserId = uid))
                        } else {
                            combine(
                                agreementRepository.observeAgreements(snapshot.household.id),
                                agreementRepository.observeTemplates(),
                                local
                            ) { agreements, templates, l ->
                                AgreementUiState(
                                    isLoading = false,
                                    currentUserId = uid,
                                    household = snapshot.household,
                                    members = snapshot.members,
                                    agreements = agreements,
                                    selectedAgreementId = l.selectedAgreementId,
                                    templates = templates,
                                    activeDialog = l.dialog,
                                    userMessage = l.userMessage
                                )
                            }
                        }
                    }.catch {
                        emit(
                            AgreementUiState(
                                isLoading = false,
                                errorMessage = it.message ?: "Không tải được thoả thuận"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgreementUiState())

    fun selectAgreement(agreementId: String) =
        local.update { it.copy(selectedAgreementId = agreementId) }

    fun openDialog(dialog: AgreementDialog) =
        local.update { it.copy(dialog = dialog) }

    fun dismissDialog() =
        local.update { it.copy(dialog = null) }

    fun createFromTemplate(template: AgreementTemplate, monthlyRentVnd: Long, depositVnd: Long) {
        val hid = uiState.value.household?.id ?: return
        viewModelScope.launch {
            when (val res = agreementRepository.createFromTemplate(hid, template, monthlyRentVnd, depositVnd)) {
                is AppResult.Success -> local.update {
                    it.copy(
                        selectedAgreementId = res.data.id,
                        dialog = null,
                        userMessage = "Đã tạo thoả thuận phiên bản v${res.data.version}"
                    )
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun updateTerms(
        monthlyRentVnd: Long,
        depositVnd: Long,
        utilitySplitRule: String,
        quietHours: String,
        overnightGuestPolicy: String,
        petPolicy: String
    ) {
        val state = uiState.value
        val hid = state.household?.id ?: return
        val agreement = state.selectedAgreement ?: return
        viewModelScope.launch {
            when (
                val res = agreementRepository.updateTerms(
                    householdId = hid,
                    agreementId = agreement.id,
                    monthlyRentVnd = monthlyRentVnd,
                    depositVnd = depositVnd,
                    utilitySplitRule = utilitySplitRule,
                    quietHours = quietHours,
                    overnightGuestPolicy = overnightGuestPolicy,
                    petPolicy = petPolicy
                )
            ) {
                is AppResult.Success -> {
                    val msg = if (res.data.version > agreement.version) {
                        "Đã tạo phiên bản v${res.data.version}. Mọi thành viên cần ký lại."
                    } else {
                        "Đã cập nhật điều khoản thoả thuận"
                    }
                    local.update {
                        it.copy(
                            selectedAgreementId = res.data.id,
                            dialog = null,
                            userMessage = msg
                        )
                    }
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun signCurrentAgreement(signatureData: String) {
        val state = uiState.value
        val hid = state.household?.id ?: return
        val agreement = state.selectedAgreement ?: return
        val uid = session.currentUserIdOrNull() ?: return
        val memberIds = state.household.memberIds
        viewModelScope.launch {
            when (val res = agreementRepository.signAgreement(hid, agreement.id, uid, signatureData, memberIds)) {
                is AppResult.Success -> {
                    val msg = if (res.data.status == AgreementStatus.ACTIVE) {
                        "Tất cả thành viên đã ký! Thoả thuận chính thức có hiệu lực."
                    } else {
                        "Đã lưu chữ ký của bạn"
                    }
                    local.update { it.copy(dialog = null, userMessage = msg) }
                }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun notifyMessage(message: String) = local.update { it.copy(userMessage = message) }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }
}
