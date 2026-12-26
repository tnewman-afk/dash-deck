// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import net.prototux.aare.R
import net.prototux.aare.car.CarData
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.usesMiles

/**
 * This drive so far, from the car's speed: how far, how long under way. Kept while the app runs,
 * so a car that drops the link for a moment doesn't start it over; a stop of [BREAK_MS] does.
 */
@Stable
class CruiseLog {
    var meters by mutableDoubleStateOf(0.0)
        private set
    var movingMs by mutableLongStateOf(0L)
        private set
    private var lastAt = 0L
    private var lastMps = 0f

    fun add(mps: Float, atMs: Long) {
        val dt = atMs - lastAt
        if (lastAt != 0L && dt in 1..GAP_MS) {
            // The average of the two readings, over the time between them.
            meters += (mps + lastMps) / 2.0 * dt / 1_000.0
            if (mps > STILL_MPS || lastMps > STILL_MPS) movingMs += dt
        } else if (lastAt != 0L && dt > BREAK_MS) {
            meters = 0.0
            movingMs = 0L
        }
        lastAt = atMs
        lastMps = mps
    }

    /** Metres a second while moving; 0 before the car has. */
    val average: Float get() = if (movingMs < 1_000) 0f else (meters / (movingMs / 1_000.0)).toFloat()

    companion object {
        /** Readings further apart than this don't join: the car wasn't heard in between. */
        const val GAP_MS = 10_000L
        const val BREAK_MS = 30 * 60_000L
        private const val STILL_MPS = 0.5f
        val current = CruiseLog()
    }
}

/** The car's speed in m/s: its own sensor, else its GPS. */
@Composable
internal fun carSpeed(state: CarUiState): Float? {
    val car by CarData.state.collectAsState()
    return car.speed?.value?.metersPerSecond ?: state.gpsSpeed
}

@Composable
internal fun CruiseRecorder(state: CarUiState) {
    val car by CarData.state.collectAsState()
    val speed = car.speed
    LaunchedEffect(speed) { speed?.let { CruiseLog.current.add(it.value.metersPerSecond, it.atMillis) } }
    val gps = state.gpsSpeed
    LaunchedEffect(gps, state.gpsAtMs) { if (speed == null && gps != null) CruiseLog.current.add(gps, state.gpsAtMs) }
}

/** The cruise view: the speed in a ring of light, the heading, and the drive so far. Little on it, all of it big. */
@Composable
internal fun Cruise(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val miles = usesMiles()
    val mps = carSpeed(state)
    val factor = if (miles) 2.23694f else 3.6f
    val car by CarData.state.collectAsState()
    val heading = car.compass?.value?.bearingDeg ?: state.heading
    val log = CruiseLog.current
    val turn = rememberTurn(state)
    BoxWithConstraints(modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
        val portrait = maxHeight > maxWidth
        val dial = if (portrait) minOf(maxWidth, maxHeight * 0.55f) else minOf(maxHeight, maxWidth * 0.52f)
        val left: @Composable () -> Unit = {
            Compass(heading, minOf(dial * 0.36f, 150.dp))
            Fact(headingName(heading), state.altitudeM?.let { if (miles) "${(it * 3.28084f).roundToInt()} ft" else "${it.roundToInt()} m" } ?: stringResource(R.string.aurora_cruise_heading))
        }
        val right: @Composable () -> Unit = {
            Fact("%.1f".format(log.meters / if (miles) 1609.344 else 1000.0) + if (miles) " mi" else " km", stringResource(R.string.aurora_cruise_distance))
            Fact(duration(log.movingMs), stringResource(R.string.aurora_cruise_time))
            Fact("${(log.average * factor).roundToInt()} " + stringResource(if (miles) R.string.dash_speed_mph else R.string.dash_speed_kmh), stringResource(R.string.aurora_cruise_average))
        }
        val middle: @Composable () -> Unit = { Dial(mps?.times(factor), if (miles) 100f else 160f, stringResource(if (miles) R.string.dash_speed_mph else R.string.dash_speed_kmh), dial, turn, state) }
        if (portrait) Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            middle()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { left() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { right() }
        } else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) { left() }
            middle()
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) { right() }
        }
    }
}

