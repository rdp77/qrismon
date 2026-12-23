package com.rdp77.qrismon.webhook

import org.junit.Assert.assertEquals
import org.junit.Test

class RetryPolicyTest {
    @Test
    fun doublesFromThirtySecondsUpToOneHour() {
        assertEquals(30_000L, RetryPolicy.nextAttemptAt(attempts = 1, now = 0L))
        assertEquals(60_000L, RetryPolicy.nextAttemptAt(attempts = 2, now = 0L))
        assertEquals(1_920_000L, RetryPolicy.nextAttemptAt(attempts = 7, now = 0L))
        assertEquals(3_600_000L, RetryPolicy.nextAttemptAt(attempts = 8, now = 0L))
        assertEquals(3_600_000L, RetryPolicy.nextAttemptAt(attempts = 99, now = 0L))
    }

    @Test
    fun stopsAtTheLimit() {
        assertEquals(RetryPolicy.NEVER, RetryPolicy.nextAttemptAt(attempts = RetryPolicy.MAX_ATTEMPTS, now = 0L))
    }
}
