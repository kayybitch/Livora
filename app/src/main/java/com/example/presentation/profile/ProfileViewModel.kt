package com.example.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import com.example.player.LivoraMediaCache
import com.example.repository.InnerTubeRepository
import com.example.repository.MusicRepository
import com.example.repository.PlaylistRepository
import com.example.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val settings: AppSettings = AppSettings(),
    val localTracksCount: Int = 0,
    val favoritesCount: Int = 0,
    val playlistsCount: Int = 0,
    val cacheSizeBytes: Long = 0L
)

class ProfileViewModel(
    private val settingsRepository: SettingsRepository,
    private val musicRepository: MusicRepository,
    private val playlistRepository: PlaylistRepository,
    private val innerTubeRepository: InnerTubeRepository,
    private val mediaCache: LivoraMediaCache
) : ViewModel() {

    private val cacheBytesFlow = MutableStateFlow(0L)

    init {
        refreshCacheSize()
    }

    private val countsFlow = combine(
        musicRepository.allTracks,
        musicRepository.favorites,
        musicRepository.recentlyPlayed,
        playlistRepository.observePlaylists()
    ) { tracks, favorites, recent, playlists ->
        val totalSavedSongs = (favorites + recent + tracks).distinctBy { it.id }.size
        Triple(totalSavedSongs, favorites.size, playlists.size)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        settingsRepository.settings,
        countsFlow,
        cacheBytesFlow
    ) { settings, counts, cacheBytes ->
        ProfileUiState(
            settings = settings,
            localTracksCount = counts.first,
            favoritesCount = counts.second,
            playlistsCount = counts.third,
            cacheSizeBytes = cacheBytes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun refreshCacheSize() {
        viewModelScope.launch {
            cacheBytesFlow.value = mediaCache.getCacheSizeBytes()
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            mediaCache.clearCache()
            cacheBytesFlow.value = mediaCache.getCacheSizeBytes()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun updateUserProfile(name: String, tagline: String) {
        viewModelScope.launch { settingsRepository.setUserProfile(name, tagline) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setGaplessPlayback(enabled) }
    }

    fun setPauseOnAudioFocusLoss(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPauseOnAudioFocusLoss(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setCrossfadeSeconds(seconds) }
    }

    fun setInnerTubeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setInnerTubeEnabled(enabled) }
    }

    fun setCustomBackendUrl(url: String) {
        viewModelScope.launch { settingsRepository.setCustomBackendUrl(url) }
    }

    fun refreshLocalScan() {
        viewModelScope.launch {
            musicRepository.refreshLocalLibrary()
            refreshCacheSize()
        }
    }

    fun clearPlayHistory() {
        viewModelScope.launch { musicRepository.clearPlayHistory() }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { innerTubeRepository.clearSearchHistory() }
    }
}
