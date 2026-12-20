package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.LifestyleProfile
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.model.ListingCatalog
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * [DraftGateway] over the repositories the Đăng tin, Tin của tôi and Hồ sơ screens use. [prepare] only reads; the
 * write sits in the card's `send`, which the controller runs after the user taps Gửi.
 */
class RepositoryDraftGateway @Inject constructor(
    private val session: SessionRepository,
    private val listings: ListingRepository,
    private val profiles: IdentityProfileRepository,
    private val lifestyle: LifestyleProfileRepository
) : DraftGateway {

    override suspend fun prepare(request: DraftRequest): DraftPrep {
        val uid = session.currentUserIdOrNull() ?: return DraftPrep.Ask("Bạn chưa đăng nhập.")
        return when (request) {
            is DraftRequest.CreateListing -> createListing(uid, request)
            is DraftRequest.EditListing -> editListing(uid, request)
            is DraftRequest.EditProfile -> editProfile(uid, request)
        }
    }

    private fun createListing(uid: String, r: DraftRequest.CreateListing): DraftPrep {
        // shortcut: no street address is asked for; the district stands in so the listing passes validation, upgrade by asking for it
        val address = r.address.ifBlank { "${r.district}, TP.HCM" }
        val anchor = ListingCatalog.landmarks.firstOrNull { it.district == r.district } ?: ListingCatalog.defaultAnchor
        val status = if (r.asDraft) ListingStatus.DRAFT else ListingStatus.ACTIVE
        val listing = Listing(
            ownerId = uid,
            type = r.type,
            title = r.title,
            description = r.description,
            pricePerMonthVnd = r.priceVnd,
            depositVnd = r.priceVnd,
            areaSqm = r.areaSqm,
            roomType = r.roomType,
            amenities = r.amenities,
            address = address,
            district = r.district,
            latitude = anchor.latitude,
            longitude = anchor.longitude,
            status = status
        )
        val body = buildString {
            append("${SearchFilterMapper.roomTypeLabel(r.roomType)} · ${r.district} · ${DraftMapper.formatArea(r.areaSqm)} m² · ${SearchFilterMapper.formatVnd(r.priceVnd)}đ/tháng")
            if (r.amenities.isNotEmpty()) append("\nTiện ích: ${r.amenities.joinToString(", ")}")
            append("\nĐịa chỉ: $address" + if (r.address.isBlank()) " (chưa có số nhà)" else "")
            append("\nẢnh: chưa có, mình không chọn ảnh được; bạn thêm sau ở Tin của tôi.")
        }
        val done = if (r.asDraft) "Đã lưu nháp “${r.title}”" else "Đã đăng tin “${r.title}”"
        return DraftPrep.Card(
            title = (if (r.asDraft) "Lưu nháp tin: " else "Đăng tin: ") + r.title,
            body = body,
            send = { result(listings.createListing(listing), done) }
        )
    }

    private suspend fun editListing(uid: String, r: DraftRequest.EditListing): DraftPrep {
        val mine = listings.observeMyListings(uid).first()
        val words = r.listing.titleWords()
        val found = when {
            words.isEmpty() -> mine
            else -> mine.filter { l -> l.title.titleWords().containsAll(words) }
        }
        val target = when (found.size) {
            0 -> return DraftPrep.Ask(if (mine.isEmpty()) "Bạn chưa có tin đăng nào." else "Mình không thấy tin “${r.listing}” trong Tin của tôi.")
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn sửa tin nào?", found.map { ChatChip(it.title, r.asCommand(it.title)) })
        }
        val lines = buildList {
            r.newTitle?.let { add("Tiêu đề: “${target.title}” → “$it”") }
            r.priceVnd?.let { add("Giá: ${SearchFilterMapper.formatVnd(target.pricePerMonthVnd)}đ → ${SearchFilterMapper.formatVnd(it)}đ/tháng") }
            r.status?.let { add("Trạng thái: ${listingStatusLabel(target.status)} → ${listingStatusLabel(it)}") }
        }
        val updated = target.copy(
            title = r.newTitle ?: target.title,
            pricePerMonthVnd = r.priceVnd ?: target.pricePerMonthVnd,
            status = r.status ?: target.status
        )
        return DraftPrep.Card(
            title = "Sửa tin: ${target.title}",
            body = lines.joinToString("\n"),
            send = { result(listings.updateListing(updated), "Đã cập nhật tin “${updated.title}”") }
        )
    }

    private suspend fun editProfile(uid: String, r: DraftRequest.EditProfile): DraftPrep {
        val user = profiles.observeUser(uid).first() ?: return DraftPrep.Ask("Mình chưa đọc được hồ sơ của bạn, thử lại nhé.")
        val lines = buildList {
            r.displayName?.let { add("Tên hiển thị: $it") }
            r.bio?.let { add("Giới thiệu: “$it”") }
            r.school?.let { add("Trường/công ty: $it") }
            r.hobbies?.let { add("Sở thích: ${it.joinToString(", ")}") }
            r.gender?.let { add("Giới tính: ${genderLabel(it)}") }
            r.minBudgetVnd?.let { add("Ngân sách từ: ${SearchFilterMapper.formatVnd(it)}đ/tháng") }
            r.maxBudgetVnd?.let { add("Ngân sách đến: ${SearchFilterMapper.formatVnd(it)}đ/tháng") }
            r.districts?.let { add("Quận ưa thích: ${it.joinToString(", ")}") }
        }
        val updated = user.copy(
            displayName = r.displayName ?: user.displayName,
            bio = r.bio ?: user.bio,
            schoolOrCompany = r.school ?: user.schoolOrCompany,
            hobbies = r.hobbies ?: user.hobbies,
            gender = r.gender ?: user.gender
        )
        val needsLifestyle = r.minBudgetVnd != null || r.maxBudgetVnd != null || r.districts != null
        return DraftPrep.Card(
            title = "Cập nhật hồ sơ",
            body = lines.joinToString("\n"),
            send = {
                val profileResult = if (updated != user) profiles.updateProfile(updated) else AppResult.Success(Unit)
                if (profileResult is AppResult.Error) {
                    GatewayResult.Failed(profileResult.message)
                } else if (!needsLifestyle) {
                    GatewayResult.Done("Đã cập nhật hồ sơ")
                } else {
                    val base = lifestyle.observeProfile(uid).first() ?: LifestyleProfile(uid = uid)
                    val next = base.copy(
                        minBudgetVnd = r.minBudgetVnd ?: base.minBudgetVnd,
                        maxBudgetVnd = r.maxBudgetVnd ?: base.maxBudgetVnd,
                        preferredDistricts = r.districts ?: base.preferredDistricts,
                        updatedAt = System.currentTimeMillis()
                    )
                    result(lifestyle.saveProfile(next), "Đã cập nhật hồ sơ")
                }
            }
        )
    }

    /** Whole words of a title without case, diacritics or punctuation, so a title typed back from a chip ("… · 20 m²") still matches. */
    private fun String.titleWords(): Set<String> = foldVi().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

    private fun result(outcome: AppResult<*>, done: String): GatewayResult = when (outcome) {
        is AppResult.Success -> GatewayResult.Done(done)
        is AppResult.Error -> GatewayResult.Failed(outcome.message)
        AppResult.Loading -> GatewayResult.Failed("Chưa hoàn tất, thử lại nhé.")
    }
}
