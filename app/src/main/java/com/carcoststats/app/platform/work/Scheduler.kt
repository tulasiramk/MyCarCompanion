package com.carcoststats.app.platform.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.carcoststats.app.data.backup.BackupManager
import java.util.concurrent.TimeUnit

object Scheduler {
    private const val BACKUP_WORK = "auto_backup"
    private const val BACKUP_PERIODIC = "auto_backup_periodic"
    private const val REMINDER_PERIODIC = "reminder_check_periodic"
    private const val REMINDER_ONCE = "reminder_check_once"
    private const val WIDGET_PERIODIC = "widget_update_periodic"

    private fun network() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * KEEP = debounce: while a backup is already queued it will read the latest data when it runs.
     * A change that lands while a backup is running is caught by the dirty counter in [BackupWorker].
     */
    fun enqueueBackup(
        context: Context,
        delaySeconds: Long,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP
    ) {
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setConstraints(network())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(BACKUP_WORK, policy, request)
    }

    fun refreshBackupPeriodic(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (BackupManager.isAutoBackupReady(context)) {
            val request = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)
                .setConstraints(network())
                .build()
            wm.enqueueUniquePeriodicWork(BACKUP_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            wm.cancelUniqueWork(BACKUP_PERIODIC)
        }
    }

    fun ensureScheduled(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val reminders = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(REMINDER_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, reminders)
        val widgetWork = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(6, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(WIDGET_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, widgetWork)
        refreshBackupPeriodic(context)
    }

    fun checkRemindersSoon(context: Context) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(5L, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(REMINDER_ONCE, ExistingWorkPolicy.REPLACE, request)
    }
}
