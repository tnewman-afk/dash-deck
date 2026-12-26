package net.prototux.aare.media

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.prototux.aare.ui.car.aurora.LocalAurora

/**
 * The visualizer behind the dashboard's media card: mono, set up like the others.
 * Runs only while it's on screen and the music plays (leaving the dashboard stops it).
 * [ownCard]: the dashboard's visualizer card, shown whatever the media card's setting.
 *
 * In the Aurora look it is the lyrics screen's row of lights, in the cover's colours; a visualizer
 * card with colours of its own ([bars]) keeps those.
 */
@Composable
internal fun MediaCardVisual(
    hub: DefaultMediaHub,
    modifier: Modifier,
    ownCard: Boolean = false,
    channel: net.prototux.aare.audio.Mix = net.prototux.aare.audio.Mix.MONO,
    bars: String? = null,
) {
    val settings = hub.settings
    @Suppress("UNUSED_EXPRESSION") hub.visualSettings // recompose when they change
    if (!ownCard && !settings.visualizerOnCard) return
    val visual = NowPlayingVisuals.style(settings)
    val playback by hub.playback.collectAsState()
    if (LocalAurora.current != null && bars == null) { CardLights(hub, playback?.playing == true, modifier, channel); return }
    BoxWithConstraints(modifier) {
        val frames = rememberSpectrumFrames(
            bandsFor(maxWidth), stereo = false, running = playback?.playing == true && !hub.visualFullScreen,
            delayMs = { settings.visualizerDelayMs }, verboseLog = false, fallDbPerSec = fallDbPerSec(settings), single = channel,
        )
        // The right channel mirrored, low on the right, as in the stereo visual: a left and a right card side by side read as one.
        val mirror = if (channel == net.prototux.aare.audio.Mix.RIGHT) Modifier.graphicsLayer(scaleX = -1f) else Modifier
        if (frames.hasSound) visual.Content(frames, stereo = false, style = visualStyle(settings, bars), modifier = Modifier.matchParentSize().then(mirror))
    }
}

/** Aurora's own: the sound of what plays as lights, low notes in the middle. */
@Composable
internal fun CardLights(hub: DefaultMediaHub, playing: Boolean, modifier: Modifier, channel: net.prototux.aare.audio.Mix = net.prototux.aare.audio.Mix.MONO) {
    val aurora = LocalAurora.current ?: return
    BoxWithConstraints(modifier) {
        val frames = rememberSpectrumFrames(
            lightBands(maxWidth), stereo = false, running = playing && !hub.visualFullScreen,
            delayMs = { hub.settings.visualizerDelayMs }, verboseLog = false, fallDbPerSec = 60f, single = channel,
        )
        CoverBars(frames, aurora, Modifier.matchParentSize(), pale = 0.45f, bend = 1.25f, opacity = hub.settings.visualizerOpacityPct / 100f)
    }
}

/** Bands for lights [width] wide: each is there twice but the lowest, and wide enough to stay clear in the car's video. */
internal fun lightBands(width: Dp): Int = ((width / 9.dp + 1) / 2).toInt().coerceIn(8, STAGE_BANDS)
