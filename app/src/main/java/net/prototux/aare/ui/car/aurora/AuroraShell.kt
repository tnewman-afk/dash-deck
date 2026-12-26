// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import net.prototux.aare.R
import net.prototux.aare.car.CarData
import net.prototux.aare.ui.car.CallOverlay
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarFocusVisibility
import net.prototux.aare.ui.car.CarNotice
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.DashLayoutPicker
import net.prototux.aare.ui.car.Dashboard
import net.prototux.aare.ui.car.HiddenBar
import net.prototux.aare.ui.car.RotaryAreas
import net.prototux.aare.ui.car.RoundIcon
import net.prototux.aare.ui.car.SplitPane
import net.prototux.aare.ui.car.barButtonDefaultX
import net.prototux.aare.ui.car.barHideable
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.headUnitKey
import net.prototux.aare.ui.car.rotaryArea
import net.prototux.aare.ui.car.rotaryWrap
import net.prototux.aare.ui.theme.AuroraTheme
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemeSpec
import net.prototux.aare.ui.theme.LocalCarDimens
import net.prototux.aare.ui.theme.OverMap

/** Where the dock is. */
internal enum class DockSide { START, END, BOTTOM }

/**
 * The Aurora look: a living backdrop, a floating glass dock, and one stage the screens move across.
 *
 * Three layers, back to front. The backdrop is drawn into a scene of its own, which the cards on
 * the stage are glass over. Backdrop and stage together make a second scene, for what floats over
 * both: the dock, banners, calls and the control deck. Nothing here recomposes to move: the
 * backdrop, the glass and the transitions are all drawing.
 */
@Composable
internal fun AuroraShell(
    state: CarUiState,
    actions: CarActions,
    appContent: @Composable (CarAppEntry, Modifier) -> Unit,
    navMap: @Composable (CarAppEntry, Modifier) -> Unit,
    overlay: @Composable (Modifier) -> Unit,
    /** Insets the UI into the head unit's visible area; the backdrop runs on under it. */
    modifier: Modifier,
) {
    val context = LocalContext.current
    // Read again for each car screen: a restored backup may have changed the settings.
    val look = remember(context) { AuroraLook.of(context).also(AuroraLook::reload) }
    val engine = remember { AuroraEngine() }
    val backLayer = rememberGraphicsLayer()
    val overLayer = rememberGraphicsLayer()
    val back = remember(backLayer) { GlassScene(backLayer) }
    val over = remember(overLayer) { GlassScene(overLayer) }
    val light = remember { GlassLight() }

    val palette = rememberPalette(state, look)
    LaunchedEffect(palette, state.night) { engine.crossTo(palette.backdrop(state.night)) { back.tick++ } }
    val sky = remember(state.weather) { AuroraSky.of(state.weather) }
    val screen = state.screen
    val deck = remember { DeckState() }
    AuroraClock(engine, back, fps = pace(look, state, deck.open), speed = if (state.drivingRestricted) 0.5f else 1f)
    FollowHeading(state, light)

    // The welcome plays once for each time the car screen comes up.
    var welcoming by remember { mutableStateOf(look.welcome && !look.calm) }
    /** The greeting is still on screen: it leaves over the home already rising. */
    var greeted by remember { mutableStateOf(!welcoming) }
    /** Counts what makes the home's cards rise again: the welcome's end. */
    var rises by remember { mutableIntStateOf(0) }
    var touchedAt by remember { mutableStateOf(TransformOrigin.Center) }
    var rootSize by remember { mutableStateOf(IntSize(1, 1)) }

    CarTheme(night = state.night, theme = rememberTinted(state.theme, palette)) {
        CompositionLocalProvider(
            LocalGlassScene provides back,
            LocalGlassLight provides light,
            LocalIndication provides AuroraIndication,
            LocalCalm provides look.calm,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            BoxWithConstraints(
                Modifier.fillMaxSize().onSizeChanged { rootSize = it }.rotaryWrap()
                    // Where the finger went down last: what opens next grows out of there.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDown() }?.let {
                                touchedAt = TransformOrigin((it.position.x / rootSize.width).coerceIn(0f, 1f), (it.position.y / rootSize.height).coerceIn(0f, 1f))
                                welcoming = false
                            }
                        }
                    },
            ) {
                val area = DpSize(maxWidth, maxHeight)
                val side = when {
                    maxHeight > maxWidth || state.railBottom -> DockSide.BOTTOM
                    state.railOnRight -> DockSide.END
                    else -> DockSide.START
                }
                val compact = area.height < 560.dp
                val ambient = remember(palette, compact) { AuroraAmbient(engine, back, palette, look, compact) }
                val dock = dockSize(compact)
                val tucked = state.barHideable
                val inset = if (tucked) PaddingValues(0.dp) else when (side) {
                    DockSide.START -> PaddingValues(start = dock + DOCK_MARGIN)
                    DockSide.END -> PaddingValues(end = dock + DOCK_MARGIN)
                    DockSide.BOTTOM -> PaddingValues(bottom = dock + DOCK_MARGIN)
                }
                CompositionLocalProvider(LocalAurora provides ambient) {
                    Box(Modifier.fillMaxSize().glassSource(over)) {
                        AuroraBackdrop(state, engine, sky, back, Modifier.fillMaxSize().glassSource(back))
                        Box(Modifier.fillMaxSize().then(modifier).deckRecede(deck)) {
                            Stage(state, actions, appContent, navMap, look, touchedAt, rises, hidden = welcoming, Modifier.fillMaxSize().padding(inset))
                        }
                    }
                    CompositionLocalProvider(LocalOverScene provides over) {
                        BoxWithConstraints(Modifier.fillMaxSize().then(modifier)) {
                            // Inside the head unit's margins (or the phone's status bar): what the dock really has.
                            val visible = DpSize(maxWidth, maxHeight)
                            val bar: @Composable () -> Unit = { AuroraDock(state, actions, deck, over, side, visible, spill = !tucked && spills(state)) }
                            if (tucked) HiddenBar(state, actions, visible, barButtonDefaultX(side == DockSide.BOTTOM, side == DockSide.END), dockAlignment(side)) { bar() }
                            else AnimatedVisibility(
                                !welcoming, Modifier.align(dockAlignment(side)),
                                enter = slideInVertically(Motion.settle()) { it / 6 } + fadeIn(tween(300)) + scaleIn(Motion.settle(), 0.86f), exit = fadeOut(tween(150)),
                            ) { bar() }
                            OverMap { DashLayoutPicker(state, actions) }
                            overlay(Modifier.align(Alignment.BottomCenter))
                            NoticePill(state, actions, Modifier.align(Alignment.TopCenter))
                            CallOverlay(state, actions, Modifier.align(Alignment.TopCenter))
                            ControlDeck(deck, state, actions, look, visible, Modifier.fillMaxSize())
                        }
                        if (!greeted) Welcome(state, engine, back, compact, over = !welcoming, onHome = { if (welcoming) { welcoming = false; rises++ } }) { greeted = true }
                    }
                }
            }
        }
    }
}

