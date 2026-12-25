package com.rdp77.qrismon.notification

import android.app.Notification
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.rdp77.qrismon.AppGraph
import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.WebhookEndpoint
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.ObservedNotification
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
class NotificationProcessorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val graph = AppGraph.Container(context)
    private val settings = AppSettings(selectedMerchantIds = setOf("dana_bisnis"))

    @After
    fun tearDown() = graph.database.close()

    @Test
    fun repostedNotificationIsRecordedOnceEvenAfterRestart() = runBlocking {
        assertEquals(NotificationProcessor.Outcome.Recorded(1), handle(payment()))
        // A new processor stands in for a restarted process.
        assertEquals(NotificationProcessor.Outcome.Recorded(0), handle(payment()))
        assertEquals(NotificationProcessor.Outcome.Recorded(1), handle(payment(postedAt = 2_000L)))
    }

    @Test
    fun ignoresPaymentsWhenPausedOrInDebugMode() = runBlocking {
        assertEquals(NotificationProcessor.Outcome.Inactive, handle(payment(), settings.copy(qrismonActive = false)))
        assertEquals(NotificationProcessor.Outcome.DebugMode, handle(payment(), settings.copy(debugModeEnabled = true)))
        assertEquals("ignored payments are not marked as seen", NotificationProcessor.Outcome.Recorded(1), handle(payment()))
    }

    @Test
    fun ignoresPromoFromMerchantApp() = runBlocking {
        assertEquals(NotificationProcessor.Outcome.Recorded(0), handle(payment().copy(title = "Promo", text = "Cashback Rp10.000")))
    }

    @Test
    fun recoversOnlyPaymentsPostedSinceMonitoringStarted() = runBlocking {
        // Debug Mode off, merchant on, but no webhook: the event is stored and stays in the queue.
        val start = System.currentTimeMillis() - 60_000L
        graph.settingsRepository.updateSettings(settings, now = start)
        val processor = NotificationProcessor(context, context.packageManager, graph)
        val tray = listOf(posted(start - 1L), posted(start + 1L), posted(start + 2L, Notification.FLAG_GROUP_SUMMARY))

        processor.recoverMissed(tray)
        processor.recoverMissed(tray)

        assertEquals(1, graph.database.eventDao().realPayments().size)
    }

    /** If Android kills the process during the send, the worker must already be planned. */
    @Test
    fun fallbackDeliveryIsPlannedBeforeTheWebhookIsCalled() = runBlocking {
        if (!WorkManager.isInitialized()) {
            // Workers are only planned, never run, so the direct send is the only sender here.
            WorkManager.initialize(context, Configuration.Builder().setExecutor { }.build())
        }
        val plannedDuringSend = AtomicBoolean()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/hook") { exchange ->
            val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork("qris_webhook_delivery").get()
            plannedDuringSend.set(work.isNotEmpty())
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.start()
        try {
            val webhook = WebhookEndpoint(id = "w", name = "W", url = "http://127.0.0.1:${server.address.port}/hook")
            NotificationProcessor(context, context.packageManager, graph)
                .handle(payment(), "0|id.dana|1", settings.copy(webhooks = listOf(webhook), defaultWebhookId = "w"))
        } finally {
            server.stop(0)
        }

        assertEquals(DeliveryStatus.Sent, graph.database.eventDao().realPayments().single().status)
        assertTrue("no fallback was planned while sending", plannedDuringSend.get())
    }

    @Suppress("DEPRECATION")
    private fun posted(postTime: Long, flags: Int = 0): StatusBarNotification {
        val notification = Notification.Builder(context, "payments")
            .setContentTitle("Pembayaran Masuk")
            .setContentText("Rp10.000 diterima DANA Bisnis")
            .build()
            .apply { this.flags = this.flags or flags }
        return StatusBarNotification("id.dana", "id.dana", 1, null, 0, 0, 0, notification, Process.myUserHandle(), postTime)
    }

    private suspend fun handle(notification: ObservedNotification, settings: AppSettings = this.settings) =
        NotificationProcessor(context, context.packageManager, graph).handle(notification, "0|id.dana|1", settings, deliver = false)

    private fun payment(postedAt: Long = 1_000L) = ObservedNotification(
        sourcePackage = "id.dana",
        sourceApp = "DANA",
        title = "Pembayaran Masuk",
        text = "Rp10.000 diterima DANA Bisnis",
        bigText = "",
        postedAtMillis = postedAt,
    )
}
