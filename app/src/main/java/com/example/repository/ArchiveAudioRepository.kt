package com.example.repository

import com.example.domain.model.Track
import com.example.network.NetworkModule
import com.example.network.archive.ArchiveAudioParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class ArchiveAudioRepository(private val musicRepository: MusicRepository) {

    suspend fun getIndonesianFullTracks(limit: Int = 16): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                val luceneQuery = "(pop indonesia OR lagu indonesia OR musik indonesia) AND mediatype:(audio)"
                fetchTracksForLuceneQuery(
                    luceneQuery = luceneQuery,
                    sort = "downloads desc",
                    favIds = favIds,
                    limit = limit,
                    maxItemsToInspect = 6,
                    maxPerItem = 4
                )
            }
        }

    suspend fun searchTracks(query: String, limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = query.trim().replace(Regex("[\"'():\\\\]"), " ").replace(Regex("\\s+"), " ").trim()
                if (clean.isBlank()) return@runCatching emptyList()
                val favIds = musicRepository.favoriteIds.first()
                val tokens = clean.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
                val andTerms = if (tokens.isNotEmpty()) tokens.joinToString(" AND ") else clean

                // Use Lucene relevance ranking (sort = null) with title/creator/subject boost, excluding podcasts/audiobooks
                val excludeSpoken = "-collection:(podcasts OR librivoxaudio OR oldtimeradio)"
                val primaryQuery = "(title:(\"$clean\") OR title:($andTerms) OR creator:(\"$clean\") OR subject:(\"$clean\") OR ($andTerms)) AND mediatype:(audio) AND $excludeSpoken"
                var rawTracks = fetchTracksForLuceneQuery(
                    luceneQuery = primaryQuery,
                    sort = null,
                    favIds = favIds,
                    limit = limit * 2,
                    maxItemsToInspect = 8,
                    maxPerItem = 6
                )

                if (rawTracks.isEmpty() && tokens.size >= 2) {
                    val orTerms = tokens.joinToString(" OR ")
                    val broadQuery = "(title:($orTerms) OR ($orTerms)) AND mediatype:(audio) AND $excludeSpoken"
                    rawTracks = fetchTracksForLuceneQuery(
                        luceneQuery = broadQuery,
                        sort = null,
                        favIds = favIds,
                        limit = limit * 2,
                        maxItemsToInspect = 6,
                        maxPerItem = 5
                    )
                }

                rawTracks
                    .sortedByDescending { track ->
                        val titleLower = track.title.lowercase()
                        val artistLower = track.artist.lowercase()
                        val albumLower = track.album.lowercase()
                        var score = 0
                        if (titleLower.contains(clean.lowercase())) score += 10
                        if (artistLower.contains(clean.lowercase())) score += 6
                        score += tokens.count { titleLower.contains(it) } * 3
                        score += tokens.count { artistLower.contains(it) || albumLower.contains(it) }
                        score
                    }
                    .take(limit)
            }
        }

    private suspend fun fetchTracksForLuceneQuery(
        luceneQuery: String,
        sort: String?,
        favIds: Set<String>,
        limit: Int,
        maxItemsToInspect: Int,
        maxPerItem: Int
    ): List<Track> = coroutineScope {
        val searchResp = NetworkModule.archiveAudioApi.searchAudioItems(
            query = luceneQuery,
            sort = sort,
            rows = maxItemsToInspect + 4
        )
        if (!searchResp.isSuccessful) error("Archive search failed (${searchResp.code()})")
        val docs = ArchiveAudioParser.parseSearchIdentifiers(searchResp.body()?.string().orEmpty())
            .take(maxItemsToInspect)

        val lists = docs.map { doc ->
            async {
                runCatching {
                    val metaResp = NetworkModule.archiveAudioApi.getItemMetadata(doc.identifier)
                    if (!metaResp.isSuccessful) emptyList()
                    else ArchiveAudioParser.parseMetadataTracks(
                        identifier = doc.identifier,
                        docTitle = doc.title,
                        docCreator = doc.creator,
                        rawJson = metaResp.body()?.string().orEmpty(),
                        favoriteIds = favIds,
                        maxTracksPerItem = maxPerItem
                    )
                }.getOrDefault(emptyList())
            }
        }.awaitAll()

        interleave(lists)
            .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
            .take(limit)
    }

    private fun <T> interleave(lists: List<List<T>>): List<T> {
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
