package com.homie.app.core.data.session

import kotlinx.coroutines.flow.StateFlow

sealed interface SessionState {
    data object SignedOut : SessionState
    data class SignedIn(val uid: String) : SessionState
}

/** Single source of "who is the current user" for every module. */
interface SessionRepository {
    val state: StateFlow<SessionState>

    /** Current user id, or null when signed out. */
    fun currentUserIdOrNull(): String? = (state.value as? SessionState.SignedIn)?.uid

    fun signOut()

    /** True when the app must show a sign-in screen while [state] is signed out (real Firebase auth or mock login). */
    val requiresSignIn: Boolean get() = false

    /** True only for the debug-only mock login session (see DemoSessionRepository). */
    val isMockLogin: Boolean get() = false

    /** Mock login only: signs in as the demo user. No-op elsewhere. */
    fun signInAsDemo() {}
}
