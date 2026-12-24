package com.rdp77.qrismon.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.EventEntity
import com.rdp77.qrismon.data.WebhookAttemptEntity
import com.rdp77.qrismon.domain.DeliveryStatus
import com.rdp77.qrismon.domain.QrisPaymentEvent
import com.rdp77.qrismon.webhook.RetryPolicy
import com.rdp77.qrismon.webhook.WebhookPayloadBuilder
import com.rdp77.qrismon.webhook.WebhookTestEvent
import kotlinx.coroutines.flow.Flow

private val EventEntity.isTest: Boolean get() = type == WebhookTestEvent.TYPE

private val EventEntity.isSimulated: Boolean get() = type == QrisPaymentEvent.SIMULATED_TYPE

@Composable
internal fun EventDetailDialog(
    event: EventEntity,
    attemptsFlow: (String) -> Flow<List<WebhookAttemptEntity>>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val attempts by remember(event.eventId) { attemptsFlow(event.eventId) }
        .collectAsState(initial = emptyList())
    val detailJson = remember(event) { eventDetailJson(event) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(event.sourceApp, modifier = Modifier.weight(1f, fill = false))
                if (event.isTest || event.isSimulated) {
                    Spacer(Modifier.width(8.dp))
                    TestBadge(simulated = event.isSimulated)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DirectionLabel(Icons.Filled.Notifications, stringResource(R.string.detail_group_in))
                DetailSection(stringResource(R.string.detail_payment)) {
                    DetailLine(stringResource(R.string.detail_amount), "Rp${event.amount}")
                    DetailLine(stringResource(R.string.detail_merchant), event.merchantId)
                    DetailLine(stringResource(R.string.detail_sender), event.senderName.orEmpty().ifBlank { "-" })
                    DetailLine(stringResource(R.string.detail_source), event.paymentSource.orEmpty().ifBlank { "-" })
                    DetailLine(stringResource(R.string.detail_received), event.receivedAt)
                }

                DetailSection(stringResource(R.string.detail_notification)) {
                    DetailLine(stringResource(R.string.detail_package), event.sourcePackage)
                    DetailLine(stringResource(R.string.detail_title), event.title.ifBlank { "-" })
                    DetailBlock(stringResource(R.string.detail_text), event.text.ifBlank { "-" })
                    DetailBlock(stringResource(R.string.detail_big_text), event.bigText.ifBlank { "-" })
                }

                HorizontalDivider()
                DirectionLabel(Icons.AutoMirrored.Filled.Send, stringResource(R.string.detail_group_out))
                DetailSection(stringResource(R.string.detail_delivery)) {
                    DetailLine(stringResource(R.string.detail_status), event.status.label())
                    DetailLine(stringResource(R.string.detail_attempts), event.attempts.toString())
                    DetailLine(stringResource(R.string.detail_last_error), event.lastError.ifBlank { "-" })
                    DetailLine(
                        stringResource(R.string.detail_last_attempt),
                        event.lastWebhookAttemptAtMillis?.let(::formatMillis) ?: "-",
                    )
                    if (event.status == DeliveryStatus.Failed && !event.isTest) {
                        DetailLine(
                            stringResource(R.string.detail_next_attempt),
                            if (event.nextAttemptAtMillis == RetryPolicy.NEVER) {
                                stringResource(R.string.detail_next_attempt_never)
                            } else {
                                formatMillis(maxOf(event.nextAttemptAtMillis, event.updatedAtMillis))
                            },
                        )
                    }
                    DetailLine(stringResource(R.string.detail_updated), formatMillis(event.updatedAtMillis))
                }

                DetailSection(stringResource(R.string.detail_webhook_response)) {
                    DetailLine(stringResource(R.string.detail_webhook_target), event.lastWebhookUrl.ifBlank { "-" })
                    DetailLine(stringResource(R.string.detail_code), event.lastResponseCode?.toString() ?: "-")
                    DetailLine(stringResource(R.string.detail_message), event.lastResponseMessage.ifBlank { "-" })
                    DetailBlock(stringResource(R.string.detail_body), event.lastResponseBody.ifBlank { "-" })
                }

                DetailSection(stringResource(R.string.detail_attempt_log)) {
                    if (attempts.isEmpty()) {
                        Text(stringResource(R.string.detail_attempt_empty), style = MaterialTheme.typography.bodySmall)
                    }
                    attempts.forEachIndexed { index, attempt ->
                        AttemptLine(number = attempts.size - index, attempt = attempt)
                    }
                }

                DetailSection(stringResource(R.string.detail_webhook_payload)) {
                    DetailBlock("JSON", WebhookPayloadBuilder.build(event))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText("QRIS event detail", detailJson),
                    )
                },
            ) {
                Text(stringResource(R.string.copy))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
    )
}

