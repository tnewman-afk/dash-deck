// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import android.view.MotionEvent

/**
 * One gesture on a launched app's picture, as the touches its display is sent: one finger, or two
 * for a pinch (a map's zoom). Pure: the screen gives it each pointer event's points.
 *
 * A pinch ends as soon as either finger lifts, for both: the app would otherwise take the finger
 * that stays, by then off its mark, as a drag that throws the map. More fingers are ignored.
 */
internal class FingerGesture(private val firstId: Long) {
    data class Point(val id: Long, val x: Float, val y: Float, val pressed: Boolean)

    /** [action] with [second] for a touch of two fingers (a MOVE, or the second's coming and going). */
    data class Touch(val action: Int, val first: Point, val second: Point? = null)

    private var first: Point? = null
    private var second: Point? = null

    /** Nothing more is sent, whatever is still on the screen. */
    var ended = false
        private set

    fun down(x: Float, y: Float): Touch = Touch(MotionEvent.ACTION_DOWN, Point(firstId, x, y, true).also { first = it })

    fun on(points: List<Point>): List<Touch> {
        val before = first
        if (ended || before == null) return emptyList()
        val a = points.firstOrNull { it.id == firstId }
        val other = second
        if (other == null) {
            // Gone without lifting (the window lost it): cancelled, or the app would hold on to a finger.
            if (a == null) return end(Touch(MotionEvent.ACTION_CANCEL, before))
            first = a
            if (!a.pressed) return end(Touch(MotionEvent.ACTION_UP, a))
            val b = points.firstOrNull { it.id != firstId && it.pressed } ?: return listOf(Touch(MotionEvent.ACTION_MOVE, a))
            second = b
            return listOf(Touch(SECOND_DOWN, a, b))
        }
        val b = points.firstOrNull { it.id == other.id }
        if (a != null && b != null && a.pressed && b.pressed) {
            first = a; second = b
            return listOf(Touch(MotionEvent.ACTION_MOVE, a, b))
        }
        val lastA = a ?: before
        return end(Touch(SECOND_UP, lastA, b ?: other), Touch(MotionEvent.ACTION_UP, lastA))
    }

    private fun end(vararg touches: Touch): List<Touch> {
        ended = true
        return touches.toList()
    }

    companion object {
        /** The second finger (index 1) comes and goes. */
        const val SECOND_DOWN = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        const val SECOND_UP = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    }
}
