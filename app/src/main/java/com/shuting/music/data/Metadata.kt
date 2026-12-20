package com.shuting.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.shuting.music.model.Song

object Metadata {
    fun readSong(context: Context, uri: Uri): Song {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var duration = 0L
        runCatching {
            val r = MediaMetadataRetriever()
            r.setDataSource(context, uri)
            title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            r.release()
        }
        val fallback = displayName(context, uri)?.substringBeforeLast('.')
        return Song(
            uri = uri.toString(),
            title = title?.takeIf { it.isNotBlank() } ?: fallback ?: "未知歌曲",
            artist = artist?.takeIf { it.isNotBlank() } ?: "未知歌手",
            album = album ?: "",
            durationMs = duration,
        )
    }

    fun readCover(context: Context, uri: Uri): Bitmap? = runCatching {
        val r = MediaMetadataRetriever()
        r.setDataSource(context, uri)
        val bytes = r.embeddedPicture
        r.release()
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }.getOrNull()

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
