package com.homie.app.feature.matching.autopilot

import com.homie.app.feature.matching.ui.MatchExplorerUiState
import kotlinx.coroutines.delay

/**
 * Acts on the Ghép đôi screen's own view model, so a command has the same effect as a tap (match dialog, undo button).
 * [state] reads the screen's current state; the lambdas are the view model's functions, unchanged.
 */
class ExplorerCommandHandler(
    private val state: () -> MatchExplorerUiState,
    private val like: () -> Unit,
    private val pass: () -> Unit,
    private val superLike: () -> Unit,
    private val undo: () -> Unit,
    private val openProfile: (String) -> Unit,
    private val settleWaitMs: Long = SETTLE_WAIT_MS,
    private val swipeWaitMs: Long = SWIPE_WAIT_MS
) : ExplorerHandler {

    override fun isReady(): Boolean = state().let { !it.isLoading && it.errorMessage == null }

    override fun topCardId(): String? = state().current?.user?.uid

    override suspend fun handle(kind: ExplorerKind): ExplorerOutcome {
        if (kind == ExplorerKind.UNDO) return undoLast()
        val before = state()
        val card = before.current ?: return ExplorerOutcome.NoCards
        val name = card.user.displayName
        val percent = card.compatibilityPercent
        when (kind) {
            ExplorerKind.LIKE -> like()
            ExplorerKind.PASS -> pass()
            ExplorerKind.SUPER_LIKE -> superLike()
            ExplorerKind.OPEN_PROFILE -> {
                openProfile(card.user.uid)
                return ExplorerOutcome.Done(name, percent, matched = false)
            }
            ExplorerKind.UNDO -> Unit
        }
        // The swipe finishes asynchronously: the next command must not read the same card, so wait for it to leave
        // the list (or for an error) first.
        val gone = awaitChange(swipeWaitMs) {
            it.candidates.none { c -> c.user.uid == card.user.uid } || it.userMessage != before.userMessage
        }
        if (gone.userMessage != null && gone.userMessage != before.userMessage) return ExplorerOutcome.Failed(gone.userMessage)
        if (gone.candidates.any { it.user.uid == card.user.uid }) return ExplorerOutcome.Failed(SWIPE_TIMEOUT)
        // matched = a NEW match produced by this command: the dialog state differs from before, a stale one does not count.
        // The match may land after the card left, so wait up to settleWaitMs for it (a canUndo flip means a plain success).
        val after = awaitChange(settleWaitMs) {
            it.matchFound != null && it.matchFound != before.matchFound || (it.canUndo && !before.canUndo)
        }
        val matched = after.matchFound != null && after.matchFound != before.matchFound
        return ExplorerOutcome.Done(name, percent, matched)
    }

    private suspend fun undoLast(): ExplorerOutcome {
        val before = state()
        if (!before.canUndo) return ExplorerOutcome.Failed(NOTHING_TO_UNDO)
        undo()
        val settled = awaitChange(settleWaitMs) { !it.canUndo || it.userMessage != before.userMessage }
        val message = settled.userMessage
        if (message != null && message != before.userMessage) return ExplorerOutcome.Failed(message)
        val restored = settled.current
        return ExplorerOutcome.Done(restored?.user?.displayName.orEmpty(), restored?.compatibilityPercent ?: 0, matched = false)
    }

    private suspend fun awaitChange(maxMs: Long, changed: (MatchExplorerUiState) -> Boolean): MatchExplorerUiState {
        var waited = 0L
        while (waited < maxMs && !changed(state())) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        return state()
    }

    companion object {
        const val SETTLE_WAIT_MS = 1_000L
        const val SWIPE_WAIT_MS = 3_000L
        const val SWIPE_TIMEOUT = "Chưa lướt được, thử lại nhé."
        private const val POLL_MS = 50L
        const val NOTHING_TO_UNDO = "Không có thao tác nào để hoàn tác."
    }
}
