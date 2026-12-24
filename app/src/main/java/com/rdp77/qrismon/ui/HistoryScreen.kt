package com.rdp77.qrismon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.DailyTotal
import com.rdp77.qrismon.data.HistoryFilter
import com.rdp77.qrismon.data.HistoryItem
import com.rdp77.qrismon.data.HistoryKind
import com.rdp77.qrismon.domain.DeliveryStatus
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HistoryScreen(
    searchQuery: String,
    filter: HistoryFilter,
    items: LazyPagingItems<HistoryItem>,
    dailyTotals: Map<Long, DailyTotal>,
    contentPadding: PaddingValues,
    onSearchChange: (String) -> Unit,
    onFilterChange: (HistoryFilter) -> Unit,
    onEventClick: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    // Only next to the full list of payments; beside filtered rows the total would look wrong.
    val showTotals = searchQuery.isBlank() && (filter == HistoryFilter.All || filter == HistoryFilter.In)
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = { Text(stringResource(R.string.history_clear_body)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClearHistory() }) {
                    Text(stringResource(R.string.history_clear_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
    ScreenColumn(contentPadding) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SearchField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        label = stringResource(R.string.search_history),
                    )
                }
                IconButton(onClick = { confirmClear = true }, enabled = items.itemCount > 0) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_clear_title))
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                HistoryFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { onFilterChange(option) },
                        label = { Text(stringResource(option.labelRes)) },
                        leadingIcon = if (filter == option) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        when {
            items.loadState.refresh is LoadState.Loading -> {
                item { EmptyState(stringResource(R.string.history_loading)) }
            }

            items.loadState.refresh is LoadState.Error -> {
                item { EmptyState(stringResource(R.string.history_error)) }
            }

            items.itemCount == 0 -> {
                item { EmptyState(stringResource(R.string.history_empty)) }
            }

            else -> {
                items(
                    count = items.itemCount,
                    key = { index -> items[index]?.itemKey ?: "history-placeholder-$index" },
                ) { index ->
                    items[index]?.let { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val previous = if (index > 0) items.peek(index - 1) else null
                            if (previous == null || dayKey(previous.atMillis) != dayKey(item.atMillis)) {
                                DayHeader(item.atMillis, dailyTotals[dayKey(item.atMillis)].takeIf { showTotals })
                            }
                            HistoryRow(item = item, onEventClick = onEventClick)
                        }
                    }
                }
            }
        }

        item {
            AppendState(
                loadState = items.loadState.append,
                loadingText = stringResource(R.string.history_loading_more),
                errorText = stringResource(R.string.history_error_more),
            )
        }
    }
}

private val HistoryFilter.labelRes: Int
    get() = when (this) {
        HistoryFilter.All -> R.string.history_filter_all
        HistoryFilter.In -> R.string.history_filter_in
        HistoryFilter.Out -> R.string.history_filter_out
        HistoryFilter.Heartbeat -> R.string.history_filter_heartbeat
        HistoryFilter.Failed -> R.string.history_filter_failed
    }

