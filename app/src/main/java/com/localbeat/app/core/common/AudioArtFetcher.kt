package com.localbeat.app.core.common

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options

/**
 * Coil 3 custom fetcher that extracts embedded album art bytes directly from
 * local audio URIs (using read-only FileDescriptor first for SAF compatibility)
 * with aggressive downsampling and safe exception guards.
 */
class AudioArtFetcher(
    private val context: Context,
    private val request: AudioArtRequest
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val uri = try {
            Uri.parse(request.contentUri)
        } catch (_: Throwable) {
            return null
        }

        val embedded = extractEmbeddedPicture(uri) ?: return null
        if (embedded.isEmpty() || embedded.size > MAX_ART_BYTES) return null

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(embedded, 0, embedded.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, TARGET_SIZE_PX)
            }
            val bitmap = BitmapFactory.decodeByteArray(embedded, 0, embedded.size, opts) ?: return null
            ImageFetchResult(
                image = bitmap.asImage(),
                isSampled = opts.inSampleSize > 1,
                dataSource = DataSource.DISK
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractEmbeddedPicture(uri: Uri): ByteArray? {
        val pfd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (_: Throwable) {
            null
        }
        if (pfd != null) {
            pfd.use { fd ->
                readPicture { it.setDataSource(fd.fileDescriptor) }?.let { return it }
            }
        }
        return readPicture { it.setDataSource(context, uri) }
    }

    private fun readPicture(configure: (MediaMetadataRetriever) -> Unit): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            configure(retriever)
            retriever.embeddedPicture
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

    private fun calculateInSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var halfW = width / 2
        var halfH = height / 2
        while (halfW / sample >= target && halfH / sample >= target) {
            sample *= 2
        }
        return sample
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArtRequest> {
        override fun create(
            data: AudioArtRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = AudioArtFetcher(context, data)
    }

    companion object {
        private const val TARGET_SIZE_PX = 512
        private const val MAX_ART_BYTES = 12 * 1024 * 1024 // 12 MB safety ceiling
    }
}
