package com.localbeat.app.core.security

import java.io.File

/**
 * Prevents path traversal (e.g. "../") when resolving sidecar .lrc lyrics files
 * or parsing untrusted filenames from downloaded archives.
 */
object SafePathValidator {

    private val traversalRegex = Regex("""(\.\.[\\/]|^[\\/]|[\\/]\.\.$|\u0000)""")

    fun isSafeFileName(name: String): Boolean {
        if (name.isBlank()) return false
        return !traversalRegex.containsMatchIn(name)
    }

    fun resolveSidecarSafely(baseDir: File, candidateFileName: String): File? {
        if (!isSafeFileName(candidateFileName)) return null
        return try {
            val canonicalBase = baseDir.canonicalFile
            val candidate = File(canonicalBase, candidateFileName).canonicalFile
            if (candidate.parentFile == canonicalBase && candidate.exists() && candidate.isFile) {
                candidate
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun sanitizeDisplayText(raw: String?, maxLength: Int = 200): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace("\u0000", "")
            .replace(Regex("""[\r\n\t]+"""), " ")
            .trim()
            .take(maxLength)
    }
}
