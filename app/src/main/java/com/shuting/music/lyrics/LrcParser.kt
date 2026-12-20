package com.shuting.music.lyrics

import com.shuting.music.model.LyricLine

object LrcParser {
    private val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(content: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        var offsetMs = 0L
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("[offset:", ignoreCase = true)) {
                offsetMs = line.substringAfter(':').substringBefore(']').trim().toLongOrNull() ?: 0L
                return@forEach
            }
            val matches = tag.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(tag, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val fracRaw = m.groupValues[3]
                val frac = when (fracRaw.length) {
                    0 -> 0L
                    1 -> fracRaw.toLong() * 100
                    2 -> fracRaw.toLong() * 10
                    else -> fracRaw.take(3).toLong()
                }
                out += LyricLine(((min * 60 + sec) * 1000 + frac - offsetMs).coerceAtLeast(0), text)
            }
        }
        return out.sortedBy { it.timeMs }
    }

    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }
}
