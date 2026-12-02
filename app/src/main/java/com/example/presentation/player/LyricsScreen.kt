package com.example.presentation.player

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraAmbientCanvas
import com.example.ui.theme.LocalLivoraColors
import com.example.ui.theme.OutfitFontFamily
import java.util.Locale

@Composable
fun LyricsScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    var isFullscreen by remember { mutableStateOf(false) }
    var showFontControls by remember { mutableStateOf(false) }
    var showSyncControls by remember { mutableStateOf(false) }
    var autoScrollEnabled by remember { mutableStateOf(true) }
    var syncOffsetMs by remember(lyricsState.trackId) { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()

    val lrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importLrcFile(uri)
    }

    val effectiveDurationMs = playerState.durationMs.takeIf { it > 0L }
        ?: playerState.currentTrack?.durationMs
        ?: 0L

    // Compute proportional timestamps when only plain (unsynced) lyrics are available
    val estimatedTimestamps = remember(lyricsState.lines, lyricsState.isSynced, effectiveDurationMs) {
        if (lyricsState.isSynced || lyricsState.lines.isEmpty() || effectiveDurationMs <= 0L) {
            emptyList()
        } else {
            val totalLines = lyricsState.lines.size
            val introBuffer = (effectiveDurationMs * 0.05f).toLong().coerceAtMost(8_000L)
            val outroBuffer = (effectiveDurationMs * 0.05f).toLong().coerceAtMost(8_000L)
            val span = (effectiveDurationMs - introBuffer - outroBuffer).coerceAtLeast(1_000L)
            lyricsState.lines.indices.map { i ->
                introBuffer + (span * i) / totalLines.coerceAtLeast(1)
            }
        }
    }

    val isUsingAutoTiming = !lyricsState.isSynced && estimatedTimestamps.isNotEmpty()

    val activeIndex = remember(
        lyricsState.lines,
        lyricsState.isSynced,
        estimatedTimestamps,
        playerState.positionMs,
        syncOffsetMs
    ) {
        if (lyricsState.lines.isEmpty()) {
            -1
        } else if (lyricsState.isSynced) {
            val pos = (playerState.positionMs + syncOffsetMs).coerceAtLeast(0L)
            var idx = -1
            for (i in lyricsState.lines.indices) {
                if (lyricsState.lines[i].timestampMs <= pos + 180L) {
                    idx = i
                } else {
                    break
                }
            }
            idx
        } else if (estimatedTimestamps.isNotEmpty()) {
            val pos = (playerState.positionMs + syncOffsetMs).coerceAtLeast(0L)
            var idx = 0
            for (i in estimatedTimestamps.indices) {
                if (estimatedTimestamps[i] <= pos + 180L) {
                    idx = i
                } else {
                    break
                }
            }
            idx
        } else {
            -1
        }
    }

    LaunchedEffect(activeIndex, lyricsState.trackId, lyricsState.lines.size, autoScrollEnabled) {
        if (autoScrollEnabled && activeIndex >= 0 && !listState.isScrollInProgress) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            val currentFirst = listState.firstVisibleItemIndex
            runCatching {
                if (kotlin.math.abs(target - currentFirst) > 12) {
                    listState.scrollToItem(index = target)
                } else {
                    listState.animateScrollToItem(index = target)
                }
            }
        }
    }

    LivoraAmbientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("lyrics_screen")
        ) {
            if (!isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playerState.currentTrack?.title ?: "Lyrics",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(playerState.currentTrack?.artist.orEmpty())
                                if (lyricsState.sourceLabel.isNotBlank()) {
                                    append(" · ${lyricsState.sourceLabel}")
                                }
                                if (syncOffsetMs != 0L) {
                                    val sec = syncOffsetMs / 1000.0
                                    append(String.format(Locale.US, " (%+.1fs)", sec))
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            showSyncControls = !showSyncControls
                            if (showSyncControls) showFontControls = false
                        },
                        modifier = Modifier.testTag("lyrics_sync_button")
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = "Adjust lyrics sync timing",
                            tint = if (showSyncControls || syncOffsetMs != 0L) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            showFontControls = !showFontControls
                            if (showFontControls) showSyncControls = false
                        }
                    ) {
                        Icon(Icons.Rounded.TextFields, contentDescription = "Adjust lyrics text size")
                    }
                    IconButton(onClick = { lrcPicker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "Import LRC file")
                    }
                    IconButton(onClick = { isFullscreen = true }) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen lyrics")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = { isFullscreen = false }) {
                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen")
                    }
                }
            }

            if (showFontControls && !isFullscreen) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Text Size", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(12.dp))
                        Slider(
                            value = settings.lyricsFontSizeSp,
                            onValueChange = { viewModel.setLyricsFontSize(it) },
                            valueRange = 14f..34f,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${settings.lyricsFontSizeSp.toInt()}sp",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (showSyncControls && !isFullscreen) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("lyrics_sync_panel"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Sync Offset", style = MaterialTheme.typography.labelLarge)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { syncOffsetMs = (syncOffsetMs - 500L).coerceAtLeast(-15_000L) },
                                    modifier = Modifier.testTag("lyrics_sync_minus")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Delay lyrics 0.5 seconds")
                                }
                                Text(
                                    text = String.format(Locale.US, "%+.1fs", syncOffsetMs / 1000.0),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(
                                    onClick = { syncOffsetMs = (syncOffsetMs + 500L).coerceAtMost(15_000L) },
                                    modifier = Modifier.testTag("lyrics_sync_plus")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Advance lyrics 0.5 seconds")
                                }
                                if (syncOffsetMs != 0L) {
                                    TextButton(onClick = { syncOffsetMs = 0L }) {
                                        Text("Reset")
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FilterChip(
                                selected = autoScrollEnabled,
                                onClick = { autoScrollEnabled = !autoScrollEnabled },
                                label = { Text(if (autoScrollEnabled) "Auto-Scroll On" else "Auto-Scroll Off") }
                            )
                            TextButton(onClick = { viewModel.retryLyrics() }) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reload")
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    lyricsState.isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    lyricsState.lines.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = lyricsState.errorMessage ?: stringResource(R.string.lyrics_unavailable),
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.mutedText
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { viewModel.retryLyrics() }) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                Button(onClick = { lrcPicker.launch(arrayOf("*/*")) }) {
                                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import .LRC")
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = 24.dp,
                                vertical = if (isFullscreen) 48.dp else 32.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(
                                items = lyricsState.lines,
                                key = { index, line -> "${index}_${line.timestampMs}" }
                            ) { index, line ->
                                val hasActiveTracking = lyricsState.isSynced || isUsingAutoTiming
                                val isActive = !hasActiveTracking || index == activeIndex
                                val textColor by animateColorAsState(
                                    targetValue = if (isActive) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        glass.mutedText
                                    },
                                    label = "lyric_color"
                                )
                                val lineAlpha by animateFloatAsState(
                                    targetValue = if (isActive) 1f else 0.44f,
                                    label = "lyric_alpha"
                                )
                                val seekTargetMs = when {
                                    lyricsState.isSynced && line.timestampMs >= 0L ->
                                        (line.timestampMs - syncOffsetMs).coerceAtLeast(0L)
                                    isUsingAutoTiming && index in estimatedTimestamps.indices ->
                                        (estimatedTimestamps[index] - syncOffsetMs).coerceAtLeast(0L)
                                    else -> -1L
                                }

                                Text(
                                    text = line.text,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = settings.lyricsFontSizeSp.sp,
                                    lineHeight = (settings.lyricsFontSizeSp * 1.38f).sp,
                                    fontWeight = if (isActive && hasActiveTracking) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(lineAlpha)
                                        .clickable(enabled = seekTargetMs >= 0L) {
                                            viewModel.seekTo(seekTargetMs)
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Minimal floating play/pause pill at bottom
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                shape = RoundedCornerShape(24.dp),
                elevated = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            lyricsState.isSynced -> "Synced Lyrics · Tap line to seek"
                            isUsingAutoTiming -> "Auto-Timed Lyrics · Tap line to seek"
                            else -> "Lyrics"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.togglePlayPause() }) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause)
                        )
                    }
                }
            }
        }
    }
}
