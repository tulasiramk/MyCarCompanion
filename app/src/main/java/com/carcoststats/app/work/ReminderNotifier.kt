package com.carcoststats.app.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.carcoststats.app.MainActivity
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.ReminderStage
import com.carcoststats.app.data.reminderStage
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ReminderNotifier {
    private const val CHANNEL_ID = "service_reminders"
    private const val NOTIFIED_PREFS = "reminder_notified"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Service & renewal reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun run(context: Context) {
        ensureChannel(context)
        val notified = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
        val db = CarCostDatabaseHelper(context.applicationContext)
        val today = LocalDate.now()
        try {
            db.getAllVehicles().forEach { v ->
                val fuel = db.getFuelLogsForVehicle(v.id)
                val exp = db.getExpenseLogsForVehicle(v.id)
                val odo = maxOf(
                    v.initialOdometerKm,
                    fuel.maxOfOrNull { it.odometerKm } ?: 0,
                    exp.maxOfOrNull { it.odometerKm } ?: 0
                )
                db.getRemindersForVehicle(v.id).forEach { r ->
                    evaluate(context, notified, "rem:${r.id}", v.name, r.title, r.dueDate, r.dueOdometerKm, odo, today)
                }
                if (v.insuranceNextDueDate.isNotBlank()) {
                    evaluate(context, notified, "ins:${v.id}", v.name, "Insurance renewal", v.insuranceNextDueDate, 0, odo, today)
                }
            }
        } finally {
            db.close()
        }
    }

    private fun evaluate(
        context: Context,
        notified: android.content.SharedPreferences,
        kind: String,
        vehicleName: String,
        title: String,
        dueDate: String,
        dueOdo: Int,
        currentOdo: Int,
        today: LocalDate
    ) {
        val stage = reminderStage(dueDate, dueOdo, currentOdo, today)
        if (stage == ReminderStage.NONE) return

        // Overdue items are repeated weekly; every other stage fires once per due date/odometer.
        val weekTag = if (stage == ReminderStage.OVERDUE) ":w${today.toEpochDay() / 7}" else ""
        val key = "$kind:$dueDate:$dueOdo:${stage.name}$weekTag"
        if (notified.getBoolean(key, false)) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val daysLeft = runCatching {
            if (dueDate.isBlank()) null else ChronoUnit.DAYS.between(today, LocalDate.parse(dueDate))
        }.getOrNull()
        val body = when (stage) {
            ReminderStage.OVERDUE -> "Overdue - please schedule it."
            ReminderStage.TODAY -> "Due today."
            ReminderStage.TOMORROW -> "Due tomorrow."
            ReminderStage.WEEK -> "Due in ${daysLeft ?: 7} days."
            ReminderStage.ODO_SOON -> "Due within 500 km."
            ReminderStage.NONE -> return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra(MainActivity.EXTRA_QUICK_ACTION, MainActivity.ACTION_OPEN_REMINDERS)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val id = key.hashCode()
        val pending = PendingIntent.getActivity(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("$vehicleName: $title")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
            notified.edit().putBoolean(key, true).apply()
        } catch (_: SecurityException) {
            // Notification permission not granted yet; try again on the next check.
        }
    }
}
