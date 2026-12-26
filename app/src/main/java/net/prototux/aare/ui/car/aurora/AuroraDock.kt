// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.BatteryGauge
import net.prototux.aare.ui.car.RailWidget
import net.prototux.aare.ui.car.canOpenBeside
import net.prototux.aare.ui.car.canPickDashLayout
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.guiding
import net.prototux.aare.ui.car.mediaProgress
import net.prototux.aare.ui.car.openLayoutPicker
import net.prototux.aare.ui.car.rememberPhoneStatus
import net.prototux.aare.ui.car.resolveRailApps
import net.prototux.aare.ui.car.rotaryArea
import net.prototux.aare.ui.car.weatherIcon
import net.prototux.aare.ui.theme.LocalCarDimens
import net.prototux.aare.ui.theme.LocalCarTheme

/**
 * The dock: a capsule of glass by the driver with the time, what is running and the way home. The
 * light under the current app runs from one to the next like a drop, the music's button is the
 * album with its progress round it, and the map's shows the next turn while one is coming.
 *
 * [spill]: the app beside it fills its pane, and its colours run over into the dock.
 */
@Composable
internal fun AuroraDock(state: CarUiState, actions: CarActions, deck: DeckState, scene: GlassScene, side: DockSide, area: DpSize, spill: Boolean) {
    val horizontal = side == DockSide.BOTTOM
    val compact = area.height < 560.dp
    val size = dockSize(compact)
    val night = isNightScheme()
    val shape = RoundedCornerShape(if (compact) 32.dp else 36.dp)
    val density = LocalDensity.current
    // Where the stage begins, for the spill's mirror.
    val mirror = with(density) {
        when (side) {
            DockSide.START -> (size + DOCK_MARGIN * 2).toPx()
            DockSide.END -> (area.width - size - DOCK_MARGIN * 2).toPx()
            DockSide.BOTTOM -> Float.NaN
        }
    }

    val nav = state.app(state.activeNavAppId)
    val media = state.app(state.nowPlaying?.appId ?: state.activeMediaAppId)
    val phone = state.apps.firstOrNull { it.kind == CarAppKind.PHONE }
    val settings = state.apps.firstOrNull { it.kind == CarAppKind.SETTINGS }
    val current = (state.screen as? CarScreen.App)?.appId
    val chosen = resolveRailApps(state.railApps, state.apps, LocalContext.current.packageName)
    // What fits between the clock and the two buttons that are always there, a full touch target each.
    val touch = LocalCarDimens.current.touchTarget.coerceAtMost(size)
    val room = if (horizontal) area.width - 300.dp else area.height - (if (compact) 78.dp else 118.dp) - touch * 2
    val fits = (room / touch).toInt().coerceAtLeast(1)
    val fixed = listOfNotNull(nav, media, phone)
    val recent = state.recentAppIds.mapNotNull(state::app).filter { it !in fixed && it != settings }
    val shown: List<Pair<String, CarAppEntry?>> = if (chosen.isNotEmpty()) chosen.take(fits).map { it.id to it }
        else (listOf(NAV to nav, MEDIA to media) + listOfNotNull(phone?.let { it.id to it }) + (recent + listOfNotNull(settings)).distinct().map { it.id to it }).take(fits)

    fun beside(app: CarAppEntry?): (() -> Unit)? =
        if (app == null || current == null || app.id == current || !state.splitScreenSetting || !canOpenBeside(app.kind)) null else ({ actions.openBeside(app) })

    val centers = remember { mutableStateMapOf<String, Offset>() }
    var self by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val selected = shown.firstOrNull { (_, a) -> a != null && a.id == current }?.first ?: if (state.screen == CarScreen.Launcher) MENU else null
    fun at(id: String) = Modifier.onGloballyPositioned { c ->
        self?.takeIf { it.isAttached }?.let { centers[id] = it.localPositionOf(c, Offset(c.size.width / 2f, c.size.height / 2f)) }
    }
    val drop = rememberDrop(selected?.let { centers[it] })
    val glow = MaterialTheme.colorScheme.primary

    val apps: @Composable () -> Unit = {
        shown.forEach { (id, app) ->
            DockItem(at(id), touch, app?.label.orEmpty(), beside(app), onClick = { app?.let(actions::openApp) ?: actions.openLauncher() }) {
                when {
                    app == null -> Icon(if (id == NAV) Icons.Rounded.Map else Icons.Rounded.MusicNote, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    app.id == media?.id && state.nowPlaying != null -> AlbumButton(state)
                    app.id == nav?.id && state.guiding() -> TurnButton(state, app)
                    else -> DockIcon(app, if (compact) 46.dp else 50.dp)
                }
            }
        }
    }
    val menu: @Composable () -> Unit = {
        val home = state.screen != CarScreen.Dashboard
        val pick = if (state.canPickDashLayout()) ({ state.openLayoutPicker(actions) }) else null
        DockItem(at(MENU), touch, stringResource(if (home) R.string.dash_menu_home else R.string.dash_menu_apps), pick, onClick = { if (home) actions.goHome() else actions.openLauncher() }) {
            AnimatedContent(home, transitionSpec = { (scaleIn(Motion.bounce(), 0.4f) + fadeIn(tween(120))) togetherWith (scaleOut(tween(120), 0.4f) + fadeOut(tween(100))) }, label = "menu") {
                Icon(if (it) Icons.Rounded.Home else Icons.Rounded.Apps, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
    val orb: @Composable () -> Unit = {
        DockItem(Modifier, touch, stringResource(if (state.voiceButtonIsStop) R.string.assistant_stop else R.string.assistant_mic_label), null, onClick = actions::assistant) {
            VoiceOrb(state.listening, state.voiceButtonIsStop, if (compact) 54.dp else 58.dp)
        }
    }
    val face: @Composable () -> Unit = { DockFace(state, compact, horizontal) { deck.show() } }

    val pane = Modifier
        .padding(DOCK_MARGIN)
        .let { if (horizontal) it.fillMaxWidth().height(size) else it.width(size).fillMaxHeight() }
        .clip(shape)
        .glass(scene, LocalGlassLight.current, shape, if (spill) GlassTint.of(night, over = true).copy(blur = 44.dp) else GlassTint.of(night, over = false), mirror = if (spill) mirror else Float.NaN)
        .onGloballyPositioned { self = it }
        .drawBehind {
            val p = drop.pos.value
            val a = drop.alpha.value
            if (a <= 0f) return@drawBehind
            // Pulled long by its own speed, and as much thinner.
            val v = drop.pos.velocity
            val pull = (sqrt(v.x * v.x + v.y * v.y) / (9_000f * density.density)).coerceIn(0f, 0.55f)
            val side0 = 62.dp.toPx()
            val along = side0 * (1f + pull)
            val across = side0 * (1f - pull * 0.55f)
            val s = if (abs(v.y) >= abs(v.x)) Size(across, along) else Size(along, across)
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.30f * a), Color.Transparent), p, side0 * 1.15f), side0 * 1.15f, p)
            drawRoundRect(glow.copy(alpha = 0.26f * a), p - Offset(s.width / 2, s.height / 2), s, CornerRadius(minOf(s.width, s.height) * 0.36f))
        }
        .rotaryArea()
    if (horizontal) Row(pane.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (state.driverOnRight) face() else { orb(); menu() }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { apps() }
        if (state.driverOnRight) { menu(); orb() } else face()
    } else Column(pane.padding(vertical = if (compact) 6.dp else 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        face()
        Column(Modifier.weight(1f), verticalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) { apps() }
        menu()
        orb()
    }
}

private const val NAV = "·nav"
private const val MEDIA = "·media"
private const val MENU = "·menu"

/** The light under the selected app: [pos] runs to its place on a spring, [alpha] is 0 with nothing selected. */
private class Drop(val pos: Animatable<Offset, *>, val alpha: Animatable<Float, *>)

@Composable
private fun rememberDrop(target: Offset?): Drop {
    val drop = remember { Drop(Animatable(target ?: Offset.Zero, Offset.VectorConverter), Animatable(if (target == null) 0f else 1f)) }
    val calm = LocalCalm.current
    LaunchedEffect(target) {
        if (target == null) { drop.alpha.animateTo(0f, tween(220)); return@LaunchedEffect }
        // From nowhere it comes up in place; from another app it runs over.
        if (drop.alpha.value < 0.05f || calm) @Suppress("UNCHECKED_CAST") (drop.pos as Animatable<Offset, androidx.compose.animation.core.AnimationVector2D>).snapTo(target)
        else coroutineScope {
            launch { drop.alpha.animateTo(1f, tween(160)) }
            drop.pos.animateTo(target, spring(dampingRatio = 0.62f, stiffness = 300f))
        }
        drop.alpha.animateTo(1f, tween(200))
    }
    return drop
}

@Composable
private fun DockItem(modifier: Modifier, touch: Dp, label: String, onLong: (() -> Unit)?, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.size(touch).bouncy(0.10f).clip(shape).carClickable(shape, onLongClick = onLong, onLongClickLabel = stringResource(R.string.car_split_open_beside), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An app's icon as the dock and the app grid show it: one shape for all, with a little light on its top edge. */
@Composable
internal fun DockIcon(app: CarAppEntry, size: Dp, modifier: Modifier = Modifier) {
    val shape = LocalCarTheme.current.appIcon
    val base = modifier.size(size).clip(shape).drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.18f), 0.35f to Color.Transparent), blendMode = BlendMode.SrcAtop)
    }
    if (app.icon != null) Image(remember(app.icon) { app.icon.asImageBitmap() }, app.label, base, contentScale = ContentScale.Crop)
    else Box(base.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)))), contentAlignment = Alignment.Center) {
        val glyph = builtInGlyph(app.kind)
        if (glyph != null) Icon(glyph, app.label, Modifier.size(size * 0.56f), tint = MaterialTheme.colorScheme.onSurface)
        else Text(app.label.take(1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun builtInGlyph(kind: CarAppKind): ImageVector? = when (kind) {
    CarAppKind.PHONE -> Icons.Rounded.Call
    CarAppKind.SETTINGS -> Icons.Rounded.Settings
    CarAppKind.NAVIGATION -> Icons.Rounded.Map
    CarAppKind.MEDIA -> Icons.Rounded.MusicNote
    else -> null
}

/** The time, and under it what the driver chose to see of the phone and the weather. A tap opens the control deck. */
@Composable
private fun DockFace(state: CarUiState, compact: Boolean, horizontal: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val time by produceState(clockText(context)) { while (true) { delay(1_000 - System.currentTimeMillis() % 1_000 + 5); value = clockText(context) } }
    val phone = rememberPhoneStatus()
    val fg = MaterialTheme.colorScheme.onSurface
    val weather = state.weather?.takeIf { state.weatherInBar && RailWidget.WEATHER in state.railWidgets }
    val battery = phone?.takeIf { RailWidget.BATTERY in state.railWidgets && state.chrome.battery }
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.let { if (horizontal) it.padding(horizontal = 6.dp) else it.fillMaxWidth().padding(horizontal = 4.dp) }.bouncy(0.08f).clip(shape)
            .carClickable(shape, onClick = onClick).padding(vertical = if (compact) 6.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp),
    ) {
        // Without the time (the car shows its own, or the driver took it off) there is still a way to the deck.
        if (!state.chrome.clock || RailWidget.CLOCK !in state.railWidgets)
            Icon(Icons.Rounded.Tune, stringResource(R.string.aurora_deck), Modifier.size(30.dp), tint = fg)
        else
            RollingText(time, MaterialTheme.typography.titleLarge.copy(fontSize = if (time.length > 4) 25.sp else 28.sp, lineHeight = 30.sp), fg)
        // The two take turns where there is no room for both.
        val both = !compact && !horizontal
        if (weather != null && battery != null && !both) {
            val first by produceState(true) { while (true) { delay(7_000); value = !value } }
            Crossfade(first, animationSpec = tween(500), label = "face") { if (it) FaceWeather(weather, fg) else FaceBattery(battery, fg) }
        } else {
            weather?.let { FaceWeather(it, fg) }
            battery?.let { FaceBattery(it, fg) }
        }
    }
}

@Composable
private fun FaceWeather(w: net.prototux.aare.car.Weather, fg: Color) = Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(weatherIcon(w), null, Modifier.size(17.dp), tint = fg.copy(alpha = 0.85f))
    Spacer(Modifier.width(4.dp))
    Text("${w.temperature}°", style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.85f), maxLines = 1)
}

