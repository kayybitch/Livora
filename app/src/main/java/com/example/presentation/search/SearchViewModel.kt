package com.example.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.HomeSection
import com.example.domain.model.SearchContentType
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.network.openmusic.OpenMusicUtils
import com.example.repository.ArchiveAudioRepository
import com.example.repository.AudiusRepository
import com.example.repository.InnerTubeRepository
import com.example.repository.MusicRepository
import com.example.repository.OpenMusicRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val activeTab: SearchTab = SearchTab.ALL,
    val suggestions: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val trendingTracks: List<Track> = emptyList(),
    val trendingPlaylists: List<DiscoveryItem> = emptyList(),
    val localMatches: List<Track> = emptyList(),
    val streamMatches: List<Track> = emptyList(),
    val artistMatches: List<DiscoveryItem> = emptyList(),
    val playlistMatches: List<DiscoveryItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val browsedDetailTitle: String? = null,
    val browsedPlayableTracks: List<Track> = emptyList(),
    val browsedDetailSections: List<HomeSection> = emptyList(),
    val isBrowsingDetail: Boolean = false
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val innerTubeRepository: InnerTubeRepository,
    private val openMusicRepository: OpenMusicRepository,
    private val audiusRepository: AudiusRepository,
    private val archiveAudioRepository: ArchiveAudioRepository,
    private val musicRepository: MusicRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val activeTabFlow = MutableStateFlow(SearchTab.ALL)
    private val suggestionsFlow = MutableStateFlow<List<String>>(emptyList())
    private val trendingTracksFlow = MutableStateFlow<List<Track>>(emptyList())
    private val trendingPlaylistsFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())

    private val streamMatchesFlow = MutableStateFlow<List<Track>>(emptyList())
    private val artistMatchesFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())
    private val playlistMatchesFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val hasSearchedFlow = MutableStateFlow(false)

    private val browsedTitleFlow = MutableStateFlow<String?>(null)
    private val browsedPlayableTracksFlow = MutableStateFlow<List<Track>>(emptyList())
    private val browsedSectionsFlow = MutableStateFlow<List<HomeSection>>(emptyList())
    private val isBrowsingFlow = MutableStateFlow(false)

    private var activeSearchJob: Job? = null
    private var lastCompletedQueryKey: String? = null

    private val baseSearchMeta = combine(
        queryFlow,
        activeTabFlow,
        suggestionsFlow,
        innerTubeRepository.observeSearchHistory(),
        combine(trendingTracksFlow, trendingPlaylistsFlow) { t, p -> t to p }
    ) { q, tab, sugg, history, trendingPair ->
        BaseSearchMeta(
            query = q,
            tab = tab,
            suggestions = sugg,
            history = history,
            trendingTracks = trendingPair.first,
            trendingPlaylists = trendingPair.second
        )
    }

    private val playableResultsMeta = combine(
        streamMatchesFlow,
        artistMatchesFlow,
        playlistMatchesFlow,
        isLoadingFlow,
        errorFlow
    ) { streams, artists, playlists, loading, error ->
        PlayableResultsMeta(
            streamMatches = streams,
            artistMatches = artists,
            playlistMatches = playlists,
            isLoading = loading,
            error = error
        )
    }

    private val detailMeta = combine(
        hasSearchedFlow,
        browsedTitleFlow,
        browsedPlayableTracksFlow,
        browsedSectionsFlow,
        isBrowsingFlow
    ) { searched, title, playableTracks, sections, browsing ->
        DetailMeta(searched, title, playableTracks, sections, browsing)
    }

    val uiState: StateFlow<SearchUiState> = combine(
        baseSearchMeta,
        playableResultsMeta,
        detailMeta,
        musicRepository.allTracks,
        musicRepository.favoriteIds
    ) { base, playable, detail, allLocal, favIds ->
        val q = base.query.trim()
        val localMatches = if (q.isBlank()) {
            emptyList()
        } else {
            allLocal.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }.take(12)
        }
        SearchUiState(
            query = base.query,
            activeTab = base.tab,
            suggestions = base.suggestions,
            searchHistory = base.history,
            trendingTracks = base.trendingTracks.map { it.copy(isFavorite = favIds.contains(it.id)) },
            trendingPlaylists = base.trendingPlaylists,
            localMatches = localMatches,
            streamMatches = playable.streamMatches.map { it.copy(isFavorite = favIds.contains(it.id)) },
            artistMatches = playable.artistMatches,
            playlistMatches = playable.playlistMatches,
            isLoading = playable.isLoading,
            errorMessage = playable.error,
            hasSearched = detail.hasSearched,
            browsedDetailTitle = detail.title,
            browsedPlayableTracks = detail.playableTracks.map { it.copy(isFavorite = favIds.contains(it.id)) },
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
                .debounce(260L)
                .distinctUntilChanged()
                .collect { q ->
                    val clean = q.trim()
                    if (clean.isNotBlank() && !hasSearchedFlow.value) {
                        val localHints = musicRepository.allTracks.value
                            .filter {
                                it.title.contains(clean, ignoreCase = true) ||
                                    it.artist.contains(clean, ignoreCase = true)
                            }
                            .flatMap { listOf(it.title, it.artist) }
                        val trendHints = trendingTracksFlow.value
                            .filter {
                                it.title.contains(clean, ignoreCase = true) ||
                                    it.artist.contains(clean, ignoreCase = true)
                            }
                            .flatMap { listOf(it.title, it.artist) }
                        val remoteSuggestions = runCatching {
                            innerTubeRepository.getSearchSuggestions(clean)
                        }.getOrDefault(emptyList())
                        suggestionsFlow.value = (localHints + trendHints + remoteSuggestions)
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinctBy { it.lowercase() }
                            .take(6)
                    } else {
                        suggestionsFlow.value = emptyList()
                    }
                }
        }
        // Auto-execute full song search after user pauses typing (>= 2 chars)
        viewModelScope.launch {
            queryFlow
                .debounce(700L)
                .distinctUntilChanged()
                .collect { q ->
                    val clean = q.trim()
                    val key = "${activeTabFlow.value.name}:${clean.lowercase()}"
                    if (clean.length >= 2 && key != lastCompletedQueryKey) {
                        submitSearch(clean, saveToHistory = false)
                    }
                }
        }
        loadTrending()
    }

    private fun loadTrending() {
        viewModelScope.launch {
            val openIndoJob = async { openMusicRepository.getIndonesianTrendingSongs(limit = 16) }
            val audiusIndoJob = async { audiusRepository.getIndonesianFullTracks(limit = 10) }
            val archiveIndoJob = async { archiveAudioRepository.getIndonesianFullTracks(limit = 10) }
            val audiusJob = async { audiusRepository.getTrendingTracks(limit = 10) }
            val playlistsJob = async { audiusRepository.getTrendingPlaylists(limit = 10) }

            val openIndo = openIndoJob.await().getOrDefault(emptyList())
            val audiusIndo = audiusIndoJob.await().getOrDefault(emptyList())
            val archiveIndo = archiveIndoJob.await().getOrDefault(emptyList())
            val audiusTop = audiusJob.await().getOrDefault(emptyList())
            val audiusPlaylists = playlistsJob.await().getOrDefault(emptyList())

            trendingTracksFlow.value = (openIndo + audiusIndo + archiveIndo + audiusTop)
                .filter { !it.isPreview && (it.durationMs == 0L || it.durationMs >= 45_000L) }
                .distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
                .take(26)
            trendingPlaylistsFlow.value = audiusPlaylists.distinctBy { it.id }
        }
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
        if (newQuery.isBlank()) {
            activeSearchJob?.cancel()
            lastCompletedQueryKey = null
            hasSearchedFlow.value = false
            isLoadingFlow.value = false
            streamMatchesFlow.value = emptyList()
            artistMatchesFlow.value = emptyList()
            playlistMatchesFlow.value = emptyList()
            errorFlow.value = null
        } else if (hasSearchedFlow.value) {
            hasSearchedFlow.value = false
        }
    }

    fun onSelectTab(tab: SearchTab) {
        if (activeTabFlow.value == tab) return
        activeTabFlow.value = tab
        if (queryFlow.value.isNotBlank()) {
            submitSearch(queryFlow.value, saveToHistory = false)
        }
    }

    fun submitSearch(explicitQuery: String = queryFlow.value, saveToHistory: Boolean = true) {
        val clean = explicitQuery.trim()
        if (clean.isEmpty()) return
        queryFlow.value = clean
        suggestionsFlow.value = emptyList()
        hasSearchedFlow.value = true
        isLoadingFlow.value = true
        errorFlow.value = null

        val tab = activeTabFlow.value
        val requestKey = "${tab.name}:${clean.lowercase()}"
        lastCompletedQueryKey = requestKey

        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch {
            if (saveToHistory) {
                innerTubeRepository.saveSearchQuery(clean)
            }

            val openSongsJob = async {
                if (tab == SearchTab.ALL || tab == SearchTab.SONGS) {
                    openMusicRepository.searchSongs(clean, limit = 25)
                } else {
                    Result.success(emptyList())
                }
            }
            val audiusTracksJob = async {
                if (tab == SearchTab.ALL || tab == SearchTab.SONGS) {
                    audiusRepository.searchTracks(clean, limit = 20)
                } else {
                    Result.success(emptyList())
                }
            }
            val archiveTracksJob = async {
                if (tab == SearchTab.ALL || tab == SearchTab.SONGS) {
                    archiveAudioRepository.searchTracks(clean, limit = 16)
                } else {
                    Result.success(emptyList())
                }
            }
            val discoveryJob = async {
                if (tab != SearchTab.SONGS) {
                    openMusicRepository.searchDiscovery(clean, tab)
                } else {
                    Result.success(emptyList())
                }
            }
            val audiusArtistsJob = async {
                if (tab == SearchTab.ALL || tab == SearchTab.ARTISTS) {
                    audiusRepository.searchArtists(clean, limit = if (tab == SearchTab.ARTISTS) 15 else 6)
                } else {
                    Result.success(emptyList())
                }
            }
            val audiusPlaylistsJob = async {
                if (tab == SearchTab.ALL || tab == SearchTab.PLAYLISTS || tab == SearchTab.ALBUMS) {
                    audiusRepository.searchPlaylists(clean, limit = if (tab == SearchTab.PLAYLISTS || tab == SearchTab.ALBUMS) 18 else 6)
                } else {
                    Result.success(emptyList())
                }
            }

            val openSongsRes = openSongsJob.await()
            val audiusTracksRes = audiusTracksJob.await()
            val archiveTracksRes = archiveTracksJob.await()
            val discoveryRes = discoveryJob.await()
            val audiusArtistsRes = audiusArtistsJob.await()
            val audiusPlaylistsRes = audiusPlaylistsJob.await()

            val combinedTracks = (
                openSongsRes.getOrDefault(emptyList()) +
                    audiusTracksRes.getOrDefault(emptyList()) +
                    archiveTracksRes.getOrDefault(emptyList())
                )
                .filter { !it.isPreview && (it.durationMs == 0L || it.durationMs >= 45_000L) }
                .distinctBy { it.externalId ?: "${it.title.lowercase()}_${it.artist.lowercase()}" }

            val openDiscovery = discoveryRes.getOrDefault(emptyList())
            val openArtists = openDiscovery.filter { it.contentType == SearchContentType.ARTIST }
            val openCollections = openDiscovery.filter {
                it.contentType == SearchContentType.ALBUM || it.contentType == SearchContentType.PLAYLIST
            }

            streamMatchesFlow.value = combinedTracks
            artistMatchesFlow.value = (openArtists + audiusArtistsRes.getOrDefault(emptyList()))
                .distinctBy { it.id }
            playlistMatchesFlow.value = (openCollections + audiusPlaylistsRes.getOrDefault(emptyList()))
                .distinctBy { it.id }

            val allFailed = openSongsRes.isFailure &&
                audiusTracksRes.isFailure &&
                archiveTracksRes.isFailure &&
                audiusArtistsRes.isFailure
            if (allFailed) {
                errorFlow.value = openSongsRes.exceptionOrNull()?.message
                    ?: audiusTracksRes.exceptionOrNull()?.message
                    ?: "Unable to search music catalog. Check your internet connection."
            }
            isLoadingFlow.value = false
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch { innerTubeRepository.deleteSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { innerTubeRepository.clearSearchHistory() }
    }

    fun openPlayableItem(item: DiscoveryItem) {
        viewModelScope.launch {
            browsedTitleFlow.value = item.title
            browsedPlayableTracksFlow.value = emptyList()
            browsedSectionsFlow.value = emptyList()
            isBrowsingFlow.value = true

            val favIds = musicRepository.favoriteIds.first()
            when {
                item.id.startsWith("audius_pl_") && !item.playlistId.isNullOrBlank() -> {
                    audiusRepository.getPlaylistTracks(item.playlistId)
                        .onSuccess { browsedPlayableTracksFlow.value = it }
                }
                item.id.startsWith("audius_artist_") && !item.browseId.isNullOrBlank() -> {
                    audiusRepository.getArtistTracks(item.browseId)
                        .onSuccess { browsedPlayableTracksFlow.value = it }
                }
                !item.browseId.isNullOrBlank() -> {
                    innerTubeRepository.browseDetail(item.browseId)
                        .onSuccess { res ->
                            val tracks = res.sections
                                .flatMap { it.items }
                                .mapNotNull { OpenMusicUtils.discoveryItemToTrack(it, favIds) }
                                .distinctBy { it.id }
                            browsedPlayableTracksFlow.value = tracks
                            browsedSectionsFlow.value = res.sections
                        }
                }
                !item.playlistId.isNullOrBlank() -> {
                    audiusRepository.getPlaylistTracks(item.playlistId)
                        .onSuccess { browsedPlayableTracksFlow.value = it }
                }
            }
            isBrowsingFlow.value = false
        }
    }

    fun closeBrowseDetail() {
        browsedTitleFlow.value = null
        browsedPlayableTracksFlow.value = emptyList()
        browsedSectionsFlow.value = emptyList()
        isBrowsingFlow.value = false
    }

    private data class BaseSearchMeta(
        val query: String,
        val tab: SearchTab,
        val suggestions: List<String>,
        val history: List<String>,
        val trendingTracks: List<Track>,
        val trendingPlaylists: List<DiscoveryItem>
    )

    private data class PlayableResultsMeta(
        val streamMatches: List<Track>,
        val artistMatches: List<DiscoveryItem>,
        val playlistMatches: List<DiscoveryItem>,
        val isLoading: Boolean,
        val error: String?
    )

    private data class DetailMeta(
        val hasSearched: Boolean,
        val title: String?,
        val playableTracks: List<Track>,
        val sections: List<HomeSection>,
        val isBrowsing: Boolean
    )
}
