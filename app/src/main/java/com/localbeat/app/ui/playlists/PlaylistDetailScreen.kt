package com.localbeat.app.ui.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.localbeat.app.R
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.OnAccentBlack
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.SurfaceElevated
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.model.Track
import com.localbeat.app.ui.components.TrackRow

@Composable
fun PlaylistDetailScreen(
    title: String,
    isEditable: Boolean,
    isPinned: Boolean,
    tracks: List<Track>,
    currentTrackId: Long?,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onRemoveTrack: ((Track) -> Unit)? = null,
    onRename: ((String) -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renameDialogOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        item(key = "pl_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                if (isEditable) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = TextPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = SurfaceElevated
                        ) {
                            if (onRename != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename_playlist), color = TextPrimary) },
                                    onClick = {
                                        menuOpen = false
                                        renameDialogOpen = true
                                    }
                                )
                            }
                            if (onTogglePin != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(if (isPinned) R.string.unpin_playlist else R.string.pin_playlist),
                                            color = TextPrimary
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onTogglePin()
                                    }
                                )
                            }
                            if (onDelete != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete_playlist), color = TextPrimary) },
                                    onClick = {
                                        menuOpen = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.track_count_format, tracks.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks, 0) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentWhite,
                            contentColor = OnAccentBlack
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = OnAccentBlack)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All", color = OnAccentBlack)
                    }
                    OutlinedButton(
                        onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks.shuffled(), 0) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", color = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (tracks.isEmpty()) {
            item(key = "pl_empty") {
                Text(
                    text = stringResource(R.string.empty_playlist),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 32.dp)
                )
            }
        } else {
            itemsIndexed(tracks, key = { _, t -> "plt_${t.id}" }) { index, track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    onClick = { onPlayTracks(tracks, index) },
                    onToggleLike = { onToggleLike(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onRemove = onRemoveTrack?.let { cb -> { cb(track) } }
                )
            }
        }
    }

    if (renameDialogOpen && onRename != null) {
        var newName by remember(title) { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { renameDialogOpen = false },
            containerColor = SurfaceCard,
            title = { Text(stringResource(R.string.rename_playlist), color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentWhite,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) onRename(newName)
                        renameDialogOpen = false
                    }
                ) {
                    Text(stringResource(R.string.save), color = AccentWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogOpen = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            }
        )
    }
}
