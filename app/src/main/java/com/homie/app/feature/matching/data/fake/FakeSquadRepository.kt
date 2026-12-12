package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.data.fake.FakeDataset
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Squad
import com.homie.app.feature.matching.data.SQUAD_MAX_MEMBERS
import com.homie.app.feature.matching.data.SquadDetail
import com.homie.app.feature.matching.data.SquadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** In-memory squads, seeded with one led by `demo_huy` that includes `demo_me` and two pinned listings. */
@Singleton
class FakeSquadRepository internal constructor(private val clock: () -> Long) : SquadRepository {

    @Inject
    constructor() : this({ System.currentTimeMillis() })

    private data class State(
        val squads: List<Squad>,
        /** squadId -> (userId -> listingId voted for) */
        val votes: Map<String, Map<String, String>>
    )

    private val state = MutableStateFlow(seed())

    override fun squads(userId: String): Flow<List<SquadDetail>> = state.map { s ->
        s.squads
            .filter { userId in it.memberIds }
            .sortedByDescending { it.createdAt }
            .map { squad ->
                val votes = s.votes[squad.id].orEmpty()
                SquadDetail(
                    squad = squad,
                    members = squad.memberIds.mapNotNull(FakeDataset::userById),
                    votesByListing = squad.pinnedListingIds.associateWith { listing -> votes.values.count { it == listing } },
                    myVote = votes[userId]
                )
            }
    }

    override suspend fun create(userId: String, name: String, memberIds: List<String>): AppResult<Squad> {
        val others = memberIds.distinct()
        return when {
            name.isBlank() -> AppResult.Error("Vui lòng nhập tên nhóm")
            others.isEmpty() -> AppResult.Error("Chọn ít nhất 1 thành viên")
            userId in others -> AppResult.Error("Bạn đã là trưởng nhóm")
            others.size + 1 > SQUAD_MAX_MEMBERS -> AppResult.Error("Nhóm tối đa $SQUAD_MAX_MEMBERS thành viên")
            others.any { FakeDataset.userById(it) == null } -> AppResult.Error("Thành viên không hợp lệ")
            else -> {
                val squad = Squad(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    leaderId = userId,
                    memberIds = listOf(userId) + others,
                    createdAt = clock()
                )
                state.update { it.copy(squads = it.squads + squad) }
                AppResult.Success(squad)
            }
        }
    }

    override suspend fun pinListing(userId: String, squadId: String, listingId: String): AppResult<Unit> {
        val id = listingId.trim()
        val squad = memberSquad(userId, squadId) ?: return AppResult.Error("Bạn không thuộc nhóm này")
        return when {
            id.isEmpty() -> AppResult.Error("Vui lòng nhập mã tin đăng")
            id in squad.pinnedListingIds -> AppResult.Error("Tin đăng đã được ghim")
            else -> {
                state.update { s ->
                    s.copy(squads = s.squads.map {
                        if (it.id == squadId) it.copy(pinnedListingIds = it.pinnedListingIds + id) else it
                    })
                }
                AppResult.Success(Unit)
            }
        }
    }

    override suspend fun vote(userId: String, squadId: String, listingId: String): AppResult<Unit> {
        val squad = memberSquad(userId, squadId) ?: return AppResult.Error("Bạn không thuộc nhóm này")
        if (listingId !in squad.pinnedListingIds) return AppResult.Error("Tin đăng chưa được ghim")
        state.update { s ->
            s.copy(votes = s.votes + (squadId to s.votes[squadId].orEmpty() + (userId to listingId)))
        }
        return AppResult.Success(Unit)
    }

    private fun memberSquad(userId: String, squadId: String): Squad? =
        state.value.squads.firstOrNull { it.id == squadId && userId in it.memberIds }

    private fun seed(): State {
        val squad = Squad(
            id = "seed_squad",
            name = "Nhóm tìm phòng Quận 7",
            leaderId = "demo_huy",
            memberIds = listOf("demo_huy", DEMO_USER_ID, "demo_trang"),
            targetBudgetVnd = 3_000_000L,
            targetDistricts = listOf("Quận 7"),
            pinnedListingIds = listOf("listing_q7_sunrise", "listing_q1_studio"),
            createdAt = clock() - 24 * 60 * 60_000L
        )
        return State(
            squads = listOf(squad),
            votes = mapOf(squad.id to mapOf("demo_huy" to "listing_q7_sunrise"))
        )
    }
}
