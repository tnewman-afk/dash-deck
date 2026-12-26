// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.random.Random
import net.prototux.aare.ui.theme.AuroraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whatever the album art, the text on the backdrop it colours must stay readable (WCAG AA). */
class AuroraPaletteTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun argb(r: Int, g: Int, b: Int) = 0xFF shl 24 or (r shl 16) or (g shl 8) or b

    private fun failures(name: String, p: AuroraPalette): List<String> = buildList {
        for (night in listOf(true, false)) {
            val s = if (night) AuroraTheme.night else AuroraTheme.day
            for (light in p.backdrop(night)) for ((what, pane) in listOf("backdrop" to Color.Transparent, "card" to s.surfaceContainer, "raised" to s.surfaceContainerHigh)) {
                val behind = pane.compositeOver(light)
                for ((text, c, min) in listOf(Triple("text", s.onSurface, 4.5), Triple("quiet text", s.onSurfaceVariant, 4.5), Triple("accent", p.accent(night), 3.0))) {
                    val got = contrast(c.compositeOver(behind), behind)
                    if (got < min) add("$name night=$night: $text on $what %.2f < $min".format(got))
                }
            }
            val on = contrast(p.onAccent(night), p.accent(night))
            if (on < 4.5) add("$name night=$night: on accent %.2f < 4.5".format(on))
        }
    }

    @Test
    fun everyHueIsReadable() {
        val all = (0 until 360 step 5).flatMap { h -> listOf(0.2f, 0.6f, 1f).flatMap { s -> failures("hue $h sat $s", AuroraPalette(listOf(h.toFloat(), (h + 40f) % 360, (h + 120f) % 360, (h + 200f) % 360), s)) } }
        assertTrue(all.take(12).joinToString("\n"), all.isEmpty())
    }

    @Test
    fun everyMoodIsReadable() {
        val all = AuroraMood.entries.flatMap { m -> (0..23).flatMap { h -> failures("${m.id} at $h", m.palette(null, h)) } }
        assertTrue(all.take(12).joinToString("\n"), all.isEmpty())
    }

    @Test
    fun randomArtIsReadable() {
        val r = Random(7)
        val all = (0 until 60).flatMap { i -> failures("art $i", AuroraPalette.of(IntArray(400) { argb(r.nextInt(256), r.nextInt(256), r.nextInt(256)) })) }
        assertTrue(all.take(12).joinToString("\n"), all.isEmpty())
    }

    @Test
    fun theStrongestColourLeads() {
        val red = IntArray(300) { argb(220, 30, 40) } + IntArray(60) { argb(30, 60, 220) } + IntArray(200) { argb(128, 128, 128) }
        val p = AuroraPalette.of(red)
        assertTrue("${p.hues}", AuroraPalette.hueDistance(p.hues[0], 357f) < 12f)
        assertTrue("${p.hues}", AuroraPalette.hueDistance(p.hues[1], 231f) < 12f)
        assertEquals(4, p.hues.size)
    }

    @Test
    fun greyArtStaysQuiet() {
        assertEquals(AuroraPalette.MONO, AuroraPalette.of(IntArray(400) { val v = it % 256; argb(v, v, v) }))
        assertEquals(AuroraPalette.MONO, AuroraPalette.of(IntArray(0)))
    }

    @Test
    fun moodsAreKeptByTheirIds() {
        AuroraMood.entries.forEach { assertEquals(it, AuroraMood.byId(it.id)) }
        assertEquals(AuroraMood.ALBUM, AuroraMood.byId("gone"))
        assertEquals(AuroraMood.ALBUM, AuroraMood.byId(null))
    }
}
