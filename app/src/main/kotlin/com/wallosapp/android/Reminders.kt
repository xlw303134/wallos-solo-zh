package com.wallosapp.android

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

const val EXTRA_SUBSCRIPTION = "subscription"

// Old installations may have queued an alarm before the upgrade.
class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork() = Result.success()
}
