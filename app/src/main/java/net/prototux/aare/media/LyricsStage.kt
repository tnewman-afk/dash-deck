// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.media

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import net.prototux.aare.R
import net.prototux.aare.audio.PcmTap
import net.prototux.aare.audio.Spectrum
import net.prototux.aare.ui.car.aurora.AuroraAmbient
import net.prototux.aare.ui.car.aurora.IconKey
import net.prototux.aare.ui.car.aurora.LocalCalm
import net.prototux.aare.ui.car.aurora.Motion
import net.prototux.aare.ui.car.aurora.PlayKey
import net.prototux.aare.ui.car.aurora.WaveBar
import net.prototux.aare.ui.car.aurora.hsv
import net.prototux.aare.ui.car.carClickable

/** Bands of the stage's visualizer. */
internal const val STAGE_BANDS = 36

private val INK = Color.White

/**
 * The song as a stage: its cover, title and controls to one side, its words large on the other with
 * the line being sung lit, and the sound itself rising along the bottom. All of it stands in the
 * cover's own light, which is always dark enough for white words, by day too. For a parked car.
 */
@Composable
internal fun LyricsStage(
    hub: DefaultMediaHub, source: PlaybackSource, state: SourceState, info: PlaybackInfo, app: MediaApp, aurora: AuroraAmbient, frames: SpectrumFrames,
    playFocus: FocusRequester, library: (() -> Unit)?, close: () -> Unit,
) {
    val look = aurora.look
    var tries by remember { mutableIntStateOf(0) }
    val lyrics by produceState<Lyrics>(LyricsSource.cached(info) ?: Lyrics.Loading, info.title, info.artist, look.lyrics, tries) {
        value = LyricsSource.cached(info) ?: Lyrics.Loading
        if (look.lyrics) value = LyricsSource.load(info)
    }
    val worded = !look.lyrics || lyrics !is Lyrics.NoneFound && lyrics !is Lyrics.Instrumental
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(28.dp))) {
        val area = maxHeight
        val across = maxWidth
        CoverLight(info.art, aurora)
        // With no words to show, the sound has the stage.
        val rise by animateDpAsState(area * (if (worded) 0.30f else 0.58f), tween(700), label = "rise")
        CoverBars(frames, aurora, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(rise))
        if (maxHeight > maxWidth) Column(Modifier.fillMaxSize().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(132.dp)) { Cover(hub, source, state, info, driving = false, size = 132.dp, fullScreen = false) }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f)) { Names(info, big = true) }
                Keys(library, close)
            }
            Words(lyrics, look.lyrics, info, state.canSeek, hub, big = true, Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), { look.lyrics = true }, { tries++ }) { source.seekTo(it) }
            Progress(source, state, info)
            Transport(source, state, playFocus, 96.dp, 80.dp)
        } else Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 14.dp)) {
            val low = area < 520.dp
            val side = (across * 0.34f).coerceIn(228.dp, 440.dp)
            // What is under and over the cover needs this much; the cover takes the rest.
            val cover = minOf(side, area - (if (low) 278.dp else 350.dp)).coerceAtLeast(96.dp)
            Column(Modifier.width(side).fillMaxHeight().padding(vertical = if (low) 8.dp else 22.dp), verticalArrangement = Arrangement.Center) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppBadge(app, 28)
                    Spacer(Modifier.weight(1f))
                    Keys(library, close)
                }
                Box(Modifier.size(cover)) { Cover(hub, source, state, info, driving = false, size = cover, fullScreen = false) }
                Spacer(Modifier.height(if (low) 10.dp else 22.dp))
                Names(info, big = !low)
                Progress(source, state, info)
                Transport(source, state, playFocus, if (low) 78.dp else 100.dp, if (low) 64.dp else 80.dp)
            }
            Spacer(Modifier.width(if (low) 20.dp else 44.dp))
            Words(lyrics, look.lyrics, info, state.canSeek, hub, big = !low, Modifier.weight(1f).fillMaxHeight(), { look.lyrics = true }, { tries++ }) { source.seekTo(it) }
        }
    }
}

// ---------------------------------------------------------------- the song's side

@Composable
private fun Keys(library: (() -> Unit)?, close: () -> Unit) {
    if (library != null) IconKey(Icons.Rounded.LibraryMusic, stringResource(R.string.media_action_browse), INK, 56.dp, onClick = library)
    IconKey(Icons.Rounded.MusicNote, stringResource(R.string.media_now_playing_label), INK, 56.dp, onClick = close)
}

