package com.homie.app.feature.listings.ui

import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.model.ListingCatalog

data class CreateEditListingUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isEditMode: Boolean = false,
    val editingListingId: String? = null,
    val currentStep: Int = 0, // 0..3
    // Step 1: Type
    val type: String = ListingType.HAS_ROOM,
    // Step 2: Room & Location
    val title: String = "",
    val description: String = "",
    val priceText: String = "3500000",
    val depositText: String = "3500000",
    val areaText: String = "25",
    val roomType: String = "phong_tro",
    val currentOccupants: Int = 1,
    val maxOccupants: Int = 2,
    val selectedAmenities: List<String> = listOf("Wifi", "Máy lạnh"),
    val imageUris: List<String> = emptyList(),
    val district: String = ListingCatalog.districts[2], // Quận 5
    val address: String = "",
    val latitude: Double = ListingCatalog.defaultAnchor.latitude,
    val longitude: Double = ListingCatalog.defaultAnchor.longitude,
    // Step 3: Roommate criteria
    val preferredGender: String = "any",
    val minAge: Int = 18,
    val maxAge: Int = 30,
    val lifestyleNotes: String = "",
    // Step 4: Preview & warnings
    val scamWarningReasons: List<String> = emptyList(),
    val saveSucceeded: Boolean = false,
    val userMessage: String? = null
) {
    val totalSteps: Int get() = 4
}
