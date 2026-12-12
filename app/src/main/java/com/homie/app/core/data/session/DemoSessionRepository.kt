package com.homie.app.core.data.session

import com.homie.app.core.data.fake.DEMO_USER_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Used when Firebase is not configured: always signed in as [DEMO_USER_ID]. */
class DemoSessionRepository : SessionRepository {
    private val _state = MutableStateFlow<SessionState>(SessionState.SignedIn(DEMO_USER_ID))
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    override fun signOut() {
        // Demo user cannot sign out; keeps demo screens usable.
    }
}
