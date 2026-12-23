# Passlify Gate

Native Android app for **gate operators**. Point it at a ticket QR code, get an admit/refuse verdict
in under a second — **including when the venue has no internet**.

Part of [Passlify](../passlify-spec/README.md); one of five side-by-side repos under `~/repo/passlify/`.

> **Status (0.5.0, versionCode 5; checked 2026-12-12): wired to the real backend, gate codes included.**
> No sign-in: the app opens with a **gate code** (one code = one phone). Redeem, manifest + delta,
> online scan, offline queue, batch sync, history, revoke → access lost, and close were all
> **verified end to end against the local backend** (emulator → `:8081`). Not yet done: a pass on a
> real phone with a real camera, and a production release (production is not deployed and the real release keystore does not exist yet).
>
> `./gradlew lint test assembleDebug` is green: **371 JVM unit tests** (`:domain` 135 · `:api` 85,
> including the OpenAPI drift check and a MockWebServer client test · `:app` 151), plus **17
> instrumented tests** (`./gradlew :app:connectedDebugAndroidTest`, emulator: SQLCipher storage,
> DAOs, the Room migration, the queue across process death). Live state:
> [`CURRENT_STATE.md`](../passlify-spec/projects/passlify-gate-app/CURRENT_STATE.md).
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

The privacy guarantee is therefore *lifetime*, not scope: encrypted at rest (Room on **SQLCipher**,
a per-event database key wrapped by an Android Keystore AES-GCM key), a device screen lock required,
one event at a time, **deleted the moment you close the event**, and **no export path** — no CSV, no
share sheet, by design. A device lost during a live event does expose the roster; that window is the
event's duration, and it's the accepted price of the feature.

## Stack

Kotlin 2.4 · AGP 9.4 · Jetpack Compose (BOM 2026.09) · CameraX 1.6 + ML Kit Barcode Scanning 17.3
(bundled model) · OkHttp 5 + kotlinx.serialization · Room 2.8 on SQLCipher 4.21 · Android Keystore ·
Hilt · Gradle 9.7 (Kotlin DSL, version catalog `gradle/libs.versions.toml`) · **minSdk 26,
targetSdk 36, compileSdk 37.2**. WorkManager 2.12 uploads the offline queue in the background;
Sentry (`sentry-android-core`, crash reports only) is compiled in but dormant unless a release is
built with a DSN. No AppAuth, no Keycloak login — the device token from a redeemed gate code is the
only credential.

`applicationId` = `com.passlify.gate`.

**Dark-only**, in Passlify's "Orchid on navy" palette — navy `#07142E` ground, orchid `#D978EC`
primary, with the platform's semantic colours carrying the three verdicts (`#34C98A` allowed,
`#E6A812` provisional, `#FF6B6B` denied). The scanner runs full-screen for hours at a night door; there is no
light theme to build or test. Tokens and component specs:
[`DESIGN_SYSTEM.md`](../passlify-spec/projects/passlify-gate-app/DESIGN_SYSTEM.md).

## Building

**`:app` compiles and runs** (first built 2026-12-10, on an arm64 Mac with no Android Studio), on an
emulator against both the in-memory demo and the local backend.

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
./gradlew lint test assembleDebug  # the full local gate (all three modules' unit tests)
./gradlew :app:connectedDebugAndroidTest   # instrumented (SQLCipher/Keystore), emulator running
./gradlew :app:createDebugUnitTestCoverageReport   # JaCoCo for :app; :domain/:api via jacocoTestReport
```

CI (`.github/workflows/ci.yml`, push to `main` / PRs) runs wrapper validation, `:domain:test
:api:test`, `:app:test` (the `:app` JVM tests), `:app:lintDebug` and `:app:assembleDebug`. Without the
`SPEC_REPO` variable + `SPEC_REPO_TOKEN` secret it skips `:api:test` (the drift check) with a warning
annotation. The **instrumented tests** run in a separate `instrumented` job on an API 34 emulator
(`reactivecircus/android-emulator-runner`): weekly, and on demand (Actions → CI → Run workflow →
tick "instrumented"). Not on every push: an emulator boot costs ~10 minutes and is the flakiest part
of Android CI, while the JVM suite covers the same logic against in-memory fakes.

`:api:test` includes the **OpenAPI drift check**, which reads `../passlify-spec/openapi.json`
directly. It needs the repos side by side (the documented workspace layout); set
`PASSLIFY_OPENAPI` to override the path. It **fails** rather than skips when the contract is
missing — a drift check that quietly does nothing is worse than none, because it reports green.

The Gradle wrapper is pinned to 9.7.1 with a `distributionSha256Sum`, so a tampered or
truncated download fails loudly instead of running.

## Which server

| Build | Server | Cleartext HTTP |
|-------|--------|----------------|
| release | `-PgateApiUrl`, default `https://api.passlify.com` (core's `API_HOST`); fixed in the APK, not editable. The build refuses anything but an `https://host[:port]` origin | **never** (`src/main/res/xml/network_security_config.xml`) |
| debug | `http://10.0.2.2:8081` (the host, from the emulator); editable | allowed (`src/debug/res/xml/network_security_config.xml`) |

