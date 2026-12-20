package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.UserRole
import com.homie.app.core.model.VerificationStatus
import com.homie.app.feature.admin.data.fake.FakeAdminManagementRepository
import com.homie.app.feature.admin.data.fake.FakeAdminModerationRepository
import com.homie.app.feature.admin.data.fake.FakeAdminStore
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.matching.call.FakeSession
import com.homie.app.feature.matching.data.fake.FakeChatRepository
import com.homie.app.feature.matching.data.fake.FakeMatchRepository
import com.homie.app.feature.matching.data.fake.FakeSquadRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SquadAdminActionsTest {

    private fun plan(name: String, vararg args: Pair<String, String>) =
        (AutopilotCallMapper.map(listOf(AutopilotCall(name, args.toMap()))) as PlanResult.Planned).steps.single()

    // ---- parsing

    @Test
    fun squadCallsParse() {
        val create = (plan("squad_action", "kind" to "create_squad", "name" to "Nhóm Q3", "max_members" to "4") as AutopilotAction.Module).request as SquadRequest.Create
        assertEquals("Nhóm Q3", create.name)
        assertEquals(4, create.maxMembers)
        assertTrue(create.members.isEmpty())
        assertTrue(plan("squad_action", "kind" to "create_squad") is AutopilotAction.Answer)
        assertTrue(plan("squad_action", "kind" to "pin_listing") is AutopilotAction.Answer)
        val vote = (plan("squad_action", "kind" to "vote_listing", "listing" to "Sunrise") as AutopilotAction.Module).request as SquadRequest.Vote
        assertEquals("Sunrise", vote.listing)
    }

    @Test
    fun adminCallsParseAndDeleteIsRefused() {
        val hide = (plan("admin_action", "kind" to "hide_listing", "target" to "Căn hộ cao cấp") as AutopilotAction.Module).request as AdminRequest.Act
        assertEquals(AdminKind.HIDE_LISTING, hide.kind)
        assertEquals(AdminMapper.DELETE_REFUSAL, (plan("admin_action", "kind" to "delete_user", "target" to "An") as AutopilotAction.Answer).text)
        assertTrue(plan("admin_action", "kind" to "hide_listing") is AutopilotAction.Answer)
        assertTrue(ForbiddenZone.matches("xoa nguoi dung Minh"))
        assertTrue(plan("admin_action", "kind" to "nuke") is AutopilotAction.Rejected)
    }

    // ---- squad gateway over the fake repositories

    private class SquadRepos(uid: String = DEMO_USER_ID) {
        val squads = FakeSquadRepository()
        val matches = FakeMatchRepository(FakeChatRepository())
        val listings = FakeListingRepository()
        val gateway = RepositorySquadGateway(FakeSession(uid), squads, matches, listings)
    }

    @Test
    fun createWithoutMembersAsksWhoFromTheMatchedPeople() = runTest {
        val r = SquadRepos()
        val before = r.squads.squads(DEMO_USER_ID).first().size
        val ask = r.gateway.prepare(SquadRequest.Create("Nhóm Q3", 4, emptyList())) as DraftPrep.Ask
        assertTrue(ask.text.startsWith("Bạn muốn mời ai vào nhóm “Nhóm Q3”"))
        assertTrue(ask.chips.isNotEmpty())
        assertTrue(ask.chips.first().message.startsWith("tạo nhóm tên Nhóm Q3 tối đa 4 người gồm "))
        assertEquals(before, r.squads.squads(DEMO_USER_ID).first().size)
    }

    @Test
    fun createCardWritesTheSquadOnlyAfterSend() = runTest {
        val r = SquadRepos()
        val someone = r.matches.matches(DEMO_USER_ID).first().first().otherUser
        val before = r.squads.squads(DEMO_USER_ID).first().size
        val card = r.gateway.prepare(SquadRequest.Create("Nhóm Q3", 4, listOf(someone.displayName))) as DraftPrep.Card
        assertTrue(card.title.contains("Nhóm Q3"))
        assertTrue(card.body.contains(someone.displayName))
        assertEquals(before, r.squads.squads(DEMO_USER_ID).first().size)
        assertTrue(card.send() is GatewayResult.Done)
        assertEquals(before + 1, r.squads.squads(DEMO_USER_ID).first().size)
    }

    @Test
    fun maxMembersOverTheAppLimitIsAskedAboutNotCapped() = runTest {
        val r = SquadRepos()
        assertTrue((r.gateway.prepare(SquadRequest.Create("X", 9, listOf("a"))) as DraftPrep.Ask).text.contains("tối đa 4 người"))
        assertTrue(r.gateway.prepare(SquadRequest.Create("X", 1, listOf("a"))) is DraftPrep.Ask)
        val someone = r.matches.matches(DEMO_USER_ID).first().first().otherUser.displayName
        assertTrue((r.gateway.prepare(SquadRequest.Create("X", 2, listOf(someone, someone, "zzz"))) as DraftPrep.Ask).text.contains("zzz"))
    }

    @Test
    fun pinThenVoteAreCardsThatWriteOnlyAfterSend() = runTest {
        val r = SquadRepos()
        val squad = r.squads.squads(DEMO_USER_ID).first().first()
        val free = r.listings.observeActiveListings().first().first { it.id !in squad.squad.pinnedListingIds }
        val pin = r.gateway.prepare(SquadRequest.Pin(free.title, "")) as DraftPrep.Card
        assertFalse(free.id in r.squads.squads(DEMO_USER_ID).first().first().squad.pinnedListingIds)
        pin.send()
        assertTrue(free.id in r.squads.squads(DEMO_USER_ID).first().first().squad.pinnedListingIds)
        assertTrue((r.gateway.prepare(SquadRequest.Pin(free.title, "")) as DraftPrep.Ask).text.contains("đã được ghim"))

        val vote = r.gateway.prepare(SquadRequest.Vote(free.title, "")) as DraftPrep.Card
        assertTrue(vote.body.contains(free.title))
        assertNull(r.squads.squads(DEMO_USER_ID).first().first().myVote)
        vote.send()
        assertEquals(free.id, r.squads.squads(DEMO_USER_ID).first().first().myVote)
        assertTrue((r.gateway.prepare(SquadRequest.Vote(free.title, "")) as DraftPrep.Ask).text.contains("đã bầu chọn"))
    }

    @Test
    fun noSquadIsSaidHonestly() = runTest {
        val r = SquadRepos(uid = "demo_nobody")
        val ask = r.gateway.prepare(SquadRequest.Vote("x", "")) as DraftPrep.Ask
        assertEquals("Bạn chưa ở trong nhóm thuê chung nào.", ask.text)
    }

    // ---- admin gateway

    private class AdminRepos(uid: String = DEMO_USER_ID) {
        val identity = FakeIdentityStore()
        val profiles = FakeIdentityProfileRepository(identity)
        val adminStore = FakeAdminStore()
        val moderation = FakeAdminModerationRepository(adminStore, identity)
        val management = FakeAdminManagementRepository(adminStore)
        val gateway = RepositoryAdminGateway(FakeSession(uid), profiles, moderation, management)
        val reportedTitle = "Căn hộ cao cấp Quận 1 giá cực rẻ 900k/tháng"
    }

    private fun act(kind: AdminKind, target: String, reason: String = "") = AdminRequest.Act(kind, target, reason)

    @Test
    fun nonAdminIsRefusedAndNothingIsRead() = runTest {
        val r = AdminRepos(uid = "demo_linh")
        for (kind in AdminKind.entries) {
            val ask = r.gateway.prepare(act(kind, "Căn hộ", "x")) as DraftPrep.Ask
            assertEquals(RepositoryAdminGateway.NOT_ADMIN, ask.text)
        }
        assertEquals(ListingStatus.ACTIVE, r.management.observeListings().first().first { it.title == r.reportedTitle }.status)
    }

    @Test
    fun hideReportedListingCardNamesTheListingAndHidesOnlyAfterSend() = runTest {
        val r = AdminRepos()
        val card = r.gateway.prepare(act(AdminKind.HIDE_LISTING, "căn hộ cao cấp")) as DraftPrep.Card
        assertTrue(card.title.contains(r.reportedTitle))
        assertEquals(ListingStatus.ACTIVE, r.management.observeListings().first().first { it.title == r.reportedTitle }.status)
        assertTrue(card.send() is GatewayResult.Done)
        assertEquals(ListingStatus.HIDDEN, r.management.observeListings().first().first { it.title == r.reportedTitle }.status)
        // now unhide it
        val unhide = r.gateway.prepare(act(AdminKind.UNHIDE_LISTING, "căn hộ cao cấp")) as DraftPrep.Card
        unhide.send()
        assertEquals(ListingStatus.ACTIVE, r.management.observeListings().first().first { it.title == r.reportedTitle }.status)
    }

    @Test
    fun aListingThatIsNotReportedCannotBeHiddenThisWay() = runTest {
        val r = AdminRepos()
        val ask = r.gateway.prepare(act(AdminKind.HIDE_LISTING, "Phòng studio Thủ Đức")) as DraftPrep.Ask
        assertTrue(ask.text.startsWith("Mình không thấy tin bị báo cáo"))
        assertEquals(1, ask.chips.size)
    }

    @Test
    fun kycApproveAndRejectCards() = runTest {
        val r = AdminRepos()
        val approve = r.gateway.prepare(act(AdminKind.APPROVE_KYC, "Quang Minh")) as DraftPrep.Card
        assertTrue(approve.title.contains("Quang Minh"))
        assertEquals(VerificationStatus.PENDING, r.moderation.observeVerifications().first().first { it.userId == "demo_minh" }.status)
        assertTrue(approve.send() is GatewayResult.Done)
        assertEquals(VerificationStatus.VERIFIED, r.moderation.observeVerifications().first().first { it.userId == "demo_minh" }.status)
        // reject needs a reason, asked when missing
        assertTrue(r.gateway.prepare(act(AdminKind.REJECT_KYC, "Thu Trang")) is DraftPrep.Ask)
        val reject = r.gateway.prepare(act(AdminKind.REJECT_KYC, "Thu Trang", "ảnh mờ")) as DraftPrep.Card
        assertTrue(reject.body.contains("ảnh mờ"))
        reject.send()
        assertEquals(VerificationStatus.REJECTED, r.moderation.observeVerifications().first().first { it.userId == "demo_trang" }.status)
    }

    @Test
    fun grantRevokeAndHideProfileAreCardsThatRefuseSelfAndNoOps() = runTest {
        val r = AdminRepos()
        assertEquals(UserRole.USER, r.management.observeUsers().first().first { it.uid == "demo_linh" }.role)
        val grant = r.gateway.prepare(act(AdminKind.GRANT_ADMIN, "Ngọc Linh")) as DraftPrep.Card
        assertEquals(UserRole.USER, r.management.observeUsers().first().first { it.uid == "demo_linh" }.role)
        grant.send()
        assertEquals(UserRole.ADMIN, r.management.observeUsers().first().first { it.uid == "demo_linh" }.role)
        assertTrue((r.gateway.prepare(act(AdminKind.GRANT_ADMIN, "Ngọc Linh")) as DraftPrep.Ask).text.contains("đã là admin"))
        val revoke = r.gateway.prepare(act(AdminKind.REVOKE_ADMIN, "Ngọc Linh")) as DraftPrep.Card
        revoke.send()
        assertEquals(UserRole.USER, r.management.observeUsers().first().first { it.uid == "demo_linh" }.role)

        val me = r.management.observeUsers().first().first { it.uid == DEMO_USER_ID }.displayName
        assertTrue((r.gateway.prepare(act(AdminKind.REVOKE_ADMIN, me)) as DraftPrep.Ask).text.contains("chính mình"))

        val hide = r.gateway.prepare(act(AdminKind.HIDE_PROFILE, "Gia Huy")) as DraftPrep.Card
        assertTrue(r.management.observeUsers().first().first { it.uid == "demo_huy" }.isProfileVisible)
        hide.send()
        assertFalse(r.management.observeUsers().first().first { it.uid == "demo_huy" }.isProfileVisible)
        assertTrue((r.gateway.prepare(act(AdminKind.HIDE_PROFILE, "Gia Huy")) as DraftPrep.Ask).text.contains("đã bị ẩn"))
    }
}
