package com.example.network

import com.example.network.audius.AudiusApi
import com.example.network.innertube.InnerTubeApi
import com.example.network.lyrics.LrcLibApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkModule {

    private const val DEFAULT_INNERTUBE_BASE_URL = "https://music.youtube.com/youtubei/v1/"
    private const val LRCLIB_BASE_URL = "https://lrclib.net/"
    private const val AUDIUS_BASE_URL = "https://api.audius.co/v1/"

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
                    )
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    @Volatile
    private var cachedInnerTubeBaseUrl: String = DEFAULT_INNERTUBE_BASE_URL

    @Volatile
    private var innerTubeApiInstance: InnerTubeApi? = null

    fun getInnerTubeApi(customBaseUrl: String = ""): InnerTubeApi {
        val normalized = customBaseUrl.trim().let {
            if (it.isBlank()) DEFAULT_INNERTUBE_BASE_URL
            else if (it.endsWith("/")) it else "$it/"
        }
        val current = innerTubeApiInstance
        if (current != null && cachedInnerTubeBaseUrl == normalized) {
            return current
        }
        return synchronized(this) {
            val recheck = innerTubeApiInstance
            if (recheck != null && cachedInnerTubeBaseUrl == normalized) {
                recheck
            } else {
                val created = Retrofit.Builder()
                    .baseUrl(normalized)
                    .client(okHttpClient)
                    .build()
                    .create(InnerTubeApi::class.java)
                cachedInnerTubeBaseUrl = normalized
                innerTubeApiInstance = created
                created
            }
        }
    }

    val lrcLibApi: LrcLibApi by lazy {
        Retrofit.Builder()
            .baseUrl(LRCLIB_BASE_URL)
            .client(okHttpClient)
            .build()
            .create(LrcLibApi::class.java)
    }

    val audiusApi: AudiusApi by lazy {
        Retrofit.Builder()
            .baseUrl(AUDIUS_BASE_URL)
            .client(okHttpClient)
            .build()
            .create(AudiusApi::class.java)
    }
}
