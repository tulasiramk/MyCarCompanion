package com.carcoststats.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.carcoststats.app.MainActivity
import com.carcoststats.app.R

class QuickAddWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
            views.setOnClickPendingIntent(
                R.id.widget_add_fuel,
                pending(context, MainActivity.ACTION_ADD_FUEL, 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_add_expense,
                pending(context, MainActivity.ACTION_ADD_EXPENSE, 2)
            )
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun pending(context: Context, quick: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra(MainActivity.EXTRA_QUICK_ACTION, quick)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
