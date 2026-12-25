package com.rdp77.qrismon.data

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.WebhookTestEvent
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
class HistoryQueryTest {
    private val queries = CopyOnWriteArrayList<Pair<String, List<Any?>>>()
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryCallback({ sql, args -> queries += sql to args }, Runnable::run)
        .build()
    private val dao = db.eventDao()

    @After
    fun tearDown() = db.close()

    @Test
    fun mergesAllKindsNewestFirstAndCollapsesRetriesPerWebhook() = runBlocking {
        insertSample()

        assertEquals(listOf("hb:1", "out:e1:https://b", "out:e1:https://a", "in:e2", "in:e1"), keys())
        val retried = page().first { it.itemKey == "out:e1:https://a" }
        assertEquals(2, retried.attempts)
        assertEquals("the latest attempt is shown", 30L, retried.atMillis)
        assertTrue(retried.success)
    }

    @Test
    fun filtersByKindAndByFailedSends() = runBlocking {
        insertSample()

        assertEquals(listOf("in:e2", "in:e1"), keys(HistoryFilter.In))
        assertEquals(listOf("out:e1:https://b", "out:e1:https://a"), keys(HistoryFilter.Out))
        assertEquals(listOf("hb:1"), keys(HistoryFilter.Heartbeat))
        // https://a failed first and then succeeded, so it is no longer a failure.
        assertEquals(listOf("hb:1", "out:e1:https://b"), keys(HistoryFilter.Failed))
    }

    @Test
    fun searchesEveryKind() = runBlocking {
        insertSample()

        assertEquals(listOf("in:e2"), keys(query = "siti"))
        assertEquals(listOf("out:e1:https://b", "out:e1:https://a", "in:e1"), keys(query = "25000"))
        assertEquals(listOf("hb:1"), keys(query = "heartbeat"))
        assertEquals(emptyList<String>(), keys(query = "nothing"))
    }

    /** Reading a page must walk the time indexes, not sort a year of history. */
    @Test
    fun pageIsReadThroughTheTimeIndexes() = runBlocking {
        insertSample()
        queries.clear()
        page()

        val (sql, args) = queries.last { (sql, _) -> "heartbeat_logs" in sql && "COUNT(*) FROM (" !in sql }
        val plan = buildList {
            db.openHelper.readableDatabase.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN $sql", args.toTypedArray())).use {
                while (it.moveToNext()) add(it.getString(3))
            }
        }.joinToString("\n")
        listOf(
            "index_qris_events_createdAtMillis",
            "index_webhook_attempts_attemptedAtMillis",
            "index_heartbeat_logs_sentAtMillis",
        ).forEach { index -> assertTrue("$index is not used:\n$plan", index in plan) }
    }

    private suspend fun insertSample() {
        dao.insert(event("e1", createdAt = 10L, amount = 25_000L, sender = "Budi"))
        dao.insert(event("e2", createdAt = 20L, amount = 7_000L, sender = "Siti"))
        dao.insertAttempt(attempt("https://a", success = false, at = 11L))
        dao.insertAttempt(attempt("https://a", success = true, at = 30L))
        dao.insertAttempt(attempt("https://b", success = false, at = 40L))
        db.heartbeatLogDao().insert(
            HeartbeatLogEntity(
                webhookId = "w", webhookName = "Toko", url = "https://hb", success = false, responseCode = 500,
                error = "HTTP 500", listener = true, battery = true, overlay = false, screen = false, batt = 80,
                sentAtMillis = 50L,
            ),
        )
    }

    private suspend fun keys(filter: HistoryFilter = HistoryFilter.All, query: String = "") =
        page(filter, query).map { it.itemKey }

    private suspend fun page(filter: HistoryFilter = HistoryFilter.All, query: String = ""): List<HistoryItem> {
        val result = dao.historySource(query, filter.name)
            .load(PagingSource.LoadParams.Refresh(key = null, loadSize = 30, placeholdersEnabled = false))
        return (result as PagingSource.LoadResult.Page).data
    }

    private fun event(id: String, createdAt: Long, amount: Long, sender: String) = WebhookTestEvent.create().copy(
        eventId = id,
        type = QrisPaymentEvent.TYPE,
        amount = amount,
        senderName = sender,
        status = DeliveryStatus.Sent,
        createdAtMillis = createdAt,
    )

    private fun attempt(url: String, success: Boolean, at: Long) = WebhookAttemptEntity(
        eventId = "e1", webhookName = "Toko", webhookUrl = url, success = success,
        responseCode = if (success) 200 else 500, responseMessage = "", responseBody = "",
        error = "", attemptedAtMillis = at,
    )
}