@Composable
private fun Names(info: PlaybackInfo, big: Boolean) {
    AnimatedContent(info.title to info.artist, transitionSpec = { fadeIn(tween(320, 90)) togetherWith fadeOut(tween(140)) }, label = "names") { (title, artist) ->
        Column {
            Text(title, Modifier.fillMaxWidth().basicMarquee(iterations = 3, repeatDelayMillis = 3_000), color = INK, maxLines = 1,
                style = (if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge).copy(fontWeight = FontWeight.ExtraBold))
            if (artist.isNotEmpty()) Text(artist, color = INK.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Progress(source: PlaybackSource, state: SourceState, info: PlaybackInfo) {
    if (info.durationMs <= 0) return
    val now by rememberPosition(info)
    // Where a finger or the knob sent it, until the player says so itself.
    var held by remember(info.title) { mutableLongStateOf(-1L) }
    LaunchedEffect(held, info.sampledAtMs) { if (held >= 0) { delay(1_200); held = -1L } }
    val at = if (held >= 0) held else now
    val seek = { ms: Long -> held = ms; source.seekTo(ms) }
    WaveBar({ at.toFloat() / info.durationMs }, info.playing, INK, INK.copy(alpha = 0.22f), Modifier.fillMaxWidth().height(36.dp), stroke = 5.dp,
        onStep = if (state.canSeek) ({ step -> seek(knobSeekTarget(at, step, info.durationMs)) }) else null,
        onSeek = if (state.canSeek) ({ f -> seek((f * info.durationMs).toLong()) }) else null)
}

@Composable
private fun Transport(source: PlaybackSource, state: SourceState, playFocus: FocusRequester, play: Dp, skip: Dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        IconKey(Icons.Rounded.SkipPrevious, stringResource(R.string.media_action_previous), INK, skip, state.canPrevious) { source.previous() }
        PlayKey(state.showPause, play, INK, Modifier.focusRequester(playFocus)) { source.playPause() }
        IconKey(Icons.Rounded.SkipNext, stringResource(R.string.media_action_next), INK, skip, state.canNext) { source.next() }
    }
}

// ---------------------------------------------------------------- the words

@Composable
private fun Words(
    lyrics: Lyrics, on: Boolean, info: PlaybackInfo, canSeek: Boolean, hub: DefaultMediaHub, big: Boolean, modifier: Modifier,
    turnOn: () -> Unit, retry: () -> Unit, seek: (Long) -> Unit,
) {
    val note = MaterialTheme.typography.titleMedium
    Crossfade(if (on) lyrics else null, modifier, tween(420), label = "words") { l ->
        Box(Modifier.fillMaxSize()) {
            when (l) {
                is Lyrics.Synced -> SungLines(l.lines, info, canSeek, hub, big, seek)
                is Lyrics.Plain -> PlainLines(l.lines, big)
                Lyrics.Loading -> Waiting(big)
                null -> Notice(stringResource(R.string.aurora_lyrics_ask), stringResource(R.string.aurora_lyrics_ask_text), stringResource(R.string.aurora_lyrics_turn_on), turnOn)
                Lyrics.Failed -> Notice(stringResource(R.string.aurora_lyrics_failed), null, stringResource(R.string.media_action_retry), retry)
                Lyrics.NoneFound, Lyrics.Instrumental -> Text(stringResource(if (l == Lyrics.Instrumental) R.string.aurora_lyrics_instrumental else R.string.aurora_lyrics_none),
                    Modifier.align(Alignment.TopCenter).padding(top = 40.dp), style = note, color = INK.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun Notice(title: String, text: String?, action: String, onAction: () -> Unit) = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = INK)
    if (text != null) Text(text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = INK.copy(alpha = 0.7f))
    Box(Modifier.padding(top = 16.dp)) { Pill(action, selected = true, onClick = onAction) }
}

/** Lines still on their way: their places, breathing. */
@Composable
private fun Waiting(big: Boolean) {
    var up by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { up = !up; delay(900) } }
    val a by animateFloatAsState(if (up) 0.20f else 0.08f, tween(900), label = "wait")
    Canvas(Modifier.fillMaxSize()) {
        val h = (if (big) 34.dp else 24.dp).toPx()
        listOf(0.82f, 0.60f, 0.74f, 0.42f).forEachIndexed { i, w ->
            drawRoundRect(INK.copy(alpha = a * (1f - i * 0.18f)), Offset(0f, size.height * 0.30f + i * h * 2f), Size(size.width * w, h), CornerRadius(h / 2))
        }
    }
}

private fun wordStyle(big: Boolean) = TextStyle(fontSize = if (big) 40.sp else 27.sp, lineHeight = if (big) 50.sp else 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp)

/** Where in the song the car's speakers are now: what the phone plays reaches them a moment later. */
private fun heardAt(info: PlaybackInfo, hub: DefaultMediaHub): Long {
    val behind = if (PcmTap.format.value == null) 0L else (PcmTap.ring?.leadMs(SystemClock.elapsedRealtime()) ?: 0L) + hub.settings.visualizerDelayMs
    return positionNow(info) - (if (info.playing) behind else 0L)
}

/** Which of [lines] is being sung, changing on the moment itself rather than at the next look at the clock. */
@Composable
private fun rememberSungLine(lines: List<LyricLine>, info: PlaybackInfo, hub: DefaultMediaHub) = produceState(lineAt(lines, heardAt(info, hub) + EARLY_MS), lines, info) {
    while (true) {
        val t = heardAt(info, hub) + EARLY_MS
        value = lineAt(lines, t)
        if (!info.playing) break
        // Looked at again now and then: how far the car is behind moves a little.
        delay(((lines.getOrNull(value + 1)?.atMs ?: Long.MAX_VALUE) - t).coerceIn(16, 400))
    }
}

/** The line lights up as it is about to be sung: the eye gets there with the voice. */
private const val EARLY_MS = 160L

/** Left alone for this long after a drag, the words go back to the song. */
private const val BROWSE_MS = 3_500L

@Composable
private fun SungLines(lines: List<LyricLine>, info: PlaybackInfo, canSeek: Boolean, hub: DefaultMediaHub, big: Boolean, seek: (Long) -> Unit) {
    val current by rememberSungLine(lines, info, hub)
    val calm = LocalCalm.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The line being sung always stands here, a third of the way down.
        val stand = maxHeight * 0.30f
        val list = rememberLazyListState(current.coerceAtLeast(0))
        val dragged by list.interactionSource.collectIsDraggedAsState()
        var browsing by remember { mutableStateOf(false) }
        LaunchedEffect(dragged) { if (dragged) browsing = true else if (browsing) { delay(BROWSE_MS); browsing = false } }
        LaunchedEffect(current, browsing) { if (!browsing) list.glideTo(current.coerceAtLeast(0), calm) }
        val style = wordStyle(big)
        val glow = with(LocalDensity.current) { 18.dp.toPx() }
        LazyColumn(Modifier.fillMaxSize().stageEdges(), list, contentPadding = PaddingValues(top = stand, bottom = maxHeight - stand)) {
            itemsIndexed(lines, key = { i, _ -> i }) { i, line ->
                val away = i - current
                val lit by animateFloatAsState(if (away == 0) 1f else 0f, if (calm) tween(120) else spring(dampingRatio = 0.75f, stiffness = 180f), label = "lit")
                val dim by animateFloatAsState(when { browsing -> 0.62f; away < 0 -> 0.26f; away <= 1 -> 0.50f; else -> 0.36f }, tween(450), label = "dim")
                val haze by animateFloatAsState(if (calm || browsing || away == 0) 0f else (abs(away) - 0.4f).coerceAtMost(3f) * 0.85f, tween(450), label = "haze")
                val shape = RoundedCornerShape(16.dp)
                Box(Modifier.fillMaxWidth().clip(shape).carClickable(shape, enabled = canSeek) { seek(line.atMs) }.padding(vertical = if (big) 12.dp else 8.dp).graphicsLayer {
                    alpha = dim + (1f - dim) * lit.coerceIn(0f, 1f)
                    val s = 0.92f + 0.08f * lit
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    val r = haze * density
                    renderEffect = if (r > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurEffect(r, r, TileMode.Decal) else null
                }) {
                    if (line.text.isEmpty()) Rest(line.atMs, lines.getOrNull(i + 1)?.atMs ?: line.atMs, away == 0, info, hub, big)
                    else Text(line.text, Modifier.padding(end = 6.dp), color = INK, style = if (away == 0) style.copy(shadow = Shadow(INK.copy(alpha = 0.45f), Offset.Zero, glow)) else style)
                }
            }
        }
    }
}

/** Brings line [i] to where the sung line stands. */
private suspend fun LazyListState.glideTo(i: Int, calm: Boolean) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
    if (item == null || calm) scrollToItem(i) else animateScrollBy(item.offset.toFloat(), tween(620, easing = Motion.Emphasized))
}

/** A rest in the singing: three dots that fill up until the next line. */
@Composable
private fun Rest(from: Long, to: Long, now: Boolean, info: PlaybackInfo, hub: DefaultMediaHub, big: Boolean) {
    val done by produceState(0f, now, info) {
        while (now) {
            value = ((heardAt(info, hub) + EARLY_MS - from).toFloat() / max(1L, to - from)).coerceIn(0f, 1f)
            if (!info.playing) break
            delay(66)
        }
    }
    val d = if (big) 18.dp else 13.dp
    Canvas(Modifier.size(d * 5, d * 2)) {
        val r = d.toPx() / 2
        for (k in 0..2) {
            val f = (done * 3f - k).coerceIn(0f, 1f)
            drawCircle(INK.copy(alpha = 0.30f + 0.70f * f), r * (0.72f + 0.28f * f), Offset(r + k * r * 3.4f, size.height / 2))
        }
    }
}

/** The words without their times: to read at one's own pace. */
@Composable
private fun PlainLines(lines: List<String>, big: Boolean) = LazyColumn(Modifier.fillMaxSize().stageEdges(), contentPadding = PaddingValues(top = 40.dp, bottom = 150.dp)) {
    item { Text(stringResource(R.string.aurora_lyrics_plain), Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.labelLarge, color = INK.copy(alpha = 0.55f)) }
    itemsIndexed(lines) { _, line -> Text(line, Modifier.padding(vertical = 3.dp), color = INK.copy(alpha = 0.86f), style = wordStyle(big).let { it.copy(fontSize = it.fontSize * 0.8f, lineHeight = it.lineHeight * 0.8f) }) }
}

/** The words come and go in the dark: quickly at the top, slowly where the sound rises at the bottom. */
private fun Modifier.stageEdges(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.16f to Color.Black, 0.62f to Color.Black, 0.86f to Color.Transparent), blendMode = BlendMode.DstIn)
}

// ---------------------------------------------------------------- the light and the sound

/** The cover far out of focus, twice, turning slowly against itself. */
@Composable
private fun CoverLight(art: Bitmap?, aurora: AuroraAmbient) {
    val soft by produceState<ImageBitmap?>(null, art) { value = art?.let { withContext(Dispatchers.Default) { softCover(it) } } }
    val ground = aurora.palette.backdrop(true)
    Crossfade(soft, Modifier.fillMaxSize(), tween(900), label = "cover-light") { picture ->
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") aurora.scene.tick
            val t = aurora.engine.time
            val beat = aurora.engine.pulse
            if (picture == null) drawRect(Brush.linearGradient(listOf(ground[0], ground[2], ground[4])))
            else {
                // Big enough that no corner shows, whichever way it is turned.
                val reach = kotlin.math.hypot(size.width, size.height) * (1.12f + 0.05f * beat)
                fun turned(by: Float, at: Offset, alpha: Float) = rotate(by, center + at) {
                    drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height),
                        IntOffset((center.x + at.x - reach / 2).toInt(), (center.y + at.y - reach / 2).toInt()), IntSize(reach.toInt(), reach.toInt()), alpha, filterQuality = FilterQuality.High)
                }
                turned(t * 2.1f, Offset.Zero, 1f)
                turned(120f - t * 3.3f, Offset(size.width * 0.10f, 0f), 0.5f)
            }
            // Deeper behind the words and along the bottom, where the sound is.
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.22f)))
            drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.38f)))
        }
    }
}

