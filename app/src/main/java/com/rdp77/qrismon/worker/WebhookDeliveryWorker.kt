package com.rdp77.qrismon.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rdp77.qrismon.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class WebhookDeliveryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val graph = AppGraph.get(applicationContext)
        try {
            graph.webhookDeliveryRunner.deliverDue { graph.settingsRepository.settings.first() }
            graph.healthMonitor.check()
            // Append: replacing the unique work from inside it would cancel this run.
            schedule(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Delivery run failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "WebhookDeliveryWorker"
        private const val UNIQUE_WORK_NAME = "qris_webhook_delivery"

        /** Plans the next run for the earliest event still waiting; does nothing when none is. */
        suspend fun schedule(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
            val dueAt = AppGraph.get(context).eventRepository.nextAttemptAt() ?: return
            val delayMillis = (dueAt - System.currentTimeMillis()).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<WebhookDeliveryWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
        }
    }
}
