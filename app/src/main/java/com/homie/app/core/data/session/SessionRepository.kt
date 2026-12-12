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
}
