package com.homie.app.feature.listings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingsSessionBridge
import com.homie.app.feature.listings.domain.ScamHeuristicDetector
import com.homie.app.feature.listings.model.HcmLandmark
import com.homie.app.feature.listings.ui.common.NOT_SIGNED_IN_MESSAGE
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateEditListingViewModel @Inject constructor(
    private val session: SessionRepository,
    private val listingRepository: ListingRepository,
    private val sessionBridge: ListingsSessionBridge
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateEditListingUiState())
    val uiState: StateFlow<CreateEditListingUiState> = _uiState.asStateFlow()

    private var originalViewCount: Int = 0
    private var originalSaveCount: Int = 0
    private var originalCreatedAt: Long = 0L
    private var existingActiveSnapshot: List<Listing> = emptyList()

    init {
        val editingId = sessionBridge.consumeEditingListingId()
        if (session.currentUserIdOrNull() != null) {
            viewModelScope.launch {
                existingActiveSnapshot = runCatching {
                    listingRepository.observeActiveListings().firstOrNull().orEmpty()
                }.getOrDefault(emptyList())
                if (editingId != null) {
                    loadForEdit(editingId)
                }
            }
        }
    }

    private suspend fun loadForEdit(listingId: String) {
        _uiState.update { it.copy(isLoading = true) }
        val existing = runCatching {
            listingRepository.observeListing(listingId).firstOrNull()
        }.getOrNull()
        if (existing == null) {
            _uiState.update {
                it.copy(isLoading = false, userMessage = "Không tìm thấy tin đăng để chỉnh sửa")
            }
            return
        }
        originalViewCount = existing.viewCount
        originalSaveCount = existing.saveCount
        originalCreatedAt = existing.createdAt
        val safeMaxOccupants = existing.maxOccupants.coerceIn(1, 8)
        val safeCurrentOccupants = existing.currentOccupants.coerceIn(0, safeMaxOccupants)
        val safeMinAge = existing.minAge.coerceIn(18, 40)
        val safeMaxAge = existing.maxAge.coerceIn(safeMinAge, 40)
        val areaStr = if (existing.areaSqm % 1.0 == 0.0) {
            existing.areaSqm.toInt().toString()
        } else {
            existing.areaSqm.toString()
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isEditMode = true,
                editingListingId = existing.id,
                type = existing.type,
                title = existing.title,
                description = existing.description,
                priceText = existing.pricePerMonthVnd.toString(),
                depositText = existing.depositVnd.toString(),
                areaText = areaStr,
                roomType = existing.roomType,
                currentOccupants = safeCurrentOccupants,
                maxOccupants = safeMaxOccupants,
                selectedAmenities = existing.amenities,
                imageUris = existing.imageUrls,
                district = existing.district,
                address = existing.address,
                latitude = existing.latitude,
                longitude = existing.longitude,
                preferredGender = existing.preferredGender,
                minAge = safeMinAge,
                maxAge = safeMaxAge
            )
        }
    }

    fun selectType(type: String) = _uiState.update { it.copy(type = type) }
    fun onTitleChange(value: String) = _uiState.update { it.copy(title = value) }
    fun onDescriptionChange(value: String) = _uiState.update { it.copy(description = value) }
    fun onPriceChange(value: String) = _uiState.update { it.copy(priceText = value.filter(Char::isDigit).take(12)) }
    fun onDepositChange(value: String) = _uiState.update { it.copy(depositText = value.filter(Char::isDigit).take(12)) }
    fun onAreaChange(value: String) {
        val cleaned = buildString {
            var hasDot = false
            value.forEach { ch ->
                when {
                    ch.isDigit() -> append(ch)
                    (ch == '.' || ch == ',') && !hasDot && isNotEmpty() -> {
                        hasDot = true
                        append('.')
                    }
                }
            }
        }.take(6)
        _uiState.update { it.copy(areaText = cleaned) }
    }
    fun selectRoomType(roomType: String) = _uiState.update { it.copy(roomType = roomType) }
    fun selectDistrict(district: String) = _uiState.update { it.copy(district = district) }
    fun onAddressChange(value: String) = _uiState.update { it.copy(address = value) }
    fun onPreferredGenderChange(gender: String) = _uiState.update { it.copy(preferredGender = gender) }
    fun onLifestyleNotesChange(notes: String) = _uiState.update { it.copy(lifestyleNotes = notes) }

    fun adjustCurrentOccupants(delta: Int) {
        _uiState.update { s ->
            val next = (s.currentOccupants + delta).coerceIn(0, s.maxOccupants)
            s.copy(currentOccupants = next)
        }
    }

    fun adjustMaxOccupants(delta: Int) {
        _uiState.update { s ->
            val nextMax = (s.maxOccupants + delta).coerceIn(1, 8)
            s.copy(
                maxOccupants = nextMax,
                currentOccupants = s.currentOccupants.coerceAtMost(nextMax)
            )
        }
    }

    fun toggleAmenity(amenity: String) {
        _uiState.update { s ->
            val next = if (amenity in s.selectedAmenities) {
                s.selectedAmenities - amenity
            } else {
                s.selectedAmenities + amenity
            }
            s.copy(selectedAmenities = next)
        }
    }

    fun addImages(uris: List<String>) {
        _uiState.update { s ->
            val merged = (s.imageUris + uris).distinct().take(10)
            s.copy(imageUris = merged)
        }
    }

    fun removeImage(uri: String) {
        _uiState.update { s -> s.copy(imageUris = s.imageUris - uri) }
    }

    fun applyLandmark(landmark: HcmLandmark) {
        _uiState.update {
            it.copy(
                district = landmark.district,
                latitude = landmark.latitude,
                longitude = landmark.longitude,
                address = it.address.ifBlank { "Gần ${landmark.name}" }
            )
        }
    }

    fun setCoordinates(lat: Double, lng: Double) {
        _uiState.update { it.copy(latitude = lat, longitude = lng) }
    }

    fun setAgeRange(minAge: Int, maxAge: Int) {
        _uiState.update { it.copy(minAge = minAge, maxAge = maxAge.coerceAtLeast(minAge)) }
    }

    fun nextStep() {
        val current = _uiState.value
        val validationError = validateStep(current.currentStep, current)
        if (validationError != null) {
            _uiState.update { it.copy(userMessage = validationError) }
            return
        }
        val next = (current.currentStep + 1).coerceAtMost(current.totalSteps - 1)
        val previewWarnings = if (next == 3) {
            ScamHeuristicDetector.evaluate(
                candidate = buildListing(current, ownerId = session.currentUserIdOrNull().orEmpty(), status = ListingStatus.ACTIVE, uploadedImages = current.imageUris),
                existingListings = existingActiveSnapshot
            ).reasons
        } else {
            current.scamWarningReasons
        }
        _uiState.update {
            it.copy(currentStep = next, scamWarningReasons = previewWarnings)
        }
    }

    fun previousStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep - 1).coerceAtLeast(0)) }
    }

    fun saveDraft() = submit(targetStatus = ListingStatus.DRAFT)

    fun publish() = submit(targetStatus = ListingStatus.ACTIVE)

    private fun submit(targetStatus: String) {
        val uid = session.currentUserIdOrNull()
        if (uid == null) {
            _uiState.update { it.copy(userMessage = NOT_SIGNED_IN_MESSAGE) }
            return
        }
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return
        if (targetStatus == ListingStatus.ACTIVE) {
            val step2Error = validateStep(1, snapshot)
            if (step2Error != null) {
                _uiState.update { it.copy(userMessage = step2Error) }
                return
            }
        } else if (snapshot.title.isBlank()) {
            _uiState.update { it.copy(userMessage = "Vui lòng nhập tiêu đề trước khi lưu nháp") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val tempId = snapshot.editingListingId ?: "new_${System.currentTimeMillis()}"
            val imageResult = listingRepository.uploadListingImages(tempId, snapshot.imageUris)
            val uploadedImages = when (imageResult) {
                is AppResult.Success -> imageResult.data
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, userMessage = imageResult.message) }
                    return@launch
                }
                AppResult.Loading -> snapshot.imageUris
            }

            val payload = buildListing(snapshot, ownerId = uid, status = targetStatus, uploadedImages = uploadedImages)
            val result = if (snapshot.isEditMode && snapshot.editingListingId != null) {
                listingRepository.updateListing(payload.copy(id = snapshot.editingListingId))
            } else {
                listingRepository.createListing(payload)
            }

            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            saveSucceeded = true,
                            userMessage = if (targetStatus == ListingStatus.DRAFT) {
                                "Đã lưu bản nháp"
                            } else if (snapshot.isEditMode) {
                                "Đã cập nhật tin đăng"
                            } else {
                                "Đăng tin thành công"
                            }
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, userMessage = result.message) }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(userMessage = null) }

    private fun validateStep(step: Int, state: CreateEditListingUiState): String? {
        if (step != 1) return null
        val price = state.priceText.toLongOrNull() ?: 0L
        val area = state.areaText.toDoubleOrNull() ?: 0.0
        return when {
            state.title.isBlank() -> "Vui lòng nhập tiêu đề tin đăng"
            price <= 0L -> "Vui lòng nhập giá thuê hợp lệ"
            area <= 0.0 -> "Vui lòng nhập diện tích phòng hợp lệ"
            state.address.isBlank() -> "Vui lòng nhập địa chỉ hoặc chọn địa điểm gợi ý"
            else -> null
        }
    }

    private fun buildListing(
        state: CreateEditListingUiState,
        ownerId: String,
        status: String,
        uploadedImages: List<String>
    ): Listing {
        val combinedDescription = buildString {
            append(state.description.trim())
            if (state.lifestyleNotes.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append("Tiêu chí lối sống: ")
                append(state.lifestyleNotes.trim())
            }
        }
        return Listing(
            id = state.editingListingId.orEmpty(),
            ownerId = ownerId,
            type = state.type,
            title = state.title.trim(),
            description = combinedDescription,
            pricePerMonthVnd = (state.priceText.toLongOrNull() ?: 0L).coerceAtLeast(0L),
            depositVnd = (state.depositText.toLongOrNull() ?: 0L).coerceAtLeast(0L),
            areaSqm = (state.areaText.toDoubleOrNull() ?: 20.0).coerceAtLeast(1.0),
            roomType = state.roomType,
            currentOccupants = state.currentOccupants,
            maxOccupants = state.maxOccupants,
            amenities = state.selectedAmenities,
            imageUrls = uploadedImages,
            address = state.address.trim(),
            district = state.district,
            latitude = state.latitude,
            longitude = state.longitude,
            preferredGender = state.preferredGender,
            minAge = state.minAge,
            maxAge = state.maxAge,
            status = status,
            viewCount = originalViewCount,
            saveCount = originalSaveCount,
            createdAt = if (state.isEditMode && originalCreatedAt > 0L) originalCreatedAt else System.currentTimeMillis()
        )
    }
}
