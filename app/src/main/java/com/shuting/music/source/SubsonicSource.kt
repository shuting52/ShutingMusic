package com.shuting.music.source

import com.shuting.music.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Subsonic / Navidrome 兼容音源：用户自备服务器与账号时真实接入。
 * 认证用 Subsonic 令牌方式 t=md5(password+salt)，密码不进 URL 明文。
 */
class SubsonicSource(
    private val server: String,
    private val username: String,
    private val password: String,
) : MusicSource {
    override val id = "subsonic"
    override val displayName = "Navidrome / Subsonic"
    override val configured: Boolean
        get() = server.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    private fun authParams(): String {
        val salt = (1..8).map { ('a'..'z').random() }.joinToString("")
        val token = MessageDigest.getInstance("MD5")
            .digest((password + salt).toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "u=${enc(username)}&t=$token&s=$salt&v=1.16.1&c=ShutingMusic&f=json"
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    fun streamUrl(songId: String): String =
        "${server.trimEnd('/')}/rest/stream.view?id=${enc(songId)}&${authParams()}"

    override suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        if (!configured) return@withContext false
        runCatching {
            val text = httpGet("${server.trimEnd('/')}/rest/ping.view?${authParams()}")
            JSONObject(text ?: return@runCatching false)
                .optJSONObject("subsonic-response")
                ?.optString("status") == "ok"
        }.getOrDefault(false)
    }

    override suspend fun searchSongs(query: String): List<Song> =
        withContext(Dispatchers.IO) {
            if (!configured || query.isBlank()) return@withContext emptyList()
            runCatching {
                val url = "${server.trimEnd('/')}/rest/search3.view" +
                    "?query=${enc(query)}&songCount=50&${authParams()}"
                val root = JSONObject(httpGet(url) ?: return@runCatching emptyList())
                    .optJSONObject("subsonic-response")
                    ?.optJSONObject("searchResult3")
                    ?.optJSONArray("song") ?: return@runCatching emptyList()
                List(root.length()) { i ->
                    val o = root.getJSONObject(i)
                    Song(
                        uri = streamUrl(o.getString("id")),
                        title = o.optString("title", "未知歌曲"),
                        artist = o.optString("artist", "未知歌手"),
                        album = o.optString("album", ""),
                        durationMs = o.optLong("duration", 0) * 1000,
                    )
                }
            }.getOrDefault(emptyList())
        }

    private fun httpGet(url: String): String? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 12_000
        if (conn.responseCode !in 200..299) return null
        return conn.inputStream.bufferedReader().readText()
    }
}
