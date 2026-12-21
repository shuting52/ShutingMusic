package com.shuting.music.data

import android.content.Context
import android.content.SharedPreferences
import com.shuting.music.model.Song
import org.json.JSONArray
import org.json.JSONObject

/** 本地持久化：歌曲库、收藏、历史、主题、歌词。全部只存本机，不上传。 */
class LibraryStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shuting_music", Context.MODE_PRIVATE)

    fun loadSongs(): List<Song> {
        val raw = prefs.getString(KEY_SONGS, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Song(
                    uri = o.getString("uri"),
                    title = o.optString("title", "未知歌曲"),
                    artist = o.optString("artist", "未知歌手"),
                    album = o.optString("album", ""),
                    durationMs = o.optLong("durationMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveSongs(songs: List<Song>) {
        val arr = JSONArray()
        songs.forEach { s ->
            arr.put(
                JSONObject()
                    .put("uri", s.uri).put("title", s.title)
                    .put("artist", s.artist).put("album", s.album)
                    .put("durationMs", s.durationMs)
            )
        }
        prefs.edit().putString(KEY_SONGS, arr.toString()).apply()
    }

    fun loadFavorites(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun saveFavorites(favorites: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, favorites).apply()
    }

    fun loadHistory(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(history: List<String>) {
        prefs.edit().putString(KEY_HISTORY, JSONArray(history).toString()).apply()
    }

    var themeIndex: Int
        get() = prefs.getInt(KEY_THEME, 0)
        set(value) = prefs.edit().putInt(KEY_THEME, value).apply()

    var lastUri: String?
        get() = prefs.getString(KEY_LAST_URI, null)
        set(value) = prefs.edit().putString(KEY_LAST_URI, value).apply()

    var lastPositionMs: Long
        get() = prefs.getLong(KEY_LAST_POS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_POS, value).apply()

    fun saveLyrics(songUri: String, lrcText: String) {
        prefs.edit().putString(KEY_LYRICS_PREFIX + songUri.hashCode(), lrcText).apply()
    }

    fun loadLyrics(songUri: String): String? =
        prefs.getString(KEY_LYRICS_PREFIX + songUri.hashCode(), null)

    // ---- v1.1: 歌单 / 统计 / 搜索历史 / 设置 ----
    data class Playlist(val id: String, val name: String, val songUris: List<String>)

    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString("playlists", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val songs = o.optJSONArray("songs") ?: JSONArray()
                Playlist(o.getString("id"), o.optString("name", "歌单"),
                    List(songs.length()) { songs.getString(it) })
            }
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            arr.put(JSONObject().put("id", pl.id).put("name", pl.name)
                .put("songs", JSONArray(pl.songUris)))
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    fun loadPlayCounts(): Map<String, Int> {
        val raw = prefs.getString("play_counts", "{}") ?: "{}"
        return runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { o.optInt(it, 0) }
        }.getOrDefault(emptyMap())
    }

    fun savePlayCounts(counts: Map<String, Int>) {
        prefs.edit().putString("play_counts", JSONObject(counts).toString()).apply()
    }

    var listenSeconds: Long
        get() = prefs.getLong("listen_seconds", 0L)
        set(v) = prefs.edit().putLong("listen_seconds", v).apply()

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString("search_history", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw); List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveSearchHistory(history: List<String>) {
        prefs.edit().putString("search_history", JSONArray(history).toString()).apply()
    }

    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduce_motion", false)
        set(v) = prefs.edit().putBoolean("reduce_motion", v).apply()

    var dynamicBackground: Boolean
        get() = prefs.getBoolean("dynamic_bg", true)
        set(v) = prefs.edit().putBoolean("dynamic_bg", v).apply()

    var lyricOffsetMs: Long
        get() = prefs.getLong("lyric_offset", 0L)
        set(v) = prefs.edit().putLong("lyric_offset", v).apply()

    var lyricFontScale: Float
        get() = prefs.getFloat("lyric_font_scale", 1f)
        set(v) = prefs.edit().putFloat("lyric_font_scale", v).apply()

    var eqPreset: Int
        get() = prefs.getInt("eq_preset", 0)
        set(v) = prefs.edit().putInt("eq_preset", v).apply()

    private companion object {
        const val KEY_SONGS = "songs"
        const val KEY_FAVORITES = "favorites"
        const val KEY_HISTORY = "history"
        const val KEY_THEME = "theme_index"
        const val KEY_LAST_URI = "last_uri"
        const val KEY_LAST_POS = "last_position_ms"
        const val KEY_LYRICS_PREFIX = "lyrics_"
    }
}
