package com.homie.app.feature.listings.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.model.ListingFilterCriteria
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeListingsRepositoriesTest {

    @Test
    fun listingRepository_createRenewChangeStatusAndDelete() = runBlocking {
        var now = 1_000L
        val repo = FakeListingRepository { ++now }
        val createdRes = repo.createListing(
            Listing(
                ownerId = DEMO_USER_ID,
                title = "Phòng test Q5",
                pricePerMonthVnd = 3_000_000L,
                district = "Quận 5",
                status = ListingStatus.DRAFT
            )
        )
        assertTrue(createdRes is AppResult.Success)
        val created = (createdRes as AppResult.Success).data

        assertTrue(repo.observeActiveListings().first().none { it.id == created.id })

        repo.renewListing(created.id)
        val renewed = repo.observeListing(created.id).first()!!
        assertEquals(ListingStatus.ACTIVE, renewed.status)

        repo.updateListingStatus(created.id, ListingStatus.MATCHED)
        assertEquals(ListingStatus.MATCHED, repo.observeListing(created.id).first()!!.status)

        repo.deleteListing(created.id)
        assertEquals(null, repo.observeListing(created.id).first())
    }

    @Test
    fun savedListingRepository_toggleUpdatesSaveCountAndNote() = runBlocking {
        val listingRepo = FakeListingRepository()
        val savedRepo = FakeSavedListingRepository(listingRepo) { 9_999L }
        val targetId = "listing_2"
        val initialSaves = listingRepo.observeListing(targetId).first()!!.saveCount

        val toggleOn = savedRepo.toggleSave(DEMO_USER_ID, targetId)
        assertEquals(AppResult.Success(true), toggleOn)
        assertEquals(initialSaves + 1, listingRepo.observeListing(targetId).first()!!.saveCount)

        savedRepo.updateNote(DEMO_USER_ID, targetId, "Ưu tiên xem cuối tuần")
        val savedEntry = savedRepo.observeSavedListings(DEMO_USER_ID).first().first { it.listingId == targetId }
        assertEquals("Ưu tiên xem cuối tuần", savedEntry.note)

        val toggleOff = savedRepo.toggleSave(DEMO_USER_ID, targetId)
        assertEquals(AppResult.Success(false), toggleOff)
        assertEquals(initialSaves, listingRepo.observeListing(targetId).first()!!.saveCount)
    }

    @Test
    fun searchFilterRepository_savesFilterAndDeduplicatesHistory() = runBlocking {
        var clock = 100L
        val repo = FakeSearchFilterRepository { ++clock }

        val savedRes = repo.saveFilter(DEMO_USER_ID, "Q5 Giá Rẻ", ListingFilterCriteria(districts = listOf("Quận 5")))
        assertTrue(savedRes is AppResult.Success)
        val saved = (savedRes as AppResult.Success).data
        assertTrue(repo.observeSavedFilters(DEMO_USER_ID).first().any { it.id == saved.id })

        repo.recordSearchKeyword(DEMO_USER_ID, "Quận 5")
        repo.recordSearchKeyword(DEMO_USER_ID, "chung cư")
        repo.recordSearchKeyword(DEMO_USER_ID, "quận 5")
        val history = repo.observeSearchHistory(DEMO_USER_ID).first()
        assertEquals("quận 5", history.first())
        assertEquals(1, history.count { it.equals("Quận 5", ignoreCase = true) })

        repo.deleteFilter(saved.id)
        assertFalse(repo.observeSavedFilters(DEMO_USER_ID).first().any { it.id == saved.id })
    }

    @Test
    fun reportHistoryRepository_recordsViewClearsAndSubmitsReport() = runBlocking {
        var clock = 2_000_000_000_000L
        val repo = FakeReportHistoryRepository { ++clock }

        repo.recordView(DEMO_USER_ID, "listing_2")
        assertEquals("listing_2", repo.observeViewHistory(DEMO_USER_ID).first().first().listingId)

        val reportRes = repo.submitReport(
            reporterId = DEMO_USER_ID,
            listingId = "listing_6",
            reason = "Tin giả",
            description = "Yêu cầu cọc trước",
            evidenceUris = listOf("content://img/1")
        )
        assertTrue(reportRes is AppResult.Success)
        assertTrue(repo.observeMyReports(DEMO_USER_ID).first().any { it.targetId == "listing_6" })

        repo.clearHistory(DEMO_USER_ID)
        assertTrue(repo.observeViewHistory(DEMO_USER_ID).first().isEmpty())
    }
}
