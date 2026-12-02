package com.example.network.openmusic

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.SearchContentType
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

interface OpenMusicApi {
    @GET
    suspend fun getJson(@Url url: String): Response<ResponseBody>

    @POST
    suspend fun postPlayerJson(
        @Url url: String,
        @Body body: RequestBody,
        @Header("User-Agent") userAgent: String,
        @Header("X-YouTube-Client-Name") clientNameId: String,
        @Header("X-YouTube-Client-Version") clientVersion: String,
        @Header("Content-Type") contentType: String = "application/json"
    ): Response<ResponseBody>
}

data class StreamCandidate(
    val url: String,
    val durationMs: Long,
    val score: Int,
    val provider: String
)

object OpenMusicUtils {

    const val RESOLVE_URI_PREFIX = "livora://resolve/"

    fun resolveUriForVideoId(videoId: String): String = "$RESOLVE_URI_PREFIX$videoId"

    fun extractVideoIdFromResolveUri(uri: String): String? {
        return if (uri.startsWith(RESOLVE_URI_PREFIX)) {
            uri.removePrefix(RESOLVE_URI_PREFIX).trim().takeIf { it.isNotBlank() }
        } else null
    }

    fun extractVideoIdFromUrl(url: String): String? {
        val clean = url.trim()
        if (clean.isBlank()) return null
        val vParam = Regex("[?&]v=([a-zA-Z0-9_-]{6,})").find(clean)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val pathTail = clean.substringBefore('?').substringAfterLast('/')
        if (pathTail.matches(Regex("[a-zA-Z0-9_-]{11}"))) return pathTail
        return null
    }

    fun parseDurationTextMs(durationText: String?): Long {
        val clean = durationText?.trim().orEmpty()
        if (clean.isBlank()) return 0L
        val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }

    fun scoreAudioFormat(mimeType: String, bitrate: Int, itag: String = "", isProgressive: Boolean = false): Int {
        val mime = mimeType.lowercase()
        var score = 0
        score += when {
            isProgressive -> 30
            mime.contains("mp4") || mime.contains("m4a") || itag == "140" || itag == "139" -> 220
            mime.contains("webm") || mime.contains("opus") || itag == "251" || itag == "250" -> 150
            else -> 60
        }
        score += when {
            bitrate in 96_000..192_000 -> 80
            bitrate in 48_000..95_999 -> 50
            bitrate > 192_000 -> 65
            else -> 20
        }
        return score
    }

    fun discoveryItemToTrack(
        item: DiscoveryItem,
        favoriteIds: Set<String> = emptySet()
    ): Track? {
        if (item.contentType != SearchContentType.SONG) return null
        val videoId = item.videoId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val parsedDurMs = parseDurationTextMs(item.durationText)
        if (parsedDurMs in 1L..44_999L) return null
        val trackId = "open_$videoId"
        return Track(
            id = trackId,
            title = item.title,
            artist = item.subtitle.ifBlank { "Artist" },
            album = item.album?.takeIf { it.isNotBlank() } ?: "Streaming Catalog",
            durationMs = parsedDurMs,
            uri = resolveUriForVideoId(videoId),
            artworkUri = item.thumbnailUrl,
            folderName = "Streaming",
            source = TrackSource.STREAM_PIPED,
            externalId = videoId,
            isFavorite = favoriteIds.contains(trackId),
            isPreview = false,
            fullDurationMs = parsedDurMs
        )
    }
}

object InnerTubeStreamParser {

    fun parseCandidates(rawJson: String, provider: String): List<StreamCandidate> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val playabilityStatus = root.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        val streamingData = root.optJSONObject("streamingData") ?: return emptyList()
        if (playabilityStatus.isNotBlank() && playabilityStatus != "OK") {
            return emptyList()
        }

        val lengthSec = root.optJSONObject("videoDetails")
            ?.optString("lengthSeconds")
            ?.toLongOrNull()
            ?: 0L
        val durationMs = if (lengthSec > 0L) lengthSec * 1000L else 0L

