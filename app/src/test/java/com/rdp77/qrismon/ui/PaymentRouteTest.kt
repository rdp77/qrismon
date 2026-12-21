package com.rdp77.qrismon.ui

import com.rdp77.qrismon.ui.RouteStop.State
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentRouteTest {
    @Test
    fun allStopsOkWhenEverythingIsSetUp() {
        val route = paymentRoute(active = true, notificationAccessGranted = true, merchantCount = 2, webhookCount = 1)

        assertEquals(listOf(State.Ok, State.Ok, State.Ok), route.map { it.state })
        assertEquals(listOf(null, 2, 1), route.map { it.count })
    }

    @Test
    fun missingPiecesNeedSetup() {
        val route = paymentRoute(active = true, notificationAccessGranted = false, merchantCount = 0, webhookCount = 0)

        assertEquals(listOf(State.NeedsSetup, State.NeedsSetup, State.NeedsSetup), route.map { it.state })
    }

    @Test
    fun pausedClosesEveryStopEvenWhenReady() {
        val route = paymentRoute(active = false, notificationAccessGranted = true, merchantCount = 3, webhookCount = 2)

        assertEquals(listOf(State.Closed, State.Closed, State.Closed), route.map { it.state })
    }
}