@Composable
private fun FaceBattery(p: net.prototux.aare.ui.car.PhoneStatusInfo, fg: Color) = Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
    BatteryGauge(p.battery, p.charging, if (p.charging) MaterialTheme.colorScheme.primary else fg.copy(alpha = 0.85f), fg.copy(alpha = 0.3f))
    Spacer(Modifier.width(4.dp))
    Text("${p.battery}", style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.85f), maxLines = 1)
}

internal fun clockText(context: android.content.Context): String = android.text.format.DateFormat.format(
    if (android.text.format.DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", System.currentTimeMillis()).toString()

/** The song's time now, refreshed every [everyMs] while it plays. */
@Composable
internal fun songProgress(state: CarUiState, everyMs: Long = 1_000): Float {
    val np = state.nowPlaying ?: return 0f
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(np.playing, np.updatedAtMs) {
        now = android.os.SystemClock.elapsedRealtime()
        while (np.playing) { delay(everyMs); now = android.os.SystemClock.elapsedRealtime() }
    }
    return if (np.durationMs > 0) mediaProgress(np.positionMs, np.durationMs, np.playing, np.updatedAtMs, now) else 0f
}

/** The music's button: its cover in a ring that fills as the song goes. */
@Composable
private fun AlbumButton(state: CarUiState) {
    val np = state.nowPlaying ?: return
    val p by animateFloatAsState(songProgress(state), tween(900), label = "ring")
    val scale by animateFloatAsState(if (np.playing) 1f else 0.86f, Motion.bounce(), label = "album")
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 3.5.dp.toPx()
            val s = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), s, style = Stroke(w))
            drawArc(color, -90f, 360f * p, false, Offset(w / 2, w / 2), s, style = Stroke(w, cap = StrokeCap.Round))
        }
        Crossfade(np.art, animationSpec = tween(500), label = "art") { art ->
            val m = Modifier.size(43.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            if (art != null) Image(remember(art) { art.asImageBitmap() }, null, m, contentScale = ContentScale.Crop)
            else Box(m.background(color.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

/** The map's button while it guides: the next turn and how far, readable at a glance from any screen. */
@Composable
private fun TurnButton(state: CarUiState, app: CarAppEntry) {
    val turn = rememberTurn(state)
    if (turn == null) { DockIcon(app, 48.dp); return }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TurnArrow(turn, 34.dp, MaterialTheme.colorScheme.primary)
        turn.distance?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1) }
    }
}

/** The voice button: a drop of the backdrop's own light, that wakes up and swirls while it listens. */
@Composable
internal fun VoiceOrb(listening: Boolean, stop: Boolean, size: Dp) {
    val aurora = LocalAurora.current
    val awake by animateFloatAsState(if (listening) 1f else 0f, tween(500), label = "orb")
    var time by remember { mutableFloatStateOf(3f) }
    LaunchedEffect(listening) {
        if (!listening) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { time += (it - last) / 1e9f; last = it }
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(ORB) else null }
    val accent = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    Box(Modifier.size(size).graphicsLayer { val s = 1f + 0.10f * awake; scaleX = s; scaleY = s }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            val c = List(3) { i -> if (stop) error else aurora?.palette?.glow(i) ?: accent }
            if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                shader.setFloatUniform("res", this.size.width, this.size.height)
                shader.setFloatUniform("time", time)
                shader.setFloatUniform("awake", awake)
                for (i in 0..2) shader.setColorUniform("c$i", c[i].toArgb())
                drawCircle(ShaderBrush(shader), r)
            } else drawCircle(Brush.sweepGradient(c + c.first()), r)
        }
        Icon(if (stop) Icons.Rounded.Stop else Icons.Rounded.Mic, null, Modifier.size(size * 0.48f), tint = Color.White)
    }
}

