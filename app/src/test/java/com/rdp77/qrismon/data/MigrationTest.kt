package com.rdp77.qrismon.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.rdp77.qrismon.AppGraph
import com.rdp77.qrismon.domain.DeliveryStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    /** Room validates every table against the entities on open, so a wrong migration throws here. */
    @Test
    fun upgradesVersion1ToLatestAndKeepsPayments() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("qris_hook.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(VERSION_1_EVENTS)
            db.execSQL(
                "INSERT INTO qris_events VALUES ('e1', 'qris.payment.success', 'dana_bisnis', 'id.dana', 'DANA', 't', 'x', '', " +
                    "25000, 'IDR', '2026-05-21T12:00:00Z', 'Failed', 4, 'HTTP 500', 1, 1)",
            )
            db.version = 1
        }

        val database = AppGraph.Container(context).database
        val event = requireNotNull(database.eventDao().find("e1"))
        assertEquals(25_000L, event.amount)
        assertEquals(DeliveryStatus.Failed, event.status)
        assertEquals("a failed event stays due right after the update", 0L, event.nextAttemptAtMillis)
        database.close()
    }

    private companion object {
        const val VERSION_1_EVENTS = """
            CREATE TABLE qris_events (
                eventId TEXT NOT NULL, type TEXT NOT NULL, merchantId TEXT NOT NULL, sourcePackage TEXT NOT NULL,
                sourceApp TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, bigText TEXT NOT NULL,
                amount INTEGER NOT NULL, currency TEXT NOT NULL, receivedAt TEXT NOT NULL, status TEXT NOT NULL,
                attempts INTEGER NOT NULL, lastError TEXT NOT NULL, createdAtMillis INTEGER NOT NULL,
                updatedAtMillis INTEGER NOT NULL, PRIMARY KEY(eventId)
            )"""
    }
}
