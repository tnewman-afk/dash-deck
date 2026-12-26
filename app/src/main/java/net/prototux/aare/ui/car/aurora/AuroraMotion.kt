// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** How things move in the Aurora look: springs, so anything can be interrupted and still lands softly. */
internal object Motion {
    /** Panels and cards: quick, with the least bit of give. */
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.82f, stiffness = 320f)
    /** Small things that may bounce: icons, dots, the dock's light. */
    fun <T> bounce(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.58f, stiffness = 380f)
    /** Whole screens. */
    fun <T> screen(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 260f)
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/** Less movement (a setting): things fade rather than fly. */
internal val LocalCalm = compositionLocalOf { false }

/**
 * What a press looks like on every control under the Aurora look, without the controls knowing:
 * the content sinks a little and a light comes up, then it springs back.
 */
internal object AuroraIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 7

    private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val press = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collectLatest {
                    when (it) {
                        is PressInteraction.Press -> press.animateTo(1f, tween(90))
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            // A quick tap is over before the press shows: show some of it anyway.
                            if (press.value < 0.6f) press.animateTo(0.6f, tween(50))
                            press.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 420f))
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val p = press.value
            if (p == 0f) { drawContent(); return }
            scale(1f - 0.07f * p) { this@draw.drawContent() }
            if (p > 0f) drawRect(Color.White, alpha = (0.10f * p).coerceIn(0f, 1f))
        }
    }
}

/** The whole element (its glass and all) sinks under the finger and springs back. Watches the touch, takes nothing. */
internal fun Modifier.bouncy(by: Float = 0.045f): Modifier = composed {
    val s = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    pointerInput(by) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            scope.launch { s.animateTo(1f - by, tween(110)) }
            do { val e = awaitPointerEvent(PointerEventPass.Final) } while (e.changes.any { it.pressed })
            scope.launch { s.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 480f)) }
        }
    }.graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** Rises into place when it first shows (and again whenever [again] changes), the [index]th a moment after the one before. */
internal fun Modifier.riseIn(index: Int, again: Any? = Unit, by: Float = 46f): Modifier = composed {
    val calm = LocalCalm.current
    val p = remember(again) { Animatable(0f) }
    LaunchedEffect(again) {
        delay(40L * index)
        p.animateTo(1f, if (calm) tween(200) else spring(dampingRatio = 0.74f, stiffness = 230f))
    }
    graphicsLayer {
        val v = p.value
        alpha = (v * 1.6f).coerceIn(0f, 1f)
        if (!calm) {
            translationY = (1f - v) * by * density
            val s = 0.93f + 0.07f * v
            scaleX = s; scaleY = s
        }
    }
}

/** Text whose changed characters roll, like an odometer: a clock, a speed. Digits are set in one width so nothing shifts. */
@Composable
internal fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val tabular = remember(style) { style.copy(fontFeatureSettings = "tnum") }
    if (LocalCalm.current) { Text(text, modifier, style = tabular, color = color, maxLines = 1, softWrap = false); return }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { i, ch ->
            // Counted from the end: 9:59 to 10:00 grows on the left.
            key(text.length - i) {
                AnimatedContent(
                    ch,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(spring(0.75f, 260f)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(spring(0.9f, 320f)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(120))) using SizeTransform(clip = false)
                    },
                    label = "roll",
                ) { c -> Text(c.toString(), style = tabular, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible) }
            }
        }
    }
}

/** An [Animatable] that starts at [from] and goes to [to] once. */
@Composable
internal fun rememberOnce(from: Float, to: Float, spec: AnimationSpec<Float>, delayMs: Long = 0): Animatable<Float, *> {
    val a = remember { Animatable(from) }
    LaunchedEffect(Unit) { delay(delayMs); a.animateTo(to, spec) }
    return a
}
