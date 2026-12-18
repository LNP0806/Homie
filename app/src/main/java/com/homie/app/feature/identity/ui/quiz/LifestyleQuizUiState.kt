package com.homie.app.feature.identity.ui.quiz

import com.homie.app.core.model.LifestyleProfile

data class LifestyleQuizUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val currentStep: Int = 0, // 0..3
    val profile: LifestyleProfile = LifestyleProfile(),
    val userMessage: String? = null
) {
    val totalSteps: Int get() = 4
}
