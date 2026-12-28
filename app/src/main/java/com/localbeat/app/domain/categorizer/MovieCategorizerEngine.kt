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
 * 1. Explicit "From <Movie>" pattern inside filename or title tag
 * 2. Embedded tags (album / grouping / comment patterns), ignoring generic/watermark/title-echo values
 * 3. Parent folder name (ignoring generic download/music/language folders)
 * 4. Cleaned filename parser (parenthetical movie hints, "A - B" title-aware split)
 */
object MovieCategorizerEngine {

    const val UNKNOWN_MOVIE = "Unknown Movie"
    const val UNKNOWN_ARTIST = "Unknown Artist"

    private val genericFolderNames = setOf(
        "download", "downloads", "music", "audio", "songs", "song", "mp3", "flac",
        "whatsapp audio", "whatsapp", "telegram", "telegram audio", "telegram files",
        "recordings", "recording", "sound", "sounds", "sound recorder", "voice recorder",
        "call recording", "call recordings", "record", "records", "music record",
        "media", "storage", "emulated", "0", "sdcard", "internal", "internal storage",
        "dcim", "documents", "ringtones", "ringtone", "notifications", "alarms", "podcasts",
        "audiobooks", "unknown", "unknown album", "unknown artist", "various artists",
        "various", "misc", "new folder", "my music", "shared", "bluetooth", "received",
        "sent", "browser", "chrome", "uc browser", "snaptube", "snaptube audio", "vidmate",
        "tubemate", "ytdl", "youtube", "android", "data", "obb", "files", "all songs",
        "favorites", "favourites", "playlist", "playlists", "local", "offline", "temp",
        "tamil", "hindi", "telugu", "malayalam", "kannada", "english", "punjabi",
        "tamil songs", "hindi songs", "telugu songs", "malayalam songs", "kannada songs",
        "english songs", "new songs", "latest songs", "old songs", "bgm", "ost",
        "single", "singles", "album", "albums", "soundtrack", "soundtracks", "dev", "com",
        "net", "org", "www", "masstamilan", "pagalworld", "songspk", "isaimini"
    )

    private val tldList =
        "com|net|org|in|co|io|cc|info|me|fm|dev|vip|xyz|club|live|pro|site|online|app|to|ws|biz|tv|mobi|top|pw|fun|ink|shop|link|life|world|music|mp3|audio|pk|uk|us|ru|ly|gg|la|se|eu|de|ch|bz|cz|sx|ac|sh"

    private val siteNames = listOf(
        "masstamilan", "mass\\s*tamilan", "masswap", "songspk", "songs\\.pk",
        "pagalworld", "pagalnew", "pagalfree", "pagalmusic", "mp3tau", "mp3mad",
        "mp3juice", "mr-?jatt", "djpunjab", "djyoungster", "djmaza", "djjohal",
        "isaimini", "starmusiq", "sen?songs(?:mp3)?", "naasongs", "teluguwap",
        "kuttyweb", "tamilrockers", "tamilwire", "tamilmp3", "tamiltracks",
        "wapking", "waploft", "pendujatt", "raagsong", "raagtune", "mymp3song",
        "mobcup", "jiosaavn", "gaana", "wynk", "hungama", "spotifydown",
        "downloadming", "ytmp3", "flvto", "savefrom", "y2mate", "tubemate",
        "snaptube", "vidmate", "mixcloud", "soundcloud"
    )

    private val domainRegex = Regex(
        pattern = "(?:www\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.(?:$tldList)(?:\\.[a-z]{2})?\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val siteWithOptionalTldRegex = Regex(
        pattern = "(?:${siteNames.joinToString("|")})(?:\\.(?:$tldList))?",
        option = RegexOption.IGNORE_CASE
    )

