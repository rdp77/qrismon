package com.rdp77.qrismon.notification

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.rdp77.qrismon.AppGraph
import com.rdp77.qrismon.worker.MaintenanceWorker
import com.rdp77.qrismon.worker.WebhookDeliveryWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class QrisNotificationListenerService : NotificationListenerService() {
    private val processor by lazy {
        NotificationProcessor(applicationContext, packageManager)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        AppGraph.get(applicationContext).applicationScope.launch {
            processor.process(sbn)
        }
    }

    override fun onListenerConnected() {
        val missed = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
        AppGraph.get(applicationContext).applicationScope.launch {
            processor.recoverMissed(missed)
            AppGraph.get(applicationContext).healthMonitor.check()
            // Events a killed process left behind.
            WebhookDeliveryWorker.schedule(applicationContext)
            MaintenanceWorker.ensureScheduled(applicationContext)
        }
        AppGraph.get(applicationContext).applicationScope.launch {
            val settings = AppGraph.get(applicationContext).settingsRepository.settings.first()
            if (settings.qrismonActive) {
                WatcherForegroundService.start(applicationContext)
            } else {
                WatcherForegroundService.stop(applicationContext)
            }
        }
        super.onListenerConnected()
    }

    override fun onListenerDisconnected() {
        NotificationListenerService.requestRebind(
            ComponentName(this, QrisNotificationListenerService::class.java),
        )
        super.onListenerDisconnected()
    }
}
