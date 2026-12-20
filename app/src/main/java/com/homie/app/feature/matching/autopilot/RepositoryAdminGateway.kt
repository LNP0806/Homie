package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.Report
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.admin.data.AdminManagementRepository
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.ModerationAction
import com.homie.app.feature.identity.data.IdentityProfileRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * [ModuleGateway] for the Admin screens. The signed-in user's role is read first (the same check the Admin screens
 * make) and anyone who is not an admin gets a refusal; every write waits for Gửi on a card that names the target.
 * Deleting a user is never offered.
 */
class RepositoryAdminGateway @Inject constructor(
    private val session: SessionRepository,
    private val profiles: IdentityProfileRepository,
    private val moderation: AdminModerationRepository,
    private val management: AdminManagementRepository
) : ModuleGateway {

    override suspend fun prepare(request: ModuleRequest): DraftPrep {
        if (request !is AdminRequest.Act) return DraftPrep.Ask("Chưa làm được việc này.")
        val uid = session.currentUserIdOrNull() ?: return DraftPrep.Ask("Bạn chưa đăng nhập.")
        if (profiles.observeUser(uid).first()?.role != UserRole.ADMIN) return DraftPrep.Ask(NOT_ADMIN)
        return when (request.kind) {
            AdminKind.HIDE_LISTING -> hideListing(uid, request)
            AdminKind.UNHIDE_LISTING -> unhideListing(request)
            AdminKind.APPROVE_KYC, AdminKind.REJECT_KYC -> kyc(uid, request)
            AdminKind.GRANT_ADMIN, AdminKind.REVOKE_ADMIN, AdminKind.HIDE_PROFILE -> user(uid, request)
        }
    }

    private suspend fun hideListing(adminId: String, r: AdminRequest.Act): DraftPrep {
        val reports = moderation.observeReports().first().filter { it.targetType == "listing" && it.status in OPEN_REPORT }
        if (reports.isEmpty()) return DraftPrep.Ask("Hiện không có tin nào đang bị báo cáo.")
        val byId = management.observeListings().first().associateBy { it.id }
        val reported: List<Pair<Listing, Report>> = reports.mapNotNull { rep -> byId[rep.targetId]?.let { it to rep } }.distinctBy { it.first.id }
        val found = reported.matchingTitle(r.target) { it.first.title }
        val (listing, report) = when (found.size) {
            0 -> return DraftPrep.Ask("Mình không thấy tin bị báo cáo “${r.target}”.", reported.take(MAX_CHIPS).map { ChatChip(it.first.title, r.asCommand(it.first.title)) })
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn ẩn tin nào?", found.take(MAX_CHIPS).map { ChatChip(it.first.title, r.asCommand(it.first.title)) })
        }
        if (listing.status == ListingStatus.HIDDEN) return DraftPrep.Ask("Tin “${listing.title}” đã được ẩn rồi.")
        return DraftPrep.Card(
            "Ẩn tin bị báo cáo: ${listing.title}",
            "Lý do báo cáo: ${report.reason.ifBlank { "không ghi" }}\nTin sẽ ẩn với mọi người và báo cáo được đánh dấu đã xử lý.",
            send = { asResult(moderation.resolveReport(report.id, ModerationAction.HIDE_LISTING, "Ẩn qua trợ lý Homie", adminId), "Đã ẩn tin “${listing.title}”") }
        )
    }

    private suspend fun unhideListing(r: AdminRequest.Act): DraftPrep {
        val hidden = management.observeListings().first().filter { it.status == ListingStatus.HIDDEN }
        if (hidden.isEmpty()) return DraftPrep.Ask("Hiện không có tin nào đang bị ẩn.")
        val found = hidden.matchingTitle(r.target) { it.title }
        val listing = when (found.size) {
            0 -> return DraftPrep.Ask("Mình không thấy tin đang ẩn “${r.target}”.", hidden.take(MAX_CHIPS).map { ChatChip(it.title, r.asCommand(it.title)) })
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn hiện lại tin nào?", found.take(MAX_CHIPS).map { ChatChip(it.title, r.asCommand(it.title)) })
        }
        return DraftPrep.Card(
            "Hiện lại tin: ${listing.title}", "Tin sẽ đăng lại và mọi người thấy được.",
            send = { asResult(management.updateListingStatus(listing.id, ListingStatus.ACTIVE), "Đã hiện lại tin “${listing.title}”") }
        )
    }

    private suspend fun kyc(adminId: String, r: AdminRequest.Act): DraftPrep {
        val pending = moderation.observeVerifications().first().filter { it.status == VerificationStatus.PENDING }
        if (pending.isEmpty()) return DraftPrep.Ask("Hiện không có yêu cầu KYC nào đang chờ.")
        val names = management.observeUsers().first().associate { it.uid to it.displayName }
        val people = pending.map { PersonRef(it.userId, names[it.userId]?.ifBlank { null } ?: it.extractedFullName, requestId = it.id) }
        val person = when (val found = PersonResolver.resolve(r.target, people)) {
            PersonResolver.Resolution.None -> return DraftPrep.Ask("Mình không thấy yêu cầu KYC của ${r.target}.", people.take(MAX_CHIPS).map { ChatChip(it.name, r.asCommand(it.name)) })
            is PersonResolver.Resolution.Many -> return DraftPrep.Ask("Bạn muốn nói ${r.target} nào?", found.people.map { ChatChip(it.name, r.asCommand(it.name)) })
            is PersonResolver.Resolution.One -> found.person
        }
        val request = pending.first { it.id == person.requestId }
        val who = "${person.name}" + if (request.extractedFullName.isNotBlank() && request.extractedFullName != person.name) " (giấy tờ: ${request.extractedFullName})" else ""
        if (r.kind == AdminKind.APPROVE_KYC) {
            return DraftPrep.Card(
                "Duyệt KYC: ${person.name}", "Người nộp: $who\nSau khi duyệt, tài khoản được đánh dấu đã xác minh và nhận thông báo.",
                send = { asResult(moderation.approveVerification(request.id, adminId), "Đã duyệt KYC của ${person.name}") }
            )
        }
        if (r.reason.isBlank()) return DraftPrep.Ask("Lý do từ chối KYC của ${person.name} là gì?")
        return DraftPrep.Card(
            "Từ chối KYC: ${person.name}", "Người nộp: $who\nLý do: ${r.reason}",
            send = { asResult(moderation.rejectVerification(request.id, adminId, r.reason), "Đã từ chối KYC của ${person.name}") }
        )
    }

    private suspend fun user(adminId: String, r: AdminRequest.Act): DraftPrep {
        val users = management.observeUsers().first()
        val people = users.map { PersonRef(it.uid, it.displayName) }
        val person = when (val found = PersonResolver.resolve(r.target, people)) {
            PersonResolver.Resolution.None -> return DraftPrep.Ask("Mình không thấy người dùng ${r.target}.")
            is PersonResolver.Resolution.Many -> return DraftPrep.Ask("Bạn muốn nói ${r.target} nào?", found.people.take(MAX_CHIPS).map { ChatChip(it.name, r.asCommand(it.name)) })
            is PersonResolver.Resolution.One -> found.person
        }
        if (person.userId == adminId) return DraftPrep.Ask("Bạn không thể đổi quyền hay ẩn hồ sơ của chính mình ở đây.")
        val target = users.first { it.uid == person.userId }
        return when (r.kind) {
            AdminKind.GRANT_ADMIN -> {
                if (target.role == UserRole.ADMIN) return DraftPrep.Ask("${target.displayName} đã là admin rồi.")
                DraftPrep.Card(
                    "Cấp quyền admin cho ${target.displayName}", "${target.displayName} sẽ vào được các màn quản trị và xử lý báo cáo, KYC.",
                    send = { asResult(management.toggleUserRole(target.uid), "Đã cấp quyền admin cho ${target.displayName}") }
                )
            }
            AdminKind.REVOKE_ADMIN -> {
                if (target.role != UserRole.ADMIN) return DraftPrep.Ask("${target.displayName} không phải admin.")
                DraftPrep.Card(
                    "Thu hồi quyền admin của ${target.displayName}", "${target.displayName} sẽ trở lại là người dùng thường.",
                    send = { asResult(management.toggleUserRole(target.uid), "Đã thu hồi quyền admin của ${target.displayName}") }
                )
            }
            else -> {
                if (!target.isProfileVisible) return DraftPrep.Ask("Hồ sơ của ${target.displayName} đã bị ẩn rồi.")
                DraftPrep.Card(
                    "Ẩn hồ sơ của ${target.displayName}", "Hồ sơ sẽ không còn hiện trong tìm kiếm và ghép đôi.",
                    send = { asResult(management.toggleUserVisibility(target.uid), "Đã ẩn hồ sơ của ${target.displayName}") }
                )
            }
        }
    }

    companion object {
        const val NOT_ADMIN = "Việc này chỉ dành cho quản trị viên, tài khoản của bạn chưa có quyền admin nên mình không làm được."
        private val OPEN_REPORT = setOf("open", "reviewing")
        private const val MAX_CHIPS = 6
    }
}
