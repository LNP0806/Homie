package com.homie.app.feature.matching.call

import com.google.firebase.Timestamp

object CallType {
    const val VOICE = "voice"
    const val VIDEO = "video"
}

/** Values of `calls/{id}.status`. */
object CallStatus {
    const val RINGING = "ringing"
    const val ACCEPTED = "accepted"
    const val DECLINED = "declined"
    const val MISSED = "missed"
    const val BUSY = "busy"
    const val ENDED = "ended"
    const val CANCELLED = "cancelled"

    val terminal = setOf(DECLINED, MISSED, BUSY, ENDED, CANCELLED)
}

/** Values of the `outcome` field of a `type == "call"` chat message. */
object CallOutcome {
    const val COMPLETED = "completed"
    const val MISSED = "missed"
    const val DECLINED = "declined"
    const val BUSY = "busy"
}

enum class CallEndReason(val stored: String) {
    HungUp("hung_up"), Declined("declined"), NoAnswer("no_answer"), Busy("busy"), Unreachable("unreachable"),
    Lost("lost"), Blocked("blocked"), Cancelled("cancelled");

    companion object {
        fun fromStored(value: String?): CallEndReason = entries.firstOrNull { it.stored == value } ?: HungUp
    }
}

enum class CallRole { CALLER, CALLEE }

/** Document `calls/{callId}`; times are epoch millis (server time once the write is acknowledged). */
data class Call(
    val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val conversationId: String = "",
    val type: String = CallType.VOICE,
    val status: String = CallStatus.RINGING,
    val offerSdp: String = "",
    val answerSdp: String = "",
    val callerCameraOn: Boolean = false,
    val calleeCameraOn: Boolean = false,
    val createdAt: Long = 0L,
    val answeredAt: Long = 0L,
    val endedAt: Long = 0L,
    val endedBy: String = "",
    val endReason: String = "",
    val durationSec: Int = 0,
    val logWritten: Boolean = false,
    /** Not stored: true while this snapshot still holds a local write the server has not acknowledged. */
    val pendingWrite: Boolean = false
) {
    /** Sorted `uidA_uidB`, identical for both directions of the same pair. */
    val pairKey: String get() = pairKeyOf(callerId, calleeId)

    fun peerOf(uid: String): String = if (uid == callerId) calleeId else callerId
    fun roleOf(uid: String): CallRole = if (uid == callerId) CallRole.CALLER else CallRole.CALLEE
}

fun pairKeyOf(a: String, b: String): String = listOf(a, b).sorted().joinToString("_")

/** One ICE candidate exchanged through `calls/{id}/callerCandidates|calleeCandidates`. */
data class IceCandidateData(val sdpMid: String?, val sdpMLineIndex: Int, val sdp: String)

/** Earlier call wins: server time first, the smaller id breaks a tie (design decision 5). */
fun isEarlier(a: Call, b: Call): Boolean =
    if (a.createdAt != b.createdAt) a.createdAt < b.createdAt else a.id < b.id

/** "3:12" for 192 seconds. */
fun formatDuration(totalSec: Int): String = "%d:%02d".format(totalSec / 60, totalSec % 60)

/** Vietnamese text of the call-log row; also stored in the message `content` for older clients. */
fun callLogText(callType: String, outcome: String, durationSec: Int): String {
    val video = callType == CallType.VIDEO
    return when (outcome) {
        CallOutcome.COMPLETED -> (if (video) "Cuộc gọi video" else "Cuộc gọi thoại") + " · " + formatDuration(durationSec)
        CallOutcome.MISSED -> if (video) "Cuộc gọi video nhỡ" else "Cuộc gọi nhỡ"
        CallOutcome.DECLINED -> "Đã từ chối"
        CallOutcome.BUSY -> "Máy bận"
        else -> "Cuộc gọi"
    }
}

/**
 * Outcome stored in the log row for a call that ended with [status]. A call that was [accepted] is completed even when
 * it lasted under a second ("· 0:00"); only a call nobody answered is missed.
 */
fun outcomeFor(status: String, accepted: Boolean): String = when (status) {
    CallStatus.DECLINED -> CallOutcome.DECLINED
    CallStatus.BUSY -> CallOutcome.BUSY
    CallStatus.ENDED -> if (accepted) CallOutcome.COMPLETED else CallOutcome.MISSED
    else -> CallOutcome.MISSED
}

// ---- Firestore field mapping (pure, unit-tested) ----

/** Epoch millis of a Firestore time value (Timestamp, or a plain number), 0 when absent. */
internal fun millisOf(value: Any?): Long = when (value) {
    is Timestamp -> value.seconds * 1000 + value.nanoseconds / 1_000_000
    is Number -> value.toLong()
    else -> 0L
}

internal fun Call.toFields(): Map<String, Any?> = mapOf(
    "id" to id,
    "callerId" to callerId,
    "calleeId" to calleeId,
    "conversationId" to conversationId,
    "pairKey" to pairKey,
    "type" to type,
    "status" to status,
    "offerSdp" to offerSdp,
    "answerSdp" to answerSdp,
    "callerCameraOn" to callerCameraOn,
    "calleeCameraOn" to calleeCameraOn,
    "answeredAt" to null,
    "endedAt" to null,
    "endedBy" to endedBy,
    "endReason" to endReason,
    "durationSec" to durationSec,
    "logWritten" to logWritten
)

internal fun callFromFields(id: String, data: Map<String, Any?>): Call = Call(
    id = id,
    callerId = data["callerId"] as? String ?: "",
    calleeId = data["calleeId"] as? String ?: "",
    conversationId = data["conversationId"] as? String ?: "",
    type = data["type"] as? String ?: CallType.VOICE,
    status = data["status"] as? String ?: CallStatus.RINGING,
    offerSdp = data["offerSdp"] as? String ?: "",
    answerSdp = data["answerSdp"] as? String ?: "",
    callerCameraOn = data["callerCameraOn"] as? Boolean ?: false,
    calleeCameraOn = data["calleeCameraOn"] as? Boolean ?: false,
    createdAt = millisOf(data["createdAt"]),
    answeredAt = millisOf(data["answeredAt"]),
    endedAt = millisOf(data["endedAt"]),
    endedBy = data["endedBy"] as? String ?: "",
    endReason = data["endReason"] as? String ?: "",
    durationSec = (data["durationSec"] as? Number)?.toInt() ?: 0,
    logWritten = data["logWritten"] as? Boolean ?: false
)

internal fun IceCandidateData.toFields(): Map<String, Any?> =
    mapOf("sdpMid" to sdpMid, "sdpMLineIndex" to sdpMLineIndex, "sdp" to sdp)

internal fun candidateFromFields(data: Map<String, Any?>): IceCandidateData? {
    val sdp = data["sdp"] as? String ?: return null
    return IceCandidateData(data["sdpMid"] as? String, (data["sdpMLineIndex"] as? Number)?.toInt() ?: 0, sdp)
}
