package com.homie.app.feature.matching.autopilot

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Result of a card command sent to the Ghép đôi screen. */
sealed interface ExplorerOutcome {
    /** [name] and [percent] are those of the card acted on (blank / 0 for undo); [matched] when it produced a match. */
    data class Done(val name: String, val percent: Int, val matched: Boolean) : ExplorerOutcome
    data object NoCards : ExplorerOutcome
    data object NotReady : ExplorerOutcome
    data class Failed(val message: String) : ExplorerOutcome
}

/** What a screen offers to the autopilot while it is composed. */
interface ExplorerHandler {
    /** True once the screen has loaded its cards. */
    fun isReady(): Boolean
    suspend fun handle(kind: ExplorerKind): ExplorerOutcome

    /** Identity of the card on top, to notice swipes the user made by hand; null when unknown or empty. */
    fun topCardId(): String? = null
}

/**
 * Lets the autopilot ask the visible Ghép đôi screen to act through its own view model. The latest registration
 * wins; an older owner's [unregister] does not remove a newer handler.
 */
class AutopilotCommandBus {
    private var owner: Any? = null
    private var handler: ExplorerHandler? = null

    fun register(owner: Any, handler: ExplorerHandler) {
        this.owner = owner
        this.handler = handler
    }

    fun unregister(owner: Any) {
        if (this.owner === owner) {
            this.owner = null
            handler = null
        }
    }

    private class ScreenEntry(val owner: Any, val handler: ScreenHandler)

    private val screens = mutableMapOf<String, ScreenEntry>()

    /** Registers [handler] for the screen at [route]; the latest registration for a route wins. */
    fun registerScreen(owner: Any, route: String, handler: ScreenHandler) {
        screens[route] = ScreenEntry(owner, handler)
    }

    fun unregisterScreen(owner: Any) {
        screens.entries.removeAll { it.value.owner === owner }
    }

    /** Waits (cancellable) up to [timeoutMs] for the screen at [route] to be composed and ready; null if it never is. */
    suspend fun awaitScreen(route: String, timeoutMs: Long = SEND_TIMEOUT_MS): ScreenHandler? = withTimeoutOrNull(timeoutMs) {
        var found = screens[route]?.handler?.takeIf { it.isReady() }
        while (found == null) {
            delay(POLL_MS)
            found = screens[route]?.handler?.takeIf { it.isReady() }
        }
        found
    }

    /** Id of the card on top of the registered screen, or null when there is none. */
    fun topCardId(): String? = handler?.topCardId()

    /** Waits (cancellable) up to [timeoutMs] for a ready handler; null if none appears. */
    suspend fun awaitHandler(timeoutMs: Long = SEND_TIMEOUT_MS): ExplorerHandler? = withTimeoutOrNull(timeoutMs) {
        var found = handler?.takeIf { it.isReady() }
        while (found == null) {
            delay(POLL_MS)
            found = handler?.takeIf { it.isReady() }
        }
        found
    }

    /** [awaitHandler] then run [kind] on it; [ExplorerOutcome.NotReady] if none appears. */
    suspend fun send(kind: ExplorerKind, timeoutMs: Long = SEND_TIMEOUT_MS): ExplorerOutcome =
        awaitHandler(timeoutMs)?.handle(kind) ?: ExplorerOutcome.NotReady

    companion object {
        const val SEND_TIMEOUT_MS = 3_000L
        const val POLL_MS = 50L
    }
}

/** The bus of the current activity; null in previews and tests, where screens then register nothing. */
val LocalAutopilotCommandBus = staticCompositionLocalOf<AutopilotCommandBus?> { null }
