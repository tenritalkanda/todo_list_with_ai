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
                setOnClickPendingIntent(
                    R.id.widget_ask_button,
                    launchIntent(context, ACTION_ASK_ANYTHING, REQUEST_ASK),
                )
                setOnClickPendingIntent(
                    R.id.widget_map_button,
                    launchIntent(context, ACTION_SEARCH_MAP, REQUEST_MAP),
                )
                setOnClickPendingIntent(
                    R.id.widget_voice_button,
                    launchIntent(context, ACTION_VOICE_SHOPPING, REQUEST_VOICE),
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun launchIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(action)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_VOICE_SHOPPING = "com.tenri.daftarbelanja.action.VOICE_SHOPPING"
        const val ACTION_SEARCH_MAP = "com.tenri.daftarbelanja.action.SEARCH_MAP"
        const val ACTION_ASK_ANYTHING = "com.tenri.daftarbelanja.action.ASK_ANYTHING"

        private const val REQUEST_ASK = 1
        private const val REQUEST_MAP = 2
        private const val REQUEST_VOICE = 3
    }
}