        val candidates = mutableListOf<StreamCandidate>()

        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType").lowercase()
                if (!mime.startsWith("audio/")) continue
                val url = fmt.optString("url").trim()
                if (!url.startsWith("http")) continue
                val bitrate = fmt.optInt("bitrate", fmt.optInt("averageBitrate", 0))
                val itag = fmt.optInt("itag", 0).toString()
                val approxDurMs = fmt.optString("approxDurationMs").toLongOrNull() ?: durationMs
                val score = OpenMusicUtils.scoreAudioFormat(mime, bitrate, itag, isProgressive = false) + 25
                candidates.add(StreamCandidate(url, approxDurMs, score, provider))
            }
        }

        val formats = streamingData.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val fmt = formats.optJSONObject(i) ?: continue
                val url = fmt.optString("url").trim()
                if (!url.startsWith("http")) continue
                val mime = fmt.optString("mimeType").lowercase()
                val bitrate = fmt.optInt("bitrate", 0)
                val itag = fmt.optInt("itag", 0).toString()
                val approxDurMs = fmt.optString("approxDurationMs").toLongOrNull() ?: durationMs
                val score = OpenMusicUtils.scoreAudioFormat(mime, bitrate, itag, isProgressive = true)
                candidates.add(StreamCandidate(url, approxDurMs, score, provider))
            }
        }

        return candidates.sortedByDescending { it.score }.distinctBy { it.url }
    }
}

object PipedParser {

    fun parseInstances(rawJson: String): List<String> {
        val array = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val hosts = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val apiUrl = obj.optString("api_url").trim().trimEnd('/')
            val upToDate = obj.optBoolean("up_to_date", true)
            if (apiUrl.startsWith("https://") && upToDate) {
                hosts.add(apiUrl)
            }
        }
        return hosts.distinct()
    }

    fun parseSearchTracks(rawJson: String, favoriteIds: Set<String> = emptySet()): List<Track> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val tracks = mutableListOf<Track>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val type = obj.optString("type")
            if (type.isNotBlank() && type != "stream") continue
            val isShort = obj.optBoolean("isShort", false)
            if (isShort) continue

            val videoId = OpenMusicUtils.extractVideoIdFromUrl(obj.optString("url")) ?: continue
            val title = obj.optString("title").trim().takeIf { it.isNotBlank() } ?: continue
            val durationSec = obj.optLong("duration", 0L)
            if (durationSec in 1L..44L || durationSec > 1800L) continue
            val artist = obj.optString("uploaderName").trim()
                .removeSuffix(" - Topic")
                .ifBlank { "Artist" }
            val thumb = obj.optString("thumbnail").trim().takeIf { it.isNotBlank() }
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val durationMs = if (durationSec > 0L) durationSec * 1000L else 0L
            val trackId = "open_$videoId"

            tracks.add(
                Track(
                    id = trackId,
                    title = title,
                    artist = artist,
                    album = "Streaming Catalog",
                    durationMs = durationMs,
                    uri = OpenMusicUtils.resolveUriForVideoId(videoId),
                    artworkUri = thumb,
                    folderName = "Streaming",
                    source = TrackSource.STREAM_PIPED,
                    externalId = videoId,
                    isFavorite = favoriteIds.contains(trackId),
                    isPreview = false,
                    fullDurationMs = durationMs
                )
            )
        }
        return tracks.distinctBy { it.externalId }
    }

    fun selectAudioCandidates(rawJson: String, host: String = ""): List<StreamCandidate> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        if (root.has("error") && !root.has("audioStreams")) return emptyList()
        val audioStreams = root.optJSONArray("audioStreams") ?: return emptyList()
        val durationSec = root.optLong("duration", 0L)
        val durationMs = if (durationSec > 0L) durationSec * 1000L else 0L
        val candidates = mutableListOf<StreamCandidate>()

        for (i in 0 until audioStreams.length()) {
            val stream = audioStreams.optJSONObject(i) ?: continue
            val url = stream.optString("url").trim()
            if (url.isBlank() || !url.startsWith("http")) continue
            if (stream.optBoolean("videoOnly", false)) continue

            val mime = stream.optString("mimeType").lowercase()
            val format = stream.optString("format").uppercase()
            val bitrate = stream.optInt("bitrate", 0)
            val normalizedMime = if (mime.isNotBlank()) mime else if (format == "M4A") "audio/mp4" else "audio/webm"
            val score = OpenMusicUtils.scoreAudioFormat(normalizedMime, bitrate)
            candidates.add(StreamCandidate(url, durationMs, score, "piped:$host"))
        }
        return candidates.sortedByDescending { it.score }.distinctBy { it.url }
    }

    fun selectBestAudioStream(rawJson: String): String? =
        selectAudioCandidates(rawJson).firstOrNull()?.url
}

object InvidiousParser {

