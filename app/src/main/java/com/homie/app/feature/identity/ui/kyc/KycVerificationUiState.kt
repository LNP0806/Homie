package com.homie.app.feature.identity.ui.kyc

import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus

data class KycVerificationUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val studentEmail: String = "",
    val idCardNumber: String = "",
    val extractedFullName: String = "",
    val hasFrontIdPhoto: Boolean = false,
    val hasBackIdPhoto: Boolean = false,
    val hasSelfiePhoto: Boolean = false,
    val currentStatus: String = VerificationStatus.UNVERIFIED,
    val trustScore: Double = 5.0,
    val latestRequest: VerificationRequest? = null,
    val userMessage: String? = null
)
