package com.homie.app.feature.coliving.ui

import com.homie.app.core.model.Household
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.core.model.User
import com.homie.app.feature.coliving.data.AgreementTemplate

enum class AgreementDialog {
    PICK_TEMPLATE,
    EDIT_TERMS,
    SIGN
}

data class AgreementUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val household: Household? = null,
    val members: List<User> = emptyList(),
    val agreements: List<RoommateAgreement> = emptyList(),
    val selectedAgreementId: String? = null,
    val templates: List<AgreementTemplate> = emptyList(),
    val activeDialog: AgreementDialog? = null,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val selectedAgreement: RoommateAgreement?
        get() = agreements.firstOrNull { it.id == selectedAgreementId } ?: agreements.firstOrNull()
}
