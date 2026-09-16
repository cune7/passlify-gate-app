# Passlify Gate

Native Android app for **gate operators**. Point it at a ticket QR code, get an admit/refuse verdict
in under a second — **including when the venue has no internet**.

Part of [Passlify](../passlify-spec/README.md); one of five side-by-side repos under `~/repo/passlify/`.

> **Status: P0 scaffold complete, never compiled.** All five screens, the scan pipeline, the
> dark Passlify theme, CameraX + ML Kit decoding and the offline roster are written. **No
> backend yet** — it runs against an in-memory demo manifest and a demo event code.
>
> `:domain` and `:api` are verified: **102 unit tests, 0 failures.** `:app` has **never been
> compiled** — see [First sync](#first-sync-read-this) before you open it.

## What it does

1. **Sign in** — Keycloak OIDC (AppAuth, PKCE), once per shift.
2. **Enter an event code** — the event's `publicId`. No browsing, no list.
3. **Set a gate label** — "Main", "VIP", "North".
4. **Scan** — camera, verdict, audio + haptic feedback, repeat.
5. **Roster** — who's arrived and who hasn't, broken down by ticket type.
6. **Close event** — wipes local data and returns to the code screen. You stay signed in.

Queued offline scans sync and reconcile in the background; conflicts are surfaced, not hidden.

Five screens and one modal. That's the whole app — see
[`GATE_APP_SPEC.md`](../passlify-spec/GATE_APP_SPEC.md) §9.8 for what's deliberately absent.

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

## The roster, and the trade it costs

The manifest carries every attendee's name and tier, so the roster works offline too. That means a
**complete guest list sits on the phone while an event is open**.

The privacy guarantee is therefore *lifetime*, not scope: encrypted at rest (SQLCipher, Keystore),
one event at a time, **deleted the moment you close the event**, and **no export path** — no CSV, no
share sheet, by design. A device lost during a live event does expose the roster; that window is the
event's duration, and it's the accepted price of the feature.

## Stack

Kotlin · Jetpack Compose · CameraX + ML Kit Barcode Scanning · Room (SQLCipher) · WorkManager ·
AppAuth-Android · Retrofit + kotlinx.serialization · Hilt · Gradle (Kotlin DSL) · **minSdk 26**.

`applicationId` = `com.passlify.gate`.

**Dark-only**, in Passlify's own palette — violet-black `#0E0B16`, brand violet `#8B6BFF`, with the
platform's existing semantic colours carrying the three verdicts (`#34C98A` allowed, `#E0A040`
provisional, `#FF6B6E` denied). The scanner runs full-screen for hours at a night door; there is no
light theme to build or test. Tokens and component specs:
[`DESIGN_SYSTEM.md`](../passlify-spec/projects/passlify-gate-app/DESIGN_SYSTEM.md).

## First sync (read this)

**`:app` has never been compiled.** It was authored on a machine with no Android SDK, no
Android Studio, and only JDK 25 (too new for AGP), so the Android module is careful,
reviewed, statically-checked code that no compiler has ever seen.

What *has* been verified: `:domain` and `:api` compile and pass 102 tests; every `R.string`
and colour reference resolves; every cross-module import exists; braces balance. What that
misses is most of what a compiler catches.

**Expect the first sync to complain.** The likeliest places, roughly in order:

| Risk | Why |
|------|-----|
| **AGP 9 DSL** in `app/build.gradle.kts` | AGP 9.4.0 is newer than the author's knowledge; block names and defaults may have moved |
| **Compose API drift** | Compose BOM 2026.09 — some symbols get relocated between releases (`LocalLifecycleOwner` already had to move once) |
| **CameraX binding** in `platform/camera/` | `bindToLifecycle` + the `ListenableFuture` bridge are unverified against 1.6.2 |
| **Hilt graph** in `di/AppModule.kt` | Binding errors only appear at KSP time |
| **Material icon names** | A handful are guessed from memory; wrong ones fail as unresolved references |

None of this is subtle — it will be a list of unresolved references and DSL errors, not
mysterious runtime behaviour. Paste the sync output back and it clears in one pass.

## Getting started

Open the project in **Android Studio** (it brings its own JDK, Gradle and SDK) and let it sync.
From the command line you need `ANDROID_HOME` pointing at an SDK with platform 36:

```bash
./gradlew :domain:test :api:test   # pure-JVM — no Android SDK needed
./gradlew :app:assembleDebug       # needs the SDK
./gradlew lint test assembleDebug
```

`:api:test` includes the **OpenAPI drift check**, which reads `../passlify-spec/openapi.json`
directly. It needs the repos side by side (the documented workspace layout); set
`PASSLIFY_OPENAPI` to override the path. It **fails** rather than skips when the contract is
missing — a drift check that quietly does nothing is worse than none, because it reports green.

