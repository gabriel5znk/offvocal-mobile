package com.znk.offvocal

import com.znk.offvocal.data.library.LyricsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    @Test
    fun parse_syncedLrcWithMultipleTimestampsAndOffset() {
        val raw = """
            [ti:Test Song]
            [ar:Test Artist]
            [offset:500]
            [00:10.00]First line
            [00:20.50][01:00.00]Chorus line
        """.trimIndent()

        val parsed = LyricsParser.parse(raw, fromFile = true)
        assertNotNull(parsed)
        assertTrue(parsed!!.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(10_500L, parsed.lines[0].timeMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(21_000L, parsed.lines[1].timeMs)
        assertEquals("Chorus line", parsed.lines[1].text)
        assertEquals(60_500L, parsed.lines[2].timeMs)

        assertEquals(-1, LyricsParser.activeLineIndex(parsed.lines, 5_000L))
        assertEquals(0, LyricsParser.activeLineIndex(parsed.lines, 15_000L))
        assertEquals(1, LyricsParser.activeLineIndex(parsed.lines, 30_000L))
        assertEquals(2, LyricsParser.activeLineIndex(parsed.lines, 70_000L))
    }

    @Test
    fun parse_plainUnsyncedLyrics() {
        val raw = "Verse one\nVerse two\n\nChorus"
        val parsed = LyricsParser.parse(raw, fromFile = false)
        assertNotNull(parsed)
        assertFalse(parsed!!.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals("Chorus", parsed.lines[2].text)
    }
}
