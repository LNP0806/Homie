package com.homie.app.navigation

import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.data.session.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartRouteTest {
    @Test fun signedOutStartsAtAuth() = assertEquals(HomieRoutes.ONBOARDING_AUTH, startRouteFor(false))

    @Test fun signedInStartsAtHome() = assertEquals(HomieRoutes.HOME_FEED, startRouteFor(true))

    @Test fun plainDemoNeverRequiresSignIn() {
        assertFalse(DemoSessionRepository(mockLogin = false).requiresSignIn)
    }

    @Test fun mockLoginRequiresSignInAndStartsSignedOut() {
        val repo = DemoSessionRepository(mockLogin = true)
        assertTrue(repo.requiresSignIn)
        assertEquals(SessionState.SignedOut, repo.state.value)
    }
}
