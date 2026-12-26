// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.prototux.aare.R
import net.prototux.aare.Settings
import net.prototux.aare.launch.NavigationSetup

/** The hero's colours: night in either theme, like the car screen it stands for. */
internal object Hero {
    val top = Color(0xFF1A2342)
    val bottom = Color(0xFF0B0F1C)
    val amber = Color(0xFFFFB35C)
    val text = Color(0xFFF3F5FC)
    val muted = Color(0xFFB9C1D9)
    val error = Color(0xFFFFB4AB)
}

/**
 * A road running to a low sun, behind the connection status. The sun is up while a car is
 * connected and just under the horizon when not, so the state shows before the text is read.
 */
@Composable
internal fun RoadBackdrop(connected: Boolean, modifier: Modifier) {
    Canvas(modifier.background(Brush.verticalGradient(listOf(Hero.top, Hero.bottom)))) {
        // Under the text, which starts at the top: only the buttons share the road's half.
        val horizon = size.height * 0.60f
        val vanishing = Offset(size.width * 0.80f, horizon)
        val glow = if (connected) 0.55f else 0.22f
        drawCircle(
            Brush.radialGradient(listOf(Hero.amber.copy(alpha = glow), Color.Transparent), center = vanishing, radius = size.width * 0.42f),
            radius = size.width * 0.42f, center = vanishing,
        )
        val line = Hero.muted.copy(alpha = 0.16f)
        drawLine(Brush.horizontalGradient(0.35f to Color.Transparent, 0.8f to Hero.muted.copy(alpha = 0.28f), 1f to Color.Transparent),
            Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 1.dp.toPx())
        // The edges of the road, then its centre dashes, growing towards the driver.
        for (x in listOf(0.52f, 1.08f)) {
            drawLine(line, vanishing, Offset(size.width * x, size.height), strokeWidth = 2.dp.toPx())
        }
        for ((from, to) in listOf(0.10f to 0.18f, 0.28f to 0.42f, 0.56f to 0.78f)) {
            drawLine(
                Hero.amber.copy(alpha = if (connected) 0.55f else 0.28f),
                Offset(vanishing.x, horizon + (size.height - horizon) * from),
                Offset(vanishing.x, horizon + (size.height - horizon) * to),
                strokeWidth = (1.5f + 5f * to).dp.toPx(), cap = StrokeCap.Round,
            )
        }
    }
}

/** A block of the home screen with the gap to the next one, and neither while it has nothing to show. */
@Composable
internal fun HomeBlock(content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
    val blocks = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
    val height = blocks.sumOf { it.height }
    layout(constraints.maxWidth, if (height == 0) 0 else height + 16.dp.roundToPx()) {
        var y = 0
        blocks.forEach { it.placeRelative(0, y); y += it.height }
    }
}

/** An icon in a tinted, rounded square: what every row and tile of the phone screens starts with. */
@Composable
internal fun IconChip(icon: ImageVector) {
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
}

/** One of the pages people open most, two to a row. Tall enough for a large font to wrap once. */
@Composable
internal fun PageTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick).padding(18.dp),
    ) {
        IconChip(icon)
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 2, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * "Google Maps and Waze in the car": shown while Shizuku (or root) can run phone apps on the car
 * screen and one of them is installed and not set up ([NavigationSetup]). One tap, and it is gone.
 */
@Composable
internal fun NavigationSetupCard(settings: Settings, refresh: Int) {
    val ctx = LocalContext.current
    val launcher = rememberPrivileged().appLauncher
    var changes by remember { mutableIntStateOf(0) }
    val missing = remember(refresh, changes, launcher) {
        if (!launcher) emptyList() else NavigationSetup.missing(
            NavigationSetup.candidates { pkg -> runCatching { ctx.packageManager.getApplicationInfo(pkg, 0).enabled }.getOrDefault(false) },
            NavigationSetup.Choice(settings.standaloneApps, settings.standaloneAppPackages, settings.standaloneDrivingRules),
        )
    }
    if (missing.isEmpty()) return
    val names = missing.map { pkg ->
        runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Rounded.Navigation)
            Spacer(Modifier.width(14.dp))
            Text(stringResource(R.string.nav_setup_title, names.joinToString(" & ")), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.nav_setup_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Pill(stringResource(R.string.nav_setup_action), null) {
                val now = NavigationSetup.with(missing, NavigationSetup.Choice(settings.standaloneApps, settings.standaloneAppPackages, settings.standaloneDrivingRules))
                // The app and its rule before the switch: turning it on is what rebuilds the car's app list.
                settings.standaloneDrivingRules = now.rules
                settings.standaloneAppPackages = now.packages
                settings.standaloneApps = now.on
                changes++
            }
        }
    }
}