private const val ORB = """
uniform float2 res;
uniform float time;
uniform float awake;
layout(color) uniform half4 c0;
layout(color) uniform half4 c1;
layout(color) uniform half4 c2;
half4 main(float2 p) {
    float2 q = (p / res - 0.5) * 2.0;
    float d = length(q);
    float t = time * 1.4;
    float2 w = q;
    for (int i = 1; i < 4; i++) {
        float k = float(i);
        w += float2(sin(w.y * 2.1 * k + t * 0.7 + k), cos(w.x * 2.3 * k - t * 0.6 + k * 2.0)) * (0.30 + 0.22 * awake) / k;
    }
    float a = 0.5 + 0.5 * sin(w.x * 2.2 + t * 0.4);
    float b = 0.5 + 0.5 * cos(w.y * 2.6 - t * 0.5);
    half3 col = mix(mix(c0.rgb, c1.rgb, half(a)), c2.rgb, half(b * 0.75));
    col *= half(0.40 + 0.22 * awake + 0.35 * (1.0 - d));
    float rim = smoothstep(0.62, 0.98, d);
    col += half3(rim * 0.22 * max(0.0, -q.y));
    float hi = smoothstep(0.42, 0.0, length(q - float2(-0.28, -0.44)));
    col += half3(hi * 0.24);
    float alpha = smoothstep(1.0, 0.95, d);
    return half4(clamp(col, 0.0, 1.0) * half(alpha), half(alpha));
}
"""

