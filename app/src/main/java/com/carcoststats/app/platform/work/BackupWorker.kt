package com.carcoststats.app.platform.work

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import com.carcoststats.app.data.backup.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val prefs = ctx.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
        if (!BackupManager.isAutoBackupReady(ctx)) return@withContext Result.success()

        val uri = Uri.parse(prefs.getString(BackupManager.KEY_URI, "") ?: "")
        val seqAtStart = prefs.getLong(BackupManager.KEY_DIRTY_SEQ, 0L)
        try {
            BackupManager.writeToUri(ctx, uri, BackupManager.getAutoBackupPassphrase(ctx))
            prefs.edit()
                .putLong(BackupManager.KEY_LAST_SUCCESS, System.currentTimeMillis())
                .remove(BackupManager.KEY_LAST_ERROR)
                .apply()
            // Something changed while this backup was running: go again.
            if (prefs.getLong(BackupManager.KEY_DIRTY_SEQ, 0L) != seqAtStart) {
                Scheduler.enqueueBackup(ctx, 5L, ExistingWorkPolicy.APPEND_OR_REPLACE)
            }
            Result.success()
        } catch (e: Exception) {
            prefs.edit()
                .putString(BackupManager.KEY_LAST_ERROR, e.message ?: e.javaClass.simpleName)
                .apply()
            if (runAttemptCount >= 6) Result.failure() else Result.retry()
        }
    }
}
