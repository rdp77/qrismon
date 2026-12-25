package com.rdp77.qrismon.webhook

import com.rdp77.qrismon.data.AppSettings
import com.rdp77.qrismon.data.EventEntity
import com.rdp77.qrismon.data.WebhookAttemptEntity
import com.rdp77.qrismon.data.WebhookEndpoint
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

class WebhookClient : WebhookSender {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        // A followed 301/302 becomes a GET without the payload, and leaks the secret to the new host.
        .followRedirects(false)
        .build()

    override fun send(event: EventEntity, settings: AppSettings): WebhookResult {
        val endpoint = settings.webhookFor(event.merchantId)
            ?: return WebhookResult.Failure(
                reason = "No webhook configured for merchant ${event.merchantId}",
                code = null,
                message = "",
                body = "",
            )

        return post(endpoint, WebhookPayloadBuilder.build(event))
    }

    fun sendTest(endpoint: WebhookEndpoint, event: EventEntity = WebhookTestEvent.create()): WebhookResult {
        return post(endpoint, WebhookPayloadBuilder.build(event))
    }

    fun sendHeartbeat(endpoint: WebhookEndpoint, payload: String): WebhookResult {
        return postUnnamed(HeartbeatUrl.resolve(endpoint), endpoint.secret, payload).withName(endpoint.name)
    }

    private fun post(endpoint: WebhookEndpoint, payload: String): WebhookResult {
        return postUnnamed(endpoint.url, endpoint.secret, payload).withName(endpoint.name)
    }

    private fun WebhookResult.withName(name: String): WebhookResult = when (this) {
        is WebhookResult.Success -> copy(webhookName = name)
        is WebhookResult.Failure -> copy(webhookName = name)
    }

    private fun postUnnamed(url: String, secret: String, payload: String): WebhookResult {
        if (url.isBlank()) {
            return WebhookResult.Failure(
                reason = "Webhook URL is not configured",
                code = null,
                message = "",
                body = "",
                webhookUrl = url,
            )
        }

        val requestBuilder = runCatching {
            Request.Builder()
                .url(url)
                .post(payload.toRequestBody(JSON))
                .header("Content-Type", "application/json")
        }.getOrElse { error ->
            return WebhookResult.Failure(
                reason = error.message ?: error::class.java.simpleName,
                code = null,
                message = error::class.java.simpleName,
                body = "",
                webhookUrl = url,
            )
        }

        if (secret.isNotBlank()) {
            val timestampSeconds = System.currentTimeMillis() / 1000
            requestBuilder
                .header("X-Webhook-Secret", secret)
                .header(WebhookSignature.TIMESTAMP_HEADER, timestampSeconds.toString())
                .header(WebhookSignature.SIGNATURE_HEADER, WebhookSignature.sign(secret, timestampSeconds, payload))
        }

        return runCatching {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val responseBody = response.readBodyPreview()
                if (response.isSuccessful) {
                    WebhookResult.Success(
                        code = response.code,
                        message = response.message,
                        body = responseBody,
                        webhookUrl = url,
                    )
                } else {
                    WebhookResult.Failure(
                        reason = "HTTP ${response.code}",
                        code = response.code,
                        message = response.message,
                        body = responseBody,
                        webhookUrl = url,
                    )
                }
            }
        }.getOrElse { error ->
            WebhookResult.Failure(
                reason = error.message ?: error::class.java.simpleName,
                code = null,
                message = error::class.java.simpleName,
                body = "",
                webhookUrl = url,
            )
        }
    }

    /** The status line already decides the result, so a body that breaks off must not change it. */
    private fun Response.readBodyPreview(): String = try {
        peekBody(MAX_BODY_BYTES).string()
    } catch (_: IOException) {
        ""
    }

    private companion object {
        /** Enough for the stored characters at up to 4 UTF-8 bytes each. */
        const val MAX_BODY_BYTES = WebhookAttemptEntity.MAX_BODY_LENGTH * 4L
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

interface WebhookSender {
    fun send(event: EventEntity, settings: AppSettings): WebhookResult
}

sealed interface WebhookResult {
    data class Success(
        val code: Int,
        val message: String,
        val body: String,
        val webhookUrl: String = "",
        val webhookName: String = "",
    ) : WebhookResult

    data class Failure(
        val reason: String,
        val code: Int?,
        val message: String,
        val body: String,
        val webhookUrl: String = "",
        val webhookName: String = "",
    ) : WebhookResult
}
