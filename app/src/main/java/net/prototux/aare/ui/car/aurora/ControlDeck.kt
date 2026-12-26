// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirlineSeatReclineExtra
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.prototux.aare.R
import net.prototux.aare.Settings
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.HomeButton
import net.prototux.aare.ui.car.RoundIcon
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.headUnitKey
import net.prototux.aare.ui.car.rotaryArea

/** The control deck's state: [open], how far a finger has pulled it down ([pull]), and the screen put out ([dark]). */
@Stable
class DeckState {
    var open by mutableStateOf(false)
    var pull by mutableFloatStateOf(0f)
    var dark by mutableStateOf(false)
    /** How far down it is now, 0 to 1, as drawn: what the stage behind sinks back by. */
    var shown by mutableFloatStateOf(0f)
    fun show() { open = true }
    fun hide() { open = false; pull = 0f }
}

/** The stage steps back while the deck is over it. */
internal fun Modifier.deckRecede(deck: DeckState): Modifier = graphicsLayer {
    val s = 1f - 0.07f * deck.shown
    scaleX = s; scaleY = s
}

/**
 * The control deck: a tap on the clock, or a pull from the top edge. Everything behind goes out of
 * focus, and what a driver changes on the way is one big tile away: the light, the mood, how much
 * moves, the screen itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlDeck(deck: DeckState, state: CarUiState, actions: CarActions, look: AuroraLook, area: DpSize, modifier: Modifier) {
    val scene = LocalOverScene.current ?: return
    val night = isNightScheme()
    val p by animateFloatAsState(if (deck.open) 1f else deck.pull, if (deck.open || deck.pull == 0f) Motion.screen() else tween(40), label = "deck")
    deck.shown = p.coerceIn(0f, 1f)
    Box(modifier) {
        PullEdge(deck, Modifier.align(Alignment.TopCenter).width(area.width * 0.34f).height(16.dp))
        if (p > 0.004f) {
            BackHandler(enabled = deck.open) { deck.hide() }
            val entry = remember { FocusRequester() }
            LaunchedEffect(deck.open) { if (deck.open) runCatching { entry.requestFocus() } }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (p * 1.4f).coerceIn(0f, 1f) }
                .glass(scene, LocalGlassLight.current, RectangleShape, GlassTint.of(night, over = true).copy(blur = 38.dp, top = if (night) Color(0x80101420) else Color(0xA6FFFFFF)), lens = 1.dp)
                .carClickable(RectangleShape) { deck.hide() })
            Column(
                Modifier.fillMaxSize().graphicsLayer { translationY = (p - 1f) * 90.dp.toPx(); alpha = ((p - 0.15f) * 1.5f).coerceIn(0f, 1f); val s = 0.94f + 0.06f * p; scaleX = s; scaleY = s }
                    .focusRequester(entry).rotaryArea().verticalScroll(rememberScrollState()).padding(horizontal = if (area.width < 900.dp) 22.dp else 40.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(greeting(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(android.text.format.DateFormat.format("EEEE d MMMM", System.currentTimeMillis()).toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RoundIcon(Icons.Rounded.Close, stringResource(R.string.common_close), filled = false) { deck.hide() }
                }
                Moods(look)
                Tiles(deck, state, actions, look, area)
                val buttons = state.home.buttons
                if (buttons.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // One that asks first is asked in the Home app, which has the question.
                    buttons.filter { !it.confirm }.take(6).forEach { HomeKey(it, actions) }
                }
            }
        }
        AnimatedVisibility(deck.dark, enter = fadeIn(tween(700)), exit = fadeOut(tween(400))) { Dark(deck) }
    }
}

/** The strip along the top edge a finger pulls the deck down from. Taps go nowhere here, so it is thin and short. */
@Composable
private fun PullEdge(deck: DeckState, modifier: Modifier) = Box(modifier.pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val far = 200.dp.toPx()
        var y = 0f
        val start = awaitVerticalTouchSlopOrCancellation(down.id) { c, over -> if (over > 0) { c.consume(); y = over } } ?: return@awaitEachGesture
        deck.pull = (y / far).coerceIn(0f, 0.9f)
        verticalDrag(start.id) { c -> y += c.position.y - c.previousPosition.y; c.consume(); deck.pull = (y / far).coerceIn(0f, 0.9f) }
        if (deck.pull > 0.3f) deck.open = true
        deck.pull = 0f
    }
})

