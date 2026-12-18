package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.domain.ListingMetaEnricher
import com.homie.app.feature.listings.ui.common.NOT_SIGNED_IN_MESSAGE
import com.homie.app.feature.listings.ui.common.userIdFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MyAndSavedListingsViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val savedListingRepository: SavedListingRepository,
    private val userDirectoryRepository: ListingUserDirectoryRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private data class Local(
        val selectedTab: MySavedMainTab = MySavedMainTab.MY_LISTINGS,
        val selectedStatus: String = ListingStatus.ACTIVE,
        val userMessage: String? = null
    )

    private val local = MutableStateFlow(Local())
    private val reloadTrigger = MutableStateFlow(0)

    val uiState: StateFlow<MyAndSavedListingsUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                if (uid == null) {
                    flowOf(
                        MyAndSavedListingsUiState(
                            isLoading = false,
                            errorMessage = NOT_SIGNED_IN_MESSAGE
                        )
                    )
                } else {
                    combine(
                        listingRepository.observeMyListings(uid),
                        listingRepository.observeActiveListings(),
                        savedListingRepository.observeSavedListings(uid),
                        userDirectoryRepository.observeUsers(),
                        userDirectoryRepository.observeLifestyleProfiles(),
                        local
                    ) { array ->
                        @Suppress("UNCHECKED_CAST")
                        val myRaw = array[0] as List<Listing>
                        @Suppress("UNCHECKED_CAST")
                        val activeRaw = array[1] as List<Listing>
                        @Suppress("UNCHECKED_CAST")
                        val savedDocs = array[2] as List<com.homie.app.feature.listings.model.SavedListing>
                        @Suppress("UNCHECKED_CAST")
                        val users = array[3] as Map<String, com.homie.app.core.model.User>
                        @Suppress("UNCHECKED_CAST")
                        val profiles = array[4] as Map<String, com.homie.app.core.model.LifestyleProfile>
                        val l = array[5] as Local

                        val myEnriched = ListingMetaEnricher.enrichList(
                            listings = myRaw,
                            currentUserId = uid,
                            usersById = users,
                            profilesById = profiles,
                            savedListings = savedDocs
                        )
                        val counts = listOf(
                            ListingStatus.ACTIVE,
                            ListingStatus.DRAFT,
                            ListingStatus.HIDDEN,
                            ListingStatus.MATCHED
                        ).associateWith { st -> myRaw.count { it.status == st } }

                        val allById = (activeRaw + myRaw).associateBy { it.id }
                        val savedListingObjects = savedDocs.mapNotNull { allById[it.listingId] }
                        val savedEnriched = ListingMetaEnricher.enrichList(
                            listings = savedListingObjects,
                            currentUserId = uid,
                            usersById = users,
                            profilesById = profiles,
                            savedListings = savedDocs
                        )

                        MyAndSavedListingsUiState(
                            isLoading = false,
                            selectedTab = l.selectedTab,
                            selectedStatusFilter = l.selectedStatus,
                            myListings = myEnriched,
                            statusCounts = counts,
                            savedListings = savedEnriched,
                            userMessage = l.userMessage
                        )
                    }.catch { err ->
                        emit(
                            MyAndSavedListingsUiState(
                                isLoading = false,
                                errorMessage = err.message ?: "Không tải được danh sách tin"
                            )
                        )
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyAndSavedListingsUiState())

    fun selectTab(tab: MySavedMainTab) = local.update { it.copy(selectedTab = tab) }

    fun selectStatusFilter(status: String) = local.update { it.copy(selectedStatus = status) }

    fun prepareCreateNew() = sessionBridge.setEditingListing(null)

    fun prepareEdit(listingId: String) = sessionBridge.setEditingListing(listingId)

    fun hideListing(listingId: String) = updateStatus(listingId, ListingStatus.HIDDEN, "Đã ẩn tin đăng")

    fun activateListing(listingId: String) = updateStatus(listingId, ListingStatus.ACTIVE, "Đã hiển thị lại tin đăng")

    fun markMatched(listingId: String) = updateStatus(listingId, ListingStatus.MATCHED, "Đã đánh dấu tìm được bạn ở ghép")

    fun renewListing(listingId: String) {
        viewModelScope.launch {
            when (val res = listingRepository.renewListing(listingId)) {
                is AppResult.Success -> local.update { it.copy(userMessage = "Đã gia hạn tin lên đầu danh sách") }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteListing(listingId: String) {
        viewModelScope.launch {
            when (val res = listingRepository.deleteListing(listingId)) {
                is AppResult.Success -> local.update { it.copy(userMessage = "Đã xóa tin đăng") }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun updateSavedNote(listingId: String, note: String) {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val res = savedListingRepository.updateNote(uid, listingId, note)) {
                is AppResult.Success -> local.update { it.copy(userMessage = "Đã lưu ghi chú") }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun removeSaved(listingId: String) {
        val uid = session.currentUserIdOrNull() ?: return
        viewModelScope.launch {
            when (val res = savedListingRepository.removeSaved(uid, listingId)) {
                is AppResult.Success -> local.update { it.copy(userMessage = "Đã bỏ lưu tin") }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun updateStatus(listingId: String, status: String, successMsg: String) {
        viewModelScope.launch {
            when (val res = listingRepository.updateListingStatus(listingId, status)) {
                is AppResult.Success -> local.update { it.copy(userMessage = successMsg) }
                is AppResult.Error -> local.update { it.copy(userMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = local.update { it.copy(userMessage = null) }

    fun retry() = reloadTrigger.update { it + 1 }
}
