package com.rdp77.qrismon.webhook

import com.rdp77.qrismon.data.WebhookEndpoint
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

class WebhookRedirectTest {
    /** Following a 302 turns the POST into a GET without a body, so its 200 would hide a lost payment. */
    @Test
    fun redirectIsAFailureAndNothingReachesItsTarget() {
        val targetHits = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/hook") { exchange ->
            exchange.responseHeaders.add("Location", "/login")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/login") { exchange ->
            targetHits.incrementAndGet()
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.start()
        val result = try {
            WebhookClient().sendTest(
                WebhookEndpoint(id = "w", name = "W", url = "http://127.0.0.1:${server.address.port}/hook", secret = "rahasia"),
            )
        } finally {
            server.stop(0)
        }

        assertTrue("Expected a failure but got $result", result is WebhookResult.Failure)
        assertEquals(302, (result as WebhookResult.Failure).code)
        assertEquals(0, targetHits.get())
    }
}
