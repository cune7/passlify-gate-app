# Passlify Gate

Native Android app for **gate operators**. Point it at a ticket QR code, get an admit/refuse verdict
in under a second — **including when the venue has no internet**.

Part of [Passlify](../passlify-spec/README.md); one of five side-by-side repos under `~/repo/passlify/`.

> **Status: specified, not scaffolded.** The specification is complete and Spec Kit is initialized.
> There is no application code yet.

## What it does

1. **Sign in** — Keycloak OIDC (AppAuth, PKCE), once per shift.
2. **Pick an event + gate** — only events you actually have permission to scan.
3. **Download for offline** — a salted-hash manifest of that event's tickets.
4. **Scan** — camera, verdict, audio + haptic feedback, repeat.
5. **Sync** — queued offline scans upload and reconcile; conflicts are surfaced, not hidden.

## How offline works

The QR token's payload is readable client-side (`{tid, ev, sn}`), but its HMAC signature is not
verifiable without the server secret — which is **never** shipped to a device.

Instead the app downloads a manifest of `SHA-256(ticketId ‖ eventSalt)` hashes. It can test
membership but cannot enumerate tickets, so a lost phone leaks nothing forgeable. **The manifest is
the database lookup** the signature was protecting, so offline validation is as strong as online for
authenticity.

What it cannot do offline is know that another phone just admitted the same ticket. Two partitioned
devices will both admit. That window is bounded by the outage, resolved first-`scannedAt`-wins on
sync, and **surfaced as conflicts** to the operator and the organizer. We don't pretend otherwise —
the real fix is a venue-local server, which is on the roadmap, not in v1.

Full reasoning: [`GATE_APP_SPEC.md`](../passlify-spec/GATE_APP_SPEC.md) §5 and §7.

## Stack

Kotlin · Jetpack Compose · CameraX + ML Kit Barcode Scanning · Room (SQLCipher) · WorkManager ·
AppAuth-Android · Retrofit + kotlinx.serialization · Hilt · Gradle (Kotlin DSL) · **minSdk 26**.

`applicationId` = `com.passlify.gate`.

## Documentation

| What | Where |
|------|-------|
| **The specification** | [`../passlify-spec/GATE_APP_SPEC.md`](../passlify-spec/GATE_APP_SPEC.md) |
| Endpoint contracts | [`../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md`](../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md) |
| Why a fifth repo | [ADR-0010](../passlify-spec/decisions/adr/0010-native-android-gate-app.md) |
| Architecture, rules, state | [`../passlify-spec/projects/passlify-gate-app/`](../passlify-spec/projects/passlify-gate-app/) |
| Repo non-negotiables | [`.specify/memory/constitution.md`](.specify/memory/constitution.md) |
| Agent session prompt | [`../passlify-spec/workflows/session-prompts/PASSLIFY_GATE_APP_SESSION.md`](../passlify-spec/workflows/session-prompts/PASSLIFY_GATE_APP_SESSION.md) |

## Development

This repo uses **[GitHub Spec Kit](https://github.com/github/spec-kit)** for its feature loop:

```
/speckit-specify    describe a feature
/speckit-plan       turn it into an implementation plan
/speckit-tasks      break the plan into tasks
/speckit-implement  execute
```

`passlify-spec` remains the source of truth for the cross-repo API contract and coordination; Spec
Kit artifacts cover this app's internals and link to the contract rather than restating it.

## Backend dependencies

The app needs eight things from `passlify-core-service`, all specified and filed as
`DEP-024`…`DEP-031`. Four are v1 blockers:

| DEP | What | Status |
|-----|------|--------|
| **DEP-024** | Event-scoped `SCAN` authz on `/scan` (**a live security defect** — over- *and* under-grants today) | proposed |
| **DEP-025** | `GET /me/scannable-events` | proposed |
| **DEP-026** | `GET /events/{id}/scan-manifest` | proposed |
| **DEP-027** | `POST /scan/batch` | proposed |
| DEP-028 | `GET /events/{id}/scans` | proposed |
| DEP-029 | Un-check-in / re-admit | proposed |
| DEP-030 | `firstGate` on `ALREADY_USED` | proposed |
| DEP-031 | Keycloak `passlify-gate` native client (realm JSON only) | proposed |
