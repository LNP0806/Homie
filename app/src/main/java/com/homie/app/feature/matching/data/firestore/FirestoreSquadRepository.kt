package com.homie.app.feature.matching.data.firestore

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.homie.app.core.data.FirestoreCollections
import com.homie.app.core.data.asFlow
import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Squad
import com.homie.app.feature.matching.data.SQUAD_MAX_MEMBERS
import com.homie.app.feature.matching.data.SquadDetail
import com.homie.app.feature.matching.data.SquadRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Cloud Firestore squads; votes are `squads/{squadId}/squad_votes/{voterUid}`, one document per member. */
class FirestoreSquadRepository(
    private val db: FirebaseFirestore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : SquadRepository {

    private fun squads() = db.collection(FirestoreCollections.SQUADS)

    private fun votes(squadId: String) = squads().document(squadId).collection(FirestoreCollections.SQUAD_VOTES)

    /** voterUid -> listingId voted for. */
    private fun votesOf(squadId: String): Flow<Map<String, String>> =
        votes(squadId).asSnapshotFlow().retryOnPermissionDenied().map { docs ->
            docs.mapNotNull { doc -> doc.getString("listingId")?.let { doc.id to it } }.toMap()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun squads(userId: String): Flow<List<SquadDetail>> = flow {
        val cache = UserCache(db)
        emitAll(
            squads().whereArrayContains("memberIds", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .asFlow<Squad>()
                .flatMapLatest { found ->
                    if (found.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        combine(found.map { votesOf(it.id) }) { voteMaps ->
                            val members = cache.resolve(found.flatMap { it.memberIds })
                            found.mapIndexed { index, squad ->
                                val votesByVoter = voteMaps[index]
                                SquadDetail(
                                    squad = squad,
                                    members = squad.memberIds.mapNotNull { members[it] },
                                    votesByListing = squad.pinnedListingIds.associateWith { listing ->
                                        votesByVoter.values.count { it == listing }
                                    },
                                    myVote = votesByVoter[userId]
                                )
                            }
                        }
                    }
                }
        )
    }

    override suspend fun create(userId: String, name: String, memberIds: List<String>): AppResult<Squad> = cloudCall {
        val others = memberIds.distinct()
        when {
            name.isBlank() -> fail("Vui lòng nhập tên nhóm")
            others.isEmpty() -> fail("Chọn ít nhất 1 thành viên")
            userId in others -> fail("Bạn đã là trưởng nhóm")
            others.size + 1 > SQUAD_MAX_MEMBERS -> fail("Nhóm tối đa $SQUAD_MAX_MEMBERS thành viên")
            db.loadUsers(others).size != others.size -> fail("Thành viên không hợp lệ")
        }
        val ref = squads().document()
        val squad = Squad(
            id = ref.id,
            name = name.trim(),
            leaderId = userId,
            memberIds = listOf(userId) + others,
            createdAt = clock()
        )
        ref.set(
            mapOf(
                "id" to squad.id,
                "name" to squad.name,
                "leaderId" to squad.leaderId,
                "memberIds" to squad.memberIds,
                "targetBudgetVnd" to squad.targetBudgetVnd,
                "targetDistricts" to squad.targetDistricts,
                "pinnedListingIds" to squad.pinnedListingIds,
                "status" to squad.status,
                "createdAt" to squad.createdAt
            )
        ).awaitAck()
        squad
    }

    override suspend fun pinListing(userId: String, squadId: String, listingId: String): AppResult<Unit> = cloudCall {
        val id = listingId.trim()
        val ref = squads().document(squadId)
        db.runTransaction { tx ->
            val squad = tx.get(ref).toObject(Squad::class.java)
            if (squad == null || userId !in squad.memberIds) fail("Bạn không thuộc nhóm này")
            if (id.isEmpty()) fail("Vui lòng nhập mã tin đăng")
            if (id in squad.pinnedListingIds) fail("Tin đăng đã được ghim")
            tx.update(ref, "pinnedListingIds", FieldValue.arrayUnion(id))
            Unit
        }.await()
    }

    override suspend fun vote(userId: String, squadId: String, listingId: String): AppResult<Unit> = cloudCall {
        val squad = squads().document(squadId).get().await().toObject(Squad::class.java)
        if (squad == null || userId !in squad.memberIds) fail("Bạn không thuộc nhóm này")
        if (listingId !in squad.pinnedListingIds) fail("Tin đăng chưa được ghim")
        votes(squadId).document(userId)
            .set(mapOf("voterId" to userId, "listingId" to listingId, "createdAt" to clock()))
            .awaitAck()
    }
}
