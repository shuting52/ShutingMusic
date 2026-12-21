package com.shuting.music.playback

import android.content.Intent
import android.media.audiofx.Equalizer
import android.os.Bundle
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * 后台播放服务：播放器生命周期独立于 Activity。
 * MediaSessionService 自动提供通知栏 / 锁屏 / 蓝牙耳机控制；
 * ExoPlayer 处理音频焦点与耳机拔出暂停。
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null

    companion object {
        const val CMD_SET_EQ = "com.shuting.music.SET_EQ"
        const val ACTION_TOGGLE = "com.shuting.music.TOGGLE"
        const val ACTION_NEXT = "com.shuting.music.NEXT"
        const val ACTION_PREVIOUS = "com.shuting.music.PREVIOUS"
        // 预设：标准/流行/摇滚/古典/爵士/电子/人声/重低音（5段相对增益 dB 近似）
        val EQ_PRESETS = listOf(
            listOf(0, 0, 0, 0, 0),
            listOf(2, 1, 0, 1, 2),
            listOf(3, 1, -1, 1, 3),
            listOf(2, 0, 0, 0, 2),
            listOf(2, 1, 0, 1, 1),
            listOf(3, 0, 0, 1, 3),
            listOf(-1, 1, 3, 2, 0),
            listOf(5, 3, 0, 0, 0),
        )
    }

    private fun applyEqPreset(preset: Int) {
        val eq = equalizer ?: return
        runCatching {
            val gains = EQ_PRESETS.getOrElse(preset) { EQ_PRESETS[0] }
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            for (band in 0 until bands) {
                val idx = if (bands == 1) 2 else band * (gains.size - 1) / (bands - 1)
                val level = (gains[idx] * 100).toShort()
                    .coerceIn(range[0], range[1])
                eq.setBandLevel(band.toShort(), level)
            }
            eq.enabled = preset != 0
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        equalizer = runCatching {
            Equalizer(0, player.audioSessionId).apply { enabled = false }
        }.getOrNull()
        val prefs = getSharedPreferences("shuting_music", MODE_PRIVATE)
        applyEqPreset(prefs.getInt("eq_preset", 0))
        mediaSession = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(CMD_SET_EQ, Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.accept(
                        commands,
                        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
                    )
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == CMD_SET_EQ) {
                        applyEqPreset(args.getInt("preset", 0))
                    }
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS)
                    )
                }
            })
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = mediaSession?.player
        when (intent?.action) {
            ACTION_TOGGLE -> if (player?.isPlaying == true) player.pause() else player?.play()
            ACTION_NEXT -> player?.seekToNextMediaItem()
            ACTION_PREVIOUS -> player?.seekToPreviousMediaItem()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { equalizer?.release() }
        equalizer = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
