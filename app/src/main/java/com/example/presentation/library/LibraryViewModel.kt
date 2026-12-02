package com.example.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AlbumGroup
import com.example.domain.model.ArtistGroup
import com.example.domain.model.FolderGroup
import com.example.domain.model.LibraryTab
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.repository.MusicRepository
import com.example.repository.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val allSongs: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val filterQuery: String = ""
)

class LibraryViewModel(
    private val musicRepository: MusicRepository,
    private val playlistRepository: PlaylistRepository
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow(LibraryTab.SONGS)
    private val filterQueryFlow = MutableStateFlow("")

    private val groupsFlow = combine(
        musicRepository.albums,
        musicRepository.artists,
        musicRepository.folders,
        musicRepository.favorites,
        musicRepository.recentlyPlayed
    ) { albums, artists, folders, favorites, recent ->
        LibraryGroupsSnapshot(albums, artists, folders, favorites, recent)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTabFlow,
        filterQueryFlow,
        musicRepository.allTracks,
        groupsFlow,
        playlistRepository.observePlaylists()
    ) { tab, filterRaw, localSongs, groups, playlists ->
        val filter = filterRaw.trim()
        val combinedSongs = (groups.favorites + groups.recentlyPlayed + localSongs)
            .distinctBy { it.id }

        val filteredSongs = if (filter.isEmpty()) combinedSongs else combinedSongs.filter {
            it.title.contains(filter, true) || it.artist.contains(filter, true) || it.album.contains(filter, true)
        }

        val derivedAlbums = if (groups.albums.isNotEmpty()) {
            groups.albums
        } else {
            combinedSongs.groupBy { "${it.album}__${it.artist}" }
                .map { (key, list) ->
                    val first = list.first()
                    AlbumGroup(
                        id = key,
                        title = first.album.ifBlank { "Singles" },
                        artist = first.artist,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        trackCount = list.size,
                        tracks = list
                    )
                }
                .sortedBy { it.title.lowercase() }
        }

        val derivedArtists = if (groups.artists.isNotEmpty()) {
            groups.artists
        } else {
            combinedSongs.groupBy { it.artist }
                .map { (artistName, list) ->
                    ArtistGroup(
                        name = artistName,
                        trackCount = list.size,
                        albumCount = list.map { it.album }.distinct().size,
                        artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                        tracks = list
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

        LibraryUiState(
            selectedTab = tab,
            allSongs = filteredSongs,
            albums = derivedAlbums,
            artists = derivedArtists,
            folders = groups.folders,
            favorites = groups.favorites,
            recentlyPlayed = groups.recentlyPlayed,
            playlists = playlists,
            filterQuery = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    fun selectTab(tab: LibraryTab) {
        selectedTabFlow.value = tab
    }

    fun setFilterQuery(query: String) {
        filterQueryFlow.value = query
    }

    fun refreshLocalLibrary() {
        viewModelScope.launch { musicRepository.refreshLocalLibrary() }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch { musicRepository.toggleFavorite(track) }
    }

    fun createPlaylist(name: String, description: String, coverUri: String?, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = playlistRepository.createPlaylist(name, description, coverUri)
            onCreated(id)
        }
    }

    fun updatePlaylist(playlistId: Long, name: String, description: String, coverUri: String?) {
        viewModelScope.launch { playlistRepository.updatePlaylist(playlistId, name, description, coverUri) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { playlistRepository.deletePlaylist(playlistId) }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch { playlistRepository.addTrackToPlaylist(playlistId, track) }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch { playlistRepository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch { playlistRepository.moveTrack(playlistId, fromIndex, toIndex) }
    }

    fun observePlaylist(playlistId: Long): Flow<Playlist?> = playlistRepository.observePlaylist(playlistId)

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        combine(
            playlistRepository.observePlaylistTracks(playlistId),
            musicRepository.favoriteIds
        ) { tracks, favIds ->
            tracks.map { it.copy(isFavorite = favIds.contains(it.id)) }
        }

    private data class LibraryGroupsSnapshot(
        val albums: List<AlbumGroup>,
        val artists: List<ArtistGroup>,
        val folders: List<FolderGroup>,
        val favorites: List<Track>,
        val recentlyPlayed: List<Track>
    )
}
