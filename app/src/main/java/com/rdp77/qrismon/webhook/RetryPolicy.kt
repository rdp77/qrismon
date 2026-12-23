package com.rdp77.qrismon.webhook

/** When a failed event is tried again: 30 s, doubling up to 1 hour, about 4 days in total. */
object RetryPolicy {
    const val MAX_ATTEMPTS = 100
    const val MAX_BACKOFF_MS = 60 * 60 * 1000L

    /** No more automatic retries; only a manual retry sends the event again. */
    const val NEVER = Long.MAX_VALUE

    /**
     * How long a sender owns an event. Longer than the 30 s call timeout, so an event is free again
     * only when its sender finished or the process died.
     */
    const val CLAIM_LEASE_MS = 2 * 60 * 1000L

    private const val FIRST_BACKOFF_MS = 30 * 1000L

    /** [attempts] counts the attempt that just failed. */
    fun nextAttemptAt(attempts: Int, now: Long): Long {
        if (attempts >= MAX_ATTEMPTS) return NEVER
        var backoff = FIRST_BACKOFF_MS
        repeat(attempts - 1) { backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF_MS) }
        return now + backoff
    }
}
