package com.homie.app.core.domain

import com.homie.app.core.model.LifestyleProfile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CompatibilityBreakdown(
    val overallScorePercent: Int,
    val criteriaScores: Map<String, Int>,
    val hardConstraintsPassed: Boolean,
    val hardConstraintIssues: List<String> = emptyList()
)

/**
 * Shared roommate compatibility algorithm described in Proposal-Mobile.md:
 * - Normalizes each lifestyle criterion to [0.0, 1.0].
 * - Computes weighted similarity using the average importance weight of both users.
 * - Evaluates hard constraints (gender preference, budget overlap, preferred districts).
 */
object CompatibilityCalculator {

    fun calculate(
        profileA: LifestyleProfile,
        profileB: LifestyleProfile,
        genderA: String = "any",
        genderB: String = "any"
    ): CompatibilityBreakdown {
        val hardIssues = mutableListOf<String>()

        if (profileA.preferredGender != "any" && genderB != "any" && profileA.preferredGender != genderB) {
            hardIssues += "Khác tiêu chí giới tính mong muốn"
        }
        if (profileB.preferredGender != "any" && genderA != "any" && profileB.preferredGender != genderA) {
            hardIssues += "Đối phương có tiêu chí giới tính khác"
        }

        val budgetOverlap = min(profileA.maxBudgetVnd, profileB.maxBudgetVnd) >=
            max(profileA.minBudgetVnd, profileB.minBudgetVnd)
        if (!budgetOverlap) {
            hardIssues += "Khoảng ngân sách không giao nhau"
        }

        val districtOverlap = profileA.preferredDistricts.isEmpty() ||
            profileB.preferredDistricts.isEmpty() ||
            profileA.preferredDistricts.any { it in profileB.preferredDistricts }
        if (!districtOverlap) {
            hardIssues += "Khu vực mong muốn không trùng nhau"
        }

        data class Criterion(val key: String, val valueA: Double, val valueB: Double, val weight: Double)

        val criteria = listOf(
            Criterion("sleep", profileA.sleepSchedule, profileB.sleepSchedule, avgWeight(profileA.weightSleep, profileB.weightSleep)),
            Criterion("cleanliness", profileA.cleanliness, profileB.cleanliness, avgWeight(profileA.weightCleanliness, profileB.weightCleanliness)),
            Criterion("smoking", profileA.smokingTolerance, profileB.smokingTolerance, avgWeight(profileA.weightSmoking, profileB.weightSmoking)),
            Criterion("pets", profileA.petTolerance, profileB.petTolerance, avgWeight(profileA.weightPets, profileB.weightPets)),
            Criterion("cooking", profileA.cookingFrequency, profileB.cookingFrequency, avgWeight(profileA.weightCooking, profileB.weightCooking)),
            Criterion("guests", profileA.guestFrequency, profileB.guestFrequency, avgWeight(profileA.weightGuests, profileB.weightGuests)),
            Criterion("noise", profileA.noiseTolerance, profileB.noiseTolerance, avgWeight(profileA.weightNoise, profileB.weightNoise))
        )

        var weightedSimilaritySum = 0.0
        var totalWeight = 0.0
        val breakdownMap = LinkedHashMap<String, Int>()

        for (c in criteria) {
            val similarity = (1.0 - abs(c.valueA.coerceIn(0.0, 1.0) - c.valueB.coerceIn(0.0, 1.0))).coerceIn(0.0, 1.0)
            breakdownMap[c.key] = (similarity * 100.0).roundToInt()
            val effectiveWeight = c.weight.coerceAtLeast(0.1)
            weightedSimilaritySum += similarity * effectiveWeight
            totalWeight += effectiveWeight
        }

        val rawPercent = if (totalWeight > 0.0) {
            (weightedSimilaritySum / totalWeight) * 100.0
        } else {
            0.0
        }

        val penalty = if (hardIssues.isEmpty()) 1.0 else 0.7
        val finalScore = (rawPercent * penalty).roundToInt().coerceIn(0, 100)

        return CompatibilityBreakdown(
            overallScorePercent = finalScore,
            criteriaScores = breakdownMap,
            hardConstraintsPassed = hardIssues.isEmpty(),
            hardConstraintIssues = hardIssues
        )
    }

    private fun avgWeight(w1: Double, w2: Double): Double =
        ((w1.coerceIn(0.0, 1.0) + w2.coerceIn(0.0, 1.0)) / 2.0)
}
