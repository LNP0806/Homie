package com.homie.app.feature.coliving.data.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.AgreementTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class FirestoreAgreementRepository(
    private val db: FirebaseFirestore
) : AgreementRepository {

    private fun agreementsCol(householdId: String) =
        db.collection(FirestoreCollections.HOUSEHOLDS)
            .document(householdId)
            .collection(FirestoreCollections.AGREEMENTS)

    override fun observeAgreements(householdId: String): Flow<List<RoommateAgreement>> =
        agreementsCol(householdId)
            .orderBy("version", Query.Direction.DESCENDING)
            .asFlow()

    override fun observeTemplates(): Flow<List<AgreementTemplate>> =
        db.collection(FirestoreCollections.TEMPLATES).asFlow()

    override suspend fun createFromTemplate(
        householdId: String,
        template: AgreementTemplate,
        monthlyRentVnd: Long,
        depositVnd: Long
    ): AppResult<RoommateAgreement> {
        if (monthlyRentVnd <= 0L) return AppResult.Error("Tiền phòng phải lớn hơn 0")
        if (depositVnd < 0L) return AppResult.Error("Tiền cọc không được âm")

        return firestoreCall {
            val latest = agreementsCol(householdId)
                .orderBy("version", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
                .toObjects(RoommateAgreement::class.java)
                .firstOrNull()

            val doc = agreementsCol(householdId).document()
            val created = RoommateAgreement(
                id = doc.id,
                householdId = householdId,
                version = (latest?.version ?: 0) + 1,
                monthlyRentVnd = monthlyRentVnd,
                depositVnd = depositVnd,
                utilitySplitRule = template.defaultUtilitySplitRule,
                quietHours = template.defaultQuietHours,
                overnightGuestPolicy = template.defaultOvernightGuestPolicy,
                petPolicy = template.defaultPetPolicy,
                signaturesByUser = emptyMap(),
                status = AgreementStatus.DRAFT,
                updatedAt = System.currentTimeMillis()
            )
            doc.set(created).await()
            created
        }
    }

    override suspend fun updateTerms(
        householdId: String,
        agreementId: String,
        monthlyRentVnd: Long,
        depositVnd: Long,
        utilitySplitRule: String,
        quietHours: String,
        overnightGuestPolicy: String,
        petPolicy: String
    ): AppResult<RoommateAgreement> {
        if (monthlyRentVnd <= 0L) return AppResult.Error("Tiền phòng phải lớn hơn 0")
        if (depositVnd < 0L) return AppResult.Error("Tiền cọc không được âm")
        if (utilitySplitRule.isBlank()) return AppResult.Error("Vui lòng nhập quy tắc chia điện nước")

        return firestoreCall {
            val col = agreementsCol(householdId)
            val existing = col.document(agreementId).get().await().toObject(RoommateAgreement::class.java)
                ?: throw IllegalStateException("Không tìm thấy thoả thuận")
            val timestamp = System.currentTimeMillis()

            if (existing.status == AgreementStatus.ACTIVE) {
                val doc = col.document()
                val next = existing.copy(
                    id = doc.id,
                    version = existing.version + 1,
                    monthlyRentVnd = monthlyRentVnd,
                    depositVnd = depositVnd,
                    utilitySplitRule = utilitySplitRule.trim(),
                    quietHours = quietHours.trim(),
                    overnightGuestPolicy = overnightGuestPolicy.trim(),
                    petPolicy = petPolicy.trim(),
                    signaturesByUser = emptyMap(),
                    status = AgreementStatus.PENDING_SIGNATURES,
                    updatedAt = timestamp
                )
                doc.set(next).await()
                next
            } else {
                val updated = existing.copy(
                    monthlyRentVnd = monthlyRentVnd,
                    depositVnd = depositVnd,
                    utilitySplitRule = utilitySplitRule.trim(),
                    quietHours = quietHours.trim(),
                    overnightGuestPolicy = overnightGuestPolicy.trim(),
                    petPolicy = petPolicy.trim(),
                    signaturesByUser = emptyMap(),
                    status = AgreementStatus.PENDING_SIGNATURES,
                    updatedAt = timestamp
                )
                col.document(agreementId).set(updated).await()
                updated
            }
        }
    }

    override suspend fun signAgreement(
        householdId: String,
        agreementId: String,
        userId: String,
        signatureData: String,
        memberIds: List<String>
    ): AppResult<RoommateAgreement> {
        if (signatureData.isBlank()) return AppResult.Error("Vui lòng vẽ chữ ký trước khi xác nhận")
        return firestoreCall {
            val doc = agreementsCol(householdId).document(agreementId)
            db.runTransaction { tx ->
                val current = tx.get(doc).toObject(RoommateAgreement::class.java)
                    ?: throw IllegalStateException("Không tìm thấy thoả thuận")
                val newSigs = current.signaturesByUser + (userId to signatureData)
                val required = memberIds.distinct()
                val allSigned = required.isNotEmpty() && required.all { it in newSigs }
                val updated = current.copy(
                    signaturesByUser = newSigs,
                    status = if (allSigned) AgreementStatus.ACTIVE else AgreementStatus.PENDING_SIGNATURES,
                    updatedAt = System.currentTimeMillis()
                )
                tx.set(doc, updated)
                updated
            }.await()
        }
    }
}
