package com.homie.app.feature.listings.domain

import com.homie.app.core.model.Listing
import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingWithMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {

    @Test
    fun distanceKm_samePointIsZero_differentDistrictsIsPositive() {
        val hcmus = ListingCatalog.landmarks.first()
        assertEquals(0.0, GeoUtils.distanceKm(hcmus.latitude, hcmus.longitude, hcmus.latitude, hcmus.longitude), 0.01)

        val thuDuc = ListingCatalog.landmarks.first { it.district == "Thủ Đức" }
        val dist = GeoUtils.distanceKm(hcmus.latitude, hcmus.longitude, thuDuc.latitude, thuDuc.longitude)
        assertTrue("Expected > 10 km between Q5 and Thu Duc, got $dist", dist > 10.0)
        assertTrue(GeoUtils.estimateTravelMinutes(dist) >= 20)
    }

    @Test
    fun clusterListings_groupsNearbyWhenZoomedOut_separatesWhenZoomedIn() {
        val nearA = ListingWithMeta(Listing(id = "a", latitude = 10.762, longitude = 106.682))
        val nearB = ListingWithMeta(Listing(id = "b", latitude = 10.763, longitude = 106.683))
        val farC = ListingWithMeta(Listing(id = "c", latitude = 10.875, longitude = 106.799))

        val zoomedOut = GeoUtils.clusterListings(listOf(nearA, nearB, farC), zoomLevel = 11.5f)
        assertEquals(2, zoomedOut.size)
        assertEquals(2, zoomedOut.first { it.count > 1 }.count)

        val zoomedIn = GeoUtils.clusterListings(listOf(nearA, nearB, farC), zoomLevel = 14.0f)
        assertEquals(3, zoomedIn.size)
    }

    @Test
    fun districtPriceHeatmap_categorizesTiersByAveragePrice() {
        val listings = listOf(
            Listing(id = "1", district = "Thủ Đức", pricePerMonthVnd = 2_400_000L),
            Listing(id = "2", district = "Quận 5", pricePerMonthVnd = 3_600_000L),
            Listing(id = "3", district = "Quận 1", pricePerMonthVnd = 6_000_000L)
        )
        val cells = GeoUtils.districtPriceHeatmap(listings).associateBy { it.district }

        assertEquals(DistrictPriceTier.LOW, cells["Thủ Đức"]!!.tier)
        assertEquals(DistrictPriceTier.MEDIUM, cells["Quận 5"]!!.tier)
        assertEquals(DistrictPriceTier.HIGH, cells["Quận 1"]!!.tier)
    }
}
