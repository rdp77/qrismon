package com.rdp77.qrismon.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.paging.compose.LazyPagingItems
import com.rdp77.qrismon.MainUiState
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.DebugNotificationEntity
import com.rdp77.qrismon.data.EventEntity
import com.rdp77.qrismon.data.HistoryFilter
import com.rdp77.qrismon.data.HistoryItem
import com.rdp77.qrismon.data.WebhookAttemptEntity
import com.rdp77.qrismon.data.WebhookEndpoint
import com.rdp77.qrismon.notification.NotificationProcessor
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrismonScreen(
    state: MainUiState,
    history: LazyPagingItems<HistoryItem>,
    debugLogs: LazyPagingItems<DebugNotificationEntity>,
    onSettingsChange: (AppSettings) -> Unit,
    onHistorySearchChange: (String) -> Unit,
    onHistoryFilterChange: (HistoryFilter) -> Unit,
    onDebugSearchChange: (String) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onOpenGitHub: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdate: (String) -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onExportPayments: () -> Unit,
    onLoadInstalledApps: () -> Unit,
    onTestDelivery: () -> Unit,
    onTestWebhook: (WebhookEndpoint) -> Unit,
    onSimulatePayment: (NotificationProcessor.SimulationMode) -> Unit,
    onClearDebugLogs: () -> Unit,
    onClearHistory: () -> Unit,
    eventAttempts: (String) -> Flow<List<WebhookAttemptEntity>>,
    eventFlow: (String) -> Flow<EventEntity?>,
) {
    var selectedDestination by rememberSaveable { mutableStateOf(MainDestination.Home) }
    var selectedDebugLog by remember { mutableStateOf<DebugNotificationEntity?>(null) }
    var selectedEventId by remember { mutableStateOf<String?>(null) }
    var requestParserLog by remember { mutableStateOf<DebugNotificationEntity?>(null) }

    Scaffold(
        topBar = {
            // One navy station board: the title, and on Home the live service status under it.
            Column(Modifier.background(Line.Board)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.app_name), fontWeight = FontWeight.ExtraBold)
                            Text(
                                stringResource(selectedDestination.subtitleRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = Line.BoardMuted,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                    ),
                )
                if (selectedDestination == MainDestination.Home) {
                    StatusBoard(
                        settings = state.settings,
                        notificationAccessGranted = state.notificationAccessGranted,
                        onSettingsChange = onSettingsChange,
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selectedDestination == destination,
                        onClick = { selectedDestination = destination },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = stringResource(destination.labelRes),
                            )
                        },
                        label = { Text(stringResource(destination.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Line.Route,
                            selectedTextColor = Line.Ink,
                            indicatorColor = Line.RouteTint,
                            unselectedIconColor = Line.InkMuted,
                            unselectedTextColor = Line.InkMuted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        run {
            when (selectedDestination) {
                MainDestination.Home -> HomeScreen(
                    state = state,
                    contentPadding = padding,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onOpenWebhookTab = { selectedDestination = MainDestination.Webhook },
                    onOpenAppInfo = onOpenAppInfo,
                    onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                )

                MainDestination.Webhook -> WebhookScreen(
                    state = state,
                    contentPadding = padding,
                    onSettingsChange = onSettingsChange,
                    onTestDelivery = onTestDelivery,
                    onTestWebhook = onTestWebhook,
                    onSimulatePayment = onSimulatePayment,
                )

                MainDestination.Settings -> SettingsScreen(
                    state = state,
                    contentPadding = padding,
                    onOpenGitHub = onOpenGitHub,
                    onCheckForUpdates = onCheckForUpdates,
                    onOpenUpdate = onOpenUpdate,
                    onExportSettings = onExportSettings,
                    onImportSettings = onImportSettings,
                    onExportPayments = onExportPayments,
                )

                MainDestination.History -> HistoryScreen(
                    searchQuery = state.historySearchQuery,
                    filter = state.historyFilter,
                    items = history,
                    dailyTotals = state.dailyTotals,
                    contentPadding = padding,
                    onSearchChange = onHistorySearchChange,
                    onFilterChange = onHistoryFilterChange,
                    onEventClick = { selectedEventId = it },
                    onClearHistory = onClearHistory,
                )

                MainDestination.Debug -> DebugModeScreen(
                    state = state,
                    debugLogs = debugLogs,
                    contentPadding = padding,
                    onSettingsChange = onSettingsChange,
                    onSearchChange = onDebugSearchChange,
                    onDebugLogClick = { selectedDebugLog = it },
                    onLoadInstalledApps = onLoadInstalledApps,
                    onClearDebugLogs = onClearDebugLogs,
                )
            }
        }
    }

    selectedDebugLog?.let { log ->
        DebugPayloadDialog(
            log = log,
            onDismiss = { selectedDebugLog = null },
            onRequestParser = {
                selectedDebugLog = null
                requestParserLog = log
            },
        )
    }

    requestParserLog?.let { log ->
        MerchantRequestDialog(
            log = log,
            onDismiss = { requestParserLog = null },
        )
    }

    selectedEventId?.let { eventId ->
        val event by remember(eventId) { eventFlow(eventId) }.collectAsState(initial = null)
        event?.let {
            EventDetailDialog(
                event = it,
                attemptsFlow = eventAttempts,
                onDismiss = { selectedEventId = null },
            )
        }
    }
}

private enum class MainDestination(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
) {
    Home(
        labelRes = R.string.nav_home,
        subtitleRes = R.string.subtitle_home,
        icon = Icons.Filled.Home,
    ),
    Webhook(
        labelRes = R.string.nav_webhook,
        subtitleRes = R.string.subtitle_webhook,
        icon = Icons.AutoMirrored.Filled.Send,
    ),
    History(
        labelRes = R.string.nav_history,
        subtitleRes = R.string.subtitle_history,
        icon = Icons.AutoMirrored.Filled.List,
    ),
    Debug(
        labelRes = R.string.nav_debug,
        subtitleRes = R.string.subtitle_debug,
        icon = Icons.Filled.Build,
    ),
    Settings(
        labelRes = R.string.nav_settings,
        subtitleRes = R.string.subtitle_settings,
        icon = Icons.Filled.Settings,
    ),
}
