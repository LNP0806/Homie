package com.homie.app.feature.listings.domain

import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta
import kotlin.math.max

/**
 * Pure filtering and ranking engine used by Home Feed, Search & Filter, and Map View.
 */
object ListingRanker {

    fun filterAndRank(
        items: List<ListingWithMeta>,
        criteria: ListingFilterCriteria
    ): List<ListingWithMeta> {
        val keywordLower = criteria.keyword.trim().lowercase()
        val filtered = items.asSequence()
            .filter { item ->
                val listing = item.listing
                if (criteria.type != null && listing.type != criteria.type) return@filter false
                val effectiveMaxPrice = if (criteria.maxPriceVnd >= ListingFilterCriteria.DEFAULT_MAX_PRICE_VND) {
                    Long.MAX_VALUE
                } else {
                    criteria.maxPriceVnd
                }
                if (listing.pricePerMonthVnd < criteria.minPriceVnd ||
                    listing.pricePerMonthVnd > effectiveMaxPrice
                ) {
                    return@filter false
                }
                if (criteria.districts.isNotEmpty() && listing.district !in criteria.districts) {
                    return@filter false
                }
                if (criteria.roomTypes.isNotEmpty() && listing.roomType !in criteria.roomTypes) {
                    return@filter false
                }
                if (criteria.amenities.isNotEmpty() &&
                    !criteria.amenities.all { required -> required in listing.amenities }
                ) {
                    return@filter false
                }
                if (criteria.preferredGender != "any" &&
                    listing.preferredGender != "any" &&
                    listing.preferredGender != criteria.preferredGender
                ) {
                    return@filter false
                }
                if (item.compatibilityPercent < criteria.minCompatibilityPercent) {
                    return@filter false
                }
                if (criteria.radiusKm != null &&
                    criteria.centerLat != null &&
                    criteria.centerLng != null
                ) {
                    val dist = GeoUtils.distanceKm(
                        criteria.centerLat,
                        criteria.centerLng,
                        listing.latitude,
                        listing.longitude
                    )
                    if (dist > criteria.radiusKm) return@filter false
                }
                if (keywordLower.isNotEmpty()) {
                    val haystack = buildString {
                        append(listing.title)
                        append(' ')
                        append(listing.description)
                        append(' ')
                        append(listing.address)
                        append(' ')
                        append(listing.district)
                        append(' ')
                        append(item.owner?.displayName.orEmpty())
                        append(' ')
                        append(item.owner?.schoolOrCompany.orEmpty())
                    }.lowercase()
                    if (keywordLower !in haystack) return@filter false
                }
                true
            }
            .toList()

        return when (criteria.sortBy) {
            ListingSortBy.PRICE_ASC -> filtered.sortedBy { it.listing.pricePerMonthVnd }
            ListingSortBy.PRICE_DESC -> filtered.sortedByDescending { it.listing.pricePerMonthVnd }
            ListingSortBy.NEWEST -> filtered.sortedByDescending { it.listing.updatedAt }
            ListingSortBy.NEAREST -> filtered.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            else -> filtered.sortedByDescending { recommendedScore(it) }
        }
    }

    /**
     * Weighted score combining lifestyle compatibility (70%) and proximity (30%).
     */
    fun recommendedScore(item: ListingWithMeta): Double {
        val compat = item.compatibilityPercent.toDouble()
        val distanceKm = item.distanceKm ?: 5.0
        val proximityScore = max(0.0, 100.0 - distanceKm * 6.5)
        return compat * 0.7 + proximityScore * 0.3
    }
}
