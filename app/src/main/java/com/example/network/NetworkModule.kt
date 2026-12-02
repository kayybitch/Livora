package com.example.network

import com.example.network.archive.ArchiveAudioApi
import com.example.network.audius.AudiusApi
import com.example.network.catalog.ItunesCatalogApi
import com.example.network.innertube.InnerTubeApi
import com.example.network.lyrics.LrcLibApi
import com.example.network.openmusic.OpenMusicApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkModule {

    private const val DEFAULT_INNERTUBE_BASE_URL = "https://music.youtube.com/youtubei/v1/"
    private const val LRCLIB_BASE_URL = "https://lrclib.net/"
    private const val AUDIUS_BASE_URL = "https://api.audius.co/v1/"
    private const val ARCHIVE_BASE_URL = "https://archive.org/"
    private const val ITUNES_BASE_URL = "https://itunes.apple.com/"

    private const val DEFAULT_MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val req = if (original.header("User-Agent").isNullOrBlank()) {
                    original.newBuilder()
                        .header("User-Agent", DEFAULT_MOBILE_USER_AGENT)
                        .build()
                } else {
                    original
                }
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    private val fastFailoverClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val req = if (original.header("User-Agent").isNullOrBlank()) {
                    original.newBuilder()
                        .header("User-Agent", DEFAULT_MOBILE_USER_AGENT)
                        .build()
                } else {
                    original
                }
                chain.proceed(req)
            }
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

    @Volatile
    private var cachedAudiusBaseUrl: String = AUDIUS_BASE_URL

    @Volatile
    private var dynamicAudiusApi: AudiusApi? = null

    fun getAudiusApi(hostBaseUrl: String = AUDIUS_BASE_URL): AudiusApi {
        val clean = hostBaseUrl.trim().trimEnd('/')
        val normalized = if (clean.endsWith("/v1")) "$clean/" else "$clean/v1/"
        val current = dynamicAudiusApi
        if (current != null && cachedAudiusBaseUrl == normalized) return current
        return synchronized(this) {
            val recheck = dynamicAudiusApi
            if (recheck != null && cachedAudiusBaseUrl == normalized) {
                recheck
            } else {
                val created = Retrofit.Builder()
                    .baseUrl(normalized)
                    .client(fastFailoverClient)
                    .build()
                    .create(AudiusApi::class.java)
                cachedAudiusBaseUrl = normalized
                dynamicAudiusApi = created
                created
            }
        }
    }

    val audiusApi: AudiusApi by lazy {
        getAudiusApi(AUDIUS_BASE_URL)
    }

    val archiveAudioApi: ArchiveAudioApi by lazy {
        Retrofit.Builder()
            .baseUrl(ARCHIVE_BASE_URL)
            .client(okHttpClient)
            .build()
            .create(ArchiveAudioApi::class.java)
    }

    val openMusicApi: OpenMusicApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://pipedapi.kavin.rocks/")
            .client(fastFailoverClient)
            .build()
            .create(OpenMusicApi::class.java)
    }

    val itunesCatalogApi: ItunesCatalogApi by lazy {
        Retrofit.Builder()
            .baseUrl(ITUNES_BASE_URL)
            .client(okHttpClient)
            .build()
            .create(ItunesCatalogApi::class.java)
    }
}
