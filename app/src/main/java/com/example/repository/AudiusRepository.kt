package com.example.repository

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.Track
import com.example.network.NetworkModule
import com.example.network.audius.AudiusApi
import com.example.network.audius.AudiusParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response

class AudiusRepository(private val musicRepository: MusicRepository) {

    @Volatile
    private var discoveredHosts: List<String> = emptyList()

    @Volatile
    private var lastHostFetchMs: Long = 0L

    private val defaultHosts = listOf(
        "https://api.audius.co",
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co"
    )

    private suspend fun getCandidateHosts(): List<String> {
        val now = System.currentTimeMillis()
        if (discoveredHosts.isEmpty() || now - lastHostFetchMs > 30 * 60 * 1000L) {
            val fetched = runCatching {
                val resp = NetworkModule.openMusicApi.getJson("https://api.audius.co")
                if (resp.isSuccessful) {
                    AudiusParser.parseDiscoveryHosts(resp.body()?.string().orEmpty())
                } else emptyList()
            }.getOrDefault(emptyList())
            if (fetched.isNotEmpty()) {
                discoveredHosts = fetched.take(4)
                lastHostFetchMs = now
            }
        }
        return (discoveredHosts + defaultHosts).distinct().take(5)
    }

    private suspend fun <T> withHealthyHost(
        block: suspend (host: String, api: AudiusApi) -> Response<ResponseBody>,
        parser: (host: String, rawJson: String) -> T
    ): T {
        val hosts = getCandidateHosts()
        var lastError: Throwable? = null
        for (host in hosts.take(3)) {
            val attempt = runCatching {
                val api = NetworkModule.getAudiusApi(host)
                val resp = block(host, api)
                if (!resp.isSuccessful) error("Audius HTTP ${resp.code()}")
                val body = resp.body()?.string().orEmpty()
                if (body.isBlank()) error("Empty Audius response")
                parser(host, body)
            }
            if (attempt.isSuccess) {
                return attempt.getOrThrow()
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        throw lastError ?: IllegalStateException("Audius unavailable")
    }

    suspend fun getTrendingTracks(genre: String? = null, limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                withHealthyHost(
                    block = { _, api -> api.getTrendingTracks(time = "week", genre = genre, limit = limit) },
                    parser = { host, raw ->
                        AudiusParser.parseTracks(raw, favIds, host)
                            .filter { it.durationMs >= 45_000L }
                    }
                )
            }
        }

    suspend fun getIndonesianFullTracks(limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val host = getCandidateHosts().firstOrNull() ?: "https://api.audius.co"
                val api = NetworkModule.getAudiusApi(host)
                val queries = listOf("indonesia", "indo", "jakarta", "pop indo", "lagu", "bandung")
                val buckets = coroutineScope {
                    queries.map { q ->
                        async {
                            runCatching {
                                val resp = api.searchTracks(query = q, limit = 12)
                                if (resp.isSuccessful) {
                                    AudiusParser.parseTracks(resp.body()?.string().orEmpty(), favIds, host)
                                        .filter { it.durationMs >= 45_000L }
                                } else emptyList()
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }
                val interleaved = mutableListOf<Track>()
                val maxLen = buckets.maxOfOrNull { it.size } ?: 0
                for (i in 0 until maxLen) {
                    for (b in buckets) {
                        if (i < b.size) interleaved.add(b[i])
                    }
                }
                interleaved.distinctBy { it.id }.take(limit)
            }
        }

    suspend fun getTrendingPlaylists(limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withHealthyHost(
                    block = { _, api -> api.getTrendingPlaylists(time = "week", limit = limit) },
                    parser = { _, raw -> AudiusParser.parseTrendingPlaylists(raw) }
                )
            }
        }

    suspend fun getPlaylistTracks(playlistId: String): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                withHealthyHost(
                    block = { _, api -> api.getPlaylistTracks(playlistId) },
                    parser = { host, raw ->
                        AudiusParser.parseTracks(raw, favIds, host)
                            .filter { it.durationMs >= 45_000L }
                    }
                )
            }
        }

    suspend fun searchTracks(query: String, limit: Int = 25): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                withHealthyHost(
                    block = { _, api -> api.searchTracks(query = query, limit = limit) },
                    parser = { host, raw ->
                        AudiusParser.parseTracks(raw, favIds, host)
                            .filter { it.durationMs >= 45_000L }
                    }
                )
            }
        }

    suspend fun searchPlaylists(query: String, limit: Int = 15): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withHealthyHost(
                    block = { _, api -> api.searchPlaylists(query = query, limit = limit) },
                    parser = { _, raw -> AudiusParser.parseTrendingPlaylists(raw) }
                )
            }
        }

    suspend fun searchArtists(query: String, limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                withHealthyHost(
                    block = { _, api -> api.searchArtists(query = query, limit = limit) },
                    parser = { _, raw -> AudiusParser.parseArtists(raw) }
                )
            }
        }

    suspend fun getArtistTracks(userId: String, limit: Int = 25): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                withHealthyHost(
                    block = { _, api -> api.getArtistTracks(userId = userId, limit = limit) },
                    parser = { host, raw ->
                        AudiusParser.parseTracks(raw, favIds, host)
                            .filter { it.durationMs >= 45_000L }
                    }
                )
            }
        }
}
