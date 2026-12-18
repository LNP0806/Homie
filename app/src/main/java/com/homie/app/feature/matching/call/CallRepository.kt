package com.homie.app.feature.matching.call

import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject

const val CALLS_NEED_SERVER_MESSAGE = "Gọi điện cần kết nối máy chủ (Firebase)."

/** Signalling store of 1-1 calls (`calls/{id}`); media itself flows peer to peer. */
interface CallRepository {
    /** False when there is no backend (FAKE mode): the UI then explains instead of calling. */
    val isAvailable: Boolean

    /** Creates the call; the caller is [callerId]. The server rejects it for blocked pairs or strangers. */
    suspend fun createCall(
        callerId: String,
        calleeId: String,
        conversationId: String,
        type: String,
        offerSdp: String,
        callerCameraOn: Boolean
    ): AppResult<Call>

    fun observeCall(callId: String): Flow<Call?>

    /** Calls to [uid] that are ringing now. */
    fun observeIncomingRinging(uid: String): Flow<List<Call>>

    /** A ringing call from [callerId] to [calleeId], or null. */
    suspend fun findRingingCall(callerId: String, calleeId: String): Call?

    suspend fun accept(callId: String, answerSdp: String, calleeCameraOn: Boolean): AppResult<Unit>

    /**
     * Moves the call into the terminal [status] only when its current status is one of [from]; in the same
     * transaction it writes the single call-log chat row when [writeLog] is set. Returns true when this call
     * wrote the terminal state, false when the call had already ended (or was not in [from]).
     */
    suspend fun finish(
        call: Call,
        status: String,
        from: Set<String>,
        endedBy: String,
        reason: CallEndReason,
        durationSec: Int,
        writeLog: Boolean
    ): AppResult<Boolean>

    suspend fun setCameraOn(callId: String, role: CallRole, on: Boolean): AppResult<Unit>

    suspend fun addCandidate(callId: String, role: CallRole, candidate: IceCandidateData): AppResult<Unit>

    /** Candidates written by [role]; every candidate is emitted once, including ones written before collecting. */
    fun observeCandidates(callId: String, role: CallRole): Flow<IceCandidateData>
}

/** FAKE mode: there is no server to signal through, so nothing is created or simulated. */
class FakeCallRepository @Inject constructor() : CallRepository {
    override val isAvailable: Boolean = false

    override suspend fun createCall(
        callerId: String, calleeId: String, conversationId: String, type: String, offerSdp: String,
        callerCameraOn: Boolean
    ): AppResult<Call> = AppResult.Error(CALLS_NEED_SERVER_MESSAGE)

    override fun observeCall(callId: String): Flow<Call?> = emptyFlow()
    override fun observeIncomingRinging(uid: String): Flow<List<Call>> = emptyFlow()
    override suspend fun findRingingCall(callerId: String, calleeId: String): Call? = null

    override suspend fun accept(callId: String, answerSdp: String, calleeCameraOn: Boolean): AppResult<Unit> =
        AppResult.Error(CALLS_NEED_SERVER_MESSAGE)

    override suspend fun finish(
        call: Call, status: String, from: Set<String>, endedBy: String, reason: CallEndReason,
        durationSec: Int, writeLog: Boolean
    ): AppResult<Boolean> = AppResult.Error(CALLS_NEED_SERVER_MESSAGE)

    override suspend fun setCameraOn(callId: String, role: CallRole, on: Boolean): AppResult<Unit> =
        AppResult.Error(CALLS_NEED_SERVER_MESSAGE)

    override suspend fun addCandidate(callId: String, role: CallRole, candidate: IceCandidateData): AppResult<Unit> =
        AppResult.Error(CALLS_NEED_SERVER_MESSAGE)

    override fun observeCandidates(callId: String, role: CallRole): Flow<IceCandidateData> = emptyFlow()
}
