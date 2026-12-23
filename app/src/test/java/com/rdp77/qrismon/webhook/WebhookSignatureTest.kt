package com.rdp77.qrismon.webhook

import com.rdp77.qrismon.data.WebhookEndpoint
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class WebhookSignatureTest {
    @Test
    fun matchesOpensslHmac() {
        // printf '%s' '1700000000.{"a":1}' | openssl dgst -sha256 -hmac topsecret
        assertEquals(
            "sha256=6a939b0c71853d606167625a15168ee9188c6a511c773ef4f42d307f3849e50f",
            WebhookSignature.sign(secret = "topsecret", timestampSeconds = 1_700_000_000L, body = """{"a":1}"""),
        )
    }

    @Test
    fun signsExactlyTheBodyThatIsSent() {
        val request = capture(secret = "rahasia")
        val timestamp = requireNotNull(request.headers["X-webhook-timestamp"]).toLong()
        assertEquals(WebhookSignature.sign("rahasia", timestamp, request.body), request.headers["X-webhook-signature"])
        assertEquals("existing servers keep working", "rahasia", request.headers["X-webhook-secret"])
    }

    @Test
    fun sendsNoSignatureWithoutSecret() {
        assertNull(capture(secret = "").headers["X-webhook-signature"])
    }

    private class Captured(val headers: Map<String, String>, val body: String)

    private fun capture(secret: String): Captured {
        var captured: Captured? = null
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            captured = Captured(
                headers = exchange.requestHeaders.mapValues { it.value.first() },
                body = exchange.requestBody.readBytes().toString(Charsets.UTF_8),
            )
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.start()
        try {
            WebhookClient().sendTest(
                WebhookEndpoint(id = "w", name = "W", url = "http://127.0.0.1:${server.address.port}/", secret = secret),
                WebhookTestEvent.create().copy(senderName = "Toko Kopi é"),
            )
        } finally {
            server.stop(0)
        }
        return requireNotNull(captured) { "Request never reached the server" }
    }
}
