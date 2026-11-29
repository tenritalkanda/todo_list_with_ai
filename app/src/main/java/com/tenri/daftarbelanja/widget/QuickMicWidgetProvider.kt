package com.tenri.daftarbelanja.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tenri.daftarbelanja.MainActivity
import com.tenri.daftarbelanja.R

class QuickMicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_mic).apply {
                setOnClickPendingIntent(R.id.widget_mic_button, quickVoiceIntent(context))
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun quickVoiceIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(ACTION_QUICK_VOICE)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_QUICK_VOICE = "com.tenri.daftarbelanja.action.QUICK_VOICE"
    }
}
