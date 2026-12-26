// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui.car.aurora

import android.content.Context
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import net.prototux.aare.Settings

/**
 * How the Aurora look is set up, as the car screen sees it. One for the whole app: the control deck
 * and the settings write it, the shell follows at once, and [Settings] keeps it.
 */
@Stable
class AuroraLook(private val settings: Settings) {
    private var moodState by mutableStateOf(AuroraMood.byId(settings.auroraMood))
    private var livingState by mutableStateOf(settings.auroraLiving)
    private var calmState by mutableStateOf(settings.auroraCalm)
    private var welcomeState by mutableStateOf(settings.auroraWelcome)
    private var reactiveState by mutableStateOf(settings.auroraReactive)
    private var lyricsState by mutableStateOf(settings.onlineLyrics)
    private var stageState by mutableStateOf(settings.auroraStage)

    var mood: AuroraMood
        get() = moodState
        set(v) { moodState = v; settings.auroraMood = v.id }
    /** The backdrop moves; off: a still picture. */
    var living: Boolean
        get() = livingState
        set(v) { livingState = v; settings.auroraLiving = v }
    /** Less movement everywhere. */
    var calm: Boolean
        get() = calmState
        set(v) { calmState = v; settings.auroraCalm = v }
    var welcome: Boolean
        get() = welcomeState
        set(v) { welcomeState = v; settings.auroraWelcome = v }
    /** Now playing moves with the sound (parked). */
    var reactive: Boolean
        get() = reactiveState
        set(v) { reactiveState = v; settings.auroraReactive = v }
    /** Lyrics from lrclib.net: the song's title and artist go there. */
    var lyrics: Boolean
        get() = lyricsState
        set(v) { lyricsState = v; settings.onlineLyrics = v }

    /** Now playing opens on its lyrics screen (parked): as it was left. */
    var stage: Boolean
        get() = stageState
        set(v) { stageState = v; settings.auroraStage = v }

    fun reload() {
        moodState = AuroraMood.byId(settings.auroraMood)
        livingState = settings.auroraLiving
        calmState = settings.auroraCalm
        welcomeState = settings.auroraWelcome
        reactiveState = settings.auroraReactive
        lyricsState = settings.onlineLyrics
        stageState = settings.auroraStage
    }

    companion object {
        @Volatile private var made: AuroraLook? = null
        fun of(context: Context): AuroraLook = made ?: synchronized(this) { made ?: AuroraLook(Settings(context.applicationContext)).also { made = it } }
    }
}

/** The scene behind what floats over everything (backdrop and screens), or null outside the Aurora look. */
internal val LocalOverScene = staticCompositionLocalOf<GlassScene?> { null }

/** The backdrop's palette and clock, for what glows in its colours; null outside the Aurora look. */
@Stable
internal class AuroraAmbient(val engine: AuroraEngine, val scene: GlassScene, val palette: AuroraPalette, val look: AuroraLook, val compact: Boolean)

internal val LocalAurora = compositionLocalOf<AuroraAmbient?> { null }

/** The pieces a shared element (the album art) needs to fly between two screens. */
@OptIn(ExperimentalSharedTransitionApi::class)
internal class SharedStage(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

internal val LocalSharedStage = compositionLocalOf<SharedStage?> { null }

/** The album art's place, on whichever screen: the same picture flies from one to the other. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedArt(key: String = "art"): Modifier {
    val stage = LocalSharedStage.current ?: return this
    if (LocalCalm.current) return this
    return with(stage.shared) {
        this@sharedArt.sharedElement(rememberSharedContentState(key), stage.visibility, boundsTransform = { _, _ -> Motion.screen() })
    }
}

/**
 * The surface of what floats over the screen (banners, the assistant, a call): strong glass in the
 * Aurora look, [solid] as before anywhere else.
 */
internal fun Modifier.floatingSurface(shape: Shape): Modifier = composed {
    val over = LocalOverScene.current
    if (over == null) clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
    else clip(shape).glass(over, LocalGlassLight.current, shape, GlassTint.of(isNightScheme(), over = true))
}

/** Whether the scheme now applied is a dark one, by its text. */
@Composable
internal fun isNightScheme(): Boolean = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
