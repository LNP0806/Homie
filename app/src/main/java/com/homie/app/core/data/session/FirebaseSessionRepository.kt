package com.homie.app.core.data.session

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.stateIn

/** Session backed by Firebase Auth; follows sign-in/sign-out through an AuthStateListener. */
class FirebaseSessionRepository(
    private val auth: FirebaseAuth,
    scope: CoroutineScope
) : SessionRepository {

    override val state: StateFlow<SessionState> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser.toSessionState())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.stateIn(scope, SharingStarted.Eagerly, auth.currentUser.toSessionState())

    override val requiresSignIn: Boolean get() = true

    override fun signOut() = auth.signOut()
}

private fun FirebaseUser?.toSessionState(): SessionState =
    if (this == null) SessionState.SignedOut else SessionState.SignedIn(uid)
