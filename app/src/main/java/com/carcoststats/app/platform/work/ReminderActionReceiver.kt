package com.carcoststats.app.platform.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.reminders.nextDueAfterDone
import com.carcoststats.app.data.reminders.snoozeReminder
import com.carcoststats.app.ui.common.AppEventBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        val vehicleId = intent.getLongExtra(EXTRA_VEHICLE_ID, 0L)
        val categoryId = intent.getLongExtra(EXTRA_CATEGORY_ID, 0L)

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val today = LocalDate.now()
                val todayStr = today.toString()
                val db = CarCostDatabaseHelper(appContext)
                var promptTitle: String? = null
                try {
                    when (action) {
                        ACTION_SNOOZE_1_DAY, ACTION_SNOOZE_1_WEEK -> {
                            val days = if (action == ACTION_SNOOZE_1_WEEK) 7L else 1L
                            if (reminderId > 0L && vehicleId > 0L) {
                                val rem = db.getRemindersForVehicle(vehicleId).firstOrNull { it.id == reminderId }
                                if (rem != null) {
                                    db.updateReminder(snoozeReminder(rem, days, today))
                                }
                            } else if (kind.isNotBlank()) {
                                val prefs = appContext.getSharedPreferences(ReminderNotifier.NOTIFIED_PREFS, Context.MODE_PRIVATE)
                                prefs.edit().putString("snooze_until:$kind", today.plusDays(days).toString()).apply()
                            }
                        }
                        ACTION_MARK_DONE -> {
                            val currentOdo = if (vehicleId > 0L) currentOdometer(db, vehicleId) else 0
                            if (reminderId > 0L && vehicleId > 0L) {
                                val rem = db.getRemindersForVehicle(vehicleId).firstOrNull { it.id == reminderId }
                                if (rem != null) {
                                    if (rem.type == ReminderType.SERVICE) {
                                        promptTitle = rem.title
                                        val catId = db.getMaintenanceCategories().firstOrNull { it.key == "GENERAL_SERVICE" }?.id
                                            ?: db.getMaintenanceCategories().firstOrNull()?.id
                                            ?: 0L
                                        if (catId > 0L) {
                                            db.insertMaintenanceRecord(
                                                MaintenanceRecord(
                                                    vehicleId = vehicleId,
                                                    categoryId = catId,
                                                    date = todayStr,
                                                    odometerKm = currentOdo,
                                                    notes = rem.title
                                                )
                                            )
                                        }
                                    }
                                    val next = nextDueAfterDone(rem, todayStr, currentOdo)
                                    if (next != null) {
                                        db.updateReminder(rem.copy(dueDate = next.first, dueOdometerKm = next.second))
                                    } else {
                                        db.deleteReminder(rem.id)
                                    }
                                }
                            } else if (vehicleId > 0L && categoryId > 0L) {
                                db.insertMaintenanceRecord(
                                    MaintenanceRecord(
                                        vehicleId = vehicleId,
                                        categoryId = categoryId,
                                        date = todayStr,
                                        odometerKm = currentOdo,
                                        notes = appContext.getString(R.string.notifications_marked_done_note)
                                    )
                                )
                            }
                        }
                    }
                } finally {
                    db.close()
                }
                if (notifId != 0) {
                    NotificationManagerCompat.from(appContext).cancel(notifId)
                }
                runCatching { CarCostRepository.getInstance(appContext).refresh() }
                AppEventBus.afterDataChange(appContext)
                promptTitle?.let { runCatching { ReminderNotifier.postCostPrompt(appContext, it) } }
            } finally {
                pending.finish()
            }
        }
    }

    private fun currentOdometer(db: CarCostDatabaseHelper, vehicleId: Long): Int {
        val v = db.getAllVehicles().firstOrNull { it.id == vehicleId }
        val fuelMax = db.getFuelLogsForVehicle(vehicleId).maxOfOrNull { it.odometerKm } ?: 0
        val expMax = db.getExpenseLogsForVehicle(vehicleId).maxOfOrNull { it.odometerKm } ?: 0
        val maintMax = db.getMaintenanceRecords(vehicleId).maxOfOrNull { it.odometerKm } ?: 0
        return maxOf(v?.initialOdometerKm ?: 0, fuelMax, expMax, maintMax)
    }

    companion object {
        const val ACTION_SNOOZE_1_DAY = "com.carcoststats.app.action.SNOOZE_1_DAY"
        const val ACTION_SNOOZE_1_WEEK = "com.carcoststats.app.action.SNOOZE_1_WEEK"
        const val ACTION_MARK_DONE = "com.carcoststats.app.action.MARK_DONE"

        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_VEHICLE_ID = "extra_vehicle_id"
        const val EXTRA_CATEGORY_ID = "extra_category_id"
    }
}
