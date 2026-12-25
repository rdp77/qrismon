package com.rdp77.qrismon.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.paging.PagingSource
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.RetryPolicy
import kotlinx.coroutines.flow.Flow

/** Manual webhook tests are history-only; they are never retried. */
private const val WAITING = "status NOT IN ('Sent', 'Skipped') AND type != 'qris.webhook.test'"

@Dao
interface EventDao {
    @Query("DELETE FROM webhook_attempts")
    suspend fun deleteAllAttempts()

    @Query("DELETE FROM qris_events")
    suspend fun deleteAllEvents()

    /** Clear History: events and their send attempts. Pending retries are dropped too. */
    @Transaction
    suspend fun clearHistory() {
        deleteAllAttempts()
        deleteAllEvents()
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: EventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeen(payment: SeenPaymentEntity): Long

    /** False when this payment was recorded before. One transaction, so a crash loses neither half. */
    @Transaction
    suspend fun insertIfNew(event: EventEntity, seen: SeenPaymentEntity): Boolean {
        if (insertSeen(seen) == -1L) return false
        insert(event)
        return true
    }

    @Query("DELETE FROM seen_payments WHERE seenAtMillis < :before")
    suspend fun deleteSeenOlderThan(before: Long)

    /** Keeps events that still have an automatic retry ahead. */
    @Query(
        """
        DELETE FROM qris_events
        WHERE createdAtMillis < :before AND NOT ($WAITING AND nextAttemptAtMillis != ${RetryPolicy.NEVER})
        """,
    )
    suspend fun deleteFinishedOlderThan(before: Long)

    /** Real payments per local day, newest first. */
    @Query(
        """
        SELECT date(createdAtMillis / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS count, SUM(amount) AS amount
        FROM qris_events
        WHERE type = '${QrisPaymentEvent.TYPE}'
        GROUP BY day
        ORDER BY day DESC
        """,
    )
    fun observeDailyTotals(): Flow<List<DailyTotal>>

    @Query("SELECT * FROM qris_events WHERE type = '${QrisPaymentEvent.TYPE}' ORDER BY createdAtMillis ASC")
    suspend fun realPayments(): List<EventEntity>

    /**
     * History timeline: incoming notifications, every webhook send, and every heartbeat in one
     * list. Manual test events show under In and Out with isTest set.
     * [filter] is a [HistoryFilter] name.
     *
     * Each part filters itself and the ORDER BY sits on the UNION, so SQLite merges the three time
     * indexes and stops after one page. Wrapping the UNION in a filtered SELECT sorts everything.
     */
    @Query(
        """
        SELECT 'IN' AS kind, 'in:' || eventId AS itemKey, eventId, createdAtMillis AS atMillis,
            sourceApp AS title, CASE WHEN title = '' THEN text ELSE title END AS subtitle,
            amount, CASE WHEN type = 'qris.payment.simulated' THEN '' ELSE TRIM(COALESCE(senderName, '') || ' ' || COALESCE(paymentSource, '')) END AS sender,
            CASE WHEN status = 'Failed' THEN 0 ELSE 1 END AS success, lastResponseCode AS responseCode,
            lastError AS error, type = 'qris.webhook.test' AS isTest, type = 'qris.payment.simulated' AS isSimulated,
            CASE WHEN type != 'qris.payment.simulated' THEN NULL WHEN status = 'Skipped' THEN 'IN'
                WHEN paymentSource = 'simulation:out' THEN 'OUT' ELSE 'ALL' END AS simMode,
            status AS deliveryStatus, attempts,
            NULL AS listener, NULL AS batt
        FROM qris_events
        WHERE :filter IN ('All', 'In')
            AND (:query = '' OR sourceApp || ' ' || sourcePackage || ' ' || merchantId || ' ' || title || ' ' || text || ' '
                || bigText || ' ' || COALESCE(senderName, '') || ' ' || COALESCE(paymentSource, '') || ' '
                || status || ' ' || CAST(amount AS TEXT) LIKE '%' || :query || '%')
        UNION ALL
        -- One row per event x webhook: latest attempt plus attempt count (retries collapse).
        SELECT 'OUT', 'out:' || a.eventId || ':' || a.webhookUrl, a.eventId, a.attemptedAtMillis,
            a.webhookName, a.webhookUrl,
            e.amount, CASE WHEN e.type = 'qris.payment.simulated' THEN ''
                ELSE TRIM(COALESCE(e.senderName, '') || ' ' || COALESCE(e.paymentSource, '')) END,
            a.success, a.responseCode, a.error, e.type = 'qris.webhook.test', e.type = 'qris.payment.simulated',
            CASE WHEN e.type != 'qris.payment.simulated' THEN NULL
                WHEN e.paymentSource = 'simulation:out' THEN 'OUT' ELSE 'ALL' END,
            NULL,
            (SELECT COUNT(*) FROM webhook_attempts c WHERE c.eventId = a.eventId AND c.webhookUrl = a.webhookUrl),
            NULL, NULL
        FROM webhook_attempts a
        JOIN qris_events e ON e.eventId = a.eventId
        WHERE (:filter IN ('All', 'Out') OR (:filter = 'Failed' AND a.success = 0))
            AND NOT EXISTS (
                SELECT 1 FROM webhook_attempts n
                WHERE n.eventId = a.eventId AND n.webhookUrl = a.webhookUrl AND n.id > a.id
            )
            AND (:query = '' OR a.webhookName || ' ' || a.webhookUrl || ' ' || a.error || ' ' || e.sourceApp || ' '
                || COALESCE(e.senderName, '') || ' ' || CAST(e.amount AS TEXT) LIKE '%' || :query || '%')
        UNION ALL
        SELECT 'HEARTBEAT', 'hb:' || id, NULL, sentAtMillis,
            webhookName, url, NULL, NULL, success, responseCode, error, 0, 0, NULL, NULL, NULL,
            listener, batt
        FROM heartbeat_logs
        WHERE (:filter IN ('All', 'Heartbeat') OR (:filter = 'Failed' AND success = 0))
            AND (:query = '' OR 'heartbeat ' || webhookName || ' ' || url || ' ' || error LIKE '%' || :query || '%')
        ORDER BY atMillis DESC, itemKey DESC
        """,
    )
    fun historySource(query: String, filter: String): PagingSource<Int, HistoryItem>

    @Query("SELECT * FROM qris_events WHERE eventId = :eventId")
    fun observeEvent(eventId: String): Flow<EventEntity?>

    @Query("SELECT * FROM qris_events WHERE eventId = :eventId")
    suspend fun find(eventId: String): EventEntity?

    @Query("SELECT DISTINCT merchantId FROM qris_events WHERE $WAITING AND nextAttemptAtMillis <= :now")
    suspend fun dueMerchantIds(now: Long): List<String>

    @Query(
        """
        SELECT * FROM qris_events
        WHERE merchantId IN (:merchantIds) AND $WAITING AND nextAttemptAtMillis <= :now
        ORDER BY createdAtMillis ASC LIMIT :limit
        """,
    )
    suspend fun due(merchantIds: List<String>, now: Long, limit: Int = 10): List<EventEntity>

    @Query("SELECT MIN(nextAttemptAtMillis) FROM qris_events WHERE $WAITING AND nextAttemptAtMillis != ${RetryPolicy.NEVER}")
    suspend fun nextAttemptAt(): Long?

    /** Atomic: of several senders racing for one event, only one gets 1 back. */
    @Query(
        """
        UPDATE qris_events
        SET status = 'Sending', lastError = '', nextAttemptAtMillis = :leaseUntil, updatedAtMillis = :now
        WHERE eventId = :eventId AND status NOT IN ('Sent', 'Skipped') AND nextAttemptAtMillis <= :now
        """,
    )
    suspend fun claim(eventId: String, now: Long, leaseUntil: Long): Int

    @Query("UPDATE qris_events SET nextAttemptAtMillis = 0 WHERE status = 'Failed'")
    suspend fun retryFailedNow()

    @Query("SELECT COUNT(*) FROM qris_events WHERE $WAITING AND status != 'Pending' AND attempts >= :minAttempts")
    suspend fun countFailing(minAttempts: Int): Int

    @Query(
        """
        UPDATE qris_events
        SET status = :status,
            attempts = attempts + 1,
            lastError = :lastError,
            lastResponseCode = :lastResponseCode,
            lastResponseMessage = :lastResponseMessage,
            lastResponseBody = :lastResponseBody,
            lastWebhookAttemptAtMillis = :lastWebhookAttemptAtMillis,
            lastWebhookUrl = :lastWebhookUrl,
            nextAttemptAtMillis = :nextAttemptAtMillis,
            updatedAtMillis = :updatedAtMillis
        WHERE eventId = :eventId
        """,
    )
    suspend fun updateDeliveryResult(
        eventId: String,
        status: DeliveryStatus,
        lastError: String,
        lastResponseCode: Int?,
        lastResponseMessage: String,
        lastResponseBody: String,
        lastWebhookUrl: String,
        nextAttemptAtMillis: Long,
        lastWebhookAttemptAtMillis: Long = System.currentTimeMillis(),
        updatedAtMillis: Long = System.currentTimeMillis(),
    )

    @Insert
    suspend fun insertAttempt(attempt: WebhookAttemptEntity)

    @Query("SELECT * FROM webhook_attempts WHERE eventId = :eventId ORDER BY attemptedAtMillis DESC, id DESC")
    fun observeAttempts(eventId: String): Flow<List<WebhookAttemptEntity>>

    @Transaction
    suspend fun recordDeliveryResult(
        eventId: String,
        status: DeliveryStatus,
        lastError: String,
        nextAttemptAtMillis: Long,
        attempt: WebhookAttemptEntity,
    ) {
        updateDeliveryResult(
            eventId = eventId,
            status = status,
            lastError = lastError,
            lastResponseCode = attempt.responseCode,
            lastResponseMessage = attempt.responseMessage,
            lastResponseBody = attempt.responseBody,
            lastWebhookUrl = attempt.webhookUrl,
            nextAttemptAtMillis = nextAttemptAtMillis,
            lastWebhookAttemptAtMillis = attempt.attemptedAtMillis,
            updatedAtMillis = attempt.attemptedAtMillis,
        )
        insertAttempt(attempt)
    }
}
