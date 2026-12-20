package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.session.SessionRepository
import com.homie.app.core.model.Listing
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.SQUAD_MAX_MEMBERS
import com.homie.app.feature.matching.data.SquadDetail
import com.homie.app.feature.matching.data.SquadRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** [ModuleGateway] for Nhóm thuê chung, over the repositories the squad screen uses; every write waits for Gửi. */
class RepositorySquadGateway @Inject constructor(
    private val session: SessionRepository,
    private val squads: SquadRepository,
    private val matches: MatchRepository,
    private val listings: ListingRepository
) : ModuleGateway {

    override suspend fun prepare(request: ModuleRequest): DraftPrep {
        if (request !is SquadRequest) return DraftPrep.Ask("Chưa làm được việc này.")
        val uid = session.currentUserIdOrNull() ?: return DraftPrep.Ask("Bạn chưa đăng nhập.")
        return when (request) {
            is SquadRequest.Create -> create(uid, request)
            is SquadRequest.Pin -> pin(uid, request)
            is SquadRequest.Vote -> vote(uid, request)
        }
    }

    private suspend fun create(uid: String, r: SquadRequest.Create): DraftPrep {
        val max = r.maxMembers ?: SQUAD_MAX_MEMBERS
        if (max < 2) return DraftPrep.Ask("Một nhóm cần ít nhất 2 người (bạn và 1 người đã ghép đôi).")
        if (max > SQUAD_MAX_MEMBERS) return DraftPrep.Ask("Nhóm thuê chung tối đa $SQUAD_MAX_MEMBERS người, bạn muốn nhóm bao nhiêu người (2 đến $SQUAD_MAX_MEMBERS)?")
        val people = matches.matches(uid).first().map { PersonRef(it.otherUser.uid, it.otherUser.displayName) }
        if (people.isEmpty()) return DraftPrep.Ask("Bạn chưa có ai ghép đôi để mời vào nhóm, nên mình chưa tạo nhóm được.")
        if (r.members.isEmpty()) {
            return DraftPrep.Ask(
                "Bạn muốn mời ai vào nhóm “${r.name}” (đã ghép đôi, tối đa ${max - 1} người)?",
                people.map { ChatChip(it.name, r.asCommand(listOf(it.name))) }
            )
        }
        val chosen = mutableListOf<PersonRef>()
        for (name in r.members) {
            when (val found = PersonResolver.resolve(name, people)) {
                PersonResolver.Resolution.None ->
                    return DraftPrep.Ask("Mình không thấy $name trong danh sách ghép đôi.", people.map { ChatChip(it.name, r.asCommand(listOf(it.name))) })
                is PersonResolver.Resolution.Many ->
                    return DraftPrep.Ask("Bạn muốn nói $name nào?", found.people.map { ChatChip(it.name, r.asCommand(listOf(it.name))) })
                is PersonResolver.Resolution.One -> chosen += found.person
            }
        }
        val members = chosen.distinctBy { it.userId }
        if (members.size + 1 > max) return DraftPrep.Ask("Nhóm tối đa $max người (cả bạn), bạn chọn tối đa ${max - 1} người để mời nhé.")
        return DraftPrep.Card(
            "Tạo nhóm thuê chung: ${r.name}",
            "Thành viên: bạn (trưởng nhóm), ${members.joinToString(", ") { it.name }}\nSố người: ${members.size + 1}/$max\n" +
                "Ứng dụng giới hạn nhóm tối đa $SQUAD_MAX_MEMBERS người; con số bạn nói chỉ dùng để kiểm tra danh sách mời.",
            send = { asResult(squads.create(uid, r.name, members.map { it.userId }), "Đã tạo nhóm “${r.name}”") }
        )
    }

    private sealed interface Picked {
        data class One(val detail: SquadDetail) : Picked
        data class Ask(val prep: DraftPrep.Ask) : Picked
    }

    private suspend fun pickSquad(uid: String, typed: String, again: (String) -> String): Picked {
        val mine = squads.squads(uid).first()
        if (mine.isEmpty()) return Picked.Ask(DraftPrep.Ask("Bạn chưa ở trong nhóm thuê chung nào."))
        val found = mine.matchingTitle(typed) { it.squad.name }
        return when (found.size) {
            0 -> Picked.Ask(DraftPrep.Ask("Mình không thấy nhóm “$typed”.", mine.map { ChatChip(it.squad.name, again(it.squad.name)) }))
            1 -> Picked.One(found.single())
            else -> Picked.Ask(DraftPrep.Ask("Bạn muốn dùng nhóm nào?", found.map { ChatChip(it.squad.name, again(it.squad.name)) }))
        }
    }

    private suspend fun pin(uid: String, r: SquadRequest.Pin): DraftPrep {
        val detail = when (val p = pickSquad(uid, r.squad) { name -> "ghim tin «${r.listing}» vào nhóm $name" }) {
            is Picked.One -> p.detail
            is Picked.Ask -> return p.prep
        }
        val found = listings.observeActiveListings().first().matchingTitle(r.listing) { it.title }
        val listing = when (found.size) {
            0 -> return DraftPrep.Ask("Mình không thấy tin “${r.listing}”.")
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn ghim tin nào?", found.take(MAX_CHIPS).map { ChatChip(it.title, r.asCommand(it.title, detail.squad.name)) })
        }
        if (listing.id in detail.squad.pinnedListingIds) return DraftPrep.Ask("Tin “${listing.title}” đã được ghim trong nhóm ${detail.squad.name} rồi.")
        return DraftPrep.Card(
            "Ghim tin vào nhóm ${detail.squad.name}",
            "${listing.title}\n${listing.district} · ${SearchFilterMapper.formatVnd(listing.pricePerMonthVnd)}đ/tháng",
            send = { asResult(squads.pinListing(uid, detail.squad.id, listing.id), "Đã ghim “${listing.title}” vào nhóm ${detail.squad.name}") }
        )
    }

    private suspend fun vote(uid: String, r: SquadRequest.Vote): DraftPrep {
        val detail = when (val p = pickSquad(uid, r.squad) { name -> "bầu chọn tin «${r.listing}» trong nhóm $name" }) {
            is Picked.One -> p.detail
            is Picked.Ask -> return p.prep
        }
        if (detail.squad.pinnedListingIds.isEmpty()) return DraftPrep.Ask("Nhóm ${detail.squad.name} chưa ghim tin nào để bầu chọn.")
        val pinned: List<Listing> = detail.squad.pinnedListingIds.mapNotNull { listings.observeListing(it).first() }
        val found = pinned.matchingTitle(r.listing) { it.title }
        val listing = when (found.size) {
            0 -> return DraftPrep.Ask("Mình không thấy tin “${r.listing}” trong các tin đã ghim.", pinned.map { ChatChip(it.title, r.asCommand(it.title, detail.squad.name)) })
            1 -> found.single()
            else -> return DraftPrep.Ask("Bạn muốn bầu chọn tin nào?", found.map { ChatChip(it.title, r.asCommand(it.title, detail.squad.name)) })
        }
        if (detail.myVote == listing.id) return DraftPrep.Ask("Bạn đã bầu chọn “${listing.title}” rồi.")
        val votes = detail.votesByListing[listing.id] ?: 0
        return DraftPrep.Card(
            "Bầu chọn tin trong nhóm ${detail.squad.name}",
            "${listing.title}\nHiện có $votes phiếu" + if (detail.myVote != null) "\nPhiếu cũ của bạn sẽ chuyển sang tin này." else "",
            send = { asResult(squads.vote(uid, detail.squad.id, listing.id), "Đã bầu chọn “${listing.title}”") }
        )
    }

    private companion object {
        const val MAX_CHIPS = 6
    }
}
