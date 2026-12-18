package com.homie.app.feature.listings.domain

import com.homie.app.core.model.Listing

data class ScamCheckResult(
    val isFlagged: Boolean,
    val reasons: List<String>
) {
    val summaryReason: String
        get() = reasons.joinToString("; ")
}

/**
 * Lightweight client-side heuristic matching Proposal-Mobile.md ("giá quá rẻ, ảnh trùng lặp, cọc trước").
 */
object ScamHeuristicDetector {

    private val suspiciousKeywords = listOf(
        "chuyển cọc trước",
        "cọc trước giữ chỗ",
        "không cần xem phòng",
        "chuyển khoản gấp",
        "giá giữ chỗ"
    )

    fun evaluate(candidate: Listing, existingListings: List<Listing> = emptyList()): ScamCheckResult {
        val reasons = mutableListOf<String>()

        val sameDistrictPrices = existingListings
            .filter {
                it.id != candidate.id &&
                    it.district.equals(candidate.district, ignoreCase = true) &&
                    it.pricePerMonthVnd > 0L
            }
            .map { it.pricePerMonthVnd }

        if (sameDistrictPrices.isNotEmpty() && candidate.pricePerMonthVnd > 0L) {
            val districtAvg = sameDistrictPrices.average()
            if (candidate.pricePerMonthVnd < districtAvg * 0.45) {
                reasons += "Giá thuê thấp bất thường so với mặt bằng khu vực ${candidate.district}"
            }
        } else if (candidate.pricePerMonthVnd in 1L..900_000L) {
            reasons += "Giá thuê thấp bất thường tại TP.HCM"
        }

        val contentLower = "${candidate.title} ${candidate.description}".lowercase()
        if (suspiciousKeywords.any { it in contentLower }) {
            reasons += "Nội dung nhắc chuyển cọc trước khi xem phòng"
        }

        if (candidate.imageUrls.isNotEmpty()) {
            val existingImageUrls = existingListings
                .filter { it.id != candidate.id }
                .flatMap { it.imageUrls }
                .toSet()
            if (candidate.imageUrls.any { it in existingImageUrls }) {
                reasons += "Phát hiện ảnh trùng lặp với tin đăng khác"
            }
        }

        return ScamCheckResult(
            isFlagged = reasons.isNotEmpty(),
            reasons = reasons
        )
    }
}