Debug builds have a hidden **Server** setting: **long-press the Passlify logo** on the code screen
(the chip top-right always shows where the build points). It holds the URL, a **Live / Demo**
backend switch (restarts the app), and **Open with a JWT** — a debug fallback for testing with an
organizer account instead of a gate code. None of it exists in a release build.
It is not just switched off there: the demo backend, the JWT path, the `adb` launch-hook extras
(`demo_*`, `scan_raw`, `gate_code`, `debug_jwt`) and the Server settings live in `app/src/debug/`,
and `app/src/release/` binds every seam straight to the live backend — the classes and strings are
not in a release APK at all (checked by searching the release dex, SEC-G-04).

## Release signing

`assembleRelease` signs only when a keystore is configured; otherwise it builds an unsigned APK.
Nothing secret is in this repo. **The real release keystore does not exist yet — creating and
backing it up is an owner task before the first release.** Signing reads four values
(`GATE_KEYSTORE_FILE`, `GATE_KEYSTORE_PASSWORD`, `GATE_KEY_ALIAS`, `GATE_KEY_PASSWORD`) from
`~/.gradle/gradle.properties` (never the repo's `gradle.properties`) or the environment. What each
one means, with the other build properties (`gateApiUrl`, `gateServerUrl`, `gateCodeHosts`,
`gateApiPins`, `gateApiPinsExpire`, `gateSentryDsn`, `gateSentryEnvironment`), is in the canonical
reference:
[`ENVIRONMENT_VARIABLES.md` §9](../passlify-spec/architecture/ENVIRONMENT_VARIABLES.md#9-gate-app-passlify-gate-app-gradle-properties-at-build-time).

Create the upload/signing key **once**, outside any repo:

```bash
mkdir -p ~/passlify-keys && cd ~/passlify-keys
keytool -genkeypair -v -keystore passlify-gate-release.jks -alias passlify-gate \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Passlify Gate, O=Passlify, C=RS"
chmod 600 passlify-gate-release.jks
```

> ⚠️ **Back it up now, in two places** (e.g. a password manager attachment and an offline encrypted
> drive), together with both passwords. If this key is lost, an installed app can **never** be
> updated in place again: every door phone would have to uninstall (losing any open event) and
> install a differently-signed app. With Play App Signing the Play key is Google's and this one is
> only the upload key — still back it up. Never commit a `.jks`/`.keystore` (`.gitignore` blocks
> them) and never paste the passwords into a shared chat.

```bash
export GATE_KEYSTORE_FILE=~/passlify-keys/passlify-gate-release.jks GATE_KEY_ALIAS=passlify-gate
read -s GATE_KEYSTORE_PASSWORD && export GATE_KEYSTORE_PASSWORD
./gradlew :app:assembleRelease
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## Hardening notes (security review 2026-12-11)

- **Certificate pinning** (`api/…/ApiPinning.kt`). Release builds pin the API host to the **root**
  CAs production certificates can come from — ISRG Root X1/X2 and the Gen Y roots YE/YR (Let's Encrypt, Caddy's default) and
  USERTrust RSA/ECC (ZeroSSL, Caddy's fallback) — not to leaf or intermediate keys, which rotate on
  every renewal and on Let's Encrypt's own schedule. Pins switch themselves **off** after
  `API_PINS_EXPIRE` (default `2027-12-31`), so an app nobody updated degrades to ordinary
  system-CA TLS rather than locking the door out. Move the date forward with each release;
  override with `-PgateApiPins=sha256/…,sha256/…` and `-PgateApiPinsExpire=YYYY-MM-DD`; if
  production ever moves to another CA, add its root **one release before** switching.
- **No telemetry to Google.** ML Kit (bundled model) ships Google's `datatransport` uploader; the
  manifest removes its CCT backend registration, so usage batches are discarded on the device, and
  sets the Firebase collection flags off. Re-check the merged release manifest on every ML Kit bump.
- **Screenshots** are blocked (`FLAG_SECURE`, no Recents thumbnail) everywhere except the debug
  build's demo night.
- **Screen lock required.** No event opens, or stays on screen, without a device screen lock.
- **7-day backstop purge.** An event never closed is wiped a week after its gate window, its end
  and its last use.
- **Gate-code QR hosts.** The code screen's camera accepts `https://passlify.com/gate/<code>`,
  `www.passlify.com`, hosts added with `-PgateCodeHosts=a.example,b.example`, and the bare code.
- **Lost database key.** If the Keystore can no longer unwrap the event database's key (or the key
  does not open the file), the app deletes the unreadable database and starts clean rather than crash
  at the door. Anything in it, including unsynced scans, is gone; the phone needs a new gate code
  (`storage/GateStorage.kt`, covered by an instrumented test).
- **Certificate pins follow the API host.** The pins are the root CAs Caddy gets production
  certificates from (Let's Encrypt, ZeroSSL), applied to whatever host `-PgateApiUrl` names; a host
  served from another CA needs `-PgateApiPins` too.
- **Logs carry no ticket or attendee data** — only counts, versions and error classes. No analytics
  SDK.
- **Crash reporting is off unless built in.** A release built with `-PgateSentryDsn=…` reports crashes
  and ANRs to Sentry; without it (and in every debug build) the SDK never starts (auto-init is off in
  the manifest). No default PII, no breadcrumbs, no screenshots or view hierarchy (the roster and the
  camera are on screen), no traces or sessions; `platform/crash/CrashScrubber.kt` applies the same
  rules as core and the UIs and drops any exception text that still looks like data, because names
  cannot be matched by a pattern (OBSERVABILITY.md §2).
- **Background sync.** Offline admits are uploaded by a WorkManager job as soon as the phone has a
  network, also when the app is backgrounded or was killed (`platform/work/ScanSyncWorker.kt`). The
  job carries no data: it asks the app's sync engine for one pass over the SQLCipher queue with the
  same token and the same pinned client, and retries with backoff (30 s, exponential) while anything
  is still queued.

All build properties (`-PgateApiUrl`, `-PgateServerUrl`, `-PgateApiPins`, `-PgateApiPinsExpire`,
`-PgateCodeHosts`, `-PgateSentryDsn`, `-PgateSentryEnvironment`):
[`ENVIRONMENT_VARIABLES.md` §9](../passlify-spec/architecture/ENVIRONMENT_VARIABLES.md#9-gate-app-passlify-gate-app-gradle-properties-at-build-time).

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
   - Generate a gate code in admin (event → Check-in → Gate codes), or as an organizer via
     `POST /api/v1/events/{id}/gate-codes {"labels":["Ulaz A"]}` (the plaintext is in the response,
     once). Type it, or tap **Scan the code's QR** and point at it.
   - *Debug fallback, no code:* an organizer's Keycloak access token (valid 1 h) and the event's code
     (its `publicId`). Pasting a JWT on a phone is painful, so push it over USB:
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
| Gate codes — redeem / close / device token | `POST /gate/redeem`, `POST /gate/close`, `X-Passlify-Gate-Token` | live (CORE-GATE-02) · **verified** |
| Offline manifest + roster (DEP-026) | `GET /events/{id}/scan-manifest[?since]` | live · **verified** |
| Online verdict | `POST /scan` | live · **verified** |
| Batch sync (DEP-027) | `POST /scan/batch` | live · **verified** |
| Scan history (DEP-028) | `GET /events/{id}/scans` | live · **verified** |
| First gate on `ALREADY_USED` (DEP-030) | `TicketInfo.firstUsedGate` | live |
| Resolve by code (DEP-032) | `GET /events/by-code/{code}` | live · used only by the debug JWT path |
| Keycloak native client (DEP-031) | — | **superseded** by gate codes |
| Un-check-in (DEP-029) | — | proposed, needs `Q-020` |

The five device endpoints accept the gate token (and still a Keycloak JWT, which the debug fallback uses). Detail: [`GATE_APP_INTEGRATION.md`](../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md).
