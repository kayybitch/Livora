package com.example.network.catalog

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.SearchContentType
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface ItunesCatalogApi {

    @GET("search")
    suspend fun searchCatalog(
        @Query("term") term: String,
        @Query("country") country: String = "ID",
        @Query("media") media: String = "music",
        @Query("entity") entity: String = "song",
        @Query("limit") limit: Int = 25
    ): Response<ResponseBody>

    @GET("lookup")
    suspend fun lookupById(
        @Query("id") id: String,
        @Query("country") country: String = "ID",
        @Query("entity") entity: String = "song",
        @Query("limit") limit: Int = 30
    ): Response<ResponseBody>

    @GET("id/rss/topsongs/limit=25/json")
    suspend fun getIndonesiaTopSongs(): Response<ResponseBody>
}

object ItunesCatalogParser {

    fun upscaleArtwork(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return url
            .replace("100x100bb", "600x600bb")
            .replace("170x170bb", "600x600bb")
            .replace("60x60bb", "600x600bb")
    }

    fun parseSongs(rawJson: String, favoriteIds: Set<String> = emptySet()): List<Track> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()
        val tracks = mutableListOf<Track>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val wrapperType = item.optString("wrapperType")
            if (wrapperType.isNotBlank() && wrapperType != "track") continue
            val trackIdRaw = item.optLong("trackId", 0L)
            if (trackIdRaw <= 0L) continue
            val title = item.optString("trackName").takeIf { it.isNotBlank() } ?: continue
            val artist = item.optString("artistName").takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = item.optString("collectionName").takeIf { it.isNotBlank() } ?: "Single"
            val previewUrl = item.optString("previewUrl").takeIf { it.isNotBlank() } ?: continue
            val fullMs = item.optLong("trackTimeMillis", 0L).coerceAtLeast(0L)
            val artwork = upscaleArtwork(
                item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                    ?: item.optString("artworkUrl60").takeIf { it.isNotBlank() }
            )
            val id = "itunes_$trackIdRaw"
            tracks.add(
                Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = 30_000L,
                    uri = previewUrl,
                    artworkUri = artwork,
                    folderName = "Catalog",
                    mimeType = "audio/mp4",
                    source = TrackSource.STREAM_CATALOG,
                    externalId = trackIdRaw.toString(),
                    isFavorite = favoriteIds.contains(id),
                    isPreview = true,
                    fullDurationMs = fullMs
                )
            )
        }
        return tracks
    }

    fun parseTopRssSongs(rawJson: String, favoriteIds: Set<String> = emptySet()): List<Track> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val feed = root.optJSONObject("feed") ?: return emptyList()
        val entries = feed.optJSONArray("entry") ?: return emptyList()
        val tracks = mutableListOf<Track>()
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val rawId = entry.optJSONObject("id")
                ?.optJSONObject("attributes")
                ?.optString("im:id")
                ?.takeIf { it.isNotBlank() } ?: continue
            val title = entry.optJSONObject("im:name")?.optString("label")?.takeIf { it.isNotBlank() } ?: continue
            val artist = entry.optJSONObject("im:artist")?.optString("label")?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = entry.optJSONObject("im:collection")
                ?.optJSONObject("im:name")
                ?.optString("label")
                ?.takeIf { it.isNotBlank() } ?: "Top Charts Indonesia"

            val artwork = extractRssArtwork(entry.optJSONArray("im:image"))
            val audioInfo = extractRssEnclosure(entry.opt("link"))
            val previewUrl = audioInfo.first ?: continue
            val previewDurMs = audioInfo.second.takeIf { it in 10_000L..45_000L } ?: 30_000L

            val id = "itunes_$rawId"
            tracks.add(
                Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = previewDurMs,
                    uri = previewUrl,
                    artworkUri = artwork,
                    folderName = "Indonesia Top",
                    mimeType = "audio/mp4",
                    source = TrackSource.STREAM_CATALOG,
                    externalId = rawId,
                    isFavorite = favoriteIds.contains(id),
                    isPreview = true,
                    fullDurationMs = 0L
                )
            )
        }
        return tracks
    }

    fun parseArtists(rawJson: String): List<DiscoveryItem> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()
        val artists = mutableListOf<DiscoveryItem>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val artistId = item.optLong("artistId", 0L)
            if (artistId <= 0L) continue
            val name = item.optString("artistName").takeIf { it.isNotBlank() } ?: continue
            val genre = item.optString("primaryGenreName").takeIf { it.isNotBlank() } ?: "Music Artist"
            artists.add(
                DiscoveryItem(
                    id = "itunes_artist_$artistId",
                    title = name,
                    subtitle = genre,
                    contentType = SearchContentType.ARTIST,
                    browseId = artistId.toString()
                )
            )
        }
        return artists.distinctBy { it.id }
    }

    fun parseAlbums(rawJson: String): List<DiscoveryItem> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()
        val albums = mutableListOf<DiscoveryItem>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val collectionId = item.optLong("collectionId", 0L)
            if (collectionId <= 0L) continue
            val title = item.optString("collectionName").takeIf { it.isNotBlank() } ?: continue
            val artist = item.optString("artistName").takeIf { it.isNotBlank() } ?: "Album"
            val artwork = upscaleArtwork(item.optString("artworkUrl100").takeIf { it.isNotBlank() })
            albums.add(
                DiscoveryItem(
                    id = "itunes_album_$collectionId",
                    title = title,
                    subtitle = artist,
                    thumbnailUrl = artwork,
                    contentType = SearchContentType.ALBUM,
                    browseId = collectionId.toString()
                )
            )
        }
        return albums.distinctBy { it.id }
    }

    private fun extractRssArtwork(images: JSONArray?): String? {
        if (images == null || images.length() == 0) return null
        val last = images.optJSONObject(images.length() - 1)?.optString("label")
        return upscaleArtwork(last)
    }

    private fun extractRssEnclosure(linkNode: Any?): Pair<String?, Long> {
        val links = when (linkNode) {
            is JSONArray -> (0 until linkNode.length()).mapNotNull { linkNode.optJSONObject(it) }
            is JSONObject -> listOf(linkNode)
            else -> emptyList()
        }
        for (link in links) {
            val attrs = link.optJSONObject("attributes") ?: continue
            if (attrs.optString("rel") == "enclosure") {
                val href = attrs.optString("href").takeIf { it.isNotBlank() }
                val durMs = link.optJSONObject("im:duration")?.optString("label")?.toLongOrNull() ?: 30_000L
                return href to durMs
            }
        }
        return null to 30_000L
    }
}
