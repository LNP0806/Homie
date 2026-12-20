package com.homie.app.feature.matching.autopilot

/** A tappable suggestion under an assistant bubble: shows [label], sends [message] when tapped. */
data class ChatChip(val label: String, val message: String = label)

/** One row of the conversation. */
sealed interface ChatEntry {
    val id: Long

    data class User(override val id: Long, val text: String) : ChatEntry

    data class Assistant(override val id: Long, val text: String, val chips: List<ChatChip> = emptyList()) : ChatEntry

    /** A step line such as "✓ Mở Ghép đôi"; [undoable] shows "Hoàn tác" for a few seconds. */
    data class Step(override val id: Long, val text: String, val undoable: Boolean = false) : ChatEntry

    /** A drafted write waiting for the user: shows [title] and [body] with [Gửi]/[Hủy] while [state] is PENDING or FAILED. */
    data class Confirm(
        override val id: Long,
        val title: String,
        val body: String,
        val state: ConfirmState = ConfirmState.PENDING,
        /** Result or failure text once the card is no longer pending. */
        val note: String = ""
    ) : ChatEntry

    /** A run status: stopped, failed or paused; [isError] colours it as an error. */
    data class Status(override val id: Long, val text: String, val isError: Boolean = false) : ChatEntry
}

enum class ConfirmState { PENDING, SENDING, DONE, CANCELLED, FAILED }

/** What the controller is doing right now; everything else is shown through [ChatEntry] rows. */
sealed interface AutopilotRun {
    data object Idle : AutopilotRun

    /** The message is being turned into steps ("Đang hiểu yêu cầu…", with Hủy). */
    data class Planning(val command: String) : AutopilotRun

    /** Step [step] (0-based) of [total] is running. */
    data class Running(val step: Int, val total: Int) : AutopilotRun

    /** Stop was requested; the step already in flight is finishing, then the stop line is added. */
    data class Stopping(val done: Int, val total: Int) : AutopilotRun

    /** Paused before step [next] (0-based) of [total] because the user touched the screen. */
    data class Paused(val next: Int, val total: Int) : AutopilotRun

    val isBusy: Boolean get() = this !is Idle
}

/** The robot's animation state. */
enum class RobotMood { IDLE, WAVE, WORKING, DONE, ERROR }
