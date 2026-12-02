package com.example.presentation.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.domain.model.PlayerUiState
import com.example.domain.model.Track
import com.example.presentation.profile.ProfileScreen
import com.example.presentation.profile.ProfileViewModel
import com.example.ui.theme.LocalLivoraColors

enum class LibraryHubSection {
    LIBRARY,
    PROFILE
}

@Composable
fun LibraryProfileScreen(
    libraryViewModel: LibraryViewModel,
    profileViewModel: ProfileViewModel,
    playerState: PlayerUiState,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenEqualizer: () -> Unit,
    contentBottomPadding: Dp
) {
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current
    var activeSection by rememberSaveable { mutableStateOf(LibraryHubSection.LIBRARY) }

    BackHandler(enabled = activeSection == LibraryHubSection.PROFILE) {
        activeSection = LibraryHubSection.LIBRARY
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_profile_hub")
    ) {
        // Unified Liquid Glass Hub Header (User Identity + Library/Profile Switcher)
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(22.dp),
            elevated = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            activeSection = if (activeSection == LibraryHubSection.LIBRARY) {
                                LibraryHubSection.PROFILE
                            } else {
                                LibraryHubSection.LIBRARY
                            }
                        }
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "User profile",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = profileState.settings.userName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profileState.localTracksCount} tracks · ${profileState.playlistsCount} playlists",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.glassFill)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HubSegmentChip(
                        label = stringResource(R.string.nav_library),
                        icon = Icons.Rounded.LibraryMusic,
                        selected = activeSection == LibraryHubSection.LIBRARY,
                        testTag = "hub_tab_library",
                        onClick = { activeSection = LibraryHubSection.LIBRARY }
                    )
                    HubSegmentChip(
                        label = stringResource(R.string.nav_profile),
                        icon = Icons.Rounded.Person,
                        selected = activeSection == LibraryHubSection.PROFILE,
                        testTag = "hub_tab_profile",
                        onClick = { activeSection = LibraryHubSection.PROFILE }
                    )
                }
            }
        }

        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = "library_profile_switch"
        ) { section ->
            when (section) {
                LibraryHubSection.LIBRARY -> {
                    LibraryScreen(
                        viewModel = libraryViewModel,
                        playerState = playerState,
                        onPlayQueue = onPlayQueue,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = onAddToPlaylist,
                        onOpenPlaylist = onOpenPlaylist,
                        onCreatePlaylist = onCreatePlaylist,
                        contentBottomPadding = contentBottomPadding
                    )
                }

                LibraryHubSection.PROFILE -> {
                    ProfileScreen(
                        viewModel = profileViewModel,
                        onOpenEqualizer = onOpenEqualizer,
                        contentBottomPadding = contentBottomPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun HubSegmentChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalLivoraColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.24f else 0.16f)
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onSurface else glass.mutedText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else glass.mutedText,
                maxLines = 1
            )
        }
    }
}
