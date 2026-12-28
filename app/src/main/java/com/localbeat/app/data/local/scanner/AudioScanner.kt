package com.localbeat.app.data.local.scanner

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.localbeat.app.core.security.MetadataGuard
import com.localbeat.app.core.security.SafePathValidator
import com.localbeat.app.domain.categorizer.MovieCategorizerEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ScannedAudioFile(
    val contentUri: String,
    val fileName: String,
    val parentFolderName: String?,
    val titleTag: String?,
    val artistTag: String?,
    val albumTag: String?,
    val genreTag: String?,
    val durationMs: Long,
    val bitrateKbps: Int?,
    val format: String,
    val fileSizeBytes: Long,
    val dateAddedMs: Long
)

data class ScanBatchResult(
    val files: List<ScannedAudioFile>,
    val skippedCount: Int
)

@Singleton
class AudioScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val supportedExtensions = setOf("mp3", "wav", "flac", "aac", "m4a", "ogg", "opus")

    suspend fun scanMediaStore(
        onProgress: (found: Int, skipped: Int) -> Unit
    ): ScanBatchResult {
        val results = mutableListOf<ScannedAudioFile>()
        var skipped = 0

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val extendedProjection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.COMPOSER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        // Minimal universally-supported projection used if OEM MediaStore rejects extended columns
        val fallbackProjection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val extendedSelection = "(" +
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR " +
            "(${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.DURATION} >= 5000)" +
            ")"
        val fallbackSelection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val cursor: Cursor? = try {
            context.contentResolver.query(collection, extendedProjection, extendedSelection, null, sortOrder)
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            // OEM MediaStore rejected an extended column or selection; retry with safe minimal query
            try {
                context.contentResolver.query(collection, fallbackProjection, fallbackSelection, null, sortOrder)
            } catch (_: Throwable) {
                try {
                    context.contentResolver.query(collection, fallbackProjection, null, null, null)
                } catch (_: Throwable) {
                    null
                }
            }
        }

        cursor?.use { c ->
            val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idCol < 0) return ScanBatchResult(emptyList(), 0)
            val nameCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val composerCol = c.getColumnIndex(MediaStore.Audio.Media.COMPOSER)
            val durationCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val dateAddedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            } else -1
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else -1

            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                try {
                    val size = if (sizeCol >= 0 && !c.isNull(sizeCol)) c.getLong(sizeCol) else 0L
                    val duration = if (durationCol >= 0 && !c.isNull(durationCol)) c.getLong(durationCol) else 0L
                    if (size <= 0L) {
                        skipped++
                        onProgress(results.size, skipped)
                        continue
                    }

                    val id = c.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val fileName = SafePathValidator.sanitizeDisplayText(c.safeString(nameCol))
                    val mime = c.safeString(mimeCol)
                    val ext = detectFormat(fileName, mime)
                    if (ext.lowercase(Locale.ROOT) !in supportedExtensions) {
                        skipped++
                        onProgress(results.size, skipped)
                        continue
                    }

                    val relPath = c.safeString(relPathCol)
                    val dataPath = c.safeString(dataCol)
                    val parentFolder = extractParentFolder(relPath, dataPath)

                    val bestArtist = listOfNotNull(
                        c.safeString(artistCol),
                        c.safeString(albumArtistCol),
                        c.safeString(composerCol)
                    )
                        .map { MovieCategorizerEngine.cleanArtistTag(it) }
                        .firstOrNull { it != MovieCategorizerEngine.UNKNOWN_ARTIST }

                    val rawAlbum = c.safeString(albumCol)
                    val cleanAlbum = rawAlbum?.takeIf { !it.equals("<unknown>", ignoreCase = true) }
                    val dateSec = if (dateAddedCol >= 0 && !c.isNull(dateAddedCol)) c.getLong(dateAddedCol) else 0L
                    val bitrateBps = if (bitrateCol >= 0 && !c.isNull(bitrateCol)) c.getLong(bitrateCol) else null

                    results.add(
                        ScannedAudioFile(
                            contentUri = contentUri.toString(),
                            fileName = fileName.ifBlank { "track_$id.$ext" },
                            parentFolderName = parentFolder,
                            titleTag = SafePathValidator.sanitizeDisplayText(c.safeString(titleCol)).ifBlank { null },
                            artistTag = bestArtist,
                            albumTag = SafePathValidator.sanitizeDisplayText(cleanAlbum).ifBlank { null },
                            genreTag = SafePathValidator.sanitizeDisplayText(c.safeString(genreCol)).ifBlank { null },
                            durationMs = duration.coerceAtLeast(0L),
                            bitrateKbps = bitrateBps?.let { (it / 1000L).toInt().takeIf { v -> v in 8..10000 } },
                            format = ext.uppercase(Locale.ROOT),
                            fileSizeBytes = size,
                            dateAddedMs = if (dateSec > 0L) dateSec * 1000L else System.currentTimeMillis()
                        )
                    )
                    if (results.size % 10 == 0) {
                        onProgress(results.size, skipped)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Throwable) {
                    skipped++
                    onProgress(results.size, skipped)
                }
            }
        }

        onProgress(results.size, skipped)
        return ScanBatchResult(files = results, skippedCount = skipped)
    }

    suspend fun scanSafTree(
        treeUri: Uri,
        onProgress: (found: Int, skipped: Int) -> Unit
    ): ScanBatchResult {
        val results = mutableListOf<ScannedAudioFile>()
        var skipped = 0

        val root = try {
            DocumentFile.fromTreeUri(context, treeUri)
        } catch (_: Throwable) {
            null
        } ?: return ScanBatchResult(emptyList(), 0)

        val stack = ArrayDeque<Pair<DocumentFile, String?>>()
        stack.addLast(root to root.name)

        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (dir, folderName) = stack.removeLast()
            val children = try {
                dir.listFiles()
            } catch (_: Throwable) {
                skipped++
                continue
            }

            for (child in children) {
                currentCoroutineContext().ensureActive()
                try {
                    if (child.isDirectory) {
                        stack.addLast(child to child.name)
                    } else if (child.isFile) {
                        val fileName = SafePathValidator.sanitizeDisplayText(child.name)
                        if (!SafePathValidator.isSafeFileName(fileName)) {
                            skipped++
                            continue
                        }
                        val format = detectFormat(fileName, child.type)
                        if (format.lowercase(Locale.ROOT) !in supportedExtensions) {
                            continue
                        }
                        val size = child.length()
                        if (size == 0L) {
                            skipped++
                            onProgress(results.size, skipped)
                            continue
                        }
                        val metadata = MetadataGuard.extract(context, child.uri)
                        if (metadata == null && size in 1L..1024L) {
                            // Likely a tiny corrupt/renamed non-audio file; skip cleanly
                            skipped++
                            onProgress(results.size, skipped)
                            continue
                        }
                        // Even if MediaMetadataRetriever rejects a SAF header on this ROM,
                        // still import valid audio files using filename & parent folder metadata.
                        val cleanArtist = metadata?.artist
                            ?.let { MovieCategorizerEngine.cleanArtistTag(it) }
                            ?.takeIf { it != MovieCategorizerEngine.UNKNOWN_ARTIST }
                        results.add(
                            ScannedAudioFile(
                                contentUri = child.uri.toString(),
                                fileName = fileName,
                                parentFolderName = folderName,
                                titleTag = metadata?.title,
                                artistTag = cleanArtist,
                                albumTag = metadata?.album,
                                genreTag = metadata?.genre,
                                durationMs = metadata?.durationMs ?: 0L,
                                bitrateKbps = metadata?.bitrateKbps,
                                format = format.uppercase(Locale.ROOT),
                                fileSizeBytes = size.coerceAtLeast(0L),
                                dateAddedMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                            )
                        )
                        onProgress(results.size, skipped)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Throwable) {
                    skipped++
                    onProgress(results.size, skipped)
                }
            }
        }

        return ScanBatchResult(files = results, skippedCount = skipped)
    }

    private fun Cursor.safeString(columnIndex: Int): String? {
        if (columnIndex < 0) return null
        return try {
            if (isNull(columnIndex)) null else getString(columnIndex)
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractParentFolder(relativePath: String?, dataPath: String?): String? {
        if (!relativePath.isNullOrBlank()) {
            val segments = relativePath.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            if (segments.isNotEmpty()) return segments.last()
        }
        if (!dataPath.isNullOrBlank()) {
            val parent = File(dataPath).parentFile?.name
            if (!parent.isNullOrBlank()) return parent
        }
        return null
    }

    private fun detectFormat(fileName: String, mimeType: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in supportedExtensions) return ext
        return when (mimeType?.lowercase(Locale.ROOT)) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/aac", "audio/x-aac" -> "aac"
            "audio/mp4", "audio/x-m4a", "audio/m4a" -> "m4a"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/opus" -> "opus"
            else -> ext
        }
    }
}
