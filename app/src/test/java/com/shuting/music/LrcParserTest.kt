package com.shuting.music

import com.shuting.music.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parseBasicLrc() {
        val lines = LrcParser.parse(
            """
            [ti:测试]
            [00:01.50]第一行
            [00:05.00]第二行
            [01:02.345]第三行
            """.trimIndent()
        )
        assertEquals(3, lines.size)
        assertEquals(1500L, lines[0].timeMs)
        assertEquals("第一行", lines[0].text)
        assertEquals(62345L, lines[2].timeMs)
    }

    @Test
    fun currentIndexTracksPosition() {
        val lines = LrcParser.parse("[00:01.00]a\n[00:03.00]b\n[00:06.00]c")
        assertEquals(-1, LrcParser.currentIndex(lines, 500))
        assertEquals(0, LrcParser.currentIndex(lines, 1000))
        assertEquals(1, LrcParser.currentIndex(lines, 5999))
        assertEquals(2, LrcParser.currentIndex(lines, 60000))
    }

    @Test
    fun offsetShiftsTimes() {
        val lines = LrcParser.parse("[offset:500]\n[00:02.00]a")
        assertEquals(1500L, lines[0].timeMs)
    }
}
