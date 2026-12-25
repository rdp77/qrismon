# Webhook

Each payment is sent as `POST` with `Content-Type: application/json`.

```json
{
  "event_id": "uuid",
  "type": "qris.payment.success",
  "merchant_id": "demo_merchant",
  "source_package": "com.example.merchant",
  "source_app": "Demo Merchant",
  "received_at": "2030-05-21T12:00:00+07:00",
  "notification": {
    "source_package": "com.example.merchant",
    "source_app": "Demo Merchant",
    "title": "string",
    "text": "string",
    "big_text": "string",
    "received_at": "2030-05-21T12:00:00Z"
  },
  "payment": {
    "amount": 10000,
    "currency": "IDR",
    "sender_name": "John Doe",
    "payment_source": "Demo",
    "merchant_name": null
  },
  "raw": {
    "source_package": "com.example.merchant",
    "source_app": "Demo Merchant",
    "title": "string",
    "text": "string",
    "big_text": "string",
    "received_at": "2026-05-21T12:00:00Z"
  }
}
```

If the webhook has a secret, the request includes:

```http
X-Webhook-Secret: your-secret
X-Webhook-Timestamp: 1766480400
X-Webhook-Signature: sha256=<hex>
```

## Verify the signature

`X-Webhook-Signature` is HMAC-SHA256 over `<timestamp>.<raw body>` with the webhook secret as the key. `X-Webhook-Timestamp` is in epoch seconds and is new for every attempt. Checking both rejects forged or changed requests and old ones that are sent again. Heartbeats are signed the same way.

`X-Webhook-Secret` is still sent so existing servers keep working. New servers should check the signature.

```ts
import { createHmac, timingSafeEqual } from "node:crypto";

// rawBody must be the exact text received, not re-serialized JSON.
function isValid(rawBody: string, timestamp: string, signature: string, secret: string) {
  if (!(Math.abs(Date.now() / 1000 - Number(timestamp)) <= 300)) return false; // 5 minutes
  const expected = "sha256=" + createHmac("sha256", secret).update(`${timestamp}.${rawBody}`).digest("hex");
  const a = Buffer.from(expected);
  const b = Buffer.from(signature);
  return a.length === b.length && timingSafeEqual(a, b);
}
```

If the phone's clock is wrong by more than 5 minutes, this check rejects its requests.

## Multiple webhooks

You can add several webhooks and route each merchant to one of them. One webhook may receive several merchants (for example BRI and GoPay to the same server), and merchants without a choice use the **default** webhook. A merchant with neither is not sent, and the Home screen shows a warning. The event detail shows the URL that was last used.

## Example receiver

Reply with **2xx** so the event is marked `Sent`. Use `event_id` for idempotency, because retries can deliver an event more than once.

```ts
// server.ts (Hono)
import { Hono } from "hono";

const app = new Hono();

app.post("/qris", async (c) => {
  if (c.req.header("X-Webhook-Secret") !== process.env.WEBHOOK_SECRET) {
    return c.json({ error: "unauthorized" }, 401);
  }
  const event = await c.req.json();
  // store event.event_id, skip if it already exists
  console.log(event.payment.amount, event.payment.sender_name);
  return c.json({ ok: true });
});

export default app;
```

## Delivery and retry

QRISMON does not send webhook requests from the notification listener callback. Matching notifications are saved to the local Room database first, then QRISMON immediately attempts delivery from a background coroutine. `WebhookDeliveryWorker` is the retry and fallback path.

```mermaid
sequenceDiagram
    participant N as NotificationProcessor
    participant DB as Room queue
    participant W as Your webhook
    participant WM as WebhookDeliveryWorker
    N->>DB: insert event (Pending)
    N->>WM: plan fallback run
    N->>DB: mark Sending
    N->>W: POST JSON
    alt 2xx
        W-->>N: OK
        N->>DB: mark Sent
    else error / non-2xx
        W-->>N: failure
        N->>DB: mark Failed
        N->>WM: enqueue retry
        WM->>W: retry with backoff (from 30 s)
    end
```

### Status

```mermaid
stateDiagram-v2
    [*] --> Pending
    Pending --> Sending
    Sending --> Sent: 2xx
    Sending --> Failed: error / non-2xx
    Failed --> Sending: retry
    Sent --> [*]
```

| Status | Meaning |
| --- | --- |
| `Pending` | Saved and waiting to enter delivery. |
| `Sending` | Delivery is being attempted. |
| `Sent` | Webhook returned a 2xx response. |
| `Failed` | Last attempt failed; the event remains eligible for retry. |
| `Skipped` | Intentionally not sent (for example a **Simulate In** event). Never retried. |

### Retry rules

- Every event has its own retry time: 30 seconds after the first failure, doubling up to 1 hour. A new event never waits behind old failing ones.
- `WebhookDeliveryWorker` sends every event that is due, oldest first. Each webhook has its own queue and the queues run in parallel, so one that times out does not hold up the others. The worker then plans its next run for the earliest event still waiting. It needs a connected network.
- After 100 failed attempts (about 4 days) automatic retries stop. **Retry pending** in the Webhook tab sends all failed events again, and so does changing a webhook URL, secret, or merchant route.
- A sender claims an event before sending it, so two senders never send it at the same time. If Android kills the app during a send, the event is free again after 2 minutes and the worker, planned before the send, picks it up.
- A check every 15 minutes, and each time the notification listener connects, picks up events a killed process left behind.
- The status code alone decides the result. A 2xx whose response body breaks off still counts as `Sent`; QRISMON reads only the first 8,000 bytes of a response.
- Redirects (3xx) are not followed and count as failures. Enter the final URL, including `https://` and any trailing slash your server needs.
- Non-2xx responses, network errors, invalid URLs, timeouts, and Android network security errors count as failures. They update `lastError`, `lastResponseCode`, `lastResponseMessage`, `lastResponseBody`, `lastWebhookAttemptAtMillis`, and `attempts`.
- `Sent`, `Skipped`, and test events are never retried.
- After 3 failed attempts QRISMON shows a warning notification on the phone.
- Each attempt (time, HTTP code or error, URL) is stored and shown as **Delivery history** in the event detail. History groups retries of one event into a single row.

> [!NOTE]
> If a new event stays `Pending` for more than a moment, immediate delivery did not start. Make sure the merchant has a webhook (its own or the default), then tap **Retry pending** in the app.
