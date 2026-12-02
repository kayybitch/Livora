package com.example.presentation.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.components.CreateEditPlaylistDialog
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraArtwork
import com.example.components.SongListItem
import com.example.domain.model.PlayerUiState
import com.example.domain.model.Track
import com.example.ui.theme.LocalLivoraColors

@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    viewModel: LibraryViewModel,
    playerState: PlayerUiState,
    onBack: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    contentBottomPadding: Dp
) {
    BackHandler { onBack() }

    val playlist by viewModel.observePlaylist(playlistId).collectAsStateWithLifecycle(initialValue = null)
    val tracks by viewModel.observePlaylistTracks(playlistId).collectAsStateWithLifecycle(initialValue = emptyList())
    val libraryState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddSongsDialog by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }

    val activePlaylist = playlist

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_detail_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Spacer(modifier = Modifier.weight(1f))
            if (activePlaylist != null) {
                TextButton(onClick = { isReorderMode = !isReorderMode }) {
                    Text(if (isReorderMode) "Done" else "Reorder")
                }
                IconButton(onClick = { showEditDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit playlist")
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = contentBottomPadding + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activePlaylist != null) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LivoraArtwork(
                                    model = activePlaylist.coverUri,
                                    contentDescription = activePlaylist.name,
                                    modifier = Modifier.size(88.dp),
                                    cornerRadius = 18.dp
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activePlaylist.name,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    if (activePlaylist.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = activePlaylist.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = glass.mutedText
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${tracks.size} songs",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.silverAccent
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks, 0) },
                                    enabled = tracks.isNotEmpty(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play")
                                }
                                OutlinedButton(
                                    onClick = { if (tracks.isNotEmpty()) onPlayQueue(tracks.shuffled(), 0) },
                                    enabled = tracks.isNotEmpty(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                                OutlinedButton(onClick = { showAddSongsDialog = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add songs")
                                }
                            }
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Playlist is empty", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Add songs from your offline library to build this playlist.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.mutedText
                            )
                            Button(onClick = { showAddSongsDialog = true }) {
                                Text("Add Songs")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                    if (isReorderMode) {
                        LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.silverAccent,
                                    modifier = Modifier.width(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = glass.mutedText, maxLines = 1)
                                }
                                IconButton(
                                    onClick = { viewModel.moveTrackInPlaylist(playlistId, index, index - 1) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(
                                    onClick = { viewModel.moveTrackInPlaylist(playlistId, index, index + 1) },
                                    enabled = index < tracks.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                }
                            }
                        }
                    } else {
                        SongListItem(
                            track = track,
                            isCurrent = playerState.currentTrack?.id == track.id,
                            isPlaying = playerState.isPlaying,
                            onClick = { onPlayQueue(tracks, index) },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onRemoveFromPlaylist = { viewModel.removeTrackFromPlaylist(playlistId, track.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && activePlaylist != null) {
        CreateEditPlaylistDialog(
            initialName = activePlaylist.name,
            initialDescription = activePlaylist.description,
            initialCoverUri = activePlaylist.coverUri,
            isEditing = true,
            onDismiss = { showEditDialog = false },
            onSave = { name, desc, cover ->
                viewModel.updatePlaylist(playlistId, name, desc, cover)
                showEditDialog = false
            }
        )
    }

    if (showDeleteConfirm && activePlaylist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Playlist?") },
            text = { Text("Are you sure you want to delete \"${activePlaylist.name}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePlaylist(playlistId)
                        showDeleteConfirm = false
                        onBack()
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddSongsDialog) {
        val existingIds = tracks.map { it.id }.toSet()
        AlertDialog(
            onDismissRequest = { showAddSongsDialog = false },
            title = { Text("Add Songs to Playlist") },
            text = {
                if (libraryState.allSongs.isEmpty()) {
                    Text("No offline tracks found in your library yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        itemsIndexed(libraryState.allSongs, key = { _, t -> t.id }) { _, song ->
                            val alreadyIn = existingIds.contains(song.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (alreadyIn) {
                                            viewModel.removeTrackFromPlaylist(playlistId, song.id)
                                        } else {
                                            viewModel.addTrackToPlaylist(playlistId, song)
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = alreadyIn,
                                    onCheckedChange = { checked ->
                                        if (checked) viewModel.addTrackToPlaylist(playlistId, song)
                                        else viewModel.removeTrackFromPlaylist(playlistId, song.id)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = glass.mutedText, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddSongsDialog = false }) { Text("Done") }
            }
        )
    }
}
