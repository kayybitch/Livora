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
        val hl = if (locale.language.equals("in", ignoreCase = true) || locale.language.equals("id", ignoreCase = true)) {
            "id"
        } else {
            locale.language.ifBlank { "id" }
        }
        return JSONObject().apply {
            put(
                "client",
                JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20241127.01.00")
                    put("hl", hl)
                    put("gl", "ID")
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

    const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val ANDROID_VR_CLIENT_NAME_ID = "28"
    const val ANDROID_VR_CLIENT_VERSION = "1.60.19"

    const val IOS_USER_AGENT =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
    const val IOS_CLIENT_NAME_ID = "5"
    const val IOS_CLIENT_VERSION = "19.45.4"

    fun buildAndroidVrPlayerBody(videoId: String): RequestBody {
        val root = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", "ANDROID_VR")
                            put("clientVersion", ANDROID_VR_CLIENT_VERSION)
                            put("deviceMake", "Oculus")
                            put("deviceModel", "Quest 3")
                            put("osName", "Android")
                            put("osVersion", "12L")
                            put("androidSdkVersion", 32)
                            put("hl", "id")
                            put("gl", "ID")
                            put("utcOffsetMinutes", 420)
                        }
                    )
                }
            )
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        return root.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    fun buildIosPlayerBody(videoId: String): RequestBody {
        val root = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", "IOS")
                            put("clientVersion", IOS_CLIENT_VERSION)
                            put("deviceMake", "Apple")
                            put("deviceModel", "iPhone16,2")
                            put("osName", "iPhone")
                            put("osVersion", "18.1.0.22B83")
                            put("hl", "id")
                            put("gl", "ID")
                            put("utcOffsetMinutes", 420)
                        }
                    )
                }
            )
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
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