/** [art] as a small, smooth, dark picture: a wash of its colours that white words can stand on. */
internal fun softCover(art: Bitmap): ImageBitmap? = runCatching {
    val plain = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
    val small = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(plain, 64, 64, true), SOFT, SOFT, true)
    val px = IntArray(SOFT * SOFT)
    small.getPixels(px, 0, SOFT, 0, 0, SOFT, SOFT)
    washed(px, SOFT)
    val out = Bitmap.createBitmap(SOFT, SOFT, Bitmap.Config.ARGB_8888)
    out.setPixels(px, 0, SOFT, 0, 0, SOFT, SOFT)
    out.asImageBitmap()
}.getOrNull()

private const val SOFT = 48

/** The brightest a wash may be (relative luminance): white on it still has a contrast above 5. */
internal const val WASH_MAX_LUMINANCE = 0.14f

/** Blurs the [n] by [n] pixels of [px], makes their colours fuller and holds back what is too bright. */
internal fun washed(px: IntArray, n: Int) {
    val ch = Array(3) { c -> FloatArray(px.size) { (px[it] shr (16 - 8 * c) and 0xFF) / 255f } }
    val tmp = FloatArray(px.size)
    for (v in ch) repeat(3) {
        // A box blur each way, three times over: as good as round.
        for (y in 0 until n) for (x in 0 until n) { var s = 0f; for (k in -BLUR..BLUR) s += v[y * n + (x + k).coerceIn(0, n - 1)]; tmp[y * n + x] = s / (2 * BLUR + 1) }
        for (y in 0 until n) for (x in 0 until n) { var s = 0f; for (k in -BLUR..BLUR) s += tmp[(y + k).coerceIn(0, n - 1) * n + x]; v[y * n + x] = s / (2 * BLUR + 1) }
    }
    fun linear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    for (i in px.indices) {
        val grey = 0.2126f * ch[0][i] + 0.7152f * ch[1][i] + 0.0722f * ch[2][i]
        val c = FloatArray(3) { (grey + (ch[it][i] - grey) * 1.6f).coerceIn(0f, 1f) }
        var tries = 0
        while (0.2126f * linear(c[0]) + 0.7152f * linear(c[1]) + 0.0722f * linear(c[2]) > WASH_MAX_LUMINANCE && tries++ < 60) for (k in 0..2) c[k] *= 0.95f
        px[i] = (0xFF shl 24) or ((c[0] * 255).toInt() shl 16) or ((c[1] * 255).toInt() shl 8) or (c[2] * 255).toInt()
    }
}

