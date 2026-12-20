package com.homie.app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.admin.data.AdminManagementRepository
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
class AdminManagementViewModel @Inject constructor(
    private val session: SessionRepository,
    private val profileRepository: IdentityProfileRepository,
    private val repository: AdminManagementRepository
) : ViewModel() {

    private data class Local(
        val selectedTab: ManagementTab = ManagementTab.USERS,
        val searchQuery: String = "",
        val selectedUserStatus: String? = null,
        val selectedListingStatus: String? = null,
        val onlyScamFlagged: Boolean = false,
        val isSubmitting: Boolean = false,
        val activeDialog: ManagementDialog? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)
    private var inFlight = false
    private var authorizedAdminId: String? = null

    val uiState: StateFlow<AdminManagementUiState> =
        reload.flatMapLatest {
            observeAdminAccess(session, profileRepository).flatMapLatest { access ->
                when (access) {
                    AdminAccess.SignedOut -> {
                        authorizedAdminId = null
                        flowOf(AdminManagementUiState(isLoading = false, errorMessage = ADMIN_SIGNED_OUT_MESSAGE))
                    }
                    AdminAccess.Forbidden -> {
                        authorizedAdminId = null
                        flowOf(AdminManagementUiState(isLoading = false, errorMessage = ADMIN_FORBIDDEN_MESSAGE))
                    }
                    is AdminAccess.Allowed -> {
                        authorizedAdminId = access.adminUid
                        combine(
                            repository.observeUsers(),
                            repository.observeListings(),
                            repository.observeCategories(),
                            repository.observeTemplates(),
                            local
                        ) { users, listings, categories, templates, l ->
                            AdminManagementUiState(
                                isLoading = false,
                                isSubmitting = l.isSubmitting,
                                currentUserId = access.adminUid,
                                selectedTab = l.selectedTab,
                                searchQuery = l.searchQuery,
                                selectedUserStatus = l.selectedUserStatus,
                                selectedListingStatus = l.selectedListingStatus,
                                onlyScamFlagged = l.onlyScamFlagged,
                                users = users,
                                listings = listings,
                                categories = categories,
                                templates = templates,
                                activeDialog = l.activeDialog,
                                userMessage = l.userMessage
                            )
                        }.catch {
                            emit(
                                AdminManagementUiState(
                                    isLoading = false,
                                    errorMessage = it.message ?: "Không tải được dữ liệu quản trị"
                                )
                            )
                        }
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminManagementUiState())

    fun selectTab(tab: ManagementTab) = local.update { it.copy(selectedTab = tab, searchQuery = "") }

    fun onSearchQueryChange(query: String) = local.update { it.copy(searchQuery = query) }

    fun selectUserStatus(status: String?) = local.update { it.copy(selectedUserStatus = status) }

    fun selectListingStatus(status: String?) = local.update { it.copy(selectedListingStatus = status) }

    fun toggleOnlyScamFlagged() = local.update { it.copy(onlyScamFlagged = !it.onlyScamFlagged) }

    fun openDialog(dialog: ManagementDialog) = local.update { it.copy(activeDialog = dialog) }

    fun dismissDialog() = local.update { it.copy(activeDialog = null) }

    fun toggleUserRole(uid: String) {
        if (rejectSelfAction(uid)) return
        runAction("Đã cập nhật vai trò người dùng") { repository.toggleUserRole(uid) }
    }

    fun toggleUserVisibility(uid: String) {
        if (rejectSelfAction(uid)) return
        runAction("Đã cập nhật trạng thái hiển thị hồ sơ") { repository.toggleUserVisibility(uid) }
    }

    fun deleteUser(uid: String) {
        if (rejectSelfAction(uid)) return
        runAction("Đã xoá tài khoản người dùng") { repository.deleteUser(uid) }
    }

    fun toggleListingHidden(listingId: String, currentStatus: String) {
        val next = if (currentStatus == ListingStatus.HIDDEN) ListingStatus.ACTIVE else ListingStatus.HIDDEN
        runAction(if (next == ListingStatus.HIDDEN) "Đã ẩn tin đăng" else "Đã hiển thị lại tin đăng") {
            repository.updateListingStatus(listingId, next)
        }
    }

    fun deleteListing(listingId: String) = runAction("Đã xoá tin đăng") {
        repository.deleteListing(listingId)
    }

    fun addCategory(type: String, name: String) = runAction("Đã thêm danh mục mới", closeDialog = true) {
        repository.addCategory(type, name)
    }

    fun toggleCategoryActive(categoryId: String) = runAction("Đã cập nhật trạng thái danh mục") {
        repository.toggleCategoryActive(categoryId)
    }

    fun deleteCategory(categoryId: String) = runAction("Đã xoá danh mục") {
        repository.deleteCategory(categoryId)
    }

    fun addTemplate(
        name: String,
        description: String,
        utilityRule: String,
        quietHours: String,
        guestPolicy: String,
        petPolicy: String
    ) = runAction("Đã thêm mẫu thoả thuận mới", closeDialog = true) {
        repository.addTemplate(name, description, utilityRule, quietHours, guestPolicy, petPolicy)
    }

    fun deleteTemplate(templateId: String) = runAction("Đã xoá mẫu thoả thuận") {
        repository.deleteTemplate(templateId)
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reload.update { it + 1 }

    private fun rejectSelfAction(targetUid: String): Boolean {
        val selfUid = authorizedAdminId ?: session.currentUserIdOrNull()
        if (selfUid != null && targetUid == selfUid) {
            local.update { it.copy(userMessage = "Không thể tự thao tác lên tài khoản quản trị của chính bạn") }
            return true
        }
        return false
    }

    private fun runAction(
        successMessage: String,
        closeDialog: Boolean = false,
        block: suspend () -> AppResult<*>
    ) {
        if (authorizedAdminId == null) {
            local.update { it.copy(userMessage = ADMIN_FORBIDDEN_MESSAGE) }
            return
        }
        if (inFlight) return
        inFlight = true
        local.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (val res = block()) {
                    is AppResult.Success -> local.update {
                        it.copy(
                            activeDialog = if (closeDialog) null else it.activeDialog,
                            userMessage = successMessage
                        )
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
}
