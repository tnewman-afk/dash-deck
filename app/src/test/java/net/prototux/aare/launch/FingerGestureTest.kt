// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.launch

import android.view.MotionEvent
import net.prototux.aare.launch.FingerGesture.Companion.SECOND_DOWN
import net.prototux.aare.launch.FingerGesture.Companion.SECOND_UP
import net.prototux.aare.launch.FingerGesture.Point
import net.prototux.aare.privileged.HelperInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerGestureTest {
    private fun p(id: Long, at: Int, pressed: Boolean = true) = Point(id, at.toFloat(), at.toFloat(), pressed)
    private fun started() = FingerGesture(7).also { assertEquals(MotionEvent.ACTION_DOWN, it.down(1f, 1f).action) }
    private fun FingerGesture.actions(vararg points: Point) = on(points.toList()).map { it.action }

    @Test
    fun oneFingerIsDownMovesUp() {
        val g = started()
        assertEquals(listOf(MotionEvent.ACTION_MOVE), g.actions(p(7, 2)))
        assertFalse(g.ended)
        assertEquals(listOf(MotionEvent.ACTION_UP), g.actions(p(7, 3, pressed = false)))
        assertTrue(g.ended)
        assertEquals(emptyList<Int>(), g.actions(p(7, 4)))
    }

    @Test
    fun aPinchCarriesBothFingers() {
        val g = started()
        assertEquals(listOf(SECOND_DOWN), g.actions(p(7, 2), p(9, 50)))
        val move = g.on(listOf(p(9, 60), p(7, 1))).single() // whatever order the event lists them in
        assertEquals(FingerGesture.Touch(MotionEvent.ACTION_MOVE, p(7, 1), p(9, 60)), move)
    }

    @Test
    fun eitherFingerLiftingEndsItForBoth() {
        for (lifted in listOf(7L, 9L)) {
            val g = started()
            g.actions(p(7, 2), p(9, 50))
            assertEquals(listOf(SECOND_UP, MotionEvent.ACTION_UP), g.actions(p(7, 3, lifted != 7L), p(9, 51, lifted != 9L)))
            assertTrue(g.ended)
            // The one still down drags nothing.
            assertEquals(emptyList<Int>(), g.actions(p(if (lifted == 7L) 9 else 7, 90)))
        }
    }

    @Test
    fun aFingerThatVanishesIsNeverLeftDown() {
        assertEquals(listOf(MotionEvent.ACTION_CANCEL), started().actions())
        val g = started()
        g.actions(p(7, 2), p(9, 50))
        assertEquals(listOf(SECOND_UP, MotionEvent.ACTION_UP), g.actions(p(7, 3)))
    }

    @Test
    fun aThirdFingerIsIgnored() {
        val g = started()
        g.actions(p(7, 2), p(9, 50))
        assertEquals(p(9, 52), g.on(listOf(p(7, 2), p(9, 52), p(11, 80))).single().second)
    }

    @Test
    fun theHelperTakesTheseAndNoOther() {
        val xy = floatArrayOf(1f, 2f, 3f, 4f)
        for (action in listOf(MotionEvent.ACTION_MOVE, SECOND_DOWN, SECOND_UP)) assertTrue(HelperInput.pinch(action, xy))
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_DOWN, 0x205)) assertFalse(HelperInput.pinch(action, xy))
        assertFalse(HelperInput.pinch(MotionEvent.ACTION_MOVE, floatArrayOf(1f, 2f)))
        assertFalse(HelperInput.pinch(MotionEvent.ACTION_MOVE, floatArrayOf(1f, 2f, Float.NaN, 4f)))
        assertFalse(HelperInput.pinch(MotionEvent.ACTION_MOVE, null))
    }

    @Test
    fun waitingPinchMovesAreThinnedLikeADrags() {
        fun move(t: Long, down: Long = 0) = HelperCall.Pinch(down, t, MotionEvent.ACTION_MOVE, floatArrayOf(0f, 0f, t.toFloat(), 0f))
        val up = HelperCall.Pinch(0, 9, SECOND_UP, floatArrayOf(0f, 0f, 0f, 0f))
        val merged = TouchQueue.add(TouchQueue.add(emptyList(), move(1)), move(2))
        assertEquals(listOf(2L), merged.map { (it as HelperCall.Pinch).eventTime })
        assertEquals(2, TouchQueue.add(merged, up).size)
        assertEquals(2, TouchQueue.add(merged, move(3, down = 5)).size)
    }
}
