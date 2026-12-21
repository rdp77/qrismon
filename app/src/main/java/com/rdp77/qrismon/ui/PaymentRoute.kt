package com.rdp77.qrismon.ui

/** One stop on the notification → merchant → webhook route shown on Home. */
internal data class RouteStop(
    val station: Station,
    val state: State,
    /** Merchants selected or webhooks configured; null for the notification stop. */
    val count: Int? = null,
) {
    enum class Station { Notification, Merchant, Webhook }

    enum class State {
        Ok,
        /** Something the user must set up before payments can flow through. */
        NeedsSetup,
        /** QRISMON is paused, so the whole line is out of service. */
        Closed,
    }
}

/** Derives each stop's state from what the app already knows; no I/O. */
internal fun paymentRoute(
    active: Boolean,
    notificationAccessGranted: Boolean,
    merchantCount: Int,
    webhookCount: Int,
): List<RouteStop> {
    fun state(ready: Boolean) = when {
        !active -> RouteStop.State.Closed
        ready -> RouteStop.State.Ok
        else -> RouteStop.State.NeedsSetup
    }
    return listOf(
        RouteStop(RouteStop.Station.Notification, state(notificationAccessGranted)),
        RouteStop(RouteStop.Station.Merchant, state(merchantCount > 0), merchantCount),
        RouteStop(RouteStop.Station.Webhook, state(webhookCount > 0), webhookCount),
    )
}
