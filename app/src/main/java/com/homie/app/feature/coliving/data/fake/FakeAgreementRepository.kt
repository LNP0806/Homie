package com.homie.app.feature.coliving.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.RoommateAgreement
import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.AgreementStatus
import com.homie.app.feature.coliving.data.AgreementTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeAgreementRepository @Inject constructor() : AgreementRepository {

    private val seq = AtomicInteger(10)
    private val now = System.currentTimeMillis()

    private val templates = MutableStateFlow(
        listOf(
            AgreementTemplate(
                id = "tpl_student",
                name = "Mẫu sinh viên tiêu chuẩn",
                description = "Phù hợp nhóm 2-4 sinh viên thuê trọ / chung cư mini, ưu tiên giờ giấc học tập.",
                defaultUtilitySplitRule = "Chia đều theo đầu người cuối tháng",
                defaultQuietHours = "22:30 - 06:30",
                defaultOvernightGuestPolicy = "Báo trước tối thiểu 24 giờ, không quá 2 đêm/tháng",
                defaultPetPolicy = "Không nuôi thú cưng"
            ),
            AgreementTemplate(
                id = "tpl_young_pro",
                name = "Mẫu người đi làm linh hoạt",
                description = "Thoải mái giờ giấc hơn, chia chi phí điện theo đồng hồ phụ hoặc tỉ lệ.",
                defaultUtilitySplitRule = "Điện chia theo ngày ở thực tế, nước & wifi chia đều",
                defaultQuietHours = "23:30 - 07:00",
                defaultOvernightGuestPolicy = "Báo trước trong nhóm chat phòng",
                defaultPetPolicy = "Cho phép thú cưng nhỏ (mèo) nếu giữ vệ sinh chung"
            ),
            AgreementTemplate(
                id = "tpl_pet_friendly",
                name = "Mẫu thân thiện thú cưng",
                description = "Dành cho phòng có nuôi chó/mèo, quy định rõ trách nhiệm dọn dẹp.",
                defaultUtilitySplitRule = "Chia đều theo đầu người",
                defaultQuietHours = "23:00 - 06:30",
                defaultOvernightGuestPolicy = "Báo trước 12 giờ",
                defaultPetPolicy = "Được nuôi thú cưng, chủ nuôi tự chịu trách nhiệm vệ sinh & tiêm phòng"
            )
        )
    )

    private val agreements = MutableStateFlow(
        listOf(
            RoommateAgreement(
                id = "agr_1",
                householdId = DEMO_HOUSEHOLD_ID,
                version = 1,
                monthlyRentVnd = 7_500_000L,
                depositVnd = 7_500_000L,
                utilitySplitRule = "Chia đều theo đầu người cuối tháng",
                quietHours = "22:30 - 06:30",
                overnightGuestPolicy = "Báo trước tối thiểu 24 giờ",
                petPolicy = "Không nuôi thú cưng",
                signaturesByUser = mapOf(
                    "demo_linh" to "0.10,0.60;0.30,0.40;0.55,0.65;0.80,0.35",
                    "demo_trang" to "0.15,0.50;0.40,0.30;0.60,0.70;0.85,0.45"
                ),
                status = AgreementStatus.PENDING_SIGNATURES,
                updatedAt = now - 2L * 86_400_000L
            )
        )
    )

    override fun observeAgreements(householdId: String): Flow<List<RoommateAgreement>> =
        agreements.map { list ->
            list.filter { it.householdId == householdId }.sortedByDescending { it.version }
        }

    override fun observeTemplates(): Flow<List<AgreementTemplate>> = templates

    override suspend fun createFromTemplate(
        householdId: String,
        template: AgreementTemplate,
        monthlyRentVnd: Long,
        depositVnd: Long
    ): AppResult<RoommateAgreement> {
        if (monthlyRentVnd <= 0L) return AppResult.Error("Tiền phòng phải lớn hơn 0")
        if (depositVnd < 0L) return AppResult.Error("Tiền cọc không được âm")

        val nextVersion = (agreements.value
            .filter { it.householdId == householdId }
            .maxOfOrNull { it.version } ?: 0) + 1

        val created = RoommateAgreement(
            id = "agr_${seq.incrementAndGet()}",
            householdId = householdId,
            version = nextVersion,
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
        agreements.update { listOf(created) + it }
        return AppResult.Success(created)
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

        val existing = agreements.value.firstOrNull { it.id == agreementId && it.householdId == householdId }
            ?: return AppResult.Error("Không tìm thấy thoả thuận")

        val timestamp = System.currentTimeMillis()
        return if (existing.status == AgreementStatus.ACTIVE) {
            val nextVersion = (agreements.value
                .filter { it.householdId == householdId }
                .maxOfOrNull { it.version } ?: existing.version) + 1
            val newVersion = existing.copy(
                id = "agr_${seq.incrementAndGet()}",
                version = nextVersion,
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
            agreements.update { listOf(newVersion) + it }
            AppResult.Success(newVersion)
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
            agreements.update { list -> list.map { if (it.id == agreementId) updated else it } }
            AppResult.Success(updated)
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
        val existing = agreements.value.firstOrNull { it.id == agreementId && it.householdId == householdId }
            ?: return AppResult.Error("Không tìm thấy thoả thuận")

        val newSignatures = existing.signaturesByUser + (userId to signatureData)
        val requiredMembers = memberIds.distinct()
        val allSigned = requiredMembers.isNotEmpty() && requiredMembers.all { it in newSignatures }
        val newStatus = if (allSigned) AgreementStatus.ACTIVE else AgreementStatus.PENDING_SIGNATURES

        val updated = existing.copy(
            signaturesByUser = newSignatures,
            status = newStatus,
            updatedAt = System.currentTimeMillis()
        )
        agreements.update { list -> list.map { if (it.id == agreementId) updated else it } }
        return AppResult.Success(updated)
    }
}
