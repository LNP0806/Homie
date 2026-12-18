package com.homie.app.core.model

import com.google.firebase.firestore.PropertyName

/**
 * Firestore documents for Co-living, Trust & Admin modules.
 */
data class Household(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val landlordContact: String = "",
    val rentDueDay: Int = 5,
    val memberIds: List<String> = emptyList(),
    val pinnedRules: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class RoommateAgreement(
    val id: String = "",
    val householdId: String = "",
    val version: Int = 1,
    val monthlyRentVnd: Long = 0L,
    val depositVnd: Long = 0L,
    val utilitySplitRule: String = "Chia đều theo đầu người",
    val quietHours: String = "22:30 - 06:30",
    val overnightGuestPolicy: String = "Báo trước tối thiểu 24 giờ",
    val petPolicy: String = "Không nuôi thú cưng",
    val signaturesByUser: Map<String, String> = emptyMap(), // uid -> signature image URL
    val status: String = "draft", // draft | pending_signatures | active
    val updatedAt: Long = System.currentTimeMillis()
)

data class SharedExpense(
    val id: String = "",
    val householdId: String = "",
    val title: String = "",
    val category: String = "rent", // rent | electricity | water | wifi | supplies | other
    val amountVnd: Long = 0L,
    val paidByUserId: String = "",
    val splitType: String = "equal", // equal | ratio | custom
    val sharesByUser: Map<String, Long> = emptyMap(),
    val receiptImageUrl: String? = null,
    @get:PropertyName("isSettled") @set:PropertyName("isSettled") var isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Chore(
    val id: String = "",
    val householdId: String = "",
    val title: String = "",
    val assignedUserId: String = "",
    val rotationOrder: List<String> = emptyList(),
    val dayOfWeek: Int = 1, // 1 = Monday .. 7 = Sunday
    @get:PropertyName("isCompleted") @set:PropertyName("isCompleted") var isCompleted: Boolean = false,
    val proofImageUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class VerificationRequest(
    val id: String = "",
    val userId: String = "",
    val studentEmail: String = "",
    val idCardNumber: String = "",
    val extractedFullName: String = "",
    val frontIdImageUrl: String = "",
    val backIdImageUrl: String = "",
    val selfieImageUrl: String = "",
    val status: String = VerificationStatus.PENDING,
    val rejectionReason: String = "",
    val reviewedByAdminId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class Review(
    val id: String = "",
    val fromUserId: String = "",
    val targetUserId: String = "",
    val cleanlinessRating: Int = 5,
    val punctualityRating: Int = 5,
    val respectRating: Int = 5,
    val communicationRating: Int = 5,
    val reliabilityRating: Int = 5,
    val comment: String = "",
    val reply: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class Report(
    val id: String = "",
    val reporterId: String = "",
    val targetType: String = "listing", // listing | user
    val targetId: String = "",
    val reason: String = "",
    val description: String = "",
    val evidenceUrls: List<String> = emptyList(),
    val status: String = "open", // open | reviewing | resolved | dismissed
    val adminActionLog: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class AppNotification(
    val id: String = "",
    val userId: String = "",
    val category: String = "system", // match | chat | appointment | household | system
    val title: String = "",
    val body: String = "",
    val deepLinkRoute: String? = null,
    @get:PropertyName("isRead") @set:PropertyName("isRead") var isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
