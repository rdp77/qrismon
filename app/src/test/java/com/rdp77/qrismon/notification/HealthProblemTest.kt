package com.rdp77.qrismon.notification

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthProblemTest {
    @Test
    fun reportsRevokedAccessOnlyWhileActive() {
        assertEquals(setOf(HealthProblem.AccessRevoked), HealthProblem.find(active = true, accessGranted = false, failingEvents = 0))
        assertEquals(emptySet<HealthProblem>(), HealthProblem.find(active = false, accessGranted = false, failingEvents = 0))
    }

    @Test
    fun reportsFailingWebhookEvenWhilePaused() {
        assertEquals(setOf(HealthProblem.WebhookFailing), HealthProblem.find(active = false, accessGranted = true, failingEvents = 2))
    }

    @Test
    fun healthyStateHasNoProblems() {
        assertEquals(emptySet<HealthProblem>(), HealthProblem.find(active = true, accessGranted = true, failingEvents = 0))
    }
}
