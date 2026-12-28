package com.localbeat.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.localbeat.app.core.designsystem.BatFabMenuOverlay
import com.localbeat.app.core.designsystem.LocalBeatTheme
import com.localbeat.app.core.designsystem.MiniPlayer
import com.localbeat.app.core.designsystem.TopNavDestination
import com.localbeat.app.domain.model.Track
import com.localbeat.app.ui.MainViewModel
import com.localbeat.app.ui.addmusic.AddMusicScreen
import com.localbeat.app.ui.components.AddToPlaylistDialog
import com.localbeat.app.ui.components.EditTrackMetadataDialog
import com.localbeat.app.ui.equalizer.EqualizerScreen
import com.localbeat.app.ui.home.HomeScreen
import com.localbeat.app.ui.library.LibraryScreen
import com.localbeat.app.ui.library.MovieDetailScreen
import com.localbeat.app.ui.permission.PermissionScreen
import com.localbeat.app.ui.player.FullPlayerSheet
import com.localbeat.app.ui.player.QueueScreen
import com.localbeat.app.ui.playlists.PlaylistDetailScreen
import com.localbeat.app.ui.playlists.PlaylistsScreen
import com.localbeat.app.ui.search.SearchScreen
import com.localbeat.app.ui.settings.SettingsScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            LocalBeatTheme(pureBlack = prefs.pureBlackTheme) {
                LocalBeatApp(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val PLAYLISTS = "playlists"
    const val SETTINGS = "settings"
    const val EQUALIZER = "equalizer"
    const val QUEUE = "queue"
    const val ADD_MUSIC = "add_music"
    const val PERMISSION = "permission"
    const val MOVIE_DETAIL = "movie/{movieId}"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val SMART_PLAYLIST = "smart/{kind}"

    fun movie(id: Long) = "movie/$id"
    fun playlist(id: Long) = "playlist/$id"
    fun smart(kind: String) = "smart/$kind"
}

@Composable
private fun LocalBeatApp(
    activity: ComponentActivity,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val trackCount by viewModel.trackCount.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val allMovies by viewModel.allMovies.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresets.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val effectsState by viewModel.effectsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()

    var fabExpanded by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var trackForMetadataEdit by remember { mutableStateOf<Track?>(null) }
    var trackForPlaylistAdd by remember { mutableStateOf<Track?>(null) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val isPermanentlyDenied = !hasAudioPermission &&
        prefs.permissionRequestedOnce &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPermission)

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            // Security spec: strictly persist read-only permission
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable grants; proceed with temporary access
            }
            viewModel.importSafFolder(uri)
            runCatching {
                navController.navigate(Routes.ADD_MUSIC) {
                    launchSingleTop = true
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        hasAudioPermission = granted
        viewModel.markPermissionRequested()
        if (granted) {
            viewModel.startFullScan(includeMediaStore = true)
            runCatching {
                navController.navigate(Routes.ADD_MUSIC) {
                    popUpTo(Routes.PERMISSION) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    // Load sidecar .lrc lyrics when track changes
    LaunchedEffect(playbackState.currentTrack?.id) {
        viewModel.loadLyricsIfNeeded(playbackState.currentTrack)
    }

    // Smart auto-playlists computed cleanly from local track metadata
    val workoutTracks = remember(allTracks) {
        allTracks.filter {
            val g = it.genre.orEmpty()
            g.contains("rock", true) || g.contains("hip", true) ||
                g.contains("edm", true) || g.contains("dance", true) ||
                g.contains("pop", true) || it.durationMs in 120_000L..270_000L
        }
    }
    val chillTracks = remember(allTracks) {
        allTracks.filter {
            val g = it.genre.orEmpty()
            g.contains("chill", true) || g.contains("lo-fi", true) ||
                g.contains("acoustic", true) || g.contains("ambient", true) ||
                it.durationMs >= 210_000L
        }
    }
    val focusTracks = remember(allTracks) {
        allTracks.filter {
            val g = it.genre.orEmpty()
            g.contains("instrumental", true) || g.contains("classical", true) ||
                g.contains("soundtrack", true) || g.contains("bgm", true) ||
                it.title.contains("bgm", true) || it.title.contains("theme", true)
        }
    }

    val activeTopNav = when (currentRoute) {
        Routes.HOME -> TopNavDestination.HOME
        Routes.SEARCH -> TopNavDestination.SEARCH
        Routes.LIBRARY, Routes.MOVIE_DETAIL -> TopNavDestination.LIBRARY
        Routes.PLAYLISTS, Routes.PLAYLIST_DETAIL, Routes.SMART_PLAYLIST -> TopNavDestination.PLAYLISTS
        else -> null
    }
    val showChrome = activeTopNav != null

    val navigateToTopDestination: (TopNavDestination) -> Unit = { dest ->
        fabExpanded = false
        val targetRoute = when (dest) {
            TopNavDestination.HOME -> Routes.HOME
            TopNavDestination.SEARCH -> Routes.SEARCH
            TopNavDestination.LIBRARY -> Routes.LIBRARY
            TopNavDestination.PLAYLISTS -> Routes.PLAYLISTS
        }
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openScanFlow: () -> Unit = {
        hasAudioPermission = ContextCompat.checkSelfPermission(
            context, audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            viewModel.startFullScan(includeMediaStore = true)
            navController.navigate(Routes.ADD_MUSIC) { launchSingleTop = true }
        } else {
            navController.navigate(Routes.PERMISSION) { launchSingleTop = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    allTracks = allTracks,
                    recentlyPlayed = recentlyPlayed,
                    movies = allMovies,
                    currentTrackId = playbackState.currentTrack?.id,
                    hasCompletedScan = prefs.hasCompletedInitialScan,
                    onAddMusicClick = {
                        viewModel.resetScanStatus()
                        navController.navigate(Routes.ADD_MUSIC)
                    },
                    onMovieClick = { movieId -> navController.navigate(Routes.movie(movieId)) },
                    onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { trackForPlaylistAdd = it },
                    onEditMetadata = { trackForMetadataEdit = it }
                )
            }

            composable(Routes.SEARCH) {
                SearchScreen(
                    query = searchQuery,
                    results = searchResults,
                    recentSearches = prefs.recentSearches,
                    currentTrackId = playbackState.currentTrack?.id,
                    onQueryChange = { viewModel.onSearchQueryChanged(it) },
                    onCommitSearch = { viewModel.commitRecentSearch(it) },
                    onClearRecent = { viewModel.clearRecentSearches() },
                    onMovieClick = { navController.navigate(Routes.movie(it)) },
                    onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
                    onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { trackForPlaylistAdd = it }
                )
            }

            composable(Routes.LIBRARY) {
                LibraryScreen(
                    tracks = allTracks,
                    movies = allMovies,
                    currentTrackId = playbackState.currentTrack?.id,
                    onSearchClick = { navigateToTopDestination(TopNavDestination.SEARCH) },
                    onSettingsClick = {
                        viewModel.refreshStorageStats()
                        navController.navigate(Routes.SETTINGS)
                    },
                    onEqualizerClick = { navController.navigate(Routes.EQUALIZER) },
                    onRescanClick = openScanFlow,
                    onMovieClick = { navController.navigate(Routes.movie(it)) },
                    onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { trackForPlaylistAdd = it },
                    onEditMetadata = { trackForMetadataEdit = it }
                )
            }

            composable(
                route = Routes.MOVIE_DETAIL,
                arguments = listOf(navArgument("movieId") { type = NavType.LongType })
            ) { entry ->
                val movieId = entry.arguments?.getLong("movieId") ?: return@composable
                val movie by remember(movieId) { viewModel.observeMovie(movieId) }
                    .collectAsStateWithLifecycle(initialValue = null)
                val movieTracks by remember(movieId) { viewModel.observeMovieTracks(movieId) }
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                MovieDetailScreen(
                    movie = movie,
                    tracks = movieTracks,
                    currentTrackId = playbackState.currentTrack?.id,
                    onBack = { navController.popBackStack() },
                    onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onAddToPlaylist = { trackForPlaylistAdd = it },
                    onEditMetadata = { trackForMetadataEdit = it }
                )
            }

            composable(Routes.PLAYLISTS) {
                PlaylistsScreen(
                    likedCount = likedTracks.size,
                    workoutCount = workoutTracks.size,
                    moviesCount = allMovies.size,
                    chillCount = chillTracks.size,
                    focusCount = focusTracks.size,
                    userPlaylists = allPlaylists.filter { !it.isSystem },
                    onSearchClick = { navigateToTopDestination(TopNavDestination.SEARCH) },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onOpenSmartPlaylist = { kind -> navController.navigate(Routes.smart(kind)) },
                    onOpenMoviesTab = { navigateToTopDestination(TopNavDestination.LIBRARY) },
                    onOpenPlaylist = { id -> navController.navigate(Routes.playlist(id)) }
                )
            }

            composable(
                route = Routes.PLAYLIST_DETAIL,
                arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
            ) { entry ->
                val playlistId = entry.arguments?.getLong("playlistId") ?: return@composable
                val playlist by remember(playlistId) { viewModel.observePlaylist(playlistId) }
                    .collectAsStateWithLifecycle(initialValue = null)
                val tracks by remember(playlistId) { viewModel.observePlaylistTracks(playlistId) }
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                PlaylistDetailScreen(
                    title = playlist?.name ?: "Playlist",
                    isEditable = playlist?.isSystem == false,
                    isPinned = playlist?.isPinned == true,
                    tracks = tracks,
                    currentTrackId = playbackState.currentTrack?.id,
                    onBack = { navController.popBackStack() },
                    onPlayTracks = { list, idx -> viewModel.playTracks(list, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) },
                    onRemoveTrack = { viewModel.removeTrackFromPlaylist(playlistId, it.id) },
                    onRename = { viewModel.renamePlaylist(playlistId, it) },
                    onTogglePin = { playlist?.let { viewModel.togglePinPlaylist(it) } },
                    onDelete = {
                        viewModel.deletePlaylist(playlistId)
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Routes.SMART_PLAYLIST,
                arguments = listOf(navArgument("kind") { type = NavType.StringType })
            ) { entry ->
                val kind = entry.arguments?.getString("kind") ?: "liked"
                val (title, list) = when (kind) {
                    "workout" -> "Workout" to workoutTracks
                    "chill" -> "Chill Vibes" to chillTracks
                    "focus" -> "Focus" to focusTracks
                    "repeat" -> "On Repeat" to mostPlayed
                    else -> "Liked Songs" to likedTracks
                }
                PlaylistDetailScreen(
                    title = title,
                    isEditable = false,
                    isPinned = kind == "liked",
                    tracks = list,
                    currentTrackId = playbackState.currentTrack?.id,
                    onBack = { navController.popBackStack() },
                    onPlayTracks = { items, idx -> viewModel.playTracks(items, idx) },
                    onToggleLike = { viewModel.toggleLike(it) },
                    onPlayNext = { viewModel.playNext(it) },
                    onAddToQueue = { viewModel.addToQueue(it) }
                )
            }

            composable(Routes.EQUALIZER) {
                EqualizerScreen(
                    state = effectsState,
                    presets = eqPresets,
                    onBack = { navController.popBackStack() },
                    onToggleMaster = { viewModel.setAudioEnhancementsEnabled(it) },
                    onSelectPreset = { viewModel.selectEqPreset(it) },
                    onBandChange = { idx, level -> viewModel.setEqBandLevel(idx, level) },
                    onBassBoostChange = { en, strength -> viewModel.setBassBoost(en, strength) },
                    onVirtualizerToggle = { viewModel.setVirtualizerEnabled(it) },
                    onLoudnessToggle = { viewModel.setLoudnessEnabled(it) }
                )
            }

            composable(Routes.QUEUE) {
                QueueScreen(
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    onBack = { navController.popBackStack() },
                    onPlayAtIndex = { idx -> viewModel.playTracks(playbackState.queue, idx) },
                    onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveItem = { viewModel.removeFromQueue(it) },
                    onClearQueue = { viewModel.clearQueue() }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    preferences = prefs,
                    storageStats = storageStats,
                    listeningStats = listeningStats,
                    trackCount = trackCount,
                    onBack = { navController.popBackStack() },
                    onToggleAutoCategorize = { viewModel.setAutoCategorizationEnabled(it) },
                    onToggleAudioEnhancements = { viewModel.setAudioEnhancementsEnabled(it) },
                    onTogglePureBlack = { viewModel.setPureBlackTheme(it) },
                    onRescanClick = openScanFlow,
                    onOpenEqualizer = { navController.navigate(Routes.EQUALIZER) }
                )
            }

            composable(Routes.PERMISSION) {
                PermissionScreen(
                    isPermanentlyDenied = isPermanentlyDenied,
                    showBack = true,
                    onBack = { navController.popBackStack() },
                    onPrimaryAction = {
                        if (isPermanentlyDenied) {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        } else {
                            permissionLauncher.launch(audioPermission)
                        }
                    },
                    onChooseFolder = { safFolderLauncher.launch(null) }
                )
            }

            composable(Routes.ADD_MUSIC) {
                AddMusicScreen(
                    scanProgress = scanProgress,
                    onBack = { navController.popBackStack() },
                    onScanStorage = openScanFlow,
                    onChooseFolder = { safFolderLauncher.launch(null) },
                    onCancelScan = { viewModel.cancelScan() }
                )
            }
        }

        // Persistent MiniPlayer anchored at the bottom (no bottom nav bar)
        if (showChrome) {
            MiniPlayer(
                track = playbackState.currentTrack,
                isPlaying = playbackState.isPlaying,
                progress = playbackState.progress,
                onClick = {
                    if (playbackState.currentTrack != null) {
                        showFullPlayer = true
                    }
                },
                onPlayPause = { viewModel.togglePlayPause() },
                onNext = { viewModel.skipNext() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )

            // Bat FAB Menu sits ABOVE the MiniPlayer so the dim scrim dims the MiniPlayer too
            BatFabMenuOverlay(
                expanded = fabExpanded,
                activeDestination = activeTopNav,
                bottomOffset = 88.dp, // 8dp margin + 64dp mini player + 16dp spacing
                onToggle = { fabExpanded = !fabExpanded },
                onDismiss = { fabExpanded = false },
                onSelect = navigateToTopDestination
            )
        }
    }

    if (showFullPlayer && playbackState.currentTrack != null) {
        FullPlayerSheet(
            state = playbackState,
            lyrics = lyrics,
            onDismiss = { showFullPlayer = false },
            onPlayPause = { viewModel.togglePlayPause() },
            onSeek = { viewModel.seekTo(it) },
            onNext = { viewModel.skipNext() },
            onPrevious = { viewModel.skipPrevious() },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onCycleRepeat = { viewModel.cycleRepeatMode() },
            onToggleLike = { viewModel.toggleLike(it) },
            onOpenQueue = {
                showFullPlayer = false
                navController.navigate(Routes.QUEUE)
            },
            onOpenEqualizer = {
                showFullPlayer = false
                navController.navigate(Routes.EQUALIZER)
            },
            onAddToPlaylist = { trackForPlaylistAdd = it },
            onEditMetadata = { trackForMetadataEdit = it },
            onSetSpeed = { viewModel.setPlaybackSpeed(it) },
            onSetCrossfade = { viewModel.setCrossfadeSeconds(it) },
            onStartSleepTimer = { viewModel.startSleepTimer(it) },
            onSleepEndOfTrack = { viewModel.setSleepAfterCurrentTrack() },
            onCancelSleepTimer = { viewModel.cancelSleepTimer() }
        )
    }

    trackForMetadataEdit?.let { track ->
        EditTrackMetadataDialog(
            track = track,
            onDismiss = { trackForMetadataEdit = null },
            onSave = { title, artist, movie ->
                viewModel.overrideTrackMetadata(track.id, title, artist, movie)
                trackForMetadataEdit = null
            }
        )
    }

    trackForPlaylistAdd?.let { track ->
        AddToPlaylistDialog(
            playlists = allPlaylists.filter { !it.isSystem },
            onDismiss = { trackForPlaylistAdd = null },
            onSelectPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, track.id)
                trackForPlaylistAdd = null
            },
            onCreateNew = { newName ->
                viewModel.createPlaylistAndAddTrack(newName, track.id)
                trackForPlaylistAdd = null
            }
        )
    }
}
