package net.prototux.aare.media

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics as LyricsIcon
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.prototux.aare.R
import net.prototux.aare.audio.Spectrum
import net.prototux.aare.ui.car.aurora.AuroraAmbient
import net.prototux.aare.ui.car.aurora.IconKey
import net.prototux.aare.ui.car.aurora.LocalCalm
import net.prototux.aare.ui.car.aurora.Motion
import net.prototux.aare.ui.car.aurora.PlayKey
import net.prototux.aare.ui.car.aurora.WaveBar
import net.prototux.aare.ui.car.aurora.bouncy
import net.prototux.aare.ui.car.aurora.fadingEdges
import net.prototux.aare.ui.car.aurora.sharedArt
import net.prototux.aare.ui.car.aurora.slideFade
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.theme.LocalCarDimens

/** What fills the player's side: the song, its words or what comes next. */
private enum class Side { SONG, LYRICS, QUEUE }

/**
 * Now playing in the Aurora look: the cover afloat on its own light, over the backdrop it coloured.
 * A flick on the cover changes the song, the line of its progress waves as it plays, and (parked)
 * the sound itself rolls along the bottom of the screen. Lyrics and the queue take the song's side.
 */
@Composable
internal fun AuroraNowPlaying(
    hub: DefaultMediaHub, source: PlaybackSource, state: SourceState, info: PlaybackInfo, app: MediaApp, driving: Boolean, aurora: AuroraAmbient,
    playFocus: FocusRequester, setView: (MediaView) -> Unit,
) {
    var side by remember { mutableStateOf(Side.SONG) }
    // Words to read are for a parked car, and a queue can empty.
    if ((driving && side == Side.LYRICS) || (side == Side.QUEUE && state.queue.isEmpty())) side = Side.SONG
    androidx.activity.compose.BackHandler(enabled = side != Side.SONG) { side = Side.SONG }
    val calm = LocalCalm.current
    val reactive = aurora.look.reactive && !driving && !calm
    val frames = rememberSpectrumFrames(BANDS, stereo = false, running = reactive && info.playing && !hub.visualFullScreen,
        delayMs = { hub.settings.visualizerDelayMs }, verboseLog = false, fallDbPerSec = 60f)
    LaunchedEffect(frames, reactive) {
        // The bass moves the backdrop's light.
        try { snapshotFlow { frames.tick }.collect { aurora.engine.pulse += (bass(frames) - aurora.engine.pulse) * 0.35f } } finally { aurora.engine.pulse = 0f }
    }
    val now by rememberPosition(info)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (reactive) Horizon(frames, aurora, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * 0.46f))
        val portrait = maxHeight > maxWidth
        val low = maxHeight < 520.dp
        val cover: @Composable (Dp) -> Unit = { s -> Cover(hub, source, state, info, driving, s) }
        val panel: @Composable (Modifier) -> Unit = { m ->
            AnimatedContent(side, m, transitionSpec = {
                (fadeIn(tween(260, 70)) + scaleIn(Motion.settle(), 0.94f)) togetherWith (fadeOut(tween(150)) + scaleOut(tween(200), 1.04f))
            }, label = "side") { shown ->
                when (shown) {
                    Side.SONG -> Song(hub, source, state, info, app, driving, low, { now }, playFocus, setView) { side = it.toSide() }
                    Side.LYRICS -> LyricsPane(aurora, source, info, state.canSeek, { now }) { side = Side.SONG }
                    Side.QUEUE -> QueuePane(source, state, driving) { side = Side.SONG }
                }
            }
        }
        val tall = minOf(maxWidth - 48.dp, maxHeight * 0.42f)
        if (portrait) Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val s = tall
            Box(Modifier.size(s)) { cover(s) }
            Spacer(Modifier.height(24.dp))
            panel(Modifier.weight(1f).fillMaxWidth())
        } else {
            val s = minOf(maxHeight * (if (low) 0.66f else 0.70f), maxWidth * 0.42f)
            Row(Modifier.fillMaxSize().padding(start = if (low) 18.dp else 36.dp, end = if (low) 14.dp else 32.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(s)) { cover(s) }
                Spacer(Modifier.width(if (low) 26.dp else 48.dp))
                // On a very wide screen the controls stay together, within a glance of each other.
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.CenterStart) { panel(Modifier.widthIn(max = 760.dp).fillMaxSize()) }
            }
        }
    }
}

