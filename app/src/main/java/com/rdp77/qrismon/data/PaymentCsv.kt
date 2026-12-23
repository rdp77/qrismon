package com.rdp77.qrismon.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Payment list for bookkeeping, RFC 4180 with local time. */
object PaymentCsv {
    const val MIME_TYPE = "text/csv"
    const val FILE_NAME = "qrismon-payments.csv"

    private const val LINE_END = "\r\n"
    private const val FORMULA_START = "=+-@\t\r"
    private val COLUMNS = listOf(
        "received_at", "event_id", "merchant_id", "source_app", "amount", "currency",
        "sender_name", "payment_source", "merchant_name", "status", "attempts", "last_http_code",
    )

    fun encode(payments: List<EventEntity>, zone: ZoneId = ZoneId.systemDefault()): String {
        val rows = payments.map { payment ->
            listOf(
                Instant.parse(payment.receivedAt).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                payment.eventId,
                payment.merchantId,
                payment.sourceApp,
                payment.amount.toString(),
                payment.currency,
                payment.senderName.orEmpty(),
                payment.paymentSource.orEmpty(),
                payment.merchantName.orEmpty(),
                payment.status.name,
                payment.attempts.toString(),
                payment.lastResponseCode?.toString().orEmpty(),
            )
        }
        return (listOf(COLUMNS) + rows).joinToString(separator = "") { row ->
            row.joinToString(",", postfix = LINE_END, transform = ::field)
        }
    }

    private fun field(value: String): String {
        // Payers choose their own name; a leading = or + would run as a formula in Excel or Sheets.
        val safe = if (value.isNotEmpty() && value.first() in FORMULA_START) "'$value" else value
        return if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
