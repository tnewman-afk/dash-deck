// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * DashDeck's own look: ink-blue surfaces and one warm amber, like instrument lighting. Amber is
 * easy on dark-adapted eyes, and nothing else on the screen is warm, so what can be pressed or is
 * playing stands out at a glance.
 */
val DashDeckTheme: CarThemeSpec = CarThemeSpec(
    id = "dashdeck",
    name = "DashDeck",
    night = darkColorScheme(
        primary = Color(0xFFFFB35C),
        onPrimary = Color(0xFF2B1700),
        primaryContainer = Color(0xFF43300F),
        onPrimaryContainer = Color(0xFFFFE0BC),
        secondary = Color(0xFFB3C0EA),
        onSecondary = Color(0xFF1B2645),
        secondaryContainer = Color(0xFF26304E),
        onSecondaryContainer = Color(0xFFDCE3FB),
        tertiary = Color(0xFF7FD8C6),
        onTertiary = Color(0xFF00382F),
        background = Color(0xFF090C15),
        onBackground = Color(0xFFE8EBF5),
        surface = Color(0xFF090C15),
        onSurface = Color(0xFFE8EBF5),
        surfaceVariant = Color(0xFF1B2133),
        onSurfaceVariant = Color(0xFFB4BBD0),
        surfaceContainerLowest = Color(0xFF05070D),
        surfaceContainerLow = Color(0xFF0F1420),
        surfaceContainer = Color(0xFF141A29),
        surfaceContainerHigh = Color(0xFF1B2235),
        surfaceContainerHighest = Color(0xFF252D43),
        outline = Color(0xFF66708C),
        outlineVariant = Color(0xFF2C3449),
        error = Color(0xFFFF8A80),
    ),
    day = lightColorScheme(
        primary = Color(0xFFB04A00),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDDB8),
        onPrimaryContainer = Color(0xFF2B1700),
        secondary = Color(0xFF4A5680),
        secondaryContainer = Color(0xFFDCE2F9),
        onSecondaryContainer = Color(0xFF141C38),
        tertiary = Color(0xFF006B5C),
        background = Color(0xFFF5F6FB),
        onBackground = Color(0xFF151A28),
        surface = Color(0xFFF5F6FB),
        onSurface = Color(0xFF151A28),
        surfaceVariant = Color(0xFFDFE3F0),
        onSurfaceVariant = Color(0xFF424A60),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFEEF0F8),
        surfaceContainer = Color(0xFFE8EBF5),
        surfaceContainerHigh = Color(0xFFE1E5F1),
        surfaceContainerHighest = Color(0xFFD9DEEC),
        outline = Color(0xFF6E778E),
        outlineVariant = Color(0xFFC0C6D8),
    ),
    // Call and status colours are the ones drivers already know from AARE's theme.
    nightColors = AareTheme.nightColors,
    dayColors = AareTheme.dayColors,
    typography = CarTypography,
    shapes = CarShapes,
)
