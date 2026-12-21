package com.shuting.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.shuting.music.MainActivity
import com.shuting.music.R
import com.shuting.music.playback.PlaybackService

/** 桌面小组件：打开应用 + 上一首/播放暂停/下一首（走播放服务命令）。 */
class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_player)
            val openIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_title, openIntent)
            views.setOnClickPendingIntent(
                R.id.widget_play,
                serviceIntent(context, PlaybackService.ACTION_TOGGLE, 1),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                serviceIntent(context, PlaybackService.ACTION_NEXT, 2),
            )
            views.setOnClickPendingIntent(
                R.id.widget_prev,
                serviceIntent(context, PlaybackService.ACTION_PREVIOUS, 3),
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    private fun serviceIntent(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            context, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
