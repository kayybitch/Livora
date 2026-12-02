package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.livoraDataStore by preferencesDataStore(name = "livora_settings")

data class AudioEffectPreferences(
    val equalizerEnabled: Boolean = false,
    val selectedPresetIndex: Int = -1,
    val customBandLevels: List<Int> = emptyList(),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
)

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_TAGLINE = stringPreferencesKey("user_tagline")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val PAUSE_ON_AUDIO_FOCUS_LOSS = booleanPreferencesKey("pause_on_audio_focus_loss")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val INNERTUBE_ENABLED = booleanPreferencesKey("innertube_enabled")
        val CUSTOM_BACKEND_URL = stringPreferencesKey("custom_backend_url")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_CUSTOM_BANDS = stringPreferencesKey("eq_custom_bands")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
    }

    val settingsFlow: Flow<AppSettings> = context.livoraDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.DARK)
        AppSettings(
            themeMode = themeMode,
            userName = prefs[Keys.USER_NAME] ?: "Music Listener",
            userTagline = prefs[Keys.USER_TAGLINE] ?: "Hi-Res Audio Enthusiast",
            lyricsFontSizeSp = prefs[Keys.LYRICS_FONT_SIZE] ?: 22f,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            pauseOnAudioFocusLoss = prefs[Keys.PAUSE_ON_AUDIO_FOCUS_LOSS] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            innerTubeEnabled = prefs[Keys.INNERTUBE_ENABLED] ?: true,
            customBackendUrl = prefs[Keys.CUSTOM_BACKEND_URL] ?: ""
        )
    }

    val audioEffectPreferencesFlow: Flow<AudioEffectPreferences> = context.livoraDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_CUSTOM_BANDS].orEmpty()
        val bands = if (rawBands.isBlank()) {
            emptyList()
        } else {
            rawBands.split(",").mapNotNull { it.toIntOrNull() }
        }
        AudioEffectPreferences(
            equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            selectedPresetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: -1,
            customBandLevels = bands,
            bassBoostStrength = prefs[Keys.BASS_BOOST_STRENGTH] ?: 0,
            virtualizerStrength = prefs[Keys.VIRTUALIZER_STRENGTH] ?: 0
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.livoraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUserProfile(name: String, tagline: String) {
        context.livoraDataStore.edit {
            it[Keys.USER_NAME] = name.ifBlank { "Music Listener" }
            it[Keys.USER_TAGLINE] = tagline.ifBlank { "Hi-Res Audio Enthusiast" }
        }
    }

    suspend fun setLyricsFontSize(sizeSp: Float) {
        context.livoraDataStore.edit { it[Keys.LYRICS_FONT_SIZE] = sizeSp.coerceIn(14f, 34f) }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.livoraDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setPauseOnAudioFocusLoss(enabled: Boolean) {
        context.livoraDataStore.edit { it[Keys.PAUSE_ON_AUDIO_FOCUS_LOSS] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.livoraDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun setInnerTubeEnabled(enabled: Boolean) {
        context.livoraDataStore.edit { it[Keys.INNERTUBE_ENABLED] = enabled }
    }

    suspend fun setCustomBackendUrl(url: String) {
        context.livoraDataStore.edit { it[Keys.CUSTOM_BACKEND_URL] = url.trim() }
    }

    suspend fun saveAudioEffectPreferences(
        equalizerEnabled: Boolean,
        selectedPresetIndex: Int,
        bandLevels: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ) {
        context.livoraDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = equalizerEnabled
            prefs[Keys.EQ_PRESET_INDEX] = selectedPresetIndex
            prefs[Keys.EQ_CUSTOM_BANDS] = bandLevels.joinToString(",")
            prefs[Keys.BASS_BOOST_STRENGTH] = bassBoostStrength
            prefs[Keys.VIRTUALIZER_STRENGTH] = virtualizerStrength
        }
    }
}
