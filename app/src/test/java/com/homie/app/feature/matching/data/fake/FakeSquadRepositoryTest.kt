package com.homie.app.feature.matching.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeSquadRepositoryTest {

    private val repo = FakeSquadRepository()
    private val me = DEMO_USER_ID

    private suspend fun seeded() = repo.squads(me).first().first { it.squad.id == "seed_squad" }

    @Test
    fun create_withUpToThreeMembers_makesMeLeader() = runBlocking {
        val result = repo.create(me, "Nhóm mới", listOf("demo_linh", "demo_vy", "demo_an"))

        val squad = (result as AppResult.Success).data
        assertEquals(me, squad.leaderId)
        assertEquals(4, squad.memberIds.size)
        assertTrue(repo.squads(me).first().any { it.squad.id == squad.id })
        assertTrue(repo.squads("demo_linh").first().any { it.squad.id == squad.id })
    }

    @Test
    fun create_moreThanFourMembersIsRejected() = runBlocking {
        val result = repo.create(me, "Quá đông", listOf("demo_linh", "demo_vy", "demo_an", "demo_minh"))

        assertTrue(result is AppResult.Error)
    }

    @Test
    fun create_rejectsBlankNameNoMembersSelfAndDuplicates() = runBlocking {
        assertTrue(repo.create(me, " ", listOf("demo_linh")) is AppResult.Error)
        assertTrue(repo.create(me, "A", emptyList()) is AppResult.Error)
        assertTrue(repo.create(me, "A", listOf(me)) is AppResult.Error)
        // duplicates collapse to one member, still valid
        assertTrue(repo.create(me, "A", listOf("demo_linh", "demo_linh")) is AppResult.Success)
    }

    @Test
    fun pinListing_addsOnceAndOnlyForMembers() = runBlocking {
        assertTrue(repo.pinListing(me, "seed_squad", "listing_new") is AppResult.Success)
        assertTrue("listing_new" in seeded().squad.pinnedListingIds)
        assertTrue(repo.pinListing(me, "seed_squad", "listing_new") is AppResult.Error)
        assertTrue(repo.pinListing(me, "seed_squad", " ") is AppResult.Error)
        assertTrue(repo.pinListing("demo_minh", "seed_squad", "x") is AppResult.Error)
    }

    @Test
    fun vote_countsPerListing_andOnlyPinnedListings() = runBlocking {
        assertNull(seeded().myVote)
        assertEquals(1, seeded().votesByListing["listing_q7_sunrise"]) // seeded vote from demo_huy

        assertTrue(repo.vote(me, "seed_squad", "listing_q7_sunrise") is AppResult.Success)

        assertEquals(2, seeded().votesByListing["listing_q7_sunrise"])
        assertEquals("listing_q7_sunrise", seeded().myVote)
        assertTrue(repo.vote(me, "seed_squad", "not_pinned") is AppResult.Error)
    }

    @Test
    fun vote_changeMovesTheVote_oneVotePerMember() = runBlocking {
        repo.vote(me, "seed_squad", "listing_q7_sunrise")

        repo.vote(me, "seed_squad", "listing_q1_studio")

        val squad = seeded()
        assertEquals(1, squad.votesByListing["listing_q7_sunrise"])
        assertEquals(1, squad.votesByListing["listing_q1_studio"])
        assertEquals(2, squad.votesByListing.values.sum()) // huy + me, nobody counted twice
        assertEquals("listing_q1_studio", squad.myVote)
    }
}
