// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import net.prototux.aare.R

/**
 * The colours of the living backdrop: four hues the light is made of, and how strong they are.
 * They come from the album art, the time of day or a mood the driver picked; [backdrop] and
 * [accent] turn them into colours that text stays readable on, whatever they were.
 */
@Immutable
data class AuroraPalette(val hues: List<Float>, val saturation: Float) {

    /** The backdrop's four lights and its ground (last), dim by night and pale by day. */
    fun backdrop(night: Boolean): List<Color> = List(4) { i ->
        val h = hues[i % hues.size]
        if (night) hsv(h, (saturation * NIGHT_SAT[i]).coerceIn(0f, 0.95f), NIGHT_VALUE[i]).darkenedTo(NIGHT_MAX_LUMINANCE)
        else hsv(h, (saturation * DAY_SAT[i]).coerceIn(0f, 0.42f), 1f).lightenedTo(DAY_MIN_LUMINANCE)
    } + if (night) hsv(hues[0], saturation * 0.55f, 0.075f) else hsv(hues[0], saturation * 0.06f, 0.97f).lightenedTo(DAY_MIN_LUMINANCE)

    /** The one bright colour: what is playing, selected or can be pressed. */
    fun accent(night: Boolean): Color {
        val h = hues[0]
        return if (night) hsv(h, (saturation * 0.52f).coerceIn(0.04f, 0.55f), 1f).lightenedTo(ACCENT_NIGHT_MIN_LUMINANCE)
        else hsv(h, (saturation * 0.95f).coerceIn(0.05f, 0.92f), 0.62f).darkenedTo(ACCENT_DAY_MAX_LUMINANCE)
    }

    /** Text and icons on [accent]. */
    fun onAccent(night: Boolean): Color = if (night) hsv(hues[0], saturation * 0.7f, 0.16f) else Color.White

    /** A vivid version for glows and rings, where nothing has to be read. */
    fun glow(i: Int): Color = hsv(hues[i % hues.size], (saturation * 0.85f).coerceIn(0.05f, 0.85f), 1f)

