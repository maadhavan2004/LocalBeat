package com.localbeat.app.ui.library

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.localbeat.app.core.designsystem.OnAccentBlack
import com.localbeat.app.core.designsystem.SurfaceCard
import com.localbeat.app.core.designsystem.SurfaceElevated
import com.localbeat.app.core.designsystem.TextPrimary
import com.localbeat.app.core.designsystem.TextSecondary
import com.localbeat.app.domain.categorizer.MovieCategorizerEngine
import com.localbeat.app.domain.model.Movie
import com.localbeat.app.domain.model.Track
import com.localbeat.app.ui.components.TrackRow
import java.util.Locale

private val libraryTabs = listOf(
    R.string.tab_songs,
    R.string.tab_movies,
    R.string.tab_albums,
    R.string.tab_artists,
    R.string.tab_genres
)

private enum class SongSortOrder(val label: String) {
    TITLE("A–Z"),
    RECENT("Recently Added"),
    PLAYS("Most Played")
}

private data class SelectedGroup(
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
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
    var songSort by rememberSaveable { mutableStateOf(SongSortOrder.TITLE) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf<SelectedGroup?>(null) }

    // If user drilled into an Album / Artist / Genre group, display its full track list cleanly
    selectedGroup?.let { group ->
        GroupDetailView(
            group = group,
            currentTrackId = currentTrackId,
            onBack = { selectedGroup = null },
            onPlayTracks = onPlayTracks,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onEditMetadata = onEditMetadata
        )
        return
    }

    val sortedTracks = remember(tracks, songSort) {
        when (songSort) {
            SongSortOrder.TITLE -> tracks.sortedBy { it.title.lowercase(Locale.ROOT) }
            SongSortOrder.RECENT -> tracks.sortedByDescending { it.dateAdded }
            SongSortOrder.PLAYS -> tracks.sortedWith(
                compareByDescending<Track> { it.playCount }.thenBy { it.title.lowercase(Locale.ROOT) }
            )
        }
    }

    val sortedMovies = remember(movies) {
        movies.sortedWith(
            compareBy<Movie> { if (it.normalizedName == "unknown movie") 1 else 0 }
                .thenByDescending { it.trackCount }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    val albums = remember(tracks) {
        val map = LinkedHashMap<String, Pair<String, MutableList<Track>>>()
        tracks.forEach { track ->
            val cleanAlbum = track.album
                ?.let { MovieCategorizerEngine.stripNoise(it) }
                ?.takeIf { it.length >= 2 }
                ?: "Unknown Album"
            val key = cleanAlbum.lowercase(Locale.ROOT)
            val entry = map.getOrPut(key) { cleanAlbum to mutableListOf() }
            entry.second.add(track)
        }
        map.values
            .map { it.first to it.second.sortedBy { t -> t.title.lowercase(Locale.ROOT) } }
            .sortedWith(
                compareBy<Pair<String, List<Track>>> { if (it.first.equals("Unknown Album", true)) 1 else 0 }
                    .thenByDescending { it.second.size }
                    .thenBy { it.first.lowercase(Locale.ROOT) }
            )
    }

    val artists = remember(tracks) {
        val map = LinkedHashMap<String, Pair<String, MutableList<Track>>>()
        tracks.forEach { track ->
            val split = MovieCategorizerEngine.splitArtists(track.artist)
            split.forEach { artistName ->
                val key = artistName.lowercase(Locale.ROOT)
                val entry = map.getOrPut(key) { artistName to mutableListOf() }
                entry.second.add(track)
            }
        }
        map.values
            .map { it.first to it.second.sortedBy { t -> t.title.lowercase(Locale.ROOT) } }
            .sortedWith(
                compareBy<Pair<String, List<Track>>> { if (it.first.equals(MovieCategorizerEngine.UNKNOWN_ARTIST, true)) 1 else 0 }
                    .thenByDescending { it.second.size }
                    .thenBy { it.first.lowercase(Locale.ROOT) }
            )
    }

    val genres = remember(tracks) {
        val map = LinkedHashMap<String, Pair<String, MutableList<Track>>>()
        tracks.forEach { track ->
            val cleanGenre = track.genre?.trim()?.takeIf { it.isNotBlank() } ?: "Uncategorized"
            val key = cleanGenre.lowercase(Locale.ROOT)
            val entry = map.getOrPut(key) { cleanGenre to mutableListOf() }
            entry.second.add(track)
        }
        map.values
            .map { it.first to it.second.sortedBy { t -> t.title.lowercase(Locale.ROOT) } }
            .sortedWith(
                compareBy<Pair<String, List<Track>>> { if (it.first.equals("Uncategorized", true)) 1 else 0 }
                    .thenByDescending { it.second.size }
                    .thenBy { it.first.lowercase(Locale.ROOT) }
            )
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
                // SONGS TAB with clean sort pills
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(SongSortOrder.entries, key = { it.name }) { order ->
                            val selected = songSort == order
                            FilterChip(
                                selected = selected,
                                onClick = { songSort = order },
                                label = {
                                    Text(
                                        text = order.label,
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

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 148.dp)
                    ) {
                        itemsIndexed(sortedTracks, key = { _, t -> "lib_song_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isCurrentTrack = track.id == currentTrackId,
                                onClick = { onPlayTracks(sortedTracks, index) },
                                onToggleLike = { onToggleLike(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onEditMetadata = { onEditMetadata(track) }
                            )
                        }
                    }
                }
            }

            1 -> {
                // MOVIES TAB (real detected movies first, Unknown Movie last)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedMovies, key = { "movie_card_${it.id}" }) { movie ->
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
                // ALBUMS TAB (drill-down into album songs)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(albums, key = { "album_${it.first}" }) { (name, groupTracks) ->
                        GroupListCard(
                            title = name,
                            subtitle = if (groupTracks.size == 1) "1 song" else "${groupTracks.size} songs",
                            icon = { Icon(Icons.Rounded.Album, contentDescription = null, tint = TextPrimary) },
                            onClick = {
                                selectedGroup = SelectedGroup(
                                    title = name,
                                    subtitle = "Album • ${groupTracks.size} ${if (groupTracks.size == 1) "song" else "songs"}",
                                    tracks = groupTracks
                                )
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }

            3 -> {
                // ARTISTS TAB (smart multi-artist splitting + drill-down into artist songs)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(artists, key = { "artist_${it.first}" }) { (name, groupTracks) ->
                        GroupListCard(
                            title = name,
                            subtitle = if (groupTracks.size == 1) "1 song" else "${groupTracks.size} songs",
                            icon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = TextPrimary) },
                            onClick = {
                                selectedGroup = SelectedGroup(
                                    title = name,
                                    subtitle = "Artist • ${groupTracks.size} ${if (groupTracks.size == 1) "song" else "songs"}",
                                    tracks = groupTracks
                                )
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }

            4 -> {
                // GENRES TAB (drill-down into genre songs)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    items(genres, key = { "genre_${it.first}" }) { (name, groupTracks) ->
                        GroupListCard(
                            title = name,
                            subtitle = if (groupTracks.size == 1) "1 song" else "${groupTracks.size} songs",
                            icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = TextPrimary) },
                            onClick = {
                                selectedGroup = SelectedGroup(
                                    title = name,
                                    subtitle = "Genre • ${groupTracks.size} ${if (groupTracks.size == 1) "song" else "songs"}",
                                    tracks = groupTracks
                                )
                            }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(136.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GroupDetailView(
    group: SelectedGroup,
    currentTrackId: Long?,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditMetadata: (Track) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        item(key = "grp_header") {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = group.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Button(
                    onClick = { if (group.tracks.isNotEmpty()) onPlayTracks(group.tracks, 0) },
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
                    onClick = { if (group.tracks.isNotEmpty()) onPlayTracks(group.tracks.shuffled(), 0) },
                    border = BorderStroke(1.dp, HairlineBorder),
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
            Spacer(modifier = Modifier.height(8.dp))
        }

        itemsIndexed(group.tracks, key = { _, t -> "grp_${t.id}" }) { index, track ->
            TrackRow(
                track = track,
                isCurrentTrack = track.id == currentTrackId,
                onClick = { onPlayTracks(group.tracks, index) },
                onToggleLike = { onToggleLike(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onEditMetadata = { onEditMetadata(track) }
            )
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
