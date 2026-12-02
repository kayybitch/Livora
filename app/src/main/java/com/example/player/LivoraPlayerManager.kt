package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.domain.model.PlayerUiState
import com.example.domain.model.RepeatMode
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.network.openmusic.OpenMusicUtils
import com.example.repository.MusicRepository
import com.example.repository.OpenMusicRepository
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

class LivoraPlayerManager(
    private val context: Context,
    private val musicRepository: MusicRepository,
    private val settingsRepository: SettingsRepository,
    private val openMusicRepository: OpenMusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var fadeJob: Job? = null
    private var playResolveJob: Job? = null
    private var preloadNextJob: Job? = null
    private var bufferingWatchdogJob: Job? = null
    private var lastRecordedTrackId: String? = null
    private var crossfadeSeconds: Int = 0
    private var pendingPlayRequest: Pair<List<Track>, Int>? = null
    private var retriedErrorTrackId: String? = null
    private var retriedErrorCount: Int = 0

    private var logicalQueue: List<Track> = emptyList()
    private var logicalIndex: Int = 0
    private val resolvedTracks = mutableMapOf<String, Track>()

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
                logicalQueue = logicalQueue.map { it.copy(isFavorite = favIds.contains(it.id)) }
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
        if (mediaController != null || controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, LivoraPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull()
                if (controller == null) {
                    controllerFuture = null
                    mediaController = null
                    val hadPending = pendingPlayRequest != null
                    pendingPlayRequest = null
                    _uiState.update {
                        it.copy(
                            isConnected = false,
                            isResolvingStream = false,
                            isPlaying = false,
                            playbackError = if (hadPending) {
                                "Playback service unavailable. Tap Play to retry."
                            } else {
                                it.playbackError
                            }
                        )
                    }
                    return@addListener
                }
                mediaController = controller
                attachListener(controller)
                syncFromController(controller)
                pendingPlayRequest?.let { (tracks, startIndex) ->
                    pendingPlayRequest = null
                    playQueueInternal(tracks, startIndex, resetRetry = false)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun disconnect() {
        tickerJob?.cancel()
        playResolveJob?.cancel()
        preloadNextJob?.cancel()
        bufferingWatchdogJob?.cancel()
        pendingPlayRequest = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        _uiState.update { it.copy(isResolvingStream = false, isConnected = false) }
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    bufferingWatchdogJob?.cancel()
                }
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
                val itemId = mediaItem?.mediaId
                if (itemId != null && logicalQueue.isNotEmpty()) {
                    val foundIdx = logicalQueue.indexOfFirst { it.id == itemId }
                    if (foundIdx >= 0) {
                        logicalIndex = foundIdx
                        preloadNextTrack(foundIdx)
                    }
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
                if (playbackState == Player.STATE_BUFFERING && controller.playWhenReady) {
                    startBufferingWatchdog(controller)
                } else {
                    bufferingWatchdogJob?.cancel()
                }
                if (_uiState.value.sleepAfterCurrentTrack && playbackState == Player.STATE_ENDED) {
                    _uiState.update { it.copy(sleepAfterCurrentTrack = false) }
                }
                if (playbackState == Player.STATE_ENDED &&
                    logicalQueue.isNotEmpty() &&
                    controller.currentMediaItemIndex >= controller.mediaItemCount - 1
                ) {
                    val nextIdx = computeNextLogicalIndex(fromAutoEnd = true)
                    if (nextIdx != null) {
                        playQueueInternal(logicalQueue, nextIdx, resetRetry = true)
                        return
                    }
                }
                syncFromController(controller)
            }

            override fun onPlayerError(error: PlaybackException) {
                bufferingWatchdogJob?.cancel()
                handleStreamPlaybackFailure()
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

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                syncFromController(controller)
            }
        })
        if (controller.isPlaying) startTicker(controller)
    }

    private fun startTicker(controller: MediaController) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && controller.isPlaying) {
                _uiState.update { state ->
                    val actualDur = controller.duration.takeIf { d -> d > 0L }
                    val updatedTrack = if (actualDur != null) {
                        state.currentTrack?.let { t ->
                            if (t.durationMs != actualDur) t.copy(durationMs = actualDur) else t
                        }
                    } else {
                        state.currentTrack
                    }
                    state.copy(
                        currentTrack = updatedTrack,
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = actualDur ?: (updatedTrack?.durationMs ?: 0L)
                    )
                }
                delay(60L)
            }
        }
    }

    private fun syncFromController(controller: MediaController) {
        val count = controller.mediaItemCount
        val controllerQueue = (0 until count).mapNotNull { idx ->
            controller.getMediaItemAt(idx).toTrack()
        }
        val effectiveQueue = if (logicalQueue.isNotEmpty()) logicalQueue else controllerQueue
        val currentIdx = if (logicalQueue.isNotEmpty()) {
            logicalIndex.coerceIn(0, (logicalQueue.size - 1).coerceAtLeast(0))
        } else {
            controller.currentMediaItemIndex.coerceIn(0, (controllerQueue.size - 1).coerceAtLeast(0))
        }
        val actualDur = controller.duration.takeIf { it > 0L }
        val rawCurrent = controller.currentMediaItem?.toTrack()
            ?: effectiveQueue.getOrNull(currentIdx)
        val current = if (actualDur != null && rawCurrent != null && rawCurrent.durationMs != actualDur) {
            rawCurrent.copy(durationMs = actualDur)
        } else {
            rawCurrent
        }
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        val duration = actualDur ?: current?.durationMs ?: 0L
        val shouldClearResolving = controller.isPlaying ||
            controller.playbackState == Player.STATE_READY ||
            controller.playbackState == Player.STATE_ENDED
        _uiState.update {
            it.copy(
                currentTrack = if (it.isResolvingStream && current == null) it.currentTrack else current,
                queue = effectiveQueue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = if (duration > 0L) duration else it.durationMs,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = controller.playbackParameters.speed,
                isResolvingStream = if (shouldClearResolving) false else it.isResolvingStream,
                isConnected = true
            )
        }
    }

    private fun startBufferingWatchdog(controller: MediaController) {
        bufferingWatchdogJob?.cancel()
        bufferingWatchdogJob = scope.launch {
            delay(12_000L)
            if (isActive &&
                controller.playbackState == Player.STATE_BUFFERING &&
                controller.playWhenReady &&
                !controller.isPlaying
            ) {
                handleStreamPlaybackFailure()
            }
        }
    }

    private fun handleStreamPlaybackFailure() {
        val active = _uiState.value.currentTrack
        if (active != null && active.source == TrackSource.STREAM_PIPED) {
            val attempts = if (retriedErrorTrackId == active.id) retriedErrorCount else 0
            if (attempts < 2) {
                retriedErrorTrackId = active.id
                retriedErrorCount = attempts + 1
                openMusicRepository.markStreamUrlFailed(active, active.uri)
                resolvedTracks.remove(active.id)
                val baseTrack = active.copy(
                    uri = OpenMusicUtils.resolveUriForVideoId(
                        active.externalId ?: OpenMusicUtils.extractVideoIdFromResolveUri(active.uri).orEmpty()
                    )
                )
                val retryList = logicalQueue.ifEmpty { listOf(baseTrack) }.toMutableList()
                val retryIdx = logicalIndex.coerceIn(0, retryList.lastIndex)
                if (retryList[retryIdx].id == active.id && !baseTrack.externalId.isNullOrBlank()) {
                    retryList[retryIdx] = baseTrack
                }
                playQueueInternal(retryList, retryIdx, resetRetry = false)
                return
            }
        }
        _uiState.update {
            it.copy(
                isPlaying = false,
                isResolvingStream = false,
                playbackError = "Unable to stream this audio right now. Tap Play to retry or pick another song."
            )
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        playQueueInternal(tracks, startIndex, resetRetry = true)
    }

    private fun playQueueInternal(tracks: List<Track>, startIndex: Int, resetRetry: Boolean) {
        val playable = tracks.filter { !it.isPreview && it.source.isPlayableInApp && it.uri.isNotBlank() }
        if (playable.isEmpty()) return

        val safeIndex = startIndex.coerceIn(0, playable.lastIndex)
        logicalQueue = playable
        logicalIndex = safeIndex
        if (resetRetry) {
            retriedErrorTrackId = null
            retriedErrorCount = 0
        }

        val target = playable[safeIndex]
        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = playable to safeIndex
            _uiState.update {
                it.copy(
                    currentTrack = target,
                    queue = playable,
                    currentIndex = safeIndex,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = target.durationMs,
                    isResolvingStream = target.needsStreamResolution(),
                    playbackError = null
                )
            }
            connect()
            return
        }

        playResolveJob?.cancel()
        preloadNextJob?.cancel()
        bufferingWatchdogJob?.cancel()

        val cachedResolved = resolvedTracks[target.id]
        val immediateTrack = if (cachedResolved != null && !cachedResolved.needsStreamResolution()) {
            cachedResolved
        } else target

        if (!immediateTrack.needsStreamResolution()) {
            startControllerPlayback(controller, immediateTrack, safeIndex)
            preloadNextTrack(safeIndex)
            return
        }

        _uiState.update {
            it.copy(
                currentTrack = target,
                queue = playable,
                currentIndex = safeIndex,
                isPlaying = false,
                positionMs = 0L,
                durationMs = target.durationMs,
                isResolvingStream = true,
                playbackError = null
            )
        }

        playResolveJob = scope.launch {
            try {
                val resolvedResult = withTimeoutOrNull(9_500L) {
                    openMusicRepository.resolvePlayableTrack(target)
                } ?: Result.failure(
                    IllegalStateException("Audio stream timed out for \"${target.title}\". Tap Play to retry.")
                )
                resolvedResult
                    .onSuccess { resolvedTrack ->
                        resolvedTracks[resolvedTrack.id] = resolvedTrack
                        if (logicalIndex == safeIndex && logicalQueue.getOrNull(safeIndex)?.id == target.id) {
                            val updatedQueue = logicalQueue.toMutableList()
                            updatedQueue[safeIndex] = resolvedTrack
                            logicalQueue = updatedQueue
                            startControllerPlayback(controller, resolvedTrack, safeIndex)
                            preloadNextTrack(safeIndex)
                        } else {
                            _uiState.update { it.copy(isResolvingStream = false) }
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isResolvingStream = false,
                                isPlaying = false,
                                playbackError = err.message ?: "Unable to stream \"${target.title}\" right now."
                            )
                        }
                    }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isResolvingStream = false,
                        isPlaying = false
                    )
                }
                throw t
            }
        }
    }

    private fun startControllerPlayback(controller: MediaController, track: Track, index: Int) {
        _uiState.update {
            it.copy(
                currentTrack = track,
                queue = logicalQueue,
                currentIndex = index,
                isResolvingStream = false,
                playbackError = null
            )
        }
        controller.setMediaItems(listOf(track.toMediaItem()), 0, 0L)
        controller.prepare()
        controller.play()
        if (track.id != lastRecordedTrackId) {
            lastRecordedTrackId = track.id
            scope.launch { musicRepository.recordPlayback(track) }
        }
    }

    private fun preloadNextTrack(currentIdx: Int) {
        val nextIdx = computeNextLogicalIndex(fromAutoEnd = false, overrideIndex = currentIdx) ?: return
        val nextTrack = logicalQueue.getOrNull(nextIdx) ?: return
        val controller = mediaController ?: return
        preloadNextJob?.cancel()
        preloadNextJob = scope.launch {
            val resolvedNext = if (nextTrack.needsStreamResolution()) {
                resolvedTracks[nextTrack.id]?.takeIf { !it.needsStreamResolution() }
                    ?: openMusicRepository.resolvePlayableTrack(nextTrack).getOrNull()
            } else {
                nextTrack
            } ?: return@launch

            resolvedTracks[resolvedNext.id] = resolvedNext
            if (logicalIndex == currentIdx) {
                val activeId = controller.currentMediaItem?.mediaId
                if (activeId == logicalQueue.getOrNull(currentIdx)?.id && controller.mediaItemCount == 1) {
                    controller.addMediaItem(resolvedNext.toMediaItem())
                }
            }
        }
    }

    private fun Track.needsStreamResolution(): Boolean =
        source == TrackSource.STREAM_PIPED &&
            (uri.startsWith(OpenMusicUtils.RESOLVE_URI_PREFIX) || !uri.startsWith("http"))

    private fun computeNextLogicalIndex(
        fromAutoEnd: Boolean,
        overrideIndex: Int = logicalIndex
    ): Int? {
        if (logicalQueue.isEmpty()) return null
        val repeat = _uiState.value.repeatMode
        if (fromAutoEnd && repeat == RepeatMode.ONE) return overrideIndex
        if (_uiState.value.shuffleEnabled && logicalQueue.size > 1) {
            val candidates = logicalQueue.indices.filter { it != overrideIndex }
            return candidates[Random.nextInt(candidates.size)]
        }
        val next = overrideIndex + 1
        return when {
            next < logicalQueue.size -> next
            !fromAutoEnd || repeat == RepeatMode.ALL -> 0
            else -> null
        }
    }

    fun playNext(track: Track) {
        if (track.isPreview || !track.source.isPlayableInApp || track.uri.isBlank()) return
        if (logicalQueue.isEmpty() || mediaController?.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (logicalIndex + 1).coerceAtMost(logicalQueue.size)
        logicalQueue = logicalQueue.toMutableList().apply { add(insertIndex, track) }
        _uiState.update { it.copy(queue = logicalQueue) }
        if (!track.needsStreamResolution()) {
            val controller = mediaController ?: return
            val cIdx = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
            controller.addMediaItem(cIdx, track.toMediaItem())
        }
    }

    fun addToQueue(track: Track) {
        if (track.isPreview || !track.source.isPlayableInApp || track.uri.isBlank()) return
        if (logicalQueue.isEmpty() || mediaController?.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        logicalQueue = logicalQueue + track
        _uiState.update { it.copy(queue = logicalQueue) }
        if (!track.needsStreamResolution()) {
            mediaController?.addMediaItem(track.toMediaItem())
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (index in logicalQueue.indices) {
            playQueue(logicalQueue, index)
            return
        }
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        if (index in logicalQueue.indices) {
            if (index == logicalIndex && logicalQueue.size > 1) {
                val updated = logicalQueue.toMutableList().apply { removeAt(index) }
                val nextIdx = index.coerceAtMost(updated.lastIndex)
                playQueue(updated, nextIdx)
            } else {
                logicalQueue = logicalQueue.toMutableList().apply { removeAt(index) }
                if (index < logicalIndex) logicalIndex = (logicalIndex - 1).coerceAtLeast(0)
                _uiState.update { it.copy(queue = logicalQueue, currentIndex = logicalIndex) }
            }
            return
        }
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            syncFromController(controller)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex in logicalQueue.indices && toIndex in logicalQueue.indices && fromIndex != toIndex) {
            val mutable = logicalQueue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            logicalIndex = when (logicalIndex) {
                fromIndex -> toIndex
                in (toIndex until fromIndex) -> logicalIndex + 1
                in ((fromIndex + 1)..toIndex) -> logicalIndex - 1
                else -> logicalIndex
            }
            logicalQueue = mutable
            _uiState.update { it.copy(queue = logicalQueue, currentIndex = logicalIndex) }
            return
        }
        val controller = mediaController ?: return
        if (fromIndex in 0 until controller.mediaItemCount && toIndex in 0 until controller.mediaItemCount) {
            controller.moveMediaItem(fromIndex, toIndex)
            syncFromController(controller)
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value.currentTrack
        val controller = mediaController
        if (controller == null) {
            if (current != null) {
                playQueue(logicalQueue.ifEmpty { listOf(current) }, logicalIndex)
            } else {
                connect()
            }
            return
        }
        if (_uiState.value.isResolvingStream && playResolveJob?.isActive != true && current != null) {
            playQueue(logicalQueue.ifEmpty { listOf(current) }, logicalIndex)
            return
        }
        if (_uiState.value.playbackError != null && current != null) {
            playQueue(logicalQueue.ifEmpty { listOf(current) }, logicalIndex)
            return
        }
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
        if (logicalQueue.isNotEmpty()) {
            val nextIdx = computeNextLogicalIndex(fromAutoEnd = false) ?: 0
            playQueue(logicalQueue, nextIdx)
            return
        }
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
            controller.play()
            return
        }
        if (logicalQueue.isNotEmpty()) {
            val prevIdx = if (logicalIndex - 1 >= 0) logicalIndex - 1 else logicalQueue.lastIndex
            playQueue(logicalQueue, prevIdx)
            return
        }
        if (controller.hasPreviousMediaItem()) {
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
            putString("external_id", externalId)
            putBoolean("is_preview", isPreview)
            putLong("full_duration_ms", fullDurationMs)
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
            externalId = extras?.getString("external_id"),
            isFavorite = favIds.contains(trackId),
            isPreview = extras?.getBoolean("is_preview") ?: false,
            fullDurationMs = extras?.getLong("full_duration_ms") ?: 0L
        )
    }
}
