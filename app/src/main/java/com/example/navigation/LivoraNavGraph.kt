package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface LivoraRoute {
    @Serializable data object Home : LivoraRoute
    @Serializable data object Search : LivoraRoute
    @Serializable data object Library : LivoraRoute
    @Serializable data object DeveloperProfile : LivoraRoute
    @Serializable data class PlaylistDetail(val playlistId: Long) : LivoraRoute
    @Serializable data object FullPlayer : LivoraRoute
    @Serializable data object Lyrics : LivoraRoute
}
