package com.rdp77.qrismon.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.RetryPolicy
import com.rdp77.qrismon.webhook.WebhookResult
import kotlinx.coroutines.flow.Flow

class EventRepository(
    private val eventDao: EventDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : EventDeliveryStore {
    fun pagedHistory(query: String, filter: HistoryFilter): Flow<PagingData<HistoryItem>> {
        return Pager(
            config = PagingConfig(pageSize = 30, initialLoadSize = 30),
            pagingSourceFactory = { eventDao.historySource(query.trim(), filter.name) },
        ).flow
    }

    fun event(eventId: String): Flow<EventEntity?> = eventDao.observeEvent(eventId)

    suspend fun enqueue(event: QrisPaymentEvent, status: DeliveryStatus = DeliveryStatus.Pending): EventEntity {
        val entity = EventEntity.fromEvent(event).copy(status = status)
        eventDao.insert(entity)
        return entity
    }

    /** Stores [event] unless [paymentKey] was recorded before; null for duplicates. */
    suspend fun recordIfNew(event: QrisPaymentEvent, paymentKey: String, status: DeliveryStatus): EventEntity? {
        val entity = EventEntity.fromEvent(event).copy(status = status)
        return entity.takeIf { eventDao.insertIfNew(it, SeenPaymentEntity(paymentKey, clock())) }
    }

    val dailyTotals: Flow<List<DailyTotal>> = eventDao.observeDailyTotals()

    suspend fun realPayments(): List<EventEntity> = eventDao.realPayments()

    suspend fun prune() {
        eventDao.deleteFinishedOlderThan(clock() - EVENT_RETENTION_MS)
        eventDao.deleteSeenOlderThan(clock() - SEEN_RETENTION_MS)
    }

    suspend fun countRepeatedlyFailing(): Int = eventDao.countFailing(FAILING_AFTER_ATTEMPTS)

    /** Manual retry: ignores backoff and the attempt limit, except for events being sent right now. */
    suspend fun retryFailedNow() = eventDao.retryFailedNow()

    /** When the next waiting event may be sent; null when nothing waits. */
    suspend fun nextAttemptAt(): Long? = eventDao.nextAttemptAt()

    suspend fun clearHistory() = eventDao.clearHistory()

    override suspend fun dueMerchantIds(): List<String> = eventDao.dueMerchantIds(clock())

    override suspend fun dueBatch(merchantIds: List<String>): List<EventEntity> = eventDao.due(merchantIds, clock())

    override suspend fun claim(eventId: String): Boolean {
        val now = clock()
        return eventDao.claim(eventId, now = now, leaseUntil = now + RetryPolicy.CLAIM_LEASE_MS) == 1
    }

    override suspend fun markSent(eventId: String, result: WebhookResult.Success) {
        eventDao.recordDeliveryResult(
            eventId = eventId,
            status = DeliveryStatus.Sent,
            lastError = "",
            nextAttemptAtMillis = RetryPolicy.NEVER,
            attempt = WebhookAttemptEntity.fromResult(eventId, result, clock()),
        )
    }

    override suspend fun markFailed(eventId: String, result: WebhookResult.Failure) {
        val attempt = WebhookAttemptEntity.fromResult(eventId, result, clock())
        val attempts = (eventDao.find(eventId)?.attempts ?: 0) + 1
        eventDao.recordDeliveryResult(
            eventId = eventId,
            status = DeliveryStatus.Failed,
            lastError = attempt.error,
            nextAttemptAtMillis = RetryPolicy.nextAttemptAt(attempts, clock()),
            attempt = attempt,
        )
    }

    fun attempts(eventId: String): Flow<List<WebhookAttemptEntity>> = eventDao.observeAttempts(eventId)

    /** Stores a manual "Send test" so it shows in History with its attempt; never retried. */
    suspend fun recordTest(event: EventEntity, result: WebhookResult) {
        eventDao.insert(event)
        when (result) {
            is WebhookResult.Success -> markSent(event.eventId, result)
            is WebhookResult.Failure -> markFailed(event.eventId, result)
        }
    }

    companion object {
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        const val EVENT_RETENTION_MS = 365 * DAY_MS

        /** Also the oldest notification a scan may recover: older ones may have lost their seen mark. */
        const val SEEN_RETENTION_MS = 30 * DAY_MS
        private const val FAILING_AFTER_ATTEMPTS = 3
    }
}

/** Real payments of one local day; [day] is yyyy-MM-dd. */
data class DailyTotal(val day: String, val count: Int, val amount: Long)

/** History list filter; names are matched in [EventDao.historySource]. */
enum class HistoryFilter { All, In, Out, Heartbeat, Failed }

enum class HistoryKind { IN, OUT, HEARTBEAT }

/** One History row. Which fields are set depends on [kind], see [EventDao.historySource]. */
data class HistoryItem(
    val kind: HistoryKind,
    val itemKey: String,
    /** Set for IN and OUT; opens the event detail. */
    val eventId: String?,
    val atMillis: Long,
    /** IN: source app. OUT and HEARTBEAT: webhook name. */
    val title: String,
    /** IN: notification title or text. OUT and HEARTBEAT: target URL. */
    val subtitle: String,
    val amount: Long?,
    val sender: String?,
    val success: Boolean,
    val responseCode: Int?,
    val error: String,
    val isTest: Boolean,
    val isSimulated: Boolean,
    /** Simulation mode IN / OUT / ALL, null for real events. */
    val simMode: String?,
    /** IN only. */
    val deliveryStatus: DeliveryStatus?,
    /** IN: delivery attempts. OUT: attempts to this webhook. */
    val attempts: Int?,
    /** HEARTBEAT only. */
    val listener: Boolean?,
    /** HEARTBEAT only. */
    val batt: Int?,
)

interface EventDeliveryStore {
    /** Merchants that have at least one event whose next attempt is due. */
    suspend fun dueMerchantIds(): List<String>

    /** Events of [merchantIds] whose next attempt is due, oldest first. */
    suspend fun dueBatch(merchantIds: List<String>): List<EventEntity>

    /** Takes [eventId] for sending; false when it is sent, not due, or taken by another sender. */
    suspend fun claim(eventId: String): Boolean
    suspend fun markSent(eventId: String, result: WebhookResult.Success)
    suspend fun markFailed(eventId: String, result: WebhookResult.Failure)
}
