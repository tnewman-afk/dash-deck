// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.RenderEffect as PlatformEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * What a pane of glass looks through: the layer everything behind it is drawn into. The panes read
 * [tick] while they draw, so a new frame behind them (the backdrop moving, a map underneath) is a
 * new frame in them, without recomposing anything.
 */
@Stable
class GlassScene(val layer: GraphicsLayer) {
    internal var origin = Offset.Zero
    var tick by mutableIntStateOf(0)

    /** Whether there is anything to blur (Android 12 and later); else the panes are tinted only. */
    val blurs: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

/** The scene behind the cards (the backdrop alone), or null outside the Aurora look: plain cards then. */
val LocalGlassScene = staticCompositionLocalOf<GlassScene?> { null }

/** Where the light on the glass's edges comes from, in radians. It turns against the car's heading, see AuroraShell. */
@Stable
class GlassLight { var angle by mutableFloatStateOf(-2.2f) }

val LocalGlassLight = staticCompositionLocalOf { GlassLight() }

/** How a pane is tinted, for night and day: [NIGHT] and [DAY], or stronger over a live map or an app. */
data class GlassTint(val top: Color, val bottom: Color, val rim: Color, val blur: Dp, val saturation: Float) {
    companion object {
        val NIGHT = GlassTint(Color(0x1FFFFFFF), Color(0x0FFFFFFF), Color.White, 22.dp, 1.55f)
        val DAY = GlassTint(Color(0x8CFFFFFF), Color(0x66FFFFFF), Color.White, 22.dp, 1.35f)
        /** Over apps, maps and pictures: dark or light enough for text whatever is behind. */
        val NIGHT_OVER = GlassTint(Color(0xA6121622), Color(0xB80B0E17), Color.White, 30.dp, 1.7f)
        val DAY_OVER = GlassTint(Color(0xCCFFFFFF), Color(0xC4F3F5FA), Color.White, 30.dp, 1.5f)
        fun of(night: Boolean, over: Boolean) = if (night) (if (over) NIGHT_OVER else NIGHT) else (if (over) DAY_OVER else DAY)
    }
}

/** Draws this into [scene]'s layer and shows it: what the glass above is blurred from. */
fun Modifier.glassSource(scene: GlassScene): Modifier = this
    .onPlaced { scene.origin = it.positionInRoot() }
    .drawWithContent {
        scene.layer.record { this@drawWithContent.drawContent() }
        drawLayer(scene.layer)
    }

/**
 * A pane of glass: what's behind it blurred, bent at the edges like a lens and lit along the rim
 * (Android 13 and later), then [tint]ed. [mirror]: the pane sits beside the scene's content rather
 * than over it, and takes on its colours as if they spilled over: the scene is mirrored at this x
 * (in the root's pixels).
 */
fun Modifier.glass(scene: GlassScene, light: GlassLight, shape: Shape, tint: GlassTint, lens: Dp = 14.dp, mirror: Float = Float.NaN): Modifier =
    this then GlassElement(scene, light, shape, tint, lens, mirror)

private data class GlassElement(
    val scene: GlassScene, val light: GlassLight, val shape: Shape, val tint: GlassTint, val lens: Dp, val mirror: Float,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(scene, light, shape, tint, lens, mirror)
    override fun update(node: GlassNode) {
        node.scene = scene; node.light = light; node.shape = shape; node.tint = tint; node.lens = lens; node.mirror = mirror
        node.effectFor = null
        node.invalidateDraw()
    }
}

private class GlassNode(
    var scene: GlassScene, var light: GlassLight, var shape: Shape, var tint: GlassTint, var lens: Dp, var mirror: Float,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private var at = Offset.Zero
    private val path = Path()
    private var lensShader: Any? = null

    /** What the current effect was made for: size, corner and the light's step. A new effect is only made when they change. */
    var effectFor: Any? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val p = coordinates.positionInRoot()
        if (p != at) { at = p; invalidateDraw() }
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        effectFor = null
    }

