# Passlify Gate

Native Android app for **gate operators**. Point it at a ticket QR code, get an admit/refuse verdict
in under a second — **including when the venue has no internet**.

Part of [Passlify](../passlify-spec/README.md); one of five side-by-side repos under `~/repo/passlify/`.

> **Status: wired to the real backend (2026-12-11).** No sign-in: the app opens with a **gate
> code** (one code = one phone). Manifest download + delta, online scan, offline queue, batch sync
> and scan history run against `passlify-core-service` and were **verified end to end against the
> local backend** (emulator → `:8081`) on a throwaway event. **Not verified yet:** the gate-code
> endpoints themselves (`POST /gate/redeem`, `POST /gate/close`, the `X-Passlify-Gate-Token`
> header) — they are agreed but not built on the backend; the app is built against the contract and
> debug builds bridge the gap with a pasted organizer JWT (see *Test on a real phone*).
>
> `./gradlew lint test assembleDebug` is green: **~175 unit tests** across `:domain`, `:api`
> (including the OpenAPI drift check and a MockWebServer client test) and `:app`.
>
> **Languages:** English and Serbian (Latin script), with Serbian the default on Serbian devices. On
> Android 13+ the language can be set per app (Settings → Apps → Passlify Gate → Language), or
> `adb shell cmd locale set-app-locales com.passlify.gate.debug --locales sr`. The translation
> lives in both `values-sr/` and `values-b+sr+Latn/` (Android reads bare `sr` as Cyrillic), and
> `SerbianResourcesTest` keeps the two identical.

## What it does

1. **Enter a gate code** — typed (`XXXX-XXXX-XXXX-XXXX`; case, dashes, spaces, `O`/`0` and `I`/`L`/`1`
   are all forgiven) or scanned from its QR (`https://passlify.com/gate/…` or the bare code). The
   organizer generates codes in admin; **the first phone to redeem a code is bound to it for good**.
2. **Confirm the event and the door** — name, date, venue; the door defaults to the code's label.
   The guest list (manifest) downloads here, but scanning can start before it finishes.
3. **Scan** — camera, verdict, audio + haptic feedback, repeat.
4. **Roster** — who's arrived and who hasn't, broken down by ticket type.
5. **Close event** — `POST /gate/close`, wipes everything local, and returns to the code screen. The
   code is spent; the next shift needs a new one.

If the organizer **revokes** the code or the gate window **closes**, the app blocks scanning and
shows the scans that never reached the server, by name, so they can be handed over.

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

The privacy guarantee is therefore *lifetime*, not scope: encrypted at rest (AES-256-GCM with a
Keystore key today; Room + SQLCipher is the target),
one event at a time, **deleted the moment you close the event**, and **no export path** — no CSV, no
share sheet, by design. A device lost during a live event does expose the roster; that window is the
event's duration, and it's the accepted price of the feature.

## Stack

Kotlin · Jetpack Compose · CameraX + ML Kit Barcode Scanning · OkHttp + kotlinx.serialization ·
Android Keystore (AES-GCM encrypted files) · Hilt · Gradle (Kotlin DSL) · **minSdk 26**. No AppAuth,
no Keycloak login — the device token from a redeemed gate code is the only credential.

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

## Which server

