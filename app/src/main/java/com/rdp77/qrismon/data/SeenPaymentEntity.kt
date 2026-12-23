package com.rdp77.qrismon.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Payments already recorded, so a re-posted or re-scanned notification is not a second payment.
 * Separate from qris_events: Clear History must not make payments still in the tray look new.
 */
@Entity(tableName = "seen_payments", indices = [Index("seenAtMillis")])
data class SeenPaymentEntity(
    @PrimaryKey val paymentKey: String,
    val seenAtMillis: Long,
)
