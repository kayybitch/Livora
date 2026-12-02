package com.example.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AlbumGroup
import com.example.domain.model.ArtistGroup
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.HomeSection
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.network.openmusic.OpenMusicUtils
import com.example.repository.ArchiveAudioRepository
import com.example.repository.AudiusRepository
import com.example.repository.InnerTubeRepository
import com.example.repository.MusicRepository
import com.example.repository.OpenMusicRepository
import com.example.repository.PlaylistRepository
import com.example.repository.SettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val quickPickTracks: List<Track> = emptyList(),
    val recommendedTracks: List<Track> = emptyList(),
    val popularTracks: List<Track> = emptyList(),
    val indonesiaChartTracks: List<Track> = emptyList(),
    val trendingPlaylists: List<DiscoveryItem> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val recentlyAdded: List<Track> = emptyList(),
    val localAlbums: List<AlbumGroup> = emptyList(),
    val popularArtists: List<ArtistGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val discoverySections: List<HomeSection> = emptyList(),
    val isDiscoveryLoading: Boolean = false,
    val discoveryError: String? = null,
    val innerTubeEnabled: Boolean = true,
    val browsedDetailTitle: String? = null,
    val browsedPlayableTracks: List<Track> = emptyList(),
    val browsedDetailSections: List<HomeSection> = emptyList(),
    val isBrowsingDetail: Boolean = false,
    val browseDetailError: String? = null
)

