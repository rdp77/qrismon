package com.rdp77.qrismon.notification

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.StatusBarNotification
import android.util.Log
import com.rdp77.qrismon.AppGraph
import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.EventEntity
import com.rdp77.qrismon.data.EventRepository
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.ObservedNotification
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.merchant.MerchantRegistry
import com.rdp77.qrismon.webhook.WebhookDeliveryResult
import com.rdp77.qrismon.worker.WebhookDeliveryWorker
import kotlinx.coroutines.flow.first

class NotificationProcessor(
    private val context: Context,
    private val packageManager: PackageManager,
    private val graph: AppGraph.Container = AppGraph.get(context),
) {
    suspend fun process(sbn: StatusBarNotification) {
        runCatching {
            val settings = graph.settingsRepository.settings.first()

            if (settings.qrismonActive && settings.debugModeEnabled && sbn.packageName in settings.debugWatchedPackages) {
                graph.debugNotificationRepository.insert(
                    DebugNotificationPayloadBuilder.build(sbn, packageManager),
                )
            }

            if (!sbn.mayCarryPayment()) return

            handle(sbn.toObservedNotification(), sbn.key, settings)
        }.onFailure { error ->
            Log.e(TAG, "Failed to process notification from ${sbn.packageName}", error)
        }
    }

    /** Handles payments still in the tray that were posted while the listener was not running. */
    suspend fun recoverMissed(notifications: List<StatusBarNotification>) {
        val since = maxOf(
            graph.settingsRepository.monitoringSince(),
            System.currentTimeMillis() - EventRepository.SEEN_RETENTION_MS,
        )
        val settings = graph.settingsRepository.settings.first()
        notifications
            .filter { it.postTime >= since && it.mayCarryPayment() }
            .sortedBy { it.postTime }
            .forEach { sbn ->
                runCatching { handle(sbn.toObservedNotification(), sbn.key, settings) }
                    .onFailure { Log.e(TAG, "Failed to recover notification from ${sbn.packageName}", it) }
            }
    }

    /**
     * Same path for real and simulated notifications: active/debug gates, matcher,
     * dedupe, store, webhook. [simulated] only changes the event type.
     */
    suspend fun handle(
        observed: ObservedNotification,
        key: String,
        settings: AppSettings,
        simulated: Boolean = false,
        deliver: Boolean = true,
    ): Outcome {
        if (!settings.qrismonActive) return Outcome.Inactive
        if (settings.debugModeEnabled) return Outcome.DebugMode

        val parsers = MerchantRegistry.selectedParsers(settings.selectedMerchantIds)
        val status = if (deliver) DeliveryStatus.Pending else DeliveryStatus.Skipped
        val recorded = graph.matcher.match(observed, parsers)
            .map { if (simulated) it.copy(type = QrisPaymentEvent.SIMULATED_TYPE) else it }
            .mapNotNull {
                graph.eventRepository.recordIfNew(it, "$key|${observed.postedAtMillis}|${it.payment.amount}", status)
            }

        if (deliver) send(recorded, settings)
        return Outcome.Recorded(recorded.size)
    }

    /** Store + send to webhooks; the worker takes over what is not sent here. */
    suspend fun deliverEvents(events: List<QrisPaymentEvent>, settings: AppSettings) {
        send(events.map { graph.eventRepository.enqueue(it) }, settings)
    }

    private suspend fun send(queuedEvents: List<EventEntity>, settings: AppSettings) {
        if (queuedEvents.isEmpty()) return
        // Planned first, so the events are still sent soon if Android kills the process during a send.
        // The worker may start right away; claiming keeps an event from being sent twice.
        runCatching { WebhookDeliveryWorker.schedule(context) }
            .onFailure { Log.e(TAG, "Failed to plan fallback delivery", it) }

        var hasDeliveryFailure = false
        queuedEvents.forEach { queuedEvent ->
            runCatching {
                graph.webhookDeliveryRunner.deliver(queuedEvent, settings)
            }.onSuccess { deliveryResult ->
                if (deliveryResult is WebhookDeliveryResult.Failure) {
                    hasDeliveryFailure = true
                }
            }.onFailure { error ->
                hasDeliveryFailure = true
                Log.e(TAG, "Failed to deliver queued event ${queuedEvent.eventId}", error)
            }
        }

        if (hasDeliveryFailure) {
            WebhookDeliveryWorker.schedule(context)
        }
    }

    enum class SimulationMode { IN, OUT, ALL }

    sealed interface Outcome {
        data object Inactive : Outcome
        data object DebugMode : Outcome
        data class Recorded(val count: Int) : Outcome
    }

    /** Group summaries and ongoing notifications never carry a single transaction. */
    private fun StatusBarNotification.mayCarryPayment(): Boolean =
        !isOngoing && notification.flags and Notification.FLAG_GROUP_SUMMARY == 0

    private fun StatusBarNotification.toObservedNotification(): ObservedNotification {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val appName = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)

        return ObservedNotification(
            sourcePackage = packageName,
            sourceApp = appName,
            title = title,
            text = text,
            bigText = bigText,
            postedAtMillis = postTime,
        )
    }

    private companion object {
        const val TAG = "QrisNotification"
    }
}
