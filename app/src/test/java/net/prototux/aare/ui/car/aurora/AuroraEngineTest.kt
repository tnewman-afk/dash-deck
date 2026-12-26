// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/** The backdrop must always end in the colours the text on it was chosen for, however often they change on the way. */
class AuroraEngineTest {
    private val palette = AuroraPalette(listOf(230f, 270f, 190f, 20f), 0.9f)
    private val night = palette.backdrop(true)
    private val day = palette.backdrop(false)
    private val clock = BroadcastFrameClock()
    private var t = 0L

    private suspend fun frames(n: Int) = repeat(n) { t += 16_000_000L; clock.sendFrame(t); yield() }
    private fun AuroraEngine.shown(): List<Color> = List(5) { color(it) }

    private suspend fun kotlinx.coroutines.CoroutineScope.cross(e: AuroraEngine, colors: List<Color>): Job =
        launch(clock, CoroutineStart.UNDISPATCHED) { e.crossTo(colors) {} }

    @Test
    fun dayThenNightAtOnceEndsInNight() = runBlocking {
        val e = AuroraEngine()
        cross(e, night).join()
        // As a car connects: day, taken back before a single frame, or after a few.
        for (between in listOf(0, 1, 7)) {
            cross(e, day).also { frames(between) }.cancel()
            val back = cross(e, night)
            frames(200)
            back.join()
            assertEquals("after $between frames of day", night, e.shown())
        }
    }

    @Test
    fun cutShortAndAskedAgainItFinishes() = runBlocking {
        val e = AuroraEngine()
        cross(e, day).join()
        cross(e, night).also { frames(5) }.cancel()
        val again = cross(e, night)
        frames(200)
        again.join()
        assertEquals(night, e.shown())
    }
}
