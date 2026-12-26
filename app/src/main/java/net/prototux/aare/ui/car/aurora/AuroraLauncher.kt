// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.prototux.aare.R
import net.prototux.aare.host.templates.CarKeyboard
import net.prototux.aare.host.templates.CarTextField
import net.prototux.aare.host.templates.KeyboardMode
import net.prototux.aare.host.templates.KeyboardSink
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.filterLauncherApps
import net.prototux.aare.ui.theme.LocalCarDimens

/** Every app, on the backdrop itself: big icons that come up one after the other and shrink away at the edges. */
@Composable
internal fun AuroraLauncher(state: CarUiState, actions: CarActions, modifier: Modifier) {
    var query by remember { mutableStateOf("") }
    var wanted by remember { mutableStateOf(false) }
    val typing = wanted && !state.drivingRestricted
    LaunchedEffect(state.drivingRestricted) { if (state.drivingRestricted) wanted = false }
    val apps = filterLauncherApps(state.launcherApps, query)
    val compact = LocalAurora.current?.compact == true
    val icon = if (compact) 78.dp else 92.dp
    Column(modifier.padding(end = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = if (compact) 8.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!typing && query.isEmpty()) {
                Text(stringResource(R.string.dash_menu_apps), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                if (!state.drivingRestricted) {
                    val shape = CircleShape
                    Box(Modifier.size(LocalCarDimens.current.touchTarget).bouncy(0.1f).clip(shape).carClickable(shape) { wanted = true }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Search, stringResource(R.string.launcher_search_hint), Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            } else CarTextField(value = query, hint = stringResource(R.string.launcher_search_hint), editing = typing, onFocus = { if (!state.drivingRestricted) wanted = true },
                onClear = { query = ""; wanted = false }, modifier = Modifier.weight(1f).padding(vertical = 6.dp), leadingIcon = Icons.Rounded.Search)
        }
        if (typing) CarKeyboard(KeyboardMode.Text, remember {
            object : KeyboardSink {
                override fun type(text: String) { query += text }
                override fun backspace() { if (query.isNotEmpty()) query = query.dropLast(1) }
                override fun submit() { wanted = false }
                override fun hide() { wanted = false }
            }
        }, Icons.Rounded.Search)
        val grid = rememberLazyGridState()
        LazyVerticalGrid(
            GridCells.Adaptive(if (compact) 126.dp else 148.dp), Modifier.weight(1f).fillMaxWidth().fadingEdges(), grid,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (apps.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.common_no_items), Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(apps, key = { _, a -> a.id }) { i, app ->
                AppTile(app, icon, Modifier.animateItem().riseIn(if (i < 24) i / 2 else 0).graphicsLayer {
                    // Near the top and bottom edge it shrinks, as if the grid lay on a drum.
                    val info = grid.layoutInfo
                    val me = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
                    val top = me.offset.y - info.viewportStartOffset
                    val bottom = info.viewportEndOffset - (me.offset.y + me.size.height)
                    val near = (1f + minOf(top, bottom).coerceAtMost(0) / (me.size.height * 0.9f)).coerceIn(0.55f, 1f)
                    scaleX = near; scaleY = near
                }) { actions.openApp(app) }
            }
        }
    }
}

@Composable
private fun AppTile(app: CarAppEntry, icon: androidx.compose.ui.unit.Dp, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    val glow = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(modifier.fillMaxWidth().bouncy(0.09f).clip(shape).carClickable(shape, onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.BottomEnd) {
            DockIcon(app, icon, Modifier.softShadow(icon.value * 0.30f))
            // A plain phone app rather than a car one: the same mark as everywhere else.
            if (app.kind == CarAppKind.STANDALONE) Box(Modifier.size(icon * 0.30f).clip(CircleShape).drawBehind { drawRect(Color(0xE6161B28)); drawRect(glow) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Smartphone, stringResource(R.string.standalone_not_native), Modifier.size(icon * 0.18f), tint = Color.White)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(app.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** A wide, soft shadow under a rounded square of corner [corner] dp. */
internal fun Modifier.softShadow(corner: Float, alpha: Float = 0.30f): Modifier = drawBehind {
    drawIntoCanvas { c ->
        val paint = android.graphics.Paint().apply { color = Color.Black.copy(alpha = alpha).let { android.graphics.Color.argb((it.alpha * 255).toInt(), 0, 0, 0) }; maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL) }
        val r = corner * density
        c.nativeCanvas.drawRoundRect(2.dp.toPx(), 6.dp.toPx(), size.width - 2.dp.toPx(), size.height + 4.dp.toPx(), r, r, paint)
    }
}

/** The content thins out at its top and bottom edge instead of being cut. */
internal fun Modifier.fadingEdges(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val e = (22.dp.toPx() / size.height).coerceIn(0f, 0.4f)
    drawRect(Brush.verticalGradient(0f to Color.Transparent, e to Color.Black, 1f - e to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}

// ---------------------------------------------------------------- the welcome

/**
 * The car starts: the light swells out of the dark, a greeting comes into focus letter by letter,
 * and the home rises. Under three seconds, and any touch or key ends it.
 */
@Composable
internal fun Welcome(
    state: CarUiState, engine: AuroraEngine, scene: GlassScene, compact: Boolean,
    /** Ended by a touch: it leaves at once. */
    over: Boolean,
    onHome: () -> Unit, done: () -> Unit,
) {
    val words = greeting()
    val out = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        engine.bloom = 0f
        launch { Animatable(0f).animateTo(1f, tween(2_000, easing = FastOutSlowInEasing)) { engine.bloom = value; scene.tick++ } }
        delay(2_100)
        onHome()
    }
    LaunchedEffect(over) {
        if (!over) return@LaunchedEffect
        out.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        done()
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { engine.bloom = 1f; scene.tick++ } }
    Column(
        Modifier.fillMaxSize().graphicsLayer {
            val o = out.value
            alpha = 1f - o
            val s = 1f + 0.10f * o
            scaleX = s; scaleY = s
            val r = o * 18f * density
            renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
        },
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row {
            words.forEachIndexed { i, ch ->
                val p = rememberOnce(0f, 1f, tween(720, easing = FastOutSlowInEasing), 260L + i * 34L)
                Text(if (ch == ' ') "\u00A0" else ch.toString(), style = TextStyle(fontSize = if (compact) 50.sp else 72.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em), color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer {
                        val v = p.value
                        alpha = v
                        translationY = (1f - v) * 26.dp.toPx()
                        val r = (1f - v) * 16f * density
                        renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
                    })
            }
        }
        val p = rememberOnce(0f, 1f, tween(700), 900)
        Row(Modifier.padding(top = 8.dp).graphicsLayer { alpha = p.value }, verticalAlignment = Alignment.CenterVertically) {
            Text(android.text.format.DateFormat.format("EEEE d MMMM", System.currentTimeMillis()).toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.weather?.let { w ->
                Spacer(Modifier.width(14.dp))
                Icon(net.prototux.aare.ui.car.weatherIcon(w), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("${w.temperature}°", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
