package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.closeListener
import com.homie.app.core.data.firestoreCall
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import com.google.android.gms.tasks.Task

/** Thrown for a rule of the module that is checked before touching the server; the message is shown to the user. */
internal class MatchingException(message: String) : Exception(message)

internal fun fail(message: String): Nothing = throw MatchingException(message)

/** Same as `firestoreCall`, but turns Firestore status codes into Vietnamese messages for the user. */
internal suspend fun <T> cloudCall(block: suspend () -> T): AppResult<T> =
    when (val result = firestoreCall(block)) {
        is AppResult.Error -> result.copy(message = friendlyMessage(result.cause) ?: result.message)
        else -> result
    }

internal fun friendlyMessage(cause: Throwable?): String? =
    (cause as? FirebaseFirestoreException)?.let {
        when (it.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Bạn không có quyền thực hiện thao tác này"
            FirebaseFirestoreException.Code.UNAVAILABLE -> "Không có kết nối mạng, vui lòng thử lại"
            FirebaseFirestoreException.Code.NOT_FOUND -> "Không tìm thấy dữ liệu"
            FirebaseFirestoreException.Code.ABORTED -> "Thao tác bị gián đoạn, vui lòng thử lại"
            else -> null
        }
    }

/**
 * How long a plain write waits for the server before it is treated as queued. Firestore never completes a write
 * task while offline; the write stays in the local cache and the realtime listeners already show it.
 * A rejection by the rules arrives well inside this window and fails the call.
 */
internal const val WRITE_ACK_TIMEOUT_MS = 4_000L

// shortcut: a write with no server ack within WRITE_ACK_TIMEOUT_MS counts as success, so a later server rejection
// silently reverts the local state; upgrade to surfacing late rejections (e.g. a write-failed event) when users report lost writes.
internal suspend fun Task<Void>.awaitAck() {
    withTimeoutOrNull(WRITE_ACK_TIMEOUT_MS) { await() }
}

/** Realtime single document as a raw snapshot (the snapshot exists() is false when it is missing). */
internal fun DocumentReference.asSnapshotFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            closeListener(error)
        } else if (snapshot != null) {
            trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/** Realtime documents of a query as raw snapshots, for records that have no model class. */
internal fun Query.asSnapshotFlow(): Flow<List<DocumentSnapshot>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            closeListener(error)
        } else if (snapshot != null) {
            trySend(snapshot.documents)
        }
    }
    awaitClose { registration.remove() }
}

internal fun isPermissionDenied(cause: Throwable): Boolean =
    cause is FirebaseFirestoreException && cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

/**
 * Re-subscribes after PERMISSION_DENIED, up to [maxRetries] times. A child listener (squad_votes) whose rules read the
 * parent document is rejected when it starts before that parent write has reached the server; a moment later it works.
 */
internal fun <T> Flow<T>.retryOnPermissionDenied(
    maxRetries: Int = 5,
    delayMs: Long = 400L,
    isDenied: (Throwable) -> Boolean = ::isPermissionDenied
): Flow<T> =
    retryWhen { cause, attempt ->
        if (isDenied(cause) && attempt < maxRetries) {
            delay(delayMs)
            true
        } else {
            false
        }
    }

private const val WHERE_IN_LIMIT = 10

/** Users by id; ids without a document are absent from the map. */
internal suspend fun FirebaseFirestore.loadUsers(ids: Collection<String>): Map<String, User> =
    ids.filter { it.isNotBlank() }.distinct().chunked(WHERE_IN_LIMIT).flatMap { chunk ->
        collection(FirestoreCollections.USERS)
            .whereIn(FieldPath.documentId(), chunk)
            .get().await()
            .documents.mapNotNull { doc -> doc.toUser() }
    }.associateBy { it.uid }

/** Users resolved once and reused while a flow runs, so each snapshot does not re-read the same profiles. */
internal class UserCache(private val db: FirebaseFirestore) {
    private val users = HashMap<String, User>()

    suspend fun resolve(ids: Collection<String>): Map<String, User> {
        val missing = ids.filter { it !in users }
        if (missing.isNotEmpty()) users += db.loadUsers(missing)
        return ids.mapNotNull { id -> users[id]?.let { id to it } }.toMap()
    }
}

internal suspend fun FirebaseFirestore.loadProfile(uid: String): LifestyleProfile =
    collection(FirestoreCollections.LIFESTYLE_PROFILES).document(uid).get().await()
        .toObject(LifestyleProfile::class.java) ?: LifestyleProfile(uid = uid)
