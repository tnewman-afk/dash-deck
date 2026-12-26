// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.prototux.aare.R

/**
 * The car's type scale with more contrast between its steps: big, tight, heavy titles and calm
 * running text. Never smaller than [CarTypography] where something has to be read at a glance.
 */
internal val AuroraTypography = Typography(
    displayLarge = TextStyle(fontSize = 64.sp, lineHeight = 68.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.035).em),
    displayMedium = TextStyle(fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em),
    displaySmall = TextStyle(fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.025).em),
    headlineMedium = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    headlineSmall = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.015).em),
    titleLarge = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em),
    titleMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em),
    titleSmall = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 24.sp, lineHeight = 32.sp),
    bodyMedium = TextStyle(fontSize = 21.sp, lineHeight = 28.sp),
    bodySmall = TextStyle(fontSize = 18.sp, lineHeight = 24.sp),
    labelLarge = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
)

/**
 * Aurora: text and glass over a living backdrop. The layout of the same name draws the backdrop
 * and the glass (`ui/car/aurora`) and swaps the accent for the music's; on another layout, or on a
 * phone too old for blur, this is what remains: translucent panes over a still gradient.
 *
 * Everything on [ColorScheme.background] sits on that backdrop, whose brightness AuroraPalette
 * keeps within what the text here needs; surfaceContainerHighest is opaque, for what floats over maps.
 */
val AuroraTheme: CarThemeSpec = run {
    fun white(alpha: Float) = Color.White.copy(alpha = alpha)
    fun ink(alpha: Float) = Color(0xFF0C1222).copy(alpha = alpha)
    CarThemeSpec(
        id = "aurora",
        name = "Aurora",
        nameRes = R.string.theme_aurora,
        nightBackdrop = listOf(Color(0xFF0B1330), Color(0xFF241046), Color(0xFF062B33)),
        dayBackdrop = listOf(Color(0xFFDCE8FB), Color(0xFFF2E4F6), Color(0xFFDDF3F0)),
        night = darkColorScheme(
            primary = Color(0xFFA9C7FF),
            onPrimary = Color(0xFF0A1A3A),
            primaryContainer = white(0.20f),
            onPrimaryContainer = Color.White,
            secondary = Color(0xFFCBD4E8),
            onSecondary = Color(0xFF161D2E),
            secondaryContainer = white(0.14f),
            onSecondaryContainer = Color.White,
            tertiary = Color(0xFFFFC691),
            onTertiary = Color(0xFF3A1D00),
            background = Color.Transparent,
            onBackground = Color.White,
            surface = white(0.07f),
            onSurface = Color.White,
            surfaceVariant = white(0.10f),
            onSurfaceVariant = Color(0xFFD3DAEA),
            surfaceContainerLowest = Color.Transparent,
            surfaceContainerLow = white(0.05f),
            surfaceContainer = white(0.08f),
            surfaceContainerHigh = white(0.13f),
            surfaceContainerHighest = Color(0xFF1C2233),
            outline = white(0.26f),
            outlineVariant = white(0.13f),
            error = Color(0xFFFF8F87),
            onError = Color(0xFF3A0500),
        ),
        day = lightColorScheme(
            primary = Color(0xFF1F4FC4),
            onPrimary = Color.White,
            primaryContainer = white(0.80f),
            onPrimaryContainer = Color(0xFF0C1222),
            secondary = Color(0xFF475069),
            onSecondary = Color.White,
            secondaryContainer = white(0.66f),
            onSecondaryContainer = Color(0xFF0C1222),
            tertiary = Color(0xFF9A3412),
            onTertiary = Color.White,
            background = Color.Transparent,
            onBackground = Color(0xFF0C1222),
            surface = white(0.50f),
            onSurface = Color(0xFF0C1222),
            surfaceVariant = white(0.55f),
            onSurfaceVariant = Color(0xFF3B445A),
            surfaceContainerLowest = Color.Transparent,
            surfaceContainerLow = white(0.40f),
            surfaceContainer = white(0.52f),
            surfaceContainerHigh = white(0.66f),
            surfaceContainerHighest = Color(0xFFF4F6FB),
            outline = ink(0.30f),
            outlineVariant = ink(0.12f),
            error = Color(0xFFB3231B),
            onError = Color.White,
        ),
        nightColors = CarColors(
            accept = Color(0xFF1E7F3A),
            decline = Color(0xFFC62B2B),
            onCall = Color.White,
            red = Color(0xFFFF8F87),
            green = Color(0xFF7DE6A2),
            blue = Color(0xFF9CC6FF),
            yellow = Color(0xFFFFE08A),
            inkOnLight = Color.Black,
        ),
        dayColors = CarColors(
            accept = Color(0xFF1E7F3A),
            decline = Color(0xFFC62B2B),
            onCall = Color.White,
            red = Color(0xFFB3231B),
            green = Color(0xFF14622F),
            blue = Color(0xFF1F4FC4),
            yellow = Color(0xFF7A4B00),
            inkOnLight = Color.Black,
        ),
        typography = AuroraTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(30.dp),
            extraLarge = RoundedCornerShape(38.dp),
        ),
        // Rounded squares: the shape every app icon here is drawn in.
        appIcon = RoundedCornerShape(percent = 30),
        dimens = CarDimens(touchTarget = 76.dp, railWidth = 92.dp, gutter = 12.dp, cardRadius = 30.dp, iconSize = 34.dp),
        cardBorder = 1.dp,
    )
}
