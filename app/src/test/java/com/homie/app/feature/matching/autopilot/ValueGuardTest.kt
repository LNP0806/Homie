package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueGuardTest {

    private fun expense(amount: Long?) = ColivingRequest.AddExpense("tiền điện", amount, "", emptyList())

    // ---- amounts the way people write them, with or without diacritics

    @Test
    fun parsesShortMoneyForms() {
        assertEquals(600_000L, SearchFilterMapper.parseVnd("600k"))
        assertEquals(1_200_000L, SearchFilterMapper.parseVnd("1tr2"))
        assertEquals(1_250_000L, SearchFilterMapper.parseVnd("1tr25"))
        assertEquals(2_500_000L, SearchFilterMapper.parseVnd("2 trieu ruoi"))
        assertEquals(1_500_000L, SearchFilterMapper.parseVnd("1,5tr"))
        assertEquals(600_000L, SearchFilterMapper.parseVnd("600.000"))
        assertEquals(2_500L, SearchFilterMapper.parseVnd("2k5"))
    }

    @Test
    fun expenseAmountBelowAThousandIsAskedNotScaled() {
        assertNull(ColivingMapper.parseAmount("600"))
        assertEquals(600_000L, ColivingMapper.parseAmount("600k"))
        assertEquals(1_200_000L, ColivingMapper.parseAmount("1tr2"))
    }

    @Test
    fun amountsSaidFindsEveryFormInTheCommand() {
        assertTrue(ValueGuard.amountSaid("them khoan chi tien dien 600k chia deu", 600_000L))
        assertTrue(ValueGuard.amountSaid("thêm khoản chi tiền điện 1tr2", 1_200_000L))
        assertTrue(ValueGuard.amountSaid("tien nuoc 2 trieu ruoi", 2_500_000L))
        assertTrue(ValueGuard.amountSaid("tien wifi 350.000đ", 350_000L))
        assertTrue(ValueGuard.amountSaid("gia ba trieu", 3_000_000L))
        assertTrue(ValueGuard.amountSaid("sau tram nghin", 600_000L))
        assertFalse(ValueGuard.amountSaid("them khoan chi tien dien 600k", 700_000L))
        assertFalse(ValueGuard.amountSaid("doi tieu de tin thanh Phong dep", 10_000_000L))
        // a district number or a head count is not a price
        assertFalse(ValueGuard.amountSaid("dang tin phong quan 3", 3_000_000L))
        assertFalse(ValueGuard.amountSaid("them khoan chi tien dien 600", 600_000L))
    }

    // ---- the guard on the shared draft path

    private val edit = DraftRequest.EditListing("phong tro", "Phòng đẹp", 10_000_000L, null)

    @Test
    fun priceTheUserNeverSaidIsDroppedFromAnEdit() {
        val ok = ValueGuard.check(edit, "doi tieu de tin phong tro thanh Phong dep") as Guarded.Ok
        val r = ok.request as DraftRequest.EditListing
        assertNull(r.priceVnd)
        assertEquals("Phòng đẹp", r.newTitle)
    }

    @Test
    fun priceTheUserSaidIsKept() {
        val ok = ValueGuard.check(edit, "doi gia tin phong tro thanh 10tr") as Guarded.Ok
        assertEquals(10_000_000L, (ok.request as DraftRequest.EditListing).priceVnd)
        val ok2 = ValueGuard.check(edit, "doi gia 10.000.000") as Guarded.Ok
        assertEquals(10_000_000L, (ok2.request as DraftRequest.EditListing).priceVnd)
    }

    @Test
    fun editWithOnlyAnInventedPriceAsks() {
        val ask = ValueGuard.check(edit.copy(newTitle = null), "sua tin phong tro") as Guarded.Ask
        assertEquals("Bạn muốn đổi giá tin thành bao nhiêu?", ask.text)
    }

    @Test
    fun createListingAsksForAnInventedPriceOrArea() {
        val create = DraftRequest.CreateListing(
            "has_room", "t", "Quận 3", 3_000_000L, 25.0, "phong_tro", emptyList(), "", "", false
        )
        assertTrue(ValueGuard.check(create, "dang tin quan 3 gia 3 trieu dien tich 25m2") is Guarded.Ok)
        val ask = ValueGuard.check(create, "dang tin quan 3 gia 3 trieu") as Guarded.Ask
        assertEquals("Để đăng tin mình cần thêm diện tích (m²).", ask.text)
        val both = ValueGuard.check(create, "dang tin phong quan 3") as Guarded.Ask
        assertTrue(both.text.contains("giá thuê mỗi tháng") && both.text.contains("diện tích"))
    }

    @Test
    fun profileBudgetsNotSaidAreDropped() {
        val r = DraftRequest.EditProfile(bio = "hi", minBudgetVnd = 2_000_000L, maxBudgetVnd = 5_000_000L)
        val ok = ValueGuard.check(r, "doi bio thanh hi, ngan sach den 5 trieu") as Guarded.Ok
        val kept = ok.request as DraftRequest.EditProfile
        assertNull(kept.minBudgetVnd)
        assertEquals(5_000_000L, kept.maxBudgetVnd)
        assertTrue(ValueGuard.check(DraftRequest.EditProfile(minBudgetVnd = 2_000_000L), "doi bio") is Guarded.Ask)
    }

    // ---- module requests

    @Test
    fun expenseAmountMustBeInTheWords() {
        assertTrue(ValueGuard.check(expense(600_000L), "them khoan chi tien dien 600k chia deu") is Guarded.Ok)
        assertTrue(ValueGuard.check(expense(600_000L), "them khoan chi tien dien") is Guarded.Ask)
        assertTrue(ValueGuard.check(expense(null), "them khoan chi tien dien 600") is Guarded.Ask)
    }

    @Test
    fun choreWeekdayMustBeInTheWordsElseAskedWithChips() {
        val chore = ColivingRequest.AddChore("đổ rác", "Linh", 3)
        assertTrue(ValueGuard.check(chore, "them viec nha do rac cho linh vao thu 4") is Guarded.Ok)
        assertTrue(ValueGuard.check(chore, "them viec do rac cho linh vao thu tu") is Guarded.Ok)
        val ask = ValueGuard.check(chore, "them viec nha do rac cho linh") as Guarded.Ask
        assertEquals(7, ask.chips.size)
        assertTrue(ask.chips.first().message.endsWith("vào thứ 2"))
        // the weekday comes from the user's words, not from the model's number
        assertEquals(5, ((ValueGuard.check(chore, "do rac vao thu 6") as Guarded.Ok).request as ColivingRequest.AddChore).dayOfWeek)
        assertEquals(3, ((ValueGuard.check(chore.copy(dayOfWeek = 4), "do rac vao thu 4") as Guarded.Ok).request as ColivingRequest.AddChore).dayOfWeek)
        assertTrue(ValueGuard.check(chore.copy(dayOfWeek = null), "do rac") is Guarded.Ask)
    }

    @Test
    fun squadMaxMembersNotSaidIsDropped() {
        val s = SquadRequest.Create("Nhóm Q3", 4, emptyList())
        assertEquals(4, ((ValueGuard.check(s, "tao nhom ten Nhom Q3 toi da 4 nguoi") as Guarded.Ok).request as SquadRequest.Create).maxMembers)
        assertNull(((ValueGuard.check(s, "tao nhom ten Nhom Q3") as Guarded.Ok).request as SquadRequest.Create).maxMembers)
        assertEquals(3, ((ValueGuard.check(s.copy(maxMembers = 3), "tao nhom ba nguoi") as Guarded.Ok).request as SquadRequest.Create).maxMembers)
    }

    // ---- the guard sits in the controller, so every card goes through it

    private class Host : AutopilotHost {
        override fun navigate(route: String) = Unit
        override fun currentRoute(): String? = null
        override fun back() = true
        override fun popTo(route: String) = true
        override suspend fun scroll(direction: ScrollDirection, onGesture: (Long) -> Unit) = true
    }

    @Test
    fun hallucinatedPriceNeverReachesTheEditListingCard() = kotlinx.coroutines.test.runTest {
        var seen: DraftRequest? = null
        val drafts = object : DraftGateway {
            override suspend fun prepare(request: DraftRequest): DraftPrep {
                seen = request
                return DraftPrep.Card("Sửa tin", "Tiêu đề") { GatewayResult.Done("ok") }
            }
        }
        val planner = AutopilotPlanner { PlanResult.Planned(listOf(AutopilotAction.Draft(edit))) }
        val c = AutopilotController(planner, this, Host(), AutopilotCommandBus(), drafts = drafts)
        c.send("doi tieu de tin phong tro thanh Phong dep")
        advanceUntilIdle()
        assertNull((seen as DraftRequest.EditListing).priceVnd)
        assertEquals("Phòng đẹp", (seen as DraftRequest.EditListing).newTitle)
    }
}
