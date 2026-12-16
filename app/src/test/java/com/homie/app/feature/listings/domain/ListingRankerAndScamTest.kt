package com.homie.app.feature.listings.domain

import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.ListingWithMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListingRankerAndScamTest {

    private val sampleItems = listOf(
        ListingWithMeta(
            listing = Listing(
                id = "l1",
                type = ListingType.HAS_ROOM,
                title = "Phòng gần KHTN Quận 5",
                pricePerMonthVnd = 3_200_000L,
                district = "Quận 5",
                roomType = "phong_tro",
                amenities = listOf("Wifi", "Máy lạnh"),
                preferredGender = "female",
                latitude = 10.762,
                longitude = 106.682,
                updatedAt = 200L
            ),
            compatibility = CompatibilityBreakdown(90, emptyMap(), true),
            distanceKm = 0.5
        ),
        ListingWithMeta(
            listing = Listing(
                id = "l2",
                type = ListingType.HAS_ROOM,
                title = "Căn hộ Bình Thạnh",
                pricePerMonthVnd = 5_000_000L,
                district = "Bình Thạnh",
                roomType = "can_ho",
                amenities = listOf("Wifi", "Máy lạnh", "Bếp riêng"),
                preferredGender = "male",
                latitude = 10.805,
                longitude = 106.715,
                updatedAt = 300L
            ),
            compatibility = CompatibilityBreakdown(60, emptyMap(), true),
            distanceKm = 6.0
        ),
        ListingWithMeta(
            listing = Listing(
                id = "l3",
                type = ListingType.SEEKING_ROOM,
                title = "Tìm phòng Quận 5",
                pricePerMonthVnd = 2_800_000L,
                district = "Quận 5",
                roomType = "phong_tro",
                amenities = listOf("Wifi"),
                preferredGender = "female",
                latitude = 10.760,
                longitude = 106.680,
                updatedAt = 100L
            ),
            compatibility = CompatibilityBreakdown(85, emptyMap(), true),
            distanceKm = 0.8
        )
    )

    @Test
    fun filterAndRank_filtersByTypeAmenitiesCompatibilityAndRadius() {
        val criteria = ListingFilterCriteria(
            type = ListingType.HAS_ROOM,
            maxPriceVnd = 4_000_000L,
            amenities = listOf("Wifi", "Máy lạnh"),
            minCompatibilityPercent = 80,
            centerLat = 10.7629,
            centerLng = 106.6821,
            radiusKm = 2.0
        )
        val result = ListingRanker.filterAndRank(sampleItems, criteria)
        assertEquals(listOf("l1"), result.map { it.listing.id })
    }

    @Test
    fun filterAndRank_sortsByPriceAscAndNewest() {
        val byPrice = ListingRanker.filterAndRank(
            sampleItems,
            ListingFilterCriteria(sortBy = ListingSortBy.PRICE_ASC)
        )
        assertEquals(listOf("l3", "l1", "l2"), byPrice.map { it.listing.id })

        val byNewest = ListingRanker.filterAndRank(
            sampleItems,
            ListingFilterCriteria(sortBy = ListingSortBy.NEWEST)
        )
        assertEquals(listOf("l2", "l1", "l3"), byNewest.map { it.listing.id })
    }

    @Test
    fun scamDetector_flagsCheapDepositAndDuplicateImage_allowsNormalListing() {
        val existing = listOf(
            Listing(
                id = "ex1",
                district = "Quận 1",
                pricePerMonthVnd = 5_000_000L,
                imageUrls = listOf("https://example.com/room1.jpg")
            )
        )
        val suspicious = Listing(
            id = "new1",
            title = "Phòng Q1 giá rẻ",
            description = "Vui lòng chuyển cọc trước giữ chỗ, không cần xem phòng",
            district = "Quận 1",
            pricePerMonthVnd = 1_000_000L,
            imageUrls = listOf("https://example.com/room1.jpg")
        )
        val check = ScamHeuristicDetector.evaluate(suspicious, existing)
        assertTrue(check.isFlagged)
        assertEquals(3, check.reasons.size)

        val normal = Listing(
            id = "new2",
            title = "Phòng trọ thoáng mát Q1",
            description = "Xem phòng trực tiếp sau 18h hàng ngày",
            district = "Quận 1",
            pricePerMonthVnd = 4_500_000L,
            imageUrls = listOf("https://example.com/unique.jpg")
        )
        assertFalse(ScamHeuristicDetector.evaluate(normal, existing).isFlagged)
    }
}
