package com.example.network.innertube

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

interface InnerTubeApi {

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("search")
    suspend fun search(
        @Body body: RequestBody,
        @Query("ctoken") continuation: String? = null,
        @Query("continuation") continuationParam: String? = null,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("browse")
    suspend fun browse(
        @Body body: RequestBody,
        @Query("ctoken") continuation: String? = null,
        @Query("continuation") continuationParam: String? = null,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("next")
    suspend fun next(
        @Body body: RequestBody,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("music/get_search_suggestions")
    suspend fun getSearchSuggestions(
        @Body body: RequestBody,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("music/get_queue")
    suspend fun getQueue(
        @Body body: RequestBody,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("player")
    suspend fun playerMetadata(
        @Body body: RequestBody,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>

    @Headers(
        "Content-Type: application/json",
        "Origin: https://music.youtube.com",
        "Referer: https://music.youtube.com/"
    )
    @POST("get_transcript")
    suspend fun getTranscript(
        @Body body: RequestBody,
        @Query("prettyPrint") prettyPrint: Boolean = false
    ): Response<ResponseBody>
}
