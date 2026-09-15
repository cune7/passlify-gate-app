# passlify-gate-app — agent guide

Kotlin + Jetpack Compose — **Passlify Gate**, the native Android app that gate operators point at a
ticket QR code to get an admit/refuse verdict, **including with no internet**. CameraX + ML Kit,
Room, AppAuth. Talks only to `passlify-core-service`. One of five side-by-side repos under
`~/repo/passlify/`.

> **Status: specified, not scaffolded.** `GATE_APP_SPEC.md` is complete and Spec Kit is initialized;
> there is no app code yet. GATE-T1 (the API-free scaffold) is first and is **not blocked**.

## Identity & write scope
You are the **passlify-gate-app** agent. **Default write scope:** this repo + this project's
`passlify-spec` docs (`../passlify-spec/projects/passlify-gate-app/` + the coordination rows you must
update). You may **read** `../passlify-core-service` (scan semantics) and `../passlify-admin-ui`
(the browser gate's tuned behaviour), but **do not modify them without explicit user approval**.
Never touch the retired `passlify-service` / `passlify-ui`. One commit never spans two repos.

**Branching:** work directly on `main`. **Never create feature/topic branches in any repo unless the
user explicitly asks** — commit straight to `main`. (Standing rule, set 2026-07-19.)

## Read before you work (minimal startup set — do NOT read the whole spec repo)
- **`../passlify-spec/GATE_APP_SPEC.md` — the specification. Read it fully before writing code.**
- `../passlify-spec/domains/scanning/GATE_APP_INTEGRATION.md` — endpoint contracts (DEP-024…031)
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
This repo runs GitHub Spec Kit: `/speckit-specify` → `/speckit-plan` → `/speckit-tasks` →
`/speckit-implement`. **Scope split is strict** — `passlify-spec` owns the cross-repo contract, the
`DEP-###` items and the coordination docs; Spec Kit artifacts under `specs/` cover this app's
internals only and **link** to the contract rather than restating it. A Spec Kit spec that duplicates
`GATE_APP_SPEC.md` is a bug: delete the duplication and link.

## Contract
Never edit `../passlify-spec/openapi.json` (backend-generated) or any domain spec. If the backend
must change, record a `DEP-###` in `CROSS_PROJECT_DEPENDENCIES.md`, append a `HANDOFF_LOG.md` line,
and ask — never reach into another repo.

> ⚠️ There is **no typed-client generator here yet** (unlike the web repos' `pnpm gen:api` + CI drift
> check). Kotlin DTOs can silently diverge from the contract. Decide the approach before GATE-T3 —
> see `projects/passlify-gate-app/KNOWN_GAPS.md`.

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
- **Never block a scan** on a token refresh, a manifest download, or a sync.
- **Audio + haptic feedback is functional**, not polish — the operator is looking at people, not the
  screen.
- `domain/` has **no `android.*` imports**.
- **Dark-only, Passlify-branded** — follow `DESIGN_SYSTEM.md`, never stock Material blue.
- **Five screens and one modal.** If a feature doesn't help someone get through a door, it doesn't
  belong here.

## Blocked vs. ready
**The flow:** sign in once per shift → paste an **event code** (`Event.publicId`) → set a gate label
→ scan → **roster** (who's in, who isn't, by tier) → close event (wipes local data, keeps the
session).

Ready now: **GATE-T1** — Gradle/Compose scaffold, **dark Passlify theme**, CameraX + ML Kit decode
against a locally-generated QR, three-state verdict model + full-bleed overlay, feedback,
dedup/cooldown. Deliberately API-free.
Blocked: GATE-T2/T3 (**DEP-031 / DEP-024 / DEP-032**), GATE-T4 + T4b (**DEP-026**), GATE-T5
(**DEP-027**).

Port the tuned constants from `../passlify-admin-ui/src/features/events/checkin/useCheckIn.ts`
(dedup 3500ms, cooldown 1400ms) — they were tuned at real doors. Don't re-derive them.

## On completion
`./gradlew lint test assembleDebug` green; update `projects/passlify-gate-app/` `CHANGELOG.md` +
`ACTIVE_WORK.md` + `CURRENT_STATE.md`, and `coordination/INTEGRATION_STATUS.md` if capability
changed. **Distinguish "built" from "verified against a running backend"** — say which you have.
