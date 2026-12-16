package com.homie.app.feature.listings.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.data.ReportHistoryRepository
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.domain.ListingMetaEnricher
import com.homie.app.feature.listings.model.ListingCatalog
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
class ListingDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val savedListingRepository: SavedListingRepository,
    private val reportHistoryRepository: ReportHistoryRepository,
    private val userDirectoryRepository: ListingUserDirectoryRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private val listingId: String = savedStateHandle.get<String>("listingId")
        ?.takeIf { it.isNotBlank() }
        ?: "demo_listing"

    private val userMessage = MutableStateFlow<String?>(null)
    private val reloadTrigger = MutableStateFlow(0)
    private var viewRecorded = false

    val uiState: StateFlow<ListingDetailUiState> =
        combine(session.userIdFlow(), reloadTrigger) { uid, _ -> uid }
            .flatMapLatest { uid ->
                val savedFlow = if (uid == null) flowOf(emptyList()) else savedListingRepository.observeSavedListings(uid)
                combine(
                    listingRepository.observeListing(listingId),
                    listingRepository.observeActiveListings(),
                    userDirectoryRepository.observeUsers(),
                    userDirectoryRepository.observeLifestyleProfiles(),
                    savedFlow,
                    userMessage
                ) { array ->
                    val target = array[0] as? com.homie.app.core.model.Listing
                    @Suppress("UNCHECKED_CAST")
                    val allActive = array[1] as List<com.homie.app.core.model.Listing>
                    @Suppress("UNCHECKED_CAST")
                    val users = array[2] as Map<String, com.homie.app.core.model.User>
                    @Suppress("UNCHECKED_CAST")
                    val profiles = array[3] as Map<String, com.homie.app.core.model.LifestyleProfile>
                    @Suppress("UNCHECKED_CAST")
                    val saved = array[4] as List<com.homie.app.feature.listings.model.SavedListing>
                    val msg = array[5] as String?

                    if (target == null) {
                        ListingDetailUiState(
                            isLoading = false,
                            errorMessage = "Không tìm thấy tin đăng ($listingId)"
                        )
                    } else {
                        recordViewIfNeeded(uid)
                        val myUser = uid?.let { users[it] }
                        val anchor = ListingCatalog.anchorForSchoolOrDefault(myUser?.schoolOrCompany.orEmpty())
                        val enrichedTarget = ListingMetaEnricher.enrichList(
                            listings = listOf(target),
                            currentUserId = uid,
                            usersById = users,
                            profilesById = profiles,
                            savedListings = saved,
                            anchorLat = anchor.latitude,
                            anchorLng = anchor.longitude
                        ).first()

                        val similarCandidates = allActive
                            .filter {
                                it.id != target.id &&
                                    it.status == ListingStatus.ACTIVE &&
                                    it.type == target.type
                            }
                            .sortedBy {
                                kotlin.math.abs(it.pricePerMonthVnd - target.pricePerMonthVnd) +
                                    if (it.district == target.district) 0L else 1_500_000L
                            }
                            .take(4)

                        val similarEnriched = ListingMetaEnricher.enrichList(
                            listings = similarCandidates,
                            currentUserId = uid,
                            usersById = users,
                            profilesById = profiles,
                            savedListings = saved,
                            anchorLat = anchor.latitude,
                            anchorLng = anchor.longitude
                        )

                        val perPerson = target.pricePerMonthVnd / target.maxOccupants.coerceAtLeast(1)

                        ListingDetailUiState(
                            isLoading = false,
                            item = enrichedTarget,
                            similarListings = similarEnriched,
                            anchorName = anchor.name,
                            estimatedMonthlyPerPersonVnd = perPerson,
                            userMessage = msg
                        )
                    }
                }.catch { err ->
                    emit(
                        ListingDetailUiState(
                            isLoading = false,
                            errorMessage = err.message ?: "Không tải được chi tiết tin"
                        )
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListingDetailUiState())

    private fun recordViewIfNeeded(uid: String?) {
        if (viewRecorded) return
        viewRecorded = true
        viewModelScope.launch {
            listingRepository.incrementViewCount(listingId)
            if (uid != null) {
                reportHistoryRepository.recordView(uid, listingId)
            }
        }
    }

    fun toggleSave() {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            userMessage.value = NOT_SIGNED_IN_MESSAGE
            return
        }
        viewModelScope.launch {
            when (val res = savedListingRepository.toggleSave(uid, listingId)) {
                is AppResult.Success -> {
                    userMessage.value = if (res.data) "Đã lưu tin đăng" else "Đã bỏ lưu tin đăng"
                }
                is AppResult.Error -> userMessage.value = res.message
                AppResult.Loading -> Unit
            }
        }
    }

    fun prepareReport() {
        sessionBridge.setReportingListing(listingId)
    }

    fun chatConversationIdFor(ownerId: String): String {
        val currentUid = session.currentUserIdOrNull()
        if (currentUid.isNullOrBlank() || ownerId.isBlank() || currentUid == ownerId) {
            return "demo_chat"
        }
        return "conv_" + listOf(currentUid, ownerId).sorted().joinToString("_")
    }

    fun onMessageShown() {
        userMessage.value = null
    }

    fun retry() = reloadTrigger.update { it + 1 }
}
