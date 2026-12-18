package com.homie.app.feature.identity.ui.notifications

import com.homie.app.core.model.AppNotification

data class NotificationsUiState(
    val isLoading: Boolean = true,
    val selectedCategory: String = "all",
    val allNotifications: List<AppNotification> = emptyList(),
    val userMessage: String? = null
) {
    val filteredNotifications: List<AppNotification>
        get() = if (selectedCategory == "all") {
            allNotifications
        } else {
            allNotifications.filter { it.category == selectedCategory }
        }

    val unreadCount: Int
        get() = allNotifications.count { !it.isRead }
}