/** How often the backdrop moves, in frames a second: not under an app, gently while driving. */
private fun pace(look: AuroraLook, state: CarUiState, deckOpen: Boolean): Int {
    val app = (state.screen as? CarScreen.App)?.let { state.app(it.appId) }
    return when {
        !look.living || look.calm || state.wallpaper != "none" -> 0
        app != null && app.kind != CarAppKind.MEDIA && !deckOpen -> 0
        state.drivingRestricted -> 10
        else -> 24
    }
}

/** Whether the app on the stage paints its whole pane (a map, a phone app): the dock then takes on its colours. */
private fun spills(state: CarUiState): Boolean {
    val app = (state.screen as? CarScreen.App)?.let { state.app(it.appId) } ?: return false
    return app.kind in PANE_KINDS
}

private val PANE_KINDS = setOf(CarAppKind.NAVIGATION, CarAppKind.STANDALONE, CarAppKind.PHONE_SCREEN, CarAppKind.BROWSER, CarAppKind.TEMPLATED, CarAppKind.ASSISTANT)

private fun dockAlignment(side: DockSide) = when (side) {
    DockSide.START -> Alignment.CenterStart
    DockSide.END -> Alignment.CenterEnd
    DockSide.BOTTOM -> Alignment.BottomCenter
}

internal val DOCK_MARGIN = 8.dp
internal fun dockSize(compact: Boolean): Dp = if (compact) 80.dp else 88.dp