The Gradle wrapper is pinned to 9.7.1 with a `distributionSha256Sum`, so a tampered or
truncated download fails loudly instead of running.

### Trying it without a backend

Nothing is wired to `passlify-core-service` yet, but the whole flow walks end to end on a
debug build:

1. **Enter event code** — tap *Use the demo code* (or type `7HQZ3K9M2XR4TB8VNW6PDJ0YAC`; try
   it lowercase, with dashes, or with `O` for zero — all of those resolve, by design).
2. **Name the door** — "Main", or any of the suggestion chips.
3. **Scan.** Point the camera at *any* QR code — a wifi code, a poster — and you get the
   genuine red **"Not a ticket"** path. The numbered debug buttons feed five demo tickets
   (valid, already-used, voided) through the real pipeline for green/amber/red.
4. **Roster** — the people icon in the status bar. Per-tier `admitted/total` chips, search
   (try `petrovic` without the diacritic), and a not-arrived filter.
5. **Close event** — the exit icon. Confirms, wipes the local data, returns to the code screen.
   You stay signed in.

Scan the same demo ticket twice and the second is refused `ALREADY_USED` with the time and
gate it first came through — the local manifest recorded the admission. That is the offline
double-entry guard, working today.

The only code that is *stubbed* is the network: `EventResolver` recognises one demo code
instead of calling `GET /events/by-code/{code}` (DEP-032). Everything else — decoding,
resolution, recording, the roster — is the real implementation.

**The demo classes are deleted, not grown.** `DemoTicketManifest` and `DemoEventResolver` sit
behind the same `TicketManifest` / `ScanRecorder` / `EventResolver` interfaces the real
implementations will use, so P0c and P2 each swap one Hilt binding and change nothing above it.

## Module layout

```
:domain   pure Kotlin/JVM. Verdict rules, token decoding, scan admission, the scan
          pipeline, event-code parsing, the roster.
          NO android.* imports — that is what keeps it testable in milliseconds.
:api      pure Kotlin/JVM. Wire DTOs + mappers, and the contract drift check.
:app      Compose UI, CameraX + ML Kit, Hilt, session state, platform services.
```

Two of the three modules are pure JVM, which is deliberate: **all 102 tests run without an
emulator**, in seconds.

### Keeping up with the backend contract

The web repos regenerate a typed client from `openapi.json` and fail CI on any diff (DEP-002).
Kotlin has no clean equivalent, so `:api` keeps hand-written DTOs and `OpenApiContractTest`
reads the contract and fails when they disagree **in either direction** — a field we invented,
a field we're silently dropping, or an enum value the backend added that we don't handle.

That last case is the one that matters: `DEP-029` is specified to add a `ScanResult` value and
`DEP-030` adds fields to `TicketInfo`. This turns both from a silent runtime surprise into a
build failure. Both directions are exercised — the check was verified by deliberately breaking
it before being trusted.

The rule that matters: **everything that decides whether a person gets through a door lives in
`:domain`**, where it is unit-tested on the JVM. If you reach for an emulator to test a rule,
the rule is in the wrong module.

## Documentation

| What | Where |
|------|-------|
| **The specification** | [`../passlify-spec/GATE_APP_SPEC.md`](../passlify-spec/GATE_APP_SPEC.md) |
| Endpoint contracts | [`../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md`](../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md) |
| Why a fifth repo | [ADR-0010](../passlify-spec/decisions/adr/0010-native-android-gate-app.md) |
| Architecture, rules, state | [`../passlify-spec/projects/passlify-gate-app/`](../passlify-spec/projects/passlify-gate-app/) |
| Design system (dark theme, Compose) | [`DESIGN_SYSTEM.md`](../passlify-spec/projects/passlify-gate-app/DESIGN_SYSTEM.md) |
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

The app needs nine things from `passlify-core-service`, all specified and filed as
`DEP-024`…`DEP-032`. Five are v1 blockers, in this order:

| DEP | What | Status |
|-----|------|--------|
| **DEP-024** | Event-scoped `SCAN` authz on `/scan` (**a live security defect** — over- *and* under-grants today) | proposed |
| **DEP-031** | Keycloak `passlify-gate` native client (realm JSON only) | proposed |
| **DEP-032** | `GET /events/by-code/{code}` — resolve an event by its `publicId` | proposed |
| **DEP-026** | `GET /events/{id}/scan-manifest` — offline manifest **+ the roster** | proposed |
| **DEP-027** | `POST /scan/batch` | proposed |
| DEP-030 | `firstGate` on `ALREADY_USED` | proposed |
| DEP-028 | `GET /events/{id}/scans` | proposed |
| DEP-025 | `GET /me/scannable-events` — *optional*, superseded by DEP-032 | proposed |
| DEP-029 | Un-check-in / re-admit | proposed |
