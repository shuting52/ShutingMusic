package com.shuting.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.shuting.music.model.Song

/** UI 侧播放控制：连接 MediaSessionService，状态以 Compose State 暴露。 */
class PlayerController(private val context: Context) {
    var controller by mutableStateOf<MediaController?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var currentIndex by mutableIntStateOf(-1)
        private set
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_ALL)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var speed by mutableStateOf(1f)
        private set
    var errorMessage by mutableStateOf("")
    var onTrackChanged: ((Int) -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            currentIndex = c.currentMediaItemIndex
            onTrackChanged?.invoke(currentIndex)
        }

        override fun onRepeatModeChanged(mode: Int) {
            repeatMode = mode
        }

        override fun onShuffleModeEnabledChanged(enabled: Boolean) {
            shuffle = enabled
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            errorMessage = "播放失败，请检查文件权限或音频格式"
        }
    }

    fun connect(onReady: () -> Unit) {
        if (controller != null) {
            onReady(); return
        }
        val token = SessionToken(
            context, ComponentName(context, PlaybackService::class.java)
        )
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                c.addListener(listener)
                isPlaying = c.isPlaying
                currentIndex = if (c.mediaItemCount > 0) c.currentMediaItemIndex else -1
                repeatMode = c.repeatMode
                shuffle = c.shuffleModeEnabled
                onReady()
            }.onFailure {
                errorMessage = "播放服务连接失败"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun release() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setUri(uri)
        .setMediaId(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title).setArtist(artist).setAlbumTitle(album).build()
        )
        .build()

    /** 恢复队列（不自动播放），用于断点续播。 */
    fun restoreQueue(songs: List<Song>, startIndex: Int, startPositionMs: Long) {
        val c = controller ?: return
        if (songs.isEmpty() || c.mediaItemCount > 0) return
        c.setMediaItems(
            songs.map { it.toMediaItem() },
            startIndex.coerceIn(0, songs.lastIndex),
            startPositionMs.coerceAtLeast(0L),
        )
        c.repeatMode = Player.REPEAT_MODE_ALL
        c.prepare()
        currentIndex = c.currentMediaItemIndex
    }

    fun playQueue(songs: List<Song>, index: Int) {
        val c = controller ?: return
        errorMessage = ""
        c.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        c.prepare()
        c.play()
        currentIndex = index
        onTrackChanged?.invoke(index)
    }

    fun appendToQueue(song: Song) {
        controller?.addMediaItem(song.toMediaItem())
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() = controller?.seekToNextMediaItem()
    fun previous() = controller?.seekToPreviousMediaItem()
    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs)
    fun seekToIndex(index: Int) {
        val c = controller ?: return
        c.seekTo(index, 0L)
        c.prepare()
        c.play()
        currentIndex = index
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_ALL
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleSpeed() {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        val next = speeds[(speeds.indexOf(speed).coerceAtLeast(0) + 1) % speeds.size]
        speed = next
        val pitch = Math.pow(2.0, pitchSemitones / 12.0).toFloat()
        controller?.playbackParameters =
            androidx.media3.common.PlaybackParameters(next, pitch)
    }

    fun pause() = controller?.pause()

    var pitchSemitones by mutableIntStateOf(0)
        private set

    /** 真实音调调节：PlaybackParameters.pitch = 2^(半音/12)，范围 ±12。 */
    fun applyPitchSemitones(semitones: Int) {
        pitchSemitones = semitones.coerceIn(-12, 12)
        val pitch = Math.pow(2.0, pitchSemitones / 12.0).toFloat()
        controller?.playbackParameters =
            androidx.media3.common.PlaybackParameters(speed, pitch)
    }

    fun cyclePitch() {
        val next = when (pitchSemitones) {
            0 -> 2; 2 -> 4; 4 -> -2; -2 -> -4; else -> 0
        }
        applyPitchSemitones(next)
    }

    fun sendEqPreset(preset: Int) {
        val args = android.os.Bundle().apply { putInt("preset", preset) }
        controller?.sendCustomCommand(
            androidx.media3.session.SessionCommand(
                PlaybackService.CMD_SET_EQ, android.os.Bundle.EMPTY,
            ),
            args,
        )
    }

    fun refreshProgress() {
        val c = controller ?: return
        positionMs = c.currentPosition.coerceAtLeast(0L)
        durationMs = c.duration.let { if (it > 0) it else 0L }
        if (c.mediaItemCount > 0) currentIndex = c.currentMediaItemIndex
    }
}
