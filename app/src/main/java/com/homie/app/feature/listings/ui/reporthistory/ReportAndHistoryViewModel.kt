package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.Report
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.ReportHistoryRepository
import com.homie.app.feature.listings.model.ViewHistoryEntry
import com.homie.app.feature.listings.ui.common.NOT_SIGNED_IN_MESSAGE
import com.homie.app.feature.listings.ui.common.userIdFlow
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
class ReportAndHistoryViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val reportHistoryRepository: ReportHistoryRepository,
    sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private data class FormState(
        val selectedTab: ReportHistoryTab = ReportHistoryTab.VIEW_HISTORY,
        val selectedListingId: String = "",
        val selectedReason: String = ReportReasons.defaultReason,
        val description: String = "",
        val evidenceUris: List<String> = emptyList(),
        val isSubmitting: Boolean = false,
        val userMessage: String? = null
    )

    private val initialReportTarget = sessionBridge.consumeReportingListingId()
    private val form = MutableStateFlow(
        FormState(
            selectedTab = if (initialReportTarget != null) {
                ReportHistoryTab.REPORT_LISTING
            } else {
                ReportHistoryTab.VIEW_HISTORY
            },
            selectedListingId = initialReportTarget.orEmpty()
        )
    )
    private val reloadTrigger = MutableStateFlow(0)
    @Volatile
    private var latestListingsById: Map<String, Listing> = emptyMap()

    val uiState: StateFlow<ReportAndHistoryUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(
                        ReportAndHistoryUiState(
                            isLoading = false,
                            errorMessage = NOT_SIGNED_IN_MESSAGE
                        )
                    )
                } else {
                    combine(
                        listingRepository.observeActiveListings(),
                        reportHistoryRepository.observeViewHistory(uid),
                        reportHistoryRepository.observeMyReports(uid),
                        form
                    ) { array ->
                        @Suppress("UNCHECKED_CAST")
                        val listings = array[0] as List<Listing>
                        @Suppress("UNCHECKED_CAST")
                        val historyEntries = array[1] as List<ViewHistoryEntry>
                        @Suppress("UNCHECKED_CAST")
                        val reports = array[2] as List<Report>
                        val f = array[3] as FormState

                        val listingsById = listings.associateBy { it.id }
                        latestListingsById = listingsById
                        val historyItems = historyEntries.mapNotNull { entry ->
                            listingsById[entry.listingId]?.let { listing ->
                                ViewHistoryItem(listing = listing, viewedAt = entry.viewedAt)
                            }
                        }
                        val reportableListings = listings.filter { it.ownerId != uid }
                        val effectiveSelectedId = f.selectedListingId
                            .ifBlank { reportableListings.firstOrNull()?.id ?: listings.firstOrNull()?.id.orEmpty() }

                        ReportAndHistoryUiState(
                            isLoading = false,
                            selectedTab = f.selectedTab,
                            historyItems = historyItems,
                            availableListings = reportableListings,
                            selectedListingId = effectiveSelectedId,
                            selectedReason = f.selectedReason,
                            description = f.description,
                            evidenceUris = f.evidenceUris,
                            myReports = reports,
                            isSubmitting = f.isSubmitting,
                            userMessage = f.userMessage
                        )
                    }.catch { err ->
                        emit(
                            ReportAndHistoryUiState(
                                isLoading = false,
                                errorMessage = err.message ?: "Không tải được dữ liệu"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportAndHistoryUiState())

    fun selectTab(tab: ReportHistoryTab) = form.update { it.copy(selectedTab = tab) }

    fun selectListingToReport(listingId: String) = form.update { it.copy(selectedListingId = listingId) }

    fun selectReason(reason: String) = form.update { it.copy(selectedReason = reason) }

    fun onDescriptionChange(text: String) = form.update { it.copy(description = text) }

    fun addEvidenceUris(uris: List<String>) {
        form.update { f -> f.copy(evidenceUris = (f.evidenceUris + uris).distinct().take(5)) }
    }

    fun removeEvidenceUri(uri: String) {
        form.update { f -> f.copy(evidenceUris = f.evidenceUris - uri) }
    }

    fun removeHistoryEntry(listingId: String) {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            reportHistoryRepository.removeHistoryEntry(uid, listingId)
        }
    }

    fun clearHistory() {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val res = reportHistoryRepository.clearHistory(uid)) {
                is AppResult.Success -> form.update { it.copy(userMessage = "Đã xóa lịch sử xem") }
                is AppResult.Error -> form.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun submitReport() {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            form.update { it.copy(userMessage = NOT_SIGNED_IN_MESSAGE) }
            return
        }
        val currentState = uiState.value
        if (currentState.isSubmitting) return
        val targetId = currentState.selectedListingId
        if (targetId.isBlank()) {
            form.update { it.copy(userMessage = "Vui lòng chọn tin đăng cần báo cáo") }
            return
        }
        val selected = latestListingsById[targetId]
        if (selected != null && selected.ownerId == uid) {
            form.update { it.copy(userMessage = "Bạn không thể báo cáo tin đăng của chính mình") }
            return
        }
        val desc = currentState.description.trim()
        if (desc.isBlank()) {
            form.update { it.copy(userMessage = "Vui lòng mô tả chi tiết dấu hiệu vi phạm") }
            return
        }
        if (desc.length > 2000) {
            form.update { it.copy(userMessage = "Mô tả không được vượt quá 2000 ký tự") }
            return
        }
        viewModelScope.launch {
            form.update { it.copy(isSubmitting = true) }
            when (
                val res = reportHistoryRepository.submitReport(
                    reporterId = uid,
                    listingId = targetId,
                    reason = currentState.selectedReason,
                    description = desc,
                    evidenceUris = currentState.evidenceUris
                )
            ) {
                is AppResult.Success -> {
                    form.update {
                        it.copy(
                            isSubmitting = false,
                            description = "",
                            evidenceUris = emptyList(),
                            userMessage = "Đã gửi báo cáo thành công. Cảm ơn bạn đã giúp cộng đồng an toàn hơn!"
                        )
                    }
                }
                is AppResult.Error -> {
                    form.update { it.copy(isSubmitting = false, userMessage = res.message) }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = form.update { it.copy(userMessage = null) }

    fun retry() = reloadTrigger.update { it + 1 }
}
