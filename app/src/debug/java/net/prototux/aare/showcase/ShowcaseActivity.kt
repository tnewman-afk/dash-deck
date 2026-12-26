// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.showcase

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import net.prototux.aare.Settings
import net.prototux.aare.audio.PcmTap
import net.prototux.aare.car.NextEvent
import net.prototux.aare.car.Weather
import net.prototux.aare.media.AuroraNowPlaying
import net.prototux.aare.media.CardLights
import net.prototux.aare.media.DefaultMediaHub
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaHub
import net.prototux.aare.media.PlaybackInfo
import net.prototux.aare.media.PlaybackSource
import net.prototux.aare.media.QueueEntry
import net.prototux.aare.media.SourceState
import net.prototux.aare.notify.PhoneGuidance
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarNotice
import net.prototux.aare.ui.car.CarPane
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarSettingsScreen
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.LocalMediaCardBackdrop
import net.prototux.aare.ui.car.NotificationsScreen
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.car.aurora.AuroraLook
import net.prototux.aare.ui.car.aurora.AuroraMood
import net.prototux.aare.ui.car.aurora.LocalAurora
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes

/**
 * The car screen with made-up apps, music and directions, for looking at the design (debug builds
 * only): no car, no player, nothing of the phone's. Set up by the intent, for example
 *
 *     adb shell am start -n app.dashdeck/net.prototux.aare.showcase.ShowcaseActivity
 *         --es screen music --ez night false --ez guiding true --es mood ocean --ei song 2
 */
