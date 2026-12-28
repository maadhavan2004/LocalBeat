package com.localbeat.app.ui.library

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localbeat.app.R
import com.localbeat.app.core.designsystem.AccentWhite
import com.localbeat.app.core.designsystem.AlbumArt
import com.localbeat.app.core.designsystem.HairlineBorder
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.SurfaceElevated
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.model.Movie
import com.localbeat.app.domain.model.Track
import com.localbeat.app.ui.components.TrackRow

private val libraryTabs = listOf(
    R.string.tab_songs,
    R.string.tab_movies,
    R.string.tab_albums,
    R.string.tab_artists,
    R.string.tab_genres
)

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    movies: List<Movie>,
    currentTrackId: Long?,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    onRescanClick: () -> Unit,
    onMovieClick: (Long) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditMetadata: (Track) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }

    val albums = remember(tracks) {
        tracks.groupBy { it.album?.takeIf { a -> a.isNotBlank() } ?: "Unknown Album" }
            .entries.sortedByDescending { it.value.size }
    }
    val artists = remember(tracks) {
        tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .entries.sortedByDescending { it.value.size }
    }
    val genres = remember(tracks) {
        tracks.groupBy { it.genre?.takeIf { g -> g.isNotBlank() } ?: "Uncategorized" }
            .entries.sortedByDescending { it.value.size }
    }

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
                text = stringResource(R.string.nav_library),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Row {
                IconButton(onClick = onSearchClick, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = TextPrimary
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = TextPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nav_equalizer), color = TextPrimary) },
                            onClick = {
                                menuExpanded = false
                                onEqualizerClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rescan_library), color = TextPrimary) },
                            onClick = {
                                menuExpanded = false
                                onRescanClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nav_settings), color = TextPrimary) },
                            onClick = {
                                menuExpanded = false
                                onSettingsClick()
                            }
                        )
                    }
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = AccentWhite,
            edgePadding = 16.dp,
            indicator = { tabPositions ->
                SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = AccentWhite
                )
            }
        ) {
            libraryTabs.forEachIndexed { index, titleRes ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = stringResource(titleRes),
                            color = if (selectedTab == index) TextPrimary else TextSecondary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                // SONGS TAB (flat track list)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp)
                ) {
                    itemsIndexed(tracks, key = { _, t -> "lib_song_${t.id}" }) { index, track ->
                        TrackRow(
                            track = track,
                            isCurrentTrack = track.id == currentTrackId,
                            onClick = { onPlayTracks(tracks, index) },
                            onToggleLike = { onToggleLike(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onEditMetadata = { onEditMetadata(track) }
                        )
                    }
                }
            }

            1 -> {
                // MOVIES TAB (grouped Movie cards only — never mixed with Artists)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(movies, key = { "movie_card_${it.id}" }) { movie ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceCard)
                                .border(0.5.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .clickable { onMovieClick(movie.id) }
                                .padding(10.dp)
                        ) {
                            AlbumArt(
                                contentUri = movie.artworkUri,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                cornerRadius = 8.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = movie.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (movie.trackCount == 1) {
                                    stringResource(R.string.single_track_format)
                                } else {
                                    stringResource(R.string.track_count_format, movie.trackCount)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            2 -> {
                // ALBUMS TAB
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(albums, key = { "album_${it.key}" }) { entry ->
                        GroupListCard(
                            title = entry.key,
                            subtitle = stringResource(R.string.track_count_format, entry.value.size),
                            icon = { Icon(Icons.Rounded.Album, contentDescription = null, tint = TextPrimary) },
                            onClick = { onPlayTracks(entry.value, 0) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }

            3 -> {
                // ARTISTS TAB
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(artists, key = { "artist_${it.key}" }) { entry ->
                        GroupListCard(
                            title = entry.key,
                            subtitle = stringResource(R.string.track_count_format, entry.value.size),
                            icon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = TextPrimary) },
                            onClick = { onPlayTracks(entry.value, 0) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }

            4 -> {
                // GENRES TAB
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(genres, key = { "genre_${it.key}" }) { entry ->
                        GroupListCard(
                            title = entry.key,
                            subtitle = stringResource(R.string.track_count_format, entry.value.size),
                            icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = TextPrimary) },
                            onClick = { onPlayTracks(entry.value, 0) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GroupListCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceCard)
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}
