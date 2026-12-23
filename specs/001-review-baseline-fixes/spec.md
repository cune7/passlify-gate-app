# Feature Specification: Review baseline 2026-12 — gate fixes

**Feature Branch**: `fix/review-baseline-gate`
**Created**: 2026-12-21
**Status**: Implemented
**Product spec (authoritative)**: `../passlify-spec/reviews/baseline-2026-12/gate-fixes.md` (decision per
finding) · findings: `../passlify-spec/reviews/baseline-2026-12/full.md` (CR-13, CR-66–CR-84)

This folder covers only this repo's slice. The intended behaviour per finding is stated in the product spec
above and is **not** restated here (constitution, *Spec Kit Scope Split*). Verdict rules, the contract and the
design system stay in `GATE_APP_SPEC.md`, `GATE_APP_INTEGRATION.md` and `DESIGN_SYSTEM.md`.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The record of who got in survives (Priority: P1)

An operator's offline admissions (the unsynced queue) are never thrown away by a recoverable error, and a
failed write never leaves a phantom admission behind: CR-13, CR-69.

**Independent Test**: JVM tests in `:app` (`GateStorageRecoveryTest`, `LiveTicketManifestTest`) fail on
`chore/change-process` and pass on this branch.

### User Story 2 - The right verdict for the person at the door (Priority: P1)

A person just admitted online is not refused a moment later, offline verdicts use the organizer's current
ticket-type window, and a scan is never sent twice: CR-66, CR-70, CR-76.

### User Story 3 - Wipe on close means wiped (Priority: P1)

Closing an event leaves no guest list or scan row on disk, whatever was in flight: CR-67.

### User Story 4 - The app keeps running (Priority: P1)

A bad manifest, a failed manifest write, a renamed tier or a bad base URL never crash the app: CR-68, CR-71,
CR-78.

### User Story 5 - What the operator sees is current and not in the way (Priority: P2)

The verdict shows before the counters are rebuilt; the counters and roster follow a finished download; the
camera is off when the scanner is not on screen: CR-72, CR-75, CR-79, CR-80, CR-81.

### User Story 6 - Release builds keep reaching the API; CI checks what it claims (Priority: P2)

CR-77 (Let's Encrypt Gen Y roots), CR-84 (`:api` tests without the spec checkout).

### Edge Cases

- A wrong key wrapped by Room in another exception is still a wrong key (cause chain).
- A download that started before a close and finishes after it, and a server verdict that lands after a close.
- A full download that fails half-way through its transaction keeps the previous manifest.
- A tier renamed so that its entries carry two names.
- The same badge still in frame after a slow (2.3 s) online answer; a different badge right after it.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001..FR-016**: one per fixed finding — the "Intended behaviour" column of the product spec
  (`gate-fixes.md`), keyed by CR id (CR-13, 66, 67, 68, 69, 70, 71, 72, 75, 76, 77, 78, 79, 80, 81, 84).
- **FR-017**: CR-74, CR-82, CR-83 are owner decisions — no behaviour change in this branch. CR-73: the
  haptic is fixed (round 2); the "record failed" colour is an owner question (Q-036).
- **FR-019** (round 2, [review.md](review.md) RV2-F01–F24): an event database that can't be opened at a
  cold start blocks the app (*storage unavailable*: retry; explicit, confirmed *start clean* only when
  retrying can't help) — never the code screen and never an automatic wipe; recovery never drops
  `local_use`; 0.2.x files are never imported over a session. Behaviour: `GATE_APP_SPEC.md` §8.
- **FR-018**: no change to the server contract (`openapi.json`, DEPs) and no Room schema change.

### Key Entities

- `manifest_entry`: ticket-type fields (`ticketTypeName`, `validFrom`, `validUntil`) are re-applied from every
  download's `ticketTypes` (CR-70) — same columns, no migration.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: every fixed finding has a JVM test that failed before its fix and passes after it (red run
  recorded in `tasks.md`), except CR-72/CR-81 (camera; no JVM harness — verified by inspection, device check
  pending) and CR-84 (CI workflow).
- **SC-002**: `./gradlew lint test assembleDebug` green.
- **SC-003**: nothing here needs a backend change.

## Assumptions

- The repo has no Robolectric and no emulator may run during this change; storage behaviour that needs
  SQLCipher/the Keystore is tested through pure seams on the JVM.
- "Built" vs "verified against a running backend": these fixes are **built and JVM-tested only**.
