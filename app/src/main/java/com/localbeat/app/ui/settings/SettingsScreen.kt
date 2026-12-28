package com.localbeat.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.localbeat.app.BuildConfig
import com.localbeat.app.R
import com.localbeat.app.core.common.formatBytes
import com.localbeat.app.core.common.formatDuration
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.OnAccentBlack
import com.localbeat.app.core.designsystem.PureBlack
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.data.local.datastore.UserPreferences
import com.localbeat.app.domain.model.ListeningStats
import com.localbeat.app.domain.model.StorageStats

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    storageStats: StorageStats,
    listeningStats: ListeningStats,
    trackCount: Int,
    onBack: () -> Unit,
    onToggleAutoCategorize: (Boolean) -> Unit,
    onToggleAudioEnhancements: (Boolean) -> Unit,
    onTogglePureBlack: (Boolean) -> Unit,
    onRescanClick: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    var showLicensesDialog by remember { mutableStateOf(false) }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TextPrimary
                )
            }
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        // Storage Info card (accurate StatFs ratios)
        SettingsCard {
            Text(
                text = stringResource(R.string.storage_info),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { storageStats.usedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AccentWhite,
                trackColor = HairlineBorder
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatBytes(storageStats.usedBytes)} / ${formatBytes(storageStats.totalBytes)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.track_count_format, trackCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        // Offline Listening Recap card
        SettingsCard {
            Text(
                text = stringResource(R.string.listening_stats),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${listeningStats.totalPlays} plays • ${formatDuration(listeningStats.totalMsListened)} listened",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (listeningStats.topTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Top track: ${listeningStats.topTracks.first().title}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
            }
        }

        // Auto Categorization Toggle
        SettingsToggleCard(
            title = stringResource(R.string.auto_categorization),
            subtitle = stringResource(R.string.auto_categorization_desc),
            checked = preferences.autoCategorizationEnabled,
            switchColors = switchColors,
            onCheckedChange = onToggleAutoCategorize
        )

        // Audio Enhancements Toggle
        SettingsToggleCard(
            title = stringResource(R.string.audio_enhancements),
            subtitle = stringResource(R.string.audio_enhancements_desc),
            checked = preferences.audioEnhancementsEnabled,
            switchColors = switchColors,
            onCheckedChange = onToggleAudioEnhancements
        )

        // Theme Mode Toggle
        SettingsToggleCard(
            title = stringResource(R.string.appearance),
            subtitle = stringResource(
                if (preferences.pureBlackTheme) R.string.theme_pure_black else R.string.theme_standard_dark
            ),
            checked = preferences.pureBlackTheme,
            switchColors = switchColors,
            onCheckedChange = onTogglePureBlack
        )

        // Quick actions
        SettingsActionCard(
            title = stringResource(R.string.nav_equalizer),
            subtitle = "5-band EQ, Bass Boost, Virtualizer, Loudness",
            onClick = onOpenEqualizer
        )
        SettingsActionCard(
            title = stringResource(R.string.rescan_library),
            subtitle = "Re-index device storage and saved folders",
            onClick = onRescanClick
        )
        SettingsActionCard(
            title = stringResource(R.string.open_source_licenses),
            subtitle = "Jetpack Compose, Media3, Room, Hilt, Coil 3",
            onClick = { showLicensesDialog = true }
        )

        // About LocalBeat
        SettingsCard {
            Text(
                text = "${stringResource(R.string.about_localbeat)} v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = SurfaceCard,
            title = { Text(stringResource(R.string.open_source_licenses), color = TextPrimary) },
            text = {
                Text(
                    text = "LocalBeat uses open-source libraries under the Apache License 2.0:\n\n" +
                        "• AndroidX Jetpack Compose & Material 3\n" +
                        "• AndroidX Media3 (ExoPlayer & Session)\n" +
                        "• AndroidX Room & DataStore\n" +
                        "• Dagger Hilt\n" +
                        "• Coil 3\n" +
                        "• Kotlin Coroutines",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text(stringResource(R.string.ok), color = AccentWhite)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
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
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = switchColors)
    }
}

@Composable
private fun SettingsActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}
