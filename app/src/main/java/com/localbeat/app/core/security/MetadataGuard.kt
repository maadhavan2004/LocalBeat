package com.localbeat.app.core.security

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor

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
 * Hardened wrapper around MediaMetadataRetriever that uses a read-only
 * ParcelFileDescriptor first (far more reliable on SAF DocumentFile URIs
 * across Android 11–16 / OEM ROMs), then falls back to setDataSource(context, uri).
 */
object MetadataGuard {

    fun extract(context: Context, uri: Uri): RawAudioMetadata? {
        // Attempt 1: Read-only FileDescriptor (works reliably on SAF tree URIs)
        val pfd: ParcelFileDescriptor? = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (_: Throwable) {
            null
        }

        if (pfd != null) {
            pfd.use { fd ->
                extractWith { retriever ->
                    retriever.setDataSource(fd.fileDescriptor)
                }?.let { return it }
            }
        }

        // Attempt 2: Direct Uri fallback
        return extractWith { retriever ->
            retriever.setDataSource(context, uri)
        }
    }

    private fun extractWith(configure: (MediaMetadataRetriever) -> Unit): RawAudioMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            configure(retriever)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            val bitrateKbps = bitrateBps?.let { (it / 1000L).toInt().takeIf { v -> v in 8..10000 } }

            val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                    ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }

            RawAudioMetadata(
                title = SafePathValidator.sanitizeDisplayText(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ).ifBlank { null },
                artist = SafePathValidator.sanitizeDisplayText(rawArtist).ifBlank { null },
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
