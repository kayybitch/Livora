package com.example

import com.example.network.lyrics.LrcParser
import com.example.network.lyrics.LyricsQueryNormalizer
import com.example.utils.GreetingUtils
import com.example.utils.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LivoraUnitTests {

    @Test
    fun lrcParser_parsesSyncedTimestampsAndSortsChronologically() {
        val rawLrc = """
            [00:45.50]Second chorus line
            [00:12.10][01:02.00]Repeated hook
            [00:05.00]Opening verse
        """.trimIndent()

        val result = LrcParser.parse(rawLrc)
        assertTrue(result.isSynced)
        assertEquals(4, result.lines.size)
        assertEquals(5_000L, result.lines[0].timestampMs)
        assertEquals("Opening verse", result.lines[0].text)
        assertEquals(12_100L, result.lines[1].timestampMs)
        assertEquals(45_500L, result.lines[2].timestampMs)
        assertEquals(62_000L, result.lines[3].timestampMs)
    }

    @Test
    fun lrcParser_appliesOffsetMetadataAndStripsPlainTags() {
        val rawLrc = """
            [ar:Test Artist]
            [offset:500]
            [00:05.00]Line with offset
        """.trimIndent()

        val result = LrcParser.parse(rawLrc)
        assertTrue(result.isSynced)
        assertEquals(1, result.lines.size)
        assertEquals(4_500L, result.lines[0].timestampMs)
    }

    @Test
    fun lrcParser_fallsBackToPlainLyricsWhenUnsynced() {
        val result = LrcParser.parse(null, "[ar:Someone]\nLine one\n\nLine two")
        assertFalse(result.isSynced)
        assertEquals(2, result.lines.size)
        assertEquals(-1L, result.lines[0].timestampMs)
        assertEquals("Line one", result.lines[0].text)
        assertEquals("Line two", result.lines[1].text)
    }

    @Test
    fun lyricsQueryNormalizer_cleansNoisyStreamTitlesAndSplitsArtistTitle() {
        assertEquals(
            "Midnight City",
            LyricsQueryNormalizer.cleanTitle("Midnight City (feat. Someone) [Official Audio]")
        )
        assertEquals(
            "Starlight",
            LyricsQueryNormalizer.cleanTitle("Starlight (Slowed + Reverb)")
        )
        val (artist, title) = LyricsQueryNormalizer.extractArtistTitlePair(
            "Daft Punk - Instant Crush (Official Video)",
            "Uploader Name"
        )
        assertEquals("Daft Punk", artist)
        assertEquals("Instant Crush", title)
        assertEquals("Drake", LyricsQueryNormalizer.primaryArtist("Drake, 21 Savage feat. Travis Scott"))
    }

    @Test
    fun timeFormatterAndGreetingUtils_produceExpectedOutput() {
        assertEquals("0:00", TimeFormatter.formatDuration(0L))
        assertEquals("3:05", TimeFormatter.formatDuration(185_000L))
        assertEquals("1:01:01", TimeFormatter.formatDuration(3_661_000L))
        assertEquals("910Hz", TimeFormatter.formatFrequency(910))
        assertEquals("3.6kHz", TimeFormatter.formatFrequency(3600))
        assertEquals("Good Morning", GreetingUtils.timeBasedGreeting(8))
        assertEquals("Good Evening", GreetingUtils.timeBasedGreeting(19))
    }
}
