// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay
import net.prototux.aare.car.Weather
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.Wallpaper

/** What the sky outside puts on the backdrop, 0 to 1 each. */
data class AuroraSky(val stars: Float = 0f, val rain: Float = 0f, val snow: Float = 0f) {
    companion object {
        /** From a WMO weather code, as Open-Meteo gives it. */
        fun of(w: Weather?): AuroraSky = when (w?.code) {
            null -> AuroraSky()
            0, 1 -> if (w.day) AuroraSky() else AuroraSky(stars = 1f)
            2 -> if (w.day) AuroraSky() else AuroraSky(stars = 0.45f)
            in 51..57 -> AuroraSky(rain = 0.45f)
            in 61..67, in 80..82, in 95..99 -> AuroraSky(rain = 1f)
            in 71..77, 85, 86 -> AuroraSky(snow = 1f)
            else -> AuroraSky()
        }
    }
}

/**
 * The backdrop's clock and colours. [time] only moves while the backdrop is worth moving (see
 * AuroraShell's pace): a still picture costs the phone, and the video to the car, nothing.
 */
@Stable
class AuroraEngine {
    var time by mutableFloatStateOf(20f)
    /** The bass, 0 to 1, while something listens to it (now playing's visualizer). */
    var pulse by mutableFloatStateOf(0f)
    /** The start's bloom: the light grows out of the middle from 0 to 1. */
    var bloom by mutableFloatStateOf(1f)
    /** How far the colours are from [from] to [to]. Plain, not animated state: it changes together with them, or not at all. */
    private var fade = 1f
    private var quick = false
    private var from: List<Color> = emptyList()
    private var to: List<Color> = emptyList()

    internal fun color(i: Int): Color {
        val b = to.getOrElse(i) { Color.Black }
        return if (fade >= 1f) b else lerp(from.getOrElse(i) { b }, b, fade)
    }

    /**
     * Crosses over to [colors] from whatever shows now, calling [onFrame] for each step. Cut short
     * (the car says day, then night, within a moment as it connects) and asked again, it goes on
     * from where it stopped: else the old colours would stay under the new text.
     */
    internal suspend fun crossTo(colors: List<Color>, onFrame: () -> Unit) {
        if (to.isEmpty()) { to = colors; onFrame(); return }
        if (to != colors) {
            val now = List(colors.size) { color(it) }
            // Day and night change what the text needs behind it, so that goes fast.
            quick = abs(colors.last().luminance() - to.last().luminance()) > 0.3f
            from = now
            to = colors
            fade = 0f
        }
        if (fade < 1f) animate(fade, 1f, animationSpec = tween(if (quick) 350 else 1_400, easing = FastOutSlowInEasing)) { v, _ -> fade = v; onFrame() }
    }
}

/** Runs [engine]'s clock at [fps] frames a second, [speed] times as fast as at rest; 0: still. */
@Composable
internal fun AuroraClock(engine: AuroraEngine, scene: GlassScene, fps: Int, speed: Float) {
    val rate by rememberUpdatedState(speed)
    LaunchedEffect(engine, fps) {
        if (fps <= 0) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            // A timer and then the next vsync, not every vsync: at 15 fps the screen may rest in between.
            delay(max(1L, 1_000L / fps - 9))
            val now = withFrameNanos { it }
            engine.time = (engine.time + (now - last) / 1e9f * rate).let { if (it > 3_600f) it - 3_600f else it }
            last = now
            scene.tick++
        }
    }
}

/** The living backdrop: slow light in the palette's colours, with the sky's stars, rain or snow on it. */
@Composable
internal fun AuroraBackdrop(state: CarUiState, engine: AuroraEngine, sky: AuroraSky, scene: GlassScene, modifier: Modifier) {
    if (state.wallpaper != "none") {
        // The driver's own picture instead: glass over a photo looks as good.
        Box(modifier) { Wallpaper(state, Modifier.fillMaxSize()) }
        return
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(AURORA) else null }
    val night = state.night
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") scene.tick
        if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) drawAurora(shader, engine, sky, night)
        else drawLights(engine)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawAurora(s: RuntimeShader, engine: AuroraEngine, sky: AuroraSky, night: Boolean) {
    s.setFloatUniform("res", size.width, size.height)
    s.setFloatUniform("time", engine.time)
    s.setFloatUniform("pulse", engine.pulse)
    s.setFloatUniform("bloom", engine.bloom)
    s.setFloatUniform("night", if (night) 1f else 0f)
    s.setFloatUniform("sky", sky.stars, sky.rain, sky.snow)
    s.setFloatUniform("px", density)
    for (i in 0..3) s.setColorUniform("c$i", engine.color(i).toArgb())
    s.setColorUniform("ground", engine.color(4).toArgb())
    drawRect(ShaderBrush(s))
}

/** Before Android 13: the same lights as soft circles, drifting. */
private fun DrawScope.drawLights(engine: AuroraEngine) {
    drawRect(engine.color(4))
    val t = engine.time * 0.09f
    val r = max(size.width, size.height) * 0.62f
    val at = listOf(
        Offset(0.18f + 0.10f * sin(t * 1.7f), 0.20f + 0.12f * cos(t * 1.3f)),
        Offset(0.82f + 0.09f * cos(t * 1.1f), 0.16f + 0.10f * sin(t * 1.9f)),
        Offset(0.74f + 0.12f * sin(t * 0.9f), 0.88f + 0.08f * cos(t * 1.5f)),
        Offset(0.22f + 0.11f * cos(t * 1.4f), 0.92f + 0.09f * sin(t)),
    )
    at.forEachIndexed { i, o ->
        val c = Offset(o.x * size.width, o.y * size.height)
        drawCircle(Brush.radialGradient(listOf(engine.color(i).copy(alpha = 0.95f * engine.bloom), Color.Transparent), c, r), r, c)
    }
}

