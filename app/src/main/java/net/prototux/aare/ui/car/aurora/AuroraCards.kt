// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.util.Calendar
import java.util.Date
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import net.prototux.aare.R
import net.prototux.aare.car.NextEvent
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarFocusVisibility
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.LocalCardOutline
import net.prototux.aare.ui.car.LocalMediaCardBackdrop
import net.prototux.aare.ui.car.carAdjustable
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.mediaProgress
import net.prototux.aare.ui.car.weatherIcon
import net.prototux.aare.ui.theme.LocalCarDimens

// ---------------------------------------------------------------- music

/** What's playing, on its own cover: the picture sharp at the top and frosting over towards the controls. */
@Composable
internal fun MusicCard(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val np = state.nowPlaying
    val media = state.app(np?.appId ?: state.activeMediaAppId)
    GlassCard(modifier, onClick = { media?.let(actions::openApp) ?: actions.openLauncher() }) {
        if (np == null) { QuietMusic(state, media, actions); return@GlassCard }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val low = maxHeight < 210.dp
            val touch = LocalCarDimens.current.touchTarget
            Crossfade(np.art, Modifier.fillMaxSize(), animationSpec = tween(700), label = "cover") { art -> if (art != null) FrostedArt(art, Modifier.sharedArt().clip(MaterialTheme.shapes.large)) }
            // The sound, and darker ground for it to stand on, while something plays.
            val lights = LocalMediaCardBackdrop.current?.takeIf { !low && !state.drivingRestricted }
            val ground by animateFloatAsState(if (lights != null && np.playing) 0.42f else 0f, tween(700), label = "ground")
            Box(Modifier.fillMaxSize().drawWithContent { drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = ground * 0.35f), 0.42f to Color.Black.copy(alpha = ground), 1f to Color.Transparent)) })
            Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, bottom = if (low) 4.dp else 8.dp, top = 16.dp)) {
                if (!low) media?.let { Box(Modifier.zIndex(1f)) { DockIcon(it, 34.dp) } }
                // The sound stands on the song's title, clear of the words and the buttons; a low card has no room for it.
                // It may rise past the app's icon, almost to the card's top.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val rise = minOf(maxHeight + 40.dp, 190.dp)
                    lights?.invoke(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true).height(rise).padding(bottom = 6.dp))
                }
                AnimatedContent(np.title to np.subtitle, transitionSpec = { slideFade() }, label = "song") { (title, artist) ->
                    Column {
                        val shade = if (np.art != null) Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 14f) else null
                        val ink = if (np.art != null) Color.White else MaterialTheme.colorScheme.onSurface
                        Text(title, Modifier.basicMarquee(iterations = if (state.drivingRestricted) 1 else 3), style = MaterialTheme.typography.titleLarge.copy(shadow = shade), color = ink, maxLines = 1)
                        if (artist.isNotBlank()) Text(artist, style = MaterialTheme.typography.titleSmall.copy(shadow = shade, fontWeight = FontWeight.Medium), color = ink.copy(alpha = 0.86f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                val ink = if (np.art != null) Color.White else MaterialTheme.colorScheme.onSurface
                if (np.durationMs > 0) {
                    val p = songProgress(state)
                    WaveBar({ p }, np.playing && !low, ink, ink.copy(alpha = 0.28f), Modifier.fillMaxWidth().padding(top = 6.dp).height(18.dp), stroke = 4.dp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconKey(Icons.Rounded.SkipPrevious, stringResource(R.string.media_action_previous), ink, touch) { actions.mediaPrevious() }
                    PlayKey(np.playing, touch, ink) { actions.mediaPlayPause() }
                    IconKey(Icons.Rounded.SkipNext, stringResource(R.string.media_action_next), ink, touch) { actions.mediaNext() }
                }
            }
        }
    }
}

