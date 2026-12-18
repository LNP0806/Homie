package com.homie.app.feature.matching.call

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.closeListener
import com.homie.app.core.domain.AppResult
import com.homie.app.feature.matching.data.firestore.asSnapshotFlow
import com.homie.app.feature.matching.data.firestore.cloudCall
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val CALLS = "calls"
private const val CALLER_CANDIDATES = "callerCandidates"
private const val CALLEE_CANDIDATES = "calleeCandidates"

/** `calls/{id}` with ICE candidates in two subcollections; rules in firestore.rules keep it between the two users. */
class FirestoreCallRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : CallRepository {

    override val isAvailable: Boolean = true

    private fun calls() = db.collection(CALLS)

    private fun DocumentSnapshot.toCall(): Call? =
        if (!exists()) null else getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
            callFromFields(id, it).copy(pendingWrite = metadata.hasPendingWrites())
        }

    override suspend fun createCall(
        callerId: String, calleeId: String, conversationId: String, type: String, offerSdp: String,
        callerCameraOn: Boolean
    ): AppResult<Call> = cloudCall {
        val ref = calls().document()
        val call = Call(
            id = ref.id, callerId = callerId, calleeId = calleeId, conversationId = conversationId, type = type,
            offerSdp = offerSdp, callerCameraOn = callerCameraOn, createdAt = clock(),
            // The device time above is only an estimate until the server stamps the document.
            pendingWrite = true
        )
        // The server time is the order of calls for the crossed-calls rule; the rules require it to equal request.time.
        ref.set(call.toFields() + ("createdAt" to FieldValue.serverTimestamp())).await()
        call
    }

    override fun observeCall(callId: String): Flow<Call?> =
        calls().document(callId).asSnapshotFlow().map { it.toCall() }

    override fun observeIncomingRinging(uid: String): Flow<List<Call>> =
        calls().whereEqualTo("calleeId", uid).whereEqualTo("status", CallStatus.RINGING).asSnapshotFlow()
            .map { docs -> docs.mapNotNull { it.toCall() } }

    override suspend fun findRingingCall(callerId: String, calleeId: String): Call? =
        calls().whereEqualTo("calleeId", calleeId).whereEqualTo("callerId", callerId)
            .whereEqualTo("status", CallStatus.RINGING).get().await()
            .documents.mapNotNull { it.toCall() }.minWithOrNull(compareBy<Call>({ it.createdAt }, { it.id }))

    override suspend fun accept(callId: String, answerSdp: String, calleeCameraOn: Boolean): AppResult<Unit> =
        cloudCall {
            calls().document(callId).update(
                mapOf(
                    "status" to CallStatus.ACCEPTED,
                    "answerSdp" to answerSdp,
                    "calleeCameraOn" to calleeCameraOn,
                    "answeredAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun finish(
        call: Call, status: String, from: Set<String>, endedBy: String, reason: CallEndReason,
        durationSec: Int, writeLog: Boolean
    ): AppResult<Boolean> = cloudCall {
        val callRef = calls().document(call.id)
        val conversationRef = db.collection(FirestoreCollections.CONVERSATIONS).document(call.conversationId)
        // Deterministic id: a second log row for the same call would be an update of this document, which the rules deny.
        val messageRef = conversationRef.collection(FirestoreCollections.MESSAGES).document("call_${call.id}")
        db.runTransaction { tx ->
            val current = tx.get(callRef)
            if (!current.exists() || current.getString("status") !in from) return@runTransaction false
            tx.update(
                callRef,
                mapOf(
                    "status" to status,
                    "endedBy" to endedBy,
                    "endReason" to reason.stored,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "durationSec" to durationSec,
                    "logWritten" to writeLog
                )
            )
            if (writeLog) {
                val outcome = outcomeFor(status, accepted = current.getString("status") == CallStatus.ACCEPTED)
                val text = callLogText(call.type, outcome, durationSec)
                val now = clock()
                tx.set(
                    messageRef,
                    mapOf(
                        "id" to messageRef.id,
                        "conversationId" to call.conversationId,
                        "senderId" to endedBy,
                        "type" to "call",
                        "content" to text,
                        "callId" to call.id,
                        "callType" to call.type,
                        "outcome" to outcome,
                        "durationSec" to durationSec,
                        "mediaUrl" to null,
                        "sharedListingId" to null,
                        "isRecalled" to false,
                        "seenBy" to listOf(endedBy),
                        "createdAt" to now
                    )
                )
                tx.update(conversationRef, mapOf("lastMessage" to text, "lastMessageTimestamp" to now))
            }
            true
        }.await()
    }

    override suspend fun setCameraOn(callId: String, role: CallRole, on: Boolean): AppResult<Unit> = cloudCall {
        val field = if (role == CallRole.CALLER) "callerCameraOn" else "calleeCameraOn"
        calls().document(callId).update(field, on).await()
    }

    private fun candidates(callId: String, role: CallRole) =
        calls().document(callId).collection(if (role == CallRole.CALLER) CALLER_CANDIDATES else CALLEE_CANDIDATES)

    override suspend fun addCandidate(callId: String, role: CallRole, candidate: IceCandidateData): AppResult<Unit> =
        cloudCall { candidates(callId, role).add(candidate.toFields()).await(); Unit }

    override fun observeCandidates(callId: String, role: CallRole): Flow<IceCandidateData> = callbackFlow {
        val registration = candidates(callId, role).addSnapshotListener { snapshot, error ->
            if (error != null) {
                closeListener(error)
            } else if (snapshot != null) {
                snapshot.documentChanges.filter { it.type == DocumentChange.Type.ADDED }.forEach { change ->
                    change.document.data.let(::candidateFromFields)?.let { trySend(it) }
                }
            }
        }
        awaitClose { registration.remove() }
    }
}
