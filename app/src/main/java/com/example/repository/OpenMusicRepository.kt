package com.example.repository

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.SearchTab
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.network.NetworkModule
import com.example.network.innertube.InnerTubeRequestBuilder
import com.example.network.openmusic.InnerTubeStreamParser
import com.example.network.openmusic.InvidiousParser
import com.example.network.openmusic.OpenMusicUtils
import com.example.network.openmusic.PipedParser
import com.example.network.openmusic.StreamCandidate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class OpenMusicRepository(
    private val innerTubeRepository: InnerTubeRepository,
    private val musicRepository: MusicRepository
) {
    private data class CachedCandidateSet(
        val candidates: List<StreamCandidate>,
        val fetchedAtMs: Long
    )

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streamCache = ConcurrentHashMap<String, CachedCandidateSet>()
    private val failedUrls = ConcurrentHashMap<String, MutableSet<String>>()

    @Volatile
    private var preferredPipedHost: String? = null

    @Volatile
    private var dynamicPipedHosts: List<String> = emptyList()

    @Volatile
    private var lastPipedRefreshMs: Long = 0L

    @Volatile
    private var preferredInvidiousHost: String? = null

    @Volatile
    private var dynamicInvidiousHosts: List<String> = emptyList()

    @Volatile
    private var lastInvidiousRefreshMs: Long = 0L

    private val fallbackPipedHosts = listOf(
        "https://pipedapi.kavin.rocks",
        "https://api.piped.private.coffee",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.leptons.xyz",
        "https://api.piped.yt",
        "https://pipedapi-libre.kavin.rocks",
        "https://pipedapi.nosebs.ru",
        "https://pipedapi.ducks.party"
    )

    private val fallbackInvidiousHosts = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be",
        "https://invidious.privacyredirect.com",
        "https://iv.datura.network",
        "https://invidious.fdn.fr"
    )

    private fun triggerLazyInstanceRefresh() {
        val now = System.currentTimeMillis()
        if (now - lastPipedRefreshMs > 30 * 60 * 1000L) {
            lastPipedRefreshMs = now
            bgScope.launch {
                val fetched = runCatching {
                    withTimeoutOrNull(4_000L) {
                        val resp = NetworkModule.openMusicApi.getJson("https://piped-instances.kavin.rocks/")
                        if (resp.isSuccessful) {
                            PipedParser.parseInstances(resp.body()?.string().orEmpty())
                        } else emptyList()
                    }.orEmpty()
                }.getOrDefault(emptyList())
                if (fetched.isNotEmpty()) {
                    dynamicPipedHosts = fetched.take(8)
                }
            }
        }
        if (now - lastInvidiousRefreshMs > 30 * 60 * 1000L) {
            lastInvidiousRefreshMs = now
            bgScope.launch {
                val fetched = runCatching {
                    withTimeoutOrNull(4_000L) {
                        val resp = NetworkModule.openMusicApi.getJson("https://api.invidious.io/instances.json?sort_by=health")
                        if (resp.isSuccessful) {
                            InvidiousParser.parseInstances(resp.body()?.string().orEmpty())
                        } else emptyList()
                    }.orEmpty()
                }.getOrDefault(emptyList())
                if (fetched.isNotEmpty()) {
                    dynamicInvidiousHosts = fetched.take(8)
                }
            }
        }
    }

    private fun getPipedHostsImmediate(): List<String> {
        triggerLazyInstanceRefresh()
        return buildList {
            preferredPipedHost?.let { add(it) }
            addAll(fallbackPipedHosts)
            addAll(dynamicPipedHosts)
        }.distinct()
    }

    private fun getInvidiousHostsImmediate(): List<String> {
        triggerLazyInstanceRefresh()
        return buildList {
            preferredInvidiousHost?.let { add(it) }
            addAll(fallbackInvidiousHosts)
            addAll(dynamicInvidiousHosts)
        }.distinct()
    }

    suspend fun searchSongs(
        query: String,
        limit: Int = 25
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query.trim()
            if (clean.isBlank()) return@runCatching emptyList()
            val favIds = musicRepository.favoriteIds.first()
            val encoded = URLEncoder.encode(clean, "UTF-8")

            coroutineScope {
                val innerTubeJob = async {
                    runCatching {
                        withTimeoutOrNull(6_000L) {
                            val page = innerTubeRepository.search(clean, SearchTab.SONGS).getOrNull()
                            page?.items.orEmpty().mapNotNull { OpenMusicUtils.discoveryItemToTrack(it, favIds) }
                        }.orEmpty()
                    }.getOrDefault(emptyList())
                }

                val pipedJob = async {
                    searchViaPipedParallel(encoded, favIds)
                }

                val innerTracks = innerTubeJob.await()
                val pipedTracks = pipedJob.await()

                var merged = (innerTracks + pipedTracks)
                    .distinctBy { it.externalId ?: "${it.title.lowercase()}_${it.artist.lowercase()}" }

                if (merged.isEmpty()) {
                    val invidiousTracks = searchViaInvidiousParallel(encoded, favIds)
                    merged = invidiousTracks
                        .distinctBy { it.externalId ?: "${it.title.lowercase()}_${it.artist.lowercase()}" }
                }

                merged.take(limit)
            }
        }
    }

    suspend fun searchDiscovery(
        query: String,
        tab: SearchTab
    ): Result<List<DiscoveryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            withTimeoutOrNull(6_000L) {
                innerTubeRepository.search(query, tab).getOrThrow().items
            }.orEmpty()
        }
    }

    suspend fun getIndonesianTrendingSongs(limit: Int = 18): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val favIds = musicRepository.favoriteIds.first()
                coroutineScope {
                    val queries = listOf(
                        "lagu pop indonesia hits terbaru",
                        "tulus bernadya mahalini hindia",
                        "teh hijau tulus"
                    )
                    val buckets = queries.map { q ->
                        async {
                            searchSongs(q, limit = 10).getOrDefault(emptyList())
                        }
                    }.map { it.await() }

                    val interleaved = mutableListOf<Track>()
                    val maxLen = buckets.maxOfOrNull { it.size } ?: 0
                    for (i in 0 until maxLen) {
                        for (b in buckets) {
                            if (i < b.size) interleaved.add(b[i])
                        }
                    }
                    interleaved
                        .distinctBy { it.externalId ?: it.id }
                        .map { it.copy(isFavorite = favIds.contains(it.id)) }
                        .take(limit)
                }
            }
        }

    suspend fun resolvePlayableTrack(track: Track): Result<Track> = withContext(Dispatchers.IO) {
        if (track.source != TrackSource.STREAM_PIPED) {
            return@withContext Result.success(track)
        }
        val videoId = track.externalId?.takeIf { it.isNotBlank() }
            ?: OpenMusicUtils.extractVideoIdFromResolveUri(track.uri)
            ?: return@withContext Result.failure(IllegalArgumentException("Missing stream ID for ${track.title}"))

        val blocked = failedUrls[videoId] ?: emptySet()

        if (track.uri.startsWith("http") &&
            !track.uri.startsWith(OpenMusicUtils.RESOLVE_URI_PREFIX) &&
            !blocked.contains(track.uri)
        ) {
            val cached = streamCache[videoId]
            val ageMs = if (cached != null) System.currentTimeMillis() - cached.fetchedAtMs else Long.MAX_VALUE
            if (cached != null && ageMs < 90 * 60 * 1000L && cached.candidates.any { it.url == track.uri }) {
                return@withContext Result.success(track)
            }
        }

        val cached = streamCache[videoId]
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < 90 * 60 * 1000L) {
            val validCandidate = cached.candidates.firstOrNull { !blocked.contains(it.url) }
            if (validCandidate != null) {
                val resolvedDur = if (validCandidate.durationMs > 0L) validCandidate.durationMs else track.durationMs
                return@withContext Result.success(
                    track.copy(uri = validCandidate.url, durationMs = resolvedDur, fullDurationMs = resolvedDur)
                )
            }
        }

        // Race direct InnerTube (/player ANDROID_VR & IOS) + top Piped + top Invidious in parallel, max 8.5s
        val resolvedCandidates = withTimeoutOrNull(8_500L) {
            raceStreamResolvers(videoId, blocked)
        }.orEmpty()

        val best = resolvedCandidates.firstOrNull { !blocked.contains(it.url) }
        if (best != null) {
            streamCache[videoId] = CachedCandidateSet(resolvedCandidates, System.currentTimeMillis())
            val finalDur = if (best.durationMs > 0L) best.durationMs else track.durationMs
            return@withContext Result.success(
                track.copy(uri = best.url, durationMs = finalDur, fullDurationMs = finalDur)
            )
        }

        Result.failure(
            IllegalStateException("Unable to load audio stream for \"${track.title}\". Please check connection or try another song.")
        )
    }

    private suspend fun raceStreamResolvers(
        videoId: String,
        blockedUrls: Set<String>
    ): List<StreamCandidate> = supervisorScope {
        val pipedHosts = getPipedHostsImmediate().take(3)
        val invHosts = getInvidiousHostsImmediate().take(3)

        val jobs = mutableListOf<suspend () -> List<StreamCandidate>>()

        // 1. Direct device-IP InnerTube /player (fastest & avoids third-party instance IP blocks)
        jobs += {
            runCatching {
                val resp = NetworkModule.openMusicApi.postPlayerJson(
                    url = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                    body = InnerTubeRequestBuilder.buildAndroidVrPlayerBody(videoId),
                    userAgent = InnerTubeRequestBuilder.ANDROID_VR_USER_AGENT,
                    clientNameId = InnerTubeRequestBuilder.ANDROID_VR_CLIENT_NAME_ID,
                    clientVersion = InnerTubeRequestBuilder.ANDROID_VR_CLIENT_VERSION
                )
                if (!resp.isSuccessful) emptyList()
                else InnerTubeStreamParser.parseCandidates(resp.body()?.string().orEmpty(), "innertube:vr")
            }.getOrDefault(emptyList())
        }

        jobs += {
            runCatching {
                val resp = NetworkModule.openMusicApi.postPlayerJson(
                    url = "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
                    body = InnerTubeRequestBuilder.buildAndroidVrPlayerBody(videoId),
                    userAgent = InnerTubeRequestBuilder.ANDROID_VR_USER_AGENT,
                    clientNameId = InnerTubeRequestBuilder.ANDROID_VR_CLIENT_NAME_ID,
                    clientVersion = InnerTubeRequestBuilder.ANDROID_VR_CLIENT_VERSION
                )
                if (!resp.isSuccessful) emptyList()
                else InnerTubeStreamParser.parseCandidates(resp.body()?.string().orEmpty(), "innertube:music_vr")
            }.getOrDefault(emptyList())
        }

        jobs += {
            runCatching {
                val resp = NetworkModule.openMusicApi.postPlayerJson(
                    url = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                    body = InnerTubeRequestBuilder.buildIosPlayerBody(videoId),
                    userAgent = InnerTubeRequestBuilder.IOS_USER_AGENT,
                    clientNameId = InnerTubeRequestBuilder.IOS_CLIENT_NAME_ID,
                    clientVersion = InnerTubeRequestBuilder.IOS_CLIENT_VERSION
                )
                if (!resp.isSuccessful) emptyList()
                else InnerTubeStreamParser.parseCandidates(resp.body()?.string().orEmpty(), "innertube:ios")
            }.getOrDefault(emptyList())
        }

        // 2. Parallel Piped instances
        for (host in pipedHosts) {
            jobs += {
                runCatching {
                    val resp = NetworkModule.openMusicApi.getJson("$host/streams/$videoId")
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val list = PipedParser.selectAudioCandidates(resp.body()?.string().orEmpty(), host)
                    if (list.isNotEmpty()) preferredPipedHost = host
                    list
                }.getOrDefault(emptyList())
            }
        }

        // 3. Parallel Invidious instances
        for (host in invHosts) {
            jobs += {
                runCatching {
                    val resp = NetworkModule.openMusicApi.getJson("$host/api/v1/videos/$videoId")
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val list = InvidiousParser.selectAudioCandidates(resp.body()?.string().orEmpty(), host, videoId)
                    if (list.isNotEmpty()) preferredInvidiousHost = host
                    list
                }.getOrDefault(emptyList())
            }
        }

        val channel = Channel<List<StreamCandidate>>(Channel.UNLIMITED)
        val remaining = AtomicInteger(jobs.size)

        jobs.forEach { block ->
            launch {
                val filtered = try {
                    block().filter { !blockedUrls.contains(it.url) }
                } catch (_: Throwable) {
                    emptyList()
                }
                if (filtered.isNotEmpty()) {
                    channel.trySend(filtered)
                }
                if (remaining.decrementAndGet() == 0) {
                    channel.close()
                }
            }
        }

        val winner = runCatching { channel.receive() }.getOrNull().orEmpty()
        coroutineContext.cancelChildren()
        channel.close()
        winner
    }

    fun markStreamUrlFailed(track: Track, failedUrl: String? = track.uri) {
        val videoId = track.externalId
            ?: OpenMusicUtils.extractVideoIdFromResolveUri(track.uri)
            ?: return
        val cached = streamCache[videoId]
        val set = failedUrls.getOrPut(videoId) {
            Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
        }
        if (!failedUrl.isNullOrBlank() && failedUrl.startsWith("http")) {
            set.add(failedUrl)
            val failedProvider = cached?.candidates?.firstOrNull { it.url == failedUrl }?.provider
            if (failedProvider != null) {
                cached.candidates.filter { it.provider == failedProvider }.forEach { set.add(it.url) }
            }
        }
        if (cached != null && cached.candidates.none { !set.contains(it.url) }) {
            streamCache.remove(videoId)
        }
    }

    fun invalidateStreamCache(track: Track) {
        val videoId = track.externalId
            ?: OpenMusicUtils.extractVideoIdFromResolveUri(track.uri)
            ?: return
        streamCache.remove(videoId)
        failedUrls.remove(videoId)
    }

    private suspend fun searchViaPipedParallel(encodedQuery: String, favIds: Set<String>): List<Track> =
        withTimeoutOrNull(5_500L) {
            val hosts = getPipedHostsImmediate().take(3)
            raceTrackSearch(hosts.map { host ->
                suspend {
                    runCatching {
                        val musicResp = NetworkModule.openMusicApi.getJson("$host/search?q=$encodedQuery&filter=music_songs")
                        var parsed = if (musicResp.isSuccessful) {
                            PipedParser.parseSearchTracks(musicResp.body()?.string().orEmpty(), favIds)
                        } else emptyList()

                        if (parsed.isEmpty()) {
                            val videoResp = NetworkModule.openMusicApi.getJson("$host/search?q=$encodedQuery&filter=videos")
                            if (videoResp.isSuccessful) {
                                parsed = PipedParser.parseSearchTracks(videoResp.body()?.string().orEmpty(), favIds)
                            }
                        }
                        if (parsed.isNotEmpty()) preferredPipedHost = host
                        parsed
                    }.getOrDefault(emptyList())
                }
            })
        }.orEmpty()

    private suspend fun searchViaInvidiousParallel(encodedQuery: String, favIds: Set<String>): List<Track> =
        withTimeoutOrNull(5_500L) {
            val hosts = getInvidiousHostsImmediate().take(3)
            raceTrackSearch(hosts.map { host ->
                suspend {
                    runCatching {
                        val resp = NetworkModule.openMusicApi.getJson("$host/api/v1/search?q=$encodedQuery&type=video")
                        if (!resp.isSuccessful) return@runCatching emptyList()
                        val parsed = InvidiousParser.parseSearchTracks(resp.body()?.string().orEmpty(), favIds)
                        if (parsed.isNotEmpty()) preferredInvidiousHost = host
                        parsed
                    }.getOrDefault(emptyList())
                }
            })
        }.orEmpty()

    private suspend fun raceTrackSearch(tasks: List<suspend () -> List<Track>>): List<Track> = supervisorScope {
        if (tasks.isEmpty()) return@supervisorScope emptyList()
        val channel = Channel<List<Track>>(Channel.UNLIMITED)
        val remaining = AtomicInteger(tasks.size)
        tasks.forEach { block ->
            launch {
                val res = try {
                    block()
                } catch (_: Throwable) {
                    emptyList()
                }
                if (res.isNotEmpty()) {
                    channel.trySend(res)
                }
                if (remaining.decrementAndGet() == 0) {
                    channel.close()
                }
            }
        }
        val first = runCatching { channel.receive() }.getOrNull().orEmpty()
        coroutineContext.cancelChildren()
        channel.close()
        first
    }
}
