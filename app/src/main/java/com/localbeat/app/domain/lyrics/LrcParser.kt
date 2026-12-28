package com.localbeat.app.domain.lyrics

import com.localbeat.app.domain.model.LyricLine

/**
 * Parses standard synced .lrc lyric files and falls back to plain-text lines.
 */
object LrcParser {

    private val lineTimestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(content: String): List<LyricLine> {
        if (content.isBlank()) return emptyList()
        val parsed = mutableListOf<LyricLine>()
        val rawLines = content.lines()
        var hasTimestamps = false

        for (rawLine in rawLines) {
            val matches = lineTimestampRegex.findAll(rawLine).toList()
            if (matches.isNotEmpty()) {
                hasTimestamps = true
                val text = rawLine.replace(lineTimestampRegex, "").trim()
                if (text.isNotEmpty()) {
                    for (m in matches) {
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracRaw = m.groupValues[3]
                        val ms = when (fracRaw.length) {
                            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                            3 -> fracRaw.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        parsed.add(LyricLine(timestampMs = (min * 60_000L) + (sec * 1_000L) + ms, text = text))
                    }
                }
            }
        }

        return if (hasTimestamps) {
            parsed.sortedBy { it.timestampMs }
        } else {
            rawLines.map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { index, text ->
                LyricLine(timestampMs = index * 3_000L, text = text)
            }
        }
    }
}