    override fun ContentDrawScope.draw() {
        if (size.minDimension < 1f) { drawContent(); return }
        val outline = shape.createOutline(size, layoutDirection, this)
        val corner = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius ?: CornerRadius.Zero
        path.rewind()
        when (outline) {
            is Outline.Rounded -> path.addRoundRect(outline.roundRect)
            is Outline.Rectangle -> path.addRect(outline.rect)
            is Outline.Generic -> path.addPath(outline.path)
        }
        clipPath(path) {
            if (scene.blurs) {
                @Suppress("UNUSED_EXPRESSION") scene.tick
                val l = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
                val step = Math.round(light.angle / LIGHT_STEP)
                val key = listOf(size, corner.x, step, tint, lens)
                if (key != effectFor) {
                    effectFor = key
                    l.renderEffect = effect(size, corner.x, step * LIGHT_STEP, density)
                }
                val shift = scene.origin - at
                l.record(size = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))) {
                    if (mirror.isNaN()) translate(shift.x, shift.y) { drawLayer(scene.layer) }
                    else scale(-1f, 1f, pivot = Offset(mirror - at.x, 0f)) { translate(shift.x, shift.y) { drawLayer(scene.layer) } }
                }
                drawLayer(l)
            }
            drawRect(Brush.verticalGradient(listOf(tint.top, tint.bottom)))
        }
        drawContent()
        // A pane as big as the screen has no edge to light.
        if (outline is Outline.Rectangle) return
        // The rim: the lens shader lights it itself from Android 13 on, this is the soft line everywhere.
        val a = light.angle
        val c = Offset(size.width / 2, size.height / 2)
        val reach = Offset(cos(a) * size.width / 2, sin(a) * size.height / 2)
        val line = if (scene.blurs && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 0.7f else 1f
        drawOutline(
            outline,
            Brush.linearGradient(
                0f to tint.rim.copy(alpha = 0.42f * line), 0.35f to tint.rim.copy(alpha = 0.07f), 0.7f to tint.rim.copy(alpha = 0.04f), 1f to tint.rim.copy(alpha = 0.20f * line),
                start = c + reach, end = c - reach,
            ),
            style = Stroke(1.5.dp.toPx().coerceAtLeast(1.5f)),
        )
    }

    private fun effect(size: Size, corner: Float, angle: Float, density: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val r = (tint.blur.value * density).coerceAtLeast(1f)
        val blur = PlatformEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return blur.asComposeRenderEffect()
        return lensEffect(blur, size, corner, angle, density).asComposeRenderEffect()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun lensEffect(blur: PlatformEffect, size: Size, corner: Float, angle: Float, density: Float): PlatformEffect {
        val s = (lensShader as? RuntimeShader) ?: RuntimeShader(LENS).also { lensShader = it }
        s.setFloatUniform("size", size.width, size.height)
        s.setFloatUniform("radius", corner.coerceAtMost(size.minDimension / 2))
        s.setFloatUniform("depth", (lens.value * density).coerceAtMost(size.minDimension / 3).coerceAtLeast(1f))
        s.setFloatUniform("light", cos(angle), sin(angle))
        s.setFloatUniform("sat", tint.saturation)
        s.setFloatUniform("px", density)
        return PlatformEffect.createChainEffect(PlatformEffect.createRuntimeShaderEffect(s, "content"), blur)
    }

    private companion object {
        /** The light moves in steps this big (3°): each is a new effect. */
        const val LIGHT_STEP = 0.0524f

        /** A rounded pane as a lens: straight through the middle, bent inwards near the edge, its colours split a little there. */
        const val LENS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;
uniform float2 light;
uniform float sat;
uniform float px;
float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}
half4 main(float2 p) {
    float2 c = size * 0.5;
    float2 q = p - c;
    float d = box(q, c, radius);
    float2 e = float2(1.0, 0.0);
    float2 n = float2(box(q + e.xy, c, radius) - box(q - e.xy, c, radius), box(q + e.yx, c, radius) - box(q - e.yx, c, radius));
    n = n / max(length(n), 0.0001);
    float edge = clamp(1.0 + d / depth, 0.0, 1.0);
    float bend = edge * edge * edge * depth * 2.1;
    half4 m = content.eval(p - n * bend);
    half r = content.eval(p - n * bend * 1.16).r;
    half b = content.eval(p - n * bend * 0.84).b;
    half3 col = half3(r, m.g, b);
    half l = dot(col, half3(0.2126, 0.7152, 0.0722));
    col = clamp(mix(half3(l), col, half(sat)), 0.0, 1.0);
    float facing = dot(n, light);
    float rim = smoothstep(-2.6 * px, -0.4 * px, d);
    float spec = pow(max(facing, 0.0), 2.5) * 0.55 + pow(max(-facing, 0.0), 4.0) * 0.28;
    col += half3(rim * spec + edge * edge * 0.045);
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""
    }
}
