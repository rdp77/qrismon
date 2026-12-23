# History

The **History** tab is one timeline of everything QRISMON did, newest first, grouped by day.

## Row types

| Row | What it is |
| --- | --- |
| Incoming | A payment notification that a merchant parser matched. |
| Outgoing | The webhook send for that payment. Retries of one event are collapsed into one row. |
| Heartbeat | One heartbeat send. See [heartbeat.md](heartbeat.md). |

Badges:

- **TEST**: from **Send test** (`qris.webhook.test`). Never retried.
- **SIMULATION**: from the simulate buttons (`qris.payment.simulated`). See [testing.md](testing.md).

## Filters and search

Filter chips: **All**, **Incoming**, **Outgoing**, **Heartbeat**, **Failed**. Search matches the notification and payment text.

## Event detail

Tap a payment row to see the parsed payment, the original notification, the URL used, and **Delivery history**: each attempt with time, HTTP code, or error. Status meanings are in [webhook.md](webhook.md#status).

## Clear History

The trash icon at the top of History (disabled when empty) asks for confirmation, then deletes every incoming event, webhook send, and heartbeat log. Events still waiting to be sent are deleted too and will not be retried. This cannot be undone.

## Retention

| Data | Kept for |
| --- | --- |
| Payments and send attempts | 1 year. A payment that is still being retried is kept until that ends. |
| Heartbeat logs | 7 days |
| Debug logs | 7 days |

## Daily total and CSV

Each day header shows the number and total of real payments for that day (filters **All** and **Incoming**, no search). Tests and simulations are not counted.

For bookkeeping, **Settings** → **Payment report** → **Export CSV** saves all real payments. The file contains payer names, so keep it private.
