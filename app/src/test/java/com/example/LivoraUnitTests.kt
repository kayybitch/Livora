package com.example

import com.example.domain.model.TrackSource
import com.example.network.catalog.ItunesCatalogParser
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
        val (numArtist, numTitle) = LyricsQueryNormalizer.extractArtistTitlePair(
            "01 - Teh Hijau.mp3",
            "Banda Neira"
        )
        assertEquals("Banda Neira", numArtist)
        assertEquals("Teh Hijau", numTitle)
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

    @Test
    fun catalogHelper_upscalesArtworkAndMarksPlayableSources() {
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/600x600bb.jpg",
            ItunesCatalogParser.upscaleArtwork("https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg")
        )
        assertTrue(TrackSource.LOCAL.isPlayableInApp)
        assertTrue(TrackSource.STREAM_AUDIUS.isPlayableInApp)
        assertTrue(TrackSource.STREAM_ARCHIVE.isPlayableInApp)
        assertTrue(TrackSource.STREAM_PIPED.isPlayableInApp)
        assertFalse(TrackSource.STREAM_CATALOG.isPlayableInApp)
        assertFalse(TrackSource.YOUTUBE_METADATA.isPlayableInApp)
    }

    @Test
    fun archiveAudioParser_parsesDurationFormatsAccurately() {
        assertEquals(245_000L, com.example.network.archive.ArchiveAudioParser.parseDurationMs("04:05"))
        assertEquals(30_000L, com.example.network.archive.ArchiveAudioParser.parseDurationMs("30.0"))
        assertEquals(3_661_000L, com.example.network.archive.ArchiveAudioParser.parseDurationMs("1:01:01"))
        assertEquals(0L, com.example.network.archive.ArchiveAudioParser.parseDurationMs(""))
    }

    @Test
    fun lyricsCandidateScorer_prefersExactStudioDurationOverSlowedOrMismatchedVersions() {
        val exactStudioScore = com.example.network.lyrics.LyricsCandidateScorer.score(
            expectedTitle = "Sial",
            expectedArtist = "Mahalini",
            expectedDurationSec = 243,
            candidateTitle = "Sial",
            candidateArtist = "Mahalini",
            candidateDurationSec = 243,
            isSynced = true
        )
        val slowedRemixScore = com.example.network.lyrics.LyricsCandidateScorer.score(
            expectedTitle = "Sial",
            expectedArtist = "Mahalini",
            expectedDurationSec = 243,
            candidateTitle = "Sial (Slowed + Reverb)",
            candidateArtist = "Mahalini",
            candidateDurationSec = 285,
            isSynced = true
        )
        val wrongArtistScore = com.example.network.lyrics.LyricsCandidateScorer.score(
            expectedTitle = "Sial",
            expectedArtist = "Mahalini",
            expectedDurationSec = 243,
            candidateTitle = "Sial",
            candidateArtist = "Other Cover Band",
            candidateDurationSec = 243,
            isSynced = true
        )
        assertTrue(exactStudioScore > slowedRemixScore)
        assertTrue(exactStudioScore > wrongArtistScore)
    }

    @Test
    fun lrcParser_estimateLineTimestampsAdaptsToSongLength() {
        val plain = LrcParser.parse(null, "First line\nSecond line much longer here\nThird line\nFourth line").lines
        val paced = LrcParser.estimateLineTimestamps(plain, trackDurationMs = 240_000L)
        assertEquals(4, paced.size)
        assertTrue(paced[0].timestampMs >= 1_500L)
        assertTrue(paced[1].timestampMs > paced[0].timestampMs)
        assertTrue(paced[2].timestampMs > paced[1].timestampMs)
        assertTrue(paced[3].timestampMs > paced[2].timestampMs)
        assertTrue(paced[3].timestampMs < 240_000L)
    }

    @Test
    fun openMusicUtils_convertsDiscoveryItemsToPlayableStreamTracks() {
        assertEquals(235_000L, com.example.network.openmusic.OpenMusicUtils.parseDurationTextMs("3:55"))
        assertEquals(3_723_000L, com.example.network.openmusic.OpenMusicUtils.parseDurationTextMs("1:02:03"))
        assertEquals(
            "abc12345678",
            com.example.network.openmusic.OpenMusicUtils.extractVideoIdFromUrl("/watch?v=abc12345678")
        )

        val item = com.example.domain.model.DiscoveryItem(
            id = "abc12345678",
            title = "Teh Hijau",
            subtitle = "Tulus",
            durationText = "3:55",
            thumbnailUrl = "https://img.example.com/thumb.jpg",
            contentType = com.example.domain.model.SearchContentType.SONG,
            videoId = "abc12345678"
        )
        val track = com.example.network.openmusic.OpenMusicUtils.discoveryItemToTrack(item)
        assertTrue(track != null)
        assertEquals("open_abc12345678", track!!.id)
        assertEquals("livora://resolve/abc12345678", track.uri)
        assertEquals(TrackSource.STREAM_PIPED, track.source)
        assertEquals(235_000L, track.durationMs)
    }

    @Test
    fun openMusicUtils_scoresAdaptiveAudioFormatsAboveProgressiveStreams() {
        val m4aAdaptive = com.example.network.openmusic.OpenMusicUtils.scoreAudioFormat(
            mimeType = "audio/mp4; codecs=\"mp4a.40.2\"",
            bitrate = 128_000,
            itag = "140",
            isProgressive = false
        )
        val opusAdaptive = com.example.network.openmusic.OpenMusicUtils.scoreAudioFormat(
            mimeType = "audio/webm; codecs=\"opus\"",
            bitrate = 135_000,
            itag = "251",
            isProgressive = false
        )
        val progressiveMp4 = com.example.network.openmusic.OpenMusicUtils.scoreAudioFormat(
            mimeType = "video/mp4",
            bitrate = 128_000,
            itag = "18",
            isProgressive = true
        )
        assertTrue(m4aAdaptive > opusAdaptive)
        assertTrue(opusAdaptive > progressiveMp4)
    }
}