// ---------------------------------------------------------------- the next turn

/** The next turn, from the hosted navigation app's trip or the phone's directions. */
internal class Turn(
    val distance: String?, val road: String?, val summary: String?,
    val icon: androidx.compose.ui.graphics.ImageBitmap?, val tintIcon: Boolean, val vector: ImageVector?,
)

@Composable
internal fun rememberTurn(state: CarUiState): Turn? {
    val trip = state.trip
    val step = trip?.steps?.firstOrNull()
    val phone = state.phoneGuidance
    val context = LocalContext.current
    val hooks = net.prototux.aare.ui.car.LocalDashCardHooks.current
    return remember(trip, phone) {
        if (step != null) {
            val dest = trip.destinationTravelEstimates.firstOrNull()
            Turn(
                distance = trip.stepTravelEstimates.firstOrNull()?.remainingDistance?.let { net.prototux.aare.host.templates.CarFormat.distance(it.displayDistance, it.displayUnit) },
                road = (step.road ?: step.cue ?: trip.currentRoad)?.toString()?.takeIf { it.isNotBlank() },
                summary = listOfNotNull(
                    dest?.arrivalTimeAtDestination?.let { android.text.format.DateFormat.getTimeFormat(context).format(it.timeSinceEpochMillis) },
                    dest?.remainingTimeSeconds?.let(net.prototux.aare.host.templates.CarFormat::duration),
                    dest?.remainingDistance?.let { net.prototux.aare.host.templates.CarFormat.distance(it.displayDistance, it.displayUnit) },
                ).joinToString(" · ").ifEmpty { null },
                icon = step.maneuver?.icon?.let { hooks.icon(it, 192, state.tripPackage) }, tintIcon = false,
                vector = step.maneuver?.type?.let { net.prototux.aare.host.templates.maneuverVector(it) },
            )
        } else if (phone != null) {
            Turn(phone.distance?.display ?: phone.primary.takeIf { it.isNotBlank() }, phone.instruction.ifBlank { phone.secondary }.takeIf { it.isNotBlank() },
                phone.detail.takeIf { it.isNotBlank() }, phone.arrow?.asImageBitmap(), tintIcon = true, vector = null)
        } else null
    }
}

@Composable
internal fun TurnArrow(turn: Turn, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    val m = modifier.size(size)
    when {
        turn.icon != null -> Image(turn.icon, null, m, colorFilter = if (turn.tintIcon) ColorFilter.tint(tint, BlendMode.SrcIn) else null)
        turn.vector != null -> Icon(turn.vector, null, m, tint = tint)
        else -> Icon(Icons.Rounded.Navigation, null, m, tint = tint)
    }
}
