# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Developers and integrators who connect a merchant's QRIS payment notifications to their own backend or POS. They install QRISMON on a phone that stays logged in to the merchant apps, configure webhooks, and come back to it to check that it is still running and that deliveries reach their server.

## Product Purpose

QRISMON watches QRIS payment notifications from merchant apps (DANA, GoPay, BRI, etc.), parses the amount and sender, and POSTs a JSON event to a webhook URL the user controls. Success means no payment is missed: the listener is alive, permissions hold, and every event is delivered or visibly failed.

## Positioning

Backend-agnostic, on-device bridge from Android payment notifications to any HTTP endpoint, with strict per-merchant parsers (a false positive is worse than a miss), a local retry queue, per-webhook heartbeat, and a full delivery log.

## Operating Context

- A dedicated or shared Android phone, often left plugged in near the shop; the integrator checks it occasionally and during setup.
- First thing on open: is QRISMON active, is notification access granted, is battery optimisation off.
- Setup work: add webhooks (URL, secret, heartbeat), route merchants to webhooks, send tests, simulate payments (In/Out/All).
- Troubleshooting: History timeline (incoming, outgoing, heartbeat, failed) with per-attempt detail; Debug mode that captures raw notification payloads.

## Capabilities and Constraints

- Kotlin + Jetpack Compose, Material 3, Room, WorkManager; minSdk 26.
- Five tabs today: Home, Webhook, History, Debug, Settings.
- UI text in English and Indonesian (`strings.xml` both).
- Simulated and test events must stay visually distinct from real money.

## Brand Commitments

- Display name: QRISMON.
- User asked for a look with its own character, not generic or "AI-made"; colourful is no longer required.

## Evidence on Hand

- README screenshots in `.github/images/1.jpg`–`7.jpg` (old look).
- No logo asset beyond the default launcher background colour.

## Product Principles

1. Running-or-not is answered before anything else.
2. Never let a fake (test/simulated) event read as real money.
3. Failures are loud and specific; success is quiet.
4. Technical truth is visible (HTTP codes, URLs, attempts) without digging.

## Accessibility & Inclusion

Status must never depend on colour alone (icon + text). Touch targets ≥ 48dp.
