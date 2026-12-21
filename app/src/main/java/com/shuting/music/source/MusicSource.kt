package com.shuting.music.source

import com.shuting.music.model.Song

/** 统一音源接口：仅接入真实开放或已授权的服务，未配置来源不伪造结果。 */
interface MusicSource {
    val id: String
    val displayName: String
    val configured: Boolean
    suspend fun searchSongs(query: String): List<Song>
    suspend fun isAvailable(): Boolean
}

class LocalMusicSource(private val songsProvider: () -> List<Song>) : MusicSource {
    override val id = "local"
    override val displayName = "本地音乐"
    override val configured = true
    override suspend fun searchSongs(query: String): List<Song> =
        songsProvider().filter {
            query.isBlank() || it.title.contains(query, true) ||
                it.artist.contains(query, true) || it.album.contains(query, true)
        }

    override suspend fun isAvailable(): Boolean = true
}

/** 未配置的在线音源占位：明确标注，不返回任何虚构数据。 */
class UnconfiguredSource(
    override val id: String,
    override val displayName: String,
) : MusicSource {
    override val configured = false
    override suspend fun searchSongs(query: String): List<Song> = emptyList()
    override suspend fun isAvailable(): Boolean = false
}

object SourceRegistry {
    fun onlineSources(): List<MusicSource> = listOf(
        UnconfiguredSource("netease", "网易云音乐"),
        UnconfiguredSource("qq", "QQ音乐"),
        UnconfiguredSource("kugou", "酷狗音乐"),
        UnconfiguredSource("kuwo", "酷我音乐"),
        UnconfiguredSource("qishui", "汽水音乐"),
        UnconfiguredSource("bilibili", "哔哩哔哩"),
        UnconfiguredSource("webdav", "WebDAV"),
        UnconfiguredSource("private", "私人音乐服务器"),
    )
}
