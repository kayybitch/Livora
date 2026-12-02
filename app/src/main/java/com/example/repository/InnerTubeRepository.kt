package com.example.repository

import com.example.data.local.PreferencesDataStore
import com.example.database.dao.HistoryDao
import com.example.database.entity.SearchHistoryEntity
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.HomeSection
import com.example.domain.model.SearchTab
import com.example.network.NetworkModule
import com.example.network.innertube.InnerTubeBrowseResult
import com.example.network.innertube.InnerTubeParser
import com.example.network.innertube.InnerTubeRequestBuilder
import com.example.network.innertube.InnerTubeSearchPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject

class InnerTubeRepository(
    private val historyDao: HistoryDao,
    private val preferencesDataStore: PreferencesDataStore
) {

    fun observeSearchHistory(): Flow<List<String>> =
        historyDao.observeSearchHistory(15).map { list -> list.map { it.query } }

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            historyDao.upsertSearchHistory(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        historyDao.deleteSearchQuery(query)
    }

    suspend fun clearSearchHistory() {
        historyDao.clearSearchHistory()
    }

    suspend fun fetchHomeDiscovery(): Result<List<HomeSection>> = withContext(Dispatchers.IO) {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val homeResponse = api.browse(InnerTubeRequestBuilder.buildBrowseBody("FEmusic_home"))
            val homeJson = homeResponse.body()?.string().orEmpty()
            var parsed = InnerTubeParser.parseHomeBrowse(homeJson)
            if (parsed.sections.isEmpty()) {
                val exploreResp = api.browse(InnerTubeRequestBuilder.buildBrowseBody("FEmusic_explore"))
                val exploreJson = exploreResp.body()?.string().orEmpty()
                parsed = InnerTubeParser.parseHomeBrowse(exploreJson)
            }
            parsed.sections
        }
    }

    suspend fun browseDetail(browseId: String, continuation: String? = null): Result<InnerTubeBrowseResult> =
        withContext(Dispatchers.IO) {
            val settings = preferencesDataStore.settingsFlow.first()
            if (!settings.innerTubeEnabled) {
                return@withContext Result.failure(IllegalStateException("Experimental InnerTube provider is disabled in Settings."))
            }
            runCatching {
                val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
                val response = if (continuation != null) {
                    api.browse(
                        body = InnerTubeRequestBuilder.buildContinuationBody(continuation),
                        continuation = continuation,
                        continuationParam = continuation
                    )
                } else {
                    api.browse(InnerTubeRequestBuilder.buildBrowseBody(browseId))
                }
                if (!response.isSuccessful) {
                    error("Browse error (${response.code()})")
                }
                InnerTubeParser.parseHomeBrowse(response.body()?.string().orEmpty())
            }
        }

    suspend fun search(
        query: String,
        tab: SearchTab,
        continuationToken: String? = null
    ): Result<InnerTubeSearchPage> = withContext(Dispatchers.IO) {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled) {
            return@withContext Result.failure(
                IllegalStateException("Experimental InnerTube discovery is turned off. Enable it in Profile > Settings.")
            )
        }
        runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val response = if (!continuationToken.isNullOrBlank()) {
                api.search(
                    body = InnerTubeRequestBuilder.buildContinuationBody(continuationToken),
                    continuation = continuationToken,
                    continuationParam = continuationToken
                )
            } else {
                api.search(body = InnerTubeRequestBuilder.buildSearchBody(query, tab))
            }
            if (!response.isSuccessful) {
                error("Search request failed (${response.code()})")
            }
            InnerTubeParser.parseSearchResponse(response.body()?.string().orEmpty())
        }
    }

    suspend fun getSearchSuggestions(input: String): List<String> = withContext(Dispatchers.IO) {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled || input.isBlank()) return@withContext emptyList()
        runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val response = api.getSearchSuggestions(InnerTubeRequestBuilder.buildSuggestionsBody(input))
            if (!response.isSuccessful) return@runCatching emptyList()
            InnerTubeParser.parseSearchSuggestions(response.body()?.string().orEmpty())
        }.getOrDefault(emptyList())
    }

    suspend fun getRelatedQueue(videoId: String, playlistId: String? = null): Result<List<DiscoveryItem>> =
        withContext(Dispatchers.IO) {
            val settings = preferencesDataStore.settingsFlow.first()
            if (!settings.innerTubeEnabled) return@withContext Result.success(emptyList())
            runCatching {
                val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
                val nextResp = api.next(InnerTubeRequestBuilder.buildNextBody(videoId, playlistId))
                val (_, nextQueue) = InnerTubeParser.parseNextLyricsBrowseIdAndQueue(
                    nextResp.body()?.string().orEmpty()
                )
                if (nextQueue.isNotEmpty()) {
                    nextQueue
                } else {
                    val queueResp = api.getQueue(
                        InnerTubeRequestBuilder.buildQueueBody(listOf(videoId), playlistId)
                    )
                    InnerTubeParser.parseNextLyricsBrowseIdAndQueue(
                        queueResp.body()?.string().orEmpty()
                    ).second
                }
            }
        }

    /**
     * Fetches non-streaming metadata summary (title, author, duration) for inspection.
     * Strictly avoids extracting audio stream URLs or bypassing authentication.
     */
    suspend fun getPlayerMetadataSummary(videoId: String): Result<String?> = withContext(Dispatchers.IO) {
        val settings = preferencesDataStore.settingsFlow.first()
        if (!settings.innerTubeEnabled) return@withContext Result.success(null)
        runCatching {
            val api = NetworkModule.getInnerTubeApi(settings.customBackendUrl)
            val resp = api.playerMetadata(InnerTubeRequestBuilder.buildPlayerMetadataBody(videoId))
            val json = JSONObject(resp.body()?.string().orEmpty())
            val details = json.optJSONObject("videoDetails")
            details?.optString("shortDescription")?.takeIf { it.isNotBlank() }
        }
    }
}
