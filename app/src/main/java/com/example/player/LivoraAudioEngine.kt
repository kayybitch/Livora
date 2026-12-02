package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.local.PreferencesDataStore
import com.example.domain.model.AudioEngineState
import com.example.domain.model.EqualizerBandState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LivoraAudioEngine(private val preferencesDataStore: PreferencesDataStore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(AudioEngineState())
    val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        scope.launch {
            val saved = preferencesDataStore.audioEffectPreferencesFlow.first()
            initEffects(audioSessionId, saved)
        }
    }

    private fun initEffects(
        sessionId: Int,
        saved: com.example.data.local.AudioEffectPreferences
    ) {
        var eqSupported = false
        val presets = mutableListOf<String>()
        val bands = mutableListOf<EqualizerBandState>()
        var selectedPreset = saved.selectedPresetIndex

        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            eqSupported = true

            val numPresets = eq.numberOfPresets.toInt()
            for (i in 0 until numPresets) {
                presets.add(eq.getPresetName(i.toShort()).toString())
            }

            if (selectedPreset in 0 until numPresets) {
                eq.usePreset(selectedPreset.toShort())
            } else if (saved.customBandLevels.isNotEmpty()) {
                val range = eq.bandLevelRange
                saved.customBandLevels.forEachIndexed { idx, level ->
                    if (idx < eq.numberOfBands) {
                        eq.setBandLevel(
                            idx.toShort(),
                            level.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
                        )
                    }
                }
                selectedPreset = -1
            }

            eq.enabled = saved.equalizerEnabled
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (b in 0 until eq.numberOfBands.toInt()) {
                bands.add(
                    EqualizerBandState(
                        index = b,
                        centerFreqHz = eq.getCenterFreq(b.toShort()) / 1000,
                        levelMb = eq.getBandLevel(b.toShort()).toInt(),
                        minLevelMb = minMb,
                        maxLevelMb = maxMb
                    )
                )
            }
        }

        var bassSupported = false
        runCatching {
            val bass = BassBoost(0, sessionId)
            bassBoost = bass
            bassSupported = bass.strengthSupported
            if (bassSupported) {
                val strength = saved.bassBoostStrength.coerceIn(0, 1000)
                bass.setStrength(strength.toShort())
                bass.enabled = saved.equalizerEnabled && strength > 0
            }
        }

        var virtSupported = false
        runCatching {
            val virt = Virtualizer(0, sessionId)
            virtualizer = virt
            virtSupported = virt.strengthSupported
            if (virtSupported) {
                val strength = saved.virtualizerStrength.coerceIn(0, 1000)
                virt.setStrength(strength.toShort())
                virt.enabled = saved.equalizerEnabled && strength > 0
            }
        }

        _state.value = AudioEngineState(
            isSupported = eqSupported,
            isEqualizerEnabled = saved.equalizerEnabled && eqSupported,
            presets = presets,
            selectedPresetIndex = selectedPreset,
            bands = bands,
            isBassBoostSupported = bassSupported,
            bassBoostStrength = saved.bassBoostStrength.coerceIn(0, 1000),
            isVirtualizerSupported = virtSupported,
            virtualizerStrength = saved.virtualizerStrength.coerceIn(0, 1000),
            audioSessionId = sessionId
        )
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching {
            bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0
        }
        runCatching {
            virtualizer?.enabled = enabled && _state.value.virtualizerStrength > 0
        }
        _state.value = _state.value.copy(isEqualizerEnabled = enabled)
        persistState()
    }

    fun selectPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        if (presetIndex !in 0 until eq.numberOfPresets.toInt()) return
        runCatching {
            eq.usePreset(presetIndex.toShort())
            val updatedBands = refreshBands(eq)
            _state.value = _state.value.copy(
                selectedPresetIndex = presetIndex,
                bands = updatedBands,
                isEqualizerEnabled = true
            )
            eq.enabled = true
            persistState()
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val eq = equalizer ?: return
        val band = _state.value.bands.getOrNull(bandIndex) ?: return
        val clamped = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
        runCatching {
            eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
            val updated = _state.value.bands.map {
                if (it.index == bandIndex) it.copy(levelMb = clamped) else it
            }
            _state.value = _state.value.copy(
                selectedPresetIndex = -1,
                bands = updated,
                isEqualizerEnabled = true
            )
            eq.enabled = true
            persistState()
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let {
                it.setStrength(clamped.toShort())
                it.enabled = _state.value.isEqualizerEnabled && clamped > 0
            }
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
        persistState()
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.let {
                it.setStrength(clamped.toShort())
                it.enabled = _state.value.isEqualizerEnabled && clamped > 0
            }
        }
        _state.value = _state.value.copy(virtualizerStrength = clamped)
        persistState()
    }

    fun resetEffects() {
        val eq = equalizer
        val updatedBands = if (eq != null) {
            _state.value.bands.map { band ->
                runCatching { eq.setBandLevel(band.index.toShort(), 0) }
                band.copy(levelMb = 0)
            }
        } else _state.value.bands
        runCatching { bassBoost?.setStrength(0) }
        runCatching { virtualizer?.setStrength(0) }
        _state.value = _state.value.copy(
            selectedPresetIndex = -1,
            bands = updatedBands,
            bassBoostStrength = 0,
            virtualizerStrength = 0
        )
        persistState()
    }

    private fun refreshBands(eq: Equalizer): List<EqualizerBandState> {
        val range = eq.bandLevelRange
        val minMb = range[0].toInt()
        val maxMb = range[1].toInt()
        return (0 until eq.numberOfBands.toInt()).map { b ->
            EqualizerBandState(
                index = b,
                centerFreqHz = eq.getCenterFreq(b.toShort()) / 1000,
                levelMb = eq.getBandLevel(b.toShort()).toInt(),
                minLevelMb = minMb,
                maxLevelMb = maxMb
            )
        }
    }

    private fun persistState() {
        val current = _state.value
        scope.launch {
            preferencesDataStore.saveAudioEffectPreferences(
                equalizerEnabled = current.isEqualizerEnabled,
                selectedPresetIndex = current.selectedPresetIndex,
                bandLevels = current.bands.map { it.levelMb },
                bassBoostStrength = current.bassBoostStrength,
                virtualizerStrength = current.virtualizerStrength
            )
        }
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}
