package com.example.network.archive

import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.net.URLEncoder
import java.util.Locale

interface ArchiveAudioApi {
    @GET("advancedsearch.php")
    suspend fun searchAudioItems(
        @Query("q") query: String,
        @Query("fl[]") fields: List<String> = listOf("identifier", "title", "creator"),
        @Query("sort[]") sort: String? = null,
        @Query("rows") rows: Int = 12,
        @Query("page") page: Int = 1,
        @Query("output") output: String = "json"
    ): Response<ResponseBody>

    @GET("metadata/{identifier}")
    suspend fun getItemMetadata(
        @Path("identifier") identifier: String
    ): Response<ResponseBody>
}

data class ArchiveSearchDoc(
    val identifier: String,
    val title: String,
    val creator: String
)

object ArchiveAudioParser {

    private val AUDIO_EXT_REGEX = Regex("\\.(mp3|m4a|ogg)$", RegexOption.IGNORE_CASE)

    fun parseSearchIdentifiers(rawJson: String): List<ArchiveSearchDoc> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val out = mutableListOf<ArchiveSearchDoc>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val id = doc.optString("identifier").trim()
            if (id.isBlank()) continue
            val title = doc.optString("title").trim().ifBlank { id }
            val creator = when (val c = doc.opt("creator")) {
                is org.json.JSONArray -> c.optString(0).orEmpty()
                is String -> c
                else -> ""
            }.trim()
            out.add(ArchiveSearchDoc(identifier = id, title = title, creator = creator))
        }
        return out
    }

    fun parseMetadataTracks(
        identifier: String,
        docTitle: String,
        docCreator: String,
        rawJson: String,
        favoriteIds: Set<String> = emptySet(),
        maxTracksPerItem: Int = 6
    ): List<Track> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val server = root.optString("server").trim().ifBlank { return emptyList() }
        val dir = root.optString("dir").trim().ifBlank { return emptyList() }
        val files = root.optJSONArray("files") ?: return emptyList()
        val metaObj = root.optJSONObject("metadata")

        val itemTitle = metaObj?.optString("title")?.trim().takeUnless { it.isNullOrBlank() } ?: docTitle
        val itemCreator = metaObj?.optString("creator")?.trim().takeUnless { it.isNullOrBlank() }
            ?: docCreator.ifBlank { "Indonesian Music Archive" }
        val artworkUrl = "https://archive.org/services/img/$identifier"

        val candidates = mutableListOf<Pair<Int, Track>>()

        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val name = f.optString("name").trim()
            if (name.isBlank() || !AUDIO_EXT_REGEX.containsMatchIn(name)) continue
            val lowerName = name.lowercase(Locale.ROOT)
            if (lowerName.contains("_64kb") ||
                lowerName.contains("sample") ||
                lowerName.contains("preview") ||
                lowerName.contains("teaser") ||
                lowerName.contains("snippet")
            ) continue

            val explicitDurationMs = parseDurationMs(f.optString("length"))
            val durationMs = if (explicitDurationMs > 0L) {
                if (explicitDurationMs !in 45_000L..720_000L) continue
                explicitDurationMs
            } else {
                val sizeBytes = f.optString("size").toLongOrNull() ?: 0L
                if (sizeBytes !in 700_000L..40_000_000L) continue
                (sizeBytes / 16_000L).coerceIn(45L, 720L) * 1000L
            }

            val fileTitle = f.optString("title").trim()
                .ifBlank { cleanFileNameToTitle(name) }
                .ifBlank { itemTitle }
            val fileArtist = f.optString("artist").trim()
                .ifBlank { f.optString("creator").trim() }
                .ifBlank { itemCreator }
            val album = f.optString("album").trim()
                .ifBlank { itemTitle }

            val encodedPath = name.split("/").joinToString("/") { seg ->
                URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
            val streamUrl = "https://archive.org/download/$identifier/$encodedPath"
            val trackId = "archive_${identifier}_${name.hashCode().toUInt()}"
            val priority = when {
                lowerName.endsWith(".mp3") -> 0
                lowerName.endsWith(".m4a") -> 1
                else -> 2
            }

            candidates.add(
                priority to Track(
                    id = trackId,
                    title = fileTitle,
                    artist = fileArtist,
                    album = album,
                    durationMs = durationMs,
                    uri = streamUrl,
                    artworkUri = artworkUrl,
                    folderName = "Archive Stream",
                    source = TrackSource.STREAM_ARCHIVE,
                    externalId = "$identifier/$name",
                    isFavorite = favoriteIds.contains(trackId),
                    isPreview = false,
                    fullDurationMs = durationMs
                )
            )
        }

        return candidates
            .sortedBy { it.first }
            .map { it.second }
            .distinctBy { "${it.title.lowercase(Locale.ROOT)}_${it.artist.lowercase(Locale.ROOT)}" }
            .take(maxTracksPerItem)
    }

    fun parseDurationMs(raw: String?): Long {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return 0L
        clean.toDoubleOrNull()?.let { secs ->
            return if (secs > 0.0) (secs * 1000.0).toLong() else 0L
        }
        val parts = clean.split(":").mapNotNull { it.trim().toDoubleOrNull() }
        return when (parts.size) {
            2 -> ((parts[0] * 60.0 + parts[1]) * 1000.0).toLong()
            3 -> ((parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]) * 1000.0).toLong()
            else -> 0L
        }
    }

    private fun cleanFileNameToTitle(fileName: String): String {
        val base = fileName.substringAfterLast('/').substringBeforeLast('.')
        return base
            .replace(Regex("^[0-9]{1,3}[\\s._-]+"), "")
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
