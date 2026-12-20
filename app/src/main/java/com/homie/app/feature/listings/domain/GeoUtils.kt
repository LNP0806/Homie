package com.homie.app.feature.listings.domain

import com.homie.app.core.model.Listing
import com.homie.app.feature.listings.model.ListingWithMeta
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ListingCluster(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val items: List<ListingWithMeta>
) {
    val count: Int get() = items.size
    val isSingle: Boolean get() = items.size == 1
    val singleItem: ListingWithMeta? get() = items.singleOrNull()
}

enum class DistrictPriceTier { LOW, MEDIUM, HIGH }

data class DistrictHeatmapCell(
    val district: String,
    val centerLat: Double,
    val centerLng: Double,
    val averagePriceVnd: Long,
    val listingCount: Int,
    val tier: DistrictPriceTier
)

/**
 * Pure geographic calculations for distance, travel estimate, map clustering, and price heatmaps.
 */
object GeoUtils {
    private const val EARTH_RADIUS_KM = 6371.0
    private const val CITY_AVG_SPEED_KMH = 24.0

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        if (!lat1.isFinite() || !lng1.isFinite() || !lat2.isFinite() || !lng2.isFinite()) return 0.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rawA = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val a = rawA.coerceIn(0.0, 1.0)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return ((EARTH_RADIUS_KM * c) * 10.0).roundToInt() / 10.0
    }

    fun estimateTravelMinutes(distanceKm: Double): Int {
        if (distanceKm <= 0.0) return 1
        return ((distanceKm / CITY_AVG_SPEED_KMH) * 60.0).roundToInt().coerceAtLeast(2)
    }

    /**
     * Groups nearby listings into clusters when zoomed out (`zoomLevel < 13f`).
     */
    fun clusterListings(items: List<ListingWithMeta>, zoomLevel: Float): List<ListingCluster> {
        if (items.isEmpty()) return emptyList()
        if (zoomLevel >= 13f) {
            return items.map {
                ListingCluster(
                    id = it.listing.id,
                    latitude = it.listing.latitude,
                    longitude = it.listing.longitude,
                    items = listOf(it)
                )
            }
        }

        val thresholdKm = when {
            zoomLevel < 11f -> 4.0
            zoomLevel < 12f -> 2.2
            else -> 1.1
        }

        val remaining = items.toMutableList()
        val clusters = mutableListOf<ListingCluster>()
        while (remaining.isNotEmpty()) {
            val seed = remaining.removeAt(0)
            val grouped = mutableListOf(seed)
            val iterator = remaining.iterator()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                val dist = distanceKm(
                    seed.listing.latitude,
                    seed.listing.longitude,
                    candidate.listing.latitude,
                    candidate.listing.longitude
                )
                if (dist <= thresholdKm) {
                    grouped += candidate
                    iterator.remove()
                }
            }
            val avgLat = grouped.map { it.listing.latitude }.average()
            val avgLng = grouped.map { it.listing.longitude }.average()
            val stableId = if (grouped.size == 1) {
                seed.listing.id
            } else {
                "cluster_" + grouped.map { it.listing.id }.sorted().joinToString("_")
            }
            clusters += ListingCluster(
                id = stableId,
                latitude = avgLat,
                longitude = avgLng,
                items = grouped
            )
        }
        return clusters
    }

    /**
     * Computes district-level average rent cells to draw the rent heatmap overlay.
     */
    fun districtPriceHeatmap(listings: List<Listing>): List<DistrictHeatmapCell> {
        if (listings.isEmpty()) return emptyList()
        return listings
            .filter { it.district.isNotBlank() && it.pricePerMonthVnd > 0L }
            .groupBy { it.district }
            .map { (district, group) ->
                val avgPrice = group.map { it.pricePerMonthVnd }.average().toLong()
                val tier = when {
                    avgPrice < 3_000_000L -> DistrictPriceTier.LOW
                    avgPrice <= 4_800_000L -> DistrictPriceTier.MEDIUM
                    else -> DistrictPriceTier.HIGH
                }
                DistrictHeatmapCell(
                    district = district,
                    centerLat = group.map { it.latitude }.average(),
                    centerLng = group.map { it.longitude }.average(),
                    averagePriceVnd = avgPrice,
                    listingCount = group.size,
                    tier = tier
                )
            }
            .sortedByDescending { it.averagePriceVnd }
    }
}
