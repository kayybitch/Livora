package com.example.repository

import com.example.data.local.PreferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val dataStore: PreferencesDataStore) {
    val settings: Flow<AppSettings> = dataStore.settingsFlow

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.setThemeMode(mode)
    suspend fun setUserProfile(name: String, tagline: String) = dataStore.setUserProfile(name, tagline)
    suspend fun setLyricsFontSize(sizeSp: Float) = dataStore.setLyricsFontSize(sizeSp)
    suspend fun setGaplessPlayback(enabled: Boolean) = dataStore.setGaplessPlayback(enabled)
    suspend fun setPauseOnAudioFocusLoss(enabled: Boolean) = dataStore.setPauseOnAudioFocusLoss(enabled)
    suspend fun setCrossfadeSeconds(seconds: Int) = dataStore.setCrossfadeSeconds(seconds)
    suspend fun setInnerTubeEnabled(enabled: Boolean) = dataStore.setInnerTubeEnabled(enabled)
    suspend fun setCustomBackendUrl(url: String) = dataStore.setCustomBackendUrl(url)
}
