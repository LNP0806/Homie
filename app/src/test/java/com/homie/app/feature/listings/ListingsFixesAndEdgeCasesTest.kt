package com.homie.app.feature.listings

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.listings.data.fake.FakeListingUserDirectoryRepository
import com.homie.app.feature.listings.data.fake.FakeReportHistoryRepository
import com.homie.app.feature.listings.data.fake.FakeSavedListingRepository
import com.homie.app.feature.listings.domain.GeoUtils
import com.homie.app.feature.listings.domain.ListingRanker
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingWithMeta
import com.homie.app.feature.listings.ui.CreateEditListingViewModel
import com.homie.app.feature.listings.ui.HomeFeedViewModel
import com.homie.app.feature.listings.ui.QuickPriceFilter
import com.homie.app.feature.listings.ui.ReportAndHistoryViewModel
import com.homie.app.feature.listings.ui.common.ListingFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListingsFixesAndEdgeCasesTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun formatters_handleZeroAndSubThousandAndRounding() {
        assertEquals("Thỏa thuận", ListingFormatters.formatVndPerMonth(0L))
        assertEquals("Thỏa thuận", ListingFormatters.formatVndPerMonth(-100L))
        assertEquals("500 đ", ListingFormatters.formatVndCompact(500L))
        assertEquals("2.6 tr", ListingFormatters.formatVndCompact(2_560_000L))
        assertEquals("3 tr", ListingFormatters.formatVndCompact(2_990_000L))
        assertEquals("?", ListingFormatters.formatMarkerPrice(0L))
        assertEquals("500đ", ListingFormatters.formatMarkerPrice(500L))
    }

    @Test
    fun geoUtils_antipodalAndNonFiniteCoordinatesDoNotProduceNaN() {
        val antipodal = GeoUtils.distanceKm(0.0, 0.0, 0.0, 180.0)
        assertTrue(antipodal.isFinite() && antipodal > 19_000.0)
        assertEquals(0.0, GeoUtils.distanceKm(Double.NaN, 106.0, 10.7, 106.6), 0.0)
        assertEquals(0.0, GeoUtils.distanceKm(10.7, Double.POSITIVE_INFINITY, 10.7, 106.6), 0.0)
    }

    @Test
    fun geoUtils_clusterIdIsDeterministicRegardlessOfOrder() {
        val a = ListingWithMeta(Listing(id = "l_a", latitude = 10.7626, longitude = 106.6822))
        val b = ListingWithMeta(Listing(id = "l_b", latitude = 10.7629, longitude = 106.6825))

        val clustersAB = GeoUtils.clusterListings(listOf(a, b), zoomLevel = 11f)
        val clustersBA = GeoUtils.clusterListings(listOf(b, a), zoomLevel = 11f)

        assertEquals(1, clustersAB.size)
        assertEquals(1, clustersBA.size)
        assertEquals(clustersAB.first().id, clustersBA.first().id)
    }

    @Test
    fun listingRanker_defaultFilterDoesNotDropHighPriceListings() {
        val luxury = ListingWithMeta(
            Listing(id = "lux", type = ListingType.HAS_ROOM, pricePerMonthVnd = 25_000_000L, status = ListingStatus.ACTIVE)
        )
        val defaultResult = ListingRanker.filterAndRank(listOf(luxury), ListingFilterCriteria())
        assertEquals(1, defaultResult.size)

        val cappedResult = ListingRanker.filterAndRank(
            listOf(luxury),
            ListingFilterCriteria(maxPriceVnd = 10_000_000L)
        )
        assertTrue(cappedResult.isEmpty())
    }

    @Test
    fun quickPriceFilters_haveNonOverlappingBounds() {
        assertTrue(QuickPriceFilter.UNDER_3M.maxVnd < QuickPriceFilter.BETWEEN_3_5M.minVnd)
        assertTrue(QuickPriceFilter.BETWEEN_3_5M.maxVnd < QuickPriceFilter.OVER_5M.minVnd)
    }

    @Test
    fun homeFeed_signedOutDoesNotCrashOrExposeError() = runTest {
        val session = DemoSessionRepository(mockLogin = true)
        val listingRepo = FakeListingRepository()
        val vm = HomeFeedViewModel(
            session = session,
            listingRepository = listingRepo,
            savedListingRepository = FakeSavedListingRepository(listingRepo),
            userDirectoryRepository = FakeListingUserDirectoryRepository(),
            sessionBridge = ListingsSessionBridge()
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.visibleItems.isEmpty())
    }

    @Test
    fun createEdit_supportsDecimalAreaAndRejectsZeroPrice() = runTest {
        val session = DemoSessionRepository()
        val listingRepo = FakeListingRepository()
        val vm = CreateEditListingViewModel(
            session = session,
            listingRepository = listingRepo,
            sessionBridge = ListingsSessionBridge()
        )

        vm.nextStep() // 0 -> 1
        vm.onTitleChange("Phòng test")
        vm.onAddressChange("123 NVC")
        vm.onAreaChange("24.5")
        assertEquals("24.5", vm.uiState.value.areaText)

        vm.onPriceChange("0")
        vm.nextStep() // should be blocked at step 1 because price <= 0
        assertEquals(1, vm.uiState.value.currentStep)
        assertNotNull(vm.uiState.value.userMessage)
    }

    @Test
    fun reportAndHistory_blocksSelfReportAndOverlongDescription() = runTest {
        val session = DemoSessionRepository()
        val listingRepo = FakeListingRepository()
        val ownListing = Listing(
            id = "own_listing",
            ownerId = DEMO_USER_ID,
            title = "Phòng của tôi",
            pricePerMonthVnd = 3_000_000L,
            status = ListingStatus.ACTIVE
        )
        assertTrue(listingRepo.createListing(ownListing) is com.homie.app.core.domain.AppResult.Success)

        val reportRepo = FakeReportHistoryRepository()
        val vm = ReportAndHistoryViewModel(
            session = session,
            listingRepository = listingRepo,
            reportHistoryRepository = reportRepo,
            sessionBridge = ListingsSessionBridge()
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        // Available listings must exclude own listings
        assertFalse(vm.uiState.value.availableListings.any { it.id == "own_listing" })

        // Even if selected programmatically, submitting self-report is rejected
        vm.selectListingToReport("own_listing")
        vm.onDescriptionChange("Test report")
        vm.submitReport()
        assertNotNull(vm.uiState.value.userMessage)
        assertTrue(vm.uiState.value.userMessage!!.contains("chính mình"))

        // Overlong description (>2000 chars) is rejected
        val otherId = vm.uiState.value.availableListings.first().id
        vm.selectListingToReport(otherId)
        vm.onDescriptionChange("a".repeat(2001))
        vm.submitReport()
        assertTrue(vm.uiState.value.userMessage!!.contains("2000"))
    }
}
