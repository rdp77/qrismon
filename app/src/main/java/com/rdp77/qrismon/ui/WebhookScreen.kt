package com.rdp77.qrismon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rdp77.qrismon.MainUiState
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.WebhookEndpoint
import com.rdp77.qrismon.notification.NotificationProcessor

@Composable
internal fun WebhookScreen(
    state: MainUiState,
    contentPadding: PaddingValues,
    onSettingsChange: (AppSettings) -> Unit,
    onTestDelivery: () -> Unit,
    onTestWebhook: (WebhookEndpoint) -> Unit,
    onSimulatePayment: (NotificationProcessor.SimulationMode) -> Unit,
) {
    var editorTarget by remember { mutableStateOf<WebhookEditorTarget?>(null) }

    ScreenColumn(contentPadding) {
        item { GroupHeader(stringResource(R.string.group_destinations)) }
        item {
            WebhookSection(
                settings = state.settings,
                tests = state.webhookTests,
                heartbeats = state.heartbeats,
                onAddWebhook = { editorTarget = WebhookEditorTarget.forNew() },
                onEditWebhook = { editorTarget = WebhookEditorTarget.forId(state.settings, it) },
                onRetryPending = onTestDelivery,
            )
        }
        item {
            MerchantSection(
                settings = state.settings,
                onSettingsChange = onSettingsChange,
                onEditWebhook = { editorTarget = WebhookEditorTarget.forId(state.settings, it) },
            )
        }
        item { GroupHeader(stringResource(R.string.group_testing)) }
        item {
            Section {
                Text(stringResource(R.string.simulate_title), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.simulate_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSimulatePayment(NotificationProcessor.SimulationMode.IN) }) {
                        Text(stringResource(R.string.simulate_button_in))
                    }
                    OutlinedButton(onClick = { onSimulatePayment(NotificationProcessor.SimulationMode.OUT) }) {
                        Text(stringResource(R.string.simulate_button_out))
                    }
                    Button(onClick = { onSimulatePayment(NotificationProcessor.SimulationMode.ALL) }) {
                        Text(stringResource(R.string.simulate_button_all))
                    }
                }
            }
        }
    }

    editorTarget?.let { target ->
        WebhookEditorSheet(
            settings = state.settings,
            target = target,
            testState = state.webhookTests[target.endpoint.id],
            onSettingsChange = onSettingsChange,
            onTest = onTestWebhook,
            onDismiss = { editorTarget = null },
        )
    }
}
