package com.homie.app.feature.identity.ui.compatibility

import com.homie.app.core.di.DataSourceMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ResolveCompatibilityTargetTest {

    @Test
    fun placeholder_inFirebaseMode_isTheSignedInUser() {
        assertEquals("me", resolveCompatibilityTarget("demo_user", "me", DataSourceMode.FIREBASE))
        assertEquals("me", resolveCompatibilityTarget("", "me", DataSourceMode.FIREBASE))
    }

    @Test
    fun placeholder_inFakeMode_keepsTheDemoPartner() {
        assertEquals("demo_linh", resolveCompatibilityTarget("demo_user", "me", DataSourceMode.FAKE))
    }

    @Test
    fun explicitTarget_isKeptInBothModes() {
        assertEquals("u2", resolveCompatibilityTarget("u2", "me", DataSourceMode.FIREBASE))
        assertEquals("u2", resolveCompatibilityTarget("u2", "me", DataSourceMode.FAKE))
    }
}
