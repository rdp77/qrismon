package com.rdp77.qrismon.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.rdp77.qrismon.MainUiState
import com.rdp77.qrismon.R
import com.rdp77.qrismon.update.AppUpdateState

@Composable
internal fun SettingsScreen(
    state: MainUiState,
    contentPadding: PaddingValues,
    onOpenGitHub: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdate: (String) -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onExportPayments: () -> Unit,
) {
    ScreenColumn(contentPadding) {
        item { LanguageSection() }
        item { BackupSection(onExport = onExportSettings, onImport = onImportSettings) }
        item { PaymentReportSection(onExport = onExportPayments) }
        item { GroupHeader(stringResource(R.string.group_about)) }
        item {
            AppVersionSection(
                versionName = state.appVersionName,
                versionCode = state.appVersionCode,
                updateState = state.updateState,
                onCheckForUpdates = onCheckForUpdates,
                onOpenUpdate = onOpenUpdate,
            )
        }
        item { OpenSourceSection(onOpenGitHub = onOpenGitHub) }
    }
}

@Composable
private fun BackupSection(
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    var confirmImport by remember { mutableStateOf(false) }

    Section {
        Text(stringResource(R.string.backup_title), fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.backup_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExport) { Text(stringResource(R.string.backup_export)) }
            OutlinedButton(onClick = { confirmImport = true }) { Text(stringResource(R.string.backup_import)) }
        }
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.backup_import_confirm_title)) },
            text = { Text(stringResource(R.string.backup_import_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    onImport()
                }) { Text(stringResource(R.string.backup_import_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun PaymentReportSection(onExport: () -> Unit) {
    Section {
        Text(stringResource(R.string.report_title), fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.report_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onExport) { Text(stringResource(R.string.report_export)) }
    }
}

@Composable
private fun OpenSourceSection(
    onOpenGitHub: () -> Unit,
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
                Text(stringResource(R.string.opensource_title), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.opensource_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            OutlinedButton(onClick = onOpenGitHub) {
                Text(stringResource(R.string.github))
            }
        }
    }
}

@Composable
private fun AppVersionSection(
    versionName: String,
    versionCode: Int,
    updateState: AppUpdateState,
    onCheckForUpdates: () -> Unit,
    onOpenUpdate: (String) -> Unit,
) {
    Section {
        Text(stringResource(R.string.version_title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.version_line, versionName, versionCode),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = updateStateText(updateState),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                enabled = updateState !is AppUpdateState.Loading,
                onClick = onCheckForUpdates,
            ) {
                Text(stringResource(if (updateState is AppUpdateState.Loading) R.string.checking else R.string.check_update))
            }

            if (updateState is AppUpdateState.UpdateAvailable) {
                Button(onClick = { onOpenUpdate(updateState.downloadUrl) }) {
                    Text(stringResource(R.string.update))
                }
            }
        }
    }
}

@Composable
private fun updateStateText(updateState: AppUpdateState): String {
    return when (updateState) {
        AppUpdateState.Idle -> stringResource(R.string.update_idle)
        AppUpdateState.Loading -> stringResource(R.string.update_loading)
        is AppUpdateState.UpToDate -> stringResource(R.string.update_up_to_date, updateState.latestVersion)
        is AppUpdateState.UpdateAvailable -> stringResource(R.string.update_available, updateState.latestVersion)
        is AppUpdateState.Error -> {
            val detail = when (updateState.reason) {
                AppUpdateState.Error.Reason.Http ->
                    stringResource(R.string.update_err_http, updateState.detail.toIntOrNull() ?: 0)
                AppUpdateState.Error.Reason.RateLimited -> stringResource(R.string.update_err_rate_limited)
                AppUpdateState.Error.Reason.Unreadable -> stringResource(R.string.update_err_read)
                AppUpdateState.Error.Reason.Other -> updateState.detail
            }
            stringResource(R.string.update_failed, detail)
        }
    }
}

@Composable
private fun LanguageSection() {
    // AppCompat stores and restores the choice; "" means follow the system language.
    var selected by remember { mutableStateOf(currentLanguageTag()) }
    val options = listOf(
        "" to R.string.language_system,
        "en" to R.string.language_english,
        "id" to R.string.language_indonesian,
    )

    Section {
        Text(stringResource(R.string.language_title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        options.forEach { (tag, labelRes) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selected = tag
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty()) {
                                LocaleListCompat.getEmptyLocaleList()
                            } else {
                                LocaleListCompat.forLanguageTags(tag)
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected == tag, onClick = null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(labelRes), modifier = Modifier.padding(vertical = 10.dp))
            }
        }
    }
}

private fun currentLanguageTag(): String {
    val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    return when {
        tag.startsWith("id") || tag.startsWith("in") -> "id"
        tag.startsWith("en") -> "en"
        else -> ""
    }
}