private fun Int.toSide() = Side.entries[this]

/** The song's position, between the player's reports. */
@Composable
private fun rememberPosition(info: PlaybackInfo) = produceState(positionNow(info), info) {
    while (true) { value = positionNow(info); if (!info.playing) break; delay(200) }
}

private fun positionNow(info: PlaybackInfo): Long {
    val raw = if (info.playing) info.positionMs + (SystemClock.elapsedRealtime() - info.sampledAtMs) else info.positionMs
    return if (info.durationMs > 0) raw.coerceIn(0, info.durationMs) else raw.coerceAtLeast(0)
}

// ---------------------------------------------------------------- the cover

/**
 * The cover, lit from behind by itself. It leans after the finger and flies off to the next or
 * previous song; paused, it settles back a little.
 */
@Composable
private fun Cover(hub: DefaultMediaHub, source: PlaybackSource, state: SourceState, info: PlaybackInfo, driving: Boolean, size: Dp) {
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val rest by animateFloatAsState(if (info.playing) 1f else 0.90f, spring(dampingRatio = 0.6f, stiffness = 170f), label = "rest")
    val latest by rememberUpdatedState(state)
    val shape = RoundedCornerShape(size * 0.085f)
    // A new song with nobody dragging: the cover arrives from where it was sent for.
    var sent by remember { mutableIntStateOf(1) }
    val track = info.title to info.artist
    var seen by remember { mutableStateOf(track) }
    LaunchedEffect(track) {
        if (seen == track) return@LaunchedEffect
        seen = track
        x.snapTo(sent * 0.55f)
        x.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 190f))
        sent = 1
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        val w = this.size.width.toFloat().coerceAtLeast(1f)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var d = 0f
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); d = over } ?: return@awaitEachGesture
            horizontalDrag(start.id) { c -> d += c.position.x - c.previousPosition.x; c.consume(); scope.launch { x.snapTo(d / w) } }
            val go = when { d < -w * 0.22f && latest.canNext -> 1; d > w * 0.22f && latest.canPrevious -> -1; else -> 0 }
            scope.launch {
                if (go == 0) { x.animateTo(0f, Motion.bounce()); return@launch }
                sent = go
                if (go > 0) source.next() else source.previous()
                x.animateTo(-go * 1.25f, tween(200))
                // The same song again (a "previous" that starts it over) brings the cover back too.
                delay(650)
                if (x.value == -go * 1.25f) { x.snapTo(go * 0.55f); x.animateTo(0f, Motion.settle()) }
            }
        }
    }, contentAlignment = Alignment.Center) {
        // Its light: the picture itself, far out of focus, a little lower.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Crossfade(info.art, Modifier.fillMaxSize().offset(y = size * 0.06f).graphicsLayer {
            // Modulated: a layer of its own would cut the light off at the cover's edges.
            compositingStrategy = CompositingStrategy.ModulateAlpha
            val s = 1.06f * rest; scaleX = s; scaleY = s; alpha = 0.85f * (1f - abs(x.value)).coerceIn(0f, 1f); translationX = x.value * this.size.width
        }, animationSpec = tween(700), label = "light") { art ->
            if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.fillMaxSize().blur(size * 0.13f, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().graphicsLayer {
            val v = x.value
            translationX = v * this.size.width
            rotationY = v * 26f
            rotationZ = v * 3f
            cameraDistance = 16f * density
            transformOrigin = TransformOrigin(0.5f, 0.6f)
            val s = rest * (1f - 0.14f * abs(v).coerceAtMost(1f)); scaleX = s; scaleY = s
            alpha = (1.35f - abs(v)).coerceIn(0f, 1f)
        }.sharedArt().clip(shape)) {
            Crossfade(info.art, Modifier.fillMaxSize(), animationSpec = tween(420), label = "cover") { art ->
                if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, Modifier.size(size * 0.36f), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
                }
            }
            // Light along the top edge, as on glass.
            Canvas(Modifier.fillMaxSize()) {
                val r = this.size.width * 0.085f
                drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.42f), 0.25f to Color.White.copy(alpha = 0.06f), 1f to Color.White.copy(alpha = 0.10f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(2.dp.toPx()))
            }
        }
        if (hub.settings.visualizerFullScreen && !driving && info.playing) Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))) {
            IconKey(Icons.Rounded.Fullscreen, stringResource(R.string.visualizer_full_screen), Color.White, 64.dp) { hub.visualFullScreen = true }
        }
    }
}

