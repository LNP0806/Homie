package com.homie.app.feature.matching.data

import com.homie.app.core.domain.CompatibilityBreakdown

private val CRITERION_LABELS = mapOf(
    "sleep" to "Giờ giấc",
    "cleanliness" to "Sạch sẽ",
    "smoking" to "Hút thuốc",
    "pets" to "Thú cưng",
    "cooking" to "Nấu ăn",
    "guests" to "Khách ghé chơi",
    "noise" to "Độ ồn"
)

/** The three strongest shared criteria of a comparison, in display language. */
internal fun sharedCriteriaLabels(breakdown: CompatibilityBreakdown): List<String> =
    breakdown.criteriaScores.entries
        .sortedByDescending { it.value }
        .take(3)
        .map { CRITERION_LABELS[it.key] ?: it.key }