@Composable
private fun AttemptLine(number: Int, attempt: WebhookAttemptEntity) {
    val status = stringResource(if (attempt.success) R.string.status_sent else R.string.status_failed)
    val code = attempt.responseCode?.let { " $it" }.orEmpty()
    val target = listOf(attempt.webhookName, attempt.webhookUrl).filter { it.isNotBlank() }
        .joinToString(" · ").ifBlank { "-" }
    DetailLine(
        label = "#$number · $status$code · ${formatMillis(attempt.attemptedAtMillis)}",
        value = if (attempt.error.isBlank()) target else "$target\n${attempt.error}",
    )
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun DetailBlock(label: String, value: String) {
    DetailLine(label, value)
}

@Composable
internal fun DeliveryStatus.label(): String {
    return stringResource(
        when (this) {
            DeliveryStatus.Pending -> R.string.status_pending
            DeliveryStatus.Sending -> R.string.status_sending
            DeliveryStatus.Sent -> R.string.status_sent
            DeliveryStatus.Failed -> R.string.status_failed
            DeliveryStatus.Skipped -> R.string.status_skipped
        },
    )
}

private fun eventDetailJson(event: EventEntity): String {
    return jsonObject(
        listOf(
            jsonField("event_id", event.eventId),
            jsonField("type", event.type),
            jsonField("merchant_id", event.merchantId),
            jsonObjectField(
                "payment",
                listOf(
                    jsonField("amount", event.amount),
                    jsonField("currency", event.currency),
                    jsonNullableField("sender_name", event.senderName),
                    jsonNullableField("payment_source", event.paymentSource),
                    jsonNullableField("merchant_name", event.merchantName),
                ),
            ),
            jsonObjectField(
                "notification",
                listOf(
                    jsonField("source_package", event.sourcePackage),
                    jsonField("source_app", event.sourceApp),
                    jsonField("title", event.title),
                    jsonField("text", event.text),
                    jsonField("big_text", event.bigText),
                    jsonField("received_at", event.receivedAt),
                ),
            ),
            jsonObjectField(
                "delivery",
                listOf(
                    jsonField("status", event.status.name),
                    jsonField("attempts", event.attempts.toLong()),
                    jsonField("last_error", event.lastError),
                    jsonNullableField("last_webhook_attempt_at_millis", event.lastWebhookAttemptAtMillis),
                    jsonField("created_at_millis", event.createdAtMillis),
                    jsonField("updated_at_millis", event.updatedAtMillis),
                ),
            ),
            jsonObjectField(
                "webhook_response",
                listOf(
                    jsonNullableField("code", event.lastResponseCode?.toLong()),
                    jsonField("message", event.lastResponseMessage),
                    jsonField("body", event.lastResponseBody),
                ),
            ),
            "\"webhook_payload\":${WebhookPayloadBuilder.build(event)}",
        ),
    )
}

private fun jsonObject(fields: List<String>): String {
    return fields.joinToString(separator = ",", prefix = "{", postfix = "}")
}

private fun jsonObjectField(name: String, fields: List<String>): String {
    return "${jsonQuote(name)}:${jsonObject(fields)}"
}

private fun jsonField(name: String, value: String): String {
    return "${jsonQuote(name)}:${jsonQuote(value)}"
}

private fun jsonField(name: String, value: Long): String {
    return "${jsonQuote(name)}:$value"
}

private fun jsonNullableField(name: String, value: String?): String {
    return if (value == null) {
        "${jsonQuote(name)}:null"
    } else {
        jsonField(name, value)
    }
}

private fun jsonNullableField(name: String, value: Long?): String {
    return if (value == null) {
        "${jsonQuote(name)}:null"
    } else {
        jsonField(name, value)
    }
}

private fun jsonQuote(value: String): String {
    return buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20) {
                        append("\\u")
                        append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
        append('"')
    }
}
