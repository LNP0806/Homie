package com.homie.app.feature.coliving.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.RoommateAgreement
import kotlinx.coroutines.flow.Flow

interface AgreementRepository {
    /** All agreement versions for [householdId], newest version first. */
    fun observeAgreements(householdId: String): Flow<List<RoommateAgreement>>

    /** Available agreement templates (shared with Admin module). */
    fun observeTemplates(): Flow<List<AgreementTemplate>>

    suspend fun createFromTemplate(
        householdId: String,
        template: AgreementTemplate,
        monthlyRentVnd: Long,
        depositVnd: Long
    ): AppResult<RoommateAgreement>

    /**
     * Saves updated terms. If the target agreement is currently [AgreementStatus.ACTIVE],
     * creates a new incremented version with cleared signatures so all members must re-sign.
     */
    suspend fun updateTerms(
        householdId: String,
        agreementId: String,
        monthlyRentVnd: Long,
        depositVnd: Long,
        utilitySplitRule: String,
        quietHours: String,
        overnightGuestPolicy: String,
        petPolicy: String
    ): AppResult<RoommateAgreement>

    /**
     * Records [userId]'s signature (serialized vector strokes). Automatically transitions to
     * [AgreementStatus.ACTIVE] once every member in [memberIds] has signed.
     */
    suspend fun signAgreement(
        householdId: String,
        agreementId: String,
        userId: String,
        signatureData: String,
        memberIds: List<String>
    ): AppResult<RoommateAgreement>
}
