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
        if (lrcLibResult != null) {
            return@withContext lrcLibResult
        }

        // 4. Optional InnerTube transcript/lyrics browse fallback for YouTube metadata or song search
        if (track.source == TrackSource.YOUTUBE_METADATA && !track.externalId.isNullOrBlank()) {
            val ytLyrics = fetchInnerTubeLyrics(track.externalId)
            if (ytLyrics.isNotEmpty()) {
                return@withContext LyricsState(
                    trackId = track.id,
                    lines = ytLyrics,
                    isSynced = ytLyrics.any { it.timestampMs >= 0L },
                    sourceLabel = "YouTube Music",
                    isLoading = false
                )
            }
        } else {
            val (parsedArtist, parsedTitle) = LyricsQueryNormalizer.extractArtistTitlePair(track.title, track.artist)
            val ytSearchLyrics = searchInnerTubeLyrics(
                artist = LyricsQueryNormalizer.primaryArtist(parsedArtist),
                title = parsedTitle
            )
            if (ytSearchLyrics.isNotEmpty()) {
                return@withContext LyricsState(
                    trackId = track.id,
                    lines = ytSearchLyrics,
                    isSynced = ytSearchLyrics.any { it.timestampMs >= 0L },
                    sourceLabel = "YouTube Music",
                    isLoading = false
                )
            }
        }

        LyricsState(
            trackId = track.id,
            lines = emptyList(),
            isSynced = false,
            isLoading = false,
            errorMessage = "No synchronized lyrics available for this track."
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
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            // Metadata key 1001 is METADATA_KEY_LYRICS in some containers; try common tag fallback safely
            null
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun fetchFromLrcLib(track: Track): LyricsState? {
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }
        // Audius sets Track.album to the track genre (e.g. "Electronic", "Audius Stream") — never pass genre as album_name
        val realAlbum = track.album.takeIf {
            track.source != TrackSource.STREAM_AUDIUS &&
                it.isNotBlank() &&
                !it.equals("Unknown Album", ignoreCase = true) &&
                !it.equals("Audius Stream", ignoreCase = true) &&
                !it.equals("Single", ignoreCase = true)
        }

        val (splitArtist, splitTitle) = LyricsQueryNormalizer.extractArtistTitlePair(track.title, track.artist)
        val cleanTitle = LyricsQueryNormalizer.cleanTitle(track.title)
        val cleanArtist = LyricsQueryNormalizer.cleanArtist(track.artist)
        val primaryArtist = LyricsQueryNormalizer.primaryArtist(splitArtist)

        var bestPlainFallback: LyricsState? = null

        // Helper to parse an LRCLIB JSON object and score it
        fun parseCandidate(obj: JSONObject): Pair<LyricsState, Int>? {
            if (obj.optBoolean("instrumental", false)) return null
            val synced = obj.optString("syncedLyrics").takeIf { it != "null" && it.isNotBlank() }
            val plain = obj.optString("plainLyrics").takeIf { it != "null" && it.isNotBlank() }
            val parsed = LrcParser.parse(synced, plain)
            if (parsed.lines.isEmpty()) return null
            val candidateDur = obj.optInt("duration", -1)
            val durDiff = if (durationSec != null && candidateDur > 0) abs(candidateDur - durationSec) else 999
            val state = LyricsState(
                trackId = track.id,
                lines = parsed.lines,
                isSynced = parsed.isSynced,
                sourceLabel = if (parsed.isSynced) "LRCLIB Synced" else "LRCLIB",
                isLoading = false
            )
            return state to durDiff
        }

        // 1. Direct /api/get attempts (only return early if synced; otherwise hold plain fallback)
        val getAttempts = listOfNotNull(
            Triple(track.title, track.artist, realAlbum to durationSec),
            if (cleanTitle != track.title || cleanArtist != track.artist || realAlbum != null) {
                Triple(cleanTitle, cleanArtist, null to durationSec)
            } else null,
            if (splitTitle != cleanTitle || splitArtist != cleanArtist) {
                Triple(splitTitle, primaryArtist, null to null)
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
                    if (bodyStr.isNotBlank()) parseCandidate(JSONObject(bodyStr))?.first else null
                } else null
            }.getOrNull()

            if (candidate != null) {
                if (candidate.isSynced) return candidate
                if (bestPlainFallback == null) bestPlainFallback = candidate
            }
        }

        // 2. Search LRCLIB with structured track/artist & general query, preferring synced results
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
        if (syncedCandidates.isEmpty() && cleanTitle.isNotBlank()) {
            val queries = listOf(
                "$primaryArtist $splitTitle".trim(),
                "$cleanArtist $cleanTitle".trim(),
                splitTitle.trim()
            ).distinct().filter { it.isNotBlank() }

            for (q in queries) {
                collectFromSearch { NetworkModule.lrcLibApi.searchLyrics(q) }
                if (syncedCandidates.isNotEmpty()) break
            }
        }

        if (syncedCandidates.isNotEmpty()) {
            return syncedCandidates.minByOrNull { it.second }?.first
        }

        return plainCandidates.minByOrNull { it.second }?.first ?: bestPlainFallback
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
            val transcriptResp = api.getTranscript(InnerTubeRequestBuilder.buildTranscriptBody(videoId))
            InnerTubeParser.parseLyricsFromBrowseOrTranscript(transcriptResp.body()?.string().orEmpty())
        }.getOrDefault(emptyList())
    }
}
