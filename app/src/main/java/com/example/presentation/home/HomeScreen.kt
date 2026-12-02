package com.example.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.components.AnimatedWaveformIndicator
import com.example.components.DiscoveryListItem
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraArtwork
import com.example.components.SongListItem
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.PlayerUiState
import com.example.domain.model.Playlist
import com.example.domain.model.SearchContentType
import com.example.domain.model.Track
import com.example.ui.theme.LocalLivoraColors
import com.example.utils.GreetingUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    playerState: PlayerUiState,
    onNavigateToSearch: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenYouTubePlayer: (DiscoveryItem) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenLibraryTab: () -> Unit,
    contentBottomPadding: Dp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Auralys-inspired Liquid Glass Hero Banner & Greeting
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                elevated = true
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_livora_hero_backdrop_1796187243407),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(26.dp)),
                        contentScale = ContentScale.Crop,
                        alpha = if (glass.isDark) 0.44f else 0.16f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.74f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVORA",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.silverAccent
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.mutedText
                            )
                        }
                        Text(
                            text = GreetingUtils.timeBasedGreeting(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = GreetingUtils.contextualSubtitle(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.mutedText
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_bar"),
                            shape = RoundedCornerShape(16.dp),
                            onClick = onNavigateToSearch
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = glass.silverAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Search songs, artists, albums, playlists...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Picks — 2-column grid of real playable music (offline + live streaming)
        if (state.quickPickTracks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Quick Picks",
                    subtitle = "Tap any track to listen instantly"
                )
                Spacer(modifier = Modifier.height(10.dp))
                val rows = state.quickPickTracks.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { track ->
                                QuickPickTrackCard(
                                    track = track,
                                    isCurrent = playerState.currentTrack?.id == track.id,
                                    isPlaying = playerState.isPlaying,
                                    onClick = { onPlayTrack(track, state.quickPickTracks) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Recently Played
        if (state.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", actionLabel = "Library", onAction = onOpenLibraryTab)
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalTrackCarousel(
                    tracks = state.recentlyPlayed,
                    currentTrackId = playerState.currentTrack?.id,
                    onTrackClick = { track -> onPlayTrack(track, state.recentlyPlayed) }
                )
            }
        }

        // Recommended Songs
        if (state.recommendedTracks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recommended Songs",
                    subtitle = "Stream directly with Equalizer & Lyrics"
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalTrackCarousel(
                    tracks = state.recommendedTracks,
                    currentTrackId = playerState.currentTrack?.id,
                    onTrackClick = { track -> onPlayTrack(track, state.recommendedTracks) }
                )
            }
        }

        // Popular Music
        if (state.popularTracks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Popular Music",
                    actionLabel = "Play All",
                    onAction = {
                        state.popularTracks.firstOrNull()?.let { first ->
                            onPlayTrack(first, state.popularTracks)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalTrackCarousel(
                    tracks = state.popularTracks,
                    currentTrackId = playerState.currentTrack?.id,
                    onTrackClick = { track -> onPlayTrack(track, state.popularTracks) }
                )
            }
        }

        // Featured Albums & Trending Playlists
        if (state.trendingPlaylists.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Featured Playlists & Albums",
                    subtitle = "Curated collections ready to play"
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.trendingPlaylists, key = { it.id }) { item ->
                        DiscoveryPosterCard(
                            item = item,
                            onClick = { viewModel.openAudiusPlaylist(item) }
                        )
                    }
                }
            }
        }

        // Your Playlists
        item {
            SectionHeader(
                title = "Your Playlists",
                actionLabel = "New",
                onAction = onCreatePlaylist
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .width(136.dp)
                            .height(176.dp)
                            .testTag("home_create_playlist_card"),
                        shape = RoundedCornerShape(20.dp),
                        onClick = onCreatePlaylist
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Create playlist",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Create Playlist",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                items(state.playlists, key = { it.id }) { playlist ->
                    PlaylistPosterCard(
                        playlist = playlist,
                        onClick = { onOpenPlaylist(playlist.id) }
                    )
                }
            }
        }

        // Recently Added (Offline MediaStore)
        if (state.recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Added", actionLabel = "All Songs", onAction = onOpenLibraryTab)
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalTrackCarousel(
                    tracks = state.recentlyAdded,
                    currentTrackId = playerState.currentTrack?.id,
                    onTrackClick = { track -> onPlayTrack(track, state.recentlyAdded) }
                )
            }
        }

        // Local Featured Albums & Popular Artists
        if (state.localAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "Device Albums")
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.localAlbums, key = { it.id }) { album ->
                        LiquidGlassSurface(
                            modifier = Modifier.width(148.dp),
                            shape = RoundedCornerShape(20.dp),
                            onClick = {
                                album.tracks.firstOrNull()?.let { first ->
                                    onPlayTrack(first, album.tracks)
                                }
                            }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                LivoraArtwork(
                                    model = album.artworkUri,
                                    contentDescription = album.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(128.dp),
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artist, style = MaterialTheme.typography.bodySmall, color = glass.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        if (state.popularArtists.isNotEmpty()) {
            item {
                SectionHeader(title = "Popular Artists")
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(state.popularArtists, key = { it.name }) { artist ->
                        Column(
                            modifier = Modifier
                                .width(104.dp)
                                .clickable {
                                    artist.tracks.firstOrNull()?.let { first ->
                                        onPlayTrack(first, artist.tracks)
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LivoraArtwork(
                                model = artist.artworkUri,
                                contentDescription = artist.name,
                                modifier = Modifier.size(88.dp),
                                cornerRadius = 44.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(artist.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${artist.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
                        }
                    }
                }
            }
        }

        // Dynamic YouTube Music InnerTube Discovery Sections (opens Official In-App YouTube Player)
        if (state.innerTubeEnabled) {
            if (state.isDiscoveryLoading && state.popularTracks.isEmpty() && state.discoverySections.isEmpty()) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Loading music streams & discovery...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.mutedText
                            )
                        }
                    }
                }
            } else if (state.discoveryError != null && state.popularTracks.isEmpty() && state.discoverySections.isEmpty()) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Streaming Feed Offline", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Check your connection or listen to your offline device library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.mutedText
                                )
                            }
                            IconButton(onClick = { viewModel.refreshDiscovery() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry discovery")
                            }
                        }
                    }
                }
            }

            itemsIndexed(state.discoverySections, key = { idx, s -> "${idx}_${s.title}" }) { _, section ->
                Column {
                    SectionHeader(
                        title = section.title,
                        subtitle = "YouTube Music Discovery · Official In-App Player"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(section.items, key = { "${section.title}_${it.id}_${it.title}" }) { item ->
                            DiscoveryPosterCard(
                                item = item,
                                onClick = {
                                    if (!item.videoId.isNullOrBlank()) {
                                        onOpenYouTubePlayer(item)
                                    } else if (item.browseId != null) {
                                        viewModel.browseDiscoveryItem(item)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Browse Detail Modal Sheet (supports both playable Audius playlists & InnerTube browse sections)
    if (state.browsedDetailTitle != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeBrowseDetail() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.browsedDetailTitle.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.browsedPlayableTracks.isNotEmpty()) {
                        Button(
                            onClick = {
                                onPlayTrack(state.browsedPlayableTracks.first(), state.browsedPlayableTracks)
                                viewModel.closeBrowseDetail()
                            }
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play All")
                        }
                    }
                }

                if (state.isBrowsingDetail) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (state.browseDetailError != null) {
                    Text(
                        text = state.browseDetailError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (state.browsedPlayableTracks.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.browsedPlayableTracks, key = { it.id }) { track ->
                            SongListItem(
                                track = track,
                                isCurrent = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onClick = {
                                    onPlayTrack(track, state.browsedPlayableTracks)
                                },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.browsedDetailSections.forEach { sec ->
                            item {
                                Text(
                                    text = sec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            items(sec.items, key = { "${sec.title}_${it.id}_${it.title}" }) { item ->
                                DiscoveryListItem(
                                    item = item,
                                    onClick = {
                                        if (!item.videoId.isNullOrBlank()) {
                                            viewModel.closeBrowseDetail()
                                            onOpenYouTubePlayer(item)
                                        } else if (item.browseId != null) {
                                            viewModel.browseDiscoveryItem(item)
                                        }
                                    },
                                    onOpenOfficialYouTube = { onOpenYouTubePlayer(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalLivoraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.mutedText
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.silverAccent
                )
            }
        }
    }
}

@Composable
private fun QuickPickTrackCard(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevated = isCurrent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                LivoraArtwork(
                    model = track.artworkUri,
                    contentDescription = track.title,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 10.dp
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedWaveformIndicator(isPlaying = isPlaying)
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HorizontalTrackCarousel(
    tracks: List<Track>,
    currentTrackId: String?,
    onTrackClick: (Track) -> Unit
) {
    val glass = LocalLivoraColors.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(tracks, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrackId
            LiquidGlassSurface(
                modifier = Modifier.width(148.dp),
                shape = RoundedCornerShape(20.dp),
                elevated = isCurrent,
                onClick = { onTrackClick(track) }
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Box {
                        LivoraArtwork(
                            model = track.artworkUri,
                            contentDescription = track.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp),
                            cornerRadius = 14.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
                                .padding(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistPosterCard(
    playlist: Playlist,
    onClick: () -> Unit
) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(
        modifier = Modifier
            .width(142.dp)
            .height(176.dp),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            LivoraArtwork(
                model = playlist.coverUri,
                contentDescription = playlist.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.trackCount} songs",
                style = MaterialTheme.typography.bodySmall,
                color = glass.mutedText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DiscoveryPosterCard(
    item: DiscoveryItem,
    onClick: () -> Unit
) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(
        modifier = Modifier.width(152.dp),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                LivoraArtwork(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    cornerRadius = if (item.contentType == SearchContentType.ARTIST) 66.dp else 14.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
                        .padding(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
