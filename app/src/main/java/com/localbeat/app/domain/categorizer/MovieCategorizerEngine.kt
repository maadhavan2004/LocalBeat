package com.localbeat.app.domain.categorizer

import java.util.Locale

data class CategorizationInput(
    val fileName: String,
    val parentFolderName: String? = null,
    val tagTitle: String? = null,
    val tagArtist: String? = null,
    val tagAlbum: String? = null,
    val tagGrouping: String? = null,
    val tagComment: String? = null
)

data class CategorizationResult(
    val displayTitle: String,
    val displayArtist: String,
    val movieName: String,
    val normalizedMovieName: String,
    val confidence: Float
)

/**
 * Pure Kotlin, unit-testable Auto Movie-Categorization Engine.
 * Priority:
 * 1. Embedded tags (album / grouping / comment patterns)
 * 2. Parent folder name (ignoring generic download/music folders)
 * 3. Cleaned filename parser (strips site watermarks, bitrates, years, track numbers)
 */
object MovieCategorizerEngine {

    const val UNKNOWN_MOVIE = "Unknown Movie"
    const val UNKNOWN_ARTIST = "Unknown Artist"

    private val genericFolderNames = setOf(
        "download", "downloads", "music", "audio", "songs", "song", "mp3",
        "whatsapp audio", "telegram", "telegram audio", "recordings", "sound",
        "sounds", "media", "storage", "emulated", "0", "sdcard", "internal",
        "dcim", "documents", "ringtones", "notifications", "alarms", "podcasts",
        "audiobooks", "unknown", "misc", "new folder", "my music", "shared"
    )

    private val siteWatermarks = listOf(
        "masstamilan", "mass tamilan", "songspk", "songs\\.pk", "pagalworld",
        "pagalnew", "mp3tau", "mr-?jatt", "djpunjab", "djyoungster",
        "isaimini", "starmusiq", "sen?songs(?:mp3)?", "naasongs", "teluguwap",
        "kuttyweb", "tamilrockers", "wapking", "pendujatt", "raagsong",
        "mobcup", "jiosaavn", "gaana", "wynk", "spotifydown", "ytmp3",
        "mp3juice", "flvto", "savefrom", "y2mate", "tubemate", "snaptube",
        "www\\.[a-z0-9.-]+\\.[a-z]{2,}", "[a-z0-9-]+\\.(?:com|net|org|in|co|io|cc|info|me|fm)"
    )

    private val watermarkRegex = Regex(
        pattern = "(?:[\\s_\\-\\(\\[])*(?:${siteWatermarks.joinToString("|")})(?:[\\s_\\-\\)\\]])*",
        option = RegexOption.IGNORE_CASE
    )

    private val extensionRegex = Regex("""\.[a-zA-Z0-9]{2,5}$""")
    private val bitrateRegex = Regex("""[\s_\-\(\[]*(?:64|96|128|160|192|256|320)\s*kbps[\s_\-\)\]]*""", RegexOption.IGNORE_CASE)
    private val qualityTagsRegex = Regex("""[\s_\-\(\[]*(?:flac|hq|hd|original|official\s*(?:audio|video|lyric(?:al)?)|lyric(?:al)?\s*video|audio\s*song|full\s*song|video\s*song|mp3|wav|m4a|remix|lossless|320k|128k|final|master|remastered)[\s_\-\)\]]*""", RegexOption.IGNORE_CASE)
    private val yearInBracketsRegex = Regex("""[\(\[]\s*(?:19|20)\d{2}\s*[\)\]]""")
    private val trailingYearRegex = Regex("""[\s_\-]+(?:19|20)\d{2}$""")
    private val leadingTrackNumberRegex = Regex("""^\s*\d{1,3}[\s._\-]+""")
    private val parentheticalMovieRegex = Regex("""\(([^()]{2,60})\)|\[([^\[\]]{2,60})]""")
    private val commentMovieRegex = Regex("""(?:movie|film|ost|soundtrack|from)\s*[:\-]\s*([^|\n\r,;]{2,60})""", RegexOption.IGNORE_CASE)
    private val genericTitleNoise = setOf(
        "track", "audio", "song", "bgm", "bgmusic", "music", "theme", "untitled",
        "recording", "voice", "clip", "new", "final", "mix", "demo", "sample", "unknown"
    )
    private val multiSpaceRegex = Regex("""\s{2,}""")
    private val separatorRegex = Regex("""[_\.]+""")

