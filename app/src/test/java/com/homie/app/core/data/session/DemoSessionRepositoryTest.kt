package com.homie.app.core.data.session

import com.homie.app.core.data.fake.DEMO_USER_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

class DemoSessionRepositoryMockLoginTest {

    @Test
    fun mockLogin_startsSignedOut() {
        val repo = DemoSessionRepository(mockLogin = true)

        assertEquals(SessionState.SignedOut, repo.state.value)
        assertNull(repo.currentUserIdOrNull())
    }

    @Test
    fun mockLogin_signInThenSignOutThenSignInAgain() {
        val repo = DemoSessionRepository(mockLogin = true)

        repo.signInAsDemo()
        assertEquals(SessionState.SignedIn("demo_me"), repo.state.value)

        repo.signOut()
        assertEquals(SessionState.SignedOut, repo.state.value)

        repo.signInAsDemo()
        assertEquals(DEMO_USER_ID, repo.currentUserIdOrNull())
    }
}
