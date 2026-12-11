package com.homie.app.core.model

/**
 * Firestore document: listings/{listingId}
 */
data class Listing(
    val id: String = "",
    val ownerId: String = "",
    val type: String = ListingType.HAS_ROOM,
    val title: String = "",
    val description: String = "",
    val pricePerMonthVnd: Long = 0L,
    val depositVnd: Long = 0L,
    val areaSqm: Double = 0.0,
    val roomType: String = "phong_tro", // phong_tro | chung_cu_mini | can_ho | nha_nguyen_can
    val currentOccupants: Int = 1,
    val maxOccupants: Int = 2,
    val amenities: List<String> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val address: String = "",
    val district: String = "",
    val latitude: Double = 10.762622,
    val longitude: Double = 106.660172,
    val preferredGender: String = "any",
    val minAge: Int = 18,
    val maxAge: Int = 30,
    val status: String = ListingStatus.ACTIVE,
    val viewCount: Int = 0,
    val saveCount: Int = 0,
    val aiScamFlagged: Boolean = false,
    val aiScamReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object ListingType {
    const val HAS_ROOM = "has_room"         // Có phòng – tìm người
    const val SEEKING_ROOM = "seeking_room" // Tìm phòng – tìm bạn
}

object ListingStatus {
    const val ACTIVE = "active"
    const val DRAFT = "draft"
    const val HIDDEN = "hidden"
    const val MATCHED = "matched"
}