    companion object {
        private val NIGHT_SAT = floatArrayOf(0.92f, 0.88f, 0.90f, 0.80f)
        private val NIGHT_VALUE = floatArrayOf(0.46f, 0.40f, 0.36f, 0.30f)
        private val DAY_SAT = floatArrayOf(0.34f, 0.30f, 0.28f, 0.22f)

        /** What the theme's text needs behind it (CarThemeContrastTest's 4.5:1), glass included. */
        const val NIGHT_MAX_LUMINANCE = 0.052f
        const val DAY_MIN_LUMINANCE = 0.70f
        const val ACCENT_NIGHT_MIN_LUMINANCE = 0.42f
        const val ACCENT_DAY_MAX_LUMINANCE = 0.115f

        /**
         * The strongest hues of a picture's [pixels] (ARGB): colourful pixels count most, and hues
         * close together count as one. A grey picture gives a quiet, nearly grey palette.
         */
        fun of(pixels: IntArray): AuroraPalette {
            val weight = FloatArray(BINS)
            val hueX = FloatArray(BINS)
            val satOf = FloatArray(BINS)
            var total = 0f
            var colourful = 0f
            val hsv = FloatArray(3)
            for (p in pixels) {
                rgbToHsv(p, hsv)
                val (h, s, v) = hsv
                total += 1f
                // Near black, near white and grey carry no hue worth lighting a screen with.
                val w = s * s * v * (if (v > 0.12f) 1f else 0.1f)
                if (w <= 0.003f) continue
                val b = (h / 360f * BINS).toInt().coerceIn(0, BINS - 1)
                weight[b] += w
                hueX[b] += h * w
                satOf[b] += s * w
                colourful += w
            }
            if (total == 0f || colourful / total < 0.012f) return MONO
            val picked = ArrayList<Float>()
            val order = weight.indices.filter { weight[it] > 0f }.sortedByDescending { smooth(weight, it) }
            for (b in order) {
                val h = hueX[b] / weight[b]
                if (picked.none { hueDistance(it, h) < MIN_HUE_GAP }) picked += h
                if (picked.size == 4 || weight[b] < weight[order[0]] * 0.06f) break
            }
            // One hue only: its neighbours, so the light still moves through colours.
            val first = picked[0]
            // A warm one stays warm: past yellow lies green, which a sunset has no use for.
            val steps = if (first in 8f..75f) listOf(-22f, 12f, -52f) else listOf(28f, -34f, 58f)
            val fill = steps.map { (first + it + 360f) % 360f }
            var f = 0
            while (picked.size < 4) picked += fill[f++]
            val best = order[0]
            val sat = (satOf[best] / weight[best]).coerceIn(0.25f, 1f) * min(1f, 0.45f + colourful / total * 6f)
            return AuroraPalette(picked, sat.coerceIn(0.2f, 1f))
        }

        fun of(art: Bitmap): AuroraPalette? = runCatching {
            val soft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
            val small = Bitmap.createScaledBitmap(soft, SAMPLE, SAMPLE, true)
            val px = IntArray(SAMPLE * SAMPLE)
            small.getPixels(px, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
            of(px)
        }.getOrNull()

        val MONO = AuroraPalette(listOf(222f, 210f, 236f, 200f), 0.16f)

        private const val BINS = 36
        private const val SAMPLE = 40
        private const val MIN_HUE_GAP = 26f

        private fun smooth(w: FloatArray, i: Int) = w[i] + 0.5f * (w[(i + 1) % w.size] + w[(i + w.size - 1) % w.size])

        internal fun hueDistance(a: Float, b: Float): Float = abs(a - b).let { min(it, 360f - it) }
    }
}

/** Where the backdrop's colours come from. [ALBUM] follows the music, and the time of day in between. */
enum class AuroraMood(
    /** Stored in the settings: never change it once released. */
    val id: String,
    @StringRes val label: Int,
    private val fixed: AuroraPalette?,
) {
    ALBUM("album", R.string.aurora_mood_album, null),
    SKY("sky", R.string.aurora_mood_sky, null),
    BOREALIS("borealis", R.string.aurora_mood_borealis, AuroraPalette(listOf(162f, 188f, 264f, 298f), 0.95f)),
    OCEAN("ocean", R.string.aurora_mood_ocean, AuroraPalette(listOf(204f, 186f, 226f, 170f), 0.95f)),
    EMBER("ember", R.string.aurora_mood_ember, AuroraPalette(listOf(18f, 38f, 348f, 322f), 0.95f)),
    NEON("neon", R.string.aurora_mood_neon, AuroraPalette(listOf(314f, 268f, 192f, 338f), 1f)),
    FOREST("forest", R.string.aurora_mood_forest, AuroraPalette(listOf(142f, 118f, 168f, 78f), 0.8f)),
    GRAPHITE("graphite", R.string.aurora_mood_graphite, AuroraPalette.MONO);

    fun palette(art: AuroraPalette?, hour: Int): AuroraPalette = when (this) {
        ALBUM -> art ?: sky(hour)
        SKY -> sky(hour)
        else -> fixed!!
    }

    /** One colour to know it by, in a picker. */
    val swatch: AuroraPalette get() = fixed ?: if (this == SKY) sky(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) else AuroraPalette(listOf(330f, 262f, 200f, 28f), 0.95f)

    companion object {
        fun byId(id: String?): AuroraMood = entries.firstOrNull { it.id == id } ?: ALBUM

        /** The sky's light through the day: violet nights, a warm dawn and dusk, blue at noon. */
        fun sky(hour: Int): AuroraPalette = when (hour) {
            in 5..7 -> AuroraPalette(listOf(24f, 342f, 262f, 212f), 0.85f)
            in 8..10 -> AuroraPalette(listOf(206f, 188f, 38f, 224f), 0.8f)
            in 11..15 -> AuroraPalette(listOf(208f, 192f, 228f, 176f), 0.88f)
            in 16..18 -> AuroraPalette(listOf(28f, 210f, 344f, 262f), 0.85f)
            in 19..21 -> AuroraPalette(listOf(268f, 322f, 224f, 18f), 0.9f)
            else -> AuroraPalette(listOf(236f, 266f, 190f, 212f), 0.88f)
        }
    }
}

// ---------------------------------------------------------------- colour maths (no platform calls: unit tested)

internal fun hsv(hue: Float, s: Float, v: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f / 60f
    val c = v * s
    val x = c * (1 - abs(h % 2 - 1))
    val m = v - c
    val (r, g, b) = when (h.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

private fun rgbToHsv(argb: Int, out: FloatArray) {
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val hi = max(r, max(g, b))
    val d = hi - min(r, min(g, b))
    out[0] = when {
        d == 0f -> 0f
        hi == r -> 60f * (((g - b) / d + 6f) % 6f)
        hi == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    out[1] = if (hi == 0f) 0f else d / hi
    out[2] = hi
}

/** This colour, darker if need be, so it is no brighter than [max] (relative luminance): yellow needs it, blue doesn't. */
internal fun Color.darkenedTo(max: Float): Color {
    var c = this
    repeat(40) { if (c.luminance() <= max) return c; c = Color(c.red * 0.94f, c.green * 0.94f, c.blue * 0.94f) }
    return c
}

/** This colour, paler if need be, so it is at least as bright as [min]. */
internal fun Color.lightenedTo(min: Float): Color {
    var c = this
    repeat(60) {
        if (c.luminance() >= min) return c
        c = Color(c.red + (1 - c.red) * 0.06f, c.green + (1 - c.green) * 0.06f, c.blue + (1 - c.blue) * 0.06f)
    }
    return c
}
