package com.homie.app.core.domain

import com.homie.app.core.model.LifestyleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityCalculatorTest {

    @Test
    fun identicalProfiles_return100Percent() {
        val profile = LifestyleProfile(
            uid = "u1",
            sleepSchedule = 0.2,
            cleanliness = 0.9,
            smokingTolerance = 0.0,
            petTolerance = 0.5,
            cookingFrequency = 0.7,
            guestFrequency = 0.2,
            noiseTolerance = 0.2,
            preferredDistricts = listOf("Quận 5", "Quận 10")
        )

        val result = CompatibilityCalculator.calculate(profile, profile.copy(uid = "u2"))

        assertEquals(100, result.overallScorePercent)
        assertTrue(result.hardConstraintsPassed)
        assertTrue(result.hardConstraintIssues.isEmpty())
    }

    @Test
    fun mismatchedBudgetAndDistricts_appliesPenaltyAndReportsIssues() {
        val profileA = LifestyleProfile(
            uid = "u1",
            minBudgetVnd = 1_500_000,
            maxBudgetVnd = 2_500_000,
            preferredDistricts = listOf("Quận 5")
        )
        val profileB = LifestyleProfile(
            uid = "u2",
            minBudgetVnd = 4_000_000,
            maxBudgetVnd = 6_000_000,
            preferredDistricts = listOf("Thủ Đức")
        )

        val result = CompatibilityCalculator.calculate(profileA, profileB)

        assertFalse(result.hardConstraintsPassed)
        assertEquals(2, result.hardConstraintIssues.size)
        assertEquals(70, result.overallScorePercent)
    }
}
