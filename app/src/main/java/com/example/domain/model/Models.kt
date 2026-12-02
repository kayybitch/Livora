package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class TrackSource {
    LOCAL,
    STREAM_AUDIUS,
    STREAM_ARCHIVE,
    STREAM_PIPED,
    STREAM_CATALOG,
    YOUTUBE_METADATA;

    val isPlayableInApp: Boolean
        get() = this == LOCAL || this == STREAM_AUDIUS || this == STREAM_ARCHIVE || this == STREAM_PIPED
}

enum class SearchContentType {
    SONG,
    ARTIST,
    ALBUM,
    PLAYLIST
}

enum class SearchTab(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists")
}

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    RECENT("Recent"),
    PLAYLISTS("Playlists")
}

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String? = null,
    val folderName: String = "",
    val dateAddedSec: Long = 0L,
    val mimeType: String = "audio/mpeg",
    val bitrateKbps: Int = 0,
    val source: TrackSource = TrackSource.LOCAL,
    val externalId: String? = null,
    val isFavorite: Boolean = false,
    val isPreview: Boolean = false,
    val fullDurationMs: Long = 0L
)

@Immutable
data class AlbumGroup(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val trackCount: Int,
    val tracks: List<Track>
)

@Immutable
data class ArtistGroup(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artworkUri: String?,
    val tracks: List<Track>
)

@Immutable
data class FolderGroup(
    val name: String,
    val trackCount: Int,
    val tracks: List<Track>
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val description: String,
    val coverUri: String? = null,
    val trackCount: Int = 0,
    val updatedAt: Long = 0L
)

@Immutable
data class DiscoveryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val album: String? = null,
    val durationText: String? = null,
    val thumbnailUrl: String? = null,
    val contentType: SearchContentType,
    val browseId: String? = null,
    val videoId: String? = null,
    val playlistId: String? = null
)

@Immutable
data class HomeSection(
    val title: String,
    val items: List<DiscoveryItem>
)

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

@Immutable
data class LyricsState(
    val trackId: String? = null,
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val isPreviewAudio: Boolean = false,
    val sourceLabel: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class EqualizerBandState(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

@Immutable
data class AudioEngineState(
    val isSupported: Boolean = false,
    val isEqualizerEnabled: Boolean = false,
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
    val bands: List<EqualizerBandState> = emptyList(),
    val isBassBoostSupported: Boolean = false,
    val bassBoostStrength: Int = 0,
    val isVirtualizerSupported: Boolean = false,
    val virtualizerStrength: Int = 0,
    val audioSessionId: Int = 0
)

@Immutable
data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val isConnected: Boolean = false,
    val isResolvingStream: Boolean = false,
    val playbackError: String? = null,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAfterCurrentTrack: Boolean = false
)

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val userName: String = "Music Listener",
    val userTagline: String = "Hi-Res Audio Enthusiast",
    val lyricsFontSizeSp: Float = 22f,
    val gaplessPlayback: Boolean = true,
    val pauseOnAudioFocusLoss: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val innerTubeEnabled: Boolean = true,
    val customBackendUrl: String = ""
)