/** Labelled IN/OUT header so direction never depends on position or colour alone. */
@Composable
internal fun DirectionLabel(icon: ImageVector, text: String, trailing: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (trailing.isNotBlank()) {
            Text(
                text = " · $trailing",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TestBadge(simulated: Boolean = false, mode: String? = null) {
    // Solid fill + icon so fake rows stand out from real money at a glance.
    Surface(
        color = if (simulated) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
        contentColor = if (simulated) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSecondary,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(if (simulated) R.string.history_simulated_badge else R.string.history_test_badge) +
                    mode?.let { " · $it" }.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, onEventClick: (String) -> Unit) {
    val clickable = item.eventId?.let { id -> Modifier.clickable { onEventClick(id) } } ?: Modifier
    // Each row is a stop on its line: payments on the route red, heartbeats on their own blue line.
    val failed = item.kind != HistoryKind.IN && !item.success
    val lineColor = when {
        failed -> MaterialTheme.colorScheme.error
        item.kind == HistoryKind.HEARTBEAT -> Line.Heartbeat
        item.kind == HistoryKind.OUT -> Line.Ok
        else -> Line.Route
    }
    Section(modifier = clickable) {
        Row {
            Box(
                Modifier
                    .padding(top = if (item.amount != null) 9.dp else 5.dp)
                    .size(14.dp)
                    // Failures are a filled stop, so they differ from the red payment ring by shape too.
                    .background(if (failed) lineColor else Color.White, CircleShape)
                    .border(4.dp, lineColor, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Line 1: amount (or heartbeat title) + badge.
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.amount?.let { "Rp$it" } ?: item.title,
                        style = if (item.amount != null) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.isTest || item.isSimulated) TestBadge(simulated = item.isSimulated, mode = item.simMode)
                }
                // Line 2: direction · source/webhook · time.
                val (icon, label) = when (item.kind) {
                    HistoryKind.IN -> Icons.Filled.Notifications to R.string.history_in
                    HistoryKind.OUT -> Icons.AutoMirrored.Filled.Send to R.string.history_out
                    HistoryKind.HEARTBEAT -> Icons.Filled.Favorite to R.string.history_heartbeat
                }
                DirectionLabel(
                    icon = icon,
                    text = stringResource(label),
                    trailing = (if (item.amount != null) "${item.title} · " else "") + formatTime(item.atMillis),
                )
                item.sender?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                when (item.kind) {
                    HistoryKind.IN -> IncomingBody(item)
                    HistoryKind.OUT -> OutgoingBody(item)
                    HistoryKind.HEARTBEAT -> HeartbeatBody(item)
                }
            }
        }
    }
}

@Composable
private fun IncomingBody(item: HistoryItem) {
    Text(
        text = item.subtitle,
        style = MaterialTheme.typography.bodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    val status = item.deliveryStatus ?: return
    // Received above, delivered below: two halves of one trip.
    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
    val (icon, color) = when (status) {
        DeliveryStatus.Sent -> Icons.Filled.CheckCircle to Line.Ok
        DeliveryStatus.Failed -> Icons.Filled.Warning to MaterialTheme.colorScheme.error
        DeliveryStatus.Skipped -> Icons.Filled.Info to MaterialTheme.colorScheme.secondary
        DeliveryStatus.Pending, DeliveryStatus.Sending -> Icons.Filled.Refresh to MaterialTheme.colorScheme.secondary
    }
    val code = item.responseCode?.let { " · HTTP $it" }.orEmpty()
    val attempts = item.attempts?.takeIf { it > 1 }
        ?.let { " · " + stringResource(R.string.history_attempt_count, it) }.orEmpty()
    StatusLine(icon, color, stringResource(R.string.history_delivery, status.label()) + code + attempts)
}

@Composable
private fun StatusLine(icon: ImageVector, color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Short, one-line reason; the full error stays in the detail dialog. */
internal fun shortError(error: String): String {
    val e = error.lowercase()
    return when {
        e.isBlank() -> ""
        "unable to resolve host" in e || "unknownhost" in e -> "DNS"
        "timeout" in e || "timed out" in e -> "Timeout"
        "refused" in e -> "Connection refused"
        "ssl" in e || "certificate" in e -> "SSL"
        "cleartext" in e -> "HTTP blocked"
        else -> error.take(32).trim() + if (error.length > 32) "…" else ""
    }
}

/** ✓/✗ plus HTTP code or error, shared by webhook sends and heartbeats. */
@Composable
private fun ResultLine(item: HistoryItem) {
    val (icon, color) = if (item.success) {
        Icons.Filled.CheckCircle to Line.Ok
    } else {
        Icons.Filled.Warning to MaterialTheme.colorScheme.error
    }
    val attempts = item.attempts?.takeIf { it > 1 }
        ?.let { " · " + stringResource(R.string.history_attempt_count, it) }.orEmpty()
    val text = if (item.success) {
        stringResource(R.string.status_sent) + (item.responseCode?.let { " · HTTP $it" }.orEmpty())
    } else {
        stringResource(R.string.status_failed) + (item.responseCode?.let { " · HTTP $it" }
            ?: shortError(item.error).takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())
    }
    StatusLine(icon, color, text + attempts)
}

@Composable
private fun UrlLine(url: String) {
    if (url.isBlank()) return
    Text(
        text = url,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun OutgoingBody(item: HistoryItem) {
    ResultLine(item)
    UrlLine(item.subtitle)
}

@Composable
private fun HeartbeatBody(item: HistoryItem) {
    ResultLine(item)
    val listenerOn = item.listener == true
    Text(
        text = stringResource(if (listenerOn) R.string.heartbeat_listener_on else R.string.heartbeat_listener_off) +
            (item.batt?.takeIf { it >= 0 }?.let { " · " + stringResource(R.string.heartbeat_batt, it) }.orEmpty()),
        style = MaterialTheme.typography.bodySmall,
        color = if (listenerOn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
    )
    UrlLine(item.subtitle)
}

private fun formatTime(millis: Long): String =
    DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(millis))

private fun dayKey(millis: Long): Long =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()

@Composable
private fun DayHeader(millis: Long, total: DailyTotal?) {
    val today = dayKey(System.currentTimeMillis())
    val day = dayKey(millis)
    val text = when (day) {
        today -> stringResource(R.string.history_today)
        today - 1 -> stringResource(R.string.history_yesterday)
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (total != null) {
            Text(
                text = pluralStringResource(R.plurals.history_day_total, total.count, total.count, formatRupiah(total.amount)),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