    fun categorize(input: CategorizationInput): CategorizationResult {
        val cleanedFile = stripNoise(input.fileName.replace(extensionRegex, ""))

        // 1. Display Title
        val displayTitle = cleanTagValue(input.tagTitle)
            ?.takeIf { it.isNotBlank() }
            ?: deriveTitleFromFilename(cleanedFile)
                .ifBlank { input.fileName.replace(extensionRegex, "").trim().ifBlank { "Untitled Track" } }

        // 2. Display Artist
        val displayArtist = cleanTagValue(input.tagArtist)
            ?.takeIf { it.isNotBlank() }
            ?: UNKNOWN_ARTIST

        // 3. Movie Inference (weighted priority order)
        val tagAlbumClean = cleanTagValue(input.tagAlbum)?.takeIf { isValidMovieCandidate(it) }
        val tagGroupingClean = cleanTagValue(input.tagGrouping)?.takeIf { isValidMovieCandidate(it) }
        val commentMovie = input.tagComment?.let { comment ->
            commentMovieRegex.find(comment)?.groupValues?.getOrNull(1)
                ?.let { cleanTagValue(it) }
                ?.takeIf { isValidMovieCandidate(it) }
        }

        val (movieName, confidence) = when {
            tagAlbumClean != null -> tagAlbumClean to 0.95f
            tagGroupingClean != null -> tagGroupingClean to 0.90f
            commentMovie != null -> commentMovie to 0.85f
            else -> {
                val folderCandidate = input.parentFolderName
                    ?.let { cleanTagValue(it) }
                    ?.takeIf { isValidFolderCandidate(it) }
                if (folderCandidate != null) {
                    folderCandidate to 0.80f
                } else {
                    val filenameCandidate = extractMovieFromFilename(input.fileName)
                    if (filenameCandidate != null) {
                        filenameCandidate to 0.65f
                    } else {
                        UNKNOWN_MOVIE to 0.0f
                    }
                }
            }
        }

        val finalMovie = toTitleCaseIfLower(movieName)
        return CategorizationResult(
            displayTitle = displayTitle,
            displayArtist = displayArtist,
            movieName = finalMovie,
            normalizedMovieName = normalizeMovieName(finalMovie),
            confidence = confidence
        )
    }

    fun normalizeMovieName(raw: String): String {
        val cleaned = raw
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9\s]"""), "")
            .replace(multiSpaceRegex, " ")
            .trim()
        return cleaned.ifBlank { "unknown movie" }
    }

    fun stripNoise(raw: String): String {
        var s = raw
        s = watermarkRegex.replace(s, " ")
        s = bitrateRegex.replace(s, " ")
        s = yearInBracketsRegex.replace(s, " ")
        s = qualityTagsRegex.replace(s, " ")
        s = separatorRegex.replace(s, " ")
        s = trailingYearRegex.replace(s, "")
        s = leadingTrackNumberRegex.replace(s, "")
        s = s.replace(Regex("""\s*-\s*-\s*"""), " - ")
        s = multiSpaceRegex.replace(s, " ")
        return s.trim(' ', '-', '_', '.', '(', ')', '[', ']')
    }

    private fun extractMovieFromFilename(rawFileName: String): String? {
        val base = rawFileName.replace(extensionRegex, "")

        // Pattern A: "01 - Stay (Interstellar).m4a" or "Song [Vikram] 320kbps.mp3"
        val matches = parentheticalMovieRegex.findAll(base).toList()
        for (match in matches) {
            val candidate = (match.groupValues[1].ifBlank { match.groupValues[2] })
                .let { stripNoise(it) }
            if (isValidMovieCandidate(candidate)) {
                return candidate
            }
        }

        // Pattern B: "MovieName - SongName" or "SongName - MovieName"
        val cleaned = stripNoise(base)
        val dashParts = cleaned.split(Regex("""\s+-\s+""")).map { it.trim() }.filter { it.isNotBlank() }
        if (dashParts.size >= 2) {
            val first = dashParts.first()
            if (isValidMovieCandidate(first)) {
                return first
            }
        }

        return null
    }

    private fun deriveTitleFromFilename(cleaned: String): String {
        // Remove parenthetical movie hints when extracting title if something meaningful remains
        val withoutParens = cleaned.replace(parentheticalMovieRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim(' ', '-', '_')
        val candidate = if (withoutParens.length >= 2) withoutParens else cleaned
        val dashParts = candidate.split(Regex("""\s+-\s+""")).map { it.trim() }.filter { it.isNotBlank() }
        return if (dashParts.size >= 2) dashParts.last() else candidate
    }

    private fun cleanTagValue(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val cleaned = stripNoise(value)
        return cleaned.takeIf { it.isNotBlank() }
    }

    private fun isValidFolderCandidate(name: String): Boolean {
        val normalized = normalizeMovieName(name)
        if (normalized.length < 2) return false
        if (normalized in genericFolderNames) return false
        if (normalized.matches(Regex("""^\d+$"""))) return false
        return true
    }

    private fun isValidMovieCandidate(name: String): Boolean {
        val normalized = normalizeMovieName(name)
        if (normalized.length < 2) return false
        if (normalized in genericFolderNames) return false
        if (normalized in genericTitleNoise) return false
        if (normalized.matches(Regex("""^(?:cd|disc|disk|vol|volume|part)\s*\d+$"""))) return false
        if (normalized.matches(Regex("""^\d+$"""))) return false
        return true
    }

    private fun toTitleCaseIfLower(text: String): String {
        if (text == UNKNOWN_MOVIE) return text
        return if (text == text.lowercase(Locale.ROOT) || text == text.uppercase(Locale.ROOT)) {
            text.split(" ").joinToString(" ") { word ->
                word.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
        } else {
            text
        }
    }
}
