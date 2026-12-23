# Implementation Plan: Review baseline 2026-12 — gate fixes

**Branch**: `fix/review-baseline-gate` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) ·
product spec `../passlify-spec/reviews/baseline-2026-12/gate-fixes.md`

## Summary

Reproduce each gate finding with a failing JVM test, then fix it with the smallest change that respects the
constitution. Three findings are owner decisions (CR-74, CR-82, CR-83) and get no code change. Round 2
([review.md](review.md), RV2-F01–F24) is planned in *Round 2* below.

## Clarifications (resolved during `/speckit-clarify`, from code, docs and the web)

| Q | Answer | Source |
|---|--------|--------|
| CR-13: what is "definitely unreadable"? | SQLCipher's `SQLiteNotADatabaseException` (wrong key, SQLITE_NOTADB) or `SQLiteDatabaseCorruptException`, anywhere in the cause chain; for the key: `AEADBadTagException`, a missing Keystore entry, or a truncated wrapped key. Everything else rethrows. | `libsqlcipher.so` exception table (4.21.0) |
| CR-67: who may create the database? | Only an opening session: `GateStorage.destroy()` closes it for writes until `SessionStore.open()` calls `startEvent()`. | `SessionStore`, `GateStorage` |
| CR-70: store ticket types separately? | No: re-apply each download's `ticketTypes` to the held entries in the same transaction (`UPDATE … WHERE ticketTypeId`). No schema change. | `ManifestDao.apply` |
| CR-73: is the buzzer for failed / can't verify a bug? | **Yes (corrected in round 2, RV2-F13).** `DESIGN_SYSTEM.md` gives DENIED a *long* triple and can't-verify / record-failed a plain *triple*; the code played the refusal's pattern for both. Fixed. The design's amber ground for "record failed" is kept — owner question Q-036. | `DESIGN_SYSTEM.md` |
| CR-74: chunk the full apply? | Not without giving up the atomic manifest (or a staging table + migration) and a device measurement of the lock time. Owner decision. | `ManifestDao.apply` |
| CR-76: does OkHttp really replay `POST /scan`? | Yes — reproduced: on a pooled keep-alive connection closed after the request was read, OkHttp 5.5.1 resent the POST and returned the second answer (`ALREADY_USED`). | `GateApiClientTest` red run |
| CR-77: are YE/YR real and pinnable? | Yes. letsencrypt.org/certificates lists ISRG Root YE (ECDSA) / YR (RSA), generated 2025-09-03, "not yet widely trusted", intermediates YE1/YE2/YR1/YR2 active and cross-signed to X2/X1. SPKI SHA-256 computed from the DER files there and matched against crt.sh. | letsencrypt.org, crt.sh |
| CR-79: `ScanGate.reset()` on event change? | No observable effect (cooldown ≤ 1.4 s; a token of another event is WRONG_EVENT anyway) — not reproduced, no change. The stale counters part is fixed. | code |
| CR-84: does the contract test skip itself? | No — `OpenApiContractTest.locateContract()` fails loudly without the contract (the review's premise is wrong); `:api:test` therefore needs an explicit exclusion when the spec is not checked out. | `OpenApiContractTest` |

## Technical Context

**Language/Version**: Kotlin 2.x, JVM 17 · **Storage**: Room 2 on SQLCipher (schema v2, unchanged) ·
**Testing**: JUnit 5, kotest assertions, MockK, kotlinx-coroutines-test, MockWebServer 5 ·
**Constraints**: one Gradle process at a time, no emulator; `./gradlew lint test assembleDebug` once at the end.

## Constitution Check

- II (denial ≠ failure): CR-76 keeps a transport failure a transport failure; CR-78 makes a bad URL one too. ✅
- III (record before green): CR-69 updates memory only after the commit; CR-13 never deletes the queue on a
  recoverable error. ✅
- V (wipe on close): CR-67 — no write after close re-creates the database. ✅
- VI (nothing blocks a scan): CR-75 moves the roster rebuild off the main thread, after the verdict. CR-74
  stays open (owner decision). ✅ / ⚠️ recorded
- VII (feedback): CR-73 — failed / can't verify get the design's own triple buzz, never the refusal. ✅
- III/V (recovery, round 2): no automatic wipe of a database that may hold unsynced admissions; an
  explicit, confirmed start clean only. ✅
- VIII (pure domain): CR-71 in `:domain` with a JVM test; no `android.*`. ✅
- IX (boundaries): no other repo touched; no contract change. ✅

## Approach per finding

| CR | Change |
|----|--------|
| 13 | `openOrStartClean()` (pure) starts clean only when `isUnreadable(e)`; `DatabaseKey.passphrase()` returns `null` only when `isLost(e)`, else throws; `LegacyFileStore.read` deletes only when `isUndecryptable(e)`. |
| 66 | `ScanPipeline.settled(token)` → `ScanGate.settle(raw)` re-stamps dedup + cooldown when the async verdict is presented. |
| 67 | `LiveTicketManifest`: close generation, checked after the download and before/inside the write; `GateStorage`: refuses `db()` after `destroy()` until `startEvent()`; `ScannerViewModel.askServer`: drops an answer for a session that is no longer open. |
| 68 | `ManifestMapper` validates the salt; `refreshNow`/`apply` catch write failures → `Failed`; `load()` drops an unusable stored manifest. |
| 69 | `markLocal` split: `persistLocal` (inside the transaction) + `commitLocal` (after it). |
| 70 | `ManifestSnapshot.ticketTypes`; `ManifestDao.apply` re-types held entries. |
| 71 | `Roster.build` groups tiers by id only. |
| 72, 81 | `CameraPreview`: unbind and close the analyzer on dispose and on rebind. |
| 75, 79 | `ScannerViewModel`: show first, recount on a background dispatcher; recount on every `ManifestSync.state` change. |
| 76 | `GateApiClient.scan` uses a client with `retryOnConnectionFailure(false)`. |
| 77 | Two more default pins. |
| 78 | URL built inside `execute()`'s try. |
| 80 | Cache tagged with a generation; a stale read is not cached. |
| 84 | CI fallback runs `:api:test -PskipContractCheck`; `api/build.gradle.kts` excludes only `OpenApiContractTest` then. |

## Round 2 (review.md, RV2-F01–F24)

| RV2 | Change |
|-----|--------|
| F01–F04 | `GateSession.StorageUnavailable` + `StorageUnavailableScreen`: `SessionStore.restore()` blocks on an open failure; `retryStorage()` / `startClean()` (only when `permanent` or after 3 failed retries; confirmation shows the unsynced count kept by `GateStorage.recordUnsynced`). `openOrStartClean` throws `StorageUnrecoverable` instead of wiping existing data. Legacy: never imported over a session, deleted on `startEvent()`, transient read failure throws. |
| F05, F12 | `LiveTicketManifest.ensureLoaded()`: no load while storage is unavailable, all reads before any memory change, retry on next access (lookup throws meanwhile); `reset()` never clears the open event's rows; unreadable salt → `ManifestDao.clearManifest()` (entries + meta only). `LiveScanStore.ensureLoaded()` likewise. |
| F06, F11 | Re-type only types that changed since the last applied list; none on a full download; `retype` SQL skips equal rows. |
| F07, F08 | `isLost`: + `UnrecoverableKeyException`, `KeyPermanentlyInvalidatedException`; legacy file < IV → `AEADBadTagException`; one rule for both stores. |
| F09 | `redeem` / `close` with `retry = false`; AppModule comment. |
| F10 | `skipContractCheck` read by value. |
| F13 | `ScanFeedback.signalProblem()` (low buzzer + short triple). |
| F15 | `ScanGate.touch` on dismissing a held overlay. |
| F24 | CR-87 `serialSuffixOf` in `:domain`; CR-88 User-Agent provider. |
| F14, F16–F23 | passlify-spec docs (gate-fixes.md, §8/§9/§11.1, §B3, DEP-038, ACTIVE_WORK, Q-033–Q-036, KNOWN_GAPS, full.md). |
