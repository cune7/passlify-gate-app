# Passlify Gate Constitution

The non-negotiable principles for `passlify-gate-app` — the native Android app that decides whether
a person gets through a door.

Seeded from `../passlify-spec/shared/CROSS_PROJECT_RULES.md` and
`../passlify-spec/GATE_APP_SPEC.md`. Where this document and the spec disagree, **the spec wins** and
this document is wrong and must be fixed.

## Core Principles

### I. The backend is the single source of truth

`passlify-core-service` decides everything: authorization, ticket state, validity, inventory. This
app renders verdicts and queues intent. An online verdict always overrides a local one, including
retroactively during sync. The device never invents ticket state — it may record that *it* admitted
someone; it may never decide that a ticket is void, refunded, or reissued.

### II. A denial is a verdict; a failure is not a denial

HTTP 200 with `DENIED` means refuse the person. Any non-200 is a **transport failure** and must fall
through to the offline path. Never render one as the other.

Getting this backwards fails in both directions: rendering a network error as a refusal turns away
paying attendees because the Wi-Fi blinked, and rendering a refusal as an error lets in people who
should not be admitted. This is the single most important rule in the codebase.

### III. Never show green for something you haven't durably recorded

A provisional verdict is written to `scan_queue` **before** the overlay renders. If the write fails,
the scan fails and says so. An admission that exists only in a UI animation is an admission that
never happened.

### IV. Offline is provisional, and says so

Three verdict states, from day one, in every screen — `Allowed` (green, server-confirmed),
`AllowedProvisional` (amber, local, pending sync), `Denied` (red). `ALLOWED_PROVISIONAL` is
client-only and never appears in the API contract.

Offline double-entry across devices is **bounded and surfaced, never hidden**. When two partitioned
phones admit the same ticket, the first `scannedAt` wins on sync and the conflict is shown to the
operator and the organizer. We do not pretend to have solved a problem that is inherent to partition
tolerance.

### V. Secrets never reach the device; PII is bounded by lifetime

The QR signing secret is **never** shipped to a client — HMAC is symmetric, so a verify key is a sign
key, and one compromised phone would forge tickets forever. Raw ticket ids are never persisted;
offline membership is proven against salted hashes only.

**The manifest does hold a full attendee roster while an event is open** — every name, every tier —
because the roster screen ("who's arrived, who hasn't") is impossible without it. That is a
deliberate trade, and the price is paid in **lifetime, not scope**:

- SQLCipher, key in the Android Keystore, device screen lock required.
- **One event's roster at a time.**
- **Closing the event deletes it immediately** — not a scheduled purge, a delete on the way out.
- **No export, no share, no copy.** There is no CSV button and there must never be one.

The only credential, the gate device token, lives in the SQLCipher event database (Keystore-wrapped
key) and is deleted with it on close. No analytics SDK. No location. No ticket or attendee data
in crash reports (crash reporting is off unless a release is built with a Sentry DSN, and then runs
through `CrashScrubber`). Camera frames are decoded in memory and never written to disk.

### V-a. Five screens, one modal

