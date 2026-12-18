package com.homie.app.feature.coliving.data

import com.google.firebase.firestore.PropertyName

/**
 * Supplementary data models for Co-living subcollections & templates.
 * Matches docs/FIRESTORE_SCHEMA.md: notes, shopping_items, settlements, chore_logs, templates.
 */
data class HouseholdNote(
    val id: String = "",
    val householdId: String = "",
    val authorId: String = "",
    val content: String = "",
    @get:PropertyName("isPinned") @set:PropertyName("isPinned") var isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class HouseholdPoll(
    val id: String = "",
    val householdId: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    /** userId -> optionIndex */
    val votesByUser: Map<String, Int> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)

data class ShoppingItem(
    val id: String = "",
    val householdId: String = "",
    val name: String = "",
    val quantity: String = "1",
    @get:PropertyName("isChecked") @set:PropertyName("isChecked") var isChecked: Boolean = false,
    val addedByUserId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class Settlement(
    val id: String = "",
    val householdId: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val amountVnd: Long = 0L,
    val settledAt: Long = System.currentTimeMillis()
)

data class ChoreLog(
    val id: String = "",
    val householdId: String = "",
    val choreId: String = "",
    val choreTitle: String = "",
    val completedByUserId: String = "",
    val proofImageUrl: String? = null,
    val completedAt: Long = System.currentTimeMillis()
)

data class AgreementTemplate(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val defaultUtilitySplitRule: String = "Chia đều theo đầu người",
    val defaultQuietHours: String = "22:30 - 06:30",
    val defaultOvernightGuestPolicy: String = "Báo trước tối thiểu 24 giờ",
    val defaultPetPolicy: String = "Không nuôi thú cưng"
)

object AgreementStatus {
    const val DRAFT = "draft"
    const val PENDING_SIGNATURES = "pending_signatures"
    const val ACTIVE = "active"
}

object ExpenseCategory {
    const val RENT = "rent"
    const val ELECTRICITY = "electricity"
    const val WATER = "water"
    const val WIFI = "wifi"
    const val SUPPLIES = "supplies"
    const val OTHER = "other"

    val all: List<String> = listOf(RENT, ELECTRICITY, WATER, WIFI, SUPPLIES, OTHER)
}

object SplitType {
    const val EQUAL = "equal"
    const val RATIO = "ratio"
    const val CUSTOM = "custom"
}
