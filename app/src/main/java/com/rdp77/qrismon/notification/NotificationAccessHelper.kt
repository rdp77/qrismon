package com.rdp77.qrismon.notification

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.Settings

object NotificationAccessHelper {
    private const val ENABLED_LISTENERS = "enabled_notification_listeners"

    /** Changes when any app gains or loses notification access. */
    val settingUri: Uri = Settings.Secure.getUriFor(ENABLED_LISTENERS)

    fun isGranted(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            ENABLED_LISTENERS,
        ).orEmpty()
        val componentName = ComponentName(context, QrisNotificationListenerService::class.java)
        return enabledListeners.split(":").any {
            ComponentName.unflattenFromString(it) == componentName
        }
    }
}
