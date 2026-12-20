package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.listings.model.ListingCatalog
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingSortBy
import java.util.Locale

/** Turns the model's loose arguments (with or without diacritics) into the values the search screen's filter uses. */
object SearchFilterMapper {
    const val ARG_DISTRICT = "district"
    const val ARG_MIN_PRICE = "min_price_vnd"
    const val ARG_MAX_PRICE = "max_price_vnd"
    const val ARG_ROOM_TYPE = "room_type"
    const val ARG_AMENITY = "amenity"
    const val ARG_KEYWORD = "keyword"
    const val ARG_SORT = "sort_by"

    val sortNames = listOf(ListingSortBy.PRICE_ASC, ListingSortBy.PRICE_DESC, ListingSortBy.NEWEST, ListingSortBy.RECOMMENDED)

    private val districtNumber = Regex("""^(?:quan|q\.?|district|dist\.?)\s*(\d{1,2})$""")
    private val listSplit = Regex("""\s*(?:,|;|/|\bva\b|\band\b)\s*""")
    private val plainThousands = Regex("""^\d{1,3}([.,]\d{3})+$""")
    // "1tr2" = 1,2 triệu and "2 trieu ruoi" = 2,5 triệu: a digit run right after the unit is the fraction, "ruoi" adds a half
    private val withUnit = Regex("""^(\d+(?:[.,]\d+)?)\s*(?:(tr|trieu|m|k|nghin|ngan)(?:(\d+)|\s*(ruoi))?)?$""")

    fun fromArgs(args: Map<String, String?>): SearchSpec {
        val districtWords = splitList(args[ARG_DISTRICT])
        val districts = districtWords.mapNotNull { district(it) }.distinct()
        val unknown = districtWords.filter { district(it) == null }
            .map { w -> districtNumber.matchEntire(w)?.let { "Quận ${it.groupValues[1]}" } ?: w }
        var min = args[ARG_MIN_PRICE]?.let(::parseVnd)
        var max = args[ARG_MAX_PRICE]?.let(::parseVnd)
        if (min != null && max != null && min > max) min = max.also { max = min }
        val sort = args[ARG_SORT]?.trim()?.takeIf { it in sortNames }
        return SearchSpec(
            districts = districts,
            minPriceVnd = min,
            maxPriceVnd = max,
            roomTypes = splitList(args[ARG_ROOM_TYPE]).mapNotNull(::roomType).distinct(),
            amenities = splitList(args[ARG_AMENITY]).mapNotNull(::amenity).distinct(),
            keyword = args[ARG_KEYWORD]?.trim()?.takeIf { it.isNotEmpty() },
            sortBy = sort,
            unknownDistricts = unknown
        )
    }

    /** A search starts from a clean filter, so earlier filters never silently narrow the new one. */
    fun toCriteria(spec: SearchSpec): ListingFilterCriteria = ListingFilterCriteria(
        keyword = spec.keyword.orEmpty(),
        minPriceVnd = spec.minPriceVnd ?: 0L,
        maxPriceVnd = spec.maxPriceVnd ?: ListingFilterCriteria.DEFAULT_MAX_PRICE_VND,
        districts = spec.districts,
        roomTypes = spec.roomTypes,
        amenities = spec.amenities,
        sortBy = spec.sortBy ?: ListingSortBy.RECOMMENDED
    )

    fun district(word: String): String? {
        val folded = word.foldVi()
        if (folded.isEmpty()) return null
        districtNumber.matchEntire(folded)?.let { m ->
            return ListingCatalog.districts.firstOrNull { it.foldVi() == "quan ${m.groupValues[1]}" }
        }
        return ListingCatalog.districts.firstOrNull { it.foldVi() == folded }
            ?: ListingCatalog.districts.firstOrNull { !it.startsWith("Quận") && (it.foldVi().contains(folded) || folded.contains(it.foldVi())) }
    }

    fun roomType(word: String): String? {
        val folded = word.foldVi()
        return ListingCatalog.roomTypes.firstOrNull { (code, label) -> folded == code || folded == label.foldVi() }?.first
            ?: ListingCatalog.roomTypes.firstOrNull { (_, label) -> folded.isNotEmpty() && label.foldVi().contains(folded) }?.first
    }

    fun roomTypeLabel(code: String): String = ListingCatalog.roomTypes.firstOrNull { it.first == code }?.second ?: code

    private fun amenity(word: String): String? {
        val folded = word.foldVi()
        return ListingCatalog.amenities.firstOrNull { it.foldVi() == folded }
            ?: ListingCatalog.amenities.firstOrNull { folded.isNotEmpty() && it.foldVi().contains(folded) }
    }

    /** Folded words of a list argument ("Quận 5 và Quận 3" -> ["quan 5", "quan 3"]); callers fold again, which is harmless. */
    private fun splitList(raw: String?): List<String> =
        raw?.foldVi()?.split(listSplit)?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    /**
     * "4000000", "4.000.000", "4 triệu", "4tr", "4,5 triệu", "800k" -> VND; a bare number below 1000 is taken as
     * millions ("4" for «dưới 4 triệu»). Zero, negative or unreadable values give null.
     */
    fun parseVnd(raw: String): Long? {
        val text = raw.foldVi().replace("vnd", "").replace("dong", "").replace("d/thang", "").trim()
        if (text.isEmpty()) return null
        if (plainThousands.matches(text)) return text.filter { it.isDigit() }.toLongOrNull()?.takeIf { it > 0 }
        val m = withUnit.matchEntire(text) ?: return text.toDoubleOrNull()?.let(::scaleBare)
        var number = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        if (m.groupValues[3].isNotEmpty()) number += ("0." + m.groupValues[3]).toDouble()
        if (m.groupValues[4].isNotEmpty()) number += 0.5
        val value = when (m.groupValues[2]) {
            "tr", "trieu", "m" -> number * 1_000_000
            "k", "nghin", "ngan" -> number * 1_000
            else -> return scaleBare(number)
        }
        return Math.round(value).takeIf { it > 0 }
    }

    private fun scaleBare(number: Double): Long? {
        val vnd = if (number < 1_000) number * 1_000_000 else number
        return Math.round(vnd).takeIf { it > 0 }
    }

    fun formatVnd(value: Long): String = String.format(Locale.US, "%,d", value).replace(',', '.')
}
