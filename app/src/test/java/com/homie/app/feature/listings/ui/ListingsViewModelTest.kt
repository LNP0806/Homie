package com.homie.app.feature.listings.ui

import androidx.lifecycle.SavedStateHandle
import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.listings.data.fake.FakeListingUserDirectoryRepository
import com.homie.app.feature.listings.data.fake.FakeReportHistoryRepository
import com.homie.app.feature.listings.data.fake.FakeSavedListingRepository
import com.homie.app.feature.listings.data.fake.FakeSearchFilterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class ListingsViewModelTest {

    private val session = DemoSessionRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun homeFeed_switchesTypeAndPaginates() = runTest {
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
        assertTrue(vm.uiState.value.visibleItems.all { it.listing.type == ListingType.HAS_ROOM })

        vm.selectType(ListingType.SEEKING_ROOM)
        assertTrue(vm.uiState.value.visibleItems.isNotEmpty())
        assertTrue(vm.uiState.value.visibleItems.all { it.listing.type == ListingType.SEEKING_ROOM })
    }

    @Test
    fun listingDetail_incrementsViewCountAndRecordsHistory() = runTest {
        val listingRepo = FakeListingRepository()
        val reportHistoryRepo = FakeReportHistoryRepository()
        val beforeViews = listingRepo.observeListing("listing_2").first()!!.viewCount

        val vm = ListingDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("listingId" to "listing_2")),
            session = session,
            listingRepository = listingRepo,
            savedListingRepository = FakeSavedListingRepository(listingRepo),
            reportHistoryRepository = reportHistoryRepo,
            userDirectoryRepository = FakeListingUserDirectoryRepository(),
            sessionBridge = ListingsSessionBridge()
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertNotNull(vm.uiState.value.item)
        assertEquals(beforeViews + 1, listingRepo.observeListing("listing_2").first()!!.viewCount)
        assertTrue(reportHistoryRepo.observeViewHistory(DEMO_USER_ID).first().any { it.listingId == "listing_2" })
    }

    @Test
    fun createEdit_validatesStep2AndPublishesNewListing() = runTest {
        val listingRepo = FakeListingRepository()
        val vm = CreateEditListingViewModel(
            session = session,
            listingRepository = listingRepo,
            sessionBridge = ListingsSessionBridge()
        )

        vm.nextStep() // step 0 -> 1
        assertEquals(1, vm.uiState.value.currentStep)

        // Blank title/address should block advancing past step 1
        vm.nextStep()
        assertEquals(1, vm.uiState.value.currentStep)
        assertNotNull(vm.uiState.value.userMessage)

        vm.onTitleChange("Phòng mới đăng test")
        vm.onAddressChange("123 Nguyễn Văn Cừ")
        vm.nextStep() // 1 -> 2
        vm.nextStep() // 2 -> 3
        assertEquals(3, vm.uiState.value.currentStep)

        vm.publish()
        assertTrue(vm.uiState.value.saveSucceeded)
        assertTrue(listingRepo.observeMyListings(DEMO_USER_ID).first().any { it.title == "Phòng mới đăng test" })
    }

    @Test
    fun myAndSaved_statusTransitionsAndNotesWork() = runTest {
        val listingRepo = FakeListingRepository()
        val savedRepo = FakeSavedListingRepository(listingRepo)
        val vm = MyAndSavedListingsViewModel(
            session = session,
            listingRepository = listingRepo,
            savedListingRepository = savedRepo,
            userDirectoryRepository = FakeListingUserDirectoryRepository(),
            sessionBridge = ListingsSessionBridge()
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.hideListing("listing_me_active")
        assertEquals(ListingStatus.HIDDEN, listingRepo.observeListing("listing_me_active").first()!!.status)

        vm.selectTab(MySavedMainTab.SAVED_LISTINGS)
        vm.updateSavedNote("demo_listing", "Đã gọi chủ nhà")
        val updatedSaved = vm.uiState.value.savedListings.first { it.listing.id == "demo_listing" }
        assertEquals("Đã gọi chủ nhà", updatedSaved.savedNote)
    }

    @Test
    fun searchFilter_appliesCriteriaToSessionBridge() = runTest {
        val listingRepo = FakeListingRepository()
        val bridge = ListingsSessionBridge()
        val vm = SearchFilterViewModel(
            session = session,
            listingRepository = listingRepo,
            savedListingRepository = FakeSavedListingRepository(listingRepo),
            searchFilterRepository = FakeSearchFilterRepository(),
            userDirectoryRepository = FakeListingUserDirectoryRepository(),
            sessionBridge = bridge
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.toggleDistrict("Quận 5")
        vm.onKeywordChange("KHTN")
        vm.commitFilterToSession()

        assertEquals(listOf("Quận 5"), bridge.activeFilter.value.districts)
        assertEquals("KHTN", bridge.activeFilter.value.keyword)
        assertTrue(vm.uiState.value.matchingResults.isNotEmpty())
    }
}
