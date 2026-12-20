package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.delay

/**
 * Saves or unsaves the listing open on the detail screen through that screen's own toggle. [isSaved] reads the
 * screen's current state, so the result is confirmed by reading it back before it is reported.
 */
class ListingSaveHandler(
    private val ready: () -> Boolean,
    private val isSaved: () -> Boolean,
    private val toggle: () -> Unit,
    private val settleWaitMs: Long = SETTLE_WAIT_MS
) : ScreenHandler {

    override fun isReady(): Boolean = ready()

    override suspend fun handle(command: ScreenCommand): ScreenOutcome {
        val want = (command as? ScreenCommand.SaveListing)?.save ?: return ScreenOutcome.Failed(SettingsCommandHandler.WRONG_SCREEN)
        if (isSaved() == want) return ScreenOutcome.Done(if (want) "Tin này đã được lưu từ trước rồi." else "Tin này chưa được lưu nên không có gì để bỏ.")
        toggle()
        var waited = 0L
        while (waited < settleWaitMs && isSaved() != want) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (isSaved() != want) return ScreenOutcome.Failed("Chưa ${if (want) "lưu" else "bỏ lưu"} được tin này, thử lại nhé.")
        return ScreenOutcome.Done(if (want) "Đã lưu tin này" else "Đã bỏ lưu tin này", undo = { toggle() })
    }

    companion object {
        const val SETTLE_WAIT_MS = 1_500L
        private const val POLL_MS = 50L
    }
}
