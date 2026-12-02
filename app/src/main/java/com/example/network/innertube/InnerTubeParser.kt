package com.example.network.innertube

import com.example.domain.model.DiscoveryItem
import com.example.domain.model.HomeSection
import com.example.domain.model.LyricLine
import com.example.domain.model.SearchContentType
import org.json.JSONArray
import org.json.JSONObject

data class InnerTubeSearchPage(
    val items: List<DiscoveryItem>,
    val continuationToken: String?
)

data class InnerTubeBrowseResult(
    val sections: List<HomeSection>,
    val continuationToken: String?
)

object InnerTubeParser {

    fun parseSearchSuggestions(rawJson: String): List<String> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val suggestions = linkedSetOf<String>()
        val contents = root.optJSONArray("contents") ?: return emptyList()
        for (i in 0 until contents.length()) {
            val section = contents.optJSONObject(i)
                ?.optJSONObject("searchSuggestionsSectionRenderer")
                ?: continue
            val items = section.optJSONArray("contents") ?: continue
            for (j in 0 until items.length()) {
                val renderer = items.optJSONObject(j)
                    ?.optJSONObject("searchSuggestionRenderer")
                    ?: continue
                val text = extractRunsText(renderer.optJSONObject("suggestion"))
                    ?: renderer.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("searchEndpoint")
                        ?.optString("query")
                if (!text.isNullOrBlank()) {
                    suggestions.add(text)
                }
            }
        }
        return suggestions.toList()
    }

    fun parseSearchResponse(rawJson: String): InnerTubeSearchPage {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return InnerTubeSearchPage(emptyList(), null)
        val items = mutableListOf<DiscoveryItem>()
        var continuation: String? = null

        val shelves = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "musicShelfRenderer", shelves)
        collectObjectsByKey(root, "musicCardShelfRenderer", shelves)

        for (shelf in shelves) {
            if (continuation == null) {
                continuation = extractContinuationToken(shelf.optJSONArray("continuations"))
            }
            val contents = shelf.optJSONArray("contents") ?: continue
            for (i in 0 until contents.length()) {
                val entry = contents.optJSONObject(i) ?: continue
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { renderer ->
                    parseResponsiveListItem(renderer)?.let { items.add(it) }
                }
            }
        }

        // Also handle continuationItems directly on continuation response
        val continuationItems = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "musicResponsiveListItemRenderer", continuationItems)
        if (items.isEmpty() && continuationItems.isNotEmpty()) {
            continuationItems.forEach { renderer ->
                parseResponsiveListItem(renderer)?.let { items.add(it) }
            }
        }

        if (continuation == null) {
            continuation = findFirstContinuationToken(root)
        }

        return InnerTubeSearchPage(
            items = items.distinctBy { it.id + it.title },
            continuationToken = continuation
        )
    }

    fun parseHomeBrowse(rawJson: String): InnerTubeBrowseResult {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return InnerTubeBrowseResult(emptyList(), null)
        val sections = mutableListOf<HomeSection>()

        val carousels = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "musicCarouselShelfRenderer", carousels)
        for (carousel in carousels) {
            val headerTitle = carousel.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                ?.optJSONObject("title")
                ?.let { extractRunsText(it) }
                ?.takeIf { it.isNotBlank() }
                ?: "Featured"
            val contents = carousel.optJSONArray("contents") ?: continue
            val sectionItems = mutableListOf<DiscoveryItem>()
            for (i in 0 until contents.length()) {
                val itemObj = contents.optJSONObject(i) ?: continue
                itemObj.optJSONObject("musicResponsiveListItemRenderer")?.let {
                    parseResponsiveListItem(it)?.let { parsed -> sectionItems.add(parsed) }
                }
                itemObj.optJSONObject("musicTwoRowItemRenderer")?.let {
                    parseTwoRowItem(it)?.let { parsed -> sectionItems.add(parsed) }
                }
            }
            if (sectionItems.isNotEmpty()) {
                sections.add(HomeSection(title = headerTitle, items = sectionItems))
            }
        }

        val musicShelves = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "musicShelfRenderer", musicShelves)
        for (shelf in musicShelves) {
            val title = shelf.optJSONObject("title")?.let { extractRunsText(it) } ?: "Tracks"
            val contents = shelf.optJSONArray("contents") ?: continue
            val sectionItems = mutableListOf<DiscoveryItem>()
            for (i in 0 until contents.length()) {
                contents.optJSONObject(i)
                    ?.optJSONObject("musicResponsiveListItemRenderer")
                    ?.let { parseResponsiveListItem(it)?.let { parsed -> sectionItems.add(parsed) } }
            }
            if (sectionItems.isNotEmpty()) {
                sections.add(HomeSection(title = title, items = sectionItems))
            }
        }

        return InnerTubeBrowseResult(
            sections = sections,
            continuationToken = findFirstContinuationToken(root)
        )
    }

    fun parseNextLyricsBrowseIdAndQueue(rawJson: String): Pair<String?, List<DiscoveryItem>> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null to emptyList()
        var lyricsBrowseId: String? = null
        val tabs = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "tabRenderer", tabs)
        for (tab in tabs) {
            val title = tab.optString("title")
            val browseId = tab.optJSONObject("endpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
            if (title.equals("Lyrics", ignoreCase = true) && !browseId.isNullOrBlank()) {
                lyricsBrowseId = browseId
                break
            }
        }

        val queueItems = mutableListOf<DiscoveryItem>()
        val panelItems = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "playlistPanelVideoRenderer", panelItems)
        for (item in panelItems) {
            val videoId = item.optString("videoId").takeIf { it.isNotBlank() } ?: continue
            val title = extractRunsText(item.optJSONObject("title")) ?: continue
            val subtitle = extractRunsText(item.optJSONObject("longBylineText"))
                ?: extractRunsText(item.optJSONObject("shortBylineText"))
                ?: "YouTube Music"
            val duration = extractRunsText(item.optJSONObject("lengthText"))
            val thumb = extractHighestResThumb(item.optJSONObject("thumbnail"))
            queueItems.add(
                DiscoveryItem(
                    id = "yt_$videoId",
                    title = title,
                    subtitle = subtitle,
                    durationText = duration,
                    thumbnailUrl = thumb,
                    contentType = SearchContentType.SONG,
                    videoId = videoId
                )
            )
        }
        return lyricsBrowseId to queueItems
    }

    fun parseLyricsFromBrowseOrTranscript(rawJson: String): List<LyricLine> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val lines = mutableListOf<LyricLine>()

        // Case 1: get_transcript cueGroupRenderer
        val cueGroups = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "transcriptCueGroupRenderer", cueGroups)
        for (group in cueGroups) {
            val cues = group.optJSONArray("cues") ?: continue
            for (i in 0 until cues.length()) {
                val cue = cues.optJSONObject(i)?.optJSONObject("transcriptCueRenderer") ?: continue
                val startMs = cue.optString("startOffsetMs").toLongOrNull() ?: 0L
                val text = extractRunsText(cue.optJSONObject("cue"))?.trim()
                if (!text.isNullOrBlank()) {
                    lines.add(LyricLine(timestampMs = startMs, text = text))
                }
            }
        }
        if (lines.isNotEmpty()) return lines

        // Case 2: musicDescriptionShelfRenderer (unsynced browse lyrics)
        val descShelves = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "musicDescriptionShelfRenderer", descShelves)
        for (shelf in descShelves) {
            val description = extractRunsText(shelf.optJSONObject("description")) ?: continue
            description.lines().forEach { lineText ->
                lines.add(LyricLine(timestampMs = -1L, text = lineText.trim()))
            }
        }
        return lines.filter { it.text.isNotBlank() }
    }

    private fun parseResponsiveListItem(renderer: JSONObject): DiscoveryItem? {
        val flexColumns = renderer.optJSONArray("flexColumns") ?: return null
        val columnTexts = mutableListOf<String>()
        for (i in 0 until flexColumns.length()) {
            val col = flexColumns.optJSONObject(i)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
            val text = extractRunsText(col)
            if (!text.isNullOrBlank()) columnTexts.add(text)
        }
        val title = columnTexts.firstOrNull() ?: return null
        val rawMeta = columnTexts.getOrNull(1).orEmpty()
        val parts = rawMeta.split(" • ").map { it.trim() }.filter { it.isNotBlank() }

        val watchEndpoint = renderer.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?: renderer.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")

        val videoId = watchEndpoint?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: renderer.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotBlank() }
        val browseEndpoint = renderer.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
        val browseId = browseEndpoint?.optString("browseId")?.takeIf { it.isNotBlank() }
        val pageType = browseEndpoint
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")

        val contentType = when {
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId?.startsWith("UC") == true -> SearchContentType.ARTIST
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId?.startsWith("MPRE") == true -> SearchContentType.ALBUM
            pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || browseId?.startsWith("VL") == true -> SearchContentType.PLAYLIST
            parts.firstOrNull()?.equals("Artist", ignoreCase = true) == true -> SearchContentType.ARTIST
            parts.firstOrNull()?.equals("Album", ignoreCase = true) == true -> SearchContentType.ALBUM
            parts.firstOrNull()?.equals("Playlist", ignoreCase = true) == true -> SearchContentType.PLAYLIST
            else -> SearchContentType.SONG
        }

        val durationText = parts.lastOrNull()?.takeIf { it.matches(Regex("""\d+:\d{2}(:\d{2})?""")) }
        val filteredMeta = parts.filterNot {
            it.equals("Song", true) || it.equals("Video", true) ||
                it.equals("Artist", true) || it.equals("Album", true) ||
                it.equals("Playlist", true) || it == durationText
        }
        val subtitle = filteredMeta.firstOrNull() ?: rawMeta.ifBlank { contentType.name.lowercase().replaceFirstChar { it.uppercase() } }
        val album = filteredMeta.getOrNull(1)
        val thumb = extractHighestResThumb(
            renderer.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )
        val stableId = videoId ?: browseId ?: "${title.hashCode()}_${subtitle.hashCode()}"

        return DiscoveryItem(
            id = stableId,
            title = title,
            subtitle = subtitle,
            album = album,
            durationText = durationText,
            thumbnailUrl = thumb,
            contentType = contentType,
            browseId = browseId,
            videoId = videoId,
            playlistId = watchEndpoint?.optString("playlistId")?.takeIf { it.isNotBlank() }
        )
    }

    private fun parseTwoRowItem(renderer: JSONObject): DiscoveryItem? {
        val title = extractRunsText(renderer.optJSONObject("title")) ?: return null
        val subtitle = extractRunsText(renderer.optJSONObject("subtitle")) ?: ""
        val nav = renderer.optJSONObject("navigationEndpoint")
        val watch = nav?.optJSONObject("watchEndpoint")
        val browse = nav?.optJSONObject("browseEndpoint")
        val videoId = watch?.optString("videoId")?.takeIf { it.isNotBlank() }
        val browseId = browse?.optString("browseId")?.takeIf { it.isNotBlank() }
        val pageType = browse
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")

        val contentType = when {
            pageType == "MUSIC_PAGE_TYPE_ARTIST" -> SearchContentType.ARTIST
            pageType == "MUSIC_PAGE_TYPE_ALBUM" -> SearchContentType.ALBUM
            pageType == "MUSIC_PAGE_TYPE_PLAYLIST" -> SearchContentType.PLAYLIST
            videoId != null -> SearchContentType.SONG
            browseId?.startsWith("MPRE") == true -> SearchContentType.ALBUM
            browseId?.startsWith("UC") == true -> SearchContentType.ARTIST
            else -> SearchContentType.PLAYLIST
        }

        val thumb = extractHighestResThumb(
            renderer.optJSONObject("thumbnailRenderer")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
        )
        val id = videoId ?: browseId ?: title.hashCode().toString()
        return DiscoveryItem(
            id = id,
            title = title,
            subtitle = subtitle.ifBlank { contentType.name.lowercase().replaceFirstChar { it.uppercase() } },
            thumbnailUrl = thumb,
            contentType = contentType,
            browseId = browseId,
            videoId = videoId,
            playlistId = watch?.optString("playlistId")?.takeIf { it.isNotBlank() }
        )
    }

    private fun extractRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun extractHighestResThumb(thumbnailObj: JSONObject?): String? {
        val list = thumbnailObj?.optJSONArray("thumbnails") ?: return null
        if (list.length() == 0) return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val url = item.optString("url")
            val width = item.optInt("width", 0)
            if (url.isNotBlank() && width >= bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun extractContinuationToken(continuations: JSONArray?): String? {
        if (continuations == null) return null
        for (i in 0 until continuations.length()) {
            val token = continuations.optJSONObject(i)
                ?.optJSONObject("nextContinuationData")
                ?.optString("continuation")
            if (!token.isNullOrBlank()) return token
        }
        return null
    }

    private fun findFirstContinuationToken(root: JSONObject): String? {
        val list = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "nextContinuationData", list)
        return list.firstOrNull()?.optString("continuation")?.takeIf { it.isNotBlank() }
    }

    private fun collectObjectsByKey(node: Any?, targetKey: String, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    node.optJSONObject(targetKey)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != targetKey) {
                        collectObjectsByKey(node.opt(key), targetKey, out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectObjectsByKey(node.opt(i), targetKey, out)
                }
            }
        }
    }
}
