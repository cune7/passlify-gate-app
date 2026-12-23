# Tasks: Review baseline 2026-12 — gate fixes

**Input**: [spec.md](spec.md), [plan.md](plan.md) · product spec `../passlify-spec/reviews/baseline-2026-12/gate-fixes.md`
**Tests**: required — every fix starts with a JVM test that fails on `chore/change-process` (see *Red run*).

Format: `[ID] [CR] description — test (class#method) — commit`

## Phase 1: Setup

- [x] T001 Worktree `fix/review-baseline-gate` from `chore/change-process`; Spec Kit folder + `.specify/feature.json`
- [x] T002 Red run of all new tests against unchanged code (one Gradle run; behaviour-neutral seams only)

## Phase 2: P1 — the record of who got in

- [x] T010 [CR-13] Start clean only on a wrong/lost key — `GateStorageRecoveryTest` (all but the CR-67 case) — 4a33ed0 (seam extracted unchanged in 48f234f)
- [x] T011 [CR-69] Overlay after the commit — `LiveTicketManifestTest#CR-69 a scan whose commit failed…` — 3dbd0bd

## Phase 3: P1 — the right verdict

- [x] T020 [CR-66] Re-stamp the gate when an online verdict is presented — `ScannerViewModelTest#CR-66 …` — 7f7f1da (domain, + `ScanGateTest#CR-66 …`), 83daa4c (scanner)
- [x] T021 [CR-70] Re-apply ticket types to held entries — `LiveTicketManifestTest#CR-70 …` — dbe42d6 (+ device test `DaoTest#aDownloadsTicketTypesReachTheEntriesItDidNotCarry`, not run)
- [x] T022 [CR-76] No retry for `POST /scan` — `GateApiClientTest#CR-76 …` — c533165

## Phase 4: P1 — wipe on close

- [x] T030 [CR-67] Close generation + storage closed after destroy + late server answer dropped — `LiveTicketManifestTest#CR-67 …`, `GateStorageRecoveryTest#CR-67 …`, `ScannerViewModelTest#CR-67 …`, `SessionStoreTest#CR-67 after a close the next redeemed code can create the database again` — 48f234f, 83daa4c (scanner)

## Phase 5: P1 — no crash

- [x] T040 [CR-68] Salt validated, write failure = failed download, unusable stored manifest dropped — `GateMappersTest#CR-68 …`, `LiveTicketManifestTest#CR-68 …` (3) — b52c93a, fixture 1f5b3dc
- [x] T041 [CR-71] One tier per type id — `RosterTest#CR-71 …` — 19a3012
- [x] T042 [CR-78] URL built inside the try — `GateApiClientTest#CR-78 …` — c533165

## Phase 6: P2 — current and out of the way

- [x] T050 [CR-75] Verdict first, counters off the main thread — `ScannerViewModelTest#CR-75 …` — 83daa4c
- [x] T051 [CR-79] Counters follow `ManifestSync.state` — `ScannerViewModelTest#CR-79 …` — 83daa4c
- [x] T052 [CR-80] Generation-tagged roster cache — `LiveTicketManifestTest#CR-80 …` — 31c5dc8
- [x] T053 [CR-72, CR-81] Unbind + close the analyzer on dispose/rebind — no JVM harness (inspection; real-phone check pending) — 5741285

## Phase 7: P2 — release and CI

- [x] T060 [CR-77] Gen Y root pins — `ApiPinningTest#CR-77 …` — 33e6e4c
- [x] T061 [CR-84] `:api:test` without the spec checkout — workflow + `-PskipContractCheck` — 928dbae

## Phase 8: Owner decisions (no code)

- [x] T070 [CR-73] round 1 claimed it matched `DESIGN_SYSTEM.md` — wrong; fixed in round 2 (T112)
- [x] T071 [CR-74] trade-off (atomic manifest vs. writer lock) — needs a device measurement
- [x] T072 [CR-82] raw QR token while queued — proposed rule exception (not applied)
- [x] T073 [CR-83] screen count — proposed rule exception (not applied)

## Phase 9: Polish

- [x] T080 `./gradlew lint test assembleDebug` once (PASSLIFY_OPENAPI → passlify-spec worktree): BUILD SUCCESSFUL — 137 `:domain` + 89 `:api` + 170 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 10: Round 2 — Wiser review of this change ([review.md](review.md), RV2-F01–F24)

Red first for each code finding (targeted Gradle runs, `--max-workers=2`); build-logic and docs findings
verified by running / reading.

