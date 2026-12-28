package com.localbeat.app.data.repository

import android.net.Uri
import com.localbeat.app.data.local.datastore.PreferencesManager
import com.localbeat.app.data.local.db.LocalBeatDatabase
import com.localbeat.app.data.local.db.dao.EqPresetDao
import com.localbeat.app.data.local.db.dao.MovieDao
import com.localbeat.app.data.local.db.dao.PlaybackHistoryDao
import com.localbeat.app.data.local.db.dao.PlaylistDao
import com.localbeat.app.data.local.db.dao.PlaylistWithCountRow
import com.localbeat.app.data.local.db.dao.TrackDao
import com.localbeat.app.data.local.db.dao.TrackWithMovieRow
import com.localbeat.app.data.local.db.entity.EqPresetEntity
import com.localbeat.app.data.local.db.entity.MovieEntity
import com.localbeat.app.data.local.db.entity.PlaybackHistoryEntity
import com.localbeat.app.data.local.db.entity.PlaylistEntity
import com.localbeat.app.data.local.db.entity.PlaylistTrackCrossRef
import com.localbeat.app.data.local.db.entity.TrackEntity
import com.localbeat.app.data.local.scanner.AudioScanner
import com.localbeat.app.data.local.scanner.ScannedAudioFile
import com.localbeat.app.domain.categorizer.CategorizationInput
import com.localbeat.app.domain.categorizer.MovieCategorizerEngine
import com.localbeat.app.domain.model.EqPreset
import com.localbeat.app.domain.model.ListeningStats
import com.localbeat.app.domain.model.Movie
import com.localbeat.app.domain.model.Playlist
import com.localbeat.app.domain.model.ScanProgress
import com.localbeat.app.domain.model.ScanStatus
import com.localbeat.app.domain.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class SearchResults(
    val tracks: List<Track> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val artists: List<String> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

@Singleton
class MusicRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val movieDao: MovieDao,
    private val playlistDao: PlaylistDao,
    private val eqPresetDao: EqPresetDao,
    private val historyDao: PlaybackHistoryDao,
    private val scanner: AudioScanner,
    private val preferencesManager: PreferencesManager
) {
    private val _scanProgress = MutableStateFlow(ScanProgress())
    val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

    val allTracks: Flow<List<Track>> = trackDao.observeAllTracks().map { rows -> rows.map { it.toDomain() } }
    val trackCount: Flow<Int> = trackDao.observeTrackCount()
    val recentlyPlayed: Flow<List<Track>> = trackDao.observeRecentlyPlayed().map { rows -> rows.map { it.toDomain() } }
    val recentlyAdded: Flow<List<Track>> = trackDao.observeRecentlyAdded().map { rows -> rows.map { it.toDomain() } }
    val likedTracks: Flow<List<Track>> = trackDao.observeLikedTracks().map { rows -> rows.map { it.toDomain() } }
    val mostPlayed: Flow<List<Track>> = trackDao.observeMostPlayed().map { rows -> rows.map { it.toDomain() } }
    val allMovies: Flow<List<Movie>> = movieDao.observeAllMovies().map { rows -> rows.map { it.toDomain() } }
    val allPlaylists: Flow<List<Playlist>> = playlistDao.observeAllPlaylists().map { rows -> rows.map { it.toDomain() } }
    val eqPresets: Flow<List<EqPreset>> = eqPresetDao.observePresets().map { rows -> rows.map { it.toDomain() } }

    val listeningStats: Flow<ListeningStats> = combine(
        historyDao.observeTotalMsListened(),
        historyDao.observeTotalPlays(),
        mostPlayed,
        allMovies
    ) { totalMs, totalPlays, topTracks, movies ->
        ListeningStats(
            totalMsListened = totalMs,
            totalPlays = totalPlays,
            topTracks = topTracks.take(5),
            topMovies = movies.filter { it.name != MovieCategorizerEngine.UNKNOWN_MOVIE }.take(5)
        )
    }

    suspend fun ensureDefaultsSeeded() = withContext(Dispatchers.IO) {
        eqPresetDao.insertAllIgnore(LocalBeatDatabase.DEFAULT_EQ_PRESETS)
    }

    fun observeTracksByMovie(movieId: Long): Flow<List<Track>> =
        trackDao.observeTracksByMovie(movieId).map { rows -> rows.map { it.toDomain() } }

    fun observeMovieById(movieId: Long): Flow<Movie?> =
        movieDao.observeMovieById(movieId).map { it?.toDomain() }

    fun observePlaylistById(playlistId: Long): Flow<Playlist?> =
        playlistDao.observePlaylistById(playlistId).map { entity ->
            entity?.let {
                Playlist(
                    id = it.id,
                    name = it.name,
                    coverUri = it.coverUri,
                    isPinned = it.isPinned,
                    isSystem = it.isSystem,
                    trackCount = 0,
                    createdAt = it.createdAt
                )
            }
        }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observePlaylistTracks(playlistId).map { rows -> rows.map { it.toDomain() } }

    suspend fun getTrackById(trackId: Long): Track? = withContext(Dispatchers.IO) {
        trackDao.getTrackById(trackId)?.toDomain()
    }

    suspend fun scanAllSources(includeMediaStore: Boolean = true) = withContext(Dispatchers.IO) {
        val prefs = preferencesManager.preferences.first()
        _scanProgress.value = ScanProgress(status = ScanStatus.SCANNING, foundCount = 0, skippedCount = 0)
        var totalFound = 0
        var totalSkipped = 0

        try {
            val collected = LinkedHashMap<String, ScannedAudioFile>()

            if (includeMediaStore) {
                val mediaResult = scanner.scanMediaStore { found, skipped ->
                    _scanProgress.value = ScanProgress(
                        status = ScanStatus.SCANNING,
                        foundCount = found,
                        skippedCount = skipped
                    )
                }
                mediaResult.files.forEach { collected[it.contentUri] = it }
                totalFound = collected.size
                totalSkipped += mediaResult.skippedCount
            }

            for (uriString in prefs.persistedFolderUris) {
                val safResult = scanner.scanSafTree(Uri.parse(uriString)) { found, skipped ->
                    _scanProgress.value = ScanProgress(
                        status = ScanStatus.SCANNING,
                        foundCount = totalFound + found,
                        skippedCount = totalSkipped + skipped
                    )
                }
                safResult.files.forEach { collected[it.contentUri] = it }
                totalFound = collected.size
                totalSkipped += safResult.skippedCount
            }

            persistScannedFiles(collected.values.toList(), prefs.autoCategorizationEnabled)
            preferencesManager.markInitialScanCompleted()
            _scanProgress.value = ScanProgress(
                status = ScanStatus.COMPLETED,
                foundCount = collected.size,
                skippedCount = totalSkipped
            )
        } catch (cancel: CancellationException) {
            _scanProgress.value = ScanProgress(
                status = ScanStatus.CANCELLED,
                foundCount = totalFound,
                skippedCount = totalSkipped
            )
            throw cancel
        } catch (error: Throwable) {
            _scanProgress.value = ScanProgress(
                status = ScanStatus.ERROR,
                foundCount = totalFound,
                skippedCount = totalSkipped,
                errorMessage = error.localizedMessage ?: "Scan failed. Try Choose Folder instead."
            )
        }
    }

    suspend fun scanSingleSafFolder(treeUri: Uri) = withContext(Dispatchers.IO) {
        preferencesManager.addPersistedFolderUri(treeUri.toString())
        val prefs = preferencesManager.preferences.first()
        _scanProgress.value = ScanProgress(status = ScanStatus.SCANNING, foundCount = 0, skippedCount = 0)
        var totalFound = 0
        var totalSkipped = 0
        try {
            val result = scanner.scanSafTree(treeUri) { found, skipped ->
                totalFound = found
                totalSkipped = skipped
                _scanProgress.value = ScanProgress(
                    status = ScanStatus.SCANNING,
                    foundCount = found,
                    skippedCount = skipped
                )
            }
            persistScannedFiles(result.files, prefs.autoCategorizationEnabled)
            preferencesManager.markInitialScanCompleted()
            _scanProgress.value = ScanProgress(
                status = ScanStatus.COMPLETED,
                foundCount = result.files.size,
                skippedCount = result.skippedCount
            )
        } catch (cancel: CancellationException) {
            _scanProgress.value = ScanProgress(
                status = ScanStatus.CANCELLED,
                foundCount = totalFound,
                skippedCount = totalSkipped
            )
            throw cancel
        } catch (error: Throwable) {
            _scanProgress.value = ScanProgress(
                status = ScanStatus.ERROR,
                foundCount = totalFound,
                skippedCount = totalSkipped,
                errorMessage = error.localizedMessage ?: "Could not scan selected folder."
            )
        }
    }

    fun resetScanStatus() {
        if (_scanProgress.value.status != ScanStatus.SCANNING) {
            _scanProgress.value = ScanProgress()
        }
    }

    private suspend fun persistScannedFiles(
        files: List<ScannedAudioFile>,
        autoCategorize: Boolean
    ) {
        val movieCache = mutableMapOf<String, Long?>()
        for (file in files) {
            try {
                val existing = trackDao.getByContentUri(file.contentUri)
                // Respect user-locked metadata across re-scans
                if (existing != null && existing.isUserLocked) continue

                val categorized = if (autoCategorize) {
                    MovieCategorizerEngine.categorize(
                        CategorizationInput(
                            fileName = file.fileName,
                            parentFolderName = file.parentFolderName,
                            tagTitle = file.titleTag,
                            tagArtist = file.artistTag,
                            tagAlbum = file.albumTag
                        )
                    )
                } else {
                    MovieCategorizerEngine.categorize(
                        CategorizationInput(
                            fileName = file.fileName,
                            parentFolderName = null,
                            tagTitle = file.titleTag,
                            tagArtist = file.artistTag,
                            tagAlbum = null
                        )
                    )
                }

                val movieId = movieCache.getOrPut(categorized.normalizedMovieName) {
                    getOrCreateMovieId(categorized.movieName, categorized.normalizedMovieName)
                }

                if (existing == null) {
                    trackDao.insertTrack(
                        TrackEntity(
                            contentUri = file.contentUri,
                            title = categorized.displayTitle,
                            artist = categorized.displayArtist,
                            album = file.albumTag,
                            movieId = movieId,
                            genre = file.genreTag,
                            durationMs = file.durationMs,
                            bitrateKbps = file.bitrateKbps,
                            format = file.format,
                            fileSizeBytes = file.fileSizeBytes,
                            dateAdded = file.dateAddedMs,
                            detectionConfidence = categorized.confidence
                        )
                    )
                } else {
                    trackDao.updateTrack(
                        existing.copy(
                            title = categorized.displayTitle,
                            artist = categorized.displayArtist,
                            album = file.albumTag,
                            movieId = movieId,
                            genre = file.genreTag,
                            durationMs = file.durationMs,
                            bitrateKbps = file.bitrateKbps,
                            format = file.format,
                            fileSizeBytes = file.fileSizeBytes,
                            detectionConfidence = categorized.confidence
                        )
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                // Skip single bad row instead of aborting the whole scan or crashing the app
            }
        }
        try {
            movieDao.refreshMovieCountsAndArtwork()
            movieDao.deleteEmptyMovies()
        } catch (_: Throwable) {
            // Safe guard
        }
    }

    private suspend fun getOrCreateMovieId(displayName: String, normalizedName: String): Long? {
        return try {
            movieDao.getByNormalizedName(normalizedName)?.let { return it.id }
            val insertedId = movieDao.insertMovie(
                MovieEntity(name = displayName, normalizedName = normalizedName)
            )
            if (insertedId > 0L) insertedId else movieDao.getByNormalizedName(normalizedName)?.id
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun toggleLike(trackId: Long, currentlyLiked: Boolean) = withContext(Dispatchers.IO) {
        trackDao.setLiked(trackId, !currentlyLiked)
    }

    suspend fun recordTrackPlayed(trackId: Long, msListened: Long = 0L) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        trackDao.recordPlay(trackId, now)
        historyDao.insertEntry(PlaybackHistoryEntity(trackId = trackId, playedAt = now, msListened = msListened.coerceAtLeast(0L)))
    }

    suspend fun overrideTrackMetadata(
        trackId: Long,
        newTitle: String,
        newArtist: String,
        newMovieName: String
    ) = withContext(Dispatchers.IO) {
        val cleanMovie = newMovieName.trim().ifBlank { MovieCategorizerEngine.UNKNOWN_MOVIE }
        val normalized = MovieCategorizerEngine.normalizeMovieName(cleanMovie)
        val movieId = getOrCreateMovieId(cleanMovie, normalized)
        trackDao.overrideTrackMetadata(
            trackId = trackId,
            title = newTitle.trim().ifBlank { "Untitled" },
            artist = newArtist.trim().ifBlank { MovieCategorizerEngine.UNKNOWN_ARTIST },
            movieId = movieId
        )
        movieDao.refreshMovieCountsAndArtwork()
        movieDao.deleteEmptyMovies()
    }

    suspend fun search(rawQuery: String): SearchResults = withContext(Dispatchers.IO) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return@withContext SearchResults()
        // Sanitize FTS4 special characters and add prefix wildcard for instant results
        val tokens = clean
            .replace(Regex("""[^a-zA-Z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return@withContext SearchResults()

        val ftsQuery = tokens.joinToString(" ") { "$it*" }
        val matchedTracks = try {
            trackDao.searchTracksFts(ftsQuery).map { it.toDomain() }
        } catch (_: Throwable) {
            emptyList()
        }
        val matchedMovies = movieDao.searchMovies(clean).map { it.toDomain() }
        val matchedPlaylists = playlistDao.searchPlaylists(clean).map { it.toDomain() }
        val matchedArtists = matchedTracks
            .flatMap { MovieCategorizerEngine.splitArtists(it.artist) }
            .filter { it.contains(clean, ignoreCase = true) }
            .distinct()
            .take(20)

        SearchResults(
            tracks = matchedTracks,
            movies = matchedMovies,
            artists = matchedArtists,
            playlists = matchedPlaylists
        )
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(PlaylistEntity(name = name.trim().ifBlank { "New Playlist" }))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        playlistDao.renamePlaylist(playlistId, newName.trim().ifBlank { "Untitled Playlist" })
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun setPlaylistPinned(playlistId: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        playlistDao.setPinned(playlistId, pinned)
    }

    suspend fun setPlaylistCover(playlistId: Long, coverUri: String?) = withContext(Dispatchers.IO) {
        playlistDao.setCoverUri(playlistId, coverUri)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        val nextPos = playlistDao.nextPosition(playlistId)
        playlistDao.insertPlaylistTrack(
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = nextPos)
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) = withContext(Dispatchers.IO) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) = withContext(Dispatchers.IO) {
        playlistDao.reorderPlaylistTracks(playlistId, orderedTrackIds)
    }

    suspend fun saveCustomEqPreset(
        bandLevelsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        loudnessMb: Int
    ) = withContext(Dispatchers.IO) {
        eqPresetDao.upsertPreset(
            EqPresetEntity(
                id = eqPresetDao.getByName("Custom")?.id ?: 0L,
                name = "Custom",
                bandLevelsMb = bandLevelsMb.joinToString(","),
                bassBoost = bassBoost,
                virtualizer = virtualizer,
                loudnessMb = loudnessMb,
                isBuiltIn = true
            )
        )
        preferencesManager.setActiveEqPreset("Custom")
    }
}

private fun TrackWithMovieRow.toDomain() = Track(
    id = id,
    contentUri = contentUri,
    title = title,
    artist = artist,
    album = album,
    movieId = movieId,
    movieName = movieName,
    genre = genre,
    durationMs = durationMs,
    bitrateKbps = bitrateKbps,
    format = format,
    fileSizeBytes = fileSizeBytes,
    dateAdded = dateAdded,
    isLiked = isLiked,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    isUserLocked = isUserLocked,
    detectionConfidence = detectionConfidence
)

private fun MovieEntity.toDomain() = Movie(
    id = id,
    name = name,
    normalizedName = normalizedName,
    artworkUri = artworkUri,
    trackCount = trackCount,
    createdAt = createdAt
)

private fun PlaylistWithCountRow.toDomain() = Playlist(
    id = id,
    name = name,
    coverUri = coverUri,
    isPinned = isPinned,
    isSystem = isSystem,
    trackCount = trackCount,
    createdAt = createdAt
)

private fun EqPresetEntity.toDomain() = EqPreset(
    id = id,
    name = name,
    bandLevelsMb = bandLevelsMb.split(",").mapNotNull { it.trim().toIntOrNull() }.ifEmpty { listOf(0, 0, 0, 0, 0) },
    bassBoost = bassBoost,
    virtualizer = virtualizer,
    loudnessMb = loudnessMb,
    isBuiltIn = isBuiltIn
)