@Composable
private fun Fact(value: String, label: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private const val START = 135f
private const val SWEEP = 270f

@Composable
private fun Dial(speed: Float?, full: Float, unit: String, size: Dp, turn: Turn?, state: CarUiState) {
    val shown by animateFloatAsState(speed ?: 0f, spring(dampingRatio = 1f, stiffness = 60f), label = "speed")
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val aurora = LocalAurora.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width * 0.045f
            val inset = w * 1.6f
            val box = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val part = (shown / full).coerceIn(0f, 1f)
            val c = center
            val r = box.width / 2
            drawArc(ink.copy(alpha = 0.12f), START, SWEEP, false, Offset(inset, inset), box, style = Stroke(w, cap = StrokeCap.Round))
            // The light, brightest where the speed is.
            val a = aurora?.palette?.glow(1) ?: accent
            if (part > 0.002f) rotate(START, c) {
                val end = (part * SWEEP / 360f).coerceIn(0.01f, 0.999f)
                val sweep = Brush.sweepGradient(0f to a.copy(alpha = 0.55f), end to accent, 1f to a.copy(alpha = 0.55f), center = c)
                for (i in 3 downTo 1) drawArc(accent.copy(alpha = 0.055f), 0f, part * SWEEP, false, Offset(inset, inset), box, style = Stroke(w * (1f + i * 0.75f), cap = StrokeCap.Round))
                drawArc(sweep, 0f, part * SWEEP, false, Offset(inset, inset), box, style = Stroke(w, cap = StrokeCap.Round))
            }
            // A mark every ten, longer every twenty; those passed are lit.
            val marks = (full / 10).toInt()
            for (i in 0..marks) {
                val ang = (START + SWEEP * i / marks) * PI.toFloat() / 180f
                val long = i % 2 == 0
                val r1 = r - w * 1.5f
                val r0 = r1 - w * (if (long) 0.85f else 0.45f)
                val lit = i.toFloat() / marks <= part
                drawLine(if (lit) accent else ink.copy(alpha = if (long) 0.38f else 0.20f), Offset(c.x + cos(ang) * r0, c.y + sin(ang) * r0), Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
                    this.size.width * (if (long) 0.009f else 0.006f), StrokeCap.Round)
            }
        }
        val big = size.value * 0.30f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (speed == null) Text("–", style = TextStyle(fontSize = big.sp, lineHeight = big.sp, fontWeight = FontWeight.SemiBold), color = ink)
            else RollingText(speed.roundToInt().toString(), TextStyle(fontSize = big.sp, lineHeight = big.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.04f).em), ink)
            Text(unit, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // In the ring's gap: the next turn, else the song.
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = size * 0.035f).widthIn(max = size * 0.56f), contentAlignment = Alignment.Center) {
            AnimatedContent(turn != null, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gap") { guiding ->
                if (guiding && turn != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    TurnArrow(turn, 44.dp, accent)
                    Spacer(Modifier.width(8.dp))
                    Text(turn.distance.orEmpty(), style = MaterialTheme.typography.titleLarge, color = ink, maxLines = 1)
                } else state.nowPlaying?.let { np ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(np.title, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Text(np.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** A compass whose card turns under a fixed mark; still and pale without a heading. */
@Composable
private fun Compass(heading: Float?, size: Dp) {
    // Unwrapped, so that 359° to 1° goes on rather than all the way back.
    val turned = rememberUnwrapped(heading)
    val a by animateFloatAsState(turned, spring(dampingRatio = 0.8f, stiffness = 60f), label = "heading")
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (heading == null) 0.3f else 1f)
    val accent = if (heading == null) ink else MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(size).height(size)) {
        val r = this.size.minDimension / 2
        drawCircle(ink.copy(alpha = ink.alpha * 0.10f), r)
        rotate(-a) {
            for (i in 0 until 36) {
                val ang = (i * 10 - 90) * PI.toFloat() / 180f
                val main = i % 9 == 0
                val from = r * (if (main) 0.70f else 0.84f)
                drawLine(ink.copy(alpha = ink.alpha * (if (main) 0.9f else 0.35f)), Offset(center.x + cos(ang) * from, center.y + sin(ang) * from), Offset(center.x + cos(ang) * r * 0.93f, center.y + sin(ang) * r * 0.93f),
                    r * (if (main) 0.035f else 0.02f), StrokeCap.Round)
            }
            // North.
            val p = androidx.compose.ui.graphics.Path().apply { moveTo(center.x, center.y - r * 0.62f); lineTo(center.x + r * 0.16f, center.y); lineTo(center.x - r * 0.16f, center.y); close() }
            drawPath(p, accent)
            val s = androidx.compose.ui.graphics.Path().apply { moveTo(center.x, center.y + r * 0.62f); lineTo(center.x + r * 0.16f, center.y); lineTo(center.x - r * 0.16f, center.y); close() }
            drawPath(s, ink.copy(alpha = ink.alpha * 0.4f))
        }
        drawCircle(Color.White.copy(alpha = ink.alpha), r * 0.05f)
    }
}

@Composable
private fun rememberUnwrapped(heading: Float?): Float {
    val last = androidx.compose.runtime.remember { floatArrayOf(heading ?: 0f) }
    if (heading != null) {
        val d = ((heading - last[0]) % 360f + 540f) % 360f - 180f
        last[0] += d
    }
    return last[0]
}

/** "N", "NE"… for a bearing in degrees. */
internal fun headingName(deg: Float?): String =
    if (deg == null) "–" else listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((deg % 360f + 360f) % 360f) / 45f).roundToInt() % 8]

private fun duration(ms: Long): String = (ms / 60_000).let { m -> if (m >= 60) "%d:%02d h".format(m / 60, m % 60) else "$m min" }
