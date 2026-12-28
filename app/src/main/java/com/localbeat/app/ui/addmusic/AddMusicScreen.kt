package com.localbeat.app.ui.addmusic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.localbeat.app.R
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.BatLogo
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.OnAccentBlack
import com.localbeat.app.core.designsystem.PureBlack
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.model.ScanProgress
import com.localbeat.app.domain.model.ScanStatus

@Composable
fun AddMusicScreen(
    scanProgress: ScanProgress,
    onBack: () -> Unit,
    onScanStorage: () -> Unit,
    onChooseFolder: () -> Unit,
    onCancelScan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = stringResource(R.string.add_music_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (scanProgress.status == ScanStatus.SCANNING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(72.dp),
                    color = AccentWhite,
                    trackColor = HairlineBorder,
                    strokeWidth = 4.dp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.scanning_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scanning_found, scanProgress.foundCount),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
                if (scanProgress.skippedCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.skipped_files_info, scanProgress.skippedCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                OutlinedButton(
                    onClick = onCancelScan,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            } else {
                val showEmptyResult = scanProgress.status == ScanStatus.COMPLETED && scanProgress.foundCount == 0
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(SurfaceCard)
                        .border(1.dp, HairlineBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    BatLogo(modifier = Modifier.size(58.dp), tint = TextPrimary)
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(
                        if (showEmptyResult) R.string.no_music_found else R.string.add_music_title
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        if (showEmptyResult) R.string.no_music_found_subtitle else R.string.add_music_subtitle
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                if (scanProgress.status == ScanStatus.COMPLETED && scanProgress.foundCount > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.scan_complete, scanProgress.foundCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentWhite
                    )
                }
                if (scanProgress.status == ScanStatus.ERROR && !scanProgress.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = scanProgress.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
                if (scanProgress.skippedCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.skipped_files_info, scanProgress.skippedCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = onScanStorage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentWhite,
                        contentColor = OnAccentBlack
                    ),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_scan_storage),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = OnAccentBlack
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onChooseFolder,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_choose_folder),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.supported_formats),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )
    }
}
