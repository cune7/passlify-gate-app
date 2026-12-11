# Passlify Gate

Native Android app for **gate operators**. Point it at a ticket QR code, get an admit/refuse verdict
in under a second — **including when the venue has no internet**.

Part of [Passlify](../passlify-spec/README.md); one of five side-by-side repos under `~/repo/passlify/`.

> **Status: GATE-T1 scaffold, built and running on an emulator.** All screens, the scan
> pipeline, the Orchid-on-navy Passlify theme, CameraX + ML Kit decoding, the offline roster, the
> scan log and the sync/conflict view are in. **No backend yet** — it runs against an in-memory
> demo night (`demo/`). Built ≠ verified against `passlify-core-service`: nothing here has talked
> to a real server.
>
> `./gradlew lint test assembleDebug` is green: **119 unit tests** (112 domain/api, 6 demo-data,
> 1 translation check).
>
> **Languages:** English and Serbian (Latin script), with Serbian the default on Serbian devices. On
> Android 13+ the language can be set per app (Settings → Apps → Passlify Gate → Language), or
> `adb shell cmd locale set-app-locales com.passlify.gate.debug --locales sr`. The translation
> lives in both `values-sr/` and `values-b+sr+Latn/` (Android reads bare `sr` as Cyrillic), and
> `SerbianResourcesTest` keeps the two identical.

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

## Building

**`:app` compiles and runs** (first built 2026-12-10, on an arm64 Mac with no Android Studio).
It has been run on an emulator against the in-memory demo — **not** against a running backend.

What the first sync needed: drop the `kotlin-android` plugin (AGP 9 has built-in Kotlin),
foojay-resolver 1.0.0 (0.8 breaks on Gradle 9), and compileSdk **37.2** (AndroidX core 1.19 /
Compose 1.12 require 37+).

### Toolchain without Android Studio

```bash
# SDK lives in ~/Library/Android/sdk (cmdline-tools in cmdline-tools/latest)
export ANDROID_HOME=~/Library/Android/sdk
$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager \
  "platform-tools" "platforms;android-37.2" "build-tools;37.0.0" \
  "emulator" "system-images;android-36;google_apis;arm64-v8a"
```

Gradle runs on whatever JDK is on `PATH` (JDK 25 works); the `jvmToolchain(17)` compile JDK is
provisioned by foojay. `local.properties` (gitignored) needs `sdk.dir=…/Library/Android/sdk`.

### Running it on the emulator

```bash
$ANDROID_HOME/emulator/emulator -avd Passlify_Gate &        # Pixel 8, API 36, arm64
./gradlew :app:installDebug
$ANDROID_HOME/platform-tools/adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity
```

From the command line:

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

Nothing is wired to `passlify-core-service` yet, but a debug build walks the whole flow against a
believable night at the door: **Neon noć — Mira Vale live**, Hala Ciklon, 1,500 capacity, 1,284
already in across Early bird / Regular / VIP / Afterparty, three gates, Serbian names, and a scan
log on this phone that hits every verdict and deny reason. The phone is **offline** with seven
admissions queued; flip it online from the scanner's **Demo** panel and they sync — one comes back
as a conflict, because Glavni ulaz B let the same person in a minute earlier.

1. **Sign in** — the demo signs in as a fixed operator.
2. **Enter event code** — *Use the demo event code* (`01M8Y4XFQ9B1QT9HCZ0YJJF9MY`; lowercase,
   dashes and `O`-for-zero all resolve, by design).
3. **Name the door** — one tap on a registered gate.
4. **Scan** — any real QR code gives the genuine red **Not a ticket**. The **Demo** panel feeds
   valid / VIP / already-used / refunded / wrong-event / not-valid-yet / unknown / forged tickets
   through the real pipeline, online or offline.
5. **Roster** (people icon) — all / in / not in, per tier, diacritic-blind search (`petrovic`).
6. **Activity** (clock icon) — this phone's scans, the sync queue, and conflicts.
7. **Close event** (exit icon) — blocked while scans are unsynced; otherwise wipes and returns to
   the code screen. You stay signed in.

The launch hook in `demo/DemoDirector.kt` jumps straight to any screen or verdict (that is how the
screenshots are taken):

```bash
adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity \
  --es demo_screen scanner --es demo_verdict used --ez demo_online false
# demo_screen:  signin code setup scanner roster activity sync close
# demo_verdict: allowed provisional used void wrong_event forged unknown not_yet not_a_ticket cant_verify failed
# demo_roster:  all in out   demo_tier: "Early bird" | Regular | VIP | Afterparty   demo_panel: true
```

**Everything under `demo/` is deleted, not grown.** Each demo class sits behind the interface the
real implementation uses (`TicketManifest`/`ScanRecorder`, `ScanJournal`/`SyncEngine`,
`ScanServer`, `EventResolver`, `Authenticator`, `Connectivity`), bound in `di/AppModule.kt`, and
release builds get `DemoControls.None`. Decoding, admission control, local resolution, the
record-before-green ordering, the online-wins fallback and the roster are the real code.

## Module layout

```
:domain   pure Kotlin/JVM. Verdict rules, token decoding, scan admission, the scan
          pipeline, event-code parsing, the roster.
          NO android.* imports — that is what keeps it testable in milliseconds.
:api      pure Kotlin/JVM. Wire DTOs + mappers, and the contract drift check.
:app      Compose UI, CameraX + ML Kit, Hilt, session state, platform services.
```

Two of the three modules are pure JVM, which is deliberate: **all 112 domain/api tests run without an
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
