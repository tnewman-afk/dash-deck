// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch
import net.prototux.aare.R
import net.prototux.aare.car.CarData
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.DashCard
import net.prototux.aare.ui.car.DashSlot
import net.prototux.aare.ui.car.FaceCard
import net.prototux.aare.ui.car.LocalDashFit
import net.prototux.aare.ui.car.carAdjustable
import net.prototux.aare.ui.car.guiding
import net.prototux.aare.ui.car.hasVehicleData

/** A card's place on Aurora's home, in dp. */
internal data class Slot(val x: Float, val y: Float, val w: Float, val h: Float)

/**
 * Where the home's cards go in [w] x [h] dp: a big one, a second, and one or two stacks for the
 * rest. A wide screen puts them in columns, an ordinary one stacks the small ones on the right (or
 * on the driver's far side, [mirrored]), a tall one puts them under each other.
 */
internal fun auroraSlots(w: Float, h: Float, gap: Float, mirrored: Boolean = false): List<Slot> {
    val slots = when {
        h > w * 1.05f -> {
            val big = (h - 2 * gap) * 0.44f
            val second = (h - 2 * gap) * 0.32f
            listOf(Slot(0f, 0f, w, big), Slot(0f, big + gap, w, second), Slot(0f, big + second + 2 * gap, w, h - big - second - 2 * gap))
        }
        w > h * 2.1f && w >= 1_000f -> {
            val big = (w - 2 * gap) * 0.46f
            val second = (w - 2 * gap) * 0.27f
            val x = big + second + 2 * gap
            val half = (h - gap) / 2
            listOf(Slot(0f, 0f, big, h), Slot(big + gap, 0f, second, h), Slot(x, 0f, w - x, half), Slot(x, half + gap, w - x, half))
        }
        else -> {
            val big = (w - gap) * if (w < 760f) 0.54f else 0.58f
            val second = (h - gap) * if (h < 520f) 0.60f else 0.58f
            listOf(Slot(0f, 0f, big, h), Slot(big + gap, 0f, w - big - gap, second), Slot(big + gap, second + gap, w - big - gap, h - second - gap))
        }
    }
    return if (mirrored) slots.map { it.copy(x = w - it.x - it.w) } else slots
}

/** Aurora's home: a page of cards, and a swipe away the cruise view. */
@Composable
internal fun AuroraHome(state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, rises: Int, modifier: Modifier) {
    val pages = rememberPagerState { 2 }
    Box(modifier) {
        HorizontalPager(pages, Modifier.fillMaxSize(), beyondViewportPageCount = 0, key = { it }) { page ->
            Box(Modifier.fillMaxSize().graphicsLayer {
                // The page leaving turns away and sinks a little.
                val off = ((pages.currentPage - page) + pages.currentPageOffsetFraction).coerceIn(-1f, 1f)
                val s = 1f - 0.10f * off.absoluteValue
                scaleX = s; scaleY = s
                alpha = 1f - 0.55f * off.absoluteValue
                rotationY = off * -14f
                cameraDistance = 14f * density
            }) {
                if (page == 0) Cards(state, actions, navMap, rises, Modifier.fillMaxSize()) else Cruise(state, actions, Modifier.fillMaxSize())
            }
        }
        PageDots(pages, vertical = false, Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp))
    }
}

@Composable
private fun Cards(state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, rises: Int, modifier: Modifier) {
    val car by CarData.state.collectAsState()
    val order = remember(state.dashboardCards, state.dashboardMapBig) {
        // The driver's order: the first is the big one (or the map, if they said so).
        val cards = state.dashboardCards.ifEmpty { DashCard.DEFAULT }
        if (state.dashboardMapBig && DashCard.MAP in cards) listOf(DashCard.MAP) + (cards - DashCard.MAP) else cards
    }
    fun hasContent(id: String): Boolean = when (id) {
        DashCard.MAP.id, DashCard.MEDIA.id, DashCard.CLOCK.id, DashCard.PHONE.id -> true
        DashCard.CALENDAR.id -> state.nextEvents.isNotEmpty()
        DashCard.NOTIFICATION.id -> state.history.isNotEmpty()
        DashCard.HOME.id -> !state.home.isEmpty
        DashCard.TRIP.id -> state.guiding()
        DashCard.SPEED.id -> car.speed != null
        DashCard.VEHICLE.id -> car.hasVehicleData()
        DashCard.QUEUE.id -> state.mediaQueue.isNotEmpty()
        DashCard.VISUALIZER.id -> state.nowPlaying?.playing == true && !state.drivingRestricted
        // The weather is on the time's card, and the adapter's card has its own app here.
        DashCard.WEATHER.id, DashCard.CAR.id -> false
        else -> FaceCard.of(id)?.let { it.faceId in state.faces } == true
    }
    BoxWithConstraints(modifier.padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)) {
        val gap = if (maxHeight < 560.dp) 10f else 14f
        val slots = remember(maxWidth, maxHeight, state.railOnRight) { auroraSlots(maxWidth.value, maxHeight.value, gap, mirrored = false) }
        val ids = order.map { it.id }.filter(::hasContent)
        val big = ids.getOrNull(0) ?: DashCard.MAP.id
        val second = ids.getOrNull(1) ?: (if (big == DashCard.MEDIA.id) DashCard.MAP.id else DashCard.MEDIA.id)
        val rest = (listOf(DashCard.CLOCK.id) + ids).distinct().filter { it != big && it != second }
        val stacks = if (slots.size == 4) listOf(rest.filterIndexed { i, _ -> i % 2 == 0 }, rest.filterIndexed { i, _ -> i % 2 == 1 }) else listOf(rest)
        slots.forEachIndexed { i, s ->
            val at = Modifier.offset(s.x.dp, s.y.dp).size(s.w.dp, s.h.dp).riseIn(i, rises)
            when (i) {
                0 -> key("big") { HomeCard(big, state, actions, navMap, at) }
                1 -> key("second") { HomeCard(second, state, actions, navMap, at) }
                else -> stacks.getOrNull(i - 2)?.ifEmpty { listOf(DashCard.PHONE.id) }?.let { cards ->
                    key(i) { SmartStack(cards, state, at) { id, m -> HomeCard(id, state, actions, navMap, m) } }
                }
            }
        }
    }
}

