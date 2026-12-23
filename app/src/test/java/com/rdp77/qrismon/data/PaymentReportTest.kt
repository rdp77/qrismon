package com.rdp77.qrismon.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.WebhookTestEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class PaymentReportTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @After
    fun tearDown() = db.close()

    @Test
    fun totalsRealPaymentsPerLocalDay() = runBlocking {
        val dao = db.eventDao()
        dao.insert(payment("a", 10_000L, at(20, 23)))
        dao.insert(payment("b", 5_000L, at(21, 0)))
        dao.insert(payment("c", 7_000L, at(21, 23)))
        dao.insert(payment("sim", 1L, at(21, 12)).copy(type = QrisPaymentEvent.SIMULATED_TYPE))
        dao.insert(payment("test", 1_000L, at(21, 12)).copy(type = WebhookTestEvent.TYPE))

        assertEquals(
            listOf(DailyTotal("2026-05-21", 2, 12_000L), DailyTotal("2026-05-20", 1, 10_000L)),
            dao.observeDailyTotals().first(),
        )
        assertEquals(listOf("a", "b", "c"), dao.realPayments().map { it.eventId })
    }

    @Test
    fun csvEscapesTextAndUsesLocalTime() {
        val csv = PaymentCsv.encode(
            listOf(payment("a", 10_000L, 0L).copy(receivedAt = "2026-05-21T12:00:00Z", senderName = "Budi, \"B\"", paymentSource = null)),
            ZoneOffset.ofHours(7),
        )
        val lines = csv.trim().split("\r\n")
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("received_at,event_id,"))
        assertTrue(lines[1], lines[1].startsWith("2026-05-21T19:00:00+07:00,a,"))
        assertTrue(lines[1], lines[1].contains(",10000,IDR,\"Budi, \"\"B\"\"\",,"))
    }

    @Test
    fun csvNeutralizesSpreadsheetFormulasInPayerNames() {
        val csv = PaymentCsv.encode(listOf(payment("a", 1L, 0L).copy(senderName = "=HYPERLINK(1)")), ZoneOffset.UTC)
        assertTrue(csv, csv.contains(",'=HYPERLINK(1),"))
    }

    private fun at(day: Int, hour: Int): Long =
        LocalDateTime.of(2026, 5, day, hour, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun payment(id: String, amount: Long, createdAt: Long) = WebhookTestEvent.create()
        .copy(eventId = id, type = QrisPaymentEvent.TYPE, amount = amount, createdAtMillis = createdAt)
}