/** The colours for now: the album art's (worked out off the main thread), the sky's or the mood's. */
@Composable
private fun rememberPalette(state: CarUiState, look: AuroraLook): AuroraPalette {
    val art = state.nowPlaying?.art
    val fromArt by produceState<AuroraPalette?>(null, art) {
        // Between two songs a player often has no art for a moment: keep the last colours that long.
        if (art == null) { delay(2_500); value = null } else value = withContext(Dispatchers.Default) { AuroraPalette.of(art) }
    }
    val hour by produceState(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        while (true) { delay(5 * 60_000L); value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    }
    return remember(fromArt, hour, look.mood) { look.mood.palette(fromArt, hour) }
}

/** Aurora's theme with the palette's accent, unless the driver chose an accent (or another theme) of their own. */
@Composable
private fun rememberTinted(theme: CarThemeSpec, palette: AuroraPalette): CarThemeSpec = remember(theme, palette) {
    if (theme.id != AuroraTheme.id || theme.night.primary != AuroraTheme.night.primary) theme
    else theme.copy(
        night = theme.night.copy(primary = palette.accent(true), onPrimary = palette.onAccent(true)),
        day = theme.day.copy(primary = palette.accent(false), onPrimary = palette.onAccent(false)),
    )
}

/** The glass's highlights stay where the sun would be: as the car turns, they travel round the edges. */
@Composable
private fun FollowHeading(state: CarUiState, light: GlassLight) {
    val car by CarData.state.collectAsState()
    val heading = car.compass?.value?.bearingDeg ?: state.heading ?: return
    LaunchedEffect(heading) {
        val target = REST_LIGHT - Math.toRadians(heading.toDouble()).toFloat()
        val turn = 2 * Math.PI.toFloat()
        // The short way round.
        val d = ((target - light.angle) % turn + turn * 1.5f) % turn - turn / 2
        // A compass is never quite still, and each move redraws every pane.
        if (kotlin.math.abs(d) < 0.06f) return@LaunchedEffect
        val from = light.angle
        repeat(8) { i -> light.angle = from + d * (i + 1) / 8f; delay(60) }
    }
}

private const val REST_LIGHT = -2.2f

// ---------------------------------------------------------------- the stage

/** The screens, moving in depth: what opens grows out of the finger, what it covers sinks back and blurs. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Stage(
    state: CarUiState, actions: CarActions,
    appContent: @Composable (CarAppEntry, Modifier) -> Unit, navMap: @Composable (CarAppEntry, Modifier) -> Unit,
    look: AuroraLook, origin: TransformOrigin, rises: Int, hidden: Boolean, modifier: Modifier,
) {
    // Rotary and D-pad cars: the first item of each screen takes the focus, as in ContentArea.
    val focusEntry = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode) { if (!focused) runCatching { focusEntry.requestFocus() } }
    LaunchedEffect(focused, state.screen, state.layoutPickerOpen) {
        if (focused || !CarFocusVisibility.rotary || state.layoutPickerOpen) return@LaunchedEffect
        delay(150)
        if (RotaryAreas.focused() == null) runCatching { focusEntry.requestFocus() }
    }
    if (hidden) return
    val calm = look.calm
    SharedTransitionLayout(modifier.onFocusChanged { focused = it.hasFocus }.focusRequester(focusEntry).rotaryArea()) {
        AnimatedContent(
            targetState = state.screen,
            transitionSpec = { if (calm) fadeIn(tween(160)) togetherWith fadeOut(tween(120)) else depth(initialState, targetState, origin) },
            label = "stage",
        ) { shown ->
            // What leaves (or comes from underneath) is out of focus.
            val blur by transition.animateFloat({ tween(260) }, label = "blur") { if (it == EnterExitState.Visible) 0f else 1f }
            val veil = if (calm) Modifier else Modifier.graphicsLayer {
                val r = blur * 14f * density
                renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
            }
            // The knob's focus goes into the new screen itself: asked of the stage, it could land on
            // the old one, still on its way out, and fall off the screen with it.
            val entry = remember { FocusRequester() }
            val here = shown == state.screen
            LaunchedEffect(here) {
                if (here) for (i in 0 until FOCUS_TRIES) { withFrameNanos { }; if (runCatching { entry.requestFocus() }.getOrDefault(false)) break }
            }
            CompositionLocalProvider(LocalSharedStage provides SharedStage(this@SharedTransitionLayout, this@AnimatedContent)) {
                Box(Modifier.fillMaxSize().focusRequester(entry).focusGroup().then(veil)) {
                    when (shown) {
                        CarScreen.Dashboard -> Home(state, actions, navMap, rises)
                        CarScreen.Launcher -> AuroraLauncher(state, actions, Modifier.fillMaxSize())
                        is CarScreen.App -> {
                            val app = state.app(shown.appId)
                            val second = app?.let { state.app(state.secondaryAppId) }
                            when {
                                app != null && second != null -> SplitPane(app, second, state, actions, appContent, Modifier.fillMaxSize().padding(PANE_GAP).clip(PANE))
                                app != null && app.kind in PANE_KINDS -> appContent(app, Modifier.fillMaxSize().padding(PANE_GAP).clip(PANE))
                                app != null -> appContent(app, Modifier.fillMaxSize())
                                else -> Home(state, actions, navMap, rises)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Frames the knob's focus waits for a new screen to have something to land on. */
private const val FOCUS_TRIES = 12

private val PANE = RoundedCornerShape(28.dp)
private val PANE_GAP = 8.dp

private fun depth(from: CarScreen, to: CarScreen, origin: TransformOrigin): ContentTransform {
    val deeper = level(to) >= level(from)
    return if (deeper) {
        (scaleIn(Motion.screen(), 0.80f, origin) + fadeIn(tween(200))) togetherWith (scaleOut(Motion.screen(), 1.08f) + fadeOut(tween(180)))
    } else {
        (scaleIn(Motion.screen(), 1.08f) + fadeIn(tween(220))) togetherWith (scaleOut(Motion.screen(), 0.84f, origin) + fadeOut(tween(160)))
    }
}

private fun level(s: CarScreen) = when (s) { CarScreen.Dashboard -> 0; CarScreen.Launcher -> 1; is CarScreen.App -> 2 }

/** The home: Aurora's own, or the driver's saved layout (and its editor) with its cards in glass. */
@Composable
private fun Home(state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, rises: Int) {
    val own = state.editingLayout || (state.dashboardCustom && state.headUnitKey?.let { state.dashLayouts.forHeadUnit(it).activeLayout } != null)
    if (own) Dashboard(state, actions, navMap, Modifier.fillMaxSize(), LocalCarDimens.current.gutter)
    else AuroraHome(state, actions, navMap, rises, Modifier.fillMaxSize())
}

// ---------------------------------------------------------------- banners

private const val NOTICE_MS = 8_000L
private const val NOTICE_KNOB_MS = 15_000L

/** A message or a word from an app: a pill of glass that drops in, and leaves the way it came. */
@Composable
private fun NoticePill(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val now = state.notices.firstOrNull()
    // The one leaving stays readable while it goes.
    var last by remember { mutableStateOf<CarNotice?>(null) }
    if (now != null) last = now
    val notice = now ?: last
    val knob = CarFocusVisibility.rotary
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(now?.key, focused && knob) {
        if (now == null || (focused && knob)) return@LaunchedEffect
        delay(if (knob) NOTICE_KNOB_MS else NOTICE_MS)
        actions.dismissNotice(now)
    }
    AnimatedVisibility(
        now != null, modifier,
        enter = slideInVertically(Motion.bounce()) { -it } + scaleIn(Motion.bounce(), 0.7f, TransformOrigin(0.5f, 0f)) + fadeIn(tween(140)),
        exit = slideOutVertically(tween(260, easing = Motion.Emphasized)) { -it } + scaleOut(tween(260), 0.8f, TransformOrigin(0.5f, 0f)) + fadeOut(tween(200)),
    ) {
        if (notice == null) return@AnimatedVisibility
        val shape = MaterialTheme.shapes.extraLarge
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).widthIn(min = 320.dp, max = 680.dp)
                .onFocusChanged { focused = it.hasFocus }.rotaryArea(floating = true, upFirst = true)
                .floatingSurface(shape)
                .carClickable(shape, onClick = notice.open?.let { open -> { open(); actions.dismissNotice(notice) } })
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (notice.icon != null) Image(notice.icon.asImageBitmap(), null, Modifier.size(52.dp).clip(RoundedCornerShape(percent = 34)))
            else androidx.compose.material3.Icon(Icons.Rounded.Notifications, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f, fill = false).padding(vertical = 8.dp)) {
                Text(notice.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (state.drivingRestricted && notice.message) stringResource(R.string.notif_new_message_placeholder) else notice.text,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            notice.actions.forEach { (label, run) ->
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).carClickable(MaterialTheme.shapes.medium) { run(); actions.dismissNotice(notice) }.padding(16.dp))
            }
            RoundIcon(Icons.Rounded.Close, stringResource(R.string.common_dismiss), filled = false, size = 64.dp) { actions.dismissNotice(notice) }
        }
    }
}
