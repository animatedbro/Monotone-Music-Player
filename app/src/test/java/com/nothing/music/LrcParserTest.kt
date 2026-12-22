package com.nothing.music

import com.nothing.music.data.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parse_extractsTimestampedLines() {
        val raw = """
            [00:12.50]First line
            [00:18.00]Second line
            [00:25.25]Third line
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(12500L, lines[0].timeMs)
        assertEquals("First line", lines[0].text)
        assertEquals(18000L, lines[1].timeMs)
        assertEquals("Third line", lines[2].text)
    }

    @Test
    fun parse_returnsEmptyForBlankInput() {
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
