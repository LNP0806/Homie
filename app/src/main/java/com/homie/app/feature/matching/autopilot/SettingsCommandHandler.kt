package com.homie.app.feature.matching.autopilot

import kotlinx.coroutines.delay

/**
 * Sets one switch of the Settings screen through that screen's own view model. [read] returns the current value
 * of a key ("on"/"off", or "vi"/"en"); [write] is the screen's own toggle. The change is confirmed by reading it back.
 */
class SettingsCommandHandler(
    private val ready: () -> Boolean,
    private val read: (SettingKey) -> String,
    private val write: (SettingKey, String) -> Unit,
    private val settleWaitMs: Long = SETTLE_WAIT_MS
) : ScreenHandler {

    override fun isReady(): Boolean = ready()

    override suspend fun handle(command: ScreenCommand): ScreenOutcome {
        val set = command as? ScreenCommand.SetSetting ?: return ScreenOutcome.Failed(WRONG_SCREEN)
        val before = read(set.key)
        if (before == set.value) return ScreenOutcome.Done(alreadyText(set))
        write(set.key, set.value)
        var waited = 0L
        while (waited < settleWaitMs && read(set.key) != set.value) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (read(set.key) != set.value) return ScreenOutcome.Failed("Chưa đổi được ${set.key.label}, thử lại nhé.")
        return ScreenOutcome.Done("Đã ${describe(set)}", undo = { write(set.key, before) })
    }

    private fun alreadyText(set: ScreenCommand.SetSetting): String = when {
        set.key.language -> if (set.value == "en") "Ngôn ngữ đang là English rồi." else "Ngôn ngữ đang là Tiếng Việt rồi."
        else -> "${set.key.label.replaceFirstChar { it.uppercase() }} đang ${if (set.value == "on") "bật" else "tắt"} sẵn rồi."
    }

    private fun describe(set: ScreenCommand.SetSetting): String = when {
        set.key.language -> if (set.value == "en") "chuyển sang English" else "chuyển sang Tiếng Việt"
        set.value == "on" -> "bật ${set.key.label}"
        else -> "tắt ${set.key.label}"
    }

    companion object {
        const val SETTLE_WAIT_MS = 1_500L
        private const val POLL_MS = 50L
        const val WRONG_SCREEN = "Màn này không làm được việc đó."
    }
}