| Build | Server | Cleartext HTTP |
|-------|--------|----------------|
| release | `https://api.passlify.com` (placeholder — production isn't deployed yet); not editable | **never** (`src/main/res/xml/network_security_config.xml`) |
| debug | `http://10.0.2.2:8081` (the host, from the emulator); editable | allowed (`src/debug/res/xml/network_security_config.xml`) |

Debug builds have a hidden **Server** setting: **long-press the Passlify logo** on the code screen
(the chip top-right always shows where the build points). It holds the URL, a **Live / Demo**
backend switch (restarts the app), and **Open with a JWT** — the stand-in until the backend ships
`/gate/redeem`. None of it exists in a release build.

### Test on a real phone

1. Put the phone and the laptop running the backend on the **same Wi-Fi**. Find the laptop's
   address: `ipconfig getifaddr en0` (e.g. `192.168.1.23`). From the phone's browser,
   `http://192.168.1.23:8081/api/v1/public/events` should return JSON — if not, allow incoming
   connections for Java in macOS *System Settings → Network → Firewall*.
2. Enable **Developer options → USB debugging** on the phone, plug it in, and install:
   `./gradlew :app:installDebug` (or `adb install -r app/build/outputs/apk/debug/app-debug.apk`).
3. Open **Passlify Gate (debug)**, long-press the logo → **Server URL** `http://192.168.1.23:8081`
   → **Save**. The chip top-right now shows that address.
4. **Open an event.**
   - *Once the backend has gate codes:* generate one in admin (event → Check-in → Gate codes), then
     type it or tap **Scan the code's QR** and point at it.
   - *Until then:* use an organizer's Keycloak access token (valid 1 h) and the event's code
     (its `publicId`, shown in admin). Pasting a JWT on a phone is painful, so push it over USB:
     ```bash
     TOKEN=$(curl -s http://localhost:8180/realms/passlify/protocol/openid-connect/token \
       -d grant_type=password -d client_id=passlify-client \
       --data-urlencode username=organizer1@passlify.rs --data-urlencode password=<password> \
       | python3 -c 'import sys,json; print(json.load(sys.stdin)["access_token"])')
     adb shell "am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity \
       --es debug_jwt '$TOKEN' --es event_code <publicId>"
     ```
5. Pick the door, **Start scanning**, and point the camera at a real ticket QR (the PDF or email
   from the storefront, on a laptop screen or printed). Green = server-confirmed.
6. **Offline:** switch on airplane mode and scan another ticket — amber *Provisional*, queued.
   Kill the app and reopen it: the queue is still there. Switch airplane mode off; within a few
   seconds the queue syncs on its own (Activity → Sync), and Activity → Server shows what the
   backend recorded.
7. **Close event** (exit icon) wipes the phone's copy of the guest list and the scan log.

On the emulator, there's no ticket to point the camera at — feed a real QR token instead:
`adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity --es scan_raw '<qrToken>'`,
or open the scanner's **Debug** panel and paste it.

### Trying it without a backend

Server settings → **Demo**. The demo night is **Neon noć — Mira Vale live**, Hala Ciklon, 1,500
capacity, 1,284 already in across Early bird / Regular / VIP / Afterparty, three gates, Serbian
names, and a scan log on this phone that hits every verdict and deny reason. The phone is
**offline** with seven admissions queued; flip it online from the scanner's **Demo** panel and they
sync — one comes back as a conflict, because Glavni ulaz B let the same person in a minute earlier.

The demo gate code is `NE0N-2026-GATE-0001`. Codes ending `-0409` `-0410` `-0411` `-0412` `-0413`
`-0429` `-0000` answer with each redeem error in the contract (already used, revoked, gate closed,
not open yet, event not active, rate limited, offline); anything else is *code not recognised*.

The launch hook in `demo/DemoDirector.kt` jumps straight to any screen or verdict (that is how the
screenshots are taken):

```bash
adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity \
  --es demo_screen scanner --es demo_verdict used --ez demo_online false
# demo_screen:  code setup scanner roster activity sync server close lost
# demo_code + demo_submit (code screen) · demo_lost: revoked closed invalid
# demo_verdict: allowed provisional used void wrong_event forged unknown not_yet not_a_ticket cant_verify failed
# demo_roster:  all in out   demo_tier: "Early bird" | Regular | VIP | Afterparty   demo_panel: true
```

Each seam — `TicketManifest`/`ManifestSync`, `ScanRecorder`/`ScanJournal`/`SyncEngine`,
`ScanServer`, `ScanHistory`, `GateAccess`, `Connectivity` — has a `live/` and a `demo/`
implementation, chosen in `di/AppModule.kt`. Release builds are always live and get
`DemoControls.None`. Decoding, admission control, local resolution, the record-before-green
ordering, the online-wins fallback and the roster are the same code in both.

## Module layout

```
:domain   pure Kotlin/JVM. Verdict rules, token decoding, scan admission, the scan
          pipeline, gate-code parsing, the manifest hash, the roster.
          NO android.* imports — that is what keeps it testable in milliseconds.
:api      pure Kotlin/JVM. Wire DTOs, mappers, problem-code → error mapping, the OkHttp
          client (tested against MockWebServer), and the contract drift check.
:app      Compose UI, CameraX + ML Kit, Hilt, session state, platform services.
```

Two of the three modules are pure JVM, which is deliberate: **the domain and API tests — including
the HTTP client — run without an emulator**, in seconds.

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

| What | Endpoint | Status |
|------|----------|--------|
| Gate codes — redeem / close / device token | `POST /gate/redeem`, `POST /gate/close`, `X-Passlify-Gate-Token` | **agreed, not built** — the app is built to the contract; the drift test skips (visibly) until the path is published |
| Offline manifest + roster (DEP-026) | `GET /events/{id}/scan-manifest[?since]` | live · **verified** |
| Online verdict | `POST /scan` | live · **verified** |
| Batch sync (DEP-027) | `POST /scan/batch` | live · **verified** |
| Scan history (DEP-028) | `GET /events/{id}/scans` | live · **verified** |
| First gate on `ALREADY_USED` (DEP-030) | `TicketInfo.firstUsedGate` | live |
| Resolve by code (DEP-032) | `GET /events/by-code/{code}` | live · used only by the debug JWT path |
| Keycloak native client (DEP-031) | — | **superseded** by gate codes |
| Un-check-in (DEP-029) | — | proposed |

Today those endpoints authenticate with a Keycloak JWT; they accept the gate token once the backend
lands it. Detail: [`GATE_APP_INTEGRATION.md`](../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md).