/** The backdrop's moods, each as the light it is. */
@Composable
private fun Moods(look: AuroraLook) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AuroraMood.entries.forEach { mood ->
            val on = look.mood == mood
            val ring by animateFloatAsState(if (on) 1f else 0f, Motion.bounce(), label = "ring")
            val ink = MaterialTheme.colorScheme.onSurface
            val shape = RoundedCornerShape(26.dp)
            Column(Modifier.width(88.dp).bouncy(0.08f).clip(shape).carClickable(shape) { look.mood = mood }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    val swatch = remember(mood) { mood.swatch }
                    Canvas(Modifier.size(58.dp)) {
                        val r = size.minDimension / 2 * (1f - 0.17f * ring)
                        drawCircle(swatch.glow(0).copy(alpha = 1f), r)
                        drawCircle(Brush.radialGradient(listOf(swatch.glow(1), Color.Transparent), Offset(size.width * 0.80f, size.height * 0.25f), r * 1.3f), r)
                        drawCircle(Brush.radialGradient(listOf(swatch.glow(2), Color.Transparent), Offset(size.width * 0.70f, size.height * 0.88f), r * 1.2f), r)
                        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), Offset(size.width * 0.34f, size.height * 0.26f), r * 0.55f), r)
                        if (ring > 0.01f) drawCircle(ink.copy(alpha = ring.coerceIn(0f, 1f)), size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
                    }
                    if (on) Icon(Icons.Rounded.Check, null, Modifier.size(26.dp), tint = Color.White)
                }
                Text(stringResource(mood.label), Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = if (on) 1f else 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tiles(deck: DeckState, state: CarUiState, actions: CarActions, look: AuroraLook, area: DpSize) {
    val context = LocalContext.current
    val settings = remember(context) { Settings(context) }
    var theme by remember { mutableStateOf(settings.carTheme) }
    var passenger by remember { mutableStateOf(settings.ignoreDriving) }
    val open = { kind: CarAppKind -> state.apps.firstOrNull { it.kind == kind }?.let { actions.openApp(it); deck.hide() } }
    val columns = when { area.width < 620.dp -> 2; area.width < 1_100.dp -> 4; else -> 8 }
    val edit = !state.drivingRestricted && state.headUnitKey != null
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = columns) {
        val m = Modifier.weight(1f)
        val (icon, name, next) = when (theme) {
            Settings.THEME_LIGHT -> Triple(Icons.Rounded.LightMode, R.string.setup_choice_light, Settings.THEME_DARK)
            Settings.THEME_DARK -> Triple(Icons.Rounded.Bedtime, R.string.setup_choice_dark, Settings.THEME_AUTO)
            else -> Triple(Icons.Rounded.BrightnessAuto, R.string.setup_choice_colors_auto, Settings.THEME_LIGHT)
        }
        Tile(icon, stringResource(name), theme != Settings.THEME_AUTO, m) { theme = next; settings.carTheme = next }
        Tile(Icons.Rounded.AutoAwesome, stringResource(R.string.aurora_tile_living), look.living, m) { look.living = !look.living }
        Tile(Icons.Rounded.SlowMotionVideo, stringResource(R.string.aurora_tile_calm), look.calm, m) { look.calm = !look.calm }
        Tile(Icons.Rounded.GraphicEq, stringResource(R.string.aurora_tile_reactive), look.reactive, m) { look.reactive = !look.reactive }
        Tile(Icons.Rounded.AirlineSeatReclineExtra, stringResource(R.string.aurora_tile_passenger), passenger, m) { passenger = !passenger; settings.ignoreDriving = passenger }
        Tile(Icons.Rounded.Bedtime, stringResource(R.string.aurora_tile_dark), false, m) { deck.dark = true; deck.hide() }
        // Editing the home is for a parked car, as in the settings; else the notifications have the place.
        if (edit) Tile(Icons.Rounded.DashboardCustomize, stringResource(R.string.aurora_tile_edit), false, m) {
            if (!settings.dashboardCustom) settings.dashboardCustom = true
            state.dashboardCustom = true
            state.editingLayout = true
            state.screen = CarScreen.Dashboard
            deck.hide()
        } else Tile(Icons.Rounded.Notifications, stringResource(R.string.aurora_tile_messages), false, m) { open(CarAppKind.NOTIFICATIONS) }
        Tile(Icons.Rounded.Settings, stringResource(R.string.setup_app_entry_settings), false, m) { open(CarAppKind.SETTINGS) }
    }
}

@Composable
private fun Tile(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (on) scheme.primary else scheme.surfaceContainerHigh, tween(260), label = "tile")
    val ink by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurface, tween(260), label = "tileInk")
    val corner by animateFloatAsState(if (on) 30f else 24f, Motion.bounce(), label = "tileCorner")
    val shape = RoundedCornerShape(corner.coerceIn(8f, 40f).dp)
    Column(modifier.height(92.dp).bouncy(0.06f).clip(shape).background(fill).carClickable(shape, onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, Modifier.size(30.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeKey(b: HomeButton, actions: CarActions) {
    val shape = CircleShape
    Box(Modifier.height(64.dp).bouncy(0.05f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).carClickable(shape, enabled = !b.running) { actions.runHomeAction(b.id) }.padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Text(b.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (b.running) 0.5f else 1f), maxLines = 1)
    }
}

/** The screen put out for the night: black, a dim clock, and any touch or key brings it back. */
@Composable
private fun Dark(deck: DeckState) {
    val context = LocalContext.current
    val time by produceState(clockText(context)) { while (true) { delay(1_000 - System.currentTimeMillis() % 1_000 + 5); value = clockText(context) } }
    BackHandler { deck.dark = false }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color.Black).onPreviewKeyEvent { deck.dark = false; true }.focusRequester(focus).carClickable(RectangleShape) { deck.dark = false }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RollingText(time, TextStyle(fontSize = 84.sp, lineHeight = 90.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp), Color(0xFF5A5148))
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.aurora_dark_hint), style = MaterialTheme.typography.labelMedium, color = Color(0xFF3B352F))
        }
    }
}