    fun parseInstances(rawJson: String): List<String> {
        val array = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val hosts = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val pair = array.optJSONArray(i) ?: continue
            val domain = pair.optString(0).trim()
            val meta = pair.optJSONObject(1) ?: continue
            val type = meta.optString("type")
            val apiEnabled = meta.optBoolean("api", false)
            if (domain.isNotBlank() && type == "https" && apiEnabled) {
                hosts.add("https://$domain")
            }
        }
        return hosts.distinct()
    }

    fun parseSearchTracks(rawJson: String, favoriteIds: Set<String> = emptySet()): List<Track> {
        val items = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val tracks = mutableListOf<Track>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val type = obj.optString("type")
            if (type.isNotBlank() && type != "video") continue
            val videoId = obj.optString("videoId").trim().takeIf { it.isNotBlank() } ?: continue
            val title = obj.optString("title").trim().takeIf { it.isNotBlank() } ?: continue
            val durationSec = obj.optLong("lengthSeconds", 0L)
            if (durationSec in 1L..44L || durationSec > 1800L) continue
            val artist = obj.optString("author").trim()
                .removeSuffix(" - Topic")
                .ifBlank { "Artist" }
            val thumb = extractThumb(obj.optJSONArray("videoThumbnails"))
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val durationMs = if (durationSec > 0L) durationSec * 1000L else 0L
            val trackId = "open_$videoId"

            tracks.add(
                Track(
                    id = trackId,
                    title = title,
                    artist = artist,
                    album = "Streaming Catalog",
                    durationMs = durationMs,
                    uri = OpenMusicUtils.resolveUriForVideoId(videoId),
                    artworkUri = thumb,
                    folderName = "Streaming",
                    source = TrackSource.STREAM_PIPED,
                    externalId = videoId,
                    isFavorite = favoriteIds.contains(trackId),
                    isPreview = false,
                    fullDurationMs = durationMs
                )
            )
        }
        return tracks.distinctBy { it.externalId }
    }

    fun selectAudioCandidates(rawJson: String, hostBaseUrl: String = "", videoId: String = ""): List<StreamCandidate> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val lengthSec = root.optLong("lengthSeconds", 0L)
        val durationMs = if (lengthSec > 0L) lengthSec * 1000L else 0L
        val candidates = mutableListOf<StreamCandidate>()

        val adaptive = root.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("type").lowercase()
                if (!mime.startsWith("audio/")) continue
                val rawUrl = fmt.optString("url").trim()
                val url = when {
                    rawUrl.startsWith("http") -> rawUrl
                    rawUrl.startsWith("/") && hostBaseUrl.isNotBlank() -> "${hostBaseUrl.trimEnd('/')}$rawUrl"
                    else -> ""
                }
                if (url.isBlank()) continue
                val bitrate = fmt.optString("bitrate").toIntOrNull() ?: fmt.optInt("bitrate", 0)
                val itag = fmt.optString("itag")
                val score = OpenMusicUtils.scoreAudioFormat(mime, bitrate, itag)
                candidates.add(StreamCandidate(url, durationMs, score, "invidious:$hostBaseUrl"))
            }
        }

        val formatStreams = root.optJSONArray("formatStreams")
        if (formatStreams != null) {
            for (i in 0 until formatStreams.length()) {
                val fmt = formatStreams.optJSONObject(i) ?: continue
                val rawUrl = fmt.optString("url").trim()
                val url = when {
                    rawUrl.startsWith("http") -> rawUrl
                    rawUrl.startsWith("/") && hostBaseUrl.isNotBlank() -> "${hostBaseUrl.trimEnd('/')}$rawUrl"
                    else -> ""
                }
                if (url.isBlank()) continue
                val mime = fmt.optString("type").lowercase()
                val itag = fmt.optString("itag")
                val score = OpenMusicUtils.scoreAudioFormat(mime, 128_000, itag, isProgressive = true)
                candidates.add(StreamCandidate(url, durationMs, score, "invidious_fmt:$hostBaseUrl"))
            }
        }

        if (candidates.isEmpty() && hostBaseUrl.isNotBlank() && videoId.isNotBlank() && lengthSec > 0L) {
            val proxyUrl = "${hostBaseUrl.trimEnd('/')}/latest_version?id=$videoId&itag=140&local=true"
            candidates.add(StreamCandidate(proxyUrl, durationMs, 10, "invidious_proxy:$hostBaseUrl"))
        }

        return candidates.sortedByDescending { it.score }.distinctBy { it.url }
    }

    fun selectBestAudioStream(rawJson: String, hostBaseUrl: String = ""): String? =
        selectAudioCandidates(rawJson, hostBaseUrl).firstOrNull()?.url

    private fun extractThumb(thumbs: JSONArray?): String? {
        if (thumbs == null || thumbs.length() == 0) return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until thumbs.length()) {
            val obj = thumbs.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            val width = obj.optInt("width", 0)
            if (url.startsWith("http") && width >= bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }
}
