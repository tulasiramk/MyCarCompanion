package com.carcoststats.app.platform.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider

class WidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCatching { QuickAddWidgetProvider.updateAll(applicationContext) }
        return Result.success()
    }
}