/** Nothing playing: the player's icon and one tap to start it, and the others beside it. */
@Composable
private fun QuietMusic(state: CarUiState, media: CarAppEntry?, actions: CarActions) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(media?.label ?: stringResource(R.string.media_fallback_label), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.media_nothing_playing), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PlayKey(false, LocalCarDimens.current.touchTarget, MaterialTheme.colorScheme.onSurface) { actions.mediaPlayPause() }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.apps.filter { it.kind == CarAppKind.MEDIA && it.id != media?.id }.take(5).forEach { app ->
                    val shape = RoundedCornerShape(22.dp)
                    Box(Modifier.size(64.dp).bouncy(0.1f).clip(shape).carClickable(shape) { actions.openApp(app) }, contentAlignment = Alignment.Center) { DockIcon(app, 50.dp) }
                }
            }
        }
    }
}

/** A picture filling its place, blurred more and more towards the bottom (Android 12 and later) and darkened for text. */
@Composable
internal fun FrostedArt(art: Bitmap, modifier: Modifier = Modifier, from: Float = 0.30f) {
    val image = remember(art) { art.asImageBitmap() }
    Box(modifier.fillMaxSize()) {
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The mask on a layer of its own, over the blurred picture.
            Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(from to Color.Transparent, (from + 0.30f) to Color.Black, 1f to Color.Black), blendMode = BlendMode.DstIn)
            }) { Image(image, null, Modifier.fillMaxSize().blur(26.dp), contentScale = ContentScale.Crop) }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.10f), from to Color.Transparent, 0.62f to Color.Black.copy(alpha = 0.38f), 1f to Color.Black.copy(alpha = 0.62f))))
    }
}

/** A new song's words slide in from where it comes and the old ones blur away. */
internal fun <T> androidx.compose.animation.AnimatedContentTransitionScope<T>.slideFade() =
    (slideInHorizontally(Motion.settle()) { it / 5 } + fadeIn(tween(260, 60))) togetherWith (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(160))) using SizeTransform(clip = false)

/** Play and pause, turning into each other. */
@Composable
internal fun PlayKey(playing: Boolean, size: Dp, ink: Color, modifier: Modifier = Modifier, filled: Boolean = true, onClick: () -> Unit) {
    // A round button at rest, a rounded square while it plays.
    val corner by animateFloatAsState(if (playing) 34f else 50f, Motion.bounce(), label = "corner")
    val shape = RoundedCornerShape(percent = corner.toInt().coerceIn(20, 50))
    val fill = if (filled) ink else Color.Transparent
    val on = if (!filled) ink else if (ink == Color.White) Color(0xFF10131C) else MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size).bouncy(0.09f).clip(shape).carClickable(shape, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.82f).clip(shape).background(fill), contentAlignment = Alignment.Center) {
            AnimatedContent(playing, transitionSpec = { (scaleIn(Motion.bounce(), 0.4f) + fadeIn(tween(100))) togetherWith (scaleOut(tween(110), 0.4f) + fadeOut(tween(90))) }, label = "play") {
                Icon(if (it) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(R.string.media_action_play_pause), Modifier.size(size * 0.50f), tint = on)
            }
        }
    }
}

@Composable
internal fun IconKey(icon: ImageVector, label: String, ink: Color, size: Dp, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(size).bouncy(0.12f).clip(CircleShape).carClickable(CircleShape, enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(size * 0.5f), tint = if (enabled) ink else ink.copy(alpha = 0.35f))
    }
}

/**
 * How far the song is, as a line that waves while it plays and lies flat when it's paused.
 * [onSeek]: it can be dragged (and stepped with the knob); null: only shown.
 */
