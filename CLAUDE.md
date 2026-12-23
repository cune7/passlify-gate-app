# passlify-gate-app — agent guide

Kotlin + Jetpack Compose — **Passlify Gate**, the native Android app that gate operators point at a
ticket QR code to get an admit/refuse verdict, **including with no internet**. CameraX + ML Kit,
OkHttp, Room on SQLCipher (per-event key wrapped by the Android Keystore). **No login** — a redeemed gate code is the only credential.
Talks only to `passlify-core-service`. One of five side-by-side repos under
`~/repo/passlify/`.

> **Status (2026-12-11): wired to the real backend, gate codes included** — redeem, manifest,
> scan, sync, history, revoke and close verified end to end against the local backend. See
> `../passlify-spec/projects/passlify-gate-app/CURRENT_STATE.md`.

## Identity & write scope
You are the **passlify-gate-app** agent. **Default write scope:** this repo + this project's
`passlify-spec` docs (`../passlify-spec/projects/passlify-gate-app/` + the coordination rows you must
update). You may **read** `../passlify-core-service` (scan semantics) and `../passlify-admin-ui`
(the browser gate's tuned behaviour), but **do not modify them without explicit user approval**.
Never touch the retired `passlify-service` / `passlify-ui`. One commit never spans two repos.

**Branching — never commit to `main`.** Every change follows
`../passlify-spec/coordination/CHANGE_PROCESS.md` (owner decision 2026-12-21; it replaces the old
"commit straight to `main`" rule): spec in `passlify-spec` → Spec Kit full cycle here → a feature
branch (`feat/…`, `fix/…`, `chore/…`) → `/wiser-code-review:review` PASS → CI green → pull request
from `.github/pull_request_template.md`. **The owner merges** — never merge, never push to `main`.

## Read before you work (minimal startup set — do NOT read the whole spec repo)
- **`../passlify-spec/GATE_APP_SPEC.md` — the specification. Read it fully before writing code.**
- `../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md` — endpoint contracts (DEP-024…030, DEP-032;
  **gate access codes = DEP-033**, which superseded the Keycloak client DEP-031)
- `.specify/memory/constitution.md` — this repo's non-negotiables
- `../passlify-spec/shared/CROSS_PROJECT_RULES.md`, `NAMING_CONVENTIONS.md`, `API_CONVENTIONS.md`, `SECURITY_RULES.md`
- `../passlify-spec/coordination/HANDOFF_LOG.md` (shared inbox — read first), `INTEGRATION_STATUS.md`,
  `CROSS_PROJECT_DEPENDENCIES.md`, `BREAKING_CHANGES.md`
- `../passlify-spec/projects/passlify-gate-app/` → `CLAUDE.md`, `PROJECT_OVERVIEW.md`,
  `ARCHITECTURE.md`, `CURRENT_STATE.md`, `ACTIVE_WORK.md`, `CHANGELOG.md`, `CODING_RULES.md`,
  `TESTING_RULES.md`, `DEPENDENCIES.md`, `KNOWN_GAPS.md`
- Then `../passlify-spec/domains/scanning/README.md` and `DOMAIN.md` §4.6–4.7.

Full session prompt: `../passlify-spec/workflows/session-prompts/PASSLIFY_GATE_APP_SESSION.md`.

## Spec Kit
This repo runs GitHub Spec Kit, the full cycle for every change: `/speckit-specify` →
`/speckit-clarify` → `/speckit-plan` → `/speckit-tasks` → `/speckit-analyze` → `/speckit-implement`. **Scope split is strict** — `passlify-spec` owns the cross-repo contract, the
`DEP-###` items and the coordination docs; Spec Kit artifacts under `specs/` cover this app's
internals only and **link** to the contract rather than restating it. A Spec Kit spec that duplicates
`GATE_APP_SPEC.md` is a bug: delete the duplication and link.

## Contract
Never edit `../passlify-spec/openapi.json` (backend-generated) or any domain spec. If the backend
must change, record a `DEP-###` in `CROSS_PROJECT_DEPENDENCIES.md`, append a `HANDOFF_LOG.md` line,
and ask — never reach into another repo.

There is no typed-client generator here (unlike the web repos' `pnpm gen:api`). Instead `:api` keeps
hand-written DTOs and `OpenApiContractTest` reads `../passlify-spec/openapi.json` and fails on drift in
either direction (GATE-0004). Regenerate nothing; fix the DTOs when it fails.

## Rules that decide whether a person gets through a door
- **A denial is a verdict, not an error.** HTTP 200 + `DENIED` = refuse. Non-200 = transport failure
  → fall back to the offline path. Never render one as the other.
- **Queue before you show green.** No provisional verdict renders before it is durably written.
- **Online wins**, always, including retroactively on sync.
- **Three verdict states** (`Allowed` / `AllowedProvisional` / `Denied`) from day one.
- **Never ship the QR secret to the device.** HMAC is symmetric. Not negotiable.
- **Never persist a raw ticket id** — salted hashes only.
- **The manifest is the roster** and holds every attendee name. The privacy guarantee is *lifetime*:
  SQLCipher, one event at a time, **wipe on close**, **no export path** — never add one.
- **Never block a scan** on the network, a manifest download, or a sync.
- **Audio + haptic feedback is functional**, not polish — the operator is looking at people, not the
  screen.
- `domain/` has **no `android.*` imports**.
- **Dark-only, Passlify-branded** — follow `DESIGN_SYSTEM.md`, never stock Material blue.
- **Five screens and one modal.** If a feature doesn't help someone get through a door, it doesn't
  belong here.

## Blocked vs. ready
**The flow (gate codes, user decision 2026-12-11):** type or scan a **gate code** (one code binds one
device, forever) → confirm the event + door, manifest downloads → scan → **roster** → close event
(`POST /gate/close`, wipes local data; the next start needs a new code). A 401 on any device call
(code revoked / gate closed) **blocks scanning** but keeps unsynced scans visible until closed.
The contract lives in `../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md`.

Done: scaffold, theme, scan pipeline, roster, the gate-code flow, live manifest/scan/batch/history,
Room + SQLCipher event database (spec §8, `storage/GateStorage.kt`; database file + key deleted on
close; 0.2.x encrypted files imported on upgrade).
Debug builds can still open an event with a pasted organizer JWT (Server settings / `debug_jwt`).
Sync runs in-process (on reconnect, every 30 s while anything is queued, and "sync now") and, while
anything is queued, as a WorkManager job that uploads once the phone is online even if the app is
backgrounded or was killed (`platform/work/ScanSyncWorker.kt`). Next in this repo: a real-phone
camera pass.

Storage tests that need SQLCipher/the Keystore are instrumented:
`./gradlew :app:connectedDebugAndroidTest` with the `Passlify_Gate` emulator running.

Port the tuned constants from `../passlify-admin-ui/src/features/events/checkin/useCheckIn.ts`
(dedup 3500ms, cooldown 1400ms) — they were tuned at real doors. Don't re-derive them.

## On completion
`./gradlew lint test assembleDebug` green (371 JVM tests as of 2026-12-12; CI runs all three
modules' JVM tests + lint + assemble; the emulator job is weekly / on demand); update `projects/passlify-gate-app/` `CHANGELOG.md` +
`ACTIVE_WORK.md` + `CURRENT_STATE.md`, and `coordination/INTEGRATION_STATUS.md` if capability
changed. **Distinguish "built" from "verified against a running backend"** — say which you have.
