package net.prototux.aare.media

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One line of a song and when it is sung; without [text], a rest. */
internal data class LyricLine(val atMs: Long, val text: String)

/** What is known of a song's lyrics. [NoneFound] is an answer, [Failed] isn't: it may be asked again. */
internal sealed interface Lyrics {
    data object Loading : Lyrics
    data object NoneFound : Lyrics
    data object Failed : Lyrics
    data object Instrumental : Lyrics
    data class Synced(val lines: List<LyricLine>) : Lyrics
    /** The words without their times. */
    data class Plain(val lines: List<String>) : Lyrics
}

/**
 * Timed lyrics from lrclib.net, a free, open lyrics library without accounts. Only asked while the
 * lyrics screen is open and lyrics are on (Settings.onlineLyrics): the request carries the song's
 * title and artist, nothing about the phone or the car. Answers are kept for as long as the app runs.
 */
internal object LyricsSource {
    private const val TAG = "AareLyrics"
    private const val KEPT = 60
    /** A phone in a car loses its connection for a moment often enough. */
    private const val TRIES = 2
    private val known = object : LinkedHashMap<String, Lyrics>(KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Lyrics>) = size > KEPT
    }

    fun key(info: PlaybackInfo) = "${info.title}\u0000${info.artist}"

    fun cached(info: PlaybackInfo): Lyrics? = synchronized(known) { known[key(info)] }

    suspend fun load(info: PlaybackInfo): Lyrics {
        cached(info)?.let { return it }
        val found = withContext(Dispatchers.IO) {
            var answer: Lyrics = Lyrics.Failed
            for (attempt in 1..TRIES) {
                try { answer = ask(cleanTitle(info.title), firstArtist(info.artist), info.durationMs / 1_000); break } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    Log.i(TAG, "lyrics: ${e.javaClass.simpleName}")
                    if (attempt < TRIES) delay(1_500)
                }
            }
            answer
        }
        if (found != Lyrics.Failed) synchronized(known) { known[key(info)] = found }
        return found
    }

    /** By title and artist first; asked more loosely when that knows no timed words. */
    private fun ask(title: String, artist: String, seconds: Long): Lyrics {
        if (title.isBlank() || artist.isBlank()) return Lyrics.NoneFound
        val exact = search("track_name" to title, "artist_name" to artist)
        (pick(exact, seconds) as? Lyrics.Synced)?.let { return it }
        val loose = search("q" to "$title $artist").filter { sameSong(it, title, artist) }
        return pick(exact + loose, seconds)
    }

    private fun search(vararg params: Pair<String, String>): List<JSONObject> {
        val query = params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val c = URL("https://lrclib.net/api/search?$query").openConnection() as HttpURLConnection
        c.connectTimeout = 8_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "DashDeck")
        try {
            if (c.responseCode == 404) return emptyList()
            val found = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
            return (0 until found.length()).mapNotNull { found.optJSONObject(it) }
        } finally {
            c.disconnect()
        }
    }

    /**
     * The best answer in [results]: the timed words of the recording whose length is nearest this
     * one's (another cut's would drift), else the plain words, which fit any cut.
     */
    internal fun pick(results: List<JSONObject>, seconds: Long): Lyrics {
        val near = results.sortedBy { off(it, seconds) }
        near.filter { off(it, seconds) <= MAX_OFF_S }.forEach { r ->
            parseLrc(r.words("syncedLyrics")).takeIf { l -> l.count { it.text.isNotEmpty() } >= 2 }?.let { return Lyrics.Synced(withRests(it)) }
        }
        near.firstNotNullOfOrNull { r -> r.words("plainLyrics").lines().map(String::trim).dropWhile(String::isEmpty).dropLastWhile(String::isEmpty).takeIf { it.size >= 2 } }
            ?.let { return Lyrics.Plain(it) }
        return if (near.any { it.optBoolean("instrumental") && off(it, seconds) <= MAX_OFF_S }) Lyrics.Instrumental else Lyrics.NoneFound
    }

    /** How far a recording's length is from this one's, in seconds; 0 when this one's isn't known. */
    private fun off(r: JSONObject, seconds: Long): Double = if (seconds <= 0) 0.0 else abs(r.optDouble("duration", 0.0) - seconds)

    private fun JSONObject.words(key: String): String = if (isNull(key)) "" else optString(key, "")

    /** The loose search finds words anywhere in a song's data: only the same title by the same artist will do. */
    internal fun sameSong(r: JSONObject, title: String, artist: String): Boolean {
        fun plain(s: String) = s.lowercase().filter(Char::isLetterOrDigit)
        val t = plain(cleanTitle(r.words("trackName")))
        return t.isNotEmpty() && t == plain(title) && plain(artist).let { it.isNotEmpty() && it in plain(r.words("artistName")) }
    }

    private const val MAX_OFF_S = 4.0
}

/** A rest worth showing: long enough to count down to the next line. */
private const val REST_MS = 3_500L

/**
 * [lines] with their long rests, the intro among them, as lines without words, and without the short
 * ones: a library marks a breath between two lines the same way as a solo.
 */
internal fun withRests(lines: List<LyricLine>): List<LyricLine> {
    val out = ArrayList<LyricLine>()
    if (lines.isNotEmpty() && lines[0].text.isNotEmpty() && lines[0].atMs >= REST_MS) out += LyricLine(0, "")
    for (line in lines) {
        if (line.text.isNotEmpty()) { out += line; continue }
        val next = lines.firstOrNull { it.atMs > line.atMs && it.text.isNotEmpty() } ?: continue
        if (next.atMs - line.atMs >= REST_MS && out.lastOrNull()?.text != "") out += line
    }
    return out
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
