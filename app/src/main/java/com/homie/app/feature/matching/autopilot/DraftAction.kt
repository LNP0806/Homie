package com.homie.app.feature.matching.autopilot

import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.feature.listings.model.ListingCatalog

/** Writes of the user's own content (a listing, the profile); each waits for [Gửi] on a card, nothing is written before. */
sealed interface DraftRequest {
    /** A new listing described in words. [asDraft] saves it as a draft instead of publishing. Images are never set by autopilot. */
    data class CreateListing(
        val type: String,
        val title: String,
        val district: String,
        val priceVnd: Long,
        val areaSqm: Double,
        val roomType: String,
        val amenities: List<String>,
        val address: String,
        val description: String,
        val asDraft: Boolean
    ) : DraftRequest

    /** A change to one of the user's own listings; [listing] is the title as typed (blank when the user has only one). */
    data class EditListing(val listing: String, val newTitle: String?, val priceVnd: Long?, val status: String?) : DraftRequest {
        /** The same request with the full [title], used by the "which one?" chips. */
        fun asCommand(title: String): String = buildString {
            append("sửa tin «$title»")
            priceVnd?.let { append(" giá ${SearchFilterMapper.formatVnd(it)} đồng") }
            newTitle?.let { append(" tiêu đề mới «$it»") }
            status?.let { append(" trạng thái ${listingStatusLabel(it)}") }
        }
    }

    /** Fields of the profile the user asked to change; null = leave as is. */
    data class EditProfile(
        val displayName: String? = null,
        val school: String? = null,
        val bio: String? = null,
        val hobbies: List<String>? = null,
        val gender: String? = null,
        val minBudgetVnd: Long? = null,
        val maxBudgetVnd: Long? = null,
        val districts: List<String>? = null
    ) : DraftRequest {
        val isEmpty: Boolean
            get() = displayName == null && school == null && bio == null && hobbies == null && gender == null &&
                minBudgetVnd == null && maxBudgetVnd == null && districts == null
    }
}

val listingStatusIds = listOf(ListingStatus.ACTIVE, ListingStatus.HIDDEN, ListingStatus.MATCHED, ListingStatus.DRAFT)

fun listingStatusLabel(status: String): String = when (status) {
    ListingStatus.ACTIVE -> "đang đăng"
    ListingStatus.HIDDEN -> "ẩn"
    ListingStatus.MATCHED -> "đã tìm được người"
    ListingStatus.DRAFT -> "nháp"
    else -> status
}

fun genderLabel(gender: String): String = when (gender) {
    "male" -> "Nam"
    "female" -> "Nữ"
    else -> "Khác"
}

/** What a gateway makes of a [DraftRequest]: a card to confirm, or a question for the user. */
sealed interface DraftPrep {
    /** [send] is the only place anything is written; the controller calls it after the user taps Gửi. */
    data class Card(val title: String, val body: String, val send: suspend () -> GatewayResult) : DraftPrep
    data class Ask(val text: String, val chips: List<ChatChip> = emptyList()) : DraftPrep

    /**
     * A light, reversible change with no card (ticking a shopping item): [run] does it and reads the result back, and
     * [LightOutcome.undo] puts it back for the "Hoàn tác" button. [name] labels the undo line.
     */
    data class Light(val name: String, val run: suspend () -> LightOutcome) : DraftPrep
}

data class LightOutcome(val result: GatewayResult, val undo: (suspend () -> Unit)? = null)

interface DraftGateway {
    /** Reads what is needed (own listings, own profile) and builds the card; never writes. */
    suspend fun prepare(request: DraftRequest): DraftPrep
}

/** Used where no gateway is wired (previews, older tests). */
object NoDraftGateway : DraftGateway {
    override suspend fun prepare(request: DraftRequest): DraftPrep = DraftPrep.Ask("Chưa làm được việc này.")
}

/** Turns the model's loose arguments into [DraftRequest]s; missing or unknown details become a question. */
object DraftMapper {
    const val ARG_LISTING_TYPE = "listing_type"
    const val ARG_TITLE = "title"
    const val ARG_DISTRICT = "district"
    const val ARG_PRICE = "price"
    const val ARG_AREA = "area_sqm"
    const val ARG_ROOM_TYPE = "room_type"
    const val ARG_AMENITIES = "amenities"
    const val ARG_ADDRESS = "address"
    const val ARG_DESCRIPTION = "description"
    const val ARG_DRAFT = "as_draft"
    const val ARG_LISTING = "listing"
    const val ARG_NEW_TITLE = "new_title"
    const val ARG_STATUS = "status"
    const val ARG_NAME = "display_name"
    const val ARG_SCHOOL = "school_or_company"
    const val ARG_BIO = "bio"
    const val ARG_HOBBIES = "hobbies"
    const val ARG_GENDER = "gender"
    const val ARG_MIN_BUDGET = "min_budget"
    const val ARG_MAX_BUDGET = "max_budget"
    const val ARG_DISTRICTS = "districts"

    private val listSplit = Regex("""\s*(?:,|;|/|\bva\b|\band\b)\s*""")
    private val areaNumber = Regex("""\d+(?:[.,]\d+)?""")

