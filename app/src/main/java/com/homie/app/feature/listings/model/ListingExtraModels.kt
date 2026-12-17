package com.homie.app.feature.listings.model

import com.homie.app.core.domain.CompatibilityBreakdown
import com.homie.app.core.model.Listing
import com.homie.app.core.model.User

/**
 * Firestore document: saved_listings/{uid}_{listingId}
 */
data class SavedListing(
    val id: String = "",
    val userId: String = "",
    val listingId: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis()
)

/**
 * Firestore document: saved_filters/{filterId}
 * Stored with flat Firestore-friendly primitive fields.
 */
data class SavedFilter(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val keyword: String = "",
    val type: String? = null,
    val minPriceVnd: Long = 0L,
    val maxPriceVnd: Long = ListingFilterCriteria.DEFAULT_MAX_PRICE_VND,
    val districts: List<String> = emptyList(),
    val roomTypes: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val preferredGender: String = "any",
    val minCompatibilityPercent: Int = 0,
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val centerLabel: String = "",
    val radiusKm: Double? = null,
    val sortBy: String = ListingSortBy.RECOMMENDED,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toCriteria(): ListingFilterCriteria = ListingFilterCriteria(
        keyword = keyword,
        type = type,
        minPriceVnd = minPriceVnd,
        maxPriceVnd = maxPriceVnd,
        districts = districts,
        roomTypes = roomTypes,
        amenities = amenities,
        preferredGender = preferredGender,
        minCompatibilityPercent = minCompatibilityPercent,
        centerLat = centerLat,
        centerLng = centerLng,
        centerLabel = centerLabel,
        radiusKm = radiusKm,
        sortBy = sortBy
    )
}

/**
 * Firestore document: view_history/{uid}_{listingId}
 */
data class ViewHistoryEntry(
    val id: String = "",
    val userId: String = "",
    val listingId: String = "",
    val viewedAt: Long = System.currentTimeMillis()
)

object ListingSortBy {
    const val RECOMMENDED = "recommended"
    const val PRICE_ASC = "price_asc"
    const val PRICE_DESC = "price_desc"
    const val NEWEST = "newest"
    const val NEAREST = "nearest"
}

/**
 * Rich filter & sort criteria shared across Home Feed, Search & Filter, and Map View.
 */
data class ListingFilterCriteria(
    val keyword: String = "",
    val type: String? = null,
    val minPriceVnd: Long = 0L,
    val maxPriceVnd: Long = DEFAULT_MAX_PRICE_VND,
    val districts: List<String> = emptyList(),
    val roomTypes: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val preferredGender: String = "any",
    val minCompatibilityPercent: Int = 0,
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val centerLabel: String = "",
    val radiusKm: Double? = null,
    val sortBy: String = ListingSortBy.RECOMMENDED
) {
    val isAdvancedActive: Boolean
        get() = keyword.isNotBlank() ||
            minPriceVnd > 0L ||
            maxPriceVnd < DEFAULT_MAX_PRICE_VND ||
            districts.isNotEmpty() ||
            roomTypes.isNotEmpty() ||
            amenities.isNotEmpty() ||
            preferredGender != "any" ||
            minCompatibilityPercent > 0 ||
            radiusKm != null ||
            sortBy != ListingSortBy.RECOMMENDED

    fun toSavedFilter(id: String, userId: String, name: String, createdAt: Long): SavedFilter = SavedFilter(
        id = id,
        userId = userId,
        name = name,
        keyword = keyword,
        type = type,
        minPriceVnd = minPriceVnd,
        maxPriceVnd = maxPriceVnd,
        districts = districts,
        roomTypes = roomTypes,
        amenities = amenities,
        preferredGender = preferredGender,
        minCompatibilityPercent = minCompatibilityPercent,
        centerLat = centerLat,
        centerLng = centerLng,
        centerLabel = centerLabel,
        radiusKm = radiusKm,
        sortBy = sortBy,
        createdAt = createdAt
    )

    companion object {
        const val DEFAULT_MAX_PRICE_VND = 15_000_000L
    }
}

/**
 * UI-ready listing enriched with owner profile, compatibility breakdown, distance, and saved state.
 */
data class ListingWithMeta(
    val listing: Listing,
    val owner: User? = null,
    val compatibility: CompatibilityBreakdown? = null,
    val distanceKm: Double? = null,
    val estimatedMinutes: Int? = null,
    val isSaved: Boolean = false,
    val savedNote: String = ""
) {
    val compatibilityPercent: Int
        get() = compatibility?.overallScorePercent ?: 0
}

/** Landmark preset for quick distance calculation & map radius anchor in HCMC. */
data class HcmLandmark(
    val id: String,
    val name: String,
    val district: String,
    val latitude: Double,
    val longitude: Double
)

object ListingCatalog {
    val roomTypes: List<Pair<String, String>> = listOf(
        "phong_tro" to "Phòng trọ",
        "chung_cu_mini" to "Chung cư mini",
        "can_ho" to "Căn hộ",
        "nha_nguyen_can" to "Nhà nguyên căn"
    )

    val amenities: List<String> = listOf(
        "Wifi",
        "Máy lạnh",
        "Máy giặt",
        "Chỗ để xe",
        "Bếp riêng",
        "Tủ lạnh",
        "Giờ giấc tự do",
        "Cho nuôi thú cưng",
        "Bảo vệ 24/7",
        "Ban công"
    )

    val districts: List<String> = listOf(
        "Quận 1",
        "Quận 3",
        "Quận 5",
        "Quận 7",
        "Quận 10",
        "Bình Thạnh",
        "Phú Nhuận",
        "Gò Vấp",
        "Thủ Đức"
    )

    val landmarks: List<HcmLandmark> = listOf(
        HcmLandmark("hcmus_q5", "ĐH Khoa học Tự nhiên (Q.5)", "Quận 5", 10.762913, 106.682171),
        HcmLandmark("hcmut_q10", "ĐH Bách khoa (Q.10)", "Quận 10", 10.772110, 106.657891),
        HcmLandmark("ueh_q3", "ĐH Kinh tế TP.HCM (Q.3)", "Quận 3", 10.778230, 106.694120),
        HcmLandmark("ftu_bt", "ĐH Ngoại thương (Bình Thạnh)", "Bình Thạnh", 10.806840, 106.714510),
        HcmLandmark("hcmus_td", "Làng ĐH Thủ Đức", "Thủ Đức", 10.875650, 106.799130),
        HcmLandmark("center_q1", "Trung tâm Quận 1", "Quận 1", 10.776889, 106.700806),
        HcmLandmark("gv_center", "Ngã 6 Gò Vấp", "Gò Vấp", 10.827360, 106.678950)
    )

    val defaultAnchor: HcmLandmark = landmarks.first()

    fun roomTypeLabel(code: String): String =
        roomTypes.firstOrNull { it.first == code }?.second ?: "Phòng trọ"

    fun anchorForSchoolOrDefault(schoolOrCompany: String): HcmLandmark {
        val lower = schoolOrCompany.lowercase()
        return when {
            "bách khoa" in lower -> landmarks[1]
            "kinh tế" in lower -> landmarks[2]
            "ngoại thương" in lower -> landmarks[3]
            "thủ đức" in lower -> landmarks[4]
            "quận 1" in lower || "phần mềm" in lower -> landmarks[5]
            "gò vấp" in lower -> landmarks[6]
            else -> defaultAnchor
        }
    }
}
