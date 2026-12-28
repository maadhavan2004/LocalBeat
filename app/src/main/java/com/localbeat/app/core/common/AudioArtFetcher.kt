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
 * local audio URIs with aggressive downsampling and safe exception guards.
 */
class AudioArtFetcher(
    private val context: Context,
    private val request: AudioArtRequest
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(request.contentUri)
            retriever.setDataSource(context, uri)
            val embedded = retriever.embeddedPicture ?: return null
            if (embedded.isEmpty() || embedded.size > MAX_ART_BYTES) return null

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
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore release errors on malformed files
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