private const val BLUR = 4

/**
 * The sound as a row of lights along the bottom, low notes in the middle, in the cover's colours.
 * [pale]: how far towards white, for standing on the cover itself rather than on its dark wash.
 * [bend]: how much quiet sound is held down; lower lifts it, for a small place.
 */
@Composable
internal fun CoverBars(frames: SpectrumFrames, aurora: AuroraAmbient, modifier: Modifier, pale: Float = 0f, opacity: Float = 1f, bend: Float = 1.7f) {
    val shown by animateFloatAsState(if (frames.hasSound) 1f else 0f, tween(700), label = "bars")
    if (shown <= 0.01f) return
    // Fuller than the cover itself where it has any colour: thin lights look paler than they are.
    val colors = remember(aurora.palette, pale) {
        val p = aurora.palette
        List(3) { i -> hsv(p.hues[i % p.hues.size], if (p.saturation < 0.18f) p.saturation else (p.saturation * 1.15f).coerceIn(0.50f, 0.85f), 1f).let { androidx.compose.ui.graphics.lerp(it, Color.White, pale) } }
    }
    Canvas(modifier.graphicsLayer { alpha = shown * opacity }) {
        @Suppress("UNUSED_EXPRESSION") frames.tick
        val bars = frames.bars[0]
        val n = bars.size
        val slots = n * 2 - 1
        val pitch = size.width / slots
        val w = pitch * 0.56f
        for (s in 0 until slots) {
            val band = abs(s - (n - 1))
            val v = ((bars[band] - Spectrum.FLOOR_DB) / -Spectrum.FLOOR_DB).coerceIn(0f, 1f)
            val h = max(w, v.pow(bend) * size.height * 0.94f)
            val f = band / (n - 1f)
            val c = if (f < 0.5f) androidx.compose.ui.graphics.lerp(colors[0], colors[1], f * 2) else androidx.compose.ui.graphics.lerp(colors[1], colors[2], f * 2 - 1)
            val top = size.height - h
            drawRoundRect(Brush.verticalGradient(listOf(c.copy(alpha = 0.95f), c.copy(alpha = 0.22f + 0.5f * pale)), startY = top, endY = size.height),
                Offset(s * pitch + (pitch - w) / 2, top), Size(w, h + w), CornerRadius(w / 2))
        }
    }
}
