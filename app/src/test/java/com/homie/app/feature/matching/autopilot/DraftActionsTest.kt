package com.homie.app.feature.matching.autopilot

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.model.ListingStatus
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityStore
import com.homie.app.feature.identity.data.fake.FakeLifestyleProfileRepository
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.matching.call.FakeSession
import com.homie.app.navigation.HomieRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DraftActionsTest {

    private fun call(name: String, vararg args: Pair<String, String>) = AutopilotCall(name, args.toMap())
    private fun plan(c: AutopilotCall) = (AutopilotCallMapper.map(listOf(c)) as PlanResult.Planned).steps.single()
    private fun draft(c: AutopilotCall) = (plan(c) as AutopilotAction.Draft).request

    // ---- listing draft parsing

    @Test
    fun createListingFromWordsWithoutDiacritics() {
        val r = draft(call("create_listing", "district" to "quan 3", "price" to "3 trieu", "area_sqm" to "20", "amenities" to "may lanh")) as DraftRequest.CreateListing
        assertEquals("Quận 3", r.district)
        assertEquals(3_000_000L, r.priceVnd)
        assertEquals(20.0, r.areaSqm, 0.0)
        assertEquals(listOf("Máy lạnh"), r.amenities)
        assertEquals("Phòng trọ Quận 3 · 20 m²", r.title)
        assertFalse(r.asDraft)
        assertEquals("has_room", r.type)
    }

    @Test
    fun priceAndAreaAcceptTheWaysPeopleWriteThem() {
        // a price that cannot be read is asked for, never guessed
        assertTrue(plan(call("create_listing", "district" to "Q3", "price" to "kha re", "area_sqm" to "20m2")) is AutopilotAction.Answer)
        val ok = draft(call("create_listing", "district" to "Quận 3", "price" to "3.500.000", "area_sqm" to "20m2", "as_draft" to "true")) as DraftRequest.CreateListing
        assertEquals(3_500_000L, ok.priceVnd)
        assertEquals(20.0, ok.areaSqm, 0.0)
        assertTrue(ok.asDraft)
    }

    @Test
    fun missingDetailsAreAskedNotGuessed() {
        val a = plan(call("create_listing", "district" to "quan 3")) as AutopilotAction.Answer
        assertEquals("Để đăng tin mình cần thêm giá thuê mỗi tháng, diện tích (m²).", a.text)
        val b = plan(call("create_listing", "price" to "3 trieu", "area_sqm" to "20")) as AutopilotAction.Answer
        assertTrue(b.text.contains("quận"))
    }

    @Test
    fun unknownDistrictIsReportedWithTheKnownOnes() {
        val a = plan(call("create_listing", "district" to "Hoc Mon", "price" to "3 trieu", "area_sqm" to "20")) as AutopilotAction.Answer
        assertTrue(a.text.startsWith("Mình chưa có khu vực Hoc Mon"))
    }

    @Test
    fun editListingNeedsSomethingToChange() {
        assertTrue(plan(call("edit_listing", "listing" to "phong tro")) is AutopilotAction.Answer)
        val r = draft(call("edit_listing", "price" to "2 trieu", "status" to "hidden")) as DraftRequest.EditListing
        assertEquals(2_000_000L, r.priceVnd)
        assertEquals("hidden", r.status)
        assertNull(r.newTitle)
    }

    @Test
    fun editProfileBuildsOnlyTheFieldsGiven() {
        val r = draft(call("edit_profile", "bio" to "thích nấu ăn", "districts" to "quan 3, binh thanh", "min_budget" to "2 trieu")) as DraftRequest.EditProfile
        assertEquals("thích nấu ăn", r.bio)
        assertEquals(listOf("Quận 3", "Bình Thạnh"), r.districts)
        assertEquals(2_000_000L, r.minBudgetVnd)
        assertNull(r.displayName)
        assertTrue(plan(call("edit_profile")) is AutopilotAction.Answer)
        assertTrue(plan(call("edit_profile", "districts" to "Narnia")) is AutopilotAction.Answer)
    }

    // ---- card flow through the controller: nothing written before Gửi

    private class Host : AutopilotHost {
        override fun navigate(route: String) = Unit
        override fun currentRoute(): String? = HomieRoutes.HOME_FEED
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    private class Gateway : DraftGateway {
        var writes = 0
        override suspend fun prepare(request: DraftRequest) =
            DraftPrep.Card("Đăng tin: x", "body") { writes++; GatewayResult.Done("Đã đăng tin") }
    }

    private class Planner(val steps: List<AutopilotAction>) : AutopilotPlanner {
        override suspend fun plan(command: String) = PlanResult.Planned(steps)
    }

    private val request = DraftRequest.EditProfile(bio = "thích nấu ăn")

    private fun TestScope.controller(gateway: DraftGateway) =
        AutopilotController(Planner(listOf(AutopilotAction.Draft(request))), this, Host(), AutopilotCommandBus(), drafts = gateway)

    @Test
    fun cardWritesNothingUntilGui() = runTest {
        val g = Gateway()
        val c = controller(g)
        c.send("doi bio cua toi thanh thich nau an")
        advanceUntilIdle()
        val card = c.entries.value.filterIsInstance<ChatEntry.Confirm>().single()
        assertEquals(ConfirmState.PENDING, card.state)
        assertEquals(0, g.writes)
        c.confirm(card.id)
        advanceUntilIdle()
        assertEquals(1, g.writes)
        val done = c.entries.value.filterIsInstance<ChatEntry.Confirm>().single()
        assertEquals(ConfirmState.DONE, done.state)
        assertEquals("✓ Đã đăng tin", done.note)
    }

    @Test
    fun huyWritesNothingAndLaterGuiDoesNothing() = runTest {
        val g = Gateway()
        val c = controller(g)
        c.send("doi bio")
        advanceUntilIdle()
        val id = c.entries.value.filterIsInstance<ChatEntry.Confirm>().single().id
        c.dismiss(id)
        c.confirm(id)
        advanceUntilIdle()
        assertEquals(0, g.writes)
        assertEquals(ConfirmState.CANCELLED, c.entries.value.filterIsInstance<ChatEntry.Confirm>().single().state)
    }

    // ---- gateway over the fake repositories

    private class Repos(uid: String = DEMO_USER_ID) {
        val listings = FakeListingRepository()
        val store = FakeIdentityStore()
        val profiles = FakeIdentityProfileRepository(store)
        val lifestyle = FakeLifestyleProfileRepository(store)
        val gateway = RepositoryDraftGateway(FakeSession(uid), listings, profiles, lifestyle)
    }

    private val create = DraftRequest.CreateListing(
        type = "has_room", title = "Phòng trọ Quận 3 · 20 m²", district = "Quận 3", priceVnd = 3_000_000, areaSqm = 20.0,
        roomType = "phong_tro", amenities = listOf("Máy lạnh"), address = "", description = "", asDraft = false
    )

    @Test
    fun createCardPublishesOnlyWhenSent() = runTest {
        val r = Repos()
        val before = r.listings.observeMyListings(DEMO_USER_ID).first().size
        val card = r.gateway.prepare(create) as DraftPrep.Card
        assertEquals("Đăng tin: Phòng trọ Quận 3 · 20 m²", card.title)
        assertTrue(card.body.contains("3.000.000đ/tháng"))
        assertTrue(card.body.contains("Ảnh: chưa có"))
        assertEquals(before, r.listings.observeMyListings(DEMO_USER_ID).first().size)
        assertTrue(card.send() is GatewayResult.Done)
        val mine = r.listings.observeMyListings(DEMO_USER_ID).first()
        assertEquals(before + 1, mine.size)
        val created = mine.first { it.title == create.title }
        assertEquals(ListingStatus.ACTIVE, created.status)
        assertEquals(3_000_000L, created.pricePerMonthVnd)
        assertEquals("Quận 3", created.district)
    }

    @Test
    fun saysNhapSavesADraft() = runTest {
        val r = Repos()
        val card = r.gateway.prepare(create.copy(asDraft = true)) as DraftPrep.Card
        assertTrue(card.title.startsWith("Lưu nháp tin"))
        card.send()
        assertEquals(ListingStatus.DRAFT, r.listings.observeMyListings(DEMO_USER_ID).first().first { it.title == create.title }.status)
    }

    @Test
    fun editListingCardChangesPriceOnlyAfterSend() = runTest {
        val r = Repos()
        val mine = create.copy(title = "Gác mái xanh")
        (r.gateway.prepare(mine) as DraftPrep.Card).send()
        val card = r.gateway.prepare(DraftRequest.EditListing("gac mai", null, 2_500_000L, null)) as DraftPrep.Card
        assertTrue(card.body.contains("3.000.000đ → 2.500.000đ/tháng"))
        assertEquals(3_000_000L, r.listings.observeMyListings(DEMO_USER_ID).first().first { it.title == mine.title }.pricePerMonthVnd)
        card.send()
        assertEquals(2_500_000L, r.listings.observeMyListings(DEMO_USER_ID).first().first { it.title == mine.title }.pricePerMonthVnd)
    }

    @Test
    fun editListingFindsATitleTypedBackFromAChipWithPunctuation() = runTest {
        val r = Repos()
        (r.gateway.prepare(create) as DraftPrep.Card).send()
        val card = r.gateway.prepare(DraftRequest.EditListing(create.title, null, 2_500_000L, null))
        assertTrue(card is DraftPrep.Card)
    }

    @Test
    fun editListingAsksWhenSeveralMatchAndWhenNoneDo() = runTest {
        val r = Repos()
        (r.gateway.prepare(create.copy(title = "Gác mái xanh")) as DraftPrep.Card).send()
        (r.gateway.prepare(create.copy(title = "Gác mái đỏ")) as DraftPrep.Card).send()
        val many = r.gateway.prepare(DraftRequest.EditListing("gac mai", null, 2_000_000L, null)) as DraftPrep.Ask
        assertEquals(2, many.chips.count { it.label.startsWith("Gác mái") })
        val none = r.gateway.prepare(DraftRequest.EditListing("biet thu", null, 2_000_000L, null)) as DraftPrep.Ask
        assertTrue(none.text.startsWith("Mình không thấy tin"))
    }

    @Test
    fun profileCardSavesBioAndBudgetOnlyAfterSend() = runTest {
        val r = Repos()
        val before = r.profiles.observeUser(DEMO_USER_ID).first()!!
        val card = r.gateway.prepare(DraftRequest.EditProfile(bio = "thích nấu ăn", minBudgetVnd = 2_000_000L, districts = listOf("Quận 3"))) as DraftPrep.Card
        assertEquals("Cập nhật hồ sơ", card.title)
        assertTrue(card.body.contains("Giới thiệu: “thích nấu ăn”"))
        assertEquals(before.bio, r.profiles.observeUser(DEMO_USER_ID).first()!!.bio)
        assertTrue(card.send() is GatewayResult.Done)
        assertEquals("thích nấu ăn", r.profiles.observeUser(DEMO_USER_ID).first()!!.bio)
        val life = r.lifestyle.observeProfile(DEMO_USER_ID).first()!!
        assertEquals(2_000_000L, life.minBudgetVnd)
        assertEquals(listOf("Quận 3"), life.preferredDistricts)
    }

    @Test
    fun signedOutUserGetsAQuestionNotACard() = runTest {
        val r = Repos(uid = "")
        val signedOut = RepositoryDraftGateway(FakeSession(null), r.listings, r.profiles, r.lifestyle)
        assertTrue(signedOut.prepare(create) is DraftPrep.Ask)
    }
}
