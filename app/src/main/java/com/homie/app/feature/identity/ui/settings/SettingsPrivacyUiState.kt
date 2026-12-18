package com.homie.app.feature.identity.ui.settings

import com.homie.app.feature.identity.data.BlockedUser
import com.homie.app.feature.identity.data.NotificationPreferences

data class SettingsPrivacyUiState(
    val isLoading: Boolean = true,
    val isProfileVisible: Boolean = true,
    val language: String = "vi",
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val blockedUsers: List<BlockedUser> = emptyList(),
    val exportedDataJson: String? = null,
    val userMessage: String? = null
)
