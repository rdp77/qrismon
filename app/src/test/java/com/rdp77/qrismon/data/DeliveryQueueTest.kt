package com.rdp77.qrismon.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.RetryPolicy
import com.rdp77.qrismon.webhook.WebhookDeliveryRunner
import com.rdp77.qrismon.webhook.WebhookResult
import com.rdp77.qrismon.webhook.WebhookSender
import com.rdp77.qrismon.webhook.WebhookTestEvent
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
class DeliveryQueueTest {
    private var now = 1_000_000L
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    private val repository = EventRepository(db.eventDao(), clock = { now })
    private val sender = RecordingSender()
    private val runner = WebhookDeliveryRunner(repository, sender)

    @After
    fun tearDown() = db.close()

    @Test
    fun drainsEveryDueEventNotJustOneBatch() = runBlocking {
        insert(count = 25)
        runner.deliverDue { AppSettings() }
        assertEquals(25, sender.sent.distinct().size)
        assertNull(repository.nextAttemptAt())
    }

    @Test
    fun newEventIsNotStarvedByOldFailingEvents() = runBlocking {
        sender.succeed = false
        insert(count = 10)
        db.eventDao().insert(event("new", createdAt = 100L))
        runner.deliverDue { AppSettings() }
        assertTrue("new" in sender.sent)
        assertEquals("each event is tried once per run", 11, sender.sent.size)
    }

    /** More stuck events than one batch, all older than the healthy webhook's event. */
    @Test
    fun slowWebhookDoesNotHoldUpAnotherOne() = runBlocking {
        val healthySent = CountDownLatch(1)
        val overtook = AtomicBoolean()
        val slowSender = object : WebhookSender {
            override fun send(event: EventEntity, settings: AppSettings): WebhookResult {
                if (event.merchantId == "healthy") {
                    healthySent.countDown()
                } else if (event.eventId == "slow-1") {
                    overtook.set(healthySent.await(5, TimeUnit.SECONDS))
                }
                return WebhookResult.Success(200, "OK", "")
            }
        }
        (1..12).forEach { db.eventDao().insert(event("slow-$it", createdAt = it.toLong()).copy(merchantId = "slow")) }
        db.eventDao().insert(event("healthy-1", createdAt = 100L).copy(merchantId = "healthy"))
        val settings = AppSettings(
            webhooks = listOf(WebhookEndpoint("a", "A", "https://a"), WebhookEndpoint("b", "B", "https://b")),
            merchantWebhookIds = mapOf("slow" to "a", "healthy" to "b"),
        )

        WebhookDeliveryRunner(repository, slowSender).deliverDue { settings }

        assertTrue("the healthy webhook waited for the slow one", overtook.get())
        assertNull("everything is delivered", repository.nextAttemptAt())
    }

    @Test
    fun failedEventWaitsForItsOwnBackoff() = runBlocking {
        sender.succeed = false
        insert(count = 1)
        runner.deliverDue { AppSettings() }
        assertEquals(now + 30_000L, repository.nextAttemptAt())

        now += 29_999L
        runner.deliverDue { AppSettings() }
        assertEquals(1, sender.sent.size)

        now += 1L
        runner.deliverDue { AppSettings() }
        assertEquals(2, sender.sent.size)
        assertEquals(now + 60_000L, repository.nextAttemptAt())
    }

    @Test
    fun eventClaimedByAnotherSenderIsNotSentTwice() = runBlocking {
        val event = event("e", createdAt = 1L)
        db.eventDao().insert(event)
        assertTrue(repository.claim("e"))
        assertFalse(repository.claim("e"))
        runner.deliver(event, AppSettings())
        assertTrue(sender.sent.isEmpty())
    }

    @Test
    fun eventStuckInSendingAfterProcessDeathIsSentAfterTheLease() = runBlocking {
        db.eventDao().insert(event("e", createdAt = 1L))
        repository.claim("e")
        now = requireNotNull(repository.nextAttemptAt())
        runner.deliverDue { AppSettings() }
        assertEquals(listOf("e"), sender.sent)
    }

