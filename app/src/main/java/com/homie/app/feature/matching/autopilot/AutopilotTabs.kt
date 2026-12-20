package com.homie.app.feature.matching.autopilot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay

/**
 * One tab of a tabbed screen autopilot can switch to. [key] is what the screen itself reports for its selected tab
 * (see [AutopilotTabsHook]); [id] is unique across screens and is what the model sees.
 */
data class AutopilotTab(val id: String, val screenId: String, val key: String, val label: String, val aliases: List<String> = emptyList())

/** The tabs of every tabbed user screen, so "chuyển qua tab đã gửi" is one validated call instead of a guessed screen. */
object TabCatalog {
    val tabs: List<AutopilotTab> = listOf(
        AutopilotTab("matches_matched", "matches", "matched", "Đã ghép", listOf("da ghep")),
        AutopilotTab("matches_received", "matches", "received", "Nhận", listOf("nhan", "loi moi nhan", "da nhan", "loi moi")),
        AutopilotTab("matches_sent", "matches", "sent", "Đã gửi", listOf("da gui", "gui di", "loi moi da gui")),
        AutopilotTab("feed_has_room", "home_feed", "has_room", "Có phòng – tìm người", listOf("co phong", "tim nguoi")),
        AutopilotTab("feed_seeking_room", "home_feed", "seeking_room", "Tìm phòng – tìm bạn", listOf("tim phong", "tim ban")),
        AutopilotTab("listings_mine", "my_listings", "my_listings", "Tin của tôi", listOf("tin cua toi", "tin dang")),
        AutopilotTab("listings_saved", "my_listings", "saved_listings", "Đã lưu", listOf("da luu", "tin da luu")),
        AutopilotTab("reports_history", "reports", "view_history", "Lịch sử xem", listOf("lich su")),
        AutopilotTab("reports_report", "reports", "report_listing", "Báo cáo tin", listOf("bao cao")),
        AutopilotTab("expenses_list", "split_expenses", "list", "Khoản chi", listOf("khoan chi")),
        AutopilotTab("expenses_summary", "split_expenses", "summary", "Công nợ & Thống kê", listOf("cong no", "thong ke")),
        AutopilotTab("chores_schedule", "chores", "schedule", "Lịch tuần", listOf("lich tuan")),
        AutopilotTab("chores_ranking", "chores", "ranking", "Xếp hạng & Lịch sử", listOf("xep hang", "lich su")),
        AutopilotTab("board_board", "household_board", "board", "Bảng tin", listOf("bang tin")),
        AutopilotTab("board_shopping", "household_board", "shopping_polls", "Mua sắm", listOf("mua sam", "binh chon")),
        AutopilotTab("board_members", "household_board", "members", "Thành viên", listOf("thanh vien"))
    )

    private val byId = tabs.associateBy { it.id }

    fun find(id: String?): AutopilotTab? = id?.let { byId[it.trim()] }

    fun route(tab: AutopilotTab): String? = AutopilotCatalog.find(tab.screenId)?.route

    fun screenLabel(tab: AutopilotTab): String = AutopilotCatalog.find(tab.screenId)?.label ?: tab.screenId
}

/**
 * Switches the tab of a tabbed screen through that screen's own state. [read] returns the key of the selected tab and
 * [write] is the screen's own tab tap; the switch is confirmed by reading it back before it is reported.
 */
class TabCommandHandler(
    private val ready: () -> Boolean,
    private val read: () -> String,
    private val write: (String) -> Unit,
    private val settleWaitMs: Long = SETTLE_WAIT_MS
) : ScreenHandler {

    override fun isReady(): Boolean = ready()

    override suspend fun handle(command: ScreenCommand): ScreenOutcome {
        val tab = (command as? ScreenCommand.SelectTab)?.tab ?: return ScreenOutcome.Failed(SettingsCommandHandler.WRONG_SCREEN)
        val before = read()
        if (before == tab.key) return ScreenOutcome.Done("Đang ở tab ${tab.label} rồi.")
        write(tab.key)
        var waited = 0L
        while (waited < settleWaitMs && read() != tab.key) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (read() != tab.key) return ScreenOutcome.Failed("Chưa chuyển được sang tab ${tab.label}, thử lại nhé.")
        return ScreenOutcome.Done("Đã chuyển sang tab ${tab.label} (${TabCatalog.screenLabel(tab)})", undo = { write(before) })
    }

    companion object {
        const val SETTLE_WAIT_MS = 1_500L
        private const val POLL_MS = 50L
    }
}

/**
 * One-line hook for a tabbed screen: while composed, the chat autopilot may switch its tab. [selectedKey] is the
 * [AutopilotTab.key] of the tab showing now; [select] is the same callback the tab tap uses.
 */
@Composable
fun AutopilotTabsHook(route: String, ready: Boolean, selectedKey: String, select: (String) -> Unit) {
    val bus = LocalAutopilotCommandBus.current
    val readyNow by rememberUpdatedState(ready)
    val selectedNow by rememberUpdatedState(selectedKey)
    val selectNow by rememberUpdatedState(select)
    DisposableEffect(bus, route) {
        val owner = Any()
        bus?.registerScreen(owner, route, TabCommandHandler(ready = { readyNow }, read = { selectedNow }, write = { selectNow(it) }))
        onDispose { bus?.unregisterScreen(owner) }
    }
}