/**
 * Four lights over a ground, bent by slow noise so no edge is straight, and by night a curtain of
 * northern lights across the top. The dither at the end is fixed to the screen: it hides the banding
 * of dark gradients without giving the video something new to send on every frame.
 */
private const val AURORA = """
uniform float2 res;
uniform float time;
uniform float pulse;
uniform float bloom;
uniform float night;
uniform float3 sky;
uniform float px;
layout(color) uniform half4 c0;
layout(color) uniform half4 c1;
layout(color) uniform half4 c2;
layout(color) uniform half4 c3;
layout(color) uniform half4 ground;

float hash(float2 p) { p = fract(p * float2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(float2 p) {
    float2 i = floor(p); float2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y);
}
float light(float2 q, float2 at, float r) { float d = length(q - at) / r; return exp(-d * d * 2.2); }

half4 main(float2 p) {
    float2 uv = p / res;
    float asp = res.x / res.y;
    float2 q = float2(uv.x * asp, uv.y);
    float t = time * 0.06;
    float2 w = float2(noise(q * 1.25 + float2(t, -t * 0.6)), noise(q * 1.25 + float2(-t * 0.8, t) + 7.3));
    float2 b = q + (w - 0.5) * 0.85;
    float swell = 1.0 + pulse * 0.16;
    float r = 0.86 * swell * mix(0.35, 1.0, bloom);
    float l0 = light(b, float2(asp * (0.16 + 0.09 * sin(t * 1.7)), 0.18 + 0.12 * cos(t * 1.3)), r * 1.05);
    float l1 = light(b, float2(asp * (0.84 + 0.08 * cos(t * 1.1)), 0.12 + 0.10 * sin(t * 1.9)), r);
    float l2 = light(b, float2(asp * (0.76 + 0.10 * sin(t * 0.9)), 0.92 + 0.08 * cos(t * 1.5)), r * 0.95);
    float l3 = light(b, float2(asp * (0.24 + 0.10 * cos(t * 1.4)), 0.96 + 0.08 * sin(t)), r * 0.9);
    half3 col = ground.rgb;
    col = mix(col, c0.rgb, half(l0 * bloom));
    col = mix(col, c1.rgb, half(l1 * bloom * 0.95));
    col = mix(col, c2.rgb, half(l2 * bloom * 0.9));
    col = mix(col, c3.rgb, half(l3 * bloom * 0.9));

    if (night > 0.5) {
        float n = noise(float2(q.x * 1.7 + t * 2.0, t * 1.4));
        float y = 0.12 + 0.20 * n + 0.05 * sin(q.x * 3.0 + t * 3.0);
        float rays = 0.55 + 0.45 * noise(float2(q.x * 15.0 + t * 5.0, uv.y * 1.6 - t));
        float d = uv.y - y;
        float curtain = (d > 0.0 ? exp(-d * 5.5) : exp(d * 26.0)) * rays * (0.30 + 0.35 * pulse) * bloom;
        col += mix(c1.rgb, c0.rgb, half(uv.x)) * half(curtain) * 1.5;
        if (sky.x > 0.0) {
            float2 g = p / (26.0 * px); float2 id = floor(g); float h = hash(id);
            float2 c = float2(hash(id + 3.1), hash(id + 8.7)) * 0.7 + 0.15;
            float s = smoothstep(0.055, 0.0, length(fract(g) - c)) * step(0.80, h);
            col += half3(s * (0.35 + 0.35 * sin(time * (0.5 + h) + h * 40.0)) * sky.x * (1.0 - uv.y * 0.8));
        }
    }
    if (sky.y > 0.0) {
        float2 g = float2(p.x + p.y * 0.12, p.y) / px;
        float lane = floor(g.x / 9.0); float h = hash(float2(lane, 4.0));
        float fall = fract(g.y / (150.0 + 90.0 * h) - time * (0.9 + 0.5 * h) + h * 9.0);
        float s = smoothstep(0.86, 1.0, fall) * smoothstep(0.5, 0.0, abs(fract(g.x / 9.0) - 0.5) * 2.2) * step(0.62, h);
        col += half3(s * 0.13 * sky.y) * (night > 0.5 ? 1.0 : -0.8);
    }
    if (sky.z > 0.0) {
        for (int k = 0; k < 2; k++) {
            float z = 20.0 + 14.0 * float(k);
            float2 g = p / (z * px) + float2(sin(time * 0.35 + float(k)) * 0.6, -time * (0.42 - 0.12 * float(k)));
            float2 id = floor(g); float h = hash(id + float(k) * 17.0);
            float2 c = float2(hash(id + 1.7), hash(id + 5.3)) * 0.6 + 0.2;
            col += half3(smoothstep(0.13, 0.02, length(fract(g) - c)) * step(0.72, h) * 0.30 * sky.z) * (night > 0.5 ? 1.0 : -0.35);
        }
    }
    float2 v = uv - 0.5;
    if (night > 0.5) col *= half(1.0 - dot(v, v) * 0.55);
    col += half((hash(floor(p)) - 0.5) / 170.0);
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""
