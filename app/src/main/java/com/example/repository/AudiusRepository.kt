package com.example.repository

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.Track
import com.example.network.NetworkModule
import com.example.network.audius.AudiusParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AudiusRepository(private val musicRepository: MusicRepository) {

    suspend fun getTrendingTracks(genre: String? = null, limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val resp = NetworkModule.audiusApi.getTrendingTracks(
                    time = "week",
                    genre = genre,
                    limit = limit
                )
                if (!resp.isSuccessful) error("Trending request failed (${resp.code()})")
                AudiusParser.parseTracks(resp.body()?.string().orEmpty(), favIds)
            }
        }

    suspend fun getTrendingPlaylists(limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = NetworkModule.audiusApi.getTrendingPlaylists(time = "week", limit = limit)
                if (!resp.isSuccessful) error("Playlists request failed (${resp.code()})")
                AudiusParser.parseTrendingPlaylists(resp.body()?.string().orEmpty())
            }
        }

    suspend fun getPlaylistTracks(playlistId: String): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val resp = NetworkModule.audiusApi.getPlaylistTracks(playlistId)
                if (!resp.isSuccessful) error("Playlist tracks request failed (${resp.code()})")
                AudiusParser.parseTracks(resp.body()?.string().orEmpty(), favIds)
            }
        }

    suspend fun searchTracks(query: String, limit: Int = 25): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val resp = NetworkModule.audiusApi.searchTracks(query = query, limit = limit)
                if (!resp.isSuccessful) error("Search request failed (${resp.code()})")
                AudiusParser.parseTracks(resp.body()?.string().orEmpty(), favIds)
            }
        }

    suspend fun searchArtists(query: String, limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = NetworkModule.audiusApi.searchArtists(query = query, limit = limit)
                if (!resp.isSuccessful) error("Artist search failed (${resp.code()})")
                AudiusParser.parseArtists(resp.body()?.string().orEmpty())
            }
        }
}
