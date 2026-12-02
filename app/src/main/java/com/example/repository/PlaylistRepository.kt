package com.example.repository

import com.example.database.dao.PlaylistDao
import com.example.database.entity.PlaylistEntity
import com.example.database.entity.PlaylistTrackEntity
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlaylistRepository(private val playlistDao: PlaylistDao) {

    fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylistsWithCount().map { rows ->
            rows.map {
                Playlist(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    coverUri = it.coverUri,
                    trackCount = it.trackCount,
                    updatedAt = it.updatedAt
                )
            }
        }

    fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        playlistDao.observePlaylist(playlistId).map { entity ->
            entity?.let {
                Playlist(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    coverUri = it.coverUri,
                    updatedAt = it.updatedAt
                )
            }
        }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observePlaylistTracks(playlistId).map { list ->
            list.mapNotNull {
                if (it.trackId.startsWith("itunes_") || it.uri.contains("mzstatic.com")) {
                    return@mapNotNull null
                }
                val source = when {
                    it.trackId.startsWith("open_") || it.uri.startsWith("livora://resolve/") -> TrackSource.STREAM_PIPED
                    it.trackId.startsWith("archive_") || it.uri.contains("archive.org") -> TrackSource.STREAM_ARCHIVE
                    it.uri.startsWith("http") -> TrackSource.STREAM_AUDIUS
                    else -> TrackSource.LOCAL
                }
                val externalId = if (source == TrackSource.STREAM_PIPED) {
                    it.uri.removePrefix("livora://resolve/").takeIf { v -> it.uri.startsWith("livora://resolve/") && v.isNotBlank() }
                        ?: it.trackId.removePrefix("open_").takeIf { v -> it.trackId.startsWith("open_") && v.isNotBlank() }
                } else null
                Track(
                    id = it.trackId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    durationMs = it.durationMs,
                    uri = it.uri,
                    artworkUri = it.artworkUri,
                    source = source,
                    externalId = externalId
                )
            }
        }

    suspend fun createPlaylist(name: String, description: String, coverUri: String?): Long {
        val now = System.currentTimeMillis()
        return playlistDao.insertPlaylist(
            PlaylistEntity(
                name = name.trim(),
                description = description.trim(),
                coverUri = coverUri,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updatePlaylist(playlistId: Long, name: String, description: String, coverUri: String?) {
        playlistDao.updatePlaylistDetails(
            playlistId = playlistId,
            name = name.trim(),
            description = description.trim(),
            coverUri = coverUri
        )
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        val nextPos = playlistDao.getMaxPosition(playlistId) + 1
        val stableUri = if (track.source == TrackSource.STREAM_PIPED && !track.externalId.isNullOrBlank()) {
            "livora://resolve/${track.externalId}"
        } else track.uri
        playlistDao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                uri = stableUri,
                artworkUri = track.artworkUri,
                position = nextPos
            )
        )
        playlistDao.touchPlaylist(playlistId)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
        val remaining = playlistDao.getPlaylistTracksOnce(playlistId)
        playlistDao.reorderTracks(playlistId, remaining.map { it.trackId })
    }

    suspend fun moveTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val current = playlistDao.getPlaylistTracksOnce(playlistId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        playlistDao.reorderTracks(playlistId, current.map { it.trackId })
    }
}