class HomeViewModel(
    private val musicRepository: MusicRepository,
    private val audiusRepository: AudiusRepository,
    private val archiveAudioRepository: ArchiveAudioRepository,
    private val openMusicRepository: OpenMusicRepository,
    private val playlistRepository: PlaylistRepository,
    private val innerTubeRepository: InnerTubeRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val popularStreamTracks = MutableStateFlow<List<Track>>(emptyList())
    private val recommendedStreamTracks = MutableStateFlow<List<Track>>(emptyList())
    private val indonesiaChartsFlow = MutableStateFlow<List<Track>>(emptyList())
    private val trendingPlaylistsFlow = MutableStateFlow<List<DiscoveryItem>>(emptyList())

    private val discoverySections = MutableStateFlow<List<HomeSection>>(emptyList())
    private val isDiscoveryLoading = MutableStateFlow(false)
    private val discoveryError = MutableStateFlow<String?>(null)

    private val browsedDetailTitle = MutableStateFlow<String?>(null)
    private val browsedPlayableTracks = MutableStateFlow<List<Track>>(emptyList())
    private val browsedDetailSections = MutableStateFlow<List<HomeSection>>(emptyList())
    private val isBrowsingDetail = MutableStateFlow(false)
    private val browseDetailError = MutableStateFlow<String?>(null)

    private val localCatalogFlow = combine(
        musicRepository.allTracks,
        musicRepository.recentlyPlayed,
        musicRepository.albums,
        musicRepository.artists
    ) { all, recent, albums, artists ->
        LocalHomeSnapshot(all, recent, albums, artists)
    }

    private val streamCatalogFlow = combine(
        popularStreamTracks,
        recommendedStreamTracks,
        indonesiaChartsFlow,
        trendingPlaylistsFlow,
        musicRepository.favoriteIds
    ) { pop, rec, charts, playlists, favIds ->
        StreamHomeSnapshot(
            popular = pop.map { it.copy(isFavorite = favIds.contains(it.id)) },
            recommended = rec.map { it.copy(isFavorite = favIds.contains(it.id)) },
            indonesiaCharts = charts.map { it.copy(isFavorite = favIds.contains(it.id)) },
            trendingPlaylists = playlists
        )
    }

    private val discoveryFlow = combine(
        discoverySections,
        isDiscoveryLoading,
        discoveryError,
        settingsRepository.settings
    ) { sections, loading, error, settings ->
        DiscoverySnapshot(sections, loading, error, settings.innerTubeEnabled)
    }

    private val detailFlow = combine(
        browsedDetailTitle,
        browsedPlayableTracks,
        browsedDetailSections,
        isBrowsingDetail,
        browseDetailError
    ) { title, playable, sections, loading, error ->
        BrowseDetailSnapshot(title, playable, sections, loading, error)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        localCatalogFlow,
        streamCatalogFlow,
        playlistRepository.observePlaylists(),
        discoveryFlow,
        detailFlow
    ) { local, stream, playlists, discovery, detail ->
        val quickPicks = (local.recent + local.all + stream.popular)
            .distinctBy { it.id }
            .take(6)

        val recommended = (stream.recommended + local.all.shuffled())
            .distinctBy { it.id }
            .take(12)

        val derivedStreamArtists = (stream.popular + stream.recommended)
            .distinctBy { it.id }
            .groupBy { it.artist }
            .map { (artistName, tracks) ->
                ArtistGroup(
                    name = artistName,
                    trackCount = tracks.size,
                    albumCount = tracks.map { it.album }.distinct().size,
                    artworkUri = tracks.firstNotNullOfOrNull { it.artworkUri },
                    tracks = tracks
                )
            }
            .take(12)

        val artists = if (local.artists.isNotEmpty()) local.artists.take(12) else derivedStreamArtists

        HomeUiState(
            quickPickTracks = quickPicks,
            recommendedTracks = recommended,
            popularTracks = stream.popular,
            indonesiaChartTracks = stream.indonesiaCharts,
            trendingPlaylists = stream.trendingPlaylists,
            recentlyPlayed = local.recent.take(12),
            recentlyAdded = local.all.take(12),
            localAlbums = local.albums.take(12),
            popularArtists = artists,
            playlists = playlists,
            discoverySections = if (discovery.innerTubeEnabled) discovery.sections else emptyList(),
            isDiscoveryLoading = discovery.loading,
            discoveryError = discovery.error,
            innerTubeEnabled = discovery.innerTubeEnabled,
            browsedDetailTitle = detail.title,
            browsedPlayableTracks = detail.playableTracks,
            browsedDetailSections = detail.sections,
            isBrowsingDetail = detail.loading,
            browseDetailError = detail.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    init {
        refreshDiscovery()
    }

    fun refreshDiscovery() {
        viewModelScope.launch {
            isDiscoveryLoading.value = true
            discoveryError.value = null

            val openIndoJob = async { openMusicRepository.getIndonesianTrendingSongs(limit = 18) }
            val audiusIndoJob = async { audiusRepository.getIndonesianFullTracks(limit = 16) }
            val archiveIndoJob = async { archiveAudioRepository.getIndonesianFullTracks(limit = 14) }
            val audiusPopJob = async { audiusRepository.getTrendingTracks(limit = 14) }
            val plJob = async { audiusRepository.getTrendingPlaylists(limit = 10) }

            val openIndo = openIndoJob.await().getOrDefault(emptyList())
            val audiusIndo = audiusIndoJob.await().getOrDefault(emptyList())
            val archiveIndo = archiveIndoJob.await().getOrDefault(emptyList())
            val audiusPop = audiusPopJob.await().getOrDefault(emptyList())
            val audiusPlaylists = plJob.await().getOrDefault(emptyList())

            // Prioritize Indonesian full-length tracks + global trending (zero 30s cutoff!)
            val indonesianFull = (openIndo + audiusIndo + archiveIndo)
                .distinctBy { it.externalId ?: "${it.title.lowercase()}_${it.artist.lowercase()}" }
            val fullLengthFeed = (indonesianFull + audiusPop).distinctBy { it.id }

            popularStreamTracks.value = fullLengthFeed
            recommendedStreamTracks.value = if (indonesianFull.isNotEmpty()) {
                (indonesianFull.reversed() + audiusPop.reversed()).distinctBy { it.id }
            } else {
                audiusPop.reversed()
            }

            indonesiaChartsFlow.value = indonesianFull.take(14)

            trendingPlaylistsFlow.value = audiusPlaylists.distinctBy { it.id }
            discoverySections.value = emptyList()
            if (popularStreamTracks.value.isEmpty() && indonesiaChartsFlow.value.isEmpty()) {
                discoveryError.value = "Unable to load music feed."
            }
            isDiscoveryLoading.value = false
        }
    }

    fun openPlayableCollection(item: DiscoveryItem) {
        viewModelScope.launch {
            browsedDetailTitle.value = item.title
            browsedPlayableTracks.value = emptyList()
            browsedDetailSections.value = emptyList()
            browseDetailError.value = null
            isBrowsingDetail.value = true
            if (!item.playlistId.isNullOrBlank()) {
                audiusRepository.getPlaylistTracks(item.playlistId)
                    .onSuccess { tracks -> browsedPlayableTracks.value = tracks }
                    .onFailure { err -> browseDetailError.value = err.message ?: "Unable to load playlist." }
            }
            isBrowsingDetail.value = false
        }
    }

    fun openAudiusPlaylist(item: DiscoveryItem) {
        openPlayableCollection(item)
    }

    fun browseDiscoveryItem(item: DiscoveryItem) {
        val browseId = item.browseId ?: return
        viewModelScope.launch {
            browsedDetailTitle.value = item.title
            browsedPlayableTracks.value = emptyList()
            browsedDetailSections.value = emptyList()
            browseDetailError.value = null
            isBrowsingDetail.value = true
            val favIds = musicRepository.favoriteIds.first()
            innerTubeRepository.browseDetail(browseId)
                .onSuccess { res ->
                    browsedDetailSections.value = res.sections
                    browsedPlayableTracks.value = res.sections
                        .flatMap { it.items }
                        .mapNotNull { OpenMusicUtils.discoveryItemToTrack(it, favIds) }
                        .distinctBy { it.id }
                }
                .onFailure { err -> browseDetailError.value = err.message ?: "Unable to load details." }
            isBrowsingDetail.value = false
        }
    }

    fun closeBrowseDetail() {
        browsedDetailTitle.value = null
        browsedPlayableTracks.value = emptyList()
        browsedDetailSections.value = emptyList()
        browseDetailError.value = null
        isBrowsingDetail.value = false
    }

    private data class LocalHomeSnapshot(
        val all: List<Track>,
        val recent: List<Track>,
        val albums: List<AlbumGroup>,
        val artists: List<ArtistGroup>
    )

    private data class StreamHomeSnapshot(
        val popular: List<Track>,
        val recommended: List<Track>,
        val indonesiaCharts: List<Track>,
        val trendingPlaylists: List<DiscoveryItem>
    )

    private data class DiscoverySnapshot(
        val sections: List<HomeSection>,
        val loading: Boolean,
        val error: String?,
        val innerTubeEnabled: Boolean
    )

    private data class BrowseDetailSnapshot(
        val title: String?,
        val playableTracks: List<Track>,
        val sections: List<HomeSection>,
        val loading: Boolean,
        val error: String?
    )
}
