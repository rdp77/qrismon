package com.rdp77.qrismon.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.rdp77.qrismon.BuildConfig
import com.rdp77.qrismon.InstalledAppInfo
import com.rdp77.qrismon.MainUiState
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.DebugNotificationEntity
import com.rdp77.qrismon.issue.MerchantParserIssueUrl
import com.rdp77.qrismon.issue.MerchantParserRequestInfo
import com.rdp77.qrismon.issue.PayloadRedactor
import org.json.JSONObject

private const val PRIVACY_POLICY_URL = "https://github.com/rdp77/qrismon/blob/main/docs/privacy.md"

@Composable
internal fun DebugModeScreen(
    state: MainUiState,
    debugLogs: LazyPagingItems<DebugNotificationEntity>,
    contentPadding: PaddingValues,
    onSettingsChange: (AppSettings) -> Unit,
    onSearchChange: (String) -> Unit,
    onDebugLogClick: (DebugNotificationEntity) -> Unit,
    onLoadInstalledApps: () -> Unit,
    onClearDebugLogs: () -> Unit,
) {
    var showAppPicker by remember { mutableStateOf(false) }

    ScreenColumn(contentPadding) {
        item { GroupHeader(stringResource(R.string.group_debug)) }
        item {
            DebugSettingsSection(
                settings = state.settings,
                onSettingsChange = onSettingsChange,
                onPickApps = {
                    onLoadInstalledApps()
                    showAppPicker = true
                },
            )
        }
        item {
            ModeGuideSection(settings = state.settings)
        }
        item {
            MerchantParserContributionSection()
        }
        item {
            GroupHeader(stringResource(R.string.debug_logs_title)) {
                TextButton(onClick = onClearDebugLogs) {
                    Text(stringResource(R.string.clear))
                }
            }
        }
        item {
            SearchField(
                value = state.debugSearchQuery,
                onValueChange = onSearchChange,
                label = stringResource(R.string.search_debug_logs),
            )
        }

        when {
            debugLogs.loadState.refresh is LoadState.Loading -> {
                item { EmptyState(stringResource(R.string.debug_loading)) }
            }

            debugLogs.loadState.refresh is LoadState.Error -> {
                item { EmptyState(stringResource(R.string.debug_error)) }
            }

            debugLogs.itemCount == 0 -> {
                item { EmptyState(stringResource(R.string.debug_empty)) }
            }

            else -> {
                items(
                    count = debugLogs.itemCount,
                    key = { index -> debugLogs[index]?.id ?: "debug-placeholder-$index" },
                ) { index ->
                    debugLogs[index]?.let { log ->
                        DebugLogRow(
                            log = log,
                            onClick = { onDebugLogClick(log) },
                        )
                    }
                }
            }
        }

        item {
            AppendState(
                loadState = debugLogs.loadState.append,
                loadingText = stringResource(R.string.debug_loading_more),
                errorText = stringResource(R.string.debug_error_more),
            )
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            apps = state.installedApps,
            selectedPackages = state.settings.debugWatchedPackages,
            onSelectedPackagesChange = {
                onSettingsChange(state.settings.copy(debugWatchedPackages = it))
            },
            onDismiss = { showAppPicker = false },
        )
    }
}

@Composable
private fun DebugSettingsSection(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onPickApps: () -> Unit,
) {
    Section {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.debug_mode_title), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        when {
                            !settings.debugModeEnabled -> R.string.debug_mode_off
                            settings.debugWatchedPackages.isEmpty() -> R.string.debug_mode_active_no_apps
                            else -> R.string.debug_mode_active
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Switch(
                checked = settings.debugModeEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(debugModeEnabled = it))
                },
            )
        }

        if (settings.debugModeEnabled) {
            Spacer(Modifier.height(12.dp))
            Text(
                pluralStringResource(
                    R.plurals.apps_selected,
                    settings.debugWatchedPackages.size,
                    settings.debugWatchedPackages.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onPickApps) {
                Text(stringResource(R.string.select_apps))
            }
        }
    }
}

