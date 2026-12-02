package com.example.repository

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.Track
import com.example.network.NetworkModule
import com.example.network.catalog.ItunesCatalogParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class CatalogRepository(private val musicRepository: MusicRepository) {

    suspend fun getIndonesiaTopTracks(limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val rssResp = runCatching { NetworkModule.itunesCatalogApi.getIndonesiaTopSongs() }.getOrNull()
                val rssTracks = if (rssResp != null && rssResp.isSuccessful) {
                    ItunesCatalogParser.parseTopRssSongs(rssResp.body()?.string().orEmpty(), favIds)
                } else {
                    emptyList()
                }
                if (rssTracks.isNotEmpty()) {
                    rssTracks.take(limit)
                } else {
                    val fallback = NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "musik indonesia hits",
                        country = "ID",
                        entity = "song",
                        limit = limit
                    )
                    if (!fallback.isSuccessful) error("Catalog request failed (${fallback.code()})")
                    ItunesCatalogParser.parseSongs(fallback.body()?.string().orEmpty(), favIds)
                }
            }
        }

    suspend fun getIndonesianLocalTracks(limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val popIdResp = runCatching {
                    NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "pop indonesia",
                        country = "ID",
                        entity = "song",
                        limit = limit
                    )
                }.getOrNull()
                val indoResp = runCatching {
                    NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "musik indonesia",
                        country = "ID",
                        entity = "song",
                        limit = limit
                    )
                }.getOrNull()
                val indieResp = runCatching {
                    NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "indie indonesia",
                        country = "ID",
                        entity = "song",
                        limit = (limit / 2).coerceAtLeast(8)
                    )
                }.getOrNull()

                val popIdTracks = if (popIdResp != null && popIdResp.isSuccessful) {
                    ItunesCatalogParser.parseSongs(popIdResp.body()?.string().orEmpty(), favIds)
                } else emptyList()
                val indoTracks = if (indoResp != null && indoResp.isSuccessful) {
                    ItunesCatalogParser.parseSongs(indoResp.body()?.string().orEmpty(), favIds)
                } else emptyList()
                val indieTracks = if (indieResp != null && indieResp.isSuccessful) {
                    ItunesCatalogParser.parseSongs(indieResp.body()?.string().orEmpty(), favIds)
                } else emptyList()

                val merged = interleaveLists(popIdTracks, indoTracks, indieTracks)
                    .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
                if (merged.isNotEmpty()) {
                    merged.take(limit)
                } else {
                    getIndonesiaTopTracks(limit).getOrThrow()
                }
            }
        }

    suspend fun getIndonesianTrendingAlbums(limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val popAlbumsResp = runCatching {
                    NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "pop indonesia",
                        country = "ID",
                        entity = "album",
                        limit = limit
                    )
                }.getOrNull()
                val indieAlbumsResp = runCatching {
                    NetworkModule.itunesCatalogApi.searchCatalog(
                        term = "musik indonesia",
                        country = "ID",
                        entity = "album",
                        limit = limit
                    )
                }.getOrNull()

                val popAlbums = if (popAlbumsResp != null && popAlbumsResp.isSuccessful) {
                    ItunesCatalogParser.parseAlbums(popAlbumsResp.body()?.string().orEmpty())
                } else emptyList()
                val indoAlbums = if (indieAlbumsResp != null && indieAlbumsResp.isSuccessful) {
                    ItunesCatalogParser.parseAlbums(indieAlbumsResp.body()?.string().orEmpty())
                } else emptyList()

                (popAlbums + indoAlbums)
                    .distinctBy { it.id }
                    .take(limit)
            }
        }

    suspend fun searchTracks(query: String, limit: Int = 25): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val idResp = NetworkModule.itunesCatalogApi.searchCatalog(
                    term = query,
                    country = "ID",
                    entity = "song",
                    limit = limit
                )
                val idTracks = if (idResp.isSuccessful) {
                    ItunesCatalogParser.parseSongs(idResp.body()?.string().orEmpty(), favIds)
                } else {
                    emptyList()
                }
                if (idTracks.size >= 8) {
                    idTracks
                } else {
                    val globalResp = runCatching {
                        NetworkModule.itunesCatalogApi.searchCatalog(
                            term = query,
                            country = "US",
                            entity = "song",
                            limit = limit
                        )
                    }.getOrNull()
                    val globalTracks = if (globalResp != null && globalResp.isSuccessful) {
                        ItunesCatalogParser.parseSongs(globalResp.body()?.string().orEmpty(), favIds)
                    } else {
                        emptyList()
                    }
                    (idTracks + globalTracks).distinctBy { it.id }
                }
            }
        }

    suspend fun searchArtists(query: String, limit: Int = 12): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = NetworkModule.itunesCatalogApi.searchCatalog(
                    term = query,
                    country = "ID",
                    entity = "musicArtist",
                    limit = limit
                )
                val idArtists = if (resp.isSuccessful) {
                    ItunesCatalogParser.parseArtists(resp.body()?.string().orEmpty())
                } else emptyList()
                if (idArtists.isNotEmpty()) {
                    idArtists
                } else {
                    val globalResp = NetworkModule.itunesCatalogApi.searchCatalog(
                        term = query,
                        country = "US",
                        entity = "musicArtist",
                        limit = limit
                    )
                    if (!globalResp.isSuccessful) error("Artist catalog search failed (${globalResp.code()})")
                    ItunesCatalogParser.parseArtists(globalResp.body()?.string().orEmpty())
                }
            }
        }

    suspend fun searchAlbums(query: String, limit: Int = 15): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resp = NetworkModule.itunesCatalogApi.searchCatalog(
                    term = query,
                    country = "ID",
                    entity = "album",
                    limit = limit
                )
                val idAlbums = if (resp.isSuccessful) {
                    ItunesCatalogParser.parseAlbums(resp.body()?.string().orEmpty())
                } else emptyList()
                if (idAlbums.isNotEmpty()) {
                    idAlbums
                } else {
                    val globalResp = NetworkModule.itunesCatalogApi.searchCatalog(
                        term = query,
                        country = "US",
                        entity = "album",
                        limit = limit
                    )
                    if (!globalResp.isSuccessful) error("Album catalog search failed (${globalResp.code()})")
                    ItunesCatalogParser.parseAlbums(globalResp.body()?.string().orEmpty())
                }
            }
        }

    suspend fun lookupTracksById(id: String, limit: Int = 25): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val resp = NetworkModule.itunesCatalogApi.lookupById(
                    id = id,
                    country = "ID",
                    entity = "song",
                    limit = limit
                )
                if (!resp.isSuccessful) error("Lookup request failed (${resp.code()})")
                ItunesCatalogParser.parseSongs(resp.body()?.string().orEmpty(), favIds)
            }
        }

    private fun <T> interleaveLists(vararg lists: List<T>): List<T> {
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        val out = ArrayList<T>()
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) out.add(list[i])
            }
        }
        return out
    }
}
