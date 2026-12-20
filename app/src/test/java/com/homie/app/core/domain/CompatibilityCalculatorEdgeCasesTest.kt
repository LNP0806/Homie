package com.homie.app.core.domain

import com.homie.app.core.model.LifestyleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityCalculatorEdgeCasesTest {

    @Test
    fun nanAndInfinityTraitsAndWeights_stayFiniteAndInRange() {
        val a = LifestyleProfile(
            sleepSchedule = Double.NaN,
            cleanliness = Double.POSITIVE_INFINITY,
            smokingTolerance = Double.NEGATIVE_INFINITY,
            weightSleep = Double.NaN,
            weightCleanliness = Double.POSITIVE_INFINITY,
            weightNoise = Double.NEGATIVE_INFINITY
        )
        val b = LifestyleProfile(
            sleepSchedule = 0.5,
            cleanliness = 1.0,
            smokingTolerance = 0.0,
            weightSleep = 0.0,
            weightCleanliness = 0.0,
            weightNoise = 0.0
        )

        val result = CompatibilityCalculator.calculate(a, b)
        assertTrue(result.overallScorePercent in 0..100)
        assertTrue(result.criteriaScores.values.all { it in 0..100 })
        assertTrue(result.hardConstraintsPassed)
    }

    @Test
    fun blankGenderStrings_treatedAsAnyWithoutFalsePenalty() {
        val a = LifestyleProfile(preferredGender = "female")
        val b = LifestyleProfile(preferredGender = "  ")

        val result = CompatibilityCalculator.calculate(a, b, genderA = "", genderB = "   ")
        assertTrue(result.hardConstraintsPassed)
        assertTrue(result.hardConstraintIssues.isEmpty())
        assertEquals(100, result.overallScorePercent)
    }

    @Test
    fun mismatchedExplicitGender_appliesHardConstraintPenalty() {
        val a = LifestyleProfile(preferredGender = "FEMALE ")
        val b = LifestyleProfile(preferredGender = "any")

        val result = CompatibilityCalculator.calculate(a, b, genderA = "female", genderB = " male ")
        assertFalse(result.hardConstraintsPassed)
        assertEquals(70, result.overallScorePercent)
    }

    @Test
    fun invertedBudgetMinGreaterThanMax_isNormalizedBeforeOverlapCheck() {
        val a = LifestyleProfile(minBudgetVnd = 4_000_000L, maxBudgetVnd = 2_000_000L)
        val b = LifestyleProfile(minBudgetVnd = 3_000_000L, maxBudgetVnd = 5_000_000L)

        val result = CompatibilityCalculator.calculate(a, b)
        assertTrue(result.hardConstraintsPassed)
    }

    @Test
    fun preferredDistricts_matchesIgnoringCaseAndWhitespace() {
        val a = LifestyleProfile(preferredDistricts = listOf("  Quận 5  ", "Thủ Đức"))
        val b = LifestyleProfile(preferredDistricts = listOf("quận 5"))

        val result = CompatibilityCalculator.calculate(a, b)
        assertTrue(result.hardConstraintsPassed)
    }

    @Test
    fun allZeroWeights_stillProduceValidScore() {
        val a = LifestyleProfile(
            sleepSchedule = 0.8, cleanliness = 0.8, smokingTolerance = 0.8,
            petTolerance = 0.8, cookingFrequency = 0.8, guestFrequency = 0.8, noiseTolerance = 0.8,
            weightSleep = 0.0, weightCleanliness = 0.0, weightSmoking = 0.0,
            weightPets = 0.0, weightCooking = 0.0, weightGuests = 0.0, weightNoise = 0.0
        )
        val b = a.copy()

        val result = CompatibilityCalculator.calculate(a, b)
        assertEquals(100, result.overallScorePercent)
    }
}
