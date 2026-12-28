package com.localbeat.app.domain.model

data class Track(
    val id: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String?,
    val movieId: Long?,
    val movieName: String?,
    val genre: String?,
    val durationMs: Long,
    val bitrateKbps: Int?,
    val format: String,
    val fileSizeBytes: Long,
    val dateAdded: Long,
    val isLiked: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long?,
    val isUserLocked: Boolean,
    val detectionConfidence: Float
)

data class Movie(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val artworkUri: String?,
    val trackCount: Int,
    val createdAt: Long
)

data class Playlist(
    val id: Long,
    val name: String,
    val coverUri: String?,
    val isPinned: Boolean,
    val isSystem: Boolean,
    val trackCount: Int,
    val createdAt: Long
)

data class EqPreset(
    val id: Long,
    val name: String,
    val bandLevelsMb: List<Int>,
    val bassBoost: Int,
    val virtualizer: Int,
    val loudnessMb: Int,
    val isBuiltIn: Boolean
)

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class StorageStats(
    val usedBytes: Long,
    val totalBytes: Long
) {
    init {
        require(usedBytes >= 0L) { "usedBytes must be >= 0" }
        require(totalBytes >= 0L) { "totalBytes must be >= 0" }
        require(usedBytes <= totalBytes) { "usedBytes ($usedBytes) cannot exceed totalBytes ($totalBytes)" }
    }

    val usedFraction: Float
        get() = if (totalBytes == 0L) 0f else (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

enum class RepeatMode { OFF, ALL, ONE }

enum class ScanStatus { IDLE, SCANNING, COMPLETED, CANCELLED, ERROR }

data class ScanProgress(
    val status: ScanStatus = ScanStatus.IDLE,
    val foundCount: Int = 0,
    val skippedCount: Int = 0,
    val errorMessage: String? = null
)

data class ListeningStats(
    val totalMsListened: Long,
    val totalPlays: Int,
    val topTracks: List<Track>,
    val topMovies: List<Movie>
)
