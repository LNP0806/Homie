package com.homie.app.feature.matching.autopilot.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.homie.app.feature.matching.autopilot.ScrollDirection
import kotlinx.coroutines.delay

/**
 * Scrolls whatever is under the middle of [view] by injecting a vertical swipe (DOWN, MOVEs over ~250 ms, UP), so any
 * screen can be scrolled without hoisting its scroll state. [topAreaOnly] keeps the swipe in the upper half while the
 * chat panel covers the lower half. Shortcut: a screen whose scrollable area is not under the 50 % x line will not
 * move; upgrade to a per-screen scroll registry if one fails.
 */
suspend fun injectScroll(view: View, direction: ScrollDirection, topAreaOnly: Boolean, onGesture: (Long) -> Unit): Boolean {
    val width = view.width.toFloat()
    val height = view.height.toFloat()
    if (width <= 0f || height <= 0f) return false
    val x = width * 0.5f
    val (low, high) = if (topAreaOnly) 0.14f * height to 0.46f * height else 0.25f * height to 0.7f * height
    // finger moves up to scroll the content down
    val (fromY, toY) = if (direction == ScrollDirection.DOWN) high to low else low to high
    val downTime = SystemClock.uptimeMillis()
    fun dispatch(action: Int, y: Float) {
        // the DOWN's event time equals its down time: that is what the touch observer compares
        val eventTime = if (action == MotionEvent.ACTION_DOWN) downTime else SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        try {
            view.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }
    onGesture(downTime)
    dispatch(MotionEvent.ACTION_DOWN, fromY)
    val steps = 10
    for (i in 1..steps) {
        delay(25)
        dispatch(MotionEvent.ACTION_MOVE, fromY + (toY - fromY) * i / steps)
    }
    dispatch(MotionEvent.ACTION_UP, toY)
    return true
}
