package com.homie.app.feature.matching.autopilot.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Observes presses on the content below without consuming them (initial pass), so screens still get the touch.
 * [onTouch] receives the press's event time, so the autopilot can tell its own injected gesture from the user's.
 * Used on the NavHost container and the navigation bar to pause a running command.
 */
fun Modifier.autopilotTouchObserver(onTouch: (uptimeMillis: Long) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull { it.pressed && !it.previousPressed }?.let { onTouch(it.uptimeMillis) }
        }
    }
}
