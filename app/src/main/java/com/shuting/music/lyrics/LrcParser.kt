package com.shuting.music.lyrics

import com.shuting.music.model.LyricLine

object LrcParser {
    private val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    private val srtTag = Regex(
        """(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->"""
    )

    fun parse(content: String): List<LyricLine> {
        if (content.contains("-->")) return parseTimedText(content)
        if (content.contains("<tt") || content.contains("<p ")) return parseTtml(content)
        if (content.contains("Dialogue:")) return parseAss(content)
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

    /** SRT / WebVTT：时间轴行后跟歌词行。 */
    private fun parseTimedText(content: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        val lines = content.lines()
        var i = 0
        while (i < lines.size) {
            val m = srtTag.find(lines[i])
            if (m != null) {
                val h = m.groupValues[1].toLongOrNull() ?: 0L
                val min = m.groupValues[2].toLong()
                val sec = m.groupValues[3].toLong()
                val frac = m.groupValues[4].padEnd(3, '0').take(3).toLong()
                val text = lines.drop(i + 1)
                    .takeWhile { it.isNotBlank() && srtTag.find(it) == null }
                    .joinToString(" ") { it.replace(Regex("<[^>]+>"), "").trim() }
                    .trim()
                if (text.isNotEmpty()) {
                    out += LyricLine(((h * 3600 + min * 60 + sec) * 1000 + frac), text)
                }
            }
            i++
        }
        return out.sortedBy { it.timeMs }
    }

    /** TTML：<p begin="00:01.500">文本</p>，支持逐词 span 时间取行首。 */
    private fun parseTtml(content: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        val pTag = Regex(
            """<p[^>]*begin="([^"]+)"[^>]*>(.*?)</p>""",
            setOf(RegexOption.DOT_MATCHES_ALL),
        )
        pTag.findAll(content).forEach { m ->
            val time = parseClock(m.groupValues[1]) ?: return@forEach
            val text = m.groupValues[2]
                .replace(Regex("<br[^>]*/>"), " ")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .trim()
            if (text.isNotEmpty()) out += LyricLine(time, text)
        }
        return out.sortedBy { it.timeMs }
    }

    /** ASS：Dialogue: layer,start,end,style,...,text */
    private fun parseAss(content: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        content.lineSequence().forEach { raw ->
            if (!raw.startsWith("Dialogue:")) return@forEach
            val parts = raw.removePrefix("Dialogue:").split(",", limit = 10)
            if (parts.size < 10) return@forEach
            val time = parseClock(parts[1].trim()) ?: return@forEach
            val text = parts[9]
                .replace(Regex("""\{[^}]*}"""), "")
                .replace("\\N", " ").trim()
            if (text.isNotEmpty()) out += LyricLine(time, text)
        }
        return out.sortedBy { it.timeMs }
    }

    private fun parseClock(value: String): Long? {
        val v = value.trim().removeSuffix("s")
        if (v.contains(':')) {
            val seg = v.split(':')
            return runCatching {
                when (seg.size) {
                    3 -> ((seg[0].toLong() * 3600 + seg[1].toLong() * 60) * 1000 +
                        (seg[2].toDouble() * 1000).toLong())
                    2 -> (seg[0].toLong() * 60 * 1000 + (seg[1].toDouble() * 1000).toLong())
                    else -> null
                }
            }.getOrNull()
        }
        return v.toDoubleOrNull()?.let { (it * 1000).toLong() }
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
