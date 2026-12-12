package com.homie.app.core.data.session

import com.homie.app.core.data.fake.DEMO_USER_ID
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoSessionRepositoryTest {

    @Test
    fun demoSession_isSignedInAsDemoUser() {
        val repo = DemoSessionRepository()

        assertEquals(SessionState.SignedIn("demo_me"), repo.state.value)
        assertEquals(DEMO_USER_ID, repo.currentUserIdOrNull())
    }

    @Test
    fun demoSession_signOutKeepsDemoUser() {
        val repo = DemoSessionRepository()

        repo.signOut()

        assertEquals(DEMO_USER_ID, repo.currentUserIdOrNull())
    }
}
