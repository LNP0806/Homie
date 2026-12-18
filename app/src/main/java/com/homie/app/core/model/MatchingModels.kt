package com.homie.app.core.model

import com.google.firebase.firestore.PropertyName

/**
 * Firestore documents for Matching & Communication module.
 */
data class MatchRequest(
    val id: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val listingId: String? = null,
    val compatibilityScore: Int = 0,
    val message: String = "",
    val status: String = "pending", // pending | accepted | declined | cancelled
    val createdAt: Long = System.currentTimeMillis()
)

data class Match(
    val id: String = "",
    val userIds: List<String> = emptyList(),
    val listingId: String? = null,
    val compatibilityScore: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class Conversation(
    val id: String = "",
    val participantIds: List<String> = emptyList(),
    @get:PropertyName("isGroup") @set:PropertyName("isGroup") var isGroup: Boolean = false,
    val squadId: String? = null,
    val title: String = "",
    val lastMessage: String = "",
    val lastMessageTimestamp: Long = System.currentTimeMillis(),
    val unreadCountByUser: Map<String, Int> = emptyMap()
)

data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val type: String = "text", // text | image | location | listing_card | call
    val content: String = "",
    val mediaUrl: String? = null,
    val sharedListingId: String? = null,
    @get:PropertyName("isRecalled") @set:PropertyName("isRecalled") var isRecalled: Boolean = false,
    val seenBy: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    /** type == "call" only: voice | video, completed | missed | declined | busy, and the connected seconds. */
    val callType: String? = null,
    val callOutcome: String? = null,
    val callDurationSec: Int = 0
)

data class Squad(
    val id: String = "",
    val name: String = "",
    val leaderId: String = "",
    val memberIds: List<String> = emptyList(),
    val targetBudgetVnd: Long = 0L,
    val targetDistricts: List<String> = emptyList(),
    val pinnedListingIds: List<String> = emptyList(),
    val status: String = "searching", // searching | converted_to_household | disbanded
    val createdAt: Long = System.currentTimeMillis()
)

data class Appointment(
    val id: String = "",
    val listingId: String = "",
    val hostUserId: String = "",
    val guestUserId: String = "",
    val scheduledAt: Long = 0L,
    val location: String = "",
    val note: String = "",
    val status: String = "pending", // pending | confirmed | rescheduled | completed | cancelled
    val checkedIn: Boolean = false,
    val outcomeNote: String = ""
)

/**
 * Firestore document: swipes/{fromUid}_{toUid}
 */
data class Swipe(
    val id: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val action: String = "like", // like | pass | super_like
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Firestore document: ai_chats/{sessionId}/messages/{messageId}
 */
data class AiChatMessage(
    val id: String = "",
    val sessionId: String = "",
    val role: String = "user", // user | assistant
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
