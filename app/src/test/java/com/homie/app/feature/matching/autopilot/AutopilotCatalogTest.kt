package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutopilotCatalogTest {

    @Test
    fun hasTwentyOneUniqueScreens() {
        assertEquals(21, AutopilotCatalog.screens.size)
        assertEquals(21, AutopilotCatalog.screens.map { it.id }.toSet().size)
        assertEquals(21, AutopilotCatalog.screens.map { it.route }.toSet().size)
    }

    @Test
    fun excludesAdminOnboardingAndArgumentRoutes() {
        val routes = AutopilotCatalog.screens.map { it.route }
        assertTrue(routes.none { it.startsWith("admin/") })
        assertFalse(HomieRoutes.ONBOARDING_AUTH in routes)
        assertTrue(routes.none { '{' in it })
    }

    @Test
    fun lookupByIdAndUnknown() {
        assertEquals(HomieRoutes.APPOINTMENTS, AutopilotCatalog.find("appointments")?.route)
        assertEquals("Lịch hẹn", AutopilotCatalog.find("appointments")?.label)
        assertNull(AutopilotCatalog.find("admin_dashboard"))
        assertNull(AutopilotCatalog.find(null))
        assertEquals(3, AutopilotCatalog.exampleCommands.size)
    }
}
