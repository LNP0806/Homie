package com.homie.app.feature.identity.ui.compatibility

import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User

data class UserProfileCompatibilityUiState(
    val isLoading: Boolean = true,
    val targetUser: User? = null,
    val myProfile: LifestyleProfile? = null,
    val targetProfile: LifestyleProfile? = null,
    val breakdown: CompatibilityBreakdown? = null,
    val explanationText: String = "",
    val errorMessage: String? = null,
    val userMessage: String? = null,
    val isMatchRequestSent: Boolean = false,
    val isMatched: Boolean = false,
    val isBlocked: Boolean = false,
    val isSubmittingAction: Boolean = false,
    /** True when [targetUser] is the signed-in user (no messaging yourself). */
    val isOwnProfile: Boolean = false
)
