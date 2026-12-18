package com.homie.app.feature.identity.data

/**
 * Firestore document: blocks/{blockId}
 */
data class BlockedUser(
    val id: String = "",
    val blockerId: String = "",
    val blockedUserId: String = "",
    val blockedDisplayName: String = "",
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class NotificationPreferences(
    val matchAlerts: Boolean = true,
    val chatMessages: Boolean = true,
    val appointments: Boolean = true,
    val householdUpdates: Boolean = true
)

data class PrivacyPreferences(
    val language: String = "vi",
    val notifications: NotificationPreferences = NotificationPreferences()
)
