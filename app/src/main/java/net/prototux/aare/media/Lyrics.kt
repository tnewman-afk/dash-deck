package net.prototux.aare.media

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One line of a song and when it is sung. */
internal data class LyricLine(val atMs: Long, val text: String)

/** What is known of a song's lyrics. [NoneFound] is an answer, [Failed] isn't: it may be asked again. */
internal sealed interface Lyrics {
    data object Loading : Lyrics
    data object NoneFound : Lyrics
    data object Failed : Lyrics
    data class Synced(val lines: List<LyricLine>) : Lyrics
}

/**
 * Timed lyrics from lrclib.net, a free, open lyrics library without accounts. Only asked once the
 * driver turned lyrics on (Settings.onlineLyrics): the request carries the song's title, artist,
 * album and length, nothing about the phone or the car. Answers are kept for as long as the app runs.
 */
internal object LyricsSource {
    private const val TAG = "AareLyrics"
    private const val KEPT = 60
    private val known = object : LinkedHashMap<String, Lyrics>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Lyrics>) = size > KEPT
    }

    fun key(info: PlaybackInfo) = "${info.title}\u0000${info.artist}"

    fun cached(info: PlaybackInfo): Lyrics? = synchronized(known) { known[key(info)] }

    suspend fun load(info: PlaybackInfo): Lyrics {
        cached(info)?.let { return it }
        val found = withContext(Dispatchers.IO) {
            try { ask(cleanTitle(info.title), firstArtist(info.artist), info.durationMs / 1_000) } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Log.i(TAG, "lyrics: ${e.javaClass.simpleName}")
                Lyrics.Failed
            }
        }
        if (found != Lyrics.Failed) synchronized(known) { known[key(info)] = found }
        return found
    }

    private fun ask(title: String, artist: String, seconds: Long): Lyrics {
        if (title.isBlank() || artist.isBlank()) return Lyrics.NoneFound
        fun q(s: String) = URLEncoder.encode(s, "UTF-8")
        val c = URL("https://lrclib.net/api/search?track_name=${q(title)}&artist_name=${q(artist)}").openConnection() as HttpURLConnection
        c.connectTimeout = 8_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "DashDeck")
        try {
            if (c.responseCode == 404) return Lyrics.NoneFound
            return best(JSONArray(c.inputStream.bufferedReader().use { it.readText() }), seconds)?.let(Lyrics::Synced) ?: Lyrics.NoneFound
        } finally {
            c.disconnect()
        }
    }

    /** The timed lyrics of the recording whose length is nearest this one's: another cut's would drift. */
    internal fun best(results: JSONArray, seconds: Long): List<LyricLine>? =
        (0 until results.length()).mapNotNull { results.optJSONObject(it) }
            .filter { it.timed().isNotBlank() && (seconds <= 0 || abs(it.optDouble("duration", 0.0) - seconds) <= MAX_OFF_S) }
            .minByOrNull { abs(it.optDouble("duration", 0.0) - seconds) }
            ?.let { parseLrc(it.timed()) }?.takeIf { it.size >= 2 }

    private fun JSONObject.timed(): String = if (isNull("syncedLyrics")) "" else optString("syncedLyrics", "")

    private const val MAX_OFF_S = 4.0
}

private val STAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

/** The lines of an LRC file in the order they're sung; a line with several times is sung several times. */
internal fun parseLrc(lrc: String): List<LyricLine> = lrc.lineSequence().flatMap { raw ->
    val stamps = STAMP.findAll(raw).toList()
    val text = raw.substring((stamps.lastOrNull()?.range?.last ?: -1) + 1).trim()
    stamps.asSequence().map { m ->
        val (min, sec, frac) = m.destructured
        // ".5", ".50" and ".500" are the same half second.
        LyricLine(min.toLong() * 60_000 + sec.toLong() * 1_000 + (if (frac.isEmpty()) 0L else frac.padEnd(3, '0').toLong()), text)
    }
}.sortedBy { it.atMs }.toList()

/** Which of [lines] is sung at [ms]: the last one begun, or -1 before the first. */
internal fun lineAt(lines: List<LyricLine>, ms: Long): Int = lines.indexOfLast { it.atMs <= ms }

/** A title without what players add to it and a lyrics library doesn't know: "(feat. …)", "- Remastered 2011". */
internal fun cleanTitle(title: String): String = title
    .replace(Regex("""\s*[(\[](?:feat|ft|with)\.? [^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""\s*[-–(\[]\s*(?:\d{4}\s+)?(?:digital\s+)?remaster(?:ed)?(?:\s+\d{4})?(?:\s+version)?\s*[)\]]?$""", RegexOption.IGNORE_CASE), "")
    .replace(Regex("""\s*[(\[](?:official|lyric|audio|music)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
    .trim()

/** The first of several artists: the library files a song under one. */
internal fun firstArtist(artist: String): String = artist.split(Regex("""\s*(?:,|;|•| & | feat\.? | ft\.? )\s*""", RegexOption.IGNORE_CASE)).first().removeSuffix(" - Topic").trim()
