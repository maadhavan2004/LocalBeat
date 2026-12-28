package com.localbeat.app.ui.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localbeat.app.R
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.SurfaceElevated
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.model.Playlist

@Composable
fun PlaylistsScreen(
    likedCount: Int,
    workoutCount: Int,
    moviesCount: Int,
    chillCount: Int,
    focusCount: Int,
    userPlaylists: List<Playlist>,
    onSearchClick: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenSmartPlaylist: (String) -> Unit,
    onOpenMoviesTab: () -> Unit,
    onOpenPlaylist: (Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nav_playlists),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Row {
                IconButton(onClick = onSearchClick, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = TextPrimary)
                }
                IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.create_playlist), tint = TextPrimary)
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "card_create") {
                PlaylistGridCard(
                    title = stringResource(R.string.create_playlist),
                    subtitle = "Custom mix",
                    icon = Icons.Rounded.Add,
                    pinned = false,
                    onClick = { showCreateDialog = true }
                )
            }
            item(key = "card_liked") {
                PlaylistGridCard(
                    title = stringResource(R.string.liked_songs),
                    subtitle = stringResource(R.string.track_count_format, likedCount),
                    icon = Icons.Rounded.Favorite,
                    pinned = true,
                    onClick = { onOpenSmartPlaylist("liked") }
                )
            }
            item(key = "card_workout") {
                PlaylistGridCard(
                    title = stringResource(R.string.playlist_workout),
                    subtitle = stringResource(R.string.track_count_format, workoutCount),
                    icon = Icons.Rounded.FitnessCenter,
                    pinned = false,
                    onClick = { onOpenSmartPlaylist("workout") }
                )
            }
            item(key = "card_movies") {
                PlaylistGridCard(
                    title = stringResource(R.string.playlist_movies),
                    subtitle = "$moviesCount movies",
                    icon = Icons.Rounded.Movie,
                    pinned = false,
                    onClick = onOpenMoviesTab
                )
            }
            item(key = "card_chill") {
                PlaylistGridCard(
                    title = stringResource(R.string.playlist_chill),
                    subtitle = stringResource(R.string.track_count_format, chillCount),
                    icon = Icons.Rounded.SelfImprovement,
                    pinned = false,
                    onClick = { onOpenSmartPlaylist("chill") }
                )
            }
            item(key = "card_focus") {
                PlaylistGridCard(
                    title = stringResource(R.string.playlist_focus),
                    subtitle = stringResource(R.string.track_count_format, focusCount),
                    icon = Icons.Rounded.CenterFocusStrong,
                    pinned = false,
                    onClick = { onOpenSmartPlaylist("focus") }
                )
            }
            items(userPlaylists, key = { "upl_${it.id}" }) { playlist ->
                PlaylistGridCard(
                    title = playlist.name,
                    subtitle = stringResource(R.string.track_count_format, playlist.trackCount),
                    icon = Icons.Rounded.QueueMusic,
                    pinned = playlist.isPinned,
                    onClick = { onOpenPlaylist(playlist.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = SurfaceCard,
            title = { Text(stringResource(R.string.create_playlist), color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentWhite,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = AccentWhite,
                        unfocusedLabelColor = TextSecondary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) onCreatePlaylist(name)
                        showCreateDialog = false
                    }
                ) {
                    Text(stringResource(R.string.create), color = AccentWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlaylistGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    pinned: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = AccentWhite, modifier = Modifier.size(22.dp))
            }
            if (pinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
