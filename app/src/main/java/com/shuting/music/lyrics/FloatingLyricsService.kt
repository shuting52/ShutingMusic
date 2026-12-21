package com.shuting.music.lyrics

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView

/**
 * 桌面悬浮歌词：仅用户开启且已授权悬浮窗时显示。
 * 当前行由应用通过 ACTION_UPDATE 推送，服务只负责窗口与拖动。
 */
class FloatingLyricsService : Service() {
    private var windowManager: WindowManager? = null
    private var textView: TextView? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                textView?.text = intent.getStringExtra(EXTRA_TEXT) ?: ""
                return START_STICKY
            }
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (textView == null) showWindow()
        return START_STICKY
    }

    private fun showWindow() {
        val prefs = getSharedPreferences("shuting_music", MODE_PRIVATE)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val tv = TextView(this).apply {
            text = "淑婷播放器 · 悬浮歌词"
            setTextColor(Color.WHITE)
            textSize = 18f
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setBackgroundColor(Color.argb(90, 8, 13, 24))
            setPadding(36, 20, 36, 20)
            gravity = Gravity.CENTER
        }
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = prefs.getInt("float_lyric_x", 0)
            y = prefs.getInt("float_lyric_y", 240)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        tv.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = lp.x; startY = lp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (event.rawX - downX).toInt()
                    lp.y = startY + (event.rawY - downY).toInt()
                    windowManager?.updateViewLayout(tv, lp)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    prefs.edit()
                        .putInt("float_lyric_x", lp.x)
                        .putInt("float_lyric_y", lp.y)
                        .apply()
                    true
                }
                else -> false
            }
        }
        textView = tv
        params = lp
        windowManager?.addView(tv, lp)
    }

    override fun onDestroy() {
        textView?.let { runCatching { windowManager?.removeView(it) } }
        textView = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_UPDATE = "com.shuting.music.FLOAT_LYRIC_UPDATE"
        const val ACTION_STOP = "com.shuting.music.FLOAT_LYRIC_STOP"
        const val EXTRA_TEXT = "text"
    }
}
