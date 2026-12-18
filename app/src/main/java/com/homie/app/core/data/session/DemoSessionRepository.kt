package com.homie.app.core.data.session

import com.homie.app.core.data.fake.DEMO_USER_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Used when Firebase is not configured. By default always signed in as [DEMO_USER_ID].
 * With [mockLogin] (debug builds) it starts signed out and supports [signInAsDemo] / [signOut].
 */
class DemoSessionRepository(private val mockLogin: Boolean = false) : SessionRepository {
    private val _state = MutableStateFlow<SessionState>(
        if (mockLogin) SessionState.SignedOut else SessionState.SignedIn(DEMO_USER_ID)
    )
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    override val requiresSignIn: Boolean get() = mockLogin

    override val isMockLogin: Boolean get() = mockLogin

    override fun signInAsDemo() {
        if (mockLogin) _state.value = SessionState.SignedIn(DEMO_USER_ID)
    }

    override fun signOut() {
        // Without mock login the demo user cannot sign out; keeps demo screens usable.
        if (mockLogin) _state.value = SessionState.SignedOut
    }
}