Enter gate code · gate (door) setup · scanner · roster · activity — plus the verdict overlay. That is
the whole app. *(There is no sign-in: since 2026-12-11 a one-time gate code binds the phone to one
event; DEP-031's Keycloak login was superseded by DEP-033.)*

Every screen a tired operator navigates past at 01:00 is a cost. No dashboards, no revenue, no
charts, no event editing, no multi-event state. **If a feature does not help someone get through a
door, it does not belong here.** Additions require a reason written down, not just an idea.

### VI. Nothing blocks a scan

Not a token refresh, not a manifest download, not a sync, not a network call that has exceeded its
timeout. All of those happen *around* scanning, never in front of it. There is a queue of real people
waiting; a spinner is a failure.

Scans are serialised — one in flight at a time. Two verdicts racing is worse than a slow queue.

### VII. The operator is not looking at the screen

Door staff look at people, not phones. Audio and haptic feedback are **functional requirements**, not
polish: verdicts must be distinguishable with the phone at hip height in a loud, dark room, and must
work with either audio or haptics disabled.

Deny copy tells the operator what to do — "Ticket cancelled — send to the box office" — never the
name of an enum. Online and offline verdicts must *feel* identical in animation, timing and sound;
only the colour differs. Paths that feel different teach staff to distrust one of them.

### VIII. Domain logic is pure, and is tested

`domain/` contains the verdict rules and sync policy as plain Kotlin with **no `android.*` imports**,
unit-tested exhaustively on the JVM. If a rule can be tested without an emulator, it must be. If you
are reaching for an emulator to test a rule, the rule is in the wrong layer.

The highest-value test in this repo asserts that a fixed `(ticketId, salt)` pair produces the
backend's exact manifest hash. A mismatch there makes every offline scan silently return
`NOT_FOUND`, and it will look like a data problem rather than a bug.

### IX. Repository boundaries are absolute

This repo is writable; the other four are read-only. One commit or PR never spans two repos.

Nothing is committed to `main`. Every change follows
`../passlify-spec/coordination/CHANGE_PROCESS.md`: spec in `passlify-spec` → this repo's Spec Kit
cycle (specify → clarify → plan → tasks → analyze → implement) → a feature branch →
`/wiser-code-review:review` PASS → CI (`build`) green → pull request → **the owner merges**.

`../passlify-spec/openapi.json` and the domain specs are never edited here. When the backend must
change, record a `DEP-###` in `CROSS_PROJECT_DEPENDENCIES.md`, append a line to `HANDOFF_LOG.md`, and
ask — never reach into another repo to fix it yourself.

## Scope Boundaries

This app scans tickets. It does not sell them (that is box office, organizer-side), configure events
(`passlify-admin-ui`), or display prices. **If you find yourself formatting currency, you are
off-scope.**

It is **dark-only** and carries Passlify's own visual language (violet-black `#0E0B16`, brand violet
`#8B6BFF`), not stock Material — it is handed to staff who have never seen the product. Tokens and
component specs live in `../passlify-spec/projects/passlify-gate-app/DESIGN_SYSTEM.md`.

It does not replace the browser check-in surface in `passlify-admin-ui`, which stays supported and is
this app's behavioural reference. Constants tuned at real doors — dedup 3500ms, cooldown 1400ms — are
**ported, not re-derived**.

## Spec Kit Scope Split

`passlify-spec` owns the cross-repo contract, the `DEP-###` items, and the coordination docs in
`projects/passlify-gate-app/`. Spec Kit artifacts under `specs/` cover **this app's internals only**
and **link** to the contract rather than restating it.

A Spec Kit feature spec that duplicates `GATE_APP_SPEC.md` is a defect: delete the duplication and
link. Two sources of truth for one rule is worse than either one alone.

## Governance

This constitution supersedes convention and habit within this repo, but is subordinate to
`../passlify-spec/GATE_APP_SPEC.md` and `shared/CROSS_PROJECT_RULES.md`.

Amendments require: a written rationale in `projects/passlify-gate-app/CHANGELOG.md`, and — where the
change affects another repo — a `HANDOFF_LOG.md` entry. A principle may be relaxed for a specific
case only with the reason recorded at the call site; silent exceptions are not permitted.

Every plan and task must be checkable against these principles. "Built" and "verified against a
running backend" are different claims — always say which one you have.

**Version**: 1.2.0 | **Ratified**: 2026-09-15 | **Last Amended**: 2026-12-21

*(1.1.0 — Principle V revised: the manifest now carries a full attendee roster, so the PII guarantee
moved from "names only for personalized types" to "bounded lifetime + wipe on close + no export".
Added V-a, the five-screen scope limit.)*

*(1.2.0 — Principle IX: the "work directly on `main`" rule is replaced by the owner's change process of
2026-12-21 — feature branch, Wiser review, CI, PR, owner merges (ADR-0011).)*
