package net.prototux.aare.media

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun takesTheRecordingOfTheRightLength() {
        val results = JSONArray("""[{"duration":300,"syncedLyrics":"[00:01.00]long\n[00:02.00]cut"},{"duration":201,"syncedLyrics":"[00:01.00]right\n[00:02.00]one"},{"duration":200,"syncedLyrics":null}]""")
        assertEquals("right", LyricsSource.best(results, 200)?.first()?.text)
        assertNull(LyricsSource.best(results, 100))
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