@Composable
private fun ModeGuideSection(settings: AppSettings) {
    // Each row: QRISMON Active, Debug Mode, behavior.
    val rows = listOf(
        Triple(false, false, R.string.mode_off_off),
        Triple(false, true, R.string.mode_off_on),
        Triple(true, false, R.string.mode_on_off),
        Triple(true, true, R.string.mode_on_on),
    )
    Section {
        Text(stringResource(R.string.mode_guide_title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        rows.forEach { (active, debug, behavior) ->
            val current = settings.qrismonActive == active && settings.debugModeEnabled == debug
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .background(
                        if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(8.dp),
            ) {
                Text(
                    stringResource(
                        R.string.mode_combo,
                        stringResource(if (active) R.string.mode_on else R.string.mode_off),
                        stringResource(if (debug) R.string.mode_on else R.string.mode_off),
                    ) + if (current) " · " + stringResource(R.string.mode_current) else "",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    stringResource(behavior),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun MerchantParserContributionSection() {
    Section {
        Text(stringResource(R.string.request_support_title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.request_support_p1),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.request_support_p2),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.request_support_p3),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun AppPickerDialog(
    apps: List<InstalledAppInfo>?,
    selectedPackages: Set<String>,
    onSelectedPackagesChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var appSearch by remember { mutableStateOf("") }
    val query = appSearch.trim()
    val filteredApps = remember(apps, query) {
        if (query.isBlank()) {
            apps.orEmpty()
        } else {
            apps.orEmpty().filter { app ->
                app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_apps)) },
        text = {
            Column {
                OutlinedTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    label = { Text(stringResource(R.string.search_apps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    pluralStringResource(
                        R.plurals.apps_selected,
                        selectedPackages.size,
                        selectedPackages.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(8.dp))
                if (apps == null) {
                    EmptyState(stringResource(R.string.apps_loading))
                } else if (filteredApps.isEmpty()) {
                    EmptyState(stringResource(R.string.no_matching_apps))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            AppPickerRow(
                                app = app,
                                checked = app.packageName in selectedPackages,
                                onCheckedChange = { isChecked ->
                                    val next = if (isChecked) {
                                        selectedPackages + app.packageName
                                    } else {
                                        selectedPackages - app.packageName
                                    }
                                    onSelectedPackagesChange(next)
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        },
    )
}

@Composable
private fun AppPickerRow(
    app: InstalledAppInfo,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(app.label, fontWeight = FontWeight.Medium)
            Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun DebugLogRow(
    log: DebugNotificationEntity,
    onClick: () -> Unit,
) {
    Section(modifier = Modifier.clickable(onClick = onClick)) {
        Text(log.sourceApp, fontWeight = FontWeight.Medium)
        Text(
            log.sourcePackage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            log.title.ifBlank { log.text }.ifBlank { formatMillis(log.capturedAtMillis) },
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun MerchantRequestDialog(
    log: DebugNotificationEntity,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var expectedDetails by rememberSaveable { mutableStateOf("") }
    var payload by rememberSaveable { mutableStateOf(PayloadRedactor.redact(log.payloadJson)) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    val payloadValid = remember(payload) { runCatching { JSONObject(payload) }.isSuccess }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.request_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(log.sourceApp, fontWeight = FontWeight.Medium)
                Text(
                    log.sourcePackage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedTextField(
                    value = expectedDetails,
                    onValueChange = { expectedDetails = it },
                    label = { Text(stringResource(R.string.expected_details_label)) },
                    placeholder = { Text(stringResource(R.string.expected_details_placeholder)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text(stringResource(R.string.debug_payload_label)) },
                    isError = !payloadValid,
                    supportingText = {
                        Text(
                            stringResource(
                                if (payloadValid) R.string.payload_masked_hint else R.string.payload_invalid,
                            ),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { confirmed = !confirmed },
                ) {
                    Checkbox(checked = confirmed, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.request_consent),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) }) {
                    Text(stringResource(R.string.read_privacy))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val info = MerchantParserRequestInfo(
                        appVersion = BuildConfig.VERSION_NAME,
                        androidVersion = "Android ${android.os.Build.VERSION.RELEASE}, " +
                            "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
                        merchantAppName = log.sourceApp,
                        packageName = log.sourcePackage,
                        debugPayload = payload,
                        expectedDetails = expectedDetails,
                    )
                    if (!MerchantParserIssueUrl.payloadFitsUrl(payload)) {
                        // Too long for the URL: user pastes it into the issue form instead.
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("Debug payload", payload))
                        Toast.makeText(context, R.string.payload_copied_paste, Toast.LENGTH_LONG).show()
                    }
                    uriHandler.openUri(MerchantParserIssueUrl.build(info))
                    onDismiss()
                },
                enabled = confirmed && payloadValid,
            ) {
                Text(stringResource(R.string.open_github_issue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
internal fun DebugPayloadDialog(
    log: DebugNotificationEntity,
    onDismiss: () -> Unit,
    onRequestParser: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(log.sourceApp) },
        text = {
            Text(
                text = log.payloadJson,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            Row {
                TextButton(onClick = onRequestParser) {
                    Text(stringResource(R.string.request_support_button))
                }
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Notification payload", log.payloadJson),
                        )
                    },
                ) {
                    Text(stringResource(R.string.copy))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
    )
}
