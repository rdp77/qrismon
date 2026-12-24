package com.rdp77.qrismon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rdp77.qrismon.MainUiState
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.AppSettings

@Composable
internal fun HomeScreen(
    state: MainUiState,
    contentPadding: PaddingValues,
    onOpenNotificationAccess: () -> Unit,
    onOpenWebhookTab: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
) {
    ScreenColumn(contentPadding) {
        item { GroupHeader(stringResource(R.string.route_title)) }
        item {
            PaymentRouteSection(
                state = state,
                onOpenNotificationAccess = onOpenNotificationAccess,
                onOpenWebhookTab = onOpenWebhookTab,
            )
        }
        item { GroupHeader(stringResource(R.string.group_permissions)) }
        item {
            AccessSection(
                granted = state.notificationAccessGranted,
                onOpenNotificationAccess = onOpenNotificationAccess,
                onOpenAppInfo = onOpenAppInfo,
            )
        }
        item {
            BatteryOptimizationSection(
                ignoringBatteryOptimizations = state.ignoringBatteryOptimizations,
                onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
            )
        }
    }
}

@Composable
private fun AccessSection(
    granted: Boolean,
    onOpenNotificationAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    Section {
        Text(stringResource(R.string.access_title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (granted) R.string.access_enabled else R.string.access_disabled),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (!granted) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.access_restricted_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onOpenNotificationAccess) {
                Text(stringResource(if (granted) R.string.access_open else R.string.access_enable))
            }
            OutlinedButton(onClick = onOpenAppInfo) {
                Text(stringResource(R.string.app_info))
            }
        }
    }
}

@Composable
private fun BatteryOptimizationSection(
    ignoringBatteryOptimizations: Boolean,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
) {
    Section {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(stringResource(R.string.battery_title), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        if (ignoringBatteryOptimizations) R.string.battery_unrestricted else R.string.battery_restricted,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Button(
                enabled = !ignoringBatteryOptimizations,
                onClick = onRequestIgnoreBatteryOptimizations,
            ) {
                Text(stringResource(if (ignoringBatteryOptimizations) R.string.battery_set else R.string.battery_allow))
            }
        }
    }
}

/** Big status word with its lamp, set on the navy board under the title. */
@Composable
internal fun StatusBoard(
    settings: AppSettings,
    notificationAccessGranted: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
) {
    val (wordRes, detailRes, lamp) = when {
        !settings.qrismonActive -> Triple(R.string.board_paused, R.string.active_paused, Line.Closed)
        !notificationAccessGranted -> Triple(R.string.board_waiting, R.string.active_waiting, Line.LampWait)
        else -> Triple(R.string.board_running, R.string.active_running, Line.LampOn)
    }
    val switchLabel = stringResource(R.string.active_title)
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Lamp with a soft ring, like the lit indicator on a platform board.
            Box(
                Modifier
                    .size(20.dp)
                    .background(lamp.copy(alpha = 0.28f), CircleShape)
                    .padding(4.dp)
                    .background(lamp, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(wordRes),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.qrismonActive,
                onCheckedChange = { onSettingsChange(settings.copy(qrismonActive = it)) },
                modifier = Modifier.semantics { contentDescription = switchLabel },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Line.Board,
                    checkedTrackColor = Line.LampOn,
                    checkedBorderColor = Line.LampOn,
                    uncheckedThumbColor = Line.BoardMuted,
                    uncheckedTrackColor = Line.Board,
                    uncheckedBorderColor = Line.BoardMuted,
                ),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(detailRes),
            style = MaterialTheme.typography.bodySmall,
            color = Line.BoardMuted,
        )
    }
}

/** The pipeline drawn as a commuter line: one station per thing that must be set up. */
@Composable
private fun PaymentRouteSection(
    state: MainUiState,
    onOpenNotificationAccess: () -> Unit,
    onOpenWebhookTab: () -> Unit,
) {
    val stops = paymentRoute(
        active = state.settings.qrismonActive,
        notificationAccessGranted = state.notificationAccessGranted,
        merchantCount = state.settings.selectedMerchantIds.size,
        webhookCount = state.settings.webhooks.size,
    )
    val lineOpen = stops.none { it.state == RouteStop.State.Closed }
    Section {
        Box {
            // Rail runs between the first and last station centres.
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = ROUTE_STOP_WIDTH / 2, end = ROUTE_STOP_WIDTH / 2, top = 9.dp)
                    .height(6.dp)
                    .background(if (lineOpen) Line.Route else Line.Closed, RoundedCornerShape(3.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                stops.forEach { stop ->
                    RouteStation(
                        stop = stop,
                        onClick = when (stop.station) {
                            RouteStop.Station.Notification -> onOpenNotificationAccess
                            RouteStop.Station.Merchant, RouteStop.Station.Webhook -> onOpenWebhookTab
                        },
                    )
                }
            }
        }
    }
}

private val ROUTE_STOP_WIDTH = 96.dp

@Composable
private fun RouteStation(stop: RouteStop, onClick: () -> Unit) {
    val name = stringResource(
        when (stop.station) {
            RouteStop.Station.Notification -> R.string.route_notification
            RouteStop.Station.Merchant -> R.string.route_merchant
            RouteStop.Station.Webhook -> R.string.route_webhook
        },
    )
    val detail = when {
        stop.state == RouteStop.State.Closed -> stringResource(R.string.board_paused)
        stop.station == RouteStop.Station.Notification -> stringResource(
            if (stop.state == RouteStop.State.Ok) R.string.route_access_ok else R.string.route_access_missing,
        )
        stop.state == RouteStop.State.NeedsSetup -> stringResource(R.string.route_none)
        stop.station == RouteStop.Station.Merchant -> stringResource(R.string.route_merchant_count, stop.count ?: 0)
        else -> stringResource(R.string.route_webhook_count, stop.count ?: 0)
    }
    val detailColor = when (stop.state) {
        RouteStop.State.Ok -> Line.InkMuted
        RouteStop.State.NeedsSetup -> Line.Attention
        RouteStop.State.Closed -> Line.Closed
    }
    Column(
        modifier = Modifier
            .width(ROUTE_STOP_WIDTH)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = name, onClick = onClick)
            .padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StationMarker(stop.state)
        Spacer(Modifier.height(8.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Line.Ink)
        Text(
            detail,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (stop.state == RouteStop.State.NeedsSetup) FontWeight.Bold else FontWeight.Normal,
            color = detailColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Open ring for a working station; a filled amber stop with a mark when it needs setup. */
@Composable
private fun StationMarker(state: RouteStop.State) {
    when (state) {
        RouteStop.State.NeedsSetup -> Box(
            Modifier
                .size(24.dp)
                .background(Line.Attention, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }

        else -> Box(
            Modifier
                .size(24.dp)
                .background(Color.White, CircleShape)
                .border(5.dp, if (state == RouteStop.State.Ok) Line.Route else Line.Closed, CircleShape),
        )
    }
}
