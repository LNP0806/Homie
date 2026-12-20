package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.listings.model.ListingFilterCriteria
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenHandlersTest {

    private class Switches(val values: MutableMap<SettingKey, String> = mutableMapOf(SettingKey.DARK_MODE to "on")) {
        var applied = true
        fun handler() = SettingsCommandHandler(
            ready = { true },
            read = { values[it] ?: "off" },
            write = { k, v -> if (applied) values[k] = v },
            settleWaitMs = 200
        )
    }

    @Test
    fun settingIsReadBackAndUndoRestoresIt() = runTest {
        val s = Switches()
        val outcome = s.handler().handle(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "off"))
        assertEquals("off", s.values[SettingKey.DARK_MODE])
        outcome as ScreenOutcome.Done
        assertEquals("Đã tắt chế độ tối", outcome.text)
        outcome.undo!!.invoke()
        assertEquals("on", s.values[SettingKey.DARK_MODE])
    }

    @Test
    fun alreadyInTheWantedStateChangesNothing() = runTest {
        val s = Switches()
        val outcome = s.handler().handle(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "on")) as ScreenOutcome.Done
        assertEquals("Chế độ tối đang bật sẵn rồi.", outcome.text)
        assertNull(outcome.undo)
    }

    @Test
    fun aSwitchThatDoesNotChangeIsReportedAsFailure() = runTest {
        val s = Switches().also { it.applied = false }
        val outcome = s.handler().handle(ScreenCommand.SetSetting(SettingKey.DARK_MODE, "off"))
        assertTrue(outcome is ScreenOutcome.Failed)
    }

    @Test
    fun languageSwitchesByCode() = runTest {
        val s = Switches(mutableMapOf(SettingKey.LANGUAGE to "vi"))
        val outcome = s.handler().handle(ScreenCommand.SetSetting(SettingKey.LANGUAGE, "en")) as ScreenOutcome.Done
        assertEquals("Đã chuyển sang English", outcome.text)
    }

    @Test
    fun searchAppliesFilterOnFreshCriteriaAndCountsResults() = runTest {
        var current = ListingFilterCriteria(keyword = "cũ", districts = listOf("Quận 1"))
        val handler = SearchCommandHandler(
            ready = { true },
            criteria = { current },
            resultCount = { 7 },
            apply = { current = it },
            settleWaitMs = 200
        )
        val spec = SearchFilterMapper.fromArgs(mapOf("district" to "quan 5", "max_price_vnd" to "4000000"))
        val outcome = handler.handle(ScreenCommand.SearchRooms(spec)) as ScreenOutcome.Done
        assertEquals(listOf("Quận 5"), current.districts)
        assertEquals(4_000_000L, current.maxPriceVnd)
        assertEquals("", current.keyword)
        assertEquals("Đã lọc: Quận 5 · ≤ 4.000.000đ/tháng · 7 tin khớp", outcome.text)
        assertNotNull(outcome.undo)
        outcome.undo!!.invoke()
        assertEquals(listOf("Quận 1"), current.districts)
    }

    @Test
    fun searchThatTheScreenDoesNotTakeFails() = runTest {
        val handler = SearchCommandHandler({ true }, { ListingFilterCriteria() }, { 0 }, { }, settleWaitMs = 100)
        val spec = SearchFilterMapper.fromArgs(mapOf("district" to "quan 5"))
        assertTrue(handler.handle(ScreenCommand.SearchRooms(spec)) is ScreenOutcome.Failed)
    }
}
