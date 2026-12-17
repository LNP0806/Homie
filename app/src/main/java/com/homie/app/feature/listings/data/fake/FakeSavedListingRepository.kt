package com.homie.app.feature.listings.data.fake

import com.homie.app.core.domain.AppResult
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.model.SavedListing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeSavedListingRepository internal constructor(
    private val listingRepository: FakeListingRepository,
    private val clock: () -> Long
) : SavedListingRepository {

    @Inject
    constructor(listingRepository: FakeListingRepository) : this(
        listingRepository = listingRepository,
        clock = { System.currentTimeMillis() }
    )

    private val state = MutableStateFlow(FakeListingsSeed.savedListings)

    override fun observeSavedListings(userId: String): Flow<List<SavedListing>> =
        state.map { list ->
            list.filter { it.userId == userId }
                .sortedByDescending { it.savedAt }
        }

    override suspend fun toggleSave(userId: String, listingId: String): AppResult<Boolean> {
        if (userId.isBlank()) return AppResult.Error("Bạn chưa đăng nhập")
        val docId = "${userId}_$listingId"
        val exists = state.value.any { it.id == docId }
        return if (exists) {
            state.update { list -> list.filterNot { it.id == docId } }
            listingRepository.adjustSaveCount(listingId, -1)
            AppResult.Success(false)
        } else {
            val saved = SavedListing(
                id = docId,
                userId = userId,
                listingId = listingId,
                note = "",
                savedAt = clock()
            )
            state.update { listOf(saved) + it }
            listingRepository.adjustSaveCount(listingId, +1)
            AppResult.Success(true)
        }
    }

    override suspend fun updateNote(userId: String, listingId: String, note: String): AppResult<Unit> {
        val docId = "${userId}_$listingId"
        if (state.value.none { it.id == docId }) {
            return AppResult.Error("Tin đăng chưa được lưu")
        }
        state.update { list ->
            list.map {
                if (it.id == docId) it.copy(note = note.trim()) else it
            }
        }
        return AppResult.Success(Unit)
    }

    override suspend fun removeSaved(userId: String, listingId: String): AppResult<Unit> {
        val docId = "${userId}_$listingId"
        val existed = state.value.any { it.id == docId }
        state.update { list -> list.filterNot { it.id == docId } }
        if (existed) {
            listingRepository.adjustSaveCount(listingId, -1)
        }
        return AppResult.Success(Unit)
    }
}
