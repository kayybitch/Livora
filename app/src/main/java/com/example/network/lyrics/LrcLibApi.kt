package com.example.network.lyrics

import com.example.domain.model.LyricLine
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String? = null,
        @Query("duration") durationSeconds: Int? = null
    ): Response<ResponseBody>

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): Response<ResponseBody>

    @GET("api/search")
    suspend fun searchLyricsByTrackArtist(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String
    ): Response<ResponseBody>
}

object LyricsQueryNormalizer {
    private val PAREN_NOISE_REGEX = Regex(
        """\s*[\(\[](?:feat\.?|ft\.?|featuring|official\s*(?:music\s*)?(?:video|audio|lyric\s*video|visualizer)|lyrics?|audio|visualizer|hd|4k|hq|prod\.?[^\)\]]*|remix|edit|extended|radio\s*edit|slowed[^\)\]]*|reverb[^\)\]]*|sped\s*up[^\)\]]*|acoustic|live|remaster(?:ed)?(?:\s*\d{4})?)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_FEAT_REGEX = Regex(
        """\s+(?:feat\.?|ft\.?|featuring)\s+.+$""",
        RegexOption.IGNORE_CASE
    )
    private val DASH_SPLIT_REGEX = Regex("""\s+[-–—]\s+""")
    private val MULTI_ARTIST_SPLIT_REGEX = Regex("""\s*(?:,|&|\bx\b|\bvs\.?\b)\s*""", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("""\s+""")

    private val FILE_EXT_REGEX = Regex("""\.(?:mp3|m4a|ogg|wav|flac|aac)$""", RegexOption.IGNORE_CASE)
    private val TRACK_NUM_PREFIX_REGEX = Regex("""^\d{1,3}[\s._-]+""")
    private val NUMERIC_ONLY_REGEX = Regex("""^\d+$""")

    fun cleanTitle(rawTitle: String): String {
        val stripped = rawTitle
            .replace(FILE_EXT_REGEX, "")
            .replace(TRACK_NUM_PREFIX_REGEX, "")
            .replace(PAREN_NOISE_REGEX, " ")
            .replace(TRAILING_FEAT_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        return stripped.ifBlank { rawTitle.trim() }
    }

    fun cleanArtist(rawArtist: String): String {
        val stripped = rawArtist
            .replace(TRAILING_FEAT_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        return stripped.ifBlank { rawArtist.trim() }
    }

    fun primaryArtist(rawArtist: String): String {
        val cleaned = cleanArtist(rawArtist)
        val first = cleaned.split(MULTI_ARTIST_SPLIT_REGEX).firstOrNull()?.trim()
        return first?.takeIf { it.isNotBlank() } ?: cleaned
    }

    fun extractArtistTitlePair(rawTitle: String, rawArtist: String): Pair<String, String> {
        val trimmedTitle = rawTitle.replace(FILE_EXT_REGEX, "").trim()
        val parts = trimmedTitle.split(DASH_SPLIT_REGEX, limit = 2)
        if (parts.size == 2) {
            val leftArtist = cleanArtist(parts[0])
            val rightTitle = cleanTitle(parts[1])
            if (leftArtist.isNotBlank() && !NUMERIC_ONLY_REGEX.matches(leftArtist) && rightTitle.isNotBlank()) {
                return leftArtist to rightTitle
            }
        }
        return cleanArtist(rawArtist) to cleanTitle(trimmedTitle)
    }
}

object LyricsCandidateScorer {
    private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val VERSION_MODIFIERS = listOf(
        "live", "acoustic", "remix", "slowed", "sped up", "speed up",
        "nightcore", "cover", "karaoke", "instrumental", "8d", "reverb", "mix"
    )

    fun score(
        expectedTitle: String,
        expectedArtist: String,
        expectedDurationSec: Int?,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Int,
        isSynced: Boolean
    ): Int {
        var points = if (isSynced) 500 else 0

        val normExpTitle = normalize(LyricsQueryNormalizer.cleanTitle(expectedTitle))
        val normCandTitle = normalize(LyricsQueryNormalizer.cleanTitle(candidateTitle))
        val normExpArtist = normalize(LyricsQueryNormalizer.primaryArtist(expectedArtist))
        val normCandArtist = normalize(LyricsQueryNormalizer.primaryArtist(candidateArtist))

        // Title match
        if (normExpTitle.isNotBlank() && normCandTitle.isNotBlank()) {
            when {
                normExpTitle == normCandTitle -> points += 180
                normCandTitle.contains(normExpTitle) || normExpTitle.contains(normCandTitle) -> points += 110
                else -> {
                    val overlap = tokenOverlapRatio(normExpTitle, normCandTitle)
                    points += (overlap * 100).toInt()
                    if (overlap == 0.0) points -= 180
                }
            }
        }

        // Artist match (skip penalty when source artist is a generic archive/placeholder label)
        val unknownArtists = setOf(
            "unknown artist",
            "unknown",
            "independent artist",
            "indonesian music archive",
            "archive stream",
            "various artists",
            "various",
            "uploader"
        )
        val expArtistKnown = normExpArtist.isNotBlank() && normExpArtist !in unknownArtists
        if (expArtistKnown && normCandArtist.isNotBlank()) {
            val fullCandArtist = normalize(candidateArtist)
            when {
                normExpArtist == normCandArtist || fullCandArtist.contains(normExpArtist) -> points += 150
                else -> {
                    val overlap = tokenOverlapRatio(normExpArtist, fullCandArtist)
                    if (overlap > 0.0) points += (overlap * 100).toInt()
                    else points -= 140
                }
            }
        }

        // Penalize mismatched version modifiers (e.g., slowed/live/acoustic/remix/cover LRC on studio track)
        val rawExpLower = expectedTitle.lowercase()
        val rawCandLower = candidateTitle.lowercase()
        for (mod in VERSION_MODIFIERS) {
            val candHas = rawCandLower.contains(mod)
            val expHas = rawExpLower.contains(mod)
            if (candHas != expHas) {
                points -= 180
            }
        }

        // Duration accuracy (critical for LRC timestamp sync)
        if (expectedDurationSec != null && expectedDurationSec > 0 && candidateDurationSec > 0) {
            val diff = kotlin.math.abs(candidateDurationSec - expectedDurationSec)
            points += when {
                diff <= 2 -> 160
                diff <= 5 -> 110
                diff <= 10 -> 50
                diff <= 20 -> 0
                else -> -140 - (diff - 20).coerceAtMost(120)
            }
        }

        return points
    }

    private fun normalize(text: String): String = text
        .lowercase()
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

    private fun tokenOverlapRatio(a: String, b: String): Double {
        val tokensA = a.split(' ').filter { it.length >= 2 }.toSet()
        val tokensB = b.split(' ').filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val shared = tokensA.intersect(tokensB).size.toDouble()
        return shared / maxOf(tokensA.size, tokensB.size).toDouble()
    }
}

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val METADATA_TAG_REGEX = Regex("""^\[(?:ar|ti|al|au|length|by|offset|re|ve):.*]$""", RegexOption.IGNORE_CASE)

    data class ParsedLyrics(
        val lines: List<LyricLine>,
        val isSynced: Boolean
    )

    fun parse(rawLrc: String?, plainLyrics: String? = null): ParsedLyrics {
        if (!rawLrc.isNullOrBlank()) {
            val offsetMs = OFFSET_TAG_REGEX.find(rawLrc)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val parsed = mutableListOf<LyricLine>()
            rawLrc.lines().forEach { line ->
                val matches = TIMESTAMP_REGEX.findAll(line).toList()
                if (matches.isNotEmpty()) {
                    val cleanText = line.replace(TIMESTAMP_REGEX, "").trim()
                    if (cleanText.isNotBlank()) {
                        matches.forEach { match ->
                            val min = match.groupValues[1].toLongOrNull() ?: 0L
                            val sec = match.groupValues[2].toLongOrNull() ?: 0L
                            val fracRaw = match.groupValues[3]
                            val ms = when (fracRaw.length) {
                                0 -> 0L
                                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                                else -> fracRaw.take(3).toLongOrNull() ?: 0L
                            }
                            val totalMs = (min * 60_000L + sec * 1_000L + ms - offsetMs).coerceAtLeast(0L)
                            parsed.add(LyricLine(timestampMs = totalMs, text = cleanText))
                        }
                    }
                }
            }
            if (parsed.isNotEmpty()) {
                return ParsedLyrics(
                    lines = parsed.sortedBy { it.timestampMs },
                    isSynced = true
                )
            }
        }

        val fallbackSource = plainLyrics?.takeIf { it.isNotBlank() } ?: rawLrc.orEmpty()
        val plainLines = fallbackSource.lines()
            .map { it.trim() }
            .filter { !METADATA_TAG_REGEX.matches(it) }
            .map { it.replace(TIMESTAMP_REGEX, "").trim() }
            .filter { it.isNotBlank() }
            .map { LyricLine(timestampMs = -1L, text = it) }

        return ParsedLyrics(lines = plainLines, isSynced = false)
    }

    fun estimateLineTimestamps(lines: List<LyricLine>, trackDurationMs: Long): List<LyricLine> {
        if (lines.isEmpty()) return emptyList()
        if (lines.any { it.timestampMs >= 0L }) return lines

        val effectiveDurationMs = trackDurationMs.takeIf { it > 15_000L } ?: 180_000L
        val introMs = (effectiveDurationMs * 0.05).toLong().coerceIn(1_500L, 10_000L)
        val outroMs = (effectiveDurationMs * 0.05).toLong().coerceIn(1_500L, 12_000L)
        val singingWindowMs = (effectiveDurationMs - introMs - outroMs).coerceAtLeast(10_000L)

        val weights = lines.map { it.text.length.coerceIn(12, 64).toLong() }
        val totalWeight = weights.sum().coerceAtLeast(1L)

        var elapsedWeight = 0L
        return lines.mapIndexed { index, line ->
            val ts = introMs + (singingWindowMs * elapsedWeight) / totalWeight
            elapsedWeight += weights[index]
            line.copy(timestampMs = ts.coerceIn(0L, (effectiveDurationMs - 500L).coerceAtLeast(0L)))
        }
    }
}
