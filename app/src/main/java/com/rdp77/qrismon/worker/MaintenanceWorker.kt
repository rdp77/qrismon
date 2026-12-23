package com.rdp77.qrismon.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rdp77.qrismon.AppGraph
import java.util.concurrent.TimeUnit

/** Safety net: picks up events left behind by a killed process, trims old data, checks health. */
class MaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val graph = AppGraph.get(applicationContext)
        graph.eventRepository.prune()
        graph.debugNotificationRepository.prune()
        graph.healthMonitor.check()
        WebhookDeliveryWorker.schedule(applicationContext)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "qrismon_maintenance"
        private const val INTERVAL_MINUTES = 15L

        fun ensureScheduled(context: Context) {
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<MaintenanceWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES).build(),
            )
        }
    }
}
