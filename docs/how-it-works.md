# How It Works

```mermaid
flowchart LR
    A[Merchant app<br/>notification] --> B[QRISMON<br/>NotificationListenerService]
    B --> C{Merchant parser<br/>matches?}
    C -- no --> X[Ignored]
    C -- yes --> D[(Room queue)]
    D --> E[POST JSON]
    E --> F[Your webhook]
```

## Payments that arrive while QRISMON is not running

When the notification listener connects again (after a restart, an update, or Android killing the app), QRISMON reads the merchant notifications still in the notification tray and handles the ones it has not recorded. It cannot recover a notification that was dismissed before that.

Not recovered: payments that arrived while QRISMON was paused, in Debug Mode, or not set up for that merchant.

Each payment is remembered for 30 days by notification, time, and amount, so the same notification is recorded only once, even after Clear History.
