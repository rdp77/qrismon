package com.rdp77.qrismon.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.rdp77.qrismon.AppLocale
import com.rdp77.qrismon.MainActivity
import com.rdp77.qrismon.R
import com.rdp77.qrismon.data.EventRepository
import com.rdp77.qrismon.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class HealthProblem(val notificationId: Int) {
    AccessRevoked(1002),
    WebhookFailing(1003),
    ;

    companion object {
        fun find(active: Boolean, accessGranted: Boolean, failingEvents: Int): Set<HealthProblem> = buildSet {
            if (active && !accessGranted) add(AccessRevoked)
            if (failingEvents > 0) add(WebhookFailing)
        }
    }
}

/** Warns on the phone when payments are being missed, and removes the warning once fixed. */
class HealthMonitor(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val eventRepository: EventRepository,
) {
    private val mutex = Mutex()
    // Alert once per problem: a dismissed warning must not come back on every check.
    private var alerted = emptySet<HealthProblem>()

    suspend fun check() = mutex.withLock {
        val failingEvents = eventRepository.countRepeatedlyFailing()
        val problems = HealthProblem.find(
            active = settingsRepository.settings.first().qrismonActive,
            accessGranted = NotificationAccessHelper.isGranted(context),
            failingEvents = failingEvents,
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        (HealthProblem.entries - problems).forEach { manager.cancel(it.notificationId) }
        (problems - alerted).forEach { notify(manager, it, failingEvents) }
        alerted = problems
    }

    private fun notify(manager: NotificationManager, problem: HealthProblem, failingEvents: Int) {
        val localized = AppLocale.localized(context)
        createChannel(manager, localized)
        val title = when (problem) {
            HealthProblem.AccessRevoked -> localized.getString(R.string.alert_access_title)
            HealthProblem.WebhookFailing -> localized.getString(R.string.alert_webhook_title)
        }
        val text = when (problem) {
            HealthProblem.AccessRevoked -> localized.getString(R.string.alert_access_text)
            HealthProblem.WebhookFailing ->
                localized.resources.getQuantityString(R.plurals.alert_webhook_text, failingEvents, failingEvents)
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            problem.notificationId,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ERROR)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun createChannel(manager: NotificationManager, localized: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = localized.getString(R.string.alert_channel_desc) },
        )
    }

    private companion object {
        const val CHANNEL_ID = "qrismon_alerts"
    }
}