// ---------------------------------------------------------------- the song

@Composable
private fun Song(
    hub: DefaultMediaHub, source: PlaybackSource, state: SourceState, info: PlaybackInfo, app: MediaApp, driving: Boolean, low: Boolean, now: () -> Long,
    playFocus: FocusRequester, setView: (MediaView) -> Unit, show: (Int) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val touch = LocalCarDimens.current.touchTarget
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppBadge(app, 30)
            Spacer(Modifier.width(10.dp))
            Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!driving) RoundKey(Icons.Rounded.LyricsIcon, stringResource(R.string.aurora_lyrics)) { show(Side.LYRICS.ordinal) }
            if (state.queue.isNotEmpty()) RoundKey(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.media_queue_title)) { show(Side.QUEUE.ordinal) }
            RoundKey(Icons.Rounded.LibraryMusic, stringResource(R.string.media_action_browse)) { setView(MediaView.BROWSE) }
        }
        state.error?.let { ErrorCard(it, Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
        Spacer(Modifier.height(if (low) 8.dp else 18.dp))
        AnimatedContent(Triple(info.title, info.artist, info.album), transitionSpec = { slideFade() }, label = "words") { (title, artist, album) ->
            Column {
                Text(title, Modifier.fillMaxWidth().basicMarquee(iterations = if (driving) 1 else 4, repeatDelayMillis = 2_500), maxLines = 1, color = ink,
                    style = if (low) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall)
                if (artist.isNotEmpty()) Text(artist, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = ink.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (album.isNotEmpty() && !low) Text(album, style = MaterialTheme.typography.bodyMedium, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(if (low) 6.dp else 16.dp))
        if (info.durationMs > 0) {
            // Where the knob or a finger sent it, until the player says so itself.
            var held by remember(info.title) { mutableLongStateOf(-1L) }
            LaunchedEffect(held, info.sampledAtMs) { if (held >= 0) { delay(1_200); held = -1L } }
            val at = if (held >= 0) held else now()
            val seek = { ms: Long -> held = ms; source.seekTo(ms) }
            WaveBar({ at.toFloat() / info.durationMs }, info.playing, MaterialTheme.colorScheme.primary, ink.copy(alpha = 0.20f), Modifier.fillMaxWidth().height(44.dp), stroke = 7.dp,
                onStep = if (state.canSeek) ({ step -> seek(knobSeekTarget(at, step, info.durationMs)) }) else null,
                onSeek = if (state.canSeek) ({ f -> seek((f * info.durationMs).toLong()) }) else null)
            Row(Modifier.fillMaxWidth()) {
                val times = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                Text(formatTime(at), style = times, color = soft)
                Spacer(Modifier.weight(1f))
                Text("-" + formatTime((info.durationMs - at).coerceAtLeast(0)), style = times, color = soft)
            }
        }
        Spacer(Modifier.height(if (low) 2.dp else 12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val play = if (low) 96.dp else 112.dp
            val slots = ((maxWidth - play - touch * 2) / touch).toInt().coerceAtLeast(0)
            val row = transportRow(state.actions, slots, state.canPrevious, state.canNext, state.reservePrevious, state.reserveNext)
            Row(Modifier.widthIn(max = if (row.left.isEmpty() && row.right.isEmpty()) 460.dp else 760.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                row.left.forEach { ActionButton(hub, it) }
                row.previous?.let { ActionButton(hub, it) } ?: IconKey(Icons.Rounded.SkipPrevious, stringResource(R.string.media_action_previous), ink, touch + 6.dp, state.canPrevious) { source.previous() }
                PlayKey(state.showPause, play, MaterialTheme.colorScheme.primary, Modifier.focusRequester(playFocus)) { source.playPause() }
                row.next?.let { ActionButton(hub, it) } ?: IconKey(Icons.Rounded.SkipNext, stringResource(R.string.media_action_next), ink, touch + 6.dp, state.canNext) { source.next() }
                row.right.forEach { ActionButton(hub, it) }
            }
        }
    }
}

@Composable
private fun RoundKey(icon: ImageVector, label: String, onClick: () -> Unit) = IconKey(icon, label, MaterialTheme.colorScheme.onSurface, 68.dp, onClick = onClick)

// ---------------------------------------------------------------- the lyrics

/** The song's words, the line being sung large and sharp, the others waiting out of focus. A tap on a line goes there. */
@Composable
private fun LyricsPane(aurora: AuroraAmbient, source: PlaybackSource, info: PlaybackInfo, canSeek: Boolean, now: () -> Long, close: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val look = aurora.look
    var tries by remember { mutableIntStateOf(0) }
    val lyrics by produceState<Lyrics>(LyricsSource.cached(info) ?: Lyrics.Loading, info.title, info.artist, look.lyrics, tries) {
        if (!look.lyrics) return@produceState
        value = LyricsSource.cached(info) ?: Lyrics.Loading
        value = LyricsSource.load(info)
    }
    Column(Modifier.fillMaxSize()) {
        PaneTitle(stringResource(R.string.aurora_lyrics), close)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val l = lyrics
            when {
                !look.lyrics -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    Text(stringResource(R.string.aurora_lyrics_ask), style = MaterialTheme.typography.titleMedium, color = ink)
                    Text(stringResource(R.string.aurora_lyrics_ask_text), Modifier.padding(top = 6.dp, bottom = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Pill(stringResource(R.string.aurora_lyrics_turn_on), selected = true, onClick = { look.lyrics = true })
                }
                l is Lyrics.Synced -> LyricLines(l.lines, canSeek, now) { source.seekTo(it) }
                l == Lyrics.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(48.dp))
                else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    Text(stringResource(if (l == Lyrics.Failed) R.string.aurora_lyrics_failed else R.string.aurora_lyrics_none), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (l == Lyrics.Failed) Box(Modifier.padding(top = 14.dp)) { Pill(stringResource(R.string.media_action_retry), selected = true, onClick = { tries++ }) }
                }
            }
        }
    }
}

@Composable
private fun LyricLines(lines: List<LyricLine>, canSeek: Boolean, now: () -> Long, seek: (Long) -> Unit) {
    // A little early: the eye should be on the line as it starts.
    val current = lineAt(lines, now() + 180)
    val list = rememberLazyListState()
    val calm = LocalCalm.current
    LaunchedEffect(current) {
        if (list.isScrollInProgress) return@LaunchedEffect
        val to = current.coerceAtLeast(0)
        val off = -(list.layoutInfo.viewportSize.height * 0.26f).toInt()
        if (calm) list.scrollToItem(to, off) else list.animateScrollToItem(to, off)
    }
    val ink = MaterialTheme.colorScheme.onSurface
    LazyColumn(Modifier.fillMaxSize().fadingEdges(), list, contentPadding = PaddingValues(top = 10.dp, bottom = 180.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(lines) { i, line ->
            val away = abs(i - current)
            val on by animateFloatAsState(if (i == current) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 200f), label = "line")
            val haze by animateFloatAsState(if (calm || list.isScrollInProgress && away > 2) 0f else (away - 1).coerceIn(0, 4) * 0.9f, tween(400), label = "haze")
            val shape = RoundedCornerShape(18.dp)
            Text(line.text.ifEmpty { "♪" }, style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 36.sp), color = ink,
                modifier = Modifier.fillMaxWidth().clip(shape).carClickable(shape, enabled = canSeek) { seek(line.atMs) }.padding(horizontal = 6.dp, vertical = 9.dp).graphicsLayer {
                    alpha = 0.40f + 0.60f * on.coerceIn(0f, 1f)
                    val s = 0.90f + 0.10f * on
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    val r = haze * density
                    renderEffect = if (r > 0.6f) BlurEffect(r, r, TileMode.Decal) else null
                })
        }
    }
}

@Composable
private fun PaneTitle(text: String, close: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    RoundKey(Icons.Rounded.MusicNote, stringResource(R.string.media_now_playing_label), close)
}

// ---------------------------------------------------------------- the queue

@Composable
private fun QueuePane(source: PlaybackSource, state: SourceState, driving: Boolean, close: () -> Unit) {
    val playing = state.queue.indexOfFirst { it.current }.coerceAtLeast(0)
    // While driving: this song and the next few, as on the dashboard's queue card.
    val shown = net.prototux.aare.ui.car.queueShown(state.queue, playing, driving)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (driving) 0 else playing)
    Column(Modifier.fillMaxSize()) {
        PaneTitle(stringResource(R.string.media_queue_title), close)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().fadingEdges(), list, contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(shown, key = { i, e -> "$i:${e.id}" }) { _, e ->
                val shape = RoundedCornerShape(22.dp)
                Row(Modifier.fillMaxWidth().heightIn(min = LocalCarDimens.current.touchTarget).bouncy(0.03f).clip(shape)
                    .background(if (e.current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .carClickable(shape) { source.skipTo(e); close() }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (e.current) { Icon(Icons.Rounded.GraphicEq, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (e.subtitle.isNotEmpty()) Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the sound

private const val BANDS = 18

private fun level(db: Float) = ((db - Spectrum.FLOOR_DB) / -Spectrum.FLOOR_DB).coerceIn(0f, 1f)

private fun bass(f: SpectrumFrames): Float {
    var s = 0f
    for (i in 0 until 4) s += level(f.bars[0][i])
    return if (f.hasSound) (s / 4f).let { it * it } else 0f
}

/** The sound as a range of hills along the bottom, one behind the other, each in one of the cover's colours. */
@Composable
private fun Horizon(frames: SpectrumFrames, aurora: AuroraAmbient, modifier: Modifier) {
    val shown by animateFloatAsState(if (frames.hasSound) 1f else 0f, tween(700), label = "horizon")
    if (shown <= 0.01f) return
    val path = remember { Path() }
    Canvas(modifier.graphicsLayer { alpha = shown }) {
        @Suppress("UNUSED_EXPRESSION") frames.tick
        val bars = frames.bars[0]
        val n = bars.size
        for (layer in 2 downTo 0) {
            val c = aurora.palette.glow(layer)
            val h = size.height * (1f - layer * 0.16f)
            path.rewind()
            path.moveTo(0f, size.height)
            var px = 0f
            var py = size.height
            for (i in -1..n) {
                // Neighbours averaged, and each hill read from a little further along: no two move alike.
                val k = (i + layer * 5).mod(n)
                val v = (level(bars[k]) * 0.5f + level(bars[(k + 1) % n]) * 0.25f + level(bars[(k + n - 1) % n]) * 0.25f)
                val edge = if (i < 0 || i == n) 0.4f else 1f
                val x = size.width * (i + 1f) / (n + 1f)
                val y = size.height - v * v * h * edge * 0.92f
                // Each point only pulls the line towards it, and the line runs through the middles: round hills, no steps.
                if (i < 0) path.lineTo(0f, y) else path.quadraticTo(px, py, (px + x) / 2, (py + y) / 2)
                px = x; py = y
            }
            path.lineTo(size.width, size.height)
            path.close()
            drawPath(path, Brush.verticalGradient(listOf(c.copy(alpha = 0.50f - layer * 0.11f), c.copy(alpha = 0.04f)), startY = size.height - h, endY = size.height))
        }
    }
}
