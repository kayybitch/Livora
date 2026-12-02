package com.example.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.MediaStoreAudioSource
import com.example.database.dao.FavoriteDao
import com.example.database.dao.HistoryDao
import com.example.database.dao.ImportedTrackDao
import com.example.database.entity.FavoriteEntity
import com.example.database.entity.ImportedTrackEntity
import com.example.database.entity.PlayHistoryEntity
import com.example.domain.model.AlbumGroup
import com.example.domain.model.ArtistGroup
import com.example.domain.model.FolderGroup
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MusicRepository(
    private val context: Context,
    private val mediaStoreSource: MediaStoreAudioSource,
    private val favoriteDao: FavoriteDao,
    private val historyDao: HistoryDao,
    private val importedTrackDao: ImportedTrackDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val mediaStoreTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _hasAudioPermission = MutableStateFlow(mediaStoreSource.hasAudioPermission())
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission

    init {
        scope.launch {
            mediaStoreSource.observeMediaStoreChanges().collect {
                refreshLocalLibrary()
            }
        }
    }

    suspend fun refreshLocalLibrary() {
        val granted = mediaStoreSource.hasAudioPermission()
        _hasAudioPermission.value = granted
        mediaStoreTracks.value = if (granted) mediaStoreSource.queryLocalTracks() else emptyList()
    }

    val favoriteIds: Flow<Set<String>> = favoriteDao.observeFavoriteIds().map { it.toSet() }

    val allTracks: StateFlow<List<Track>> = combine(
        mediaStoreTracks,
        importedTrackDao.observeImportedTracks(),
        favoriteIds
    ) { storeTracks, importedEntities, favIds ->
        val imported = importedEntities.map { it.toTrack(favIds.contains(it.trackId)) }
        val merged = (storeTracks + imported).distinctBy { it.uri }
        merged.map { it.copy(isFavorite = favIds.contains(it.id)) }
            .sortedByDescending { it.dateAddedSec }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val albums: Flow<List<AlbumGroup>> = allTracks.map { tracks ->
        tracks.groupBy { "${it.album}__${it.artist}" }
            .map { (key, list) ->
                val first = list.first()
                AlbumGroup(
                    id = key,
                    title = first.album,
                    artist = first.artist,
                    artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                    trackCount = list.size,
                    tracks = list
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val artists: Flow<List<ArtistGroup>> = allTracks.map { tracks ->
        tracks.groupBy { it.artist }
            .map { (artistName, list) ->
                ArtistGroup(
                    name = artistName,
                    trackCount = list.size,
                    albumCount = list.map { it.album }.distinct().size,
                    artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                    tracks = list
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val folders: Flow<List<FolderGroup>> = allTracks.map { tracks ->
        tracks.groupBy { it.folderName.ifBlank { "Music" } }
            .map { (folder, list) ->
                FolderGroup(
                    name = folder,
                    trackCount = list.size,
                    tracks = list
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val favorites: Flow<List<Track>> = favoriteDao.observeFavorites().map { list ->
        list.mapNotNull {
            val src = runCatching { TrackSource.valueOf(it.source) }.getOrDefault(TrackSource.LOCAL)
            if (!src.isPlayableInApp || it.trackId.startsWith("itunes_") || it.uri.contains("mzstatic.com")) {
                return@mapNotNull null
            }
            Track(
                id = it.trackId,
                title = it.title,
                artist = it.artist,
                album = it.album,
                durationMs = it.durationMs,
                uri = it.uri,
                artworkUri = it.artworkUri,
                source = src,
                externalId = it.externalId,
                isFavorite = true
            )
        }
    }

    val recentlyPlayed: Flow<List<Track>> = combine(
        historyDao.observePlayHistory(30),
        favoriteIds
    ) { history, favIds ->
        history.mapNotNull {
            val src = runCatching { TrackSource.valueOf(it.source) }.getOrDefault(TrackSource.LOCAL)
            if (!src.isPlayableInApp || it.trackId.startsWith("itunes_") || it.uri.contains("mzstatic.com")) {
                return@mapNotNull null
            }
            Track(
                id = it.trackId,
                title = it.title,
                artist = it.artist,
                album = it.album,
                durationMs = it.durationMs,
                uri = it.uri,
                artworkUri = it.artworkUri,
                source = src,
                externalId = it.externalId,
                isFavorite = favIds.contains(it.trackId)
            )
        }
    }

    val mostPlayed: Flow<List<Track>> = combine(
        historyDao.observeMostPlayed(20),
        favoriteIds
    ) { history, favIds ->
        history.mapNotNull {
            val src = runCatching { TrackSource.valueOf(it.source) }.getOrDefault(TrackSource.LOCAL)
            if (!src.isPlayableInApp || it.trackId.startsWith("itunes_") || it.uri.contains("mzstatic.com")) {
                return@mapNotNull null
            }
            Track(
                id = it.trackId,
                title = it.title,
                artist = it.artist,
                album = it.album,
                durationMs = it.durationMs,
                uri = it.uri,
                artworkUri = it.artworkUri,
                source = src,
                externalId = it.externalId,
                isFavorite = favIds.contains(it.trackId)
            )
        }
    }

    suspend fun importAudioUri(uri: Uri): Track? {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val track = mediaStoreSource.extractMetadataFromUri(uri) ?: return null
        importedTrackDao.insertImportedTrack(
            ImportedTrackEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                uri = track.uri,
                artworkUri = track.artworkUri,
                folderName = track.folderName,
                dateAddedSec = track.dateAddedSec,
                mimeType = track.mimeType
            )
        )
        return track
    }

    suspend fun toggleFavorite(track: Track) {
        if (favoriteDao.isFavorite(track.id)) {
            favoriteDao.removeFavorite(track.id)
        } else {
            val stableUri = if (track.source == TrackSource.STREAM_PIPED && !track.externalId.isNullOrBlank()) {
                "livora://resolve/${track.externalId}"
            } else track.uri
            favoriteDao.addFavorite(
                FavoriteEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationMs = track.durationMs,
                    uri = stableUri,
                    artworkUri = track.artworkUri,
                    source = track.source.name,
                    externalId = track.externalId
                )
            )
        }
    }

    suspend fun recordPlayback(track: Track) {
        val existing = historyDao.getHistoryEntry(track.id)
        val stableUri = if (track.source == TrackSource.STREAM_PIPED && !track.externalId.isNullOrBlank()) {
            "livora://resolve/${track.externalId}"
        } else track.uri
        historyDao.upsertPlayHistory(
            PlayHistoryEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                uri = stableUri,
                artworkUri = track.artworkUri,
                source = track.source.name,
                externalId = track.externalId,
                playedAt = System.currentTimeMillis(),
                playCount = (existing?.playCount ?: 0) + 1
            )
        )
    }

    suspend fun clearPlayHistory() {
        historyDao.clearPlayHistory()
    }

    private fun ImportedTrackEntity.toTrack(isFav: Boolean) = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        uri = uri,
        artworkUri = artworkUri,
        folderName = folderName,
        dateAddedSec = dateAddedSec,
        mimeType = mimeType,
        source = TrackSource.LOCAL,
        isFavorite = isFav
    )
}
