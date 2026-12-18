package com.homie.app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.admin.data.AdminManagementRepository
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
class AdminManagementViewModel @Inject constructor(
    private val repository: AdminManagementRepository
) : ViewModel() {

    private data class Local(
        val selectedTab: ManagementTab = ManagementTab.USERS,
        val searchQuery: String = "",
        val selectedUserStatus: String? = null,
        val selectedListingStatus: String? = null,
        val onlyScamFlagged: Boolean = false,
        val activeDialog: ManagementDialog? = null,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<AdminManagementUiState> =
        reload.flatMapLatest {
            combine(
                repository.observeUsers(),
                repository.observeListings(),
                repository.observeCategories(),
                repository.observeTemplates(),
                local
            ) { users, listings, categories, templates, l ->
                AdminManagementUiState(
                    isLoading = false,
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
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminManagementUiState())

    fun selectTab(tab: ManagementTab) = local.update { it.copy(selectedTab = tab, searchQuery = "") }

    fun onSearchQueryChange(query: String) = local.update { it.copy(searchQuery = query) }

    fun selectUserStatus(status: String?) = local.update { it.copy(selectedUserStatus = status) }

    fun selectListingStatus(status: String?) = local.update { it.copy(selectedListingStatus = status) }

    fun toggleOnlyScamFlagged() = local.update { it.copy(onlyScamFlagged = !it.onlyScamFlagged) }

    fun openDialog(dialog: ManagementDialog) = local.update { it.copy(activeDialog = dialog) }

    fun dismissDialog() = local.update { it.copy(activeDialog = null) }

    fun toggleUserRole(uid: String) = runAction("Đã cập nhật vai trò người dùng") {
        repository.toggleUserRole(uid)
    }

    fun toggleUserVisibility(uid: String) = runAction("Đã cập nhật trạng thái hiển thị hồ sơ") {
        repository.toggleUserVisibility(uid)
    }

    fun deleteUser(uid: String) = runAction("Đã xoá tài khoản người dùng") {
        repository.deleteUser(uid)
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

    private fun runAction(
        successMessage: String,
        closeDialog: Boolean = false,
        block: suspend () -> AppResult<*>
    ) {
        viewModelScope.launch {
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
        }
    }
}
