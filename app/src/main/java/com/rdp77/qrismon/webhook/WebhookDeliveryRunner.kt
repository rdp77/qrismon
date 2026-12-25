package com.rdp77.qrismon.webhook

import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.EventDeliveryStore
import com.rdp77.qrismon.data.EventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WebhookDeliveryRunner(
    private val eventStore: EventDeliveryStore,
    private val webhookSender: WebhookSender,
) {
    /** Not cancellable: a request that reached the server must be recorded, or it is sent twice. */
    suspend fun deliver(event: EventEntity, settings: AppSettings): WebhookDeliveryResult = withContext(NonCancellable) {
        if (!eventStore.claim(event.eventId)) return@withContext WebhookDeliveryResult.NotDue
        when (val result = webhookSender.send(event, settings)) {
            is WebhookResult.Success -> {
                eventStore.markSent(event.eventId, result)
                WebhookDeliveryResult.Success
            }
            is WebhookResult.Failure -> {
                eventStore.markFailed(event.eventId, result)
                WebhookDeliveryResult.Failure
            }
        }
    }

    /**
     * Sends every due event once. Webhooks run in parallel, so one that times out does not hold up the
     * others. Ends because each attempt moves the event's next attempt forward.
     */
    suspend fun deliverDue(settings: suspend () -> AppSettings) {
        while (true) {
            val merchantIds = eventStore.dueMerchantIds()
            if (merchantIds.isEmpty()) return
            val current = settings()
            coroutineScope {
                merchantIds.groupBy { current.webhookFor(it)?.id }.values.forEach { sameWebhook ->
                    launch(Dispatchers.IO) { deliverDueOf(sameWebhook, settings) }
                }
            }
        }
    }

    private suspend fun deliverDueOf(merchantIds: List<String>, settings: suspend () -> AppSettings) {
        while (true) {
            val events = eventStore.dueBatch(merchantIds)
            if (events.isEmpty()) return
            events.forEach { event ->
                currentCoroutineContext().ensureActive()
                deliver(event, settings())
            }
        }
    }
}

sealed interface WebhookDeliveryResult {
    data object Success : WebhookDeliveryResult
    data object Failure : WebhookDeliveryResult

    /** Already sent, or another sender is working on it. */
    data object NotDue : WebhookDeliveryResult
}
