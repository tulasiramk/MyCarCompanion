package com.carcoststats.app.platform.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.carcoststats.app.MainActivity
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.domain.costs.buildAutoSummaryRows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Home-screen widget: the top lines of the car summary (spend, next service, what needs attention)
 * above the two quick-add buttons. The summary is read in the background, so a slow database never
 * blocks the home screen; if it cannot be read, the buttons still work.
 */
class QuickAddWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val result = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val summary = runCatching { loadSummary(appContext) }.getOrNull()
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, buildViews(appContext, summary))
                }
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun loadSummary(context: Context): String? {
        val repo = CarCostRepository(CarCostDatabaseHelper(context))
        repo.refresh()
        val rows = buildAutoSummaryRows(repo.state.value, limit = 3)
        if (rows.isEmpty()) return null
        return rows.joinToString("\n") { row -> if (row.detail.isBlank()) row.title else "${row.title}: ${row.detail}" }
    }

    private fun buildViews(context: Context, summary: String?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
        views.setTextViewText(R.id.widget_summary, summary ?: "Tap to open My Car Companion")
        views.setOnClickPendingIntent(R.id.widget_summary, pending(context, null, 3))
        views.setOnClickPendingIntent(R.id.widget_add_fuel, pending(context, MainActivity.ACTION_ADD_FUEL, 1))
        views.setOnClickPendingIntent(R.id.widget_add_expense, pending(context, MainActivity.ACTION_ADD_EXPENSE, 2))
        return views
    }

    private fun pending(context: Context, quick: String?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            if (quick != null) putExtra(MainActivity.EXTRA_QUICK_ACTION, quick)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        /** Asks every placed widget to redraw, e.g. after the app saved something. Does nothing without widgets. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickAddWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, QuickAddWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
            )
        }
    }
}
