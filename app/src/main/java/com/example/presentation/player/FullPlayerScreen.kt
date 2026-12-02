package com.example.presentation.player

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraAmbientCanvas
import com.example.components.LivoraArtwork
import com.example.domain.model.RepeatMode
import com.example.network.lyrics.LrcParser
import com.example.ui.theme.LivoraFavoriteCoral
import com.example.ui.theme.LocalLivoraColors
import com.example.utils.TimeFormatter
import kotlin.math.roundToInt

@Composable
fun FullPlayerScreen(
    viewModel: PlayerViewModel,
    onCollapse: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    BackHandler { onCollapse() }

    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current
    val context = LocalContext.current
    val track = state.currentTrack

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    var verticalDragDown by remember { mutableFloatStateOf(0f) }

    val animatedSwipeX by animateFloatAsState(
        targetValue = swipeOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "artwork_swipe_x"
    )

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val sliderPos = if (isScrubbing) scrubValue else (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    val artworkScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "artwork_scale"
    )

    val shareCurrentTrack: () -> Unit = {
        track?.let { t ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Listening to \"${t.title}\" by ${t.artist} on LIVORA — Where Music Meets Emotion."
                )
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Track"))
        }
    }

    LivoraAmbientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (verticalDragDown > 140f) {
                                onCollapse()
                            }
                            verticalDragDown = 0f
                        },
                        onDragCancel = { verticalDragDown = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f) {
                                verticalDragDown += dragAmount
                            }
                        }
                    )
                }
                .testTag("full_player_screen")
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_back),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.silverAccent
                    )
                    if (track != null) {
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track != null) {
                        IconButton(
                            onClick = shareCurrentTrack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share track",
                                tint = glass.silverAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box {
                        TextButton(onClick = { speedMenuOpen = true }) {
                            Text(
                                text = "${state.playbackSpeed}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.silverAccent
                            )
                        }
                        DropdownMenu(
                            expanded = speedMenuOpen,
                            onDismissRequest = { speedMenuOpen = false }
                        ) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f).forEach { speed ->
                                DropdownMenuItem(
                                    text = { Text("${speed}x") },
                                    onClick = {
                                        speedMenuOpen = false
                                        viewModel.setPlaybackSpeed(speed)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (track == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Select any song to start listening.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = glass.mutedText
                    )
                }
                return@Column
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                val isWide = maxWidth >= 600.dp

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LivoraArtwork(
                                model = track.artworkUri,
                                contentDescription = stringResource(R.string.cd_album_artwork),
                                modifier = Modifier
                                    .widthIn(max = 340.dp)
                                    .aspectRatio(1f)
                                    .scale(artworkScale)
                                    .shadow(24.dp, RoundedCornerShape(28.dp)),
                                cornerRadius = 28.dp
                            )
                        }
                        PlayerControlsColumn(
                            track = track,
                            state = state,
                            lyricsState = lyricsState,
                            sliderPos = sliderPos,
                            onValueChange = {
                                isScrubbing = true
                                scrubValue = it
                            },
                            onValueChangeFinished = {
                                viewModel.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                            displayPositionMs = if (isScrubbing) (scrubValue * durationMs).toLong() else state.positionMs,
                            viewModel = viewModel,
                            onOpenLyrics = onOpenLyrics,
                            onOpenQueue = onOpenQueue,
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LivoraArtwork(
                            model = track.artworkUri,
                            contentDescription = stringResource(R.string.cd_album_artwork),
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .widthIn(max = 360.dp)
                                .aspectRatio(1f)
                                .offset { IntOffset(animatedSwipeX.roundToInt(), 0) }
                                .pointerInput(track.id) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            when {
                                                swipeOffsetX < -120f -> viewModel.skipNext()
                                                swipeOffsetX > 120f -> viewModel.skipPrevious()
                                            }
                                            swipeOffsetX = 0f
                                        },
                                        onDragCancel = { swipeOffsetX = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(-220f, 220f)
                                        }
                                    )
                                }
                                .scale(artworkScale)
                                .shadow(26.dp, RoundedCornerShape(28.dp)),
                            cornerRadius = 28.dp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        PlayerControlsColumn(
                            track = track,
                            state = state,
                            lyricsState = lyricsState,
                            sliderPos = sliderPos,
                            onValueChange = {
                                isScrubbing = true
                                scrubValue = it
                            },
                            onValueChangeFinished = {
                                viewModel.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                            displayPositionMs = if (isScrubbing) (scrubValue * durationMs).toLong() else state.positionMs,
                            viewModel = viewModel,
                            onOpenLyrics = onOpenLyrics,
                            onOpenQueue = onOpenQueue,
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingSec = state.sleepTimerRemainingSec,
            afterCurrentTrack = state.sleepAfterCurrentTrack,
            onSelectMinutes = { mins ->
                viewModel.startSleepTimer(mins)
                showSleepTimerSheet = false
            },
            onSelectEndOfTrack = {
                viewModel.setSleepAfterCurrentTrack()
                showSleepTimerSheet = false
            },
            onTurnOff = {
                viewModel.cancelSleepTimer()
                showSleepTimerSheet = false
            },
            onDismiss = { showSleepTimerSheet = false }
        )
    }
}

@Composable
private fun PlayerControlsColumn(
    track: com.example.domain.model.Track,
    state: com.example.domain.model.PlayerUiState,
    lyricsState: com.example.domain.model.LyricsState,
    sliderPos: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    displayPositionMs: Long,
    viewModel: PlayerViewModel,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLivoraColors.current
    val effectiveDurationMs = state.durationMs.takeIf { it > 0L } ?: track.durationMs.takeIf { it > 0L } ?: 180_000L
    val liveLyricLines = remember(lyricsState.lines, lyricsState.isSynced, effectiveDurationMs) {
        when {
            lyricsState.lines.isEmpty() -> emptyList()
            lyricsState.isSynced -> lyricsState.lines
            else -> LrcParser.estimateLineTimestamps(lyricsState.lines, effectiveDurationMs)
        }
    }
    val currentLyricText = remember(liveLyricLines, state.positionMs) {
        if (liveLyricLines.isEmpty()) {
            null
        } else {
            val pos = state.positionMs
            var activeText: String? = null
            for (line in liveLyricLines) {
                if (line.timestampMs <= pos + 150L) {
                    activeText = line.text
                } else {
                    break
                }
            }
            activeText ?: liveLyricLines.firstOrNull()?.text
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!currentLyricText.isNullOrBlank()) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_live_lyric_preview"),
                shape = RoundedCornerShape(14.dp),
                onClick = onOpenLyrics
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = currentLyricText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!state.playbackError.isNullOrBlank()) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = state.playbackError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Title + Artist + Favorite
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { viewModel.toggleFavoriteCurrent() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_favorite_button")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (track.isFavorite) LivoraFavoriteCoral else glass.silverAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Progress Slider & JetBrains Mono timestamps
        Column {
            Slider(
                value = sliderPos,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = glass.glassBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seekbar")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = TimeFormatter.formatDuration(displayPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.mutedText
                )
                Text(
                    text = TimeFormatter.formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.mutedText
                )
            }
        }

        // Transport Controls: Shuffle · Prev · Play/Pause · Next · Repeat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.toggleShuffle() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle),
                    tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else glass.mutedText,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(
                onClick = { viewModel.skipPrevious() },
                modifier = Modifier
                    .size(56.dp)
                    .testTag("player_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_previous_track),
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(
                onClick = { viewModel.togglePlayPause() },
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("player_play_pause_button")
            ) {
                if (state.isResolvingStream) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            IconButton(
                onClick = { viewModel.skipNext() },
                modifier = Modifier
                    .size(56.dp)
                    .testTag("player_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_next_track),
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(
                onClick = { viewModel.cycleRepeatMode() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_repeat_button")
            ) {
                Icon(
                    imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = stringResource(R.string.cd_repeat),
                    tint = if (state.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else glass.mutedText,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Utility Glass Bar: Lyrics · EQ · Timer · Queue
        val timerActive = state.sleepTimerRemainingSec != null || state.sleepAfterCurrentTrack
        val timerLabel = when {
            state.sleepAfterCurrentTrack -> "End"
            state.sleepTimerRemainingSec != null -> {
                val mins = state.sleepTimerRemainingSec / 60
                val secs = state.sleepTimerRemainingSec % 60
                "${mins}:${secs.toString().padStart(2, '0')}"
            }
            else -> "Timer"
        }
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpenLyrics,
                    modifier = Modifier.testTag("player_lyrics_button")
                ) {
                    Icon(Icons.Rounded.Lyrics, contentDescription = stringResource(R.string.cd_lyrics), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lyrics", maxLines = 1)
                }
                TextButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier.testTag("player_eq_button")
                ) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = stringResource(R.string.cd_equalizer), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EQ", maxLines = 1)
                }
                TextButton(
                    onClick = onOpenSleepTimer,
                    modifier = Modifier.testTag("player_sleep_timer_button")
                ) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = "Sleep Timer",
                        tint = if (timerActive) MaterialTheme.colorScheme.primary else glass.silverAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = timerLabel,
                        color = if (timerActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                TextButton(
                    onClick = onOpenQueue,
                    modifier = Modifier.testTag("player_queue_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = stringResource(R.string.cd_queue), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${state.queue.size}", maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    remainingSec: Int?,
    afterCurrentTrack: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("sleep_timer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = glass.silverAccent)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Sleep Timer", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                text = when {
                    afterCurrentTrack -> "Playback will fade out when the current song finishes."
                    remainingSec != null -> "Fading out & pausing in ${remainingSec / 60}m ${remainingSec % 60}s."
                    else -> "Automatically fade out and pause music after a set duration."
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.mutedText
            )

            listOf(10, 15, 30, 45, 60).forEach { mins ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onSelectMinutes(mins) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$mins minutes", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = afterCurrentTrack,
                onClick = onSelectEndOfTrack
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("End of current track", style = MaterialTheme.typography.titleSmall)
                    if (afterCurrentTrack) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (remainingSec != null || afterCurrentTrack) {
                OutlinedButton(
                    onClick = onTurnOff,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn Off Timer")
                }
            }
        }
    }
}
