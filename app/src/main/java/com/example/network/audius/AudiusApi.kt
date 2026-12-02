package com.example.network.audius

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.SearchContentType
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AudiusApi {
    @GET("tracks/trending")
    suspend fun getTrendingTracks(
        @Query("time") time: String = "week",
        @Query("genre") genre: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("tracks/search")
    suspend fun searchTracks(
        @Query("query") query: String,
        @Query("limit") limit: Int = 25,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("playlists/trending")
    suspend fun getTrendingPlaylists(
        @Query("time") time: String = "week",
        @Query("limit") limit: Int = 12,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("playlists/{playlistId}/tracks")
    suspend fun getPlaylistTracks(
        @Path("playlistId") playlistId: String,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("playlists/search")
    suspend fun searchPlaylists(
        @Query("query") query: String,
        @Query("limit") limit: Int = 15,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("users/search")
    suspend fun searchArtists(
        @Query("query") query: String,
        @Query("limit") limit: Int = 15,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>

    @GET("users/{userId}/tracks")
    suspend fun getArtistTracks(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 25,
        @Query("app_name") appName: String = "LIVORA"
    ): Response<ResponseBody>
}

object AudiusParser {

    fun parseDiscoveryHosts(rawJson: String): List<String> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val hosts = mutableListOf<String>()
        for (i in 0 until data.length()) {
            val host = data.optString(i).trim().trimEnd('/')
            if (host.startsWith("https://")) {
                hosts.add(host)
            }
        }
        return hosts.distinct()
    }

    fun streamUrlForTrack(trackId: String, hostBaseUrl: String = "https://api.audius.co"): String {
        val cleanHost = hostBaseUrl.trim().trimEnd('/').removeSuffix("/v1")
        return "$cleanHost/v1/tracks/$trackId/stream?app_name=LIVORA"
    }

    fun parseTracks(
        rawJson: String,
        favoriteIds: Set<String> = emptySet(),
        hostBaseUrl: String = "https://api.audius.co"
    ): List<Track> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val tracks = mutableListOf<Track>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            if (!item.optBoolean("is_streamable", true)) continue
            if (!item.isNull("stream_conditions")) continue

            val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
            val user = item.optJSONObject("user")
            val artist = user?.optString("name")?.takeIf { it.isNotBlank() } ?: "Independent Artist"
            val durationSec = item.optLong("duration", 0L)
            val genre = item.optString("genre").takeIf { it.isNotBlank() } ?: "Audius Stream"
            val artwork = extractArtwork(item.optJSONObject("artwork"))
                ?: extractArtwork(user?.optJSONObject("profile_picture"))

            val trackId = "audius_$id"
            tracks.add(
                Track(
                    id = trackId,
                    title = title,
                    artist = artist,
                    album = genre,
                    durationMs = durationSec * 1000L,
                    uri = streamUrlForTrack(id, hostBaseUrl),
                    artworkUri = artwork,
                    folderName = "Streaming",
                    source = TrackSource.STREAM_AUDIUS,
                    externalId = id,
                    isFavorite = favoriteIds.contains(trackId)
                )
            )
        }
        return tracks
    }

    fun parseTrendingPlaylists(rawJson: String): List<DiscoveryItem> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<DiscoveryItem>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            val name = item.optString("playlist_name").takeIf { it.isNotBlank() } ?: continue
            val userName = item.optJSONObject("user")?.optString("name")?.takeIf { it.isNotBlank() } ?: "Curated"
            val artwork = extractArtwork(item.optJSONObject("artwork"))
            val isAlbum = item.optBoolean("is_album", false)
            out.add(
                DiscoveryItem(
                    id = "audius_pl_$id",
                    title = name,
                    subtitle = userName,
                    thumbnailUrl = artwork,
                    contentType = if (isAlbum) SearchContentType.ALBUM else SearchContentType.PLAYLIST,
                    playlistId = id
                )
            )
        }
        return out
    }

    fun parseArtists(rawJson: String): List<DiscoveryItem> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<DiscoveryItem>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
            val handle = item.optString("handle").takeIf { it.isNotBlank() } ?: ""
            val trackCount = item.optInt("track_count", 0)
            val thumb = extractArtwork(item.optJSONObject("profile_picture"))
            out.add(
                DiscoveryItem(
                    id = "audius_artist_$id",
                    title = name,
                    subtitle = if (trackCount > 0) "@$handle · $trackCount tracks" else "@$handle",
                    thumbnailUrl = thumb,
                    contentType = SearchContentType.ARTIST,
                    browseId = id
                )
            )
        }
        return out
    }

    private fun extractArtwork(obj: JSONObject?): String? {
        if (obj == null) return null
        return obj.optString("480x480").takeIf { it.isNotBlank() }
            ?: obj.optString("1000x1000").takeIf { it.isNotBlank() }
            ?: obj.optString("150x150").takeIf { it.isNotBlank() }
    }
}
