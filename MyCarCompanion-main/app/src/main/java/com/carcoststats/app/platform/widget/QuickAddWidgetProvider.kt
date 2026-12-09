package com.carcoststats.app.platform.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.carcoststats.app.MainActivity
import com.carcoststats.app.R
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.domain.costs.WidgetSummaryBuilder
import com.carcoststats.app.domain.costs.WidgetSummaryData
import com.carcoststats.app.platform.security.AppLock
import com.carcoststats.app.platform.work.Scheduler
import com.carcoststats.app.ui.common.brandLogoBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Home-screen widget with two layouts:
 * - Compact: summary line + quick-add buttons.
 * - Expanded (when resized taller/wider): car name with maker logo, odometer, this month's spend vs budget,
 *   and next service or reminder due, above the quick-add buttons.
 * Respects [AppLock]: when enabled, only the car name and buttons are shown (no amounts or private details).
 */
class QuickAddWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        runCatching { Scheduler.ensureScheduled(context.applicationContext) }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val result = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val data = runCatching { loadWidgetData(appContext) }.getOrNull()
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    appWidgetManager.updateAppWidget(widgetId, buildViews(appContext, data, options))
                }
            } finally {
                result.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val result = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val data = runCatching { loadWidgetData(appContext) }.getOrNull()
                appWidgetManager.updateAppWidget(appWidgetId, buildViews(appContext, data, newOptions))
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        private suspend fun loadWidgetData(context: Context): WidgetSummaryData {
            val locked = AppLock.isEnabled(context)
            val repo = CarCostRepository.getInstance(context)
            repo.refresh()
            val state = repo.state.value
            val prefs = context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
            val budget = if (state.hasVehicles) {
                prefs.getString("monthly_budget_${state.carProfile.id}", null)?.toDoubleOrNull() ?: 0.0
            } else {
                0.0
            }
            return WidgetSummaryBuilder.build(state, monthlyBudget = budget, locked = locked)
        }

        private fun isLargeLayout(options: Bundle?): Boolean {
            if (options == null) return false
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            return minH >= 140 || (minW >= 250 && minH >= 110)
        }

        private fun buildViews(context: Context, data: WidgetSummaryData?, options: Bundle?): RemoteViews {
            val large = isLargeLayout(options)
            val fuelBtnText = context.getString(if (data?.isElectric == true && data.locked.not()) R.string.widget_add_charge else R.string.widget_add_fuel)
            val openAppIntent = pending(context, null, 3)
            val addFuelIntent = pending(context, MainActivity.ACTION_ADD_FUEL, 1)
            val addExpenseIntent = pending(context, MainActivity.ACTION_ADD_EXPENSE, 2)

            if (!large) {
                val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
                views.setTextViewText(R.id.widget_summary, data?.compactSummary ?: context.getString(R.string.widget_tap_to_open))
                views.setTextViewText(R.id.widget_add_fuel, fuelBtnText)
                views.setTextViewText(R.id.widget_add_expense, context.getString(R.string.widget_add_expense))
                views.setOnClickPendingIntent(R.id.widget_summary, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_add_fuel, addFuelIntent)
                views.setOnClickPendingIntent(R.id.widget_add_expense, addExpenseIntent)
                return views
            }

            val views = RemoteViews(context.packageName, R.layout.widget_quick_add_large)
            views.setTextViewText(R.id.widget_car_name, data?.carName ?: context.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_add_fuel, fuelBtnText)
                views.setTextViewText(R.id.widget_add_expense, context.getString(R.string.widget_add_expense))

            val logo = if (data != null && data.carName.isNotBlank()) {
                runCatching { brandLogoBitmap(context, data.carName, data.make, 96) }.getOrNull()
            } else {
                null
            }
            if (logo != null) {
                views.setImageViewBitmap(R.id.widget_logo, logo)
                views.setViewVisibility(R.id.widget_logo, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_logo, View.GONE)
            }

            if (data == null || data.locked) {
                views.setViewVisibility(R.id.widget_odometer, View.GONE)
                views.setViewVisibility(R.id.widget_spend_text, View.GONE)
                views.setViewVisibility(R.id.widget_budget_progress, View.GONE)
                views.setViewVisibility(R.id.widget_next_due, View.GONE)
            } else {
                if (data.odometerText.isNotBlank()) {
                    views.setTextViewText(R.id.widget_odometer, data.odometerText)
                    views.setViewVisibility(R.id.widget_odometer, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_odometer, View.GONE)
                }

                if (data.monthSpendText.isNotBlank()) {
                    views.setTextViewText(R.id.widget_spend_text, data.monthSpendText)
                    views.setViewVisibility(R.id.widget_spend_text, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_spend_text, View.GONE)
                }

                val pct = data.budgetProgressPercent
                if (pct != null) {
                    views.setProgressBar(R.id.widget_budget_progress, 100, pct, false)
                    views.setViewVisibility(R.id.widget_budget_progress, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_budget_progress, View.GONE)
                }

                if (data.nextDueText.isNotBlank()) {
                    views.setTextViewText(R.id.widget_next_due, data.nextDueText)
                    views.setViewVisibility(R.id.widget_next_due, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_next_due, View.GONE)
                }
            }

            views.setOnClickPendingIntent(R.id.widget_header, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_spend_text, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_next_due, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_add_fuel, addFuelIntent)
            views.setOnClickPendingIntent(R.id.widget_add_expense, addExpenseIntent)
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

        /** Updates all placed widgets directly via [AppWidgetManager] on a background thread. */
        suspend fun updateAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, QuickAddWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val data = runCatching { loadWidgetData(appContext) }.getOrNull()
            ids.forEach { widgetId ->
                val options = manager.getAppWidgetOptions(widgetId)
                manager.updateAppWidget(widgetId, buildViews(appContext, data, options))
            }
        }

        /** Asks every placed widget to redraw, e.g. after the app saved something. Does nothing without widgets. */
        fun refresh(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, QuickAddWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { updateAll(appContext) }
            }
        }
    }
}
