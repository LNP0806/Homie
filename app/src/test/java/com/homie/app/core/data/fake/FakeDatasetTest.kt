package com.homie.app.core.data.fake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeDatasetTest {

    @Test
    fun userIds_areUnique() {
        val ids = FakeDataset.users.map { it.uid }

        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun users_includeDemoMe() {
        assertTrue(FakeDataset.users.any { it.uid == DEMO_USER_ID })
        assertEquals("demo_me", DEMO_USER_ID)
    }

    @Test
    fun everyUser_hasLifestyleProfile() {
        FakeDataset.users.forEach { user ->
            assertNotNull("missing profile for ${user.uid}", FakeDataset.profileById(user.uid))
        }
        assertEquals(FakeDataset.users.size, FakeDataset.lifestyleProfiles.size)
    }
}
