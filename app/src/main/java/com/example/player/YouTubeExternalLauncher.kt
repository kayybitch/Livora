package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.model.DiscoveryItem

object YouTubeExternalLauncher {

    fun openInOfficialYouTube(context: Context, item: DiscoveryItem) {
        val url = when {
            !item.videoId.isNullOrBlank() -> "https://music.youtube.com/watch?v=${item.videoId}"
            !item.browseId.isNullOrBlank() && item.browseId.startsWith("UC") ->
                "https://music.youtube.com/channel/${item.browseId}"
            !item.browseId.isNullOrBlank() ->
                "https://music.youtube.com/browse/${item.browseId}"
            !item.playlistId.isNullOrBlank() ->
                "https://music.youtube.com/playlist?list=${item.playlistId}"
            else -> "https://music.youtube.com/search?q=${Uri.encode(item.title)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
