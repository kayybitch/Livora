package com.example.presentation.search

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.components.LiquidGlassSurface
import com.example.components.LivoraArtwork
import com.example.components.SongListItem
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.PlayerUiState
import com.example.domain.model.SearchContentType
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.ui.theme.LocalLivoraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    playerState: PlayerUiState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    contentBottomPadding: Dp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp)
            .testTag("search_screen")
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onQueryChange(it) },
            placeholder = {
                Text(
                    text = "Search any song, artist, album (ID & Global)...",
                    color = glass.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedContainerColor = glass.glassFillElevated,
                unfocusedContainerColor = glass.glassFill,
                focusedBorderColor = glass.silverAccent,
                unfocusedBorderColor = glass.glassBorder,
                focusedLeadingIconColor = glass.silverAccent,
                unfocusedLeadingIconColor = glass.mutedText,
                focusedTrailingIconColor = glass.silverAccent,
                unfocusedTrailingIconColor = glass.mutedText,
                focusedPlaceholderColor = glass.mutedText,
                unfocusedPlaceholderColor = glass.mutedText
            ),
            leadingIcon = {
                IconButton(
                    onClick = {
                        if (state.query.isNotBlank()) {
                            focusManager.clearFocus()
                            viewModel.submitSearch()
                        }
                    },
                    modifier = Modifier.testTag("search_leading_submit")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search")
                }
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.submitSearch()
                            },
                            modifier = Modifier.testTag("search_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Submit search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.onQueryChange("") },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    viewModel.submitSearch()
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("search_input_field")
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchTab.entries) { tab ->
                FilterChip(
                    selected = state.activeTab == tab,
                    onClick = { viewModel.onSelectTab(tab) },
                    label = {
                        Text(
                            text = tab.label,
                            color = if (state.activeTab == tab) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                glass.mutedText
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = glass.glassFill,
                        selectedContainerColor = glass.glassFillElevated,
                        labelColor = glass.mutedText,
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("search_tab_${tab.name.lowercase()}")
                )
            }
        }

        if (!state.hasSearched && state.query.isBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            val quickTags = listOf("Teh Hijau", "Tulus", "Bernadya", "Mahalini", "Dewa 19", "Lo-fi")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickTags) { tag ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.submitSearch(tag)
                        },
                        label = {
                            Text(
                                text = tag,
                                color = glass.silverAccent
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = glass.glassFill,
                            labelColor = glass.silverAccent
                        ),
                        modifier = Modifier.testTag("quick_search_${tag.lowercase().replace(" ", "_")}")
                    )
                }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.suggestions.isNotEmpty() && !state.hasSearched) {
                item {
                    Text(
                        text = "Suggestions",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.mutedText
                    )
                }
                items(state.suggestions) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                focusManager.clearFocus()
                                viewModel.submitSearch(suggestion)
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = glass.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.NorthWest,
                            contentDescription = null,
                            tint = glass.mutedText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (!state.hasSearched && state.suggestions.isEmpty()) {
                if (state.searchHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = { viewModel.clearSearchHistory() }) {
                                Text("Clear all", color = glass.silverAccent)
                            }
                        }
                    }
                    items(state.searchHistory, key = { it }) { past ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    viewModel.submitSearch(past)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, null, tint = glass.mutedText, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = past,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.deleteSearchHistoryItem(past) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove search history", tint = glass.mutedText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (state.trendingTracks.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.TrendingUp, null, tint = glass.silverAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Trending Full Songs",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Indonesian & Global Indie · Full Duration",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.mutedText
                                )
                            }
                        }
                    }
                    items(state.trendingTracks, key = { "trend_track_${it.id}" }) { track ->
                        SongListItem(
                            track = track,
                            isCurrent = playerState.currentTrack?.id == track.id,
                            isPlaying = playerState.isPlaying,
                            onClick = { onPlayTrack(track, state.trendingTracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }

                if (state.trendingPlaylists.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.TrendingUp, null, tint = glass.silverAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Trending Playlists & Albums", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    items(state.trendingPlaylists, key = { "trend_pl_${it.id}" }) { item ->
                        PlayableCollectionRow(
                            item = item,
                            onClick = { viewModel.openPlayableItem(item) }
                        )
                    }
                }
            }

            if (state.localMatches.isNotEmpty()) {
                item {
                    Text(
                        text = "In Your Library",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(state.localMatches, key = { "local_${it.id}" }) { track ->
                    SongListItem(
                        track = track,
                        isCurrent = playerState.currentTrack?.id == track.id,
                        isPlaying = playerState.isPlaying,
                        onClick = { onPlayTrack(track, state.localMatches) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }

            if (state.hasSearched) {
                if (state.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else {
                    if (state.streamMatches.isNotEmpty()) {
                        item {
                            Text(
                                text = "Full-Length Songs",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(state.streamMatches, key = { "stream_${it.id}" }) { track ->
                            SongListItem(
                                track = track,
                                isCurrent = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlayTrack(track, state.streamMatches) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayTrack(track, state.streamMatches) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }

                    if (state.artistMatches.isNotEmpty()) {
                        item {
                            Text(
                                text = "Artists",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(state.artistMatches, key = { "artist_${it.id}" }) { artist ->
                            PlayableCollectionRow(
                                item = artist,
                                onClick = { viewModel.openPlayableItem(artist) }
                            )
                        }
                    }

                    if (state.playlistMatches.isNotEmpty()) {
                        item {
                            Text(
                                text = "Albums & Playlists",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(state.playlistMatches, key = { "pl_${it.id}" }) { playlist ->
                            PlayableCollectionRow(
                                item = playlist,
                                onClick = { viewModel.openPlayableItem(playlist) }
                            )
                        }
                    }

                    val noPlayableResults = state.localMatches.isEmpty() &&
                        state.streamMatches.isEmpty() &&
                        state.artistMatches.isEmpty() &&
                        state.playlistMatches.isEmpty()

                    if (state.errorMessage != null && noPlayableResults) {
                        item {
                            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = state.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Button(onClick = { viewModel.submitSearch() }) {
                                        Text("Retry Search")
                                    }
                                }
                            }
                        }
                    } else if (noPlayableResults) {
                        item {
                            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("No full-length songs found", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Try another song title, artist name, or play local audio files from your device.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.browsedDetailTitle != null) {
        ModalBottomSheet(onDismissRequest = { viewModel.closeBrowseDetail() }) {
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
                    Text(
                        text = "No tracks available in this collection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.mutedText,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayableCollectionRow(
    item: DiscoveryItem,
    onClick: () -> Unit
) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LivoraArtwork(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                modifier = Modifier.size(54.dp),
                cornerRadius = if (item.contentType == SearchContentType.ARTIST) 27.dp else 12.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open",
                tint = glass.silverAccent
            )
        }
    }
}
