package com.carcoststats.app.platform.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.carcoststats.app.MainActivity
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses
import com.carcoststats.app.data.reminders.reminderStage
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ReminderNotifier {
    const val CHANNEL_ID = "service_reminders"
    const val CHANNEL_URGENT_ID = "service_reminders_urgent"
    const val NOTIFIED_PREFS = "reminder_notified"

    fun isUrgentStage(stage: ReminderStage): Boolean =
        stage == ReminderStage.OVERDUE || stage == ReminderStage.TODAY

    fun channelIdForStage(stage: ReminderStage): String =
        if (isUrgentStage(stage)) CHANNEL_URGENT_ID else CHANNEL_ID

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.notifications_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_URGENT_ID, context.getString(R.string.notifications_channel_urgent_name), NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    /**
     * After a service reminder is marked done from its notification, offers to log what was paid.
     * Tapping opens the app straight on the add-expense form (the cost is the part people forget).
     */
    fun postCostPrompt(context: Context, title: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        ensureChannel(context)
        val open = android.content.Intent(context, com.carcoststats.app.MainActivity::class.java).apply {
            action = android.content.Intent.ACTION_MAIN
            putExtra(com.carcoststats.app.MainActivity.EXTRA_QUICK_ACTION, com.carcoststats.app.MainActivity.ACTION_ADD_EXPENSE)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = android.app.PendingIntent.getActivity(
            context, COST_PROMPT_REQUEST, open,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val appLocked = com.carcoststats.app.platform.security.AppLock.isEnabled(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(context.getString(R.string.notifications_cost_prompt_title))
            .setContentText(if (appLocked) context.getString(R.string.notifications_cost_prompt_body_private) else context.getString(R.string.notifications_cost_prompt_body, title))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setTimeoutAfter(6 * 60 * 60 * 1000L)
        try {
            NotificationManagerCompat.from(context).notify(COST_PROMPT_ID, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private const val COST_PROMPT_ID = 0x0C057
    private const val COST_PROMPT_REQUEST = 0x0C058

    fun run(context: Context) {
        ensureChannel(context)
        val notified = context.getSharedPreferences(NOTIFIED_PREFS, Context.MODE_PRIVATE)
        val db = CarCostDatabaseHelper(context.applicationContext)
        val today = LocalDate.now()
        try {
            val categories = db.getMaintenanceCategories()
            val vehicles = db.getAllVehicles()
            // Document expiry: each document once; general ones are reported under the first vehicle's name
            db.getAllDocuments().filter { it.expiryDate.isNotBlank() }.forEach { d ->
                val owner = vehicles.firstOrNull { it.id == d.vehicleId }
                // Insurance already has its own renewal reminder when the dates match
                if (d.type == DocumentType.INSURANCE && owner != null && owner.insuranceNextDueDate == d.expiryDate) return@forEach
                evaluate(
                    context, notified, "doc:${d.id}", owner?.name ?: context.getString(R.string.notifications_documents_group), context.getString(R.string.notifications_doc_expires, d.title),
                    d.expiryDate, 0, 0, today, windowDays = d.remindDaysBefore, expiry = true
                )
            }
            vehicles.forEach { v ->
                val fuel = db.getFuelLogsForVehicle(v.id)
                val exp = db.getExpenseLogsForVehicle(v.id)
                val odo = maxOf(
                    v.initialOdometerKm,
                    fuel.maxOfOrNull { it.odometerKm } ?: 0,
                    exp.maxOfOrNull { it.odometerKm } ?: 0
                )
                db.getRemindersForVehicle(v.id).forEach { r ->
                    evaluate(context, notified, "rem:${r.id}", v.name, r.title, r.dueDate, r.dueOdometerKm, odo, today, reminderId = r.id, vehicleId = v.id)
                }
                // Maintenance due dates / odometer targets (only categories with a service logged)
                val records = db.getMaintenanceRecords(v.id)
                val maintOdo = maxOf(odo, records.maxOfOrNull { it.odometerKm } ?: 0)
                buildMaintenanceStatuses(categories, db.getMaintenanceIntervals(v.id), records, maintOdo, null, today)
                    .filter { it.isTracked && it.hasSchedule && it.stage != ReminderStage.NONE }
                    .forEach { st ->
                        evaluate(
                            context, notified, "mnt:${v.id}:${st.category.id}", v.name,
                            context.getString(R.string.notifications_service_due, st.category.name), st.dueDate, st.dueOdometerKm, maintOdo, today,
                            vehicleId = v.id, categoryId = st.category.id
                        )
                    }
                if (v.insuranceNextDueDate.isNotBlank()) {
                    evaluate(context, notified, "ins:${v.id}", v.name, context.getString(R.string.notifications_insurance_renewal), v.insuranceNextDueDate, 0, odo, today)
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
        today: LocalDate,
        windowDays: Int = 7,
        expiry: Boolean = false,
        reminderId: Long = 0L,
        vehicleId: Long = 0L,
        categoryId: Long = 0L
    ) {
        val snoozeUntil = notified.getString("snooze_until:$kind", null)
        if (!snoozeUntil.isNullOrBlank()) {
            val until = runCatching { LocalDate.parse(snoozeUntil) }.getOrNull()
            if (until != null && today.isBefore(until)) return
        }
        var stage = reminderStage(dueDate, dueOdo, currentOdo, today)
        if (stage == ReminderStage.NONE && windowDays > 7 && dueDate.isNotBlank()) {
            // Documents can ask for an earlier heads-up than the usual 7 days
            val left = runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(dueDate)) }.getOrNull()
            if (left != null && left in 0..windowDays.toLong()) stage = ReminderStage.WEEK
        }
        if (stage == ReminderStage.NONE) return

        // Overdue items are repeated weekly; every other stage fires once per due date/odometer.
        val weekTag = if (stage == ReminderStage.OVERDUE) ":w${today.toEpochDay() / 7}" else ""
        val key = "$kind:$dueDate:$dueOdo:${stage.name}$weekTag"
        if (notified.getBoolean(key, false)) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val daysLeft = runCatching {
            if (dueDate.isBlank()) null else ChronoUnit.DAYS.between(today, LocalDate.parse(dueDate))
        }.getOrNull()
        val daysCount = (daysLeft ?: if (expiry) windowDays.toLong() else 7L).toInt().coerceAtLeast(1)
        val body = when (stage) {
            ReminderStage.OVERDUE -> context.getString(if (expiry) R.string.notifications_expired_body else R.string.notifications_overdue_body)
            ReminderStage.TODAY -> context.getString(if (expiry) R.string.notifications_expires_today else R.string.notifications_due_today)
            ReminderStage.TOMORROW -> context.getString(if (expiry) R.string.notifications_expires_tomorrow else R.string.notifications_due_tomorrow)
            ReminderStage.WEEK -> context.resources.getQuantityString(
                if (expiry) R.plurals.notifications_expires_in_days else R.plurals.notifications_due_in_days,
                daysCount,
                daysCount
            )
            ReminderStage.ODO_SOON -> context.getString(R.string.notifications_due_within_500km)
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
        fun actionPending(actionName: String, reqOffset: Int): PendingIntent {
            val actIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                this.action = actionName
                putExtra(ReminderActionReceiver.EXTRA_NOTIFICATION_ID, id)
                putExtra(ReminderActionReceiver.EXTRA_KIND, kind)
                putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderActionReceiver.EXTRA_VEHICLE_ID, vehicleId)
                putExtra(ReminderActionReceiver.EXTRA_CATEGORY_ID, categoryId)
            }
            return PendingIntent.getBroadcast(
                context,
                id * 31 + reqOffset,
                actIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val channelId = channelIdForStage(stage)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("$vehicleName: $title")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(if (isUrgentStage(stage)) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, context.getString(R.string.notifications_snooze_1d), actionPending(ReminderActionReceiver.ACTION_SNOOZE_1_DAY, 1))
            .addAction(0, context.getString(R.string.notifications_snooze_1w), actionPending(ReminderActionReceiver.ACTION_SNOOZE_1_WEEK, 2))
        if (reminderId > 0L || (vehicleId > 0L && categoryId > 0L)) {
            builder.addAction(0, context.getString(R.string.notifications_mark_done), actionPending(ReminderActionReceiver.ACTION_MARK_DONE, 3))
        }
        // With app lock on, keep vehicle names and reminder titles off the lock screen.
        if (com.carcoststats.app.platform.security.AppLock.isEnabled(context)) {
            val publicVersion = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(context.getString(R.string.notifications_private_title))
                .setContentText(context.getString(R.string.notifications_private_body))
                .build()
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
        }
        val notification = builder.build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
            notified.edit().putBoolean(key, true).apply()
        } catch (_: SecurityException) {
            // Notification permission not granted yet; try again on the next check.
        }
    }
}
