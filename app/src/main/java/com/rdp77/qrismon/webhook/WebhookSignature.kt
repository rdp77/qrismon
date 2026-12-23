package com.rdp77.qrismon.webhook

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Lets the server check that a request was not forged, changed, or replayed later. */
object WebhookSignature {
    const val TIMESTAMP_HEADER = "X-Webhook-Timestamp"
    const val SIGNATURE_HEADER = "X-Webhook-Signature"
    private const val ALGORITHM = "HmacSHA256"

    /** HMAC-SHA256 over `timestamp.body`, as `sha256=<hex>`. */
    fun sign(secret: String, timestampSeconds: Long, body: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(secret.toByteArray(), ALGORITHM))
        val digest = mac.doFinal("$timestampSeconds.$body".toByteArray())
        return "sha256=" + digest.joinToString("") { "%02x".format(it) }
    }
}
