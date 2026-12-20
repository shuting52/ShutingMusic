package com.shuting.music.model

data class Song(
    val uri: String,
    val title: String,
    val artist: String = "未知歌手",
    val album: String = "",
    val durationMs: Long = 0L,
)

data class LyricLine(val timeMs: Long, val text: String)
