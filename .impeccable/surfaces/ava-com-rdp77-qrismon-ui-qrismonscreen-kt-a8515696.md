---
version: 1
slug: "ava-com-rdp77-qrismon-ui-qrismonscreen-kt-a8515696"
primary_target: "app/src/main/java/com/rdp77/qrismon/ui/QrismonScreen.kt"
related_targets: ["app/src/main/java/com/rdp77/qrismon/ui/WebhookUi.kt","app/src/main/java/com/rdp77/qrismon/ui/QrismonTheme.kt"]
---

Scope: QRISMON Android app shell (all five tabs). Mode: Operate.
Audience/job: developer-integrator checking that the payment-notification-to-webhook bridge is alive and delivering; setting up webhooks, merchants, simulations; troubleshooting history and debug logs.

## Direction contract
THESIS: The payment pipeline is a commuter line: every payment is a train running Notifikasi → Parser → Antrean → Webhook. Refuses the category default of a status card plus generic list cards.
OWN-WORLD: KRL station world. Navy station-board shell (#0E1A2B) for the top bar, white cards on cool grey ground (#F3F5F8), KRL red line (#D62828) as the route and primary, line blue (#2B59C3) for heartbeat, signal green (#1E8E3E) for OK, amber (#F2A900/#B26A00) for attention. Roboto, bold sentence-case, tabular numerals. Round stations with thick ring on a 6dp rail.
STORY: Visitor sees at once whether QRISMON runs (board), which pipeline stage is unhealthy (route), the last payment, then permissions. They fix the red/amber station by tapping into its tab.
FIRST VIEWPORT: Navy board header: kicker, QRISMON, status dot + "Berjalan/Dijeda/Menunggu izin" big with switch. White route card: four stations on a red rail, each with sub-label. Permission cards below. Bottom Material nav, selected indicator red tint.
FORM: Peta Jalur KRL, position 3 of 7 grounded list; seed:f0780285093ed198. Raises: display-scale Rupiah amounts (specimen), In/Out halves in history rows (j-card), segment length by stage time deferred.
FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
