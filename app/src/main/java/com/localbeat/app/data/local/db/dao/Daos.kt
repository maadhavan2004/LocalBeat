package com.localbeat.app.data.local.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.localbeat.app.data.local.db.entity.EqPresetEntity
import com.localbeat.app.data.local.db.entity.MovieEntity
import com.localbeat.app.data.local.db.entity.PlaybackHistoryEntity
import com.localbeat.app.data.local.db.entity.PlaylistEntity
import com.localbeat.app.data.local.db.entity.PlaylistTrackCrossRef
import com.localbeat.app.data.local.db.entity.TrackEntity
import kotlinx.coroutines.flow.Flow

data class TrackWithMovieRow(
    val id: Long,
    @ColumnInfo(name = "content_uri") val contentUri: String,
    val title: String,
    val artist: String,
    val album: String?,
    @ColumnInfo(name = "movie_id") val movieId: Long?,
    @ColumnInfo(name = "movie_name") val movieName: String?,
    val genre: String?,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "bitrate_kbps") val bitrateKbps: Int?,
    val format: String,
    @ColumnInfo(name = "file_size_bytes") val fileSizeBytes: Long,
    @ColumnInfo(name = "date_added") val dateAdded: Long,
    @ColumnInfo(name = "is_liked") val isLiked: Boolean,
    @ColumnInfo(name = "play_count") val playCount: Int,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long?,
    @ColumnInfo(name = "is_user_locked") val isUserLocked: Boolean,
    @ColumnInfo(name = "detection_confidence") val detectionConfidence: Float
)

data class PlaylistWithCountRow(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "cover_uri") val coverUri: String?,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean,
    @ColumnInfo(name = "is_system") val isSystem: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "track_count") val trackCount: Int
)

@Dao
interface TrackDao {

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        ORDER BY t.title COLLATE NOCASE ASC
        """
    )
    fun observeAllTracks(): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE t.last_played_at IS NOT NULL
        ORDER BY t.last_played_at DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        ORDER BY t.date_added DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE t.is_liked = 1
        ORDER BY t.title COLLATE NOCASE ASC
        """
    )
    fun observeLikedTracks(): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE t.play_count > 0
        ORDER BY t.play_count DESC, t.last_played_at DESC
        LIMIT :limit
        """
    )
    fun observeMostPlayed(limit: Int = 25): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE t.movie_id = :movieId
        ORDER BY t.title COLLATE NOCASE ASC
        """
    )
    fun observeTracksByMovie(movieId: Long): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE t.id = :trackId
        LIMIT 1
        """
    )
    suspend fun getTrackById(trackId: Long): TrackWithMovieRow?

    @Query("SELECT * FROM tracks WHERE content_uri = :contentUri LIMIT 1")
    suspend fun getByContentUri(contentUri: String): TrackEntity?

    @Query("SELECT COUNT(*) FROM tracks")
    fun observeTrackCount(): Flow<Int>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM tracks t
        JOIN tracks_fts fts ON t.id = fts.rowid
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE tracks_fts MATCH :ftsQuery
        LIMIT 100
        """
    )
    suspend fun searchTracksFts(ftsQuery: String): List<TrackWithMovieRow>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrack(track: TrackEntity): Long

    @Update
    suspend fun updateTrack(track: TrackEntity)

    @Query("UPDATE tracks SET is_liked = :isLiked WHERE id = :trackId")
    suspend fun setLiked(trackId: Long, isLiked: Boolean)

    @Query("UPDATE tracks SET play_count = play_count + 1, last_played_at = :playedAt WHERE id = :trackId")
    suspend fun recordPlay(trackId: Long, playedAt: Long)

    @Query(
        """
        UPDATE tracks
        SET title = :title, artist = :artist, movie_id = :movieId, is_user_locked = 1, detection_confidence = 1.0
        WHERE id = :trackId
        """
    )
    suspend fun overrideTrackMetadata(trackId: Long, title: String, artist: String, movieId: Long?)
}

@Dao
interface MovieDao {

    @Query(
        """
        SELECT * FROM movies
        ORDER BY CASE WHEN normalized_name = 'unknown movie' THEN 1 ELSE 0 END ASC,
                 track_count DESC,
                 name COLLATE NOCASE ASC
        """
    )
    fun observeAllMovies(): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies WHERE id = :movieId LIMIT 1")
    fun observeMovieById(movieId: Long): Flow<MovieEntity?>

    @Query("SELECT * FROM movies WHERE normalized_name = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): MovieEntity?

    @Query("SELECT * FROM movies WHERE name LIKE '%' || :query || '%' ORDER BY track_count DESC LIMIT 50")
    suspend fun searchMovies(query: String): List<MovieEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMovie(movie: MovieEntity): Long

    @Query(
        """
        UPDATE movies
        SET track_count = (SELECT COUNT(*) FROM tracks WHERE tracks.movie_id = movies.id),
            artwork_uri = COALESCE(artwork_uri, (SELECT content_uri FROM tracks WHERE tracks.movie_id = movies.id LIMIT 1))
        """
    )
    suspend fun refreshMovieCountsAndArtwork()

    @Query("DELETE FROM movies WHERE track_count = 0")
    suspend fun deleteEmptyMovies()
}

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT p.*, COUNT(pt.track_id) AS track_count
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlist_id
        GROUP BY p.id
        ORDER BY p.is_pinned DESC, p.created_at DESC
        """
    )
    fun observeAllPlaylists(): Flow<List<PlaylistWithCountRow>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylistById(playlistId: Long): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT t.*, m.name AS movie_name
        FROM playlist_tracks pt
        JOIN tracks t ON pt.track_id = t.id
        LEFT JOIN movies m ON t.movie_id = m.id
        WHERE pt.playlist_id = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackWithMovieRow>>

    @Query(
        """
        SELECT p.*, COUNT(pt.track_id) AS track_count
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlist_id
        WHERE p.name LIKE '%' || :query || '%'
        GROUP BY p.id
        ORDER BY p.is_pinned DESC, p.name COLLATE NOCASE ASC
        LIMIT 30
        """
    )
    suspend fun searchPlaylists(query: String): List<PlaylistWithCountRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("UPDATE playlists SET is_pinned = :isPinned WHERE id = :playlistId")
    suspend fun setPinned(playlistId: Long, isPinned: Boolean)

    @Query("UPDATE playlists SET cover_uri = :coverUri WHERE id = :playlistId")
    suspend fun setCoverUri(playlistId: Long, coverUri: String?)

    @Query("DELETE FROM playlists WHERE id = :playlistId AND is_system = 0")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlist_id = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlist_id = :playlistId AND track_id = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlist_id = :playlistId AND track_id = :trackId")
    suspend fun updateTrackPosition(playlistId: Long, trackId: Long, position: Int)

    @Transaction
    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            updateTrackPosition(playlistId, trackId, index)
        }
    }
}

@Dao
interface EqPresetDao {

    @Query("SELECT * FROM eq_presets ORDER BY is_built_in DESC, id ASC")
    fun observePresets(): Flow<List<EqPresetEntity>>

    @Query("SELECT * FROM eq_presets WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): EqPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: EqPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(presets: List<EqPresetEntity>)
}

@Dao
interface PlaybackHistoryDao {

    @Insert
    suspend fun insertEntry(entry: PlaybackHistoryEntity)

    @Query("SELECT COALESCE(SUM(ms_listened), 0) FROM playback_history")
    fun observeTotalMsListened(): Flow<Long>

    @Query("SELECT COUNT(*) FROM playback_history")
    fun observeTotalPlays(): Flow<Int>
}