class ShowcaseActivity : ComponentActivity() {
    private var ui by mutableStateOf(CarUiState())
    private lateinit var player: FakePlayer
    private lateinit var hub: DefaultMediaHub

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        hub = MediaHub(this, lifecycleScope) as DefaultMediaHub
        setUp()
        setContent { key(ui) { Screen() } }
    }

    /** Another scene without starting over (`am start` again). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // "touch only": the screen changes as a driver would change it, with its transition.
        if (intent.hasExtra("go")) {
            ui.screen = when (val to = intent.getStringExtra("go")) { "home" -> CarScreen.Dashboard; "apps" -> CarScreen.Launcher; else -> CarScreen.App(to!!) }
            return
        }
        ui = CarUiState()
        setUp()
    }

    private fun setUp() {
        player = FakePlayer(ui)
        val look = AuroraLook.of(this)
        look.welcome = intent.getBooleanExtra("welcome", false)
        look.mood = AuroraMood.byId(intent.getStringExtra("mood"))
        look.calm = intent.getBooleanExtra("calm", false)
        val extra = intent
        ui.night = extra.getBooleanExtra("night", true)
        ui.drivingRestricted = extra.getBooleanExtra("driving", false)
        ui.theme = CarThemes.byId(extra.getStringExtra("theme") ?: "aurora")
        ui.layout = CarLayout.byId(extra.getStringExtra("layout") ?: "aurora")
        ui.railBottom = extra.getBooleanExtra("bottom", false)
        ui.railOnRight = extra.getBooleanExtra("right", false)
        ui.driverOnRight = ui.railOnRight
        ui.apps += listOf(
            app("maps", "Maps", CarAppKind.STANDALONE, 0xFF34A853.toInt(), 0xFF1A73E8.toInt(), nav = true), app("waze", "Waze", CarAppKind.STANDALONE, 0xFF33CCFF.toInt(), 0xFF05A0D8.toInt(), nav = true),
            app("music", "Tidewave", CarAppKind.MEDIA, 0xFF1ED760.toInt(), 0xFF0B7A34.toInt()), app("podcasts", "Podcasts", CarAppKind.MEDIA, 0xFFB05CFF.toInt(), 0xFF5B1FA8.toInt()),
            app("radio", "Radio", CarAppKind.MEDIA, 0xFFFFA52E.toInt(), 0xFFE0521B.toInt()), app("phone", "Phone", CarAppKind.PHONE, 0xFF2BD46B.toInt(), 0xFF0B8A3E.toInt()),
            app("messages", "Messages", CarAppKind.NOTIFICATIONS, 0xFF4A8CFF.toInt(), 0xFF1C4FD6.toInt()), app("video", "Videos", CarAppKind.VIDEOS, 0xFFFF4D4D.toInt(), 0xFFB31217.toInt()),
            app("browser", "Browser", CarAppKind.BROWSER, 0xFF56CCF2.toInt(), 0xFF2F80ED.toInt()), app("home", "Home", CarAppKind.HOME, 0xFF22C1C3.toInt(), 0xFF138086.toInt()),
            app("car", "Car data", CarAppKind.CAR_DATA, 0xFF8E9EAB.toInt(), 0xFF475569.toInt()), app("parking", "RingGo", CarAppKind.TEMPLATED, 0xFF7ED957.toInt(), 0xFF2E8B57.toInt()),
            app("charge", "Charge", CarAppKind.TEMPLATED, 0xFFFFD84D.toInt(), 0xFFE59500.toInt()), app("settings", "Settings", CarAppKind.SETTINGS, 0xFF9AA5B8.toInt(), 0xFF4A5468.toInt()),
        )
        ui.activeNavAppId = if (extra.getBooleanExtra("hosted", false)) "map" else "maps"
        if (ui.activeNavAppId == "map") ui.apps.add(0, app("map", "Waymark", CarAppKind.NAVIGATION, 0xFF34A853.toInt(), 0xFF1A73E8.toInt(), nav = true))
        ui.activeMediaAppId = "music"
        ui.recentAppIds += listOf("podcasts", "messages")
        ui.weather = Weather(extra.getIntExtra("temp", 7), "°", extra.getIntExtra("sky", 0), day = !ui.night)
        ui.nextEvents = listOf(NextEvent("Dinner with Sam", System.currentTimeMillis() + extra.getIntExtra("minutes", 95) * 60_000L, false, "Harbour Kitchen"))
        ui.heading = 38f
        ui.altitudeM = 84.0
        if (extra.hasExtra("speed")) { ui.gpsSpeed = extra.getFloatExtra("speed", 0f); ui.gpsAtMs = System.currentTimeMillis() }
        if (extra.getBooleanExtra("guiding", false)) ui.phoneGuidance = PhoneGuidance("k", "maps", "Maps", "300 m", "Turn right onto Harbour Road", "21:42 · 14 min · 9.6 km",
            arrow(), PhoneGuidance.Distance(300, "300 m", PhoneGuidance.DistanceUnit.METERS), "Harbour Road")
        ui.history += CarNotice("h", "Sam", "Running ten minutes late, see you there!", null, message = true)
        if (extra.getBooleanExtra("notice", false)) ui.notices += CarNotice("n", "Sam", "Running ten minutes late, see you there!", null, listOf("Read aloud" to {}), message = true)
        beat?.cancel()
        if (extra.getBooleanExtra("sound", false)) beat = lifecycleScope.launch(Dispatchers.Default) { drum() }
        if (!extra.getBooleanExtra("quiet", false)) player.start(extra.getIntExtra("song", 0))
        ui.screen = when (extra.getStringExtra("screen")) {
            "apps" -> CarScreen.Launcher
            null, "home" -> CarScreen.Dashboard
            else -> CarScreen.App(extra.getStringExtra("screen")!!)
        }
    }

    private var beat: Job? = null

    /** A made-up beat, given to the visualizer as if it were going to the car: nothing is heard. */
    private suspend fun drum() {
        val rate = 48_000
        // Its own name: the beat of the scene before, ending late, mustn't close this one.
        val who = Any()
        PcmTap.open(who, PcmTap.Format(rate, 2))
        try {
            var n = 0L
            val frames = rate / 50
            val buf = ByteArray(frames * 4)
            while (true) {
                for (i in 0 until frames) {
                    val t = (n + i) / rate.toDouble()
                    val kick = (t % 0.5).let { sin(2 * PI * (52 + 60 * exp(-it * 30)) * it) * exp(-it * 9) }
                    val chord = listOf(220.0, 277.0, 330.0, 440.0, 660.0, 990.0, 1_760.0, 3_300.0, 5_200.0).mapIndexed { k, f -> sin(2 * PI * f * t) * (0.5 + 0.5 * sin(t * (0.9 + k * 0.37) + k)) / (k + 2) }.sum()
                    val v = ((kick * 0.62 + chord * 0.20).coerceIn(-1.0, 1.0) * 30_000).toInt()
                    for (c in 0..1) { buf[i * 4 + c * 2] = v.toByte(); buf[i * 4 + c * 2 + 1] = (v shr 8).toByte() }
                }
                PcmTap.ring?.write(buf, 0, buf.size, SystemClock.elapsedRealtime())
                n += frames
                delay(20)
            }
        } finally { PcmTap.close(who) }
    }

    @Composable
    private fun Screen() {
        val lights = remember<@Composable (Modifier) -> Unit> { { m -> if (!ui.drivingRestricted) CardLights(hub, ui.nowPlaying?.playing == true, m) } }
        CompositionLocalProvider(LocalMediaCardBackdrop provides lights) { CarTheme(night = ui.night, theme = ui.theme) {
            CarShell(ui, actions, appContent = { app, m ->
                when (app.kind) {
                    CarAppKind.MEDIA -> Player(app, m)
                    CarAppKind.SETTINGS -> CarSettingsScreen(remember { Settings(this) }, m)
                    CarAppKind.NOTIFICATIONS -> NotificationsScreen(ui, m)
                    else -> StreetMap(ui.night, m)
                }
            }, navMap = { _, m -> StreetMap(ui.night, m) })
        } }
    }

    @Composable
    private fun Player(app: CarAppEntry, modifier: Modifier) {
        val state by player.state.collectAsState()
        val aurora = LocalAurora.current
        val info = state.info
        if (info == null || aurora == null) return
        val media = remember(app) { MediaApp(app.packageName, ComponentName("mock", app.id), app.label, app.icon) }
        androidx.compose.foundation.layout.Box(modifier) { AuroraNowPlaying(hub, player, state, info, media, ui.drivingRestricted, aurora, remember { FocusRequester() }) {} }
    }

    private val actions = object : CarActions {
        override fun openApp(app: CarAppEntry) { ui.screen = CarScreen.App(app.id) }
        override fun goHome() { ui.screen = CarScreen.Dashboard }
        override fun openLauncher() { ui.screen = CarScreen.Launcher }
        override fun assistant() { ui.listening = !ui.listening }
        override fun mediaPlayPause() = player.playPause()
        override fun mediaNext() = player.next()
        override fun mediaPrevious() = player.previous()
        override fun dismissNotice(notice: CarNotice) { ui.notices.remove(notice) }
        override fun answerCall() = Unit
        override fun endCall() = Unit
        override fun navigateTo(place: String) = Unit
        override fun openBeside(app: CarAppEntry) = Unit
        override fun closeSplit() = Unit
        override fun commitSplitRatio(raw: Float) = Unit
        override fun focusPane(pane: CarPane) = Unit
        override fun runHomeAction(id: String) = Unit
    }

    private fun app(id: String, label: String, kind: CarAppKind, a: Int, b: Int, nav: Boolean = kind == CarAppKind.NAVIGATION) = CarAppEntry(id, "mock.$id", label, icon(label, a, b), kind, nav)

    private fun icon(label: String, a: Int, b: Int): Bitmap = draw(192) { c, s ->
        c.drawRect(0f, 0f, s, s, Paint().apply { shader = LinearGradient(0f, 0f, s, s, a, b, Shader.TileMode.CLAMP) })
        c.drawText(label.take(1), s / 2, s * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = s * 0.52f; textAlign = Paint.Align.CENTER; isFakeBoldText = true })
    }

    private fun arrow(): Bitmap = draw(192) { c, s ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; strokeWidth = s * 0.11f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        c.drawPath(android.graphics.Path().apply { moveTo(s * 0.32f, s * 0.86f); lineTo(s * 0.32f, s * 0.52f); quadTo(s * 0.32f, s * 0.36f, s * 0.48f, s * 0.36f); lineTo(s * 0.80f, s * 0.36f); moveTo(s * 0.62f, s * 0.17f); lineTo(s * 0.82f, s * 0.36f); lineTo(s * 0.62f, s * 0.55f) }, p)
    }
}

