package com.example.presentation.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.components.LiquidGlassSurface
import com.example.ui.theme.LocalLivoraColors
import com.example.utils.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.audioEngineState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("equalizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("LIVORA Audio Engine", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (state.isSupported) "Hardware AudioEffect active" else "Start local audio playback to initialize AudioEffect",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.mutedText
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { viewModel.resetAudioEffects() }) {
                        Text("Reset")
                    }
                    Switch(
                        checked = state.isEqualizerEnabled,
                        onCheckedChange = { viewModel.setEqualizerEnabled(it) },
                        enabled = state.isSupported,
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }
            }

            if (state.presets.isNotEmpty()) {
                Text("Presets", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    itemsIndexed(state.presets) { index, name ->
                        FilterChip(
                            selected = state.selectedPresetIndex == index,
                            onClick = { viewModel.selectPreset(index) },
                            label = { Text(name) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.selectedPresetIndex == -1,
                            onClick = { },
                            label = { Text("Custom") }
                        )
                    }
                }
            }

            if (state.bands.isNotEmpty()) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Graphic Equalizer Bands", style = MaterialTheme.typography.titleSmall)
                        state.bands.forEach { band ->
                            val dbValue = band.levelMb / 100f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = TimeFormatter.formatFrequency(band.centerFreqHz),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.weight(0.22f)
                                )
                                Slider(
                                    value = band.levelMb.toFloat(),
                                    onValueChange = { viewModel.setBandLevel(band.index, it.toInt()) },
                                    valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                                    enabled = state.isSupported,
                                    modifier = Modifier.weight(0.6f)
                                )
                                Text(
                                    text = "${if (dbValue >= 0) "+" else ""}${dbValue.toInt()}dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.silverAccent,
                                    modifier = Modifier.weight(0.18f)
                                )
                            }
                        }
                    }
                }
            }

            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Spatial & Low-End Enhancement", style = MaterialTheme.typography.titleSmall)

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bass Boost", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (state.isBassBoostSupported) "${state.bassBoostStrength / 10}%" else "Unsupported",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.silverAccent
                            )
                        }
                        Slider(
                            value = state.bassBoostStrength.toFloat(),
                            onValueChange = { viewModel.setBassBoost(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = state.isBassBoostSupported
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Virtualizer (3D Stage)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (state.isVirtualizerSupported) "${state.virtualizerStrength / 10}%" else "Unsupported",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.silverAccent
                            )
                        }
                        Slider(
                            value = state.virtualizerStrength.toFloat(),
                            onValueChange = { viewModel.setVirtualizer(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = state.isVirtualizerSupported
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
