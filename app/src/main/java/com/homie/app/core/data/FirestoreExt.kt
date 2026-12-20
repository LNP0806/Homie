package com.homie.app.core.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Ends a listener flow after a snapshot error. Signing out revokes access while screens still listen, and the resulting
 * PERMISSION_DENIED is expected teardown, so it completes the flow normally instead of crashing every collector.
 */
fun SendChannel<*>.closeListener(error: Exception) {
    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val signedOutDenial = error is FirebaseFirestoreException &&
        error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
        currentUser == null
    close(if (signedOutDenial) null else error)
}

/** Realtime list of documents; the flow fails with the Firestore exception and removes its listener on cancel. */
inline fun <reified T : Any> Query.asFlow(): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            closeListener(error)
        } else if (snapshot != null) {
            val mapped = runCatching { snapshot.toObjects(T::class.java) }
            mapped.onSuccess { trySend(it) }.onFailure { close(it) }
        }
    }
    awaitClose { registration.remove() }
}

/** Realtime single document, or null when it does not exist. */
inline fun <reified T : Any> DocumentReference.asFlow(): Flow<T?> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            closeListener(error)
        } else if (snapshot != null) {
            val mapped = runCatching { snapshot.toObject(T::class.java) }
            mapped.onSuccess { trySend(it) }.onFailure { close(it) }
        }
    }
    awaitClose { registration.remove() }
}

/** Runs a one-shot operation and maps any failure to [AppResult.Error]; cancellation is rethrown. */
suspend fun <T> firestoreCall(block: suspend () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error(e.message ?: "Đã xảy ra lỗi, vui lòng thử lại", e)
    }