/** One card, in Aurora's own drawing where it has one, else the dashboard's on glass. */
@Composable
private fun HomeCard(id: String, state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, modifier: Modifier) {
    when (id) {
        DashCard.MAP.id -> MapCard(state, actions, navMap, modifier)
        DashCard.MEDIA.id -> MusicCard(state, actions, modifier)
        DashCard.CLOCK.id -> NowCard(state, modifier)
        DashCard.CALENDAR.id -> EventCard(state, actions, modifier)
        // The dashboard's own cards take any size once told to fit.
        else -> CompositionLocalProvider(LocalDashFit provides true) {
            BoxWithConstraints(modifier) { DashSlot(id, primaryMap = false, state, actions, navMap, Modifier.fillMaxSize(), compact = maxHeight < 140.dp) }
        }
    }
}

/**
 * Cards sharing one place, a flick up or down from one to the next. What matters now comes to the
 * front by itself: directions when they start, an event when it is close.
 */
@Composable
private fun SmartStack(cards: List<String>, state: CarUiState, modifier: Modifier, card: @Composable (String, Modifier) -> Unit) {
    if (cards.size == 1) { card(cards[0], modifier); return }
    val pages = rememberPagerState { cards.size }
    val soon = state.nextEvents.firstOrNull()?.let { !it.allDay && it.startMs - System.currentTimeMillis() in 0..45 * 60_000L } == true
    val front = when {
        state.guiding() && DashCard.TRIP.id in cards -> DashCard.TRIP.id
        soon && DashCard.CALENDAR.id in cards -> DashCard.CALENDAR.id
        else -> cards[0]
    }
    LaunchedEffect(front, cards) { cards.indexOf(front).takeIf { it >= 0 }?.let { pages.animateScrollToPage(it, animationSpec = Motion.settle()) } }
    Box(modifier) {
        VerticalPager(pages, Modifier.fillMaxSize(), pageSpacing = 10.dp, key = { cards.getOrElse(it) { _ -> it.toString() } }) { page ->
            cards.getOrNull(page)?.let { id ->
                card(id, Modifier.fillMaxSize().graphicsLayer {
                    val off = ((pages.currentPage - page) + pages.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - 0.12f * off
                    scaleX = s; scaleY = s
                    alpha = 1f - 0.7f * off
                })
            }
        }
        PageDots(pages, vertical = true, Modifier.align(Alignment.CenterEnd).padding(end = 5.dp))
    }
}

/** Which page of a pager shows: a bar among dots, that stretches as it goes. The knob's way to turn the pages. */
@Composable
internal fun PageDots(pages: PagerState, vertical: Boolean, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.dash_stack_position, pages.currentPage + 1, pages.pageCount)
    val on = MaterialTheme.colorScheme.onSurface
    val base = modifier.carAdjustable(CircleShape, vertical) { step ->
        // Down (or right) is on; a vertical control counts up as +1, which here is back.
        val to = (pages.currentPage + if (vertical) -step else step).coerceIn(0, pages.pageCount - 1)
        scope.launch { pages.animateScrollToPage(to) }
    }.padding(3.dp).clearAndSetSemantics { contentDescription = label }
    val dots: @Composable () -> Unit = {
        repeat(pages.pageCount) { i ->
            val long: Dp by animateDpAsState(if (i == pages.currentPage) 16.dp else 5.dp, Motion.bounce(), label = "dot")
            Box(Modifier.size(if (vertical) 5.dp else long, if (vertical) long else 5.dp).clip(CircleShape).background(on.copy(alpha = if (i == pages.currentPage) 0.9f else 0.35f)))
        }
    }
    if (vertical) Column(base, verticalArrangement = Arrangement.spacedBy(5.dp)) { dots() }
    else Row(base, horizontalArrangement = Arrangement.spacedBy(5.dp)) { dots() }
}

/** A card's glass, filling its place: what every card of the home sits on. */
@Composable
internal fun GlassCard(modifier: Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) =
    net.prototux.aare.ui.car.Card(modifier.fillMaxWidth(), onClick, content)
