package com.homie.app.feature.admin.ui

import com.homie.app.core.model.Listing
import com.homie.app.core.model.User
import com.homie.app.feature.admin.data.AdminAgreementTemplate
import com.homie.app.feature.admin.data.AdminCategory

enum class ManagementTab(val label: String) {
    USERS("Người dùng"),
    LISTINGS("Tin đăng"),
    CONFIG("Danh mục & Mẫu")
}

enum class ManagementDialog {
    ADD_CATEGORY,
    ADD_TEMPLATE
}

data class AdminManagementUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val currentUserId: String = "",
    val selectedTab: ManagementTab = ManagementTab.USERS,
    val searchQuery: String = "",
    val selectedUserStatus: String? = null,
    val selectedListingStatus: String? = null,
    val onlyScamFlagged: Boolean = false,
    val users: List<User> = emptyList(),
    val listings: List<Listing> = emptyList(),
    val categories: List<AdminCategory> = emptyList(),
    val templates: List<AdminAgreementTemplate> = emptyList(),
    val activeDialog: ManagementDialog? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredUsers: List<User>
        get() {
            val q = searchQuery.trim().lowercase()
            return users.filter { u ->
                val matchesQuery = q.isEmpty() ||
                    u.displayName.lowercase().contains(q) ||
                    u.email.lowercase().contains(q) ||
                    u.schoolOrCompany.lowercase().contains(q)
                val matchesStatus = selectedUserStatus == null || u.verificationStatus == selectedUserStatus
                matchesQuery && matchesStatus
            }
        }

    val filteredListings: List<Listing>
        get() {
            val q = searchQuery.trim().lowercase()
            return listings.filter { l ->
                val matchesQuery = q.isEmpty() ||
                    l.title.lowercase().contains(q) ||
                    l.district.lowercase().contains(q) ||
                    l.address.lowercase().contains(q)
                val matchesStatus = selectedListingStatus == null || l.status == selectedListingStatus
                val matchesScam = !onlyScamFlagged || l.aiScamFlagged
                matchesQuery && matchesStatus && matchesScam
            }
        }
}