@Composable
internal fun WaveBar(
    progress: () -> Float, playing: Boolean, color: Color, track: Color, modifier: Modifier, stroke: Dp = 6.dp,
    onStep: ((Int) -> Unit)? = null, onSeek: ((Float) -> Unit)? = null,
) {
    val calm = LocalCalm.current
    val wave by animateFloatAsState(if (playing && !calm) 1f else 0f, tween(600), label = "wave")
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, calm) {
        if (!playing || calm) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) { delay(38); val t = withFrameNanos { it }; phase = (phase + (t - last) / 1e9f * 1.1f) % 1f; last = t }
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val grow by animateFloatAsState(if (drag != null) 1.6f else 1f, Motion.bounce(), label = "grip")
    val path = remember { Path() }
    val keys = if (onStep != null && CarFocusVisibility.rotary) Modifier.carAdjustable(RoundedCornerShape(16.dp), onStep = onStep) else Modifier
    val touch = if (onSeek == null) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            drag = (down.position.x / size.width).coerceIn(0f, 1f)
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) { c.consume(); break }
                drag = (c.position.x / size.width).coerceIn(0f, 1f)
                c.consume()
            }
            drag?.let(onSeek)
            drag = null
        }
    }
    Canvas(modifier.then(keys).then(touch)) {
        val p = (drag ?: progress()).coerceIn(0f, 1f)
        val w = stroke.toPx()
        val y = size.height / 2
        val at = w / 2 + (size.width - w) * p
        val gap = w * 1.7f
        val length = w * 6.2f
        val amp = w * 0.62f * wave * (if (drag != null) 0.2f else 1f)
        if (at + gap < size.width - w / 2) drawLine(track, Offset(at + gap, y), Offset(size.width - w / 2, y), w, StrokeCap.Round)
        val end = at - gap
        if (end > w / 2) {
            path.rewind()
            var x = w / 2
            path.moveTo(x, y)
            while (x < end) {
                x = minOf(x + 2f, end)
                // Flat at both ends, so the line meets its start and the grip calmly.
                val ease = minOf(1f, (x - w / 2) / length, (end - x) / (length * 0.6f)).coerceAtLeast(0f)
                path.lineTo(x, y + sin((x / length - phase) * 2 * PI).toFloat() * amp * ease)
            }
            drawPath(path, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val h = w * 3.0f * grow
        drawRoundRect(color, Offset(at - w / 2, y - h / 2), Size(w, h), CornerRadius(w / 2))
    }
}

/** The song's place now, between two reports of the player. */
internal fun placeOf(np: net.prototux.aare.ui.car.NowPlaying, now: Long): Float = mediaProgress(np.positionMs, np.durationMs, np.playing, np.updatedAtMs, now)

// ---------------------------------------------------------------- the map

/** The map: a hosted navigation app's own, the next turn from the phone, or a way to start one. */
@Composable
internal fun MapCard(state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, modifier: Modifier) {
    val nav = state.app(state.activeNavAppId)
    val turn = rememberTurn(state)
    val hosted = nav != null && nav.kind != CarAppKind.STANDALONE && state.phoneGuidance == null
    GlassCard(modifier, onClick = if (hosted) null else ({ nav?.let(actions::openApp) ?: actions.openLauncher() })) {
        Box(Modifier.fillMaxSize()) {
            if (hosted) navMap(nav!!, Modifier.fillMaxSize()) else NightCity(Modifier.fillMaxSize(), guiding = turn != null)
            AnimatedContent(turn != null, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) }, label = "guide") { guiding ->
                if (hosted) return@AnimatedContent
                if (guiding && turn != null) Guidance(turn, state) else WhereTo(state, actions)
            }
        }
    }
}

