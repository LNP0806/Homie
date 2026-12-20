package com.homie.app.feature.identity.ui.kyc

import com.homie.app.core.model.VerificationRequest
import com.homie.app.core.model.VerificationStatus

data class KycVerificationUiState(
    val isLoading: Boolean = true,
    val isProcessingImage: Boolean = false,
    val isSubmitting: Boolean = false,
    val studentEmail: String = "",
    val idCardNumber: String = "",
    val extractedFullName: String = "",
    val dateOfBirth: String = "",
    val frontIdUri: String? = null,
    val backIdUri: String? = null,
    val selfieUri: String? = null,
    val idCardOcrNote: String? = null,
    val selfieFaceVerified: Boolean = false,
    val selfieVerificationNote: String? = null,
    val currentStatus: String = VerificationStatus.UNVERIFIED,
    val trustScore: Double = 5.0,
    val latestRequest: VerificationRequest? = null,
    val userMessage: String? = null
) {
    val canSubmit: Boolean
        get() = !isSubmitting &&
            !isProcessingImage &&
            currentStatus != VerificationStatus.PENDING &&
            currentStatus != VerificationStatus.VERIFIED &&
            idCardNumber.length in 9..12 &&
            extractedFullName.isNotBlank() &&
            !frontIdUri.isNullOrBlank() &&
            !backIdUri.isNullOrBlank() &&
            !selfieUri.isNullOrBlank() &&
            selfieFaceVerified
}
