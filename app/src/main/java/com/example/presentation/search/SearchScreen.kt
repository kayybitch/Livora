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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.components.DiscoveryListItem
import com.example.components.LiquidGlassSurface
import com.example.components.SongListItem
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.PlayerUiState
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.ui.theme.LocalLivoraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    playerState: PlayerUiState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenYouTubePlayer: (DiscoveryItem) -> Unit,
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
            placeholder = { Text("Search songs, artists, albums, playlists") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = "Search")
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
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
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("search_tab_${tab.name.lowercase()}")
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
                            Text("Recent Searches", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { viewModel.clearSearchHistory() }) {
                                Text("Clear all")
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
                            Text(past, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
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
                            Text("Trending Songs", style = MaterialTheme.typography.titleMedium)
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

                if (state.trendingItems.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.TrendingUp, null, tint = glass.silverAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Trending Discovery", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    items(state.trendingItems, key = { "trend_${it.id}_${it.title}" }) { item ->
                        DiscoveryListItem(
                            item = item,
                            onClick = {
                                if (!item.videoId.isNullOrBlank()) onOpenYouTubePlayer(item)
                                else if (item.browseId != null) viewModel.browseItem(item)
                            },
                            onOpenOfficialYouTube = { onOpenYouTubePlayer(item) }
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
                if (state.streamMatches.isNotEmpty()) {
                    item {
                        Text(
                            text = "Playable Streams",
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
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }

                item {
                    Text(
                        text = "YouTube Music Discovery",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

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
                } else if (state.errorMessage != null) {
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
                } else if (state.results.isEmpty() && state.localMatches.isEmpty() && state.streamMatches.isEmpty()) {
                    item {
                        LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("No matches found", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Try a different keyword, artist name, or switch category tab.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.mutedText
                                )
                            }
                        }
                    }
                } else {
                    items(state.results, key = { "yt_${it.id}_${it.title}" }) { item ->
                        DiscoveryListItem(
                            item = item,
                            onClick = {
                                if (!item.videoId.isNullOrBlank()) onOpenYouTubePlayer(item)
                                else if (item.browseId != null) viewModel.browseItem(item)
                            },
                            onOpenOfficialYouTube = { onOpenYouTubePlayer(item) }
                        )
                    }

                    if (state.continuationToken != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                } else {
                                    OutlinedButton(
                                        onClick = { viewModel.loadMore() },
                                        modifier = Modifier.testTag("search_load_more")
                                    ) {
                                        Text("Load More Results")
                                    }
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
                Text(
                    text = state.browsedDetailTitle.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall
                )
                if (state.isBrowsingDetail) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.browsedDetailSections.forEach { sec ->
                            item { Text(sec.title, style = MaterialTheme.typography.titleMedium) }
                            items(sec.items, key = { "${sec.title}_${it.id}_${it.title}" }) { item ->
                                DiscoveryListItem(
                                    item = item,
                                    onClick = {
                                        if (!item.videoId.isNullOrBlank()) {
                                            viewModel.closeBrowseDetail()
                                            onOpenYouTubePlayer(item)
                                        } else if (item.browseId != null) {
                                            viewModel.browseItem(item)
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
