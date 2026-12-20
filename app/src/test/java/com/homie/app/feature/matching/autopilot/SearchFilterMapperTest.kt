package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.listings.model.ListingFilterCriteria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterMapperTest {

    @Test
    fun parsesPricesInEveryWrittenForm() {
        assertEquals(4_000_000L, SearchFilterMapper.parseVnd("4000000"))
        assertEquals(4_000_000L, SearchFilterMapper.parseVnd("4.000.000"))
        assertEquals(4_000_000L, SearchFilterMapper.parseVnd("4 triệu"))
        assertEquals(4_000_000L, SearchFilterMapper.parseVnd("4 trieu"))
        assertEquals(4_500_000L, SearchFilterMapper.parseVnd("4,5tr"))
        assertEquals(800_000L, SearchFilterMapper.parseVnd("800k"))
        assertEquals(4_000_000L, SearchFilterMapper.parseVnd("4"))
        assertNull(SearchFilterMapper.parseVnd("rẻ"))
        assertNull(SearchFilterMapper.parseVnd("0"))
    }

    @Test
    fun resolvesDistrictsWithAndWithoutDiacritics() {
        assertEquals("Quận 5", SearchFilterMapper.district("Quận 5"))
        assertEquals("Quận 5", SearchFilterMapper.district("quan 5"))
        assertEquals("Quận 5", SearchFilterMapper.district("q5"))
        assertEquals("Quận 5", SearchFilterMapper.district("Q.5"))
        assertEquals("Quận 1", SearchFilterMapper.district("quan 1"))
        assertEquals("Bình Thạnh", SearchFilterMapper.district("binh thanh"))
        assertEquals("Thủ Đức", SearchFilterMapper.district("thu duc"))
        assertNull(SearchFilterMapper.district("quan 12"))
    }

    @Test
    fun commandWithoutDiacriticsBecomesFilter() {
        val spec = SearchFilterMapper.fromArgs(
            mapOf("district" to "quan 5 va quan 3", "max_price_vnd" to "4000000", "room_type" to "phong tro")
        )
        assertEquals(listOf("Quận 5", "Quận 3"), spec.districts)
        assertEquals(4_000_000L, spec.maxPriceVnd)
        assertEquals(listOf("phong_tro"), spec.roomTypes)
        val c = SearchFilterMapper.toCriteria(spec)
        assertEquals(0L, c.minPriceVnd)
        assertEquals(4_000_000L, c.maxPriceVnd)
    }

    @Test
    fun unknownDistrictIsReportedNotDropped() {
        val spec = SearchFilterMapper.fromArgs(mapOf("district" to "quận 12"))
        assertTrue(spec.districts.isEmpty())
        assertEquals(listOf("Quận 12"), spec.unknownDistricts)
        assertTrue(!spec.isEmpty)
    }

    @Test
    fun swapsReversedPriceRangeAndFillsDefaults() {
        val spec = SearchFilterMapper.fromArgs(mapOf("min_price_vnd" to "5000000", "max_price_vnd" to "3000000"))
        assertEquals(3_000_000L, spec.minPriceVnd)
        assertEquals(5_000_000L, spec.maxPriceVnd)
        assertEquals(ListingFilterCriteria.DEFAULT_MAX_PRICE_VND, SearchFilterMapper.toCriteria(SearchSpec()).maxPriceVnd)
    }

    @Test
    fun amenityAndSortAreValidated() {
        val spec = SearchFilterMapper.fromArgs(mapOf("amenity" to "may lanh", "sort_by" to "price_asc"))
        assertEquals(listOf("Máy lạnh"), spec.amenities)
        assertEquals("price_asc", spec.sortBy)
        assertNull(SearchFilterMapper.fromArgs(mapOf("sort_by" to "cheapest")).sortBy)
    }
}
