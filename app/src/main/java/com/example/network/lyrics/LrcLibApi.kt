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

    fun cleanTitle(rawTitle: String): String {
        val stripped = rawTitle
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
        val trimmedTitle = rawTitle.trim()
        val parts = trimmedTitle.split(DASH_SPLIT_REGEX, limit = 2)
        if (parts.size == 2) {
            val leftArtist = cleanArtist(parts[0])
            val rightTitle = cleanTitle(parts[1])
            if (leftArtist.isNotBlank() && rightTitle.isNotBlank()) {
                return leftArtist to rightTitle
            }
        }
        return cleanArtist(rawArtist) to cleanTitle(trimmedTitle)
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
}