    private val extensionRegex = Regex("""\.[a-zA-Z0-9]{2,5}$""")
    private val fromMovieRegex = Regex(
        pattern = """[\(\[\{]?\bfrom\s+["'“”‘’]?([^"'“”‘’\(\)\[\]\{\}\-\|,;]{2,60})["'“”‘’]?[\)\]\}]?""",
        option = RegexOption.IGNORE_CASE
    )
    private val bitrateRegex = Regex(
        """[\s_\-\(\[\.]*(?:64|96|128|160|192|256|320)\s*kbps[\s_\-\)\]\.]*""",
        RegexOption.IGNORE_CASE
    )
    private val ostSuffixRegex = Regex(
        """[\s_\-\(\[]*(?:original\s+motion\s+picture\s+soundtrack|motion\s+picture\s+soundtrack|original\s+soundtrack|original\s+score|soundtrack|ost|bgm\s+edition)[\s_\-\)\]]*""",
        RegexOption.IGNORE_CASE
    )
    private val languageSuffixRegex = Regex(
        """\s*[-–—]\s*(?:tamil|hindi|telugu|malayalam|kannada|english|punjabi|bengali|marathi|original|version|full|hq|hd)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val qualityTagsRegex = Regex(
        """[\s_\-\(\[]*(?:flac|hq|hd|original|official\s*(?:audio|video|lyric(?:al)?|music\s*video)|lyric(?:al)?\s*video|music\s*video|audio\s*song|full\s*song|video\s*song|mp3|wav|m4a|opus|ogg|aac|lossless|320k|128k|final|master|remastered|feat\.?|ft\.?)[\s_\-\)\]]*""",
        RegexOption.IGNORE_CASE
    )
    private val yearInBracketsRegex = Regex("""[\(\[\{]\s*(?:19|20)\d{2}\s*[\)\]\}]""")
    private val trailingYearRegex = Regex("""[\s_\-–—]+(?:19|20)\d{2}$""")
    private val leadingTrackNumberRegex = Regex("""^\s*(?:cd\s*\d+[\s._\-]*)?\d{1,3}[\s._\-–—]+""")
    private val parentheticalMovieRegex = Regex("""\(([^()]{2,60})\)|\[([^\[\]]{2,60})]""")
    private val commentMovieRegex = Regex(
        """(?:movie|film|ost|soundtrack|from)\s*[:\-]\s*([^|\n\r,;]{2,60})""",
        RegexOption.IGNORE_CASE
    )
    private val genericTitleNoise = setOf(
        "track", "audio", "song", "bgm", "bgmusic", "music", "theme", "untitled",
        "recording", "voice", "clip", "new", "final", "mix", "demo", "sample", "unknown",
        "aud", "ptt", "file", "download", "ringtone"
    )
    private val multiSpaceRegex = Regex("""\s{2,}""")
    private val dashNormalizeRegex = Regex("""[–—]""")
    private val multiArtistSplitRegex = Regex("""\s*(?:,|;|&|\bfeat\.?\b|\bft\.?\b|\bwith\b|\bx\b|/)\s*""", RegexOption.IGNORE_CASE)

    fun categorize(input: CategorizationInput): CategorizationResult {
        val rawBaseName = input.fileName.replace(extensionRegex, "")
        val cleanedFile = stripNoise(rawBaseName)

        // 1. Display Title
        val rawTagTitleClean = cleanTagValue(input.tagTitle)
        val displayTitle = rawTagTitleClean
            ?.let { fromMovieRegex.replace(it, " ").replace(multiSpaceRegex, " ").trim(' ', '-', '_', '.', '(', ')', '[', ']') }
            ?.takeIf { it.isNotBlank() && !isOnlyGenericNoise(it) }
            ?: deriveTitleFromFilename(cleanedFile)
                .ifBlank { rawBaseName.trim().ifBlank { "Untitled Track" } }

        // 2. Display Artist (clean watermarks & generic placeholders)
        val displayArtist = cleanArtistTag(input.tagArtist)

        // 3. Movie Inference (weighted priority order)
        val fromHint = extractFromHint(input.tagTitle)
            ?: extractFromHint(rawBaseName)
            ?: extractFromHint(input.tagAlbum)

        val cleanedAlbum = cleanTagValue(input.tagAlbum)
            ?.let { stripMovieSuffixes(it) }
            ?.takeIf { candidate ->
                isValidMovieCandidate(candidate) &&
                    !equalsNormalized(candidate, displayTitle)
            }

        val cleanedGrouping = cleanTagValue(input.tagGrouping)
            ?.let { stripMovieSuffixes(it) }
            ?.takeIf { isValidMovieCandidate(it) }

        val commentMovie = input.tagComment?.let { comment ->
            commentMovieRegex.find(comment)?.groupValues?.getOrNull(1)
                ?.let { cleanTagValue(it) }
                ?.let { stripMovieSuffixes(it) }
                ?.takeIf { isValidMovieCandidate(it) }
        }

        val (movieName, confidence) = when {
            fromHint != null -> fromHint to 0.96f
            cleanedAlbum != null -> cleanedAlbum to 0.92f
            cleanedGrouping != null -> cleanedGrouping to 0.88f
            commentMovie != null -> commentMovie to 0.85f
            else -> {
                val folderCandidate = input.parentFolderName
                    ?.let { cleanTagValue(it) }
                    ?.let { stripMovieSuffixes(it) }
                    ?.takeIf { isValidFolderCandidate(it) }
                if (folderCandidate != null) {
                    folderCandidate to 0.80f
                } else {
                    val filenameCandidate = extractMovieFromFilename(rawBaseName, displayTitle)
                    if (filenameCandidate != null) {
                        filenameCandidate to 0.68f
                    } else {
                        UNKNOWN_MOVIE to 0.0f
                    }
                }
            }
        }

        val finalMovie = toTitleCaseIfUniform(movieName)
        return CategorizationResult(
            displayTitle = displayTitle,
            displayArtist = displayArtist,
            movieName = finalMovie,
            normalizedMovieName = normalizeMovieName(finalMovie),
            confidence = confidence
        )
    }

    /**
     * Splits combined artist credits ("Anirudh, Arijit Singh" or "A.R. Rahman / Vijay")
     * into individual clean artist names for accurate Library -> Artists grouping.
     */
    fun splitArtists(rawArtist: String): List<String> {
        val cleaned = cleanArtistTag(rawArtist)
        if (cleaned == UNKNOWN_ARTIST) return listOf(UNKNOWN_ARTIST)
        val parts = cleaned.split(multiArtistSplitRegex)
            .map { it.trim(' ', '-', '_', '.', '(', ')', '[', ']') }
            .filter { it.length >= 2 && normalizeMovieName(it) !in genericFolderNames }
            .distinctBy { normalizeMovieName(it) }
        return if (parts.isEmpty()) listOf(cleaned) else parts
    }

    fun cleanArtistTag(raw: String?): String {
        if (raw.isNullOrBlank()) return UNKNOWN_ARTIST
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (lower == "<unknown>" || lower == "unknown" || lower == "unknown artist" || lower == "various artists") {
            return UNKNOWN_ARTIST
        }
        val cleaned = stripWatermarksAndDomains(raw)
            .replace(multiSpaceRegex, " ")
            .trim(' ', '-', '_', '.', ',', ';', '(', ')', '[', ']')
        if (cleaned.length < 2) return UNKNOWN_ARTIST
        val norm = normalizeMovieName(cleaned)
        if (norm in genericFolderNames || norm == "unknown") return UNKNOWN_ARTIST
        return cleaned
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
        var s = dashNormalizeRegex.replace(raw, "-")
        s = stripWatermarksAndDomains(s)
        s = bitrateRegex.replace(s, " ")
        s = yearInBracketsRegex.replace(s, " ")
        s = ostSuffixRegex.replace(s, " ")
        s = qualityTagsRegex.replace(s, " ")
        s = s.replace('_', ' ')
        s = s.replace(Regex("""(?<!\w)\.+(?!\w)"""), " ")
        s = trailingYearRegex.replace(s, "")
        s = leadingTrackNumberRegex.replace(s, "")
        s = s.replace(Regex("""\s*-\s*-\s*"""), " - ")
        s = multiSpaceRegex.replace(s, " ")
        return s.trim(' ', '-', '_', '.', '(', ')', '[', ']', '{', '}')
    }

    private fun stripWatermarksAndDomains(raw: String): String {
        var s = domainRegex.replace(raw, " ")
        s = siteWithOptionalTldRegex.replace(s, " ")
        // Remove empty brackets left behind after stripping domains
        s = s.replace(Regex("""\(\s*\)|\[\s*]|\{\s*}"""), " ")
        return s
    }

    private fun stripMovieSuffixes(raw: String): String {
        var s = ostSuffixRegex.replace(raw, " ")
        s = yearInBracketsRegex.replace(s, " ")
        s = trailingYearRegex.replace(s, "")
        s = languageSuffixRegex.replace(s, "")
        s = multiSpaceRegex.replace(s, " ")
        return s.trim(' ', '-', '_', '.', '(', ')', '[', ']')
    }

    private fun extractFromHint(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = fromMovieRegex.find(raw) ?: return null
        val candidate = match.groupValues.getOrNull(1)
            ?.let { stripNoise(it) }
            ?.let { stripMovieSuffixes(it) }
            ?: return null
        return candidate.takeIf { isValidMovieCandidate(it) }
    }

    private fun extractMovieFromFilename(rawBaseName: String, knownTitle: String): String? {
        // Pattern A: "01 - Stay (Interstellar).m4a" or "Hukum [Jailer] 320kbps.mp3"
        val matches = parentheticalMovieRegex.findAll(rawBaseName).toList()
        for (match in matches) {
            val rawGroup = match.groupValues[1].ifBlank { match.groupValues[2] }
            val fromInside = extractFromHint(rawGroup)
            if (fromInside != null) return fromInside
            val candidate = stripMovieSuffixes(stripNoise(rawGroup))
            if (isValidMovieCandidate(candidate) && !equalsNormalized(candidate, knownTitle)) {
                return candidate
            }
        }

        // Pattern B: "MovieName - SongName" OR "SongName - MovieName"
        val cleaned = stripNoise(rawBaseName)
        val dashParts = cleaned.split(Regex("""\s+-\s+"""))
            .map { stripMovieSuffixes(it) }
            .filter { it.isNotBlank() }

        if (dashParts.size >= 2) {
            val knownNorm = normalizeMovieName(knownTitle)
            // If we know the song title matches one part, the OTHER part is likely the movie!
            if (knownNorm.length >= 2 && !isOnlyGenericNoise(knownTitle)) {
                val matchingIdx = dashParts.indexOfFirst {
                    normalizeMovieName(it) == knownNorm ||
                        normalizeMovieName(it).contains(knownNorm) ||
                        knownNorm.contains(normalizeMovieName(it))
                }
                if (matchingIdx >= 0) {
                    val other = dashParts.firstOrNull {
                        normalizeMovieName(it) != normalizeMovieName(dashParts[matchingIdx]) &&
                            isValidMovieCandidate(it)
                    }
                    if (other != null) return other
                }
            }

            // Fallback: first valid part (e.g., "Vikram - Pathala Pathala")
            val first = dashParts.first()
            if (isValidMovieCandidate(first) && !equalsNormalized(first, knownTitle)) {
                return first
            }
            val last = dashParts.last()
            if (isValidMovieCandidate(last) && !equalsNormalized(last, knownTitle)) {
                return last
            }
        }

        return null
    }

    private fun deriveTitleFromFilename(cleaned: String): String {
        val withoutFrom = fromMovieRegex.replace(cleaned, " ")
        val withoutParens = withoutFrom.replace(parentheticalMovieRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim(' ', '-', '_')
        val candidate = if (withoutParens.length >= 2) withoutParens else cleaned
        val dashParts = candidate.split(Regex("""\s+-\s+""")).map { it.trim() }.filter { it.isNotBlank() }
        return if (dashParts.size >= 2) dashParts.last() else candidate
    }

    private fun cleanTagValue(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val lower = value.trim().lowercase(Locale.ROOT)
        if (lower == "<unknown>" || lower == "unknown") return null
        val cleaned = stripNoise(value)
        return cleaned.takeIf { it.isNotBlank() }
    }

    private fun isValidFolderCandidate(name: String): Boolean {
        val normalized = normalizeMovieName(name)
        if (normalized.length < 2) return false
        if (normalized in genericFolderNames) return false
        if (normalized.matches(Regex("""^\d+$"""))) return false
        if (normalized.matches(Regex("""^(?:cd|disc|disk|vol|volume|part)\s*\d+$"""))) return false
        return true
    }

    private fun isValidMovieCandidate(name: String): Boolean {
        val normalized = normalizeMovieName(name)
        if (normalized.length < 2) return false
        if (normalized in genericFolderNames) return false
        if (normalized in genericTitleNoise) return false
        if (normalized.matches(Regex("""^(?:cd|disc|disk|vol|volume|part)\s*\d+$"""))) return false
        if (normalized.matches(Regex("""^\d+$"""))) return false
        if (normalized.matches(Regex("""^aud\s*\d+$"""))) return false
        return true
    }

    private fun isOnlyGenericNoise(name: String): Boolean {
        val norm = normalizeMovieName(name)
        return norm in genericTitleNoise || norm in genericFolderNames
    }

    private fun equalsNormalized(a: String, b: String): Boolean {
        return normalizeMovieName(a) == normalizeMovieName(b)
    }

    private fun toTitleCaseIfUniform(text: String): String {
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
