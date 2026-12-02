package com.example.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.data.local.PreferencesDataStore
import com.example.database.dao.LyricsDao
import com.example.database.entity.CustomLyricsEntity
import com.example.domain.model.LyricLine
import com.example.domain.model.LyricsState
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.network.NetworkModule
import com.example.network.innertube.InnerTubeParser
import com.example.network.innertube.InnerTubeRequestBuilder
import com.example.network.lyrics.LrcParser
import com.example.network.lyrics.LyricsQueryNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class LyricsRepository(
    private val context: Context,
    private val lyricsDao: LyricsDao,
    private val preferencesDataStore: PreferencesDataStore
) {

    suspend fun loadLyricsForTrack(track: Track): LyricsState = withContext(Dispatchers.IO) {
        // 1. User-imported custom .lrc lyrics stored in Room
        lyricsDao.getCustomLyrics(track.id)?.let { custom ->
            val parsed = LrcParser.parse(custom.lrcContent)
            if (parsed.lines.isNotEmpty()) {
                return@withContext LyricsState(
                    trackId = track.id,
                    lines = parsed.lines,
                    isSynced = parsed.isSynced,
                    sourceLabel = "Local LRC",
                    isLoading = false
                )
            }
        }

        // 2. Embedded lyrics metadata inside local audio file (if present)
        if (track.source == TrackSource.LOCAL && track.uri.isNotBlank()) {
            extractEmbeddedLyrics(track.uri)?.let { embedded ->
                val parsed = LrcParser.parse(embedded, embedded)
                if (parsed.lines.isNotEmpty()) {
                    return@withContext LyricsState(
                        trackId = track.id,
                        lines = parsed.lines,
                        isSynced = parsed.isSynced,
                        sourceLabel = "Embedded Tag",
                        isLoading = false
                    )
                }
            }
        }

        // 3. Authorized LRCLIB public synced lyrics lookup
        val lrcLibResult = fetchFromLrcLib(track)
        if (lrcLibResult != null && lrcLibResult.isSynced) {
            return@withContext lrcLibResult
        }

        // 4. Optional InnerTube plain/timed lyrics fallback (when LRCLIB only had plain or nothing)
        val ytLyrics = if (track.source == TrackSource.YOUTUBE_METADATA && !track.externalId.isNullOrBlank()) {
            fetchInnerTubeLyrics(track.externalId)
        } else {
            val (parsedArtist, parsedTitle) = LyricsQueryNormalizer.extractArtistTitlePair(track.title, track.artist)
            searchInnerTubeLyrics(
                artist = LyricsQueryNormalizer.primaryArtist(parsedArtist),
                title = parsedTitle
            )
        }
        val ytHasSynced = ytLyrics.any { it.timestampMs >= 0L }
        if (ytLyrics.isNotEmpty() && (ytHasSynced || lrcLibResult == null)) {
            return@withContext LyricsState(
                trackId = track.id,
                lines = ytLyrics,
                isSynced = ytHasSynced,
                isPreviewAudio = false,
                sourceLabel = if (ytHasSynced) "YouTube Timed" else "Online Lyrics",
                isLoading = false
            )
        }

        if (lrcLibResult != null) {
            return@withContext lrcLibResult
        }

        LyricsState(
            trackId = track.id,
            lines = emptyList(),
            isSynced = false,
            isPreviewAudio = false,
            isLoading = false,
            errorMessage = "No lyrics available for this track."
        )
    }

    suspend fun importLrcFile(trackId: String, uri: Uri): Result<LyricsState> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read selected LRC file.")
            val parsed = LrcParser.parse(text, text)
            if (parsed.lines.isEmpty()) {
                error("Selected file does not contain valid lyrics text.")
            }
            lyricsDao.saveCustomLyrics(CustomLyricsEntity(trackId = trackId, lrcContent = text))
            LyricsState(
                trackId = trackId,
                lines = parsed.lines,
                isSynced = parsed.isSynced,
                sourceLabel = "Imported LRC",
                isLoading = false
            )
        }
    }

    private fun extractEmbeddedLyrics(uriString: String): String? {
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                val header = ByteArray(10)
                if (stream.read(header) != 10) return@runCatching null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return@runCatching null
                }
                val majorVersion = header[3].toInt() and 0xFF
                if (majorVersion !in 3..4) return@runCatching null
                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val safeReadSize = tagSize.coerceAtMost(512 * 1024)
                if (safeReadSize <= 10) return@runCatching null
                val buffer = ByteArray(safeReadSize)
                var totalRead = 0
                while (totalRead < safeReadSize) {
                    val read = stream.read(buffer, totalRead, safeReadSize - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                parseId3UsltFrame(buffer, totalRead, majorVersion)
            }
        }.getOrNull()
    }

    private fun parseId3UsltFrame(data: ByteArray, length: Int, majorVersion: Int): String? {
        var pos = 0
        while (pos + 10 <= length) {
            val frameId = String(data, pos, 4, Charsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (majorVersion == 4) {
                ((data[pos + 4].toInt() and 0x7F) shl 21) or
                    ((data[pos + 5].toInt() and 0x7F) shl 14) or
                    ((data[pos + 6].toInt() and 0x7F) shl 7) or
                    (data[pos + 7].toInt() and 0x7F)
            } else {
                ((data[pos + 4].toInt() and 0xFF) shl 24) or
                    ((data[pos + 5].toInt() and 0xFF) shl 16) or
                    ((data[pos + 6].toInt() and 0xFF) shl 8) or
                    (data[pos + 7].toInt() and 0xFF)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > length) break
            if (frameId == "USLT" && frameSize > 4) {
                val encoding = data[pos].toInt() and 0xFF
                // Skip encoding (1 byte) + language (3 bytes) + content descriptor up to null terminator
                val charset = when (encoding) {
                    1 -> Charsets.UTF_16
                    2 -> Charsets.UTF_16BE
                    3 -> Charsets.UTF_8
                    else -> Charsets.ISO_8859_1
                }
                var textStart = pos + 4
                if (encoding == 1 || encoding == 2) {
                    while (textStart + 1 < pos + frameSize) {
                        if (data[textStart] == 0.toByte() && data[textStart + 1] == 0.toByte()) {
                            textStart += 2
                            break
                        }
                        textStart += 2
                    }
                } else {
                    while (textStart < pos + frameSize) {
                        if (data[textStart] == 0.toByte()) {
                            textStart += 1
                            break
                        }
                        textStart += 1
                    }
                }
                if (textStart < pos + frameSize) {
                    val extracted = String(data, textStart, (pos + frameSize) - textStart, charset)
                        .trim('\u0000', ' ', '\r', '\n')
                    if (extracted.isNotBlank()) return extracted
                }
            }
            pos += frameSize
        }
        return null
    }

    private suspend fun fetchFromLrcLib(track: Track): LyricsState? {
        val targetDurationMs = track.fullDurationMs.takeIf { it > 0L } ?: track.durationMs
        val durationSec = (targetDurationMs / 1000L).toInt().takeIf { it > 15 }
        // Audius sets Track.album to the track genre (e.g. "Electronic", "Audius Stream") — never pass genre as album_name
        val realAlbum = track.album.takeIf {
            track.source != TrackSource.STREAM_AUDIUS &&
                it.isNotBlank() &&
                !it.equals("Unknown Album", ignoreCase = true) &&
                !it.equals("Audius Stream", ignoreCase = true) &&
                !it.equals("Single", ignoreCase = true) &&
                !it.equals("Catalog", ignoreCase = true) &&
                !it.equals("Indonesia Top", ignoreCase = true)
        }

        val (splitArtist, splitTitle) = LyricsQueryNormalizer.extractArtistTitlePair(track.title, track.artist)
        val cleanTitle = LyricsQueryNormalizer.cleanTitle(track.title)
        val cleanArtist = LyricsQueryNormalizer.cleanArtist(track.artist)
        val primaryArtist = LyricsQueryNormalizer.primaryArtist(splitArtist)

        var bestPlainFallback: Pair<LyricsState, Int>? = null

        // Helper to parse an LRCLIB JSON object and score its title/artist/version/duration accuracy
        fun parseCandidate(obj: JSONObject): Pair<LyricsState, Int>? {
            if (obj.optBoolean("instrumental", false)) return null
            val synced = obj.optString("syncedLyrics").takeIf { it != "null" && it.isNotBlank() }
            val plain = obj.optString("plainLyrics").takeIf { it != "null" && it.isNotBlank() }
            val parsed = LrcParser.parse(synced, plain)
            if (parsed.lines.isEmpty()) return null

            val candidateDur = obj.optInt("duration", -1)
            val candidateTitle = obj.optString("trackName").ifBlank { obj.optString("name") }
            val candidateArtist = obj.optString("artistName")
            val matchScore = com.example.network.lyrics.LyricsCandidateScorer.score(
                expectedTitle = splitTitle,
                expectedArtist = primaryArtist,
                expectedDurationSec = durationSec,
                candidateTitle = candidateTitle,
                candidateArtist = candidateArtist,
                candidateDurationSec = candidateDur,
                isSynced = parsed.isSynced
            )
            // Guard only against wildly mismatched duration (>90s) while preferring closer duration matches via scorer
            if (parsed.isSynced && durationSec != null && candidateDur > 0 && abs(candidateDur - durationSec) > 90) {
                return null
            }

            val state = LyricsState(
                trackId = track.id,
                lines = parsed.lines,
                isSynced = parsed.isSynced,
                isPreviewAudio = false,
                sourceLabel = if (parsed.isSynced) "LRCLIB Synced" else "LRCLIB",
                isLoading = false
            )
            return state to matchScore
        }

        // 1. Direct /api/get attempts (only return early if synced AND closely matched)
        val getAttempts = listOfNotNull(
            Triple(track.title, track.artist, realAlbum to durationSec),
            if (cleanTitle != track.title || cleanArtist != track.artist || realAlbum != null) {
                Triple(cleanTitle, cleanArtist, null to durationSec)
            } else null,
            if (splitTitle != cleanTitle || splitArtist != cleanArtist) {
                Triple(splitTitle, primaryArtist, null to durationSec)
            } else null
        ).distinct()

        for ((qTitle, qArtist, albumAndDur) in getAttempts) {
            if (qTitle.isBlank() || qArtist.isBlank()) continue
            val candidate = runCatching {
                val resp = NetworkModule.lrcLibApi.getLyrics(
                    trackName = qTitle,
                    artistName = qArtist,
                    albumName = albumAndDur.first,
                    durationSeconds = albumAndDur.second
                )
                if (resp.isSuccessful) {
                    val bodyStr = resp.body()?.string().orEmpty()
                    if (bodyStr.isNotBlank()) parseCandidate(JSONObject(bodyStr)) else null
                } else null
            }.getOrNull()

            if (candidate != null) {
                if (candidate.first.isSynced && candidate.second >= 500) return candidate.first
                if (bestPlainFallback == null || candidate.second > bestPlainFallback.second) {
                    bestPlainFallback = candidate
                }
            }
        }

        // 2. Search LRCLIB with structured track/artist & general query, scoring synced results accurately
        val syncedCandidates = mutableListOf<Pair<LyricsState, Int>>()
        val plainCandidates = mutableListOf<Pair<LyricsState, Int>>()

        suspend fun collectFromSearch(call: suspend () -> retrofit2.Response<okhttp3.ResponseBody>) {
            runCatching {
                val resp = call()
                if (!resp.isSuccessful) return@runCatching
                val arr = JSONArray(resp.body()?.string().orEmpty())
                val limit = minOf(arr.length(), 15)
                for (i in 0 until limit) {
                    val item = arr.optJSONObject(i) ?: continue
                    val parsed = parseCandidate(item) ?: continue
                    if (parsed.first.isSynced) {
                        syncedCandidates.add(parsed)
                    } else {
                        plainCandidates.add(parsed)
                    }
                }
            }
        }

        if (splitTitle.isNotBlank() && primaryArtist.isNotBlank()) {
            collectFromSearch { NetworkModule.lrcLibApi.searchLyricsByTrackArtist(splitTitle, primaryArtist) }
        }
        val bestSoFar = syncedCandidates.maxByOrNull { it.second }?.second ?: 0
        if (bestSoFar < 650 && cleanTitle.isNotBlank()) {
            val queries = listOf(
                "$primaryArtist $splitTitle".trim(),
                "$cleanArtist $cleanTitle".trim(),
                splitTitle.trim()
            ).distinct().filter { it.isNotBlank() }

            for (q in queries) {
                collectFromSearch { NetworkModule.lrcLibApi.searchLyrics(q) }
                if ((syncedCandidates.maxByOrNull { it.second }?.second ?: 0) >= 650) break
            }
        }

        val bestSynced = syncedCandidates.maxByOrNull { it.second }
        if (bestSynced != null && bestSynced.second >= 380) {
            return bestSynced.first
        }

        return plainCandidates.maxByOrNull { it.second }?.first ?: bestPlainFallback?.first
    }

    private suspend fun searchInnerTubeLyrics(artist: String, title: String): List<LyricLine> {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled) return emptyList()
        val query = "$artist $title".trim()
        if (query.isBlank()) return emptyList()
        return runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val searchResp = api.search(InnerTubeRequestBuilder.buildSearchBody(query, SearchTab.SONGS))
            val page = InnerTubeParser.parseSearchResponse(searchResp.body()?.string().orEmpty())
            val videoId = page.items.firstOrNull { !it.videoId.isNullOrBlank() }?.videoId ?: return emptyList()
            fetchInnerTubeLyrics(videoId)
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchInnerTubeLyrics(videoId: String): List<LyricLine> {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled) return emptyList()
        return runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val nextResp = api.next(InnerTubeRequestBuilder.buildNextBody(videoId))
            val (lyricsBrowseId, _) = InnerTubeParser.parseNextLyricsBrowseIdAndQueue(
                nextResp.body()?.string().orEmpty()
            )
            if (!lyricsBrowseId.isNullOrBlank()) {
                val browseResp = api.browse(InnerTubeRequestBuilder.buildBrowseBody(lyricsBrowseId))
                val browseLines = InnerTubeParser.parseLyricsFromBrowseOrTranscript(browseResp.body()?.string().orEmpty())
                if (browseLines.isNotEmpty()) return@runCatching browseLines
            }
            emptyList()
        }.getOrDefault(emptyList())
    }
}
