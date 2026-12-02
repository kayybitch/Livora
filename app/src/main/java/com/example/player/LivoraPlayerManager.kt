package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.domain.model.PlayerUiState
import com.example.domain.model.RepeatMode
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.repository.MusicRepository
import com.example.repository.SettingsRepository
import com.example.services.LivoraPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LivoraPlayerManager(
    private val context: Context,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var fadeJob: Job? = null
    private var lastRecordedTrackId: String? = null
    private var crossfadeSeconds: Int = 0
    private var pendingPlayRequest: Pair<List<Track>, Int>? = null

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            settingsRepository.settings.collect { settings ->
                crossfadeSeconds = settings.crossfadeSeconds
            }
        }
        scope.launch {
            musicRepository.favoriteIds.collect { favIds ->
                _uiState.update { state ->
                    state.copy(
                        currentTrack = state.currentTrack?.let { it.copy(isFavorite = favIds.contains(it.id)) },
                        queue = state.queue.map { it.copy(isFavorite = favIds.contains(it.id)) }
                    )
                }
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, LivoraPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                mediaController = controller
                attachListener(controller)
                syncFromController(controller)
                pendingPlayRequest?.let { (tracks, startIndex) ->
                    pendingPlayRequest = null
                    playQueue(tracks, startIndex)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun disconnect() {
        tickerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromController(controller)
                if (isPlaying) startTicker(controller) else tickerJob?.cancel()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_uiState.value.sleepAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    controller.pause()
                    controller.volume = 1f
                    _uiState.update { it.copy(sleepAfterCurrentTrack = false) }
                    syncFromController(controller)
                    return
                }
                syncFromController(controller)
                val track = mediaItem?.toTrack()
                if (track != null && track.id != lastRecordedTrackId) {
                    lastRecordedTrackId = track.id
                    scope.launch { musicRepository.recordPlayback(track) }
                }
                if (crossfadeSeconds > 0 && controller.playWhenReady) {
                    applyFadeIn(controller, crossfadeSeconds)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (_uiState.value.sleepAfterCurrentTrack && playbackState == Player.STATE_ENDED) {
                    _uiState.update { it.copy(sleepAfterCurrentTrack = false) }
                }
                syncFromController(controller)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                syncFromController(controller)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                syncFromController(controller)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                syncFromController(controller)
            }
        })
        if (controller.isPlaying) startTicker(controller)
    }

    private fun startTicker(controller: MediaController) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && controller.isPlaying) {
                _uiState.update {
                    it.copy(
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L)
                    )
                }
                delay(120L)
            }
        }
    }

    private fun syncFromController(controller: MediaController) {
        val count = controller.mediaItemCount
        val queue = (0 until count).mapNotNull { idx ->
            controller.getMediaItemAt(idx).toTrack()
        }
        val currentIdx = controller.currentMediaItemIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        val current = controller.currentMediaItem?.toTrack() ?: queue.getOrNull(currentIdx)
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        val duration = controller.duration.takeIf { it > 0L } ?: current?.durationMs ?: 0L
        _uiState.update {
            it.copy(
                currentTrack = current,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = controller.playbackParameters.speed,
                isConnected = true
            )
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        val playable = tracks.filter {
            (it.source == TrackSource.LOCAL || it.source == TrackSource.STREAM_AUDIUS) && it.uri.isNotBlank()
        }
        if (playable.isEmpty()) return
        val controller = mediaController ?: run {
            pendingPlayRequest = playable to startIndex
            connect()
            return
        }
        val safeIndex = startIndex.coerceIn(0, playable.lastIndex)
        val mediaItems = playable.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()
        val target = playable[safeIndex]
        if (target.id != lastRecordedTrackId) {
            lastRecordedTrackId = target.id
            scope.launch { musicRepository.recordPlayback(target) }
        }
    }

    fun playNext(track: Track) {
        if ((track.source != TrackSource.LOCAL && track.source != TrackSource.STREAM_AUDIUS) || track.uri.isBlank()) return
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        syncFromController(controller)
    }

    fun addToQueue(track: Track) {
        if ((track.source != TrackSource.LOCAL && track.source != TrackSource.STREAM_AUDIUS) || track.uri.isBlank()) return
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        controller.addMediaItem(track.toMediaItem())
        syncFromController(controller)
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            syncFromController(controller)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex in 0 until controller.mediaItemCount && toIndex in 0 until controller.mediaItemCount) {
            controller.moveMediaItem(fromIndex, toIndex)
            syncFromController(controller)
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
        controller.play()
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val controller = mediaController ?: return
        controller.setPlaybackSpeed(speed.coerceIn(0.5f, 2.0f))
        syncFromController(controller)
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSeconds = (minutes * 60).coerceAtLeast(1)
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSeconds, sleepAfterCurrentTrack = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive) {
                fadeOutAndPause()
                _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentTrack = false) }
            }
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentTrack = true) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAfterCurrentTrack = false) }
    }

    private suspend fun fadeOutAndPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            val steps = 12
            for (i in steps downTo 0) {
                controller.volume = i.toFloat() / steps.toFloat()
                delay(100L)
            }
            controller.pause()
        }
        controller.volume = 1f
    }

    private fun applyFadeIn(controller: MediaController, seconds: Int) {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val durationMs = (seconds * 1000L).coerceIn(800L, 10000L)
            val steps = 16
            val stepDelay = durationMs / steps
            for (i in 1..steps) {
                controller.volume = i.toFloat() / steps.toFloat()
                delay(stepDelay)
            }
            controller.volume = 1f
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString("track_id", id)
            putLong("duration_ms", durationMs)
            putString("folder_name", folderName)
            putString("uri_string", uri)
            putString("artwork_uri", artworkUri)
            putString("track_source", source.name)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toTrack(): Track? {
        val meta = mediaMetadata
        val extras = meta.extras
        val trackId = extras?.getString("track_id") ?: mediaId
        val uriStr = extras?.getString("uri_string") ?: localConfiguration?.uri?.toString() ?: return null
        val favIds = _uiState.value.queue.filter { it.isFavorite }.map { it.id }.toSet()
        return Track(
            id = trackId,
            title = meta.title?.toString() ?: "Untitled Track",
            artist = meta.artist?.toString() ?: "Unknown Artist",
            album = meta.albumTitle?.toString() ?: "Unknown Album",
            durationMs = extras?.getLong("duration_ms") ?: 0L,
            uri = uriStr,
            artworkUri = extras?.getString("artwork_uri") ?: meta.artworkUri?.toString(),
            folderName = extras?.getString("folder_name") ?: "",
            source = extras?.getString("track_source")?.let {
                runCatching { TrackSource.valueOf(it) }.getOrNull()
            } ?: if (uriStr.startsWith("http")) TrackSource.STREAM_AUDIUS else TrackSource.LOCAL,
            isFavorite = favIds.contains(trackId)
        )
    }
}
