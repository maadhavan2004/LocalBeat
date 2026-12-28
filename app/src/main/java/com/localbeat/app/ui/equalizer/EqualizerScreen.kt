package com.localbeat.app.ui.equalizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.localbeat.app.R
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.OnAccentBlack
import com.localbeat.app.core.designsystem.PureBlack
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.model.EqPreset
import com.localbeat.app.playback.effects.AudioEffectsState

@Composable
fun EqualizerScreen(
    state: AudioEffectsState,
    presets: List<EqPreset>,
    onBack: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Boolean, Int) -> Unit,
    onVirtualizerToggle: (Boolean) -> Unit,
    onLoudnessToggle: (Boolean) -> Unit
) {
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = OnAccentBlack,
        checkedTrackColor = AccentWhite,
        uncheckedThumbColor = TextSecondary,
        uncheckedTrackColor = SurfaceCard,
        uncheckedBorderColor = HairlineBorder
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.equalizer_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
            Switch(
                checked = state.masterEnabled,
                onCheckedChange = onToggleMaster,
                colors = switchColors,
                modifier = Modifier.padding(end = 12.dp)
            )
        }

        if (state.hardwareWarning) {
            Text(
                text = stringResource(R.string.eq_unsupported),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(0.5.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presets, key = { it.name }) { preset ->
                val selected = preset.name.equals(state.activePresetName, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = {
                        Text(
                            text = preset.name,
                            color = if (selected) OnAccentBlack else TextPrimary
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentWhite,
                        containerColor = SurfaceCard
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = HairlineBorder,
                        selectedBorderColor = AccentWhite
                    )
                )
            }
        }

        // 5-band Equalizer card (Normal starts strictly flat at 0dB)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.bandLevelsMb.forEachIndexed { index, levelMb ->
                val label = state.bandFreqLabels.getOrElse(index) { "Band ${index + 1}" }
                val dbText = "${if (levelMb > 0) "+" else ""}${levelMb / 100} dB"
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text(dbText, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Slider(
                        value = levelMb.toFloat(),
                        onValueChange = { onBandChange(index, it.toInt()) },
                        valueRange = state.bandRangeMinMb.toFloat()..state.bandRangeMaxMb.toFloat(),
                        enabled = state.masterEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = AccentWhite,
                            activeTrackColor = AccentWhite,
                            inactiveTrackColor = HairlineBorder
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bass Boost
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.bass_boost), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Switch(
                    checked = state.bassBoostEnabled,
                    enabled = state.masterEnabled,
                    onCheckedChange = { onBassBoostChange(it, state.bassBoostStrength) },
                    colors = switchColors
                )
            }
            Slider(
                value = state.bassBoostStrength.toFloat(),
                onValueChange = { onBassBoostChange(state.bassBoostEnabled, it.toInt()) },
                valueRange = 0f..1000f,
                enabled = state.masterEnabled && state.bassBoostEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = AccentWhite,
                    activeTrackColor = AccentWhite,
                    inactiveTrackColor = HairlineBorder
                )
            )
        }

        // Virtualizer toggle
        EffectToggleRow(
            title = stringResource(R.string.virtualizer),
            checked = state.virtualizerEnabled,
            enabled = state.masterEnabled,
            switchColors = switchColors,
            onCheckedChange = onVirtualizerToggle
        )

        // Loudness toggle
        EffectToggleRow(
            title = stringResource(R.string.loudness_enhancer),
            checked = state.loudnessEnabled,
            enabled = state.masterEnabled,
            switchColors = switchColors,
            onCheckedChange = onLoudnessToggle
        )
    }
}

@Composable
private fun EffectToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    switchColors: androidx.compose.material3.SwitchColors,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = switchColors
        )
    }
}
