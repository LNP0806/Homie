package com.homie.app.feature.matching.data

import com.homie.app.core.domain.AppResult
import com.homie.app.core.model.Squad
import com.homie.app.core.model.User
import kotlinx.coroutines.flow.Flow

const val SQUAD_MAX_MEMBERS = 4

/** A squad with resolved members and the vote tally of its pinned listings. */
data class SquadDetail(
    val squad: Squad,
    val members: List<User>,
    /** Vote count per pinned listing id (0 when nobody voted for it). */
    val votesByListing: Map<String, Int>,
    /** Listing the viewer voted for, if any. */
    val myVote: String?
)

interface SquadRepository {
    /** Squads [userId] belongs to, newest first. */
    fun squads(userId: String): Flow<List<SquadDetail>>

    /** [userId] becomes the leader; [memberIds] are the other members (1-3, distinct, not the leader). */
    suspend fun create(userId: String, name: String, memberIds: List<String>): AppResult<Squad>

    suspend fun pinListing(userId: String, squadId: String, listingId: String): AppResult<Unit>

    /** One vote per member per squad: voting again moves the vote. */
    suspend fun vote(userId: String, squadId: String, listingId: String): AppResult<Unit>
}
