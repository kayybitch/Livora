package com.example.presentation.library

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraArtwork
import com.example.components.SongListItem
import com.example.domain.model.LibraryTab
import com.example.domain.model.PlayerUiState
import com.example.domain.model.Track
import com.example.ui.theme.LocalLivoraColors

private data class CollectionDrillDown(
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
)

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerState: PlayerUiState,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: () -> Unit,
    contentBottomPadding: Dp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current
    var drillDown by remember { mutableStateOf<CollectionDrillDown?>(null) }

    if (drillDown != null) {
        BackHandler { drillDown = null }
        val activeGroup = drillDown!!
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { drillDown = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeGroup.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeGroup.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText
                    )
                }
                IconButton(
                    onClick = {
                        if (activeGroup.tracks.isNotEmpty()) {
                            onPlayQueue(activeGroup.tracks.shuffled(), 0)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle")
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = contentBottomPadding + 16.dp
                )
            ) {
                items(activeGroup.tracks, key = { it.id }) { track ->
                    val idx = activeGroup.tracks.indexOf(track).coerceAtLeast(0)
                    SongListItem(
                        track = track,
                        isCurrent = playerState.currentTrack?.id == track.id,
                        isPlaying = playerState.isPlaying,
                        onClick = { onPlayQueue(activeGroup.tracks, idx) },
                        onToggleFavorite = { viewModel.toggleFavorite(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp)
            .testTag("library_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Music Library",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${state.allSongs.size} saved tracks · ${state.playlists.size} playlists",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.mutedText
                )
            }
            Row {
                IconButton(onClick = { viewModel.refreshLocalLibrary() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh library")
                }
                IconButton(
                    onClick = onCreatePlaylist,
                    modifier = Modifier.testTag("library_create_playlist_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create playlist")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val visibleTabs = remember(state.folders) {
            if (state.folders.isEmpty()) LibraryTab.entries.filter { it != LibraryTab.FOLDERS }
            else LibraryTab.entries
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visibleTabs) { tab ->
                FilterChip(
                    selected = state.selectedTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentBottomPadding + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state.selectedTab) {
                LibraryTab.SONGS -> {
                    if (state.allSongs.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onPlayQueue(state.allSongs, 0) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play All")
                                }
                                OutlinedButton(
                                    onClick = { onPlayQueue(state.allSongs.shuffled(), 0) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                        items(state.allSongs, key = { it.id }) { track ->
                            val idx = state.allSongs.indexOf(track).coerceAtLeast(0)
                            SongListItem(
                                track = track,
                                isCurrent = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlayQueue(state.allSongs, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    } else {
                        item {
                            EmptyCategoryCard(
                                title = "Your Music Collection",
                                message = "Play or favorite any track from Home or Search to build your personal LIVORA library."
                            )
                        }
                    }
                }

                LibraryTab.ALBUMS -> {
                    if (state.albums.isEmpty()) {
                        item { EmptyCategoryCard("No Albums Yet", "Albums from your saved and recently played tracks appear here.") }
                    } else {
                        items(state.albums, key = { it.id }) { album ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                onClick = {
                                    drillDown = CollectionDrillDown(
                                        title = album.title,
                                        subtitle = "${album.artist} · ${album.trackCount} songs",
                                        tracks = album.tracks
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LivoraArtwork(
                                        model = album.artworkUri,
                                        contentDescription = album.title,
                                        modifier = Modifier.size(54.dp),
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${album.artist} · ${album.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    if (state.artists.isEmpty()) {
                        item { EmptyCategoryCard("No Artists Yet", "Artists from your saved and recently played tracks appear here.") }
                    } else {
                        items(state.artists, key = { it.name }) { artist ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                onClick = {
                                    drillDown = CollectionDrillDown(
                                        title = artist.name,
                                        subtitle = "${artist.albumCount} albums · ${artist.trackCount} songs",
                                        tracks = artist.tracks
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LivoraArtwork(
                                        model = artist.artworkUri,
                                        contentDescription = artist.name,
                                        modifier = Modifier.size(54.dp),
                                        cornerRadius = 27.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${artist.albumCount} albums · ${artist.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.FOLDERS -> {
                    if (state.folders.isEmpty()) {
                        item { EmptyCategoryCard("No Audio Folders", "Music folders on your device will be listed here.") }
                    } else {
                        items(state.folders, key = { it.name }) { folder ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                onClick = {
                                    drillDown = CollectionDrillDown(
                                        title = folder.name,
                                        subtitle = "${folder.trackCount} audio files",
                                        tracks = folder.tracks
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = glass.silverAccent, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.titleSmall)
                                        Text("${folder.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.FAVORITES -> {
                    if (state.favorites.isEmpty()) {
                        item { EmptyCategoryCard("No Favorites Yet", "Tap the heart icon on any track to keep it here permanently.") }
                    } else {
                        items(state.favorites, key = { it.id }) { track ->
                            val idx = state.favorites.indexOf(track).coerceAtLeast(0)
                            SongListItem(
                                track = track,
                                isCurrent = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlayQueue(state.favorites, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }

                LibraryTab.RECENT -> {
                    if (state.recentlyPlayed.isEmpty()) {
                        item { EmptyCategoryCard("No Listening History", "Tracks you play will appear here automatically.") }
                    } else {
                        items(state.recentlyPlayed, key = { it.id }) { track ->
                            val idx = state.recentlyPlayed.indexOf(track).coerceAtLeast(0)
                            SongListItem(
                                track = track,
                                isCurrent = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlayQueue(state.recentlyPlayed, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    item {
                        OutlinedButton(
                            onClick = onCreatePlaylist,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_playlist_row_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create New Playlist")
                        }
                    }
                    if (state.playlists.isEmpty()) {
                        item { EmptyCategoryCard("No Playlists Yet", "Create custom playlists with cover artwork and descriptions.") }
                    } else {
                        items(state.playlists, key = { it.id }) { playlist ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                onClick = { onOpenPlaylist(playlist.id) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LivoraArtwork(
                                        model = playlist.coverUri,
                                        contentDescription = playlist.name,
                                        modifier = Modifier.size(56.dp),
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (playlist.description.isNotBlank()) {
                                            Text(playlist.description, style = MaterialTheme.typography.bodySmall, color = glass.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("${playlist.trackCount} songs", style = MaterialTheme.typography.labelSmall, color = glass.silverAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCategoryCard(title: String, message: String) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = glass.mutedText)
        }
    }
}
