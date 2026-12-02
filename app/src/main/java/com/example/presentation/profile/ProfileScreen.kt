package com.example.presentation.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.components.PrivacyPolicySheet
import com.example.domain.model.ThemeMode
import com.example.ui.theme.LocalLivoraColors
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenEqualizer: () -> Unit,
    contentBottomPadding: Dp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    var showEditProfile by remember { mutableStateOf(false) }
    var showBackendUrlDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = contentBottomPadding + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // User Profile Card
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "User profile",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.settings.userName,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = state.settings.userTagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.mutedText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.open_access_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.silverAccent
                            )
                        }
                        IconButton(onClick = { showEditProfile = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                        }
                    }

                    HorizontalDivider(color = glass.glassBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge(label = "Songs", value = state.localTracksCount.toString())
                        StatBadge(label = "Favorites", value = state.favoritesCount.toString())
                        StatBadge(label = "Playlists", value = state.playlistsCount.toString())
                    }
                }
            }
        }

        // Theme Settings
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Brightness4, contentDescription = null, tint = glass.silverAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Theme Settings", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to "Dark Mode",
                            ThemeMode.LIGHT to "Light Mode",
                            ThemeMode.SYSTEM to "System"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = state.settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Audio & Playback Settings
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = glass.silverAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Audio & Playback Settings", style = MaterialTheme.typography.titleMedium)
                    }

                    OutlinedButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_open_eq_button")
                    ) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Equalizer, Bass Boost & Virtualizer")
                    }

                    SettingToggleRow(
                        title = "Gapless Playback",
                        subtitle = "Seamless transitions between consecutive local tracks",
                        checked = state.settings.gaplessPlayback,
                        onCheckedChange = { viewModel.setGaplessPlayback(it) }
                    )

                    SettingToggleRow(
                        title = "Pause on Audio Focus Loss",
                        subtitle = "Automatically pause when calls or another media app starts",
                        checked = state.settings.pauseOnAudioFocusLoss,
                        onCheckedChange = { viewModel.setPauseOnAudioFocusLoss(it) }
                    )

                    HorizontalDivider(color = glass.glassBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Smooth Track Transition (Crossfade)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Gradually fade volume on track transitions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.mutedText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 2, 4, 6, 8).forEach { sec ->
                                FilterChip(
                                    selected = state.settings.crossfadeSeconds == sec,
                                    onClick = { viewModel.setCrossfadeSeconds(sec) },
                                    label = { Text(if (sec == 0) "Off" else "${sec}s") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Experimental InnerTube Provider Settings
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SettingsEthernet, contentDescription = null, tint = glass.silverAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Discovery Provider", style = MaterialTheme.typography.titleMedium)
                    }

                    SettingToggleRow(
                        title = "InnerTube Metadata Provider (Experimental)",
                        subtitle = "Can be disabled or pointed to an official/custom backend provider",
                        checked = state.settings.innerTubeEnabled,
                        onCheckedChange = { viewModel.setInnerTubeEnabled(it) }
                    )

                    OutlinedButton(
                        onClick = { showBackendUrlDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (state.settings.customBackendUrl.isBlank()) "Configure Custom Provider URL (Optional)"
                            else "Provider URL: ${state.settings.customBackendUrl}"
                        )
                    }
                }
            }
        }

        // Storage Settings
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = glass.silverAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Storage & History", style = MaterialTheme.typography.titleMedium)
                    }
                    val cacheMb = String.format(Locale.US, "%.1f", state.cacheSizeBytes / (1024.0 * 1024.0))
                    Text(
                        text = "${state.favoritesCount} favorites, ${state.playlistsCount} playlists, and $cacheMb MB stream cache stored locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.refreshLocalScan() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh Cache")
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearAudioCache() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Cache")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            onClick = { viewModel.clearPlayHistory() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Play History")
                        }
                        TextButton(
                            onClick = { viewModel.clearSearchHistory() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Searches")
                        }
                    }
                }
            }
        }

        // About LIVORA
        item {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_livora_mark_1796187230396),
                            contentDescription = "LIVORA emblem",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("LIVORA", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.silverAccent
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = glass.mutedText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.mutedText
                        )
                    }
                    Text(
                        text = "Built with Jetpack Compose, Liquid Glass UI, Media3 ExoPlayer with offline LRU stream cache, MediaSession foreground service, Room persistence, and Android AudioEffect DSP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText
                    )
                    OutlinedButton(
                        onClick = { showPrivacyPolicy = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_privacy_policy_button")
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy Policy & App Terms")
                    }
                }
            }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicySheet(onDismiss = { showPrivacyPolicy = false })
    }

    if (showEditProfile) {
        var nameInput by remember { mutableStateOf(state.settings.userName) }
        var taglineInput by remember { mutableStateOf(state.settings.userTagline) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = taglineInput,
                        onValueChange = { taglineInput = it },
                        label = { Text("Listening Tagline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateUserProfile(nameInput, taglineInput)
                        showEditProfile = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text("Cancel") }
            }
        )
    }

    if (showBackendUrlDialog) {
        var urlInput by remember { mutableStateOf(state.settings.customBackendUrl) }
        AlertDialog(
            onDismissRequest = { showBackendUrlDialog = false },
            title = { Text("Custom Discovery Provider URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Leave blank to use the direct experimental InnerTube metadata endpoint, or enter your Express.js provider proxy URL (e.g. http://10.0.2.2:3000/api/music/).",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setCustomBackendUrl(urlInput)
                        showBackendUrlDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBackendUrlDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    val glass = LocalLivoraColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.headlineSmall)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val glass = LocalLivoraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
