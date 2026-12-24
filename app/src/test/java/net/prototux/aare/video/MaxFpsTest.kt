package net.prototux.aare.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The encoder's frame cap: never more than the head unit shows, and a little room for it to catch up. */
class MaxFpsTest {
    @Test
    fun underWhatTheHeadUnitShows() {
        for (fps in listOf(30, 60)) assertTrue(VideoEncoder.maxFps(fps) < fps)
    }

    @Test
    fun oneFrameLessEveryFourSeconds() {
        for (fps in listOf(30, 60)) assertEquals(fps * 4 - 1f, VideoEncoder.maxFps(fps) * 4, 0.001f)
    }
}