    @Test
    fun staleCopyOfSentEventIsNotSentAgain() = runBlocking {
        val event = event("e", createdAt = 1L)
        db.eventDao().insert(event)
        runner.deliver(event, AppSettings())
        now += RetryPolicy.MAX_BACKOFF_MS
        runner.deliver(event, AppSettings())
        assertEquals(1, sender.sent.size)
    }

    @Test
    fun givesUpAtTheLimitUntilManualRetry() = runBlocking {
        sender.succeed = false
        db.eventDao().insert(event("e", createdAt = 1L).copy(attempts = RetryPolicy.MAX_ATTEMPTS - 1))
        runner.deliverDue { AppSettings() }
        assertNull(repository.nextAttemptAt())

        sender.succeed = true
        repository.retryFailedNow()
        runner.deliverDue { AppSettings() }
        assertEquals(DeliveryStatus.Sent, db.eventDao().find("e")?.status)
    }

    @Test
    fun manualRetryDoesNotTouchAnEventBeingSent() = runBlocking {
        db.eventDao().insert(event("e", createdAt = 1L))
        repository.claim("e")
        repository.retryFailedNow()
        assertFalse(repository.claim("e"))
    }

    @Test
    fun manualTestEventsAreNeverRetried() = runBlocking {
        db.eventDao().insert(WebhookTestEvent.create())
        assertNull(repository.nextAttemptAt())
        runner.deliverDue { AppSettings() }
        assertTrue(sender.sent.isEmpty())
    }

    @Test
    fun samePaymentIsRecordedOnceEvenAfterHistoryIsCleared() = runBlocking {
        val payment = event("a", createdAt = 1L).toEvent()
        assertNotNull(repository.recordIfNew(payment, "key", DeliveryStatus.Pending))
        assertNull(repository.recordIfNew(payment.copy(eventId = "b"), "key", DeliveryStatus.Pending))
        repository.clearHistory()
        // The notification can still be in the tray and be scanned again.
        assertNull(repository.recordIfNew(payment.copy(eventId = "c"), "key", DeliveryStatus.Pending))
    }

    @Test
    fun pruneRemovesOldFinishedEventsButKeepsOnesStillWaiting() = runBlocking {
        now = EventRepository.EVENT_RETENTION_MS + 10_000L
        db.eventDao().insert(event("sent", createdAt = 1L).copy(status = DeliveryStatus.Sent))
        db.eventDao().insert(event("waiting", createdAt = 1L))
        db.eventDao().insert(event("recent", createdAt = now).copy(status = DeliveryStatus.Sent))
        repository.prune()
        assertNull(db.eventDao().find("sent"))
        assertNotNull(db.eventDao().find("waiting"))
        assertNotNull(db.eventDao().find("recent"))
    }

    @Test
    fun countsOnlyRepeatedlyFailingEvents() = runBlocking {
        db.eventDao().insert(event("once", 1L).copy(status = DeliveryStatus.Failed, attempts = 1))
        db.eventDao().insert(event("often", 1L).copy(status = DeliveryStatus.Failed, attempts = 3))
        db.eventDao().insert(event("ok", 1L).copy(status = DeliveryStatus.Sent, attempts = 5))
        assertEquals(1, repository.countRepeatedlyFailing())
    }

    private suspend fun insert(count: Int) =
        (1..count).forEach { db.eventDao().insert(event("old-$it", createdAt = it.toLong())) }

    private fun event(id: String, createdAt: Long) = WebhookTestEvent.create()
        .copy(eventId = id, type = QrisPaymentEvent.TYPE, createdAtMillis = createdAt)

    private class RecordingSender : WebhookSender {
        val sent = mutableListOf<String>()
        var succeed = true

        override fun send(event: EventEntity, settings: AppSettings): WebhookResult {
            sent += event.eventId
            return if (succeed) WebhookResult.Success(200, "OK", "") else WebhookResult.Failure("HTTP 500", 500, "", "")
        }
    }
}
