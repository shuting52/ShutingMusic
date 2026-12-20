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
