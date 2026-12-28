package com.localbeat.app.data.local.scanner

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.localbeat.app.core.security.SafePathValidator
import com.localbeat.app.domain.lyrics.LrcParser
import com.localbeat.app.domain.model.LyricLine
import com.localbeat.app.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Safely loads sidecar .lrc lyrics files from the same directory as the track,
 * strictly enforcing canonical directory validation to prevent path traversal.
 */
@Singleton
class LyricsLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun loadLyricsForTrack(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(track.contentUri)
            if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.Audio.Media.DATA),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val path = cursor.getString(0)
                        if (!path.isNullOrBlank()) {
                            val audioFile = File(path)
                            val baseDir = audioFile.parentFile ?: return@withContext emptyList()
                            val lrcName = audioFile.nameWithoutExtension + ".lrc"
                            val sidecar = SafePathValidator.resolveSidecarSafely(baseDir, lrcName)
                            if (sidecar != null && sidecar.length() <= MAX_LRC_BYTES) {
                                return@withContext LrcParser.parse(sidecar.readText(Charsets.UTF_8))
                            }
                        }
                    }
                }
            }
            emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    companion object {
        private const val MAX_LRC_BYTES = 512 * 1024L // 512 KB cap
    }
}
