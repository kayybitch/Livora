package com.example.presentation.player

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioEngineState
import com.example.domain.model.LyricsState
import com.example.domain.model.PlayerUiState
import com.example.domain.model.Track
import com.example.player.LivoraAudioEngine
import com.example.player.LivoraPlayerManager
import com.example.repository.LyricsRepository
import com.example.repository.MusicRepository
import com.example.repository.SettingsRepository
import com.example.utils.ArtworkColorExtractor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlayerViewModel(
    application: Application,
    private val playerManager: LivoraPlayerManager,
    private val audioEngine: LivoraAudioEngine,
    private val musicRepository: MusicRepository,
    private val lyricsRepository: LyricsRepository,
    private val settingsRepository: SettingsRepository
) : AndroidViewModel(application) {

    val playerState: StateFlow<PlayerUiState> = playerManager.uiState
    val audioEngineState: StateFlow<AudioEngineState> = audioEngine.state
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    private val _lyricsState = MutableStateFlow(LyricsState())
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _dynamicAccentColor = MutableStateFlow<Color?>(null)
    val dynamicAccentColor: StateFlow<Color?> = _dynamicAccentColor.asStateFlow()

    init {
        viewModelScope.launch {
            playerManager.uiState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track != null) {
                        loadTrackEnhancements(track)
                    } else {
                        _lyricsState.value = LyricsState()
                        _dynamicAccentColor.value = null
                    }
                }
        }
    }

    private fun loadTrackEnhancements(track: Track) {
        viewModelScope.launch {
            _dynamicAccentColor.value = ArtworkColorExtractor.extractAccentColor(
                context = getApplication(),
                artworkUri = track.artworkUri,
                trackUri = track.uri
            )
        }
        viewModelScope.launch {
            _lyricsState.value = LyricsState(trackId = track.id, isLoading = true)
            _lyricsState.value = lyricsRepository.loadLyricsForTrack(track)
        }
    }

    fun retryLyrics() {
        val track = playerState.value.currentTrack ?: return
        viewModelScope.launch {
            _lyricsState.value = LyricsState(trackId = track.id, isLoading = true)
            _lyricsState.value = lyricsRepository.loadLyricsForTrack(track)
        }
    }

    fun importLrcFile(uri: Uri) {
        val trackId = playerState.value.currentTrack?.id ?: return
        viewModelScope.launch {
            _lyricsState.value = _lyricsState.value.copy(isLoading = true, errorMessage = null)
            lyricsRepository.importLrcFile(trackId, uri)
                .onSuccess { _lyricsState.value = it }
                .onFailure { err ->
                    _lyricsState.value = _lyricsState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Failed to import LRC file."
                    )
                }
        }
    }

    fun setLyricsFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsRepository.setLyricsFontSize(sizeSp) }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) = playerManager.playQueue(tracks, startIndex)
    fun playNext(track: Track) = playerManager.playNext(track)
    fun addToQueue(track: Track) = playerManager.addToQueue(track)
    fun jumpToQueueIndex(index: Int) = playerManager.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = playerManager.removeFromQueue(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playerManager.moveQueueItem(fromIndex, toIndex)

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)
    fun skipNext() = playerManager.skipNext()
    fun skipPrevious() = playerManager.skipPrevious()
    fun toggleShuffle() = playerManager.toggleShuffle()
    fun cycleRepeatMode() = playerManager.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playerManager.setPlaybackSpeed(speed)
    fun startSleepTimer(minutes: Int) = playerManager.startSleepTimer(minutes)
    fun setSleepAfterCurrentTrack() = playerManager.setSleepAfterCurrentTrack()
    fun cancelSleepTimer() = playerManager.cancelSleepTimer()

    fun toggleFavoriteCurrent() {
        val track = playerState.value.currentTrack ?: return
        viewModelScope.launch { musicRepository.toggleFavorite(track) }
    }

    fun setEqualizerEnabled(enabled: Boolean) = audioEngine.setEqualizerEnabled(enabled)
    fun selectPreset(index: Int) = audioEngine.selectPreset(index)
    fun setBandLevel(bandIndex: Int, levelMb: Int) = audioEngine.setBandLevel(bandIndex, levelMb)
    fun setBassBoost(strength: Int) = audioEngine.setBassBoost(strength)
    fun setVirtualizer(strength: Int) = audioEngine.setVirtualizer(strength)
    fun resetAudioEffects() = audioEngine.resetEffects()
}