/** A player with a few songs of nobody's, and covers drawn for them. */
internal class FakePlayer(private val ui: CarUiState) : PlaybackSource {
    private class Song(val title: String, val artist: String, val album: String, val ms: Long, val cover: Bitmap)

    private val songs = listOf(
        Song("Midnight Overpass", "Neon Harbour", "Afterglow", 214_000, cover(0xFFFF5F6D.toInt(), 0xFF3A1C71.toInt(), 0xFFFFC371.toInt(), 0)),
        Song("Slow Tide", "Marlowe & the Coast", "Salt", 187_000, cover(0xFF00C6FB.toInt(), 0xFF002F6C.toInt(), 0xFFB2FEFA.toInt(), 1)),
        Song("Evergreen Static, a Song with a Rather Long Name", "Fern Radio", "Undergrowth", 243_000, cover(0xFF56AB2F.toInt(), 0xFF0B3D2E.toInt(), 0xFFF9D423.toInt(), 2)),
        Song("Greyscale", "Paper Architects", "Plans", 201_000, cover(0xFFBFC5CC.toInt(), 0xFF23272E.toInt(), 0xFFF2F4F6.toInt(), 3)),
        Song("Saffron", "Ida Lune", "Warm Rooms", 226_000, cover(0xFFFFB347.toInt(), 0xFF8E2B0E.toInt(), 0xFFFFE8B0.toInt(), 0)),
    )
    private var at = 0
    private var playing = false
    private var position = 0L
    private var since = 0L
    override val key = "fake"
    override val packageName = "mock.music"
    override val isConnection = true
    override val state = MutableStateFlow(SourceState())

