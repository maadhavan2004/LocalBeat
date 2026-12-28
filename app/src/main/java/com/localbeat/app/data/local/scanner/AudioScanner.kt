package com.localbeat.app.data.local.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.localbeat.app.core.security.MetadataGuard
import com.localbeat.app.core.security.SafePathValidator
import com.localbeat.app.domain.categorizer.MovieCategorizerEngine
import dagger.hilt.android.qualifiers.ApplicationContext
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

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ARTIST,
            MediaStore.Audio.Media.COMPOSER,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.GENRE)
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }

        // Catch downloaded FLAC/M4A/WAV files even when OEM ROMs leave IS_MUSIC = 0,
        // while excluding ringtones, alarms, notifications, and tiny < 5s UI clips.
        val selection = "(" +
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR " +
            "(${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.DURATION} >= 5000)" +
            ")"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumArtistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                val composerCol = cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    try {
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                        if (size <= 0L) {
                            skipped++
                            onProgress(results.size, skipped)
                            continue
                        }

                        val id = cursor.getLong(idCol)
                        val contentUri = ContentUris.withAppendedId(collection, id)
                        val fileName = SafePathValidator.sanitizeDisplayText(
                            if (nameCol >= 0) cursor.getString(nameCol) else null
                        )
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        val ext = detectFormat(fileName, mime)
                        if (ext.lowercase(Locale.ROOT) !in supportedExtensions) {
                            skipped++
                            onProgress(results.size, skipped)
                            continue
                        }

                        val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
                        val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                        val parentFolder = extractParentFolder(relPath, dataPath)

                        val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                        val rawAlbumArtist = if (albumArtistCol >= 0) cursor.getString(albumArtistCol) else null
                        val rawComposer = if (composerCol >= 0) cursor.getString(composerCol) else null
                        val bestArtist = listOfNotNull(rawArtist, rawAlbumArtist, rawComposer)
                            .map { MovieCategorizerEngine.cleanArtistTag(it) }
                            .firstOrNull { it != MovieCategorizerEngine.UNKNOWN_ARTIST }

                        val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                        val cleanAlbum = rawAlbum?.takeIf { !it.equals("<unknown>", ignoreCase = true) }
                        val dateSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                        val bitrateBps = if (bitrateCol >= 0 && !cursor.isNull(bitrateCol)) cursor.getLong(bitrateCol) else null

                        results.add(
                            ScannedAudioFile(
                                contentUri = contentUri.toString(),
                                fileName = fileName.ifBlank { "track_$id.$ext" },
                                parentFolderName = parentFolder,
                                titleTag = if (titleCol >= 0) SafePathValidator.sanitizeDisplayText(cursor.getString(titleCol)).ifBlank { null } else null,
                                artistTag = bestArtist,
                                albumTag = SafePathValidator.sanitizeDisplayText(cleanAlbum).ifBlank { null },
                                genreTag = if (genreCol >= 0) SafePathValidator.sanitizeDisplayText(cursor.getString(genreCol)).ifBlank { null } else null,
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
                    } catch (_: Throwable) {
                        skipped++
                        onProgress(results.size, skipped)
                    }
                }
            }
        } catch (_: SecurityException) {
            // Broad media permission not granted; caller may still scan SAF folders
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
                    if (size <= 0L) {
                        skipped++
                        onProgress(results.size, skipped)
                        continue
                    }
                    val metadata = MetadataGuard.extract(context, child.uri)
                    if (metadata == null) {
                        skipped++
                        onProgress(results.size, skipped)
                        continue
                    }
                    val cleanArtist = MovieCategorizerEngine.cleanArtistTag(metadata.artist)
                        .takeIf { it != MovieCategorizerEngine.UNKNOWN_ARTIST }
                    results.add(
                        ScannedAudioFile(
                            contentUri = child.uri.toString(),
                            fileName = fileName,
                            parentFolderName = folderName,
                            titleTag = metadata.title,
                            artistTag = cleanArtist,
                            albumTag = metadata.album,
                            genreTag = metadata.genre,
                            durationMs = metadata.durationMs,
                            bitrateKbps = metadata.bitrateKbps,
                            format = format.uppercase(Locale.ROOT),
                            fileSizeBytes = size,
                            dateAddedMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    )
                    onProgress(results.size, skipped)
                }
            }
        }

        return ScanBatchResult(files = results, skippedCount = skipped)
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