/** The next turn, as big as the card lets it. */
@Composable
private fun Guidance(turn: Turn, state: CarUiState) = BoxWithConstraints(Modifier.fillMaxSize().padding(20.dp)) {
    val arrow = minOf(maxWidth * 0.36f, maxHeight * 0.30f, 150.dp)
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TurnArrow(turn, arrow, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            turn.distance?.let { net.prototux.aare.ui.car.FitText(it, MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface, minSize = 24.sp) }
        }
        turn.road?.let { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.weight(1f))
        turn.summary?.let {
            Text(it, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Nothing guiding: the way in, and where the calendar says the driver has to be next. */
@Composable
private fun WhereTo(state: CarUiState, actions: CarActions) {
    val navApps = state.apps.filter { it.isNavigation }
    val next = state.nextEvents.firstOrNull { it.location.isNotBlank() }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(greeting(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (navApps.isEmpty()) stringResource(R.string.nav_dashboard_no_app_title) else stringResource(R.string.nav_dashboard_where_to),
            style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        if (next != null && navApps.isNotEmpty()) {
            Destination(next, actions)
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            navApps.take(4).forEach { app ->
                val shape = RoundedCornerShape(26.dp)
                Row(Modifier.height(64.dp).bouncy(0.06f).clip(shape).background(MaterialTheme.colorScheme.primaryContainer).carClickable(shape) { actions.openApp(app) }
                    .padding(start = 10.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    DockIcon(app, 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(app.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Destination(event: NextEvent, actions: CarActions) {
    val shape = RoundedCornerShape(26.dp)
    Row(Modifier.fillMaxWidth().height(68.dp).bouncy(0.04f).clip(shape).background(MaterialTheme.colorScheme.primary).carClickable(shape) { actions.navigateTo(event.location) }
        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.NearMe, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onPrimary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(event.location, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(event.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun greeting(): String = stringResource(when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.aurora_good_morning
    in 12..17 -> R.string.aurora_good_afternoon
    // Also in the small hours: "good night" is a goodbye.
    else -> R.string.aurora_good_evening
})

/**
 * A city from above at night (or on paper by day), in the backdrop's colours, with a route lit
 * through it. Not a map of anywhere: what the card has instead of one when no app draws it.
 */
@Composable
internal fun NightCity(modifier: Modifier, guiding: Boolean = false) {
    val aurora = LocalAurora.current
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(CITY) else null }
    if (shader == null || aurora == null) return
    val strength by animateFloatAsState(if (guiding) 0.45f else 1f, tween(600), label = "city")
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") aurora.scene.tick
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@Canvas
        shader.setFloatUniform("res", size.width, size.height)
        shader.setFloatUniform("time", aurora.engine.time)
        shader.setFloatUniform("px", density)
        shader.setFloatUniform("strength", strength)
        shader.setColorUniform("ink", ink.toArgb())
        shader.setColorUniform("accent", accent.toArgb())
        drawRect(ShaderBrush(shader))
    }
}

private const val CITY = """
uniform float2 res;
uniform float time;
uniform float px;
uniform float strength;
layout(color) uniform half4 ink;
layout(color) uniform half4 accent;
float hash(float2 p) { p = fract(p * float2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float line(float d, float w, float aa) { return smoothstep(w + aa, w - aa, abs(d)); }
half4 main(float2 p) {
    float2 uv = p / res;
    float horizon = 0.20;
    float y = uv.y - horizon;
    if (y <= 0.002) return half4(0.0);
    float depth = 0.42 / y;
    float2 w = float2((uv.x - 0.5) * (res.x / res.y) * depth * 1.5, depth * 1.35 + time * 0.045);
    float a = 0.42;
    w = float2(w.x * cos(a) - w.y * sin(a), w.x * sin(a) + w.y * cos(a));
    float aa = depth * 1.7 / res.y * px + 0.004;
    // Streets on a grid whose blocks are not all alike.
    float2 g = w * 1.25;
    float row = floor(g.y);
    g.x += hash(float2(row, 3.0)) * 0.55;
    float2 id = floor(g);
    float2 f = fract(g) - 0.5;
    float street = max(line(abs(f.x) - 0.5, 0.030, aa), line(abs(f.y) - 0.5, 0.030, aa));
    float avenue = max(line(fract(w.x * 0.3125 + 0.2) - 0.5, 0.020, aa * 0.32), line(fract(w.y * 0.3125) - 0.5, 0.020, aa * 0.32));
    float2 lot = floor((f + 0.5) * 3.0);
    float2 lf = fract((f + 0.5) * 3.0) - 0.5;
    float h = hash(id * 7.0 + lot);
    float roof = step(max(abs(lf.x), abs(lf.y)), 0.36) * (0.25 + 0.75 * h) * step(0.18, h);
    float fade = smoothstep(0.0, 0.26, y) * (1.0 - smoothstep(0.55, 0.95, uv.y) * 0.55);
    half4 col = ink * half((street * 0.13 + avenue * 0.22 + roof * 0.055) * fade * strength);
    // The route: along an avenue, bending once, with light running down it.
    float2 q = float2((uv.x - 0.5) * (res.x / res.y) * depth * 1.5, depth * 1.35);
    float bend = 0.55 * smoothstep(1.5, 3.4, q.y) + 0.16 * sin(q.y * 1.7);
    float rd = q.x - bend;
    float core = smoothstep(0.045 + aa, 0.045 - aa * 0.5, abs(rd));
    float halo = exp(-abs(rd) * 7.0);
    float run = pow(0.5 + 0.5 * sin(q.y * 2.6 - time * 1.5), 6.0);
    // Quieter at the bottom, where the card has its buttons.
    float rf = smoothstep(0.02, 0.20, y) * (1.0 - 0.72 * smoothstep(0.55, 0.82, uv.y)) * strength;
    col += accent * half((core * (0.72 + 0.28 * run) + halo * (0.16 + 0.16 * run)) * rf);
    return half4(min(col.rgb, half3(1.0)), min(col.a, 1.0));
}
"""

// ---------------------------------------------------------------- the time

/** The time, the day and the sky, as big as the card. */
@Composable
internal fun NowCard(state: CarUiState, modifier: Modifier) = GlassCard(modifier) {
    val context = LocalContext.current
    val time by produceState(clockText(context)) { while (true) { delay(1_000 - System.currentTimeMillis() % 1_000 + 5); value = clockText(context) } }
    val date = remember(time) { android.text.format.DateFormat.format(android.text.format.DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), "EEEEdMMMM"), Date()).toString() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) {
        val size = minOf(maxWidth.value / 2.7f, maxHeight.value * 0.52f, 150f)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            RollingText(time, TextStyle(fontSize = size.sp, lineHeight = (size * 1.04f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03f * size).sp), MaterialTheme.colorScheme.onSurface)
            Text(date, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Left out whole on a low card, rather than cut.
            state.weather?.takeIf { this@BoxWithConstraints.maxHeight >= 118.dp }?.let { w ->
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(weatherIcon(w), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("${w.temperature}${w.unit}  ${skyName(w.code)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The sky in a word, from a WMO weather code. */
@Composable
internal fun skyName(code: Int): String = stringResource(when (code) {
    0 -> R.string.aurora_sky_clear
    1, 2 -> R.string.aurora_sky_partly
    3 -> R.string.aurora_sky_cloudy
    45, 48 -> R.string.aurora_sky_fog
    in 51..57 -> R.string.aurora_sky_drizzle
    in 61..67, in 80..82 -> R.string.aurora_sky_rain
    in 71..77, 85, 86 -> R.string.aurora_sky_snow
    in 95..99 -> R.string.aurora_sky_storm
    else -> R.string.aurora_sky_cloudy
})

// ---------------------------------------------------------------- the calendar

/** What's next: how long until it, and the way there. */
@Composable
internal fun EventCard(state: CarUiState, actions: CarActions, modifier: Modifier) = GlassCard(modifier) {
    val event = state.nextEvents.firstOrNull() ?: return@GlassCard
    val context = LocalContext.current
    val minutes by produceState(minutesTo(event), event) { while (true) { value = minutesTo(event); delay(20_000) } }
    val at = remember(event) { android.text.format.DateFormat.getTimeFormat(context).format(Date(event.startMs)) }
    val soon = !event.allDay && minutes in 0..90
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Event, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(when { event.allDay -> stringResource(R.string.aurora_event_all_day); soon -> stringResource(R.string.aurora_event_in, minutes); else -> at },
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
        Text(event.title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (event.location.isNotBlank()) {
            val shape = CircleShape
            Row(Modifier.padding(top = 8.dp).height(56.dp).bouncy(0.05f).clip(shape).background(MaterialTheme.colorScheme.primaryContainer)
                .carClickable(shape) { actions.navigateTo(event.location) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NearMe, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(event.location, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun minutesTo(e: NextEvent): Int = ((e.startMs - System.currentTimeMillis() + 59_999) / 60_000).toInt()
