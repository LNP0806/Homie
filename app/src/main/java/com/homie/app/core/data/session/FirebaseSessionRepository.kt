package com.homie.app.core.data.session

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Session backed by Firebase Auth.
 * Updates [_state] synchronously on AuthStateListener and signOut() and reads [auth.currentUser]
 * directly in [currentUserIdOrNull] so post-login navigation never observes a stale null uid.
 */
class FirebaseSessionRepository(
    private val auth: FirebaseAuth,
    @Suppress("UNUSED_PARAMETER") scope: CoroutineScope
) : SessionRepository {

    private val _state = MutableStateFlow(auth.currentUser.toSessionState())
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _state.value = firebaseAuth.currentUser.toSessionState()
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    override fun currentUserIdOrNull(): String? = auth.currentUser?.uid

    override val requiresSignIn: Boolean get() = true

    override fun signOut() {
        auth.signOut()
        _state.value = SessionState.SignedOut
    }
}

private fun FirebaseUser?.toSessionState(): SessionState =
    if (this == null) SessionState.SignedOut else SessionState.SignedIn(uid)
