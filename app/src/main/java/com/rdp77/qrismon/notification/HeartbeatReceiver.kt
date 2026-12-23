package com.rdp77.qrismon.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.rdp77.qrismon.AppGraph
import com.rdp77.qrismon.webhook.HEARTBEAT_INTERVAL_MS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Heartbeat timer. An alarm, not a coroutine delay, because delays stop while the phone sleeps. */
class HeartbeatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val graph = AppGraph.get(appContext)
        // The alarm keeps the CPU awake until finish() is called.
        val pendingResult = goAsync()
        graph.applicationScope.launch {
            try {
                if (graph.settingsRepository.settings.first().qrismonActive) {
                    scheduleNext(appContext)
                    graph.heartbeatSender.sendAll()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Heartbeat failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "HeartbeatReceiver"

        fun scheduleNext(context: Context) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val triggerAt = SystemClock.elapsedRealtime() + HEARTBEAT_INTERVAL_MS
            val operation = pendingIntent(context)
            // Android 12+ allows exact alarms without a permission once the app is exempt from battery
            // optimization, which Home asks for. Otherwise the alarm can be several minutes late.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, operation)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, operation)
            }
        }

        fun cancel(context: Context) {
            context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
        }

        private fun pendingIntent(context: Context) = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, HeartbeatReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
