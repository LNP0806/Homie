package com.homie.app.feature.identity.ui.onboarding

enum class AuthMode { SIGN_IN, REGISTER }

data class OnboardingAuthUiState(
    val showIntroPager: Boolean = true,
    val isFirebaseMode: Boolean = false,
    val authMode: AuthMode = AuthMode.SIGN_IN,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val phoneInput: String = "",
    val otpVerificationId: String? = null,
    val otpErrorMessage: String? = null,
    val isSendingOtp: Boolean = false,
    val isSubmitting: Boolean = false,
    val userMessage: String? = null
)
