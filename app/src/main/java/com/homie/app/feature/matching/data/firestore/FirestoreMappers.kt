package com.homie.app.feature.matching.data.firestore

import com.homie.app.feature.matching.data.conversationIdFor

/** Id of the match of two users, the same whichever order they are given; mirrors `pairId` in firestore.rules. */
internal fun matchIdFor(userA: String, userB: String): String =
    "match_" + listOf(userA, userB).sorted().joinToString("_")

/** Id of the request a swipe generates; the reverse swipe's `createdAt` lets the other side find it again. */
internal fun swipeRequestId(fromUserId: String, toUserId: String, swipeCreatedAt: Long): String =
    "req_${fromUserId}_${toUserId}_$swipeCreatedAt"

// Documents are written as maps with the exact field names of the core models and firestore.rules,
// so Kotlin getter naming of `isXxx` properties never changes what is stored.

internal fun swipeMap(id: String, from: String, to: String, action: String, now: Long): Map<String, Any?> =
    mapOf("id" to id, "fromUserId" to from, "toUserId" to to, "action" to action, "createdAt" to now)

internal fun requestMap(id: String, from: String, to: String, score: Int, now: Long): Map<String, Any?> =
    mapOf(
        "id" to id,
        "fromUserId" to from,
        "toUserId" to to,
        "listingId" to null,
        "compatibilityScore" to score,
        "message" to "",
        "status" to "pending",
        "createdAt" to now
    )

internal fun matchMap(userA: String, userB: String, score: Int, now: Long, requestId: String? = null): Map<String, Any?> =
    buildMap {
        put("id", matchIdFor(userA, userB))
        put("userIds", listOf(userA, userB).sorted())
        put("listingId", null)
        put("compatibilityScore", score)
        put("createdAt", now)
        if (requestId != null) put("requestId", requestId)
    }

internal fun conversationMap(userA: String, userB: String, now: Long): Map<String, Any?> =
    mapOf(
        "id" to conversationIdFor(userA, userB),
        "participantIds" to listOf(userA, userB).sorted(),
        "isGroup" to false,
        "squadId" to null,
        "title" to "",
        "lastMessage" to "",
        "lastMessageTimestamp" to now,
        "unreadCountByUser" to emptyMap<String, Int>()
    )
