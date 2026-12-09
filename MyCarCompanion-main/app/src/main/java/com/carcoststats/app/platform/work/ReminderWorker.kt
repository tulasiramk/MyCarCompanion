package com.carcoststats.app.platform.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.receipts.ReceiptStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching { ReminderNotifier.run(applicationContext) }
        purgeOrphanFiles()
        Result.success()
    }

    /**
     * Deletes receipt and locker files that no entry refers to any more (for example after an entry was deleted).
     * Files from the last 3 days are always kept, which also covers the undo window and attachments that are
     * added before their entry is saved.
     */
    private suspend fun purgeOrphanFiles() {
        runCatching {
            val repo = CarCostRepository.getInstance(applicationContext)
            val minAge = 3L * 24 * 60 * 60 * 1000
            ReceiptStore.purgeUnreferenced(applicationContext, repo.allReceiptPaths(), minAge)
            DocumentStore.purgeUnreferenced(applicationContext, repo.allDocumentPaths(), minAge)
        }
    }
}