    fun start(song: Int) { at = song.mod(songs.size); playing = true; position = 71_000; push() }
    private fun where() = if (playing) position + SystemClock.elapsedRealtime() - since else position
    private fun push() {
        since = SystemClock.elapsedRealtime()
        val s = songs[at]
        state.value = SourceState(PlaybackInfo("mock.music", s.title, s.artist, s.album, s.cover, playing, position, s.ms, since), playing, canPrevious = true, canNext = true, canSeek = true,
            queue = songs.mapIndexed { i, q -> QueueEntry(i.toLong(), q.title, q.artist, i == at) })
        ui.nowPlaying = NowPlaying("music", s.title, s.artist, s.cover, playing, position, s.ms, since)
    }
    override fun playPause() { position = where(); playing = !playing; push() }
    override fun pause() { position = where(); playing = false; push() }
    override fun next() { at = (at + 1) % songs.size; position = 0; push() }
    override fun previous() { at = (at + songs.size - 1) % songs.size; position = 0; push() }
    override fun seekTo(positionMs: Long) { position = positionMs; push() }
    override fun skipTo(entry: QueueEntry) { at = entry.id.toInt(); position = 0; push() }

    private fun cover(a: Int, b: Int, c: Int, kind: Int): Bitmap = draw(640) { cv, s ->
        cv.drawRect(0f, 0f, s, s, Paint().apply { shader = LinearGradient(0f, 0f, s * 0.3f, s, a, b, Shader.TileMode.CLAMP) })
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (kind) {
            0 -> {
                p.shader = RadialGradient(s * 0.5f, s * 0.46f, s * 0.27f, c, a, Shader.TileMode.CLAMP)
                cv.drawCircle(s * 0.5f, s * 0.46f, s * 0.25f, p)
                p.shader = null; p.color = b
                for (i in 0..6) cv.drawRect(0f, s * (0.52f + i * 0.045f), s, s * (0.525f + i * 0.05f), p)
                cv.drawPath(android.graphics.Path().apply { moveTo(0f, s); lineTo(0f, s * 0.80f); lineTo(s * 0.26f, s * 0.64f); lineTo(s * 0.45f, s * 0.80f); lineTo(s * 0.70f, s * 0.60f); lineTo(s, s * 0.84f); lineTo(s, s); close() }, p)
            }
            1 -> for (i in 0..7) {
                p.color = c; p.alpha = 34 + i * 16
                cv.drawPath(android.graphics.Path().apply { val y = s * (0.30f + i * 0.09f); moveTo(0f, y); cubicTo(s * 0.3f, y - s * 0.13f, s * 0.6f, y + s * 0.14f, s, y - s * 0.03f); lineTo(s, s); lineTo(0f, s); close() }, p)
            }
            2 -> for (i in 0..13) {
                p.color = if (i % 3 == 0) c else a; p.alpha = 150
                cv.save(); cv.rotate(i * 26f, s / 2, s / 2); cv.drawOval(s * 0.46f, s * 0.08f, s * 0.60f, s * 0.48f, p); cv.restore()
            }
            else -> for (i in 0..5) {
                p.color = if (i % 2 == 0) c else b
                cv.drawRect(s * (0.10f + i * 0.07f), s * (0.10f + i * 0.07f), s * (0.90f - i * 0.07f), s * (0.90f - i * 0.07f), p)
            }
        }
    }
}

private fun draw(px: Int, paint: (Canvas, Float) -> Unit): Bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { paint(Canvas(it), px.toFloat()) }

/** Streets and a route, in place of a navigation app's map. */
@Composable
internal fun StreetMap(night: Boolean, modifier: Modifier) {
    val ground = if (night) Color(0xFF1D2531) else Color(0xFFE9ECEF)
    val street = if (night) Color(0xFF3A4757) else Color.White
    androidx.compose.foundation.Canvas(modifier.fillMaxSize().background(ground)) {
        val w = size.width
        val h = size.height
        drawRect(if (night) Color(0xFF1C3B34) else Color(0xFFBFE3C0), Offset(w * 0.62f, h * 0.08f), androidx.compose.ui.geometry.Size(w * 0.30f, h * 0.26f))
        drawRect(if (night) Color(0xFF17324D) else Color(0xFFA8D3F5), Offset(0f, h * 0.70f), androidx.compose.ui.geometry.Size(w * 0.34f, h * 0.30f))
        for (i in 1..6) drawLine(street, Offset(0f, h * i / 7f), Offset(w, h * i / 7f - 40f), 12f)
        for (i in 1..7) drawLine(street, Offset(w * i / 8f, 0f), Offset(w * i / 8f + 50f, h), 12f)
        drawPath(Path().apply { moveTo(w * 0.5f, h); lineTo(w * 0.47f, h * 0.55f); lineTo(w * 0.80f, h * 0.48f); lineTo(w * 0.77f, 0f) }, Color(0xFF3D8BFF), style = Stroke(18f))
        drawCircle(Color.White, 20f, Offset(w * 0.487f, h * 0.80f))
        drawCircle(Color(0xFF3D8BFF), 14f, Offset(w * 0.487f, h * 0.80f))
    }
}