    private fun Map<String, String?>.text(name: String): String? = this[name]?.trim()?.takeIf { it.isNotEmpty() }

    fun createListing(args: Map<String, String?>): AutopilotAction {
        val districtWord = args.text(ARG_DISTRICT)
        val district = districtWord?.let(SearchFilterMapper::district)
        val price = args.text(ARG_PRICE)?.let(SearchFilterMapper::parseVnd)
        val area = args.text(ARG_AREA)?.let { areaNumber.find(it.replace(',', '.'))?.value?.toDoubleOrNull() }?.takeIf { it > 0.0 }
        if (districtWord != null && district == null) {
            return AutopilotAction.Answer("Mình chưa có khu vực $districtWord. Hiện có: ${ListingCatalog.districts.joinToString(", ")}.")
        }
        val missing = listOfNotNull("quận".takeIf { district == null }, "giá thuê mỗi tháng".takeIf { price == null }, "diện tích (m²)".takeIf { area == null })
        if (missing.isNotEmpty()) return AutopilotAction.Answer("Để đăng tin mình cần thêm ${missing.joinToString(", ")}.")
        val d = district!!
        val p = price!!
        val a = area!!
        val roomType = args.text(ARG_ROOM_TYPE)?.let(SearchFilterMapper::roomType) ?: ListingCatalog.roomTypes.first().first
        val type = if (args.text(ARG_LISTING_TYPE) == ListingType.SEEKING_ROOM) ListingType.SEEKING_ROOM else ListingType.HAS_ROOM
        val amenities = splitList(args.text(ARG_AMENITIES)).mapNotNull { word ->
            val f = word.foldVi()
            ListingCatalog.amenities.firstOrNull { it.foldVi() == f } ?: ListingCatalog.amenities.firstOrNull { f.isNotEmpty() && it.foldVi().contains(f) }
        }.distinct()
        val areaText = formatArea(a)
        return AutopilotAction.Draft(
            DraftRequest.CreateListing(
                type = type,
                title = args.text(ARG_TITLE) ?: "${SearchFilterMapper.roomTypeLabel(roomType)} $d · $areaText m²",
                district = d,
                priceVnd = p,
                areaSqm = a,
                roomType = roomType,
                amenities = amenities,
                address = args.text(ARG_ADDRESS).orEmpty(),
                description = args.text(ARG_DESCRIPTION).orEmpty(),
                asDraft = args.text(ARG_DRAFT)?.lowercase() == "true"
            )
        )
    }

    fun editListing(args: Map<String, String?>): AutopilotAction {
        val price = args.text(ARG_PRICE)?.let(SearchFilterMapper::parseVnd)
        val status = args.text(ARG_STATUS)?.takeIf { it in listingStatusIds }
        val title = args.text(ARG_NEW_TITLE)
        if (price == null && status == null && title == null) {
            return AutopilotAction.Answer("Bạn muốn đổi gì ở tin này: giá, tiêu đề hay trạng thái (đang đăng, ẩn, đã tìm được người, nháp)?")
        }
        return AutopilotAction.Draft(DraftRequest.EditListing(args.text(ARG_LISTING).orEmpty(), title, price, status))
    }

    fun editProfile(args: Map<String, String?>): AutopilotAction {
        val gender = args.text(ARG_GENDER)?.lowercase()?.takeIf { it in listOf("male", "female", "other") }
        var min = args.text(ARG_MIN_BUDGET)?.let(SearchFilterMapper::parseVnd)
        var max = args.text(ARG_MAX_BUDGET)?.let(SearchFilterMapper::parseVnd)
        if (min != null && max != null && min > max) min = max.also { max = min }
        val districtWords = splitList(args.text(ARG_DISTRICTS))
        val districts = districtWords.mapNotNull(SearchFilterMapper::district).distinct()
        if (districtWords.isNotEmpty() && districts.isEmpty()) {
            return AutopilotAction.Answer("Mình chưa có khu vực ${districtWords.joinToString(", ")}. Hiện có: ${ListingCatalog.districts.joinToString(", ")}.")
        }
        val request = DraftRequest.EditProfile(
            displayName = args.text(ARG_NAME),
            school = args.text(ARG_SCHOOL),
            bio = args.text(ARG_BIO),
            hobbies = splitList(args.text(ARG_HOBBIES)).takeIf { it.isNotEmpty() },
            gender = gender,
            minBudgetVnd = min,
            maxBudgetVnd = max,
            districts = districts.takeIf { it.isNotEmpty() }
        )
        if (request.isEmpty) {
            return AutopilotAction.Answer("Bạn muốn đổi gì trong hồ sơ: tên, giới thiệu, trường/công ty, sở thích, giới tính, ngân sách hay quận ưa thích?")
        }
        return AutopilotAction.Draft(request)
    }

    private fun splitList(raw: String?): List<String> = raw?.split(listSplit)?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    fun formatArea(area: Double): String = if (area % 1.0 == 0.0) area.toInt().toString() else area.toString()
}
