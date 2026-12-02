package com.example.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.HomeSection
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.repository.AudiusRepository
import com.example.repository.InnerTubeRepository
import com.example.repository.MusicRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val activeTab: SearchTab = SearchTab.ALL,
    val suggestions: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val trendingTracks: List<Track> = emptyList(),
    val trendingItems: List<DiscoveryItem> = emptyList(),
    val localMatches: List<Track> = emptyList(),
    val streamMatches: List<Track> = emptyList(),
    val results: List<DiscoveryItem> = emptyList(),
    val continuationToken: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val browsedDetailTitle: String? = null,
    val browsedDetailSections: List<HomeSection> = emptyList(),
    val isBrowsingDetail: Boolean = false
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val innerTubeRepository: InnerTubeRepository,
    private val audiusRepository: AudiusRepository,
    private val musicRepository: MusicRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val activeTabFlow = MutableStateFlow(SearchTab.ALL)
    private val suggestionsFlow = MutableStateFlow<List<String>>(emptyList())
    private val trendingTracksFlow = MutableStateFlow<List<Track>>(emptyList())
    private val trendingFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())
    private val streamMatchesFlow = MutableStateFlow<List<Track>>(emptyList())
    private val resultsFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())
    private val continuationFlow = MutableStateFlow<String?>(null)
    private val isLoadingFlow = MutableStateFlow(false)
    private val isLoadingMoreFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val hasSearchedFlow = MutableStateFlow(false)

    private val browsedTitleFlow = MutableStateFlow<String?>(null)
    private val browsedSectionsFlow = MutableStateFlow<List<HomeSection>>(emptyList())
    private val isBrowsingFlow = MutableStateFlow(false)

    private val baseSearchMeta = combine(
        queryFlow,
        activeTabFlow,
        suggestionsFlow,
        innerTubeRepository.observeSearchHistory(),
        trendingFlow
    ) { q, tab, sugg, history, trending ->
        BaseSearchMeta(q, tab, sugg, history, trending)
    }

    private val resultsMeta = combine(
        streamMatchesFlow,
        resultsFlow,
        continuationFlow,
        isLoadingFlow,
        isLoadingMoreFlow
    ) { stream, results, cont, loading, loadingMore ->
        ResultsMeta(stream, results, cont, loading, loadingMore)
    }

    private val detailMeta = combine(
        errorFlow,
        hasSearchedFlow,
        browsedTitleFlow,
        browsedSectionsFlow,
        isBrowsingFlow
    ) { err, searched, title, sections, browsing ->
        DetailMeta(err, searched, title, sections, browsing)
    }

    val uiState: StateFlow<SearchUiState> = combine(
        baseSearchMeta,
        resultsMeta,
        detailMeta,
        trendingTracksFlow,
        combine(musicRepository.allTracks, musicRepository.favoriteIds) { t, f -> t to f }
    ) { base, res, detail, trendingTracks, localPair ->
        val (allLocal, favIds) = localPair
        val q = base.query.trim()
        val localMatches = if (q.isBlank()) {
            emptyList()
        } else {
            allLocal.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }.take(10)
        }
        SearchUiState(
            query = base.query,
            activeTab = base.tab,
            suggestions = base.suggestions,
            searchHistory = base.history,
            trendingTracks = trendingTracks.map { it.copy(isFavorite = favIds.contains(it.id)) },
            trendingItems = base.trending,
            localMatches = localMatches,
            streamMatches = res.streamMatches.map { it.copy(isFavorite = favIds.contains(it.id)) },
            results = res.results,
            continuationToken = res.continuation,
            isLoading = res.isLoading,
            isLoadingMore = res.isLoadingMore,
            errorMessage = detail.error,
            hasSearched = detail.hasSearched,
            browsedDetailTitle = detail.title,
            browsedDetailSections = detail.sections,
            isBrowsingDetail = detail.isBrowsing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState()
    )

    init {
        viewModelScope.launch {
            queryFlow
                .debounce(300L)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.isNotBlank()) {
                        suggestionsFlow.value = innerTubeRepository.getSearchSuggestions(q)
                    } else {
                        suggestionsFlow.value = emptyList()
                    }
                }
        }
        loadTrending()
    }

    private fun loadTrending() {
        viewModelScope.launch {
            val audiusJob = async { audiusRepository.getTrendingTracks(limit = 10) }
            val ytJob = async { innerTubeRepository.browseDetail("FEmusic_explore") }
            audiusJob.await().onSuccess { trendingTracksFlow.value = it }
            ytJob.await().onSuccess { res -> trendingFlow.value = res.sections.flatMap { it.items }.take(10) }
        }
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
        if (newQuery.isBlank()) {
            hasSearchedFlow.value = false
            streamMatchesFlow.value = emptyList()
            resultsFlow.value = emptyList()
            continuationFlow.value = null
            errorFlow.value = null
        }
    }

    fun onSelectTab(tab: SearchTab) {
        if (activeTabFlow.value == tab) return
        activeTabFlow.value = tab
        if (queryFlow.value.isNotBlank() && hasSearchedFlow.value) {
            submitSearch(queryFlow.value)
        }
    }

    fun submitSearch(explicitQuery: String = queryFlow.value) {
        val clean = explicitQuery.trim()
        if (clean.isEmpty()) return
        queryFlow.value = clean
        suggestionsFlow.value = emptyList()
        hasSearchedFlow.value = true
        isLoadingFlow.value = true
        errorFlow.value = null

        viewModelScope.launch {
            innerTubeRepository.saveSearchQuery(clean)

            val audiusJob = async {
                if (activeTabFlow.value == SearchTab.ALL || activeTabFlow.value == SearchTab.SONGS) {
                    audiusRepository.searchTracks(clean, limit = 15)
                } else {
                    Result.success(emptyList())
                }
            }
            val ytJob = async { innerTubeRepository.search(clean, activeTabFlow.value) }

            val audiusRes = audiusJob.await()
            audiusRes.onSuccess { streamMatchesFlow.value = it }

            ytJob.await()
                .onSuccess { page ->
                    resultsFlow.value = page.items
                    continuationFlow.value = page.continuationToken
                }
                .onFailure { err ->
                    resultsFlow.value = emptyList()
                    continuationFlow.value = null
                    if (streamMatchesFlow.value.isEmpty()) {
                        errorFlow.value = err.message ?: "Unable to complete search."
                    }
                }
            isLoadingFlow.value = false
        }
    }

    fun loadMore() {
        val token = continuationFlow.value ?: return
        if (isLoadingMoreFlow.value || isLoadingFlow.value) return
        isLoadingMoreFlow.value = true

        viewModelScope.launch {
            innerTubeRepository.search(queryFlow.value, activeTabFlow.value, continuationToken = token)
                .onSuccess { page ->
                    resultsFlow.value = (resultsFlow.value + page.items).distinctBy { it.id + it.title }
                    continuationFlow.value = page.continuationToken
                }
            isLoadingMoreFlow.value = false
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch { innerTubeRepository.deleteSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { innerTubeRepository.clearSearchHistory() }
    }

    fun browseItem(item: DiscoveryItem) {
        val browseId = item.browseId ?: return
        viewModelScope.launch {
            browsedTitleFlow.value = item.title
            browsedSectionsFlow.value = emptyList()
            isBrowsingFlow.value = true
            innerTubeRepository.browseDetail(browseId)
                .onSuccess { res -> browsedSectionsFlow.value = res.sections }
            isBrowsingFlow.value = false
        }
    }

    fun closeBrowseDetail() {
        browsedTitleFlow.value = null
        browsedSectionsFlow.value = emptyList()
        isBrowsingFlow.value = false
    }

    private data class BaseSearchMeta(
        val query: String,
        val tab: SearchTab,
        val suggestions: List<String>,
        val history: List<String>,
        val trending: List<DiscoveryItem>
    )

    private data class ResultsMeta(
        val streamMatches: List<Track>,
        val results: List<DiscoveryItem>,
        val continuation: String?,
        val isLoading: Boolean,
        val isLoadingMore: Boolean
    )

    private data class DetailMeta(
        val error: String?,
        val hasSearched: Boolean,
        val title: String?,
        val sections: List<HomeSection>,
        val isBrowsing: Boolean
    )
}
