package com.nothing.music.data.lyrics

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object LrcParser {
    private val TIME_TAG_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")

    fun parse(lrcContent: String?): List<LyricLine> {
        if (lrcContent.isNullOrBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        lrcContent.lines().forEach { rawLine ->
            val matches = TIME_TAG_REGEX.findAll(rawLine).toList()
            if (matches.isNotEmpty()) {
                val lyricText = rawLine.replace(TIME_TAG_REGEX, "").trim()
                matches.forEach { m ->
                    val min = m.groupValues[1].toLongOrNull() ?: 0L
                    val sec = m.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = m.groupValues[3]
                    val ms = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = min * 60_000L + sec * 1_000L + ms
                    if (lyricText.isNotEmpty()) {
                        result.add(LyricLine(totalMs, lyricText))
                    }
                }
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 150L) {
                idx = i
            } else {
                break
            }
        }
        return idx
    }
}
