package com.localbeat.app

import com.localbeat.app.domain.categorizer.CategorizationInput
import com.localbeat.app.domain.categorizer.MovieCategorizerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieCategorizerEngineTest {

    @Test
    fun `extracts movie from parenthetical filename with watermark and bitrate`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "01 - Stay (Interstellar)_MassTamilan_320kbps.mp3")
        )
        assertEquals("Interstellar", result.movieName)
        assertEquals("interstellar", result.normalizedMovieName)
        assertTrue(result.displayTitle.contains("Stay", ignoreCase = true))
    }

    @Test
    fun `prioritizes album tag over folder and filename`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "Random_Song_PagalWorld_128kbps.mp3",
                parentFolderName = "Downloads",
                tagAlbum = "The Dark Knight",
                tagTitle = "Why So Serious",
                tagArtist = "Hans Zimmer"
            )
        )
        assertEquals("The Dark Knight", result.movieName)
        assertEquals("Why So Serious", result.displayTitle)
        assertEquals("Hans Zimmer", result.displayArtist)
        assertTrue(result.confidence >= 0.9f)
    }

    @Test
    fun `uses non-generic parent folder when tags missing`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "03_Time_320kbps.mp3",
                parentFolderName = "Inception"
            )
        )
        assertEquals("Inception", result.movieName)
        assertEquals(0.80f, result.confidence, 0.01f)
    }

    @Test
    fun `ignores generic download folders and assigns unknown movie for noisy file`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "bgmusic_final.wav",
                parentFolderName = "Downloads"
            )
        )
        assertEquals(MovieCategorizerEngine.UNKNOWN_MOVIE, result.movieName)
    }

    @Test
    fun `ignores whatsapp and telegram folders`() {
        val r1 = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "AUD-20240101.mp3", parentFolderName = "WhatsApp Audio")
        )
        val r2 = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "audio_clip.mp3", parentFolderName = "Telegram")
        )
        assertEquals(MovieCategorizerEngine.UNKNOWN_MOVIE, r1.movieName)
        assertEquals(MovieCategorizerEngine.UNKNOWN_MOVIE, r2.movieName)
    }

    @Test
    fun `extracts bracketed movie name and strips site watermark`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "Hukum [Jailer] SongsPK 320kbps.mp3")
        )
        assertEquals("Jailer", result.movieName)
    }

    @Test
    fun `normalizes movie names consistently for deduplication`() {
        val a = MovieCategorizerEngine.normalizeMovieName("The Dark Knight!")
        val b = MovieCategorizerEngine.normalizeMovieName("  the dark knight  ")
        assertEquals(a, b)
    }

    @Test
    fun `strips site watermarks from filename`() {
        val cleaned = MovieCategorizerEngine.stripNoise("Track_MassTamilan_320kbps_(2024)")
        assertTrue(!cleaned.contains("masstamilan", ignoreCase = true))
        assertTrue(!cleaned.contains("320kbps", ignoreCase = true))
        assertTrue(!cleaned.contains("2024"))
    }

    @Test
    fun `strips modern dev and vip site domains without leaving fake movie name dev`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "Kaavaalaa-MassTamilan.dev.mp3",
                parentFolderName = "Download",
                tagAlbum = "MassTamilan.dev",
                tagArtist = "Anirudh Ravichander - MassTamilan.dev"
            )
        )
        assertEquals(MovieCategorizerEngine.UNKNOWN_MOVIE, result.movieName)
        assertEquals("Anirudh Ravichander", result.displayArtist)
    }

    @Test
    fun `extracts movie from From pattern in title or filename`() {
        val r1 = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "01. Hukum - Thalaivar Alappara (From \"Jailer\") - MassTamilan.dev.mp3",
                parentFolderName = "Download"
            )
        )
        assertEquals("Jailer", r1.movieName)

        val r2 = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "Naa Ready (From Leo) 320kbps.mp3",
                parentFolderName = "Downloads",
                tagAlbum = "Naa Ready (From Leo)"
            )
        )
        assertEquals("Leo", r2.movieName)
    }

    @Test
    fun `merges OST and language suffix variants into same normalized movie`() {
        val r1 = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "song1.mp3", tagAlbum = "Leo (Original Motion Picture Soundtrack)")
        )
        val r2 = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "song2.mp3", tagAlbum = "Leo - Tamil (2023)")
        )
        assertEquals("Leo", r1.movieName)
        assertEquals("Leo", r2.movieName)
        assertEquals(r1.normalizedMovieName, r2.normalizedMovieName)
    }

    @Test
    fun `ignores title-echo album tags and infers movie from folder or dash split`() {
        val result = MovieCategorizerEngine.categorize(
            CategorizationInput(
                fileName = "Aradhya - Kushi.mp3",
                parentFolderName = "Download",
                tagTitle = "Aradhya",
                tagAlbum = "Aradhya"
            )
        )
        assertEquals("Kushi", result.movieName)
    }

    @Test
    fun `splits multi-artist strings cleanly`() {
        val artists = MovieCategorizerEngine.splitArtists("Anirudh Ravichander, Arijit Singh / Jonita Gandhi")
        assertEquals(listOf("Anirudh Ravichander", "Arijit Singh", "Jonita Gandhi"), artists)
    }

    @Test
    fun `ignores generic language and oem download folders`() {
        val r = MovieCategorizerEngine.categorize(
            CategorizationInput(fileName = "clip.mp3", parentFolderName = "Tamil")
        )
        assertEquals(MovieCategorizerEngine.UNKNOWN_MOVIE, r.movieName)
    }
}
