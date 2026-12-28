package com.localbeat.app.core.security

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

data class RawAudioMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
    val genre: String?,
    val grouping: String?,
    val comment: String?,
    val durationMs: Long,
    val bitrateKbps: Int?
)

/**
 * Hardened wrapper around MediaMetadataRetriever so malformed, 0-byte,
 * or crafted audio headers never crash a scan or exhaust memory.
 */
object MetadataGuard {

    fun extract(context: Context, uri: Uri): RawAudioMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            val bitrateKbps = bitrateBps?.let { (it / 1000L).toInt().takeIf { v -> v in 8..10000 } }

            RawAudioMetadata(
                title = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ).ifBlank { null },
                artist = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ).ifBlank { null },
                album = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ).ifBlank { null },
                genre = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ).ifBlank { null },
                grouping = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPILATION)
                ).ifBlank { null },
                comment = null,
                durationMs = durationMs,
                bitrateKbps = bitrateKbps
            )
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore
            }
        }
    }
}
