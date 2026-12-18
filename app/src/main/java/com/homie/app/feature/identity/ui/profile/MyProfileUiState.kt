package com.homie.app.feature.identity.ui.profile

import com.homie.app.core.model.User

data class MyProfileUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val unreadNotificationCount: Int = 0,
    val isSaving: Boolean = false,
    val userMessage: String? = null
)