- [x] T100 Commit the review report — ea0eed5
- [x] T101 [RV2-F01–F05, F12] Storage unavailable (blocking, retry, confirmed start clean), legacy never over a session, load-before-clear stores, local_use survives — `SessionStoreTest#RV2-F01 …` (3), `#RV2-F07 …`, `GateStorageRecoveryTest#RV2-F01 …` (2), `#RV2-F02 …`, `LiveTicketManifestTest#RV2-F05 …` (2), `#RV2-F12 …`, `LiveScanStoreTest#RV2-F03 …` (10 red before the fix); device: `GateStorageTest` updated + `anOldInstallsFilesAreNeverImportedOverAnOpenEvent` (not run) — a142ad3
- [x] T102 [RV2-F06, F11] Re-type only changed types / rows — `LiveTicketManifestTest#RV2-F06 …` (+ `DaoTest` `changes() = 0`, not run) — 5edb2a4
- [x] T103 [RV2-F07, F08] Permanent key loss; truncated legacy file — `KeyLossTest` (3) — 5ebe4bc
- [x] T104 [RV2-F09] No replay of redeem/close — `GateApiClientTest#RV2-F09 …` (2) — ed89274
- [x] T105 [RV2-F10] `skipContractCheck` by value — verified with absent / `=false` (drift ran) and bare / `=true` (skipped) — 67c7720
- [x] T106 [RV2-F15] Dedup after a held overlay — `ScannerViewModelTest#RV2-F15 …`, `ScanGateTest#RV2-F15 …` — 46ae398
- [x] T112 [RV2-F13, CR-73] Distinct problem haptic — `ScannerViewModelTest#RV2-F13 …` — c88459d
- [x] T113 [RV2-F24, CR-87] Serial suffix — `QrTokenDecoderTest#RV2-F24 CR-87 …` — b8bf3df
- [x] T114 [RV2-F24, CR-88] User-Agent per request — `GateApiClientTest#RV2-F24 CR-88 …` (red = did not compile: the client took a String) — ed89274
- [x] T115 [RV2-F14, F16–F23] passlify-spec (branch `fix/review-baseline-gate`): full.md, gate-fixes.md, §8/§9/§11.1, §B3 pin, DEP-038 + handoff, ACTIVE_WORK GATE-RB1, Q-033–Q-036, KNOWN_GAPS — 7c61496, 8b7e65f, 07a329b, 267f5e1, 80e676a
- [x] T116 `./gradlew lint test assembleDebug` once (`--max-workers=2`): BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 187 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 11: Round 3 — Wiser review ([review-round3.md](review-round3.md); gate findings = finder candidates F1–F9, spec F10/12/13/15/16/19/21/23/40/44/45; F20 and F24+ are admin's)

- [x] T120 Commit the report — b7b47d8
- [x] T121 [RV3-F1] local_use survives a dropped meta + restart; reset clears only another event's manifest — `LiveTicketManifestTest#RV3-F1 …` — 6d85071
- [x] T122 [RV3-F2] A bare `UnrecoverableKeyException` is transient; legacy files never deleted on a Keystore error — `KeyLossTest#RV2-F07 RV3-F2 …` — a0ce611
- [x] T123 [RV3-F3] Storage screen scrolls — inspection only (no Robolectric/Compose UI tests); 360×640 dp / 1.3× font check on a phone pending — 44e6eb2
- [x] T124 [RV3-F4] Late answer dropped on access lost, no offline fallback — `ScannerViewModelTest#RV3-F4 …` — 2a874a1
- [x] T125 [RV3-F5] Close refused until the stored queue was read — `LiveScanStoreTest#RV3-F5 …`, `GateAppTest#RV3-F5 …` — b78726a
- [x] T126 [RV3-F6, F7] Hint never after close / without an event; written off the scan path — `GateStorageRecoveryTest#RV3-F6 …`, `LiveScanStoreTest#RV3-F7 …` — 9fdaef9
- [x] T127 [RV3-F8, F9] Storage screen noted under the pending CR-83 exception; KDoc restored — 24122de
- [x] T128 [RV3-F16] Leftover 0.2.x deletion documented and logged — f97eff3
- [x] T129 [RV3-F10/F40, F12, F13, F15/F44, F19, F21, F23, F45] passlify-spec: DEP-038, redeem replay mints a fresh token (`RedeemGateCodeRequest`), §8 wording, ARCHITECTURE/CURRENT_STATE, GATE-0018 changelog, INTEGRATION_STATUS, stamps, →owner handoff, Q-033–Q-036 note — spec 4fac27c, 2f08d14, eaac506
- [x] T130 `./gradlew lint test assembleDebug --max-workers=2` once: BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 193 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 12: Final code review ([review-final-code.md](review-final-code.md); gate findings F30–F38 as RVF-Fn)

- [x] T140 Commit the report — 8b48fce
- [x] T141 [RVF-F30, F33, F35, F38] Unreadable-queue tracking; hint on its own lock; injected hint dispatcher; richer merge — `LiveScanStoreTest#RVF-F30 …`, `#RVF-F38 …` (red first); F35 makes `#RV3-F7` deterministic — 745ee3c
- [x] T142 [RVF-F30, F32, F37] Confirmed "close anyway" (close dialog + access lost), "at least N", neutral permanent wording — `GateAppTest#RVF-F30 …` (red first) — 45557b7
- [x] T143 [RVF-F31] Camera: cancellation rethrown, bind retried on resume / tap — `ScannerViewModelTest#RVF-F31 …` (red first); CameraX path inspection only — 079470e
- [x] T144 [RVF-F34, F36] Documented, no code: no-retry trade-off (waiver proposed to the owner); sixth screen waits on Q-034 — spec 5986714
- [x] T145 `./gradlew lint test assembleDebug --max-workers=2` once: BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 197 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 13: Verification review ([review-verify.md](review-verify.md); gate items CR-21–CR-27 as VER-CR-nn)

- [x] T150 Commit the report — 3af34bc
- [x] T151 [VER-CR-22] Answered verdict stands after access lost; only the offline fallback is blocked — `ScannerViewModelTest#VER-CR-22 …` (red first) — 561e776
- [x] T152 [VER-CR-26] reset() reads before it commits — `LiveTicketManifestTest#VER-CR-26 …` (red first) — 6b45276
- [x] T153 [VER-CR-21, VER-CR-25, nits] Background/foreground storage retry; wipe leaves the queue loaded; only operator reloads/retries count; closeEvent KDoc merged — `LiveScanStoreTest#VER-CR-21 …`, `#VER-CR-25 …`, `GateAppTest#VER-CR-21 …`, `LiveScanStoreTest#RVF-F30 …` (operator-only count) (red first) — 626a189
- [x] T154 [VER-CR-23] Access-lost screen and close dialog scroll — inspection only (no Compose UI test setup); phone check — 069aab9
- [x] T155 [VER-CR-24, VER-CR-27] No change — waivers proposed to the owner (documented no-retry trade-off; Q-034)
- [x] T156 `./gradlew lint test assembleDebug --max-workers=2` once: BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 202 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 14: Last round (owner rule: fix only harm; review-run10 candidates F18–F26, F25 dropped)

- [x] T160 [LAST-F18] Close anyway returns when the queue just became readable — `GateAppTest#LAST-F18 …` (red first) — 758d62b
- [x] T161 [LAST-F21] Storage retry / queue reload off the main thread — `GateAppTest#LAST-F21 …` (red first) — 758d62b
- [x] T162 [LAST-F20, F19, F26] restore serialized; hint count read under its lock; KDoc merged — by construction (no deterministic race test) — 758d62b
- [x] T163 [LAST-F22] Access-lost list capped at 200 (+N more) — `AccessLostRowsTest` (red first) — 00ee5c0 (superseded by OFF-CR-16, T174)
- [x] T164 [LAST-F23] Cheap and safe, so done: a cancelled provider future reports "no camera" (tap to retry); inspection only — 00ee5c0
- [x] T165 [LAST-F24] No change — owner waive (Q-034)
- [x] T166 `./gradlew lint test assembleDebug --max-workers=2` once: BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 206 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Phase 15: Official final review ([review-official.md](review-official.md); gate items CR-16–CR-23 as OFF-CR-nn)

- [x] T170 Commit the report — 5b3f3c2
- [x] T171 [OFF-CR-17] Start clean under restoreLock; a retry publishes only while still StorageUnavailable — `SessionStoreTest#OFF-CR-17 …` (red first) — b4bf39f
- [x] T172 [OFF-CR-18, OFF-CR-19] Deferred loads on IO, full read outside the scan lock; wipe under loadLock + stale-restore drop — `LiveScanStoreTest#OFF-CR-18 …`, `LiveTicketManifestTest#OFF-CR-19 …` (red first) — 84a2c88
- [x] T173 [OFF-CR-20, 21, 22] discardConfirmed; max(hint, pending); one retry at a time — `GateAppTest#OFF-CR-20 …`, `UnreadCountTest`, `GateAppTest#OFF-CR-22 …` (red first) — 3464703
- [x] T174 [OFF-CR-16] Bounded-height lazy list, every row reachable (LAST-F22 cap and its test removed) — inspection only (no Compose UI tests); phone check — 3464703
- [x] T175 [OFF-CR-23] No change — owner waive (Q-034)
- [x] T176 `./gradlew lint test assembleDebug --max-workers=2` once: BUILD SUCCESSFUL — 139 `:domain` + 92 `:api` (drift check included) + 210 `:app` JVM tests, 0 failures, lint clean; `./gradlew --stop`

## Red run (T002)

One Gradle run (`:domain:test :api:test :app:testDebugUnitTest --continue`) against `chore/change-process`
plus behaviour-neutral seams (constructor parameter, extracted functions returning the old behaviour, test
fakes): **20 new tests failed for the reason each finding gives**, e.g. CR-71 `["vip","vip"]`, CR-78
`IllegalArgumentException: Invalid URL host`, CR-68 `Illegal base64 character 2b`, CR-67 database recreated
after close (`onDisk = true`), CR-66 `server.calls` 2, CR-79 total 0, CR-13 `SQLiteFullException` started
clean. As expected the two "wrong key starts clean" tests passed (existing behaviour kept).

CR-76 first passed on a fresh connection (OkHttp did not retry there); reproduced on a **pooled keep-alive
connection** closed after the request was read: OkHttp resent the POST and returned `DENIED ALREADY_USED`.

Not reproduced / no code: CR-79's `ScanGate.reset()` half (no observable effect). Owner decisions: CR-73,
CR-74, CR-82, CR-83.

Built and JVM-tested only — not verified on a phone or against a running backend.
