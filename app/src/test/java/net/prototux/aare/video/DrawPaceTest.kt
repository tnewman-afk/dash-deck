// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How often the car screen draws when something on it changes at every refresh of the phone's. */
class DrawPaceTest {
    /** Frames drawn in 10 s of a phone refreshing at [hz], for a head unit of [fps]. */
    private fun drawn(hz: Double, fps: Int): Int {
        var last = -1L
        var n = 0
        for (i in 0 until (hz * 10).toInt()) {
            val now = 1_000 + (i * 1_000 / hz).toLong()
            if (last < 0 || ProjectionDisplay.drawDue(now - last, fps)) { n++; last = now }
        }
        return n
    }

    @Test
    fun noFasterThanTheHeadUnitShows() {
        for (hz in listOf(60.0, 90.0, 120.0)) assertEquals("$hz Hz", 300, drawn(hz, 30))
        for (hz in listOf(60.0, 120.0)) assertEquals("$hz Hz", 600, drawn(hz, 60))
    }

    @Test
    fun aSlowPhoneDrawsEveryRefresh() = assertEquals(240, drawn(24.0, 30))

    @Test
    fun theFirstDrawAfterAPauseIsAtOnce() {
        assertTrue(ProjectionDisplay.drawDue(80, 30))
        // The clock the refreshes are timed by may be behind the one of the last draw.
        assertTrue(ProjectionDisplay.drawDue(-3, 30))
    }
}
