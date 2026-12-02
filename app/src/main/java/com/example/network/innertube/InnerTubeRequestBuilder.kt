package com.example.network.innertube

import com.example.domain.model.SearchTab
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object InnerTubeRequestBuilder {

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun baseContext(): JSONObject {
        val locale = Locale.getDefault()
        val hl = locale.language.ifBlank { "en" }
        val gl = locale.country.ifBlank { "US" }
        return JSONObject().apply {
            put(
                "client",
                JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20241127.01.00")
                    put("hl", hl)
                    put("gl", gl)
                }
            )
        }
    }

    fun searchParamsForTab(tab: SearchTab): String? = when (tab) {
        SearchTab.ALL -> null
        SearchTab.SONGS -> "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"
        SearchTab.ARTISTS -> "EgWKAQIgAWoMEAMQBBAJEAoQBRAV"
        SearchTab.ALBUMS -> "EgWKAQIYAWoMEAMQBBAJEAoQBRAV"
        SearchTab.PLAYLISTS -> "EgeKAQQoADgBagwQAxAEEAkQChAFEBU%3D"
    }

    fun buildSearchBody(query: String, tab: SearchTab): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("query", query)
            searchParamsForTab(tab)?.let { put("params", it) }
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildContinuationBody(continuationToken: String): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("continuation", continuationToken)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildBrowseBody(browseId: String, params: String? = null): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("browseId", browseId)
            params?.let { put("params", it) }
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildSuggestionsBody(input: String): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("input", input)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildNextBody(videoId: String, playlistId: String? = null): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("videoId", videoId)
            playlistId?.let { put("playlistId", it) }
            put("isAudioOnly", true)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildQueueBody(videoIds: List<String>, playlistId: String? = null): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("videoIds", JSONArray(videoIds))
            playlistId?.let { put("playlistId", it) }
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildPlayerMetadataBody(videoId: String): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("videoId", videoId)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildTranscriptBody(params: String): RequestBody {
        val root = JSONObject().apply {
            put("context", baseContext())
            put("params", params)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }
}
