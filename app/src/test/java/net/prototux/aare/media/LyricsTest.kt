// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.media

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    @Test
    fun readsStampsOfEveryKind() {
        val lines = parseLrc("[ar:Someone]\n[00:12.5]one\n[00:14.50] two \r\n[01:02:250]three\n[02:03]four\nno time\n")
        assertEquals(listOf(12_500L, 14_500L, 62_250L, 123_000L), lines.map { it.atMs })
        assertEquals(listOf("one", "two", "three", "four"), lines.map { it.text })
    }

    @Test
    fun aRepeatedLineIsSungAtEachTime() =
        assertEquals(listOf(1_000L to "la", 5_000L to "di", 9_000L to "la"), parseLrc("[00:01.00][00:09.00]la\n[00:05.00]di").map { it.atMs to it.text })

    @Test
    fun findsTheLineBeingSung() {
        val lines = listOf(LyricLine(1_000, "a"), LyricLine(2_000, "b"))
        assertEquals(-1, lineAt(lines, 999))
        assertEquals(0, lineAt(lines, 1_000))
        assertEquals(1, lineAt(lines, 60_000))
    }

    private fun results(json: String) = JSONArray(json).let { a -> (0 until a.length()).map(a::getJSONObject) }

    @Test
    fun takesTheRecordingOfTheRightLength() {
        val found = results("""[{"duration":300,"syncedLyrics":"[00:01.00]long\n[00:02.00]cut"},{"duration":201,"syncedLyrics":"[00:01.00]right\n[00:02.00]one"},{"duration":200,"syncedLyrics":null}]""")
        assertEquals("right", (LyricsSource.pick(found, 200) as Lyrics.Synced).lines.first().text)
        assertEquals(Lyrics.NoneFound, LyricsSource.pick(found, 100))
    }

    @Test
    fun wordsWithoutTimesAreBetterThanAnotherCutsTimes() {
        val found = results("""[{"duration":300,"syncedLyrics":"[00:01.00]long\n[00:02.00]cut","plainLyrics":"\nlong\n\ncut\n"}]""")
        assertEquals(Lyrics.Plain(listOf("long", "", "cut")), LyricsSource.pick(found, 200))
    }

    @Test
    fun knowsAnInstrumentalFromAnUnknownSong() {
        assertEquals(Lyrics.Instrumental, LyricsSource.pick(results("""[{"duration":200,"instrumental":true,"syncedLyrics":null,"plainLyrics":null}]"""), 200))
        assertEquals(Lyrics.NoneFound, LyricsSource.pick(emptyList(), 200))
    }

    @Test
    fun aLooseSearchTakesOnlyTheSameSong() {
        fun song(title: String, artist: String) = JSONObject().put("trackName", title).put("artistName", artist)
        assertTrue(LyricsSource.sameSong(song("Starboy (feat. Daft Punk)", "The Weeknd/Daft Punk"), "Starboy", "The Weeknd"))
        assertTrue(LyricsSource.sameSong(song("Humble", "Kendrick Lamar"), "HUMBLE.", "Kendrick Lamar"))
        assertFalse(LyricsSource.sameSong(song("Starboy", "Somebody Else"), "Starboy", "The Weeknd"))
        assertFalse(LyricsSource.sameSong(song("Starboy Remix", "The Weeknd"), "Starboy", "The Weeknd"))
    }

    private fun upload(title: String, by: String, app: String = "com.soundcloud.android") = PlaybackInfo(app, title, by, "", null, true, 0, 200_000, 0)

    @Test
    fun readsTheArtistOutOfASoundCloudTitle() {
        fun first(title: String, by: String = "some uploader") = songsOf(upload(title, by)).first().let { it.artist to it.title }
        assertEquals("Juice WRLD" to "Lucid Dreams", first("Juice WRLD - Lucid Dreams (prod. Nick Mira) [FREE DL]"))
        assertEquals("Lil Peep" to "Star Shopping", first("Lil Peep | Star Shopping"))
        assertEquals("A" to "Song", first("🔥 PREMIERE: A x B — Song ft. C 🔥"))
        assertEquals("Jay-Z" to "99 Problems", first("Jay-Z - 99 Problems (Official Audio)"))
        assertEquals("XXXTENTACION" to "Look At Me!", first("Look At Me! (prod. Rojas & Jimmy Duval)", by = "XXXTENTACION"))
        assertEquals("Freedom", uploadTitle("Freedom"))
        assertEquals("Music Sounds Better", uploadTitle("Music Sounds Better"))
    }

    /** A player that knows the artist is believed first. */
    @Test
    fun anOrdinaryPlayersNamesComeFirst() =
        assertEquals(SongName("Song - Part Two", "Band"), songsOf(upload("Song - Part Two", "Band", "com.spotify.music")).first())

    @Test
    fun anotherCutIsAskedForItsWordsLast() {
        val songs = songsOf(upload("Artist - Song (Sped Up)", "uploader"))
        assertEquals("Song (Sped Up)", songs.first().title)
        assertEquals(SongName("Song", "Artist", guessed = true, otherCut = true), songs.last())
        assertTrue(songsOf(upload("Artist - Song", "uploader")).none { it.otherCut })
    }

    @Test
    fun aTitleAloneWillDoOnlyWhenItIsOneSong() {
        fun song(artist: String, seconds: Int, title: String = "Star Shopping") = JSONObject().put("trackName", title).put("artistName", artist).put("duration", seconds)
        assertEquals(1, LyricsSource.onlySong(listOf(song("Lil Peep", 142), song("Else", 200)), "Star Shopping", 142).size)
        assertEquals(0, LyricsSource.onlySong(listOf(song("Lil Peep", 142), song("Else", 143)), "Star Shopping", 142).size)
        assertEquals(0, LyricsSource.onlySong(listOf(song("Lil Peep", 142, "Intro")), "Intro", 142).size)
        assertEquals(0, LyricsSource.onlySong(listOf(song("Lil Peep", 142)), "Star Shopping", 0).size)
    }

    @Test
    fun showsLongRestsAndTheIntroOnly() {
        val lines = listOf(LyricLine(8_000, "a"), LyricLine(10_000, ""), LyricLine(11_000, "b"), LyricLine(13_000, ""), LyricLine(14_000, ""), LyricLine(30_000, "c"), LyricLine(33_000, ""))
        assertEquals(listOf(0L to "", 8_000L to "a", 11_000L to "b", 13_000L to "", 30_000L to "c"), withRests(lines).map { it.atMs to it.text })
        assertEquals(listOf("a"), withRests(listOf(LyricLine(900, "a"))).map { it.text })
    }

    /** White words stand on the cover's wash whatever the cover is. */
    @Test
    fun theWashIsDarkEnoughForWhiteWords() {
        for (colour in listOf(0xFFFFFFFF.toInt(), 0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFFF2020.toInt(), 0xFF101010.toInt())) {
            val px = IntArray(16 * 16) { colour }
            washed(px, 16)
            assertTrue(Integer.toHexString(colour), px.all { Color(it).luminance() <= WASH_MAX_LUMINANCE + 0.005f })
        }
    }

    @Test
    fun asksForTheSongNotItsTrimmings() {
        assertEquals("Song", cleanTitle("Song (feat. Someone)"))
        assertEquals("Song", cleanTitle("Song - Remastered 2011"))
        assertEquals("Song", cleanTitle("Song - 2011 Remaster"))
        assertEquals("Song", cleanTitle("Song (Official Video)"))
        assertEquals("With or Without", cleanTitle("With or Without"))
        assertEquals("A", firstArtist("A, B & C"))
        assertEquals("Florence + The Machine", firstArtist("Florence + The Machine"))
        assertEquals("A", firstArtist("A - Topic"))
    }
}
