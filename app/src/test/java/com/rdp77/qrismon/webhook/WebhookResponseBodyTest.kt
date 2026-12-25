package com.rdp77.qrismon.webhook

import com.rdp77.qrismon.data.WebhookAttemptEntity
import com.rdp77.qrismon.data.WebhookEndpoint
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class WebhookResponseBodyTest {
    /** The server already accepted the payment, so a retry would deliver it twice. */
    @Test
    fun successStatusCountsEvenWhenTheBodyIsCutOff() {
        val result = sendTo { exchange ->
            exchange.sendResponseHeaders(200, 100)
            exchange.responseBody.write("partial".toByteArray())
            exchange.responseBody.flush()
        }

        assertTrue("Expected a success but got $result", result is WebhookResult.Success)
        assertEquals(200, (result as WebhookResult.Success).code)
    }

    @Test
    fun errorStatusIsKeptWhenTheBodyIsCutOff() {
        val result = sendTo { exchange -> exchange.sendResponseHeaders(503, 100) }

        assertEquals(503, (result as WebhookResult.Failure).code)
    }

    @Test
    fun largeBodyIsNotReadInFull() {
        val result = sendTo { exchange ->
            val body = ByteArray(1_000_000) { 'a'.code.toByte() }
            exchange.sendResponseHeaders(200, body.size.toLong())
            // The client may hang up early; that is the point.
            runCatching { exchange.responseBody.write(body) }
        }

        val length = (result as WebhookResult.Success).body.length
        assertTrue("Read $length characters", length in WebhookAttemptEntity.MAX_BODY_LENGTH..10_000)
    }

    private fun sendTo(respond: (HttpExchange) -> Unit): WebhookResult {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/hook") { exchange ->
            exchange.requestBody.readBytes()
            respond(exchange)
            exchange.close()
        }
        server.start()
        return try {
            WebhookClient().sendTest(
                WebhookEndpoint(id = "w", name = "W", url = "http://127.0.0.1:${server.address.port}/hook"),
            )
        } finally {
            server.stop(0)
        }
    }
}
