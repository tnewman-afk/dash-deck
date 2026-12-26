// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraLayoutTest {
    /** Head units from a Leaf's 800x480 to wide and tall ones, less the dock. */
    private val screens = listOf(704f to 464f, 1184f to 704f, 1824f to 704f, 1184f to 464f, 704f to 1184f, 984f to 584f, 1824f to 1064f)

    @Test
    fun slotsFillTheScreenWithoutOverlapping() {
        for ((w, h) in screens) for (mirrored in listOf(false, true)) {
            val slots = auroraSlots(w, h, 10f, mirrored)
            for (s in slots) {
                assertTrue("$w x $h: $s", s.x >= -0.01f && s.y >= -0.01f && s.x + s.w <= w + 0.01f && s.y + s.h <= h + 0.01f)
                // Room for a row of full touch targets, and for a title over it.
                assertTrue("$w x $h too small: $s", s.w >= 228f && s.h >= 150f)
            }
            for (i in slots.indices) for (j in i + 1 until slots.size) {
                val a = slots[i]; val b = slots[j]
                val apart = a.x + a.w <= b.x - 9.9f || b.x + b.w <= a.x - 9.9f || a.y + a.h <= b.y - 9.9f || b.y + b.h <= a.y - 9.9f
                assertTrue("$w x $h: $a over $b", apart)
            }
        }
    }

    @Test
    fun wideScreensGetTwoStacks() {
        assertEquals(4, auroraSlots(1824f, 704f, 14f).size)
        assertEquals(3, auroraSlots(704f, 464f, 10f).size)
    }

    @Test
    fun headingsHaveNames() {
        assertEquals("N", headingName(0f))
        assertEquals("N", headingName(355f))
        assertEquals("NE", headingName(44f))
        assertEquals("SW", headingName(-135f))
        assertEquals("–", headingName(null))
    }

    @Test
    fun theDriveAddsUp() {
        val log = CruiseLog()
        var t = 1_000L
        repeat(61) { log.add(10f, t); t += 1_000 }
        assertEquals(600.0, log.meters, 0.5)
        assertEquals(60_000L, log.movingMs)
        assertEquals(10f, log.average, 0.05f)
        // Not heard for a while: nothing is made up for the gap.
        t += 60_000
        log.add(10f, t)
        assertEquals(600.0, log.meters, 0.5)
        // Standing doesn't count as moving.
        repeat(10) { t += 1_000; log.add(0f, t) }
        assertTrue(log.movingMs <= 61_000L)
        // A long stop starts a new drive.
        log.add(10f, t + CruiseLog.BREAK_MS + 1)
        assertEquals(0.0, log.meters, 0.0)
    }
}
