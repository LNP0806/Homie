package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.DocumentSnapshot
import com.homie.app.core.model.ChatMessage
import com.homie.app.core.model.Conversation
import com.homie.app.core.model.User

// Models with `isXxx` Boolean properties are read by hand: Kotlin exposes them through `isXxx()` getters, which the
// Firestore POJO mapper names `xxx`, so the stored `isRecalled` / `isGroup` fields would not map back reliably.

internal fun DocumentSnapshot.toChatMessage(): ChatMessage? =
    if (!exists()) {
        null
    } else {
        ChatMessage(
            id = id,
            conversationId = getString("conversationId").orEmpty(),
            senderId = getString("senderId").orEmpty(),
            type = getString("type") ?: "text",
            content = getString("content").orEmpty(),
            mediaUrl = getString("mediaUrl"),
            sharedListingId = getString("sharedListingId"),
            isRecalled = getBoolean("isRecalled") ?: false,
            seenBy = (get("seenBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            createdAt = getLong("createdAt") ?: 0L,
            callType = getString("callType"),
            callOutcome = getString("outcome"),
            callDurationSec = getLong("durationSec")?.toInt() ?: 0
        )
    }

internal fun DocumentSnapshot.toConversation(): Conversation? =
    if (!exists()) {
        null
    } else {
        Conversation(
            id = id,
            participantIds = (get("participantIds") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            isGroup = getBoolean("isGroup") ?: false,
            squadId = getString("squadId"),
            title = getString("title").orEmpty(),
            lastMessage = getString("lastMessage").orEmpty(),
            lastMessageTimestamp = getLong("lastMessageTimestamp") ?: 0L,
            unreadCountByUser = (get("unreadCountByUser") as? Map<*, *>)
                ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toInt() ?: 0) } }
                ?.toMap().orEmpty()
        )
    }

/** The POJO mapper reads `isProfileVisible` as `profileVisible` and so never sees the stored field; read it by hand. */
internal fun DocumentSnapshot.toUser(): User? =
    toObject(User::class.java)?.copy(uid = id, isProfileVisible = getBoolean("isProfileVisible") ?: true)
