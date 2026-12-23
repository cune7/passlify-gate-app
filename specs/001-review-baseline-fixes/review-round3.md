# Code review: wt-gate fix/review-baseline-gate, wt-spec-gate fix/review-baseline-gate, wt-admin fix/review-baseline-admin, wt-spec-admin fix/review-baseline-admin

<!-- Written by wiser-code-review. Rendered by check-review.py: change it only through /wiser-code-review:waive or by running the review again. -->

Status: FAIL
Date: 2026-12-22

## Summary

- Target: wt-gate on fix/review-baseline-gate, 50 paths and 2196 changed lines since 8fc5779; wt-spec-gate on fix/review-baseline-gate, 10 paths and 161 changed lines since 08c4fba; wt-admin on fix/review-baseline-admin, 77 paths and 2007 changed lines since 8982f7f; wt-spec-admin on fix/review-baseline-admin, 5 paths and 82 changed lines since 08c4fba
- Open: 0 Blocker, 25 Major, 15 Minor
- Gate: FAIL until CR-01, CR-02, CR-03, CR-04, CR-05, CR-06, CR-07, CR-08, CR-09, CR-10, CR-11, CR-12, CR-13, CR-14, CR-15, CR-16, CR-17, CR-18, CR-19, CR-20, CR-21, CR-22, CR-23, CR-24 and CR-25 are fixed and the review is run again, or waived
- Waived: none

## Findings

| ID | Severity | Category | Location | Rule | Title | Fix | Disposition | By | Date |
|---|---|---|---|---|---|---|---|---|---|
| CR-01 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:316 | - | This phone's own offline admissions (local_use) can still be deleted by recovery, so the same ticket can be admitted twice offline. | when meta is null, restore() should load local_use into the overlay and set eventId = wanted, and reset() should call clearAll() only when a meta for a different event exists; or keep a meta stub w… | open | - | - |
| CR-02 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:110 | - | A temporary Keystore failure is now treated as a lost key. | do not count a bare UnrecoverableKeyException as lost (only WrappingKeyMissing, AEADBadTag, KeyPermanentlyInvalidated), or at least never auto-delete legacy files on it and keep the 'transient' cop… | open | - | - |
| CR-03 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt:52 | - | On a small phone at a larger system font size, the Start clean confirmation can fall below the screen and cannot be tapped. | add `.verticalScroll(rememberScrollState())` (keep the buttons at the bottom with a min-height layout) as ScreenLockRequiredScreen does. | open | - | - |
| CR-04 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:141 | - | A scan already waiting on the server when access is lost (gate window ended, code revoked) can still record an offline admission and sound green. | only continue when the session is still Open; on AccessLost, drop the answer (or show can't-verify) and skip the offline fallback. | open | - | - |
| CR-05 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:305 | - | If the first scan-log read fails while the session is Open (a transient SQLite error, not StorageUnavailable), pending stays 0 until the next 30 s tick or sync. | make closeEvent (and the close dialog's blocking check) require a successful load, e.g. | open | - | - |
| CR-06 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:102 | - | The unsynced-count hint file is written again after a close has deleted it. | return early from recordUnsynced when `closed` (and skip the write while no event exists). | open | - | - |
| CR-07 | Major | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:72 | wt-gate:CLAUDE.md:72 | This adds another top-level screen, which breaks the repo rule in CLAUDE.md. | get the owner's approval and update the CLAUDE.md rule, or note the pending exception in the PR. | open | - | - |
| CR-08 | Major | Correctness | wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53 | - | [gate] DEP-034 is used for two different items. | renumber the gate item to DEP-038 in all six places. | open | - | - |
| CR-09 | Major | Correctness | wt-spec-gate:projects/passlify-gate-app/ARCHITECTURE.md:103 | - | [gate] The gate docs now contradict each other on the data-loss path that CR-13 fixed. | rewrite this paragraph to match §8 (storage-unavailable state, Try again, Start clean only after confirmation). | open | - | - |
| CR-10 | Major | Correctness | wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53 | - | [gate] The redeem half of the idempotency proposal cannot be built as written. | specify that a replay with the same device and requestId mints a fresh token and revokes the previous one, and use the real DTO name. | open | - | - |
| CR-11 | Major | Correctness | wt-spec-gate:GATE_APP_SPEC.md:349 | - | [gate] The same paragraph says 'Never an automatic wipe' and then specifies one: old 0.2.x files are 'deleted unread' once a new event's database exists. | either say this is a deliberate automatic deletion and why (one event at a time), with the unsynced count logged or shown, or block in that case as well. | open | - | - |
| CR-12 | Major | Maintainability | wt-spec-gate:projects/passlify-gate-app/KNOWN_GAPS.md:28 | wt-spec-gate:CLAUDE.md:50 | [gate][admin] Required companion docs were not updated. | add the gate CHANGELOG and CURRENT_STATE entries and the INTEGRATION_STATUS rows on both branches. | open | - | - |
| CR-13 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:130 | - | A paid or refunded order stops being re-read for its receipt or credit note long before 10 polls. | count real fetches instead, e.g. | open | - | - |
| CR-14 | Major | Correctness | wt-admin:src/features/events/tickets/TicketFormPage.tsx:484 | - | Saving can be blocked with no message anywhere on screen. | when the toggle turns off, reset the hidden field to '' (or only check the marker when customValidity/hasEnd is on). | open | - | - |
| CR-15 | Major | Correctness | wt-admin:src/components/ui/date-time-field.tsx:127 | - | An unparsable date blocks the save but no error appears if the field was never blurred. | give the refine a real message (dateTime.errInvalid), or show the field's error when the form has been submitted (or always, once the text is bad). | open | - | - |
| CR-16 | Major | Correctness | wt-admin:src/components/ui/date-time-field.tsx:117 | - | A bad time typed with an empty date shows 'Enter a valid date and time' but still saves as 'no value'. | if the date is empty but the time text is not, emit `invalidValue`. | open | - | - |
| CR-17 | Major | Correctness | wt-admin:src/features/events/checkin/useCheckIn.ts:88 | - | A failed scan retries on its own while the QR is still in front of the camera. | keep the token in the duplicate check for camera scans, or put it back with a short backoff. | open | - | - |
| CR-18 | Major | Correctness | wt-admin:src/features/events/orders/OrderDetailParts.tsx:516 | - | For a parked (REFUND_REQUIRED) payment, the refund dialog gives a limit below what will actually be refunded. | when `parked.required`, show the full payment and skip the cap branch. | open | - | - |
| CR-19 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:197 | - | Confirming a payment on an order that has expired or was rejected now says the event was cancelled. | match the specific cause (e.g. | open | - | - |
| CR-20 | Major | Correctness | wt-admin:src/features/events/routes/EventsListPage.tsx:153 | - | The Archived tab can briefly list active events (or show the empty state), and they can be selected for bulk actions. | while either query `isPlaceholderData`/`isFetching` on a new key, show loading (or keep the previous `visible`). | open | - | - |
| CR-21 | Major | Correctness | wt-admin:src/features/events/communications/CommunicationsPage.tsx:218 | - | After CR-30, times are typed in the event's time zone but the summaries next to them still use the browser's zone, so the two disagree. | format these summaries with the event's timeZone (e.g. | open | - | - |
| CR-22 | Major | Correctness | wt-admin:src/features/events/setup/SetupSections.tsx:249 | - | Code that reads a date field's value treats the 'invalid' marker as a real date. | have the readers (or `watch`) treat `INVALID_DATE_TIME` as ''. | open | - | - |
| CR-23 | Major | Correctness | wt-admin:src/components/feedback/RouteError.tsx:19 | - | Under StrictMode in development, the reporting effect runs twice, so every route error is sent to Sentry twice when a DSN is set. | don't report the same error object twice (e.g. | open | - | - |
| CR-24 | Major | Correctness | wt-admin:src/features/events/routes/EventsListPage.tsx:74 | - | Every visit or filter change on the Archived tab now asks for two pages of 500 events. | treat this as temporary until DEP-035. | open | - | - |
| CR-25 | Major | Correctness | wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53 | - | The gate branch files its idempotency-key proposal as DEP-034, but the core branch already uses DEP-034 for its consumer follow-ups, so after both merge one ID names two items. | rename the gate item to DEP-038 in all of these places. | open | - | - |
| CR-26 | Minor | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:144 | - | Every offline admission now writes a file on the main thread before its verdict is shown. | post the hint write off the scan path (e.g. | open | - | - |
| CR-27 | Minor | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:134 | - | The KDoc of screenLockRequired now stops mid-sentence: 'The debug build's in-memory demo'. | restore the end of the sentence. | open | - | - |
| CR-28 | Minor | Maintainability | wt-spec-gate:GATE_APP_SPEC.md:351 | - | [gate] The new §8 paragraph contradicts itself. | limit the sentence to the manifest recovery it describes (CR-68: drop only entries and meta), or say that Start clean is the single, confirmed exception. | open | - | - |
| CR-29 | Minor | Maintainability | wt-spec-gate:projects/passlify-admin-ui/ACTIVE_WORK.md:8 | - | [admin] The ADMIN-T55 row uses status `IN_REVIEW`, which is not an allowed status. | use `READY_FOR_REVIEW`, or `IN_PROGRESS` as the gate row does while the Wiser review and PR are pending. | open | - | - |
| CR-30 | Minor | Maintainability | wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:3 | - | [gate][admin] Several edited files keep their old 'Last updated' stamps. | bump them to 2026-12-21. | open | - | - |
| CR-31 | Minor | Maintainability | wt-spec-gate:coordination/HANDOFF_LOG.md:25 | - | [gate] The gate handoff line is addressed only to →backend. | add →owner and name Q-033–Q-036 and the open phone checks. | open | - | - |
| CR-32 | Minor | Correctness | wt-admin:src/features/admin/OrgFeeSettingsCard.tsx:34 | - | The fixed Passlify/processor fees are now labelled with the currency of the first worked example, but `Rates` has no currency. | check how core defines feeFixedMinor/processorFixedMinor. | open | - | - |
| CR-33 | Minor | Compatibility | wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:307 | - | The 'image on another host is blocked' hint never shows if `env.apiBaseUrl` is relative or empty (same-origin proxy setups). | resolve it against window.location (`new URL(env.apiBaseUrl, window.location.href)`). | open | - | - |
| CR-34 | Minor | Maintainability | wt-admin:src/lib/problemCopy.ts:21 | - | BANK_DETAILS_PENDING is detected by matching /awaiting approval/ against core's English `detail` text, in problemCopy.ts and readinessMessages.ts:43, instead of a stable machine code. | ask core for a distinct code or param (record a DEP) and drop the text match. | open | - | - |
| CR-35 | Minor | Maintainability | wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:3 | - | On the admin branch, the bug spec's 'Source: [full.md](full.md)' link is broken because reviews/baseline-2026-12/full.md does not exist there. | add full.md to the admin branch as the gate branch did, and mark the core-fixes.md link as on another branch or drop it. | open | - | - |
| CR-36 | Minor | Maintainability | wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:18 | - | The CR-07 row says ticket category is a field 'which the form does not edit', but the admin form does edit it. | say that the form edits category and clears it with '' on edit, which core honours (TicketTypeService sets a non-null categoryCode). | open | - | - |
| CR-37 | Minor | Maintainability | wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:38 | - | The spec contradicts itself about remaining seats. | either remove remainingSeats from DEP-037, or say here that the console computation is a stopgap until DEP-037 lands. | open | - | - |
| CR-38 | Minor | Maintainability | wt-spec-gate:GATE_APP_SPEC.md:352 | - | The new §8 paragraph contradicts itself. | limit the last sentence to manifest/salt recovery (CR-68), or say explicitly that Start clean is the one confirmed exception. | open | - | - |
| CR-39 | Minor | Maintainability | wt-spec-gate:coordination/DECISIONS_NEEDED.md:7 | - | The file's numbering note still says the gate app uses Q-020–Q-025, 'listed in GATE_APP_SPEC.md §15'. | update the note to name Q-033–Q-036 as gate questions kept in this file, or add them to GATE_APP_SPEC.md §15. | open | - | - |
| CR-40 | Minor | Maintainability | wt-spec-admin:projects/passlify-admin-ui/CHANGELOG.md:6 | - | The 'Last updated' ID list now starts '(ADMIN-0091) (ADMIN-0089)' and skips ADMIN-0090, even though the ADMIN-0090 entry (BATCH-5 fees) is just below. | insert (ADMIN-0090) between 0091 and 0089. | open | - | - |

## Details

### CR-01 This phone's own offline admissions (local_use) can still be deleted by recovery, so the same ticket can be admitted twice offline.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:316
- Finder candidate: F1
- Graded: Major — real defect on a less common path (error: unreadable salt, then restart before re-download)

**What goes wrong.** This phone's own offline admissions (local_use) can still be deleted by recovery, so the same ticket can be admitted twice offline. RV2-F12's clearManifest() drops the meta but keeps local_use. On the next process start restore() returns at `dao.meta() ?: return` (line 372) without loading local_use into the overlay or setting eventId. The first refresh then calls reset(), where `dao?.meta()?.eventId != newEventId` is null != id, so clearAll() wipes local_use.

Scenario: Stored meta has an unreadable salt → restore() runs clearManifest() (entries+meta gone, local_use kept) → the full re-download fails (venue offline) → the OS kills the app → on restart restore() sees meta == null and returns → poll → download() → open.event.id != null → reset() → clearAll() deletes local_use → once a full manifest arrives, tickets admitted offline but not yet synced show VALID → a second offline scan of the same badge is green. This breaks GATE_APP_SPEC §8 'Recovery never deletes local_use'.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:316
```
val dao = storage.existing()?.manifest()
        if (dao?.meta()?.eventId != newEventId) dao?.clearAll()
        clearMemory()
```

**Suggested fix.** when meta is null, restore() should load local_use into the overlay and set eventId = wanted, and reset() should call clearAll() only when a meta for a different event exists; or keep a meta stub with the eventId in clearManifest().

### CR-02 A temporary Keystore failure is now treated as a lost key.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:110
- Finder candidate: F2
- Graded: Major — real defect on a less common path (error: transient Keystore failure)

**What goes wrong.** A temporary Keystore failure is now treated as a lost key. Android's keystore provider throws UnrecoverableKeyException('Failed to obtain information about key') for every keystore error except key-not-found and permanently-invalidated, including system errors that pass on a retry. isLost() therefore labels the database 'permanent' and offers Start clean at once. LegacyFileStore.read (isUndecryptable → `f.delete()`, LegacyFileStore.kt:61) also deletes the 0.2.x files automatically.

Scenario: Upgrade from 0.2.x with an unsynced queue; the first start after the update hits a transient keystore error in getEntry → LegacyFileStore.read deletes session.bin/scans.bin → the old install's offline admissions are gone with no prompt. For the event database, the same error yields passphrase() == null → StorageUnrecoverable → the screen says the key is lost and offers deletion immediately, although a retry would have opened it.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:110
```
// Vendor Keystores report a key they lost or invalidated this way, on every call (RV2-F07).
                e is java.security.UnrecoverableKeyException ||
                e is android.security.keystore.KeyPermanentlyInvalidatedException
```

**Suggested fix.** do not count a bare UnrecoverableKeyException as lost (only WrappingKeyMissing, AEADBadTag, KeyPermanentlyInvalidated), or at least never auto-delete legacy files on it and keep the 'transient' copy until retries fail.

### CR-03 On a small phone at a larger system font size, the Start clean confirmation can fall below the screen and cannot be tapped.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt:52
- Finder candidate: F3
- Graded: Major — real defect on a less common path (error state on small screen with large font)

**What goes wrong.** On a small phone at a larger system font size, the Start clean confirmation can fall below the screen and cannot be tapped. The Column is fillMaxSize with a weight spacer and no verticalScroll, unlike the sibling ScreenLockRequiredScreen. The 3-line title, the long Serbian body, the red warning and two buttons do not fit, and the last children are placed off-screen.

Scenario: A 360x640dp portrait-locked phone at 1.3x font scale, permanent key loss → the operator taps 'Počni iz početka' → warning plus 'Obriši i počni iz početka' plus Back no longer fit → the confirm button is clipped → the phone is stuck on the storage-unavailable screen with no way to start a new event.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt:52
```
var confirming by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(PasslifyColors.Background).safeDrawingPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(36.dp))
```

**Suggested fix.** add `.verticalScroll(rememberScrollState())` (keep the buttons at the bottom with a min-height layout) as ScreenLockRequiredScreen does.

### CR-04 A scan already waiting on the server when access is lost (gate window ended, code revoked) can still record an offline admission and sound green.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:141
- Finder candidate: F4
- Graded: Major — real defect on a less common path (concurrent: access lost while a scan is in flight)

**What goes wrong.** A scan already waiting on the server when access is lost (gate window ended, code revoked) can still record an offline admission and sound green. The new CR-67 check lets AccessLost through on purpose, and ServerAnswer.Unreachable then runs pipeline.decideOffline → recordAdmission → present(AllowedProvisional).

Scenario: Scan is in flight → watchExpiry fires accessLost(GATE_CLOSED) → the server call times out (Unreachable) → decideOffline admits provisionally → a queued admission and the 'let them in' tone for a gate that is already closed.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:141
```
// be written back or shown (CR-67). (Access lost keeps the event's data — not a close.)
                if (eventIdOf(sessionStore.state.value) != active.event.id) return@launch
                when (answer) {
```

**Suggested fix.** only continue when the session is still Open; on AccessLost, drop the answer (or show can't-verify) and skip the offline fallback.

### CR-05 If the first scan-log read fails while the session is Open (a transient SQLite error, not StorageUnavailable), pending stays 0 until the next 30 s tick or sync.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:305
- Finder candidate: F5
- Graded: Major — real defect on a less common path (error: failed first scan-log read)

**What goes wrong.** If the first scan-log read fails while the session is Open (a transient SQLite error, not StorageUnavailable), pending stays 0 until the next 30 s tick or sync. During that window the close dialog does not block, and AccessLostScreen lists no unsynced scans. closeEvent() never calls ensureLoaded(), so the operator can close and wipe a queue the store never loaded.

Scenario: Cold start: SessionStore reads the session, then LiveScanStore's scans().all() throws once → pending = 0 → the operator taps Close event within 30 s → the dialog does not warn → storage.destroy() deletes unsynced offline admissions.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:305
```
/** Loads the stored log and queue once; `false` while storage is unavailable or the read fails. */
    private fun ensureLoaded(): Boolean {
        if (loaded) return true
```

**Suggested fix.** make closeEvent (and the close dialog's blocking check) require a successful load, e.g. expose `loaded` and refuse or retry the close while it is false.

### CR-06 The unsynced-count hint file is written again after a close has deleted it.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:102
- Finder candidate: F6
- Graded: Major — real defect on a less common path (concurrent: close during a sync pass)

**What goes wrong.** The unsynced-count hint file is written again after a close has deleted it. recordUnsynced() ignores `closed`. destroy() resets lastHint to null, and the cancelled sync job's `finally { recount() }` (LiveScanStore.kt:249/288) runs after destroy and writes '0' back.

Scenario: Close event while a sync pass is running → wipe() cancels syncJob → destroy() deletes unsynced.count → the job's finally block runs recount() → unsynced.count reappears on disk after the wipe.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:102
```
@Synchronized
    fun recordUnsynced(count: Int) {
        if (count == lastHint) return
```

**Suggested fix.** return early from recordUnsynced when `closed` (and skip the write while no event exists).

### CR-07 This adds another top-level screen, which breaks the repo rule in CLAUDE.md.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:72
- Finder candidate: F8
- Rule: wt-gate:CLAUDE.md:72
- Rule text: Five screens and one modal.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** This adds another top-level screen, which breaks the repo rule in CLAUDE.md. Rule: CLAUDE.md (repo root) 'Five screens and one modal. If a feature doesn't help someone get through a door, it doesn't belong here.' Line: `is GateSession.StorageUnavailable -> StorageUnavailableScreen(`. GATE_APP_SPEC §9 lists it only as a 'Proposed exception — owner approval pending (CR-83)'.

Scenario: Breaks the CLAUDE.md rule 'Five screens and one modal' with a new blocking screen that is still awaiting owner approval.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:72
```
// The event's data is here but can't be opened: block — no code screen over it (RV2-F01).
        is GateSession.StorageUnavailable -> StorageUnavailableScreen(
            state = current,
```

**Suggested fix.** get the owner's approval and update the CLAUDE.md rule, or note the pending exception in the PR.

### CR-08 [gate] DEP-034 is used for two different items.

- Location: wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53
- Finder candidate: F10
- Graded: Major — real defect on a less common path (concurrent branches merging)

**What goes wrong.** [gate] DEP-034 is used for two different items. The gate branch still files its idempotency-key request as DEP-034, but the core branch (`fix/review-baseline-core`) already holds DEP-034 for the consumer follow-ups. Core's row says 'the gate branch renumbers its own item to DEP-038', admin-fixes.md:60 assumes DEP-034 is core's, and client-fixes.md takes DEP-039 'after … the gate item that must move off DEP-034'. The same number is also in gate-fixes.md:20,38,83, KNOWN_GAPS.md:39 and HANDOFF_LOG.md:25.

Scenario: The spec PRs merge (core first, as CHANGE_PROCESS requires), and the dependency table has two DEP-034 rows. ADMIN-T55 ('DEP-034 adaptations'), the core handoff ('DEP-034') and the gate handoff ('DEP-034 proposed') now point at different work, so backend may implement or close the wrong item.

**Evidence.** coordination/CROSS_PROJECT_DEPENDENCIES.md:53
```
| DEP-033 | **gate-app**, **admin-ui** | core-service | **Gate access codes — replace the Keycloak login for the native gate app** (user decision 2026-12-11; supersedes DEP-031). Organizer generates one-time codes (label, several at once), lists them with device + per-code scan counts, revokes; device redeems a code once (one code = one device) → event-scoped `pgd_` device token sent as `X-Passlify-Gate-Token` on the five scan endpoints; per-event gate window (default 180 min before start / 360 after end). | **RESOLVED** (2026-12-11, core-service `CORE-GATE-02`, V64): `POST /gate/redeem` (permitAll, 10/min per IP), `POST /gate/close`, token on `scan-manifest`/`scan`/`scan/batch`/`scan-summary`/`scans` (own event only, else 404; 401 `GATE_TOKEN_INVALID`/`GATE_TOKEN_REVOKED`/`GATE_CLOSED`); organizer `POST/GET /events/{id}/gate-codes`, `POST /gate-codes/{id}/revoke` (`MANAGE_COLLABORATORS`); `PATCH /events/{id}` `gateWindow`; scans carry `gateCodeId`/`gateCodeLabel`/`deviceName` (+ `codeId`/`deviceId` filters). | **gate-app:** wired (GATE-0009) — verify against :8081. **admin-ui:** build the codes screen + device/scan views (HANDOFF_LOG 2026-12-11). Shape: [`../domains/scanning/GATE_APP_INTEGRATION.md`](../domains/scanning/GATE_APP_INTEGRATION.md) "As implemented — gate access codes". |
| DEP-034 | **gate-app** | core-service | **Idempotency key on `POST /scan` and `POST /gate/redeem`.** A request the server committed whose response is lost (connection reset) can't be told apart from one that never arrived: the app falls back offline (a provisional admit that later syncs as a false double-entry conflict, or "can't verify" and then `ALREADY_USED` on the rescan), and a redeem can't be retried at all (`CODE_ALREADY_USED`). Proposal: an optional client-generated `clientScanId` (UUID) on `ScanRequest` — a repeat with the same id returns the stored verdict — and a `requestId` on `GateRedeemRequest` (same device + id → the same token). The app already stopped OkHttp's silent replays (review baseline CR-76, RV2-F09). | **PROPOSED** (2026-12-21) — future contract change, not built | Not a v1 blocker. `/scan/batch` is already idempotent on `clientScanId` (DEP-027) — reuse that rule. Source: [`../reviews/baseline-2026-12/gate-fixes.md`](../reviews/baseline-2026-12/gate-fixes.md) CR-76. |
```

**Suggested fix.** renumber the gate item to DEP-038 in all six places.

### CR-09 [gate] The gate docs now contradict each other on the data-loss path that CR-13 fixed.

- Location: wt-spec-gate:projects/passlify-gate-app/ARCHITECTURE.md:103
- Finder candidate: F12
- Graded: Major — real defect on a less common path (error: database can't be opened)
- Caused by: wt-spec-gate:GATE_APP_SPEC.md:342

**What goes wrong.** [gate] The gate docs now contradict each other on the data-loss path that CR-13 fixed. ARCHITECTURE.md (in the agent startup reading set) still says 'If the key cannot be unwrapped or does not open the file, the database is deleted and the app starts clean at the code screen'. The new GATE_APP_SPEC §8 says a failed open never falls back to code entry and never wipes automatically.

Scenario: A later gate session reads ARCHITECTURE.md as the design and brings back the 'delete and start clean' behaviour. A transient open failure then silently destroys the only record of the offline admissions.

**Evidence.** projects/passlify-gate-app/ARCHITECTURE.md:103
```
(`session/DeviceLock.kt`). Tables: `session` (event, door, device token), `manifest_entry`,
`local_use`, `scan_queue`. If the key cannot be unwrapped or does not open the file, the database is
deleted and the app starts clean at the code screen.
```

**Suggested fix.** rewrite this paragraph to match §8 (storage-unavailable state, Try again, Start clean only after confirmation). Update CURRENT_STATE.md's storage line too.

### CR-10 [gate] The redeem half of the idempotency proposal cannot be built as written.

- Location: wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53
- Finder candidate: F13
- Graded: Major — real defect on a less common path (error: redeem response lost)

**What goes wrong.** [gate] The redeem half of the idempotency proposal cannot be built as written. It asks that 'same device + id → the same token', but core stores only a hash of the device token (GateDeviceService `code.setTokenHash(SecretTokens.sha256Hex(token))`; GATE_APP_SPEC §10 'The server stores only hashes of codes and tokens'). It also names a DTO that does not exist: `GateRedeemRequest` is actually `RedeemGateCodeRequest`.

Scenario: Backend implements the row literally and starts keeping plaintext `pgd_` tokens so it can return 'the same token'. That is a security regression. Or it finds the row impossible and the item stalls.

**Evidence.** coordination/CROSS_PROJECT_DEPENDENCIES.md:53
```
| DEP-033 | **gate-app**, **admin-ui** | core-service | **Gate access codes — replace the Keycloak login for the native gate app** (user decision 2026-12-11; supersedes DEP-031). Organizer generates one-time codes (label, several at once), lists them with device + per-code scan counts, revokes; device redeems a code once (one code = one device) → event-scoped `pgd_` device token sent as `X-Passlify-Gate-Token` on the five scan endpoints; per-event gate window (default 180 min before start / 360 after end). | **RESOLVED** (2026-12-11, core-service `CORE-GATE-02`, V64): `POST /gate/redeem` (permitAll, 10/min per IP), `POST /gate/close`, token on `scan-manifest`/`scan`/`scan/batch`/`scan-summary`/`scans` (own event only, else 404; 401 `GATE_TOKEN_INVALID`/`GATE_TOKEN_REVOKED`/`GATE_CLOSED`); organizer `POST/GET /events/{id}/gate-codes`, `POST /gate-codes/{id}/revoke` (`MANAGE_COLLABORATORS`); `PATCH /events/{id}` `gateWindow`; scans carry `gateCodeId`/`gateCodeLabel`/`deviceName` (+ `codeId`/`deviceId` filters). | **gate-app:** wired (GATE-0009) — verify against :8081. **admin-ui:** build the codes screen + device/scan views (HANDOFF_LOG 2026-12-11). Shape: [`../domains/scanning/GATE_APP_INTEGRATION.md`](../domains/scanning/GATE_APP_INTEGRATION.md) "As implemented — gate access codes". |
| DEP-034 | **gate-app** | core-service | **Idempotency key on `POST /scan` and `POST /gate/redeem`.** A request the server committed whose response is lost (connection reset) can't be told apart from one that never arrived: the app falls back offline (a provisional admit that later syncs as a false double-entry conflict, or "can't verify" and then `ALREADY_USED` on the rescan), and a redeem can't be retried at all (`CODE_ALREADY_USED`). Proposal: an optional client-generated `clientScanId` (UUID) on `ScanRequest` — a repeat with the same id returns the stored verdict — and a `requestId` on `GateRedeemRequest` (same device + id → the same token). The app already stopped OkHttp's silent replays (review baseline CR-76, RV2-F09). | **PROPOSED** (2026-12-21) — future contract change, not built | Not a v1 blocker. `/scan/batch` is already idempotent on `clientScanId` (DEP-027) — reuse that rule. Source: [`../reviews/baseline-2026-12/gate-fixes.md`](../reviews/baseline-2026-12/gate-fixes.md) CR-76. |
```

**Suggested fix.** specify that a replay with the same device and requestId mints a fresh token and revokes the previous one, and use the real DTO name.

### CR-11 [gate] The same paragraph says 'Never an automatic wipe' and then specifies one: old 0.2.x files are 'deleted unread' once a new event's database exists.

- Location: wt-spec-gate:GATE_APP_SPEC.md:349
- Finder candidate: F16
- Graded: Major — real defect on a less common path (error: unreadable leftover 0.2.x files)

**What goes wrong.** [gate] The same paragraph says 'Never an automatic wipe' and then specifies one: old 0.2.x files are 'deleted unread' once a new event's database exists. LegacyImport.kt documents that those files can hold the unsynced queue, 'the only record that those people got in'.

Scenario: A phone carries unreadable 0.2.x files from event A, left over from before this fix, plus a database for event B. On start the app deletes A's queued admissions without reading them or telling anyone, while the spec says this never happens.

**Evidence.** GATE_APP_SPEC.md:349
```
failed retries is **Start clean** offered, and it deletes only after a confirmation that says how many
unsynced scans go with it (a plain count kept outside the database). Never an automatic wipe. Old 0.2.x
files are imported only into a database without a session; once a new event's database exists they are
```

**Suggested fix.** either say this is a deliberate automatic deletion and why (one event at a time), with the unsynced count logged or shown, or block in that case as well.

### CR-12 [gate][admin] Required companion docs were not updated.

- Location: wt-spec-gate:projects/passlify-gate-app/KNOWN_GAPS.md:28
- Finder candidate: F19
- Rule: wt-spec-gate:CLAUDE.md:50
- Rule text: When any repo's capability changes, update `coordination/INTEGRATION_STATUS.md`; for consumer-facing API changes, update `CHANGELOG.md` + `contracts/CONTRACT_CHANGELOG.md`.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** [gate][admin] Required companion docs were not updated. The gate project CLAUDE.md says 'When capability changes: update CHANGELOG.md, CURRENT_STATE.md, ACTIVE_WORK.md, and the shared INTEGRATION_STATUS.md'. The gate branch adds a new blocking storage-unavailable state, a camera lifecycle change and a CI change, but updates only ACTIVE_WORK and KNOWN_GAPS. Separately, the root CLAUDE.md says 'When any repo's capability changes, update coordination/INTEGRATION_STATUS.md', and CROSS_PROJECT_DEPENDENCIES 'How to add a dependency' step 2 asks the same. Neither branch touches INTEGRATION_STATUS.md, although the admin branch adds DEP-035–037 and the gate branch adds its DEP.

Scenario: This breaks the CLAUDE.md rules quoted above (gate project CLAUDE.md 'Keeping docs current'; root spec CLAUDE.md 'Rules for editing this repo').

**Evidence.** projects/passlify-gate-app/KNOWN_GAPS.md:28
```
\## Review baseline 2026-12 (GATE-RB1) — open
```

**Suggested fix.** add the gate CHANGELOG and CURRENT_STATE entries and the INTEGRATION_STATUS rows on both branches.

### CR-13 A paid or refunded order stops being re-read for its receipt or credit note long before 10 polls.

- Location: wt-admin:src/features/events/api/useOrders.ts:130
- Finder candidate: F24
- Graded: Major — real defect on a less common path (document issued slowly after payment)

**What goes wrong.** A paid or refunded order stops being re-read for its receipt or credit note long before 10 polls. TanStack calls the `refetchInterval` function on every render (`setOptions` in useBaseQuery) and on every query update (fetch start, success), and each call adds 1 to `polls.current`.

Scenario: An order is PAID with documentType FISCAL_RECEIPT and core issues the receipt after about 12 s. Each 3 s cycle makes at least 2 calls (fetch and success) plus re-renders, so polls passes 10 after about 3 refetches, roughly 9 s. Polling stops and the receipt only shows after a manual reload. If the organizer is typing elsewhere on the page, the re-renders can use up the budget before the first refetch.

**Evidence.** src/features/events/api/useOrders.ts:130
```
enabled: Boolean(orderId),
    refetchInterval: (q) => {
      if (!awaitingDocument(q.state.data)) {
```

**Suggested fix.** count real fetches instead, e.g. compare `q.state.dataUpdatedAt` or `q.state.fetchFailureCount` with the last one seen, or keep a per-order counter that only goes up in the queryFn.

### CR-14 Saving can be blocked with no message anywhere on screen.

- Location: wt-admin:src/features/events/tickets/TicketFormPage.tsx:484
- Finder candidate: F25
- Graded: Major — real defect on a less common path (error: invalid date left in a hidden field)

**What goes wrong.** Saving can be blocked with no message anywhere on screen. `DateTimeController` now writes `INVALID_DATE_TIME` into the form, and `dateTimeInput()` rejects it whether or not the field is still shown. If the field is then hidden, the marker stays. When the field mounts again, the text is rebuilt from `splitLocal('invalid')` and comes up empty, so no error shows. The same happens in QuickCreateForm.tsx:165-172: 'Remove end' sets hasEnd=false while endsAt is still 'invalid'.

Scenario: Ticket edit: tick 'custom validity', type 31.06.2027 in 'Valid from', then untick 'custom validity'. Save fails the refine with an empty message. onInvalid opens Advanced and looks for [aria-invalid=true], but the field isn't rendered. Nothing is saved and nothing explains why.

**Evidence.** src/features/events/tickets/TicketFormPage.tsx:484
```
<div className="grid gap-4">
                    <Field id="tt-vf" label={t('tickets.validFrom')} hint={keptHint(detail.data?.validFrom)} error={err.validFrom?.message}>
                      <DateTimeController control={control} name="validFrom" disabled={!canEdit} />
```

**Suggested fix.** when the toggle turns off, reset the hidden field to '' (or only check the marker when customValidity/hasEnd is on). When the field mounts with the marker as its value, show it as invalid.

### CR-15 An unparsable date blocks the save but no error appears if the field was never blurred.

- Location: wt-admin:src/components/ui/date-time-field.tsx:127
- Finder candidate: F26
- Graded: Major — real defect on a less common path (error: invalid date submitted with Enter)

**What goes wrong.** An unparsable date blocks the save but no error appears if the field was never blurred. `dateTimeInput()` uses message '', so `<Field>` shows no text and sets no aria-invalid. DateTimeField shows its own error only when `touched`, which is set on blur. Pressing Enter inside the field submits the form without a blur.

Scenario: PromoCodeFormPage: type '31.06.2027' in 'Valid until' and press Enter. handleSubmit fails on validUntil with message ''. RHF focuses the input that is already focused, no text or red border appears, and nothing is saved, so it looks like the button does nothing.

**Evidence.** src/components/ui/date-time-field.tsx:127
```
(dateText.trim() !== '' && !parseDateText(dateText)) || (withTime && timeText.trim() !== '' && !parseTimeText(timeText))
  const showInvalid = badText && touched
  const errorId = id ? `${id}-datetime-error` : undefined
```

**Suggested fix.** give the refine a real message (dateTime.errInvalid), or show the field's error when the form has been submitted (or always, once the text is bad).

### CR-16 A bad time typed with an empty date shows 'Enter a valid date and time' but still saves as 'no value'.

- Location: wt-admin:src/components/ui/date-time-field.tsx:117
- Finder candidate: F27
- Graded: Major — real defect on a less common path (empty date with a bad time)

**What goes wrong.** A bad time typed with an empty date shows 'Enter a valid date and time' but still saves as 'no value'. `emitFrom` returns emit('') whenever the date text is empty, before it looks at the time. `badText` does count the bad time, so the error shows while the form value is '' and passes `dateTimeInput()`.

Scenario: Ticket sales start: leave the date empty, type '25:00' in the time, blur. The field shows the invalid error, but Save goes through and sends no salesStartAt. This is the same 'saved as nothing' outcome CR-29 was meant to stop.

**Evidence.** src/components/ui/date-time-field.tsx:117
```
// CR-29: an emptied date is "no value"; a typed date or time that doesn't parse is not — the form must know.
    if (!dateStr.trim()) return emit('')
    const date = parseDateText(dateStr)
```

**Suggested fix.** if the date is empty but the time text is not, emit `invalidValue`.

### CR-17 A failed scan retries on its own while the QR is still in front of the camera.

- Location: wt-admin:src/features/events/checkin/useCheckIn.ts:88
- Finder candidate: F28
- Graded: Major — real defect on a less common path (error: failed scan with the QR still in frame)

**What goes wrong.** A failed scan retries on its own while the QR is still in front of the camera. onError takes the token out of `seenRef`, so the duplicate check no longer stops it. The camera pauses only for `cooldown` (1.4 s) or while the request is pending, then sees the same QR and sends it again.

Scenario: The network drops (or the user gets a 403) while a ticket sits in frame. Every ~1.4 s plus request time: POST /scan fails, the denied buzz plays, and the global MutationCache shows another error toast. This goes on until the ticket is moved away. If a check-in succeeded on the server but its response was lost, the auto-retry shows ALREADY_USED for a valid first entry.

**Evidence.** src/features/events/checkin/useCheckIn.ts:88
```
// CR-35: no verdict (network, 5xx, 403) — the operator must hear it, and may rescan at once.
          onError: () => {
            signalDenied()
```

**Suggested fix.** keep the token in the duplicate check for camera scans, or put it back with a short backoff. Allow an immediate retry only for manual input or an explicit Rescan action.

### CR-18 For a parked (REFUND_REQUIRED) payment, the refund dialog gives a limit below what will actually be refunded.

- Location: wt-admin:src/features/events/orders/OrderDetailParts.tsx:516
- Finder candidate: F29
- Graded: Major — real defect on a less common path (parked refund-required payment with a buyer fee)

**What goes wrong.** For a parked (REFUND_REQUIRED) payment, the refund dialog gives a limit below what will actually be refunded. The new `refundHintCap` branch shows `remainingMinor` (total minus buyer fee) whenever keptFeeMinor > 0. Only the 'fee kept' sentence checks `!parked.required`. Core refunds a parked payment in full (`refund(parked, parked.getAmountMinor())`).

Scenario: An EXPIRED order whose late bank payment is 2,400 RSD, including a 150 RSD buyer fee (event not cancelled), shows 'Refundable up to 2,250 RSD. Leave as is to refund all of it.' Core then refunds 2,400 RSD.

**Evidence.** src/features/events/orders/OrderDetailParts.tsx:516
```
: keptFeeMinor > 0
                  ? t('ordersV2.refundHintCap', { max: formatMoney(remainingMinor, currency) })
                  : t('ordersV2.refundHint', { total: formatMoney(order.totalMinor ?? 0, currency) }),
```

**Suggested fix.** when `parked.required`, show the full payment and skip the cap branch.

### CR-19 Confirming a payment on an order that has expired or was rejected now says the event was cancelled.

- Location: wt-admin:src/features/events/api/useOrders.ts:197
- Finder candidate: F30
- Graded: Major — real defect on a less common path (error: 409 INVALID_STATE for an expired order)

**What goes wrong.** Confirming a payment on an order that has expired or was rejected now says the event was cancelled. `problemContext: 'confirmPayment'` maps every 409 INVALID_STATE to 'The event was cancelled… Reject the payment instead'. Core uses the same code for 'Order is not awaiting payment (EXPIRED/CANCELLED/…)' in `confirmManualPayment`.

Scenario: A bank-transfer order times out to EXPIRED while the organizer has it open, and they press Confirm. The 409 INVALID_STATE toast says the event was cancelled and tells them to reject the payment, which is not possible for an expired order.

**Evidence.** src/features/events/api/useOrders.ts:197
```
// DEP-034: an order of a cancelled event can't be paid — 409 INVALID_STATE gets its own explanation.
    meta: { problemContext: 'confirmPayment' },
    mutationFn: async (): Promise<void> => {
```

**Suggested fix.** match the specific cause (e.g. check `detail` or `order.eventStatus`), or ask core for a dedicated code. Otherwise fall back to the generic copy.

### CR-20 The Archived tab can briefly list active events (or show the empty state), and they can be selected for bulk actions.

- Location: wt-admin:src/features/events/routes/EventsListPage.tsx:153
- Finder candidate: F31
- Graded: Major — real defect on a less common path (concurrent: two placeholder queries resolving out of order)

**What goes wrong.** The Archived tab can briefly list active events (or show the empty state), and they can be selected for bulk actions. Both `useEvents` calls use `keepPrevious` (keepPreviousData). Switching tabs or filters subtracts one query's new result from the other query's old placeholder.

Scenario: Go from 'All' to 'Archived'. Both queries start with the All tab's 12 rows as placeholder, so visible = 12 - 12 = [] and the 'no events' empty state flashes. The includeArchived=true (500) query returns first, so visible = all 500 minus the old 12 actives. Active events show under Archived until activeOnly loads. The same happens when changing the search on the Archived tab.

**Evidence.** src/features/events/routes/EventsListPage.tsx:153
```
error: withArchived.error ?? activeOnly.error,
        refetch: () => Promise.all([withArchived.refetch(), activeOnly.refetch()]),
      }
```

**Suggested fix.** while either query `isPlaceholderData`/`isFetching` on a new key, show loading (or keep the previous `visible`). Don't mix a new result with an old one.

### CR-21 After CR-30, times are typed in the event's time zone but the summaries next to them still use the browser's zone, so the two disagree.

- Location: wt-admin:src/features/events/communications/CommunicationsPage.tsx:218
- Finder candidate: F32
- Graded: Major — real defect on a less common path (browser zone differs from the event zone)

**What goes wrong.** After CR-30, times are typed in the event's time zone but the summaries next to them still use the browser's zone, so the two disagree. The schedule confirm dialog formats `zonedInputToIso(scheduledAt, tz)` with `formatDateTime` (browser zone). The waiting-room 'queue opens at' hint (WaitingRoomPage.tsx:232, `formatDateTime(opens)`) does the same next to a sale start typed in the event zone.

Scenario: Browser in Belgrade, event in London. Schedule an announcement for 20:00, and the confirm dialog says '20 Jul 2027, 21:00'. Set a waiting-room sale start of 10:00 with 30 min pre-queue, and the hint says the queue opens at 10:30, which reads as after the sale starts.

**Evidence.** src/features/events/communications/CommunicationsPage.tsx:218
```
{allAudience ? t('communications.audienceAll') : t('communications.segmented', { count: segmentIds.length })}
            {schedule && scheduledAt ? ` · ${formatDateTime(zonedInputToIso(scheduledAt, tz))}` : ''}
          </p>
```

**Suggested fix.** format these summaries with the event's timeZone (e.g. an Intl formatter given `timeZone: tz`) and show the zone.

### CR-22 Code that reads a date field's value treats the 'invalid' marker as a real date.

- Location: wt-admin:src/features/events/setup/SetupSections.tsx:249
- Finder candidate: F34
- Graded: Major — real defect on a less common path (error: invalid start date typed)

**What goes wrong.** Code that reads a date field's value treats the 'invalid' marker as a real date. The end-date calendar gets `min='invalid'`, and `ymd < 'invalid'` is always true, so every day is disabled. The superRefines compare strings, e.g. `'2027-…' <= 'invalid'`, which adds a wrong 'End must be after the start' on a valid end. QuickCreateForm.tsx:352 gets `defaultTime=''` from `addHoursLocal('invalid', -1)`, so picking a doors date gives '' and typing one gives INVALID. QuickCreateForm.tsx:176 shows 'ends around ' with no time.

Scenario: General setup: type '31.06.2027' as the start and open the end-date calendar. Every day is greyed out. Quick create: with an invalid start, the end field gets 'End must be after the start' although it is valid.

**Evidence.** src/features/events/setup/SetupSections.tsx:249
```
<Field id="endsAt" label={t('create.v3.endsAt')} required error={err.endsAt?.message}>
            <DateTimeController control={control} name="endsAt" disabled={!canEdit} min={startsAt ? startsAt.slice(0, 10) : undefined} />
          </Field>
```

**Suggested fix.** have the readers (or `watch`) treat `INVALID_DATE_TIME` as ''.

### CR-23 Under StrictMode in development, the reporting effect runs twice, so every route error is sent to Sentry twice when a DSN is set.

- Location: wt-admin:src/components/feedback/RouteError.tsx:19
- Finder candidate: F37
- Graded: Major — real defect on a less common path (error raised before the SDK loads)

**What goes wrong.** Under StrictMode in development, the reporting effect runs twice, so every route error is sent to Sentry twice when a DSN is set. Errors raised before `initSentry` finishes its dynamic import are dropped silently (`sdk` is still null).

Scenario: Dev build with VITE_SENTRY_DSN set: a render error on a route creates two identical Sentry events.

**Evidence.** src/components/feedback/RouteError.tsx:19
```
useEffect(() => {
    if (isRouteErrorResponse(error) || (apiError && apiError.status < 500)) return
    reportError(error)
```

**Suggested fix.** don't report the same error object twice (e.g. a WeakSet), and buffer errors until the SDK is ready if early errors matter.

### CR-24 Every visit or filter change on the Archived tab now asks for two pages of 500 events.

- Location: wt-admin:src/features/events/routes/EventsListPage.tsx:74
- Finder candidate: F38
- Graded: Major — real defect on a less common path (organizer with more than 500 events)

**What goes wrong.** Every visit or filter change on the Archived tab now asks for two pages of 500 events. Core works out per-event stats for each page. Results are cut off with no notice past 500, and sorts with ties (startsAt/name) can order rows differently in the two queries, so an active event near the cut can look archived.

Scenario: An organizer with 600 events sees only the archived events among the first 500 sorted rows, and the count claims that is all of them. Two 500-row list+stats requests run on each tab open.

**Evidence.** src/features/events/routes/EventsListPage.tsx:74
```
*/
const ARCHIVE_PAGE_SIZE = 500
const SEARCH_DEBOUNCE_MS = 300
```

**Suggested fix.** treat this as temporary until DEP-035. Add an id tie-breaker to the sort, and show a note when the result reaches ARCHIVE_PAGE_SIZE.

### CR-25 The gate branch files its idempotency-key proposal as DEP-034, but the core branch already uses DEP-034 for its consumer follow-ups, so after both merge one ID names two items.

- Location: wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:53
- Finder candidate: F40
- Graded: Major — real defect on a less common path (concurrent branches merging)

**What goes wrong.** The gate branch files its idempotency-key proposal as DEP-034, but the core branch already uses DEP-034 for its consumer follow-ups, so after both merge one ID names two items. The core branch's DEP-034 row says the gate branch renumbers its item to DEP-038, and the client branch numbered its own item DEP-039 on that basis, but the gate branch never renumbered. The same ID also appears in the gate branch's coordination/HANDOFF_LOG.md:25, projects/passlify-gate-app/ACTIVE_WORK.md:8, projects/passlify-gate-app/KNOWN_GAPS.md:39 and reviews/baseline-2026-12/gate-fixes.md:20, 38 and 83.

Scenario: Core merges first with DEP-034 = 'review baseline core fixes, consumer follow-ups (admin-ui, client-ui)'. The gate branch then adds a second DEP-034 row = 'idempotency key on POST /scan and /gate/redeem'. The handoff log, KNOWN_GAPS and gate-fixes CR-76 then point to an ID whose first row is a different item. Backend could close the wrong one, and the client's DEP-039 note ('after the gate item that must move off DEP-034, likely DEP-038') no longer matches.

**Evidence.** coordination/CROSS_PROJECT_DEPENDENCIES.md:53
```
| DEP-033 | **gate-app**, **admin-ui** | core-service | **Gate access codes — replace the Keycloak login for the native gate app** (user decision 2026-12-11; supersedes DEP-031). Organizer generates one-time codes (label, several at once), lists them with device + per-code scan counts, revokes; device redeems a code once (one code = one device) → event-scoped `pgd_` device token sent as `X-Passlify-Gate-Token` on the five scan endpoints; per-event gate window (default 180 min before start / 360 after end). | **RESOLVED** (2026-12-11, core-service `CORE-GATE-02`, V64): `POST /gate/redeem` (permitAll, 10/min per IP), `POST /gate/close`, token on `scan-manifest`/`scan`/`scan/batch`/`scan-summary`/`scans` (own event only, else 404; 401 `GATE_TOKEN_INVALID`/`GATE_TOKEN_REVOKED`/`GATE_CLOSED`); organizer `POST/GET /events/{id}/gate-codes`, `POST /gate-codes/{id}/revoke` (`MANAGE_COLLABORATORS`); `PATCH /events/{id}` `gateWindow`; scans carry `gateCodeId`/`gateCodeLabel`/`deviceName` (+ `codeId`/`deviceId` filters). | **gate-app:** wired (GATE-0009) — verify against :8081. **admin-ui:** build the codes screen + device/scan views (HANDOFF_LOG 2026-12-11). Shape: [`../domains/scanning/GATE_APP_INTEGRATION.md`](../domains/scanning/GATE_APP_INTEGRATION.md) "As implemented — gate access codes". |
| DEP-034 | **gate-app** | core-service | **Idempotency key on `POST /scan` and `POST /gate/redeem`.** A request the server committed whose response is lost (connection reset) can't be told apart from one that never arrived: the app falls back offline (a provisional admit that later syncs as a false double-entry conflict, or "can't verify" and then `ALREADY_USED` on the rescan), and a redeem can't be retried at all (`CODE_ALREADY_USED`). Proposal: an optional client-generated `clientScanId` (UUID) on `ScanRequest` — a repeat with the same id returns the stored verdict — and a `requestId` on `GateRedeemRequest` (same device + id → the same token). The app already stopped OkHttp's silent replays (review baseline CR-76, RV2-F09). | **PROPOSED** (2026-12-21) — future contract change, not built | Not a v1 blocker. `/scan/batch` is already idempotent on `clientScanId` (DEP-027) — reuse that rule. Source: [`../reviews/baseline-2026-12/gate-fixes.md`](../reviews/baseline-2026-12/gate-fixes.md) CR-76. |
```

**Suggested fix.** rename the gate item to DEP-038 in all of these places.

### CR-26 Every offline admission now writes a file on the main thread before its verdict is shown.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:144
- Finder candidate: F7
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** Every offline admission now writes a file on the main thread before its verdict is shown. recordAdmission() → recount() → storage.recordUnsynced(), which is @Synchronized on GateStorage (the same lock as db()/existing()), runs inside pipeline.submit(). The write happens whenever pending changes, which is every offline admit.

Scenario: Offline at a busy door: each green scan does a File.writeText on the main thread, waiting on the GateStorage lock, before the provisional verdict renders. That is added latency and lock contention inside the verdict budget.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:144
```
}
        recount()
    }
```

**Suggested fix.** post the hint write off the scan path (e.g. scope.launch(Dispatchers.IO)) or after show().

### CR-27 The KDoc of screenLockRequired now stops mid-sentence: 'The debug build's in-memory demo'.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:134
- Finder candidate: F9
- Graded: Minor — readability

**What goes wrong.** The KDoc of screenLockRequired now stops mid-sentence: 'The debug build's in-memory demo'. The edit dropped 'night (fake names) is exempt too.'

Scenario: Documentation only: the reason the demo is exempt from the screen-lock rule is no longer stated.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:134
```
* exempt: it only lists unsynced scans for hand-over and can close; so is storage unavailable, which shows
 * no event data at all. The debug build's in-memory demo
 */
```

**Suggested fix.** restore the end of the sentence.

### CR-28 [gate] The new §8 paragraph contradicts itself.

- Location: wt-spec-gate:GATE_APP_SPEC.md:351
- Finder candidate: F15
- Graded: Minor — readability

**What goes wrong.** [gate] The new §8 paragraph contradicts itself. It offers Start clean, which deletes the event database, and then says 'Recovery never deletes `local_use` (this device's admissions) of the event that is open'. `local_use` lives in that database.

Scenario: An implementer follows the 'never deletes local_use' sentence and preserves or partially deletes the file on Start clean. Or a reviewer flags the confirmed Start clean as a spec violation.

**Evidence.** GATE_APP_SPEC.md:351
```
files are imported only into a database without a session; once a new event's database exists they are
deleted unread, and while they can't be read the app blocks the same way. Recovery never deletes
`local_use` (this device's admissions) of the event that is open.
```

**Suggested fix.** limit the sentence to the manifest recovery it describes (CR-68: drop only entries and meta), or say that Start clean is the single, confirmed exception.

### CR-29 [admin] The ADMIN-T55 row uses status `IN_REVIEW`, which is not an allowed status.

- Location: wt-spec-gate:projects/passlify-admin-ui/ACTIVE_WORK.md:8
- Finder candidate: F20
- Graded: Minor — naming
- Caused by: wt-spec-admin:projects/passlify-admin-ui/ACTIVE_WORK.md:8

**What goes wrong.** [admin] The ADMIN-T55 row uses status `IN_REVIEW`, which is not an allowed status. coordination/PARALLEL_WORK_RULES.md 'Statuses' allows only `PLANNED · IN_PROGRESS · BLOCKED · READY_FOR_REVIEW · COMPLETED · ABANDONED`.

Scenario: A session filtering ACTIVE_WORK for READY_FOR_REVIEW or IN_PROGRESS rows misses ADMIN-T55.

**Evidence.** projects/passlify-admin-ui/ACTIVE_WORK.md:8
```
|---|---|---|---|---|---|---|---|---|---|---|
| ADMIN-T54 | BATCH-5 fees: platform-admin "Naknade" card (two switches, worked example, last change), organizer read-only line, fee lines in order detail + refund remaining | batch-5 fees session | main | COMPLETED | `features/admin/OrgFeeSettingsCard*`, `features/organization/OrganizationFeesSection*`, `features/events/orders/OrderDetailParts` | consumes BATCH-5 fee-settings + `OrderResponse.fees` | core BATCH-5 | 2026-12-20 | 2026-12-20 | `f757f0e` `29ff054` |
| ADMIN-T53 | Batch 4 console: organization logo (upload / preview / replace / remove), optional venue postal code, "Mapa sektora" editor (image, rectangle + polygon zones, linked ticket types, preview, undo) | batch-4 session | main | COMPLETED | `features/organization/*`, `features/events/venue-map/*`, i18n | consumer only (`pnpm gen:api`) | CORE-BATCH-4 | 2026-12-20 | 2026-12-20 | CHANGELOG ADMIN-0089 (admin `6fc9c50` `f300ff2` `a2d2915` `3bf1c40` `c8bff92`). |
```

**Suggested fix.** use `READY_FOR_REVIEW`, or `IN_PROGRESS` as the gate row does while the Wiser review and PR are pending.

### CR-30 [gate][admin] Several edited files keep their old 'Last updated' stamps.

- Location: wt-spec-gate:coordination/CROSS_PROJECT_DEPENDENCIES.md:3
- Finder candidate: F21
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** [gate][admin] Several edited files keep their old 'Last updated' stamps. Gate branch: CROSS_PROJECT_DEPENDENCIES.md (2026-12-12, though a DEP row was added; the admin branch did bump it), GATE_APP_SPEC.md, domains/scanning/GATE_APP_INTEGRATION.md and projects/passlify-gate-app/CLAUDE.md (all 2026-12-12). Admin branch: projects/passlify-admin-ui/ACTIVE_WORK.md (2026-12-20, with a new 2026-12-21 row).

Scenario: A session uses the stamps to decide what to re-read on sync and skips these files.

**Evidence.** coordination/CROSS_PROJECT_DEPENDENCIES.md:3
```
`Last updated: 2026-12-12`
```

**Suggested fix.** bump them to 2026-12-21.

### CR-31 [gate] The gate handoff line is addressed only to →backend.

- Location: wt-spec-gate:coordination/HANDOFF_LOG.md:25
- Finder candidate: F23
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** [gate] The gate handoff line is addressed only to →backend. This change also opens four owner questions (Q-033–Q-036) and leaves CR-74, CR-82 and CR-83 open pending an owner decision. The admin and core lines in the same log include →owner.

Scenario: The owner reads the shared inbox, sees nothing addressed to him from the gate branch, and the decisions the gate PR waits on stay unanswered.

**Evidence.** coordination/HANDOFF_LOG.md:25
```
|------|-----|------|---------------|
| 2026-12-21 | →backend | gate | **DEP-034 proposed** — optional idempotency key on `POST /scan` (`clientScanId`) and `POST /gate/redeem` (`requestId`); not needed for v1. Also pinned in `GATE_APP_INTEGRATION.md` §B3: `ticketTypes` is the full current list on every manifest response, delta included (already true in core — keep it). Review baseline gate fixes, branch `fix/review-baseline-gate`. |
| 2026-12-21 | →backend, →admin, →client, →gate, →owner | coordinator | **New change process — read [CHANGE_PROCESS.md](CHANGE_PROCESS.md) before your next change** (ADR-0011, branch `chore/change-process` in all five repos). Never commit to `main` again: spec in passlify-spec → Spec Kit full cycle (now set up in core, admin, client too; constitution in `.specify/memory/`) → `feat/`/`fix/`/`chore/` branch → `/wiser-code-review:review` PASS → CI green → PR from `.github/pull_request_template.md` → the owner merges. Admin + client CI now run `pnpm test:coverage` with a floor. Owner: push `main`, merge the five `chore/change-process` PRs, then run `operations/scripts/protect-main.sh`. |
```

**Suggested fix.** add →owner and name Q-033–Q-036 and the open phone checks.

### CR-32 The fixed Passlify/processor fees are now labelled with the currency of the first worked example, but `Rates` has no currency.

- Location: wt-admin:src/features/admin/OrgFeeSettingsCard.tsx:34
- Finder candidate: F35
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** The fixed Passlify/processor fees are now labelled with the currency of the first worked example, but `Rates` has no currency. If core sets these fixed amounts in one currency (RSD), an organization whose example is in EUR sees the amount labelled EUR.

Scenario: Example currency EUR, feeFixedMinor 3000 configured as 30 RSD. The hint shows '30 EUR' instead of '30 RSD'.

**Evidence.** src/features/admin/OrgFeeSettingsCard.tsx:34
```
// currency of core's worked example (RSD when there is none).
  const feeCurrency = s.examples?.find((e) => e.currency)?.currency ?? 'RSD'
  const pct = (bps?: number) => formatNumber((bps ?? 0) / 100)
```

**Suggested fix.** check how core defines feeFixedMinor/processorFixedMinor. Prefer a currency field from core (CLAUDE.md: money = minor units + currency) over guessing.

### CR-33 The 'image on another host is blocked' hint never shows if `env.apiBaseUrl` is relative or empty (same-origin proxy setups).

- Location: wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:307
- Finder candidate: F36
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** The 'image on another host is blocked' hint never shows if `env.apiBaseUrl` is relative or empty (same-origin proxy setups). `new URL(env.apiBaseUrl)` throws inside the try, and the catch returns false for every URL.

Scenario: Deployment with VITE_API_BASE_URL='' or '/'. A lineup image from https://cdn.example.org gets no warning, and the event page still shows initials.

**Evidence.** src/features/events/setup/programme/ProgrammeCard.tsx:307
```
const origin = new URL(url, window.location.href).origin
    return origin !== window.location.origin && origin !== new URL(env.apiBaseUrl).origin
  } catch {
```

**Suggested fix.** resolve it against window.location (`new URL(env.apiBaseUrl, window.location.href)`). Check which apiBaseUrl values are deployed.

### CR-34 BANK_DETAILS_PENDING is detected by matching /awaiting approval/ against core's English `detail` text, in problemCopy.ts and readinessMessages.ts:43, instead of a stable machine code.

- Location: wt-admin:src/lib/problemCopy.ts:21
- Finder candidate: F39
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** BANK_DETAILS_PENDING is detected by matching /awaiting approval/ against core's English `detail` text, in problemCopy.ts and readinessMessages.ts:43, instead of a stable machine code. Rewording or translating the core message quietly brings back the wrong 'add bank details' copy and link.

Scenario: Core changes the message to 'is pending approval'. Organizers with a changed account are again told to add bank details they already added.

**Evidence.** src/lib/problemCopy.ts:21
```
*/
function copyKey(error: Pick<ApiError, 'code' | 'detail'>, context?: string): string | null {
  if (!error.code) return null
```

**Suggested fix.** ask core for a distinct code or param (record a DEP) and drop the text match.

### CR-35 On the admin branch, the bug spec's 'Source: [full.md](full.md)' link is broken because reviews/baseline-2026-12/full.md does not exist there.

- Location: wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:3
- Finder candidate: F41
- Graded: Minor — readability

**What goes wrong.** On the admin branch, the bug spec's 'Source: [full.md](full.md)' link is broken because reviews/baseline-2026-12/full.md does not exist there. The core, client and gate branches all carry the same full.md (blob 4c05902); the gate branch added it for exactly this reason (RV2-F19), but the admin branch did not, and line 9's link to core-fixes.md is broken the same way.

Scenario: A reviewer or the owner opens admin-fixes.md on fix/review-baseline-admin (or its PR) and follows the Source link. The file is missing, so the CR-06…CR-44 claims the spec's decisions rest on can't be checked from this branch, and the link stays broken if admin merges before the others.

**Evidence.** reviews/baseline-2026-12/admin-fixes.md:3
```
`Last updated: 2026-12-21` · Source: [full.md](full.md) (Wiser review of `main`, 2026-12-21) ·
Implementing repo: `passlify-admin-ui`, branch `fix/review-baseline-admin`, Spec Kit folder
```

**Suggested fix.** add full.md to the admin branch as the gate branch did, and mark the core-fixes.md link as on another branch or drop it.

### CR-36 The CR-07 row says ticket category is a field 'which the form does not edit', but the admin form does edit it.

- Location: wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:18
- Finder candidate: F42
- Graded: Minor — readability

**What goes wrong.** The CR-07 row says ticket category is a field 'which the form does not edit', but the admin form does edit it. TicketFormPage.tsx:522 renders a category input bound to categoryCode, and line 231 sends '' on edit when it is emptied; the baseline review's CR-07 also lists clearing the category as an affected case.

Scenario: Someone reading the bug spec concludes category clearing is out of scope and skips it when checking CR-07, or later removes the '' path as dead code. That brings back the 'Saved but nothing changed' bug for category.

**Evidence.** reviews/baseline-2026-12/admin-fixes.md:18
```
| CR-06 | The "Archived" tab lists archived events only (row and bulk Archive actions stay hidden there, as all rows are archived). List rows (`EventSummary`) carry no `archived` flag, so until core has an archived-only filter the tab reads one page of 500 with and one without archived events (same filters) and shows the difference; "showing 1–n of n" counts what it shows. Exact up to 500 events per list. | Fix in the UI now; **DEP-035** asks core for `archived=true` (archived only) on `GET /events` (or `archived` on `EventSummary`) so paging is exact. |
| CR-07 | Text fields that core already clears with an empty string are sent as `""` when the organizer empties them: ticket description (and category, which the form does not edit), promo description, event description (`descriptionHtml: ""`). Fields core keeps when they are `null` — ticket **quantity** (Unlimited), **sales start/end**, **validity window**; promo **validity window**, **max redemptions**, **max per order** — cannot be cleared on edit: the form says so next to the field ("can't be removed once saved — set another value") and refuses to save a cleared value (no silent "Saved"). The event **capacity** already clears through `clearCapacity`. | Fix (text fields) + disabled clearing with a UI hint (the rest). **DEP-036** asks core for explicit clear flags (as `clearCapacity`) on `UpdateTicketTypeRequest` and `UpdatePromoCodeRequest`; when it lands the console enables clearing. |
| CR-08 | The JWT payload is decoded as UTF-8, so `Jelena Novaković` shows correctly in the avatar, menus and Home greeting. | Fix. |
```

**Suggested fix.** say that the form edits category and clears it with '' on edit, which core honours (TicketTypeService sets a non-null categoryCode).

### CR-37 The spec contradicts itself about remaining seats.

- Location: wt-spec-admin:reviews/baseline-2026-12/admin-fixes.md:38
- Finder candidate: F43
- Graded: Minor — readability

**What goes wrong.** The spec contradicts itself about remaining seats. This row says the console's remainingSeats needs no change because it 'only combines server figures… and matches the sellable limit'. Yet DEP-037 (CROSS_PROJECT_DEPENDENCIES.md:55, line 57 here and the CR-36 row) asks core for a server TicketCapacitySummaryResponse.remainingSeats because the console computes it, and core's TicketCapacitySummaryResponse has no such field today.

Scenario: Backend reads DEP-037 and builds remainingSeats, while admin-ui reads this row as 'no change' and never switches to the new field. Or the reverse: backend skips the field as unnecessary.

**Evidence.** reviews/baseline-2026-12/admin-fixes.md:38
```
| CR-44 | The fee card formats percentages, the fixed fee and the last-change time in the console language; the fixed fee uses the currency of core's worked example (RSD when there is none — `Rates` has no currency). | Fix. |
| "remaining seats" (CR-36 note) | `remainingSeats` stays as is: it only combines server figures (`configuredInventory − committedAttendance`, or `remainingCapacity`) and matches the sellable limit. | No change; part of **DEP-037**. |
```

**Suggested fix.** either remove remainingSeats from DEP-037, or say here that the console computation is a stopgap until DEP-037 lands.

### CR-38 The new §8 paragraph contradicts itself.

- Location: wt-spec-gate:GATE_APP_SPEC.md:352
- Finder candidate: F44
- Graded: Minor — readability

**What goes wrong.** The new §8 paragraph contradicts itself. It says 'Start clean' deletes the event database (which holds local_use) after a confirmation, then ends with 'Recovery never deletes local_use (this device's admissions) of the event that is open'. When the database can't be opened, it is unclear whether Start clean counts as recovery and whether the event is still 'open', so the rule can be read either way.

Scenario: An implementer following the last sentence keeps local_use on Start clean, so a corrupt or unreadable file can never be fully cleared. Or they follow the earlier sentence, and a later reviewer flags a spec violation for code that is correct.

**Evidence.** GATE_APP_SPEC.md:352
```
deleted unread, and while they can't be read the app blocks the same way. Recovery never deletes
`local_use` (this device's admissions) of the event that is open.
```

**Suggested fix.** limit the last sentence to manifest/salt recovery (CR-68), or say explicitly that Start clean is the one confirmed exception.

### CR-39 The file's numbering note still says the gate app uses Q-020–Q-025, 'listed in GATE_APP_SPEC.md §15'.

- Location: wt-spec-gate:coordination/DECISIONS_NEEDED.md:7
- Finder candidate: F45
- Graded: Minor — readability

**What goes wrong.** The file's numbering note still says the gate app uses Q-020–Q-025, 'listed in GATE_APP_SPEC.md §15'. This change adds four more gate questions (Q-033–Q-036) that are not in §15; only the 'next free number' was bumped to Q-037.

Scenario: A gate session looks up its open owner questions in GATE_APP_SPEC.md §15, as the note directs. It sees only Q-020–Q-025 and misses Q-033 (the CR-82 token exception) and Q-034 (the CR-83 screens exception), the approvals the proposed spec exceptions depend on.

**Evidence.** coordination/DECISIONS_NEEDED.md:7
```
that are already made. **Q numbers are global across the whole project — check this file before
claiming one.** (Q-005–Q-008 were the traffic-analytics decisions, Q-009/Q-010 box-office and
waitlist, Q-011 invoicing; the gate app uses Q-020–Q-025, listed in [`../GATE_APP_SPEC.md`](../GATE_APP_SPEC.md) §15.
```

**Suggested fix.** update the note to name Q-033–Q-036 as gate questions kept in this file, or add them to GATE_APP_SPEC.md §15.

### CR-40 The 'Last updated' ID list now starts '(ADMIN-0091) (ADMIN-0089)' and skips ADMIN-0090, even though the ADMIN-0090 entry (BATCH-5 fees) is just below.

- Location: wt-spec-admin:projects/passlify-admin-ui/CHANGELOG.md:6
- Finder candidate: F46
- Graded: Minor — readability

**What goes wrong.** The 'Last updated' ID list now starts '(ADMIN-0091) (ADMIN-0089)' and skips ADMIN-0090, even though the ADMIN-0090 entry (BATCH-5 fees) is just below. The gap predates this change, but the line was rewritten without fixing it.

Scenario: Anyone scanning the header for the latest IDs, for example to pick the next number or to check that BATCH-5 is recorded, sees no ADMIN-0090.

**Evidence.** projects/passlify-admin-ui/CHANGELOG.md:6
```
> [`../../coordination/GLOBAL_CHANGELOG.md`](../../coordination/GLOBAL_CHANGELOG.md).
> `Last updated: 2026-12-21` (ADMIN-0091) (ADMIN-0089) (ADMIN-0088) (ADMIN-0087) (ADMIN-0086) (ADMIN-0085) (ADMIN-0084) (ADMIN-0083) (ADMIN-0082) (ADMIN-0080) (ADMIN-0079) (ADMIN-0078) (ADMIN-0077) (ADMIN-0076) (ADMIN-0075) (ADMIN-0074) (ADMIN-0073) (ADMIN-0072) (ADMIN-0070) (ADMIN-0069) (ADMIN-0068) (ADMIN-0067) (ADMIN-0066) (ADMIN-0065) (ADMIN-0064) (ADMIN-0063) (ADMIN-0062) (ADMIN-0061) (ADMIN-0060)
```

**Suggested fix.** insert (ADMIN-0090) between 0091 and 0089.

## Outside the change

Candidates in files the change did not touch, with no changed line named as their cause. They do not count towards the status.

- F33 — wt-admin:src/features/events/api/useTicketTypes.ts:151 — One case of the CR-34 problem was not fixed: `usePricePreview` still uses `placeholderData: (prev) => prev`, which carries data across events. Fix: use `sameEventPrevious(eventId)` like the other event-scoped hooks.

## Reviewed

| Repository | Remote | Path | Branch | Base | Head | Fingerprint |
|---|---|---|---|---|---|---|
| wt-gate | https://github.com/cune7/passlify-gate-app.git | ../wt-gate | fix/review-baseline-gate | 8fc5779711ab21492bd44b3c40e52bbb636656e0 | dc1216f082e7408034dca5c2881305f6f2b595e9 | sha256:744a58d0b45a4c334c8687f8e802148040c5f47049cb5bb9aaec83bebf0766c6 |
| wt-spec-gate | https://github.com/cune7/passlify-spec.git | ../wt-spec-gate | fix/review-baseline-gate | 08c4fbaeb05a9d58044fdee36b545b6ef50b4f67 | 80e676afe1522dd7619174ba703fe81a371560f1 | sha256:f7481a5b405304ab2ac05e87e8cea2f4008ff750f7954afcc15983355c7b5733 |
| wt-admin | https://github.com/cune7/passlify-admin-ui.git | . | fix/review-baseline-admin | 8982f7f035dcffa26b260c48aca5e1d18704ec57 | b544b2fedf366a948b5f600a6e011758e8f7e646 | sha256:49c74d3c607ac54bb812412822736d3fc570c471ee56541e906c98dd8ca25596 |
| wt-spec-admin | https://github.com/cune7/passlify-spec.git | ../wt-spec-admin | fix/review-baseline-admin | 08c4fbaeb05a9d58044fdee36b545b6ef50b4f67 | a560a30a8db19d930f8f63b54d724a5cfbffdfae | sha256:f226da2038b1f2925478e36310789d4c40f6be67b883ca3f121203656dc3b760 |

- Excluded: none
- Reviewer: opus requested, claude-opus-5-5 ran; effort xhigh
- Finder candidates: 46
- Dropped candidates: 
  - F11 — reviews/baseline-2026-12/admin-fixes.md:28 — outside the target
  - F14 — reviews/baseline-2026-12/admin-fixes.md:3 — outside the target
  - F17 — reviews/baseline-2026-12/admin-fixes.md:18 — outside the target
  - F18 — reviews/baseline-2026-12/admin-fixes.md:47 — outside the target
  - F22 — reviews/baseline-2026-12/admin-fixes.md:21 — outside the target

### Reviewed paths

| Repository | Path | Blob |
|---|---|---|
| wt-gate | .github/workflows/ci.yml | 33d9ac981e3a5b186ce6e413e714dcb060000cbe |
| wt-gate | README.md | 206ff121877db6d77535b7eb609d6ac610df62c3 |
| wt-gate | api/build.gradle.kts | aeaf7f081e3842a940c305f8dcd6cb963af6c1ce |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/ApiPinning.kt | 34ca79449f4ca625c3817d91798125ddf7f3ab6a |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt | c2e1288f304ee26d795e81d6635fa4b5e911f248 |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateMappers.kt | a00f5f6e12a73a361bf2b9943b4507526eaf606d |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/ScanMapper.kt | 298bbe6e9c88e569429493526b703f0e101983c9 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/ApiPinningTest.kt | 45ab447578a09cbb3411b510fcb5bfaad37e39d7 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateApiClientTest.kt | 369709dace05aa57cbc0ded8c3b790b0e60f5cb2 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateMappersTest.kt | 51ff4643e9d28609e0c4b5ade6942d19ed7e357b |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/MapperEdgeCasesTest.kt | 1f000f626f6ebd5e0613bfbbf3455317b122eabd |
| wt-gate | app/src/androidTest/kotlin/com/passlify/gate/storage/DaoTest.kt | dc3fd226381c3d9942e811cbf7e649558564a4e9 |
| wt-gate | app/src/androidTest/kotlin/com/passlify/gate/storage/GateStorageTest.kt | c3a14dd081a8a00587bed1ff687b64d25406b593 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/di/AppModule.kt | 4a35fd231653a0d6b16312168afa767ce3797ecc |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/GateApiFactory.kt | 3f07c1ce64ae9860dbf3cbca1ede572373f228c3 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt | a6d311bf9c73c20a1e060dd2971f53cf2be6ffe3 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt | 4888436baa880693f3571cb95c1000ad13d8f3b9 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt | fb6c9b33dec9ca83cf68aba6174968efc5848206 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt | 6c0689f1290b8caa2a70745fe5a93cb4950db91d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt | 5b57f720cd779fdf4da28946c75e5ede57dc8d13 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt | 647de94d77304e88fa84fb7691dc634d0b7fcd4f |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt | 2dc8c6ff98cf6f6b6f5c27bada57fc126b759989 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt | 0bd72319172b1fa0113d9c2e7b21280d7786715f |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt | 3a199b18161a60d73735355c22ff1e576785feac |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/Rows.kt | a7b94bdb18c8720fbef6ff3bce54e2219d9026dd |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt | 5f46d9fce6725e4327faf1b3950095e84722b4f1 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt | c3bfe898a19911e8c61443fa49b2a818de3d7cc1 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt | 467f6029cb183e402115c9cb13037d67ca13c6f9 |
| wt-gate | app/src/main/res/values-b+sr+Latn/strings.xml | 5c450ef166e8e0a2a4b5c6fc36cc53f75cf61dd0 |
| wt-gate | app/src/main/res/values-sr/strings.xml | 5c450ef166e8e0a2a4b5c6fc36cc53f75cf61dd0 |
| wt-gate | app/src/main/res/values/strings.xml | 59d542dcac6d2d90abca4edb37acebea1dcf0b07 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt | 853f22d6d882b47418f62515cd86186cc6ac0fee |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveTicketManifestTest.kt | 68703bd06b62e1bab53e42252a319d258f19a03a |
| wt-gate | app/src/test/kotlin/com/passlify/gate/session/SessionStoreTest.kt | 40d3d76476d8a7eb8ca26e2d96e35862d804eb6a |
| wt-gate | app/src/test/kotlin/com/passlify/gate/storage/GateStorageRecoveryTest.kt | 9ec14393eaf8d18bcbe9492b2ecfc2c63c01dce1 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/testing/FakeStorage.kt | 811bcf9e6ba66abaada65a50e23236f12494adff |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/scanner/ScannerViewModelTest.kt | df2c3b6efb4cfcf6a6e972ce1c92521b5dfeb5c1 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ManifestHasher.kt | d39a4519853d524d0bf6f4febc94d8b96aa3a95f |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/QrToken.kt | 5b71a3a5b6038f47b179194d76b0592023a480e4 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/Roster.kt | 7eab115c060547e9e1bf44dbff1cac7c5c7e1acf |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanGate.kt | 0478c26972bd69fdeeb91750f2f47bc2e99aa357 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanPipeline.kt | 0c6bc5f32c55b1cfed7f81a367e4bb93d9d7f449 |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/QrTokenDecoderTest.kt | 11ddbc4b641b3e1b502daa5c76d24d850e9c2a70 |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/RosterTest.kt | bb8c6792a57d61d01fa70a2b80684998e7666fee |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/ScanGateTest.kt | 2511e35690cf6c6ce691064303505fac40a5eac8 |
| wt-gate | specs/001-review-baseline-fixes/analyze.md | f5d6e14343e1e6a6ec6d463d28fac655988d6fc2 |
| wt-gate | specs/001-review-baseline-fixes/checklists/requirements.md | cb726d107a24a364fef3f8b55faffa2bff6c783f |
| wt-gate | specs/001-review-baseline-fixes/plan.md | e9e768be4395d1aab50d96023fdc5a6e463cb365 |
| wt-gate | specs/001-review-baseline-fixes/spec.md | 17a50548e011e6c3ae39fca93ccfd8cff08a17db |
| wt-gate | specs/001-review-baseline-fixes/tasks.md | 71261aa7e8306f914ec29969380c62e149e57c8d |
| wt-spec-gate | GATE_APP_SPEC.md | cc77dce8101294331cfc49a8e2ea52ef4c91bb13 |
| wt-spec-gate | coordination/CROSS_PROJECT_DEPENDENCIES.md | 343c5134d9b823f0836cf5dea615b51e24bb7ecd |
| wt-spec-gate | coordination/DECISIONS_NEEDED.md | 2b3c023cead3dae3ecaf106c6b4947f62cefdc4e |
| wt-spec-gate | coordination/HANDOFF_LOG.md | 951fd70f9406b4e347bfb6b17ad16c7fa464f705 |
| wt-spec-gate | domains/scanning/GATE_APP_INTEGRATION.md | f5d1f6464564c2cb0d42355af31ce7cb9c11a268 |
| wt-spec-gate | projects/passlify-gate-app/ACTIVE_WORK.md | 7702c737dfaab2e1dde415a8cddced2cc8681012 |
| wt-spec-gate | projects/passlify-gate-app/CLAUDE.md | 432b0ef1ff2d7a63a3426e43bae9820ea2504eaf |
| wt-spec-gate | projects/passlify-gate-app/CODING_RULES.md | b7927d41381300c1b1adfc204d3147000d9ff1d9 |
| wt-spec-gate | projects/passlify-gate-app/KNOWN_GAPS.md | 5fcd4c24301f55c365226e6c6107bf5746caab10 |
| wt-spec-gate | reviews/baseline-2026-12/gate-fixes.md | 05d4300b44fa043d6d86604f318550589d9a7b11 |
| wt-admin | specs/001-review-baseline-admin/analyze.md | b620637146256c038647e3ce9666357a82bfb968 |
| wt-admin | specs/001-review-baseline-admin/checklists/requirements.md | 99785215a3d93214065f0e5b8002c644b7603bcb |
| wt-admin | specs/001-review-baseline-admin/plan.md | 30fc33058a167a432786085161ae041eee53b71c |
| wt-admin | specs/001-review-baseline-admin/spec.md | bf2ebfdb6859b65af929ba87f262bd56374f7d01 |
| wt-admin | specs/001-review-baseline-admin/tasks.md | f1e394520b3875c61cdc711aa4d161c15e297220 |
| wt-admin | src/App.tsx | a2131c7ec794f7b838e80ee59649f80404f3df73 |
| wt-admin | src/auth/AuthProvider.tsx | 240e3ffd485e6e16b6a15c376f1b217088768918 |
| wt-admin | src/auth/returnTo.ts | f7a450c8b6ea0414977b21c72233e530e9f7ca7d |
| wt-admin | src/components/feedback/AppErrorBoundary.tsx | ae6361dc8f04776e414e026e9ed2679facb26c49 |
| wt-admin | src/components/feedback/RouteError.tsx | 56d7abc89af5516366ff146019610ba1974db08a |
| wt-admin | src/components/feedback/reportErrors.test.tsx | a055416306f450b0a112dc25b90bfffc7b3380d4 |
| wt-admin | src/components/ui/date-time-controller.tsx | 8821e51feeed325e6ca82b050461b9a0b6a1464f |
| wt-admin | src/components/ui/date-time-field.tsx | 9ea26d0a6a6d4a6e909408cfb958fbb49bda66f4 |
| wt-admin | src/features/admin/OrgFeeSettingsCard.review.test.tsx | 4bce7672d40009407811da74fd7c3b4b3f6cd4a7 |
| wt-admin | src/features/admin/OrgFeeSettingsCard.tsx | c119f356e3de079e8eddc0ac2b0fbf752d70e297 |
| wt-admin | src/features/events/api/sameEventPrevious.test.tsx | 56174640e92931c3b1a390e74a2a418d40033417 |
| wt-admin | src/features/events/api/sameEventPrevious.ts | 0133da3f06a87a9ff7ca4999284e9e965061e61e |
| wt-admin | src/features/events/api/useAttendees.ts | d1da8f5dee768c3eb324e174aa0720f6ecf313b9 |
| wt-admin | src/features/events/api/useGateCodes.ts | 66b360387ceae012c76d7ed35b119fd13063a1e2 |
| wt-admin | src/features/events/api/useInvoices.ts | a04dd9815f66e77f87d8f9f8094b747b62154d8a |
| wt-admin | src/features/events/api/useOrders.ts | 29ae498e03daaedc1609b60c171e3631a7724b4d |
| wt-admin | src/features/events/api/useRegistrations.ts | 76956869ef92b0c6a6e5314c9e3de2b445053884 |
| wt-admin | src/features/events/api/useScanActivity.ts | 0325f846c3dfc361da2650554feb801b348fd4bb |
| wt-admin | src/features/events/api/useTickets.ts | 968521da8e3bbbf09b34bdfcfb559383a70fc929 |
| wt-admin | src/features/events/api/useTraffic.ts | ee21816226a1d7e66f2cd41d4c05148105c1cf49 |
| wt-admin | src/features/events/api/useWaitingRoom.ts | 2cafbd91dbf714ed06a2d5ffb438e066559534dc |
| wt-admin | src/features/events/checkin/CheckInPage.review.test.tsx | c3bc258474fb9d3647e2f84b1cd654ce3819a42e |
| wt-admin | src/features/events/checkin/CheckInPage.tsx | bec224b950671158cb38cd8b6cc37058acc7fced |
| wt-admin | src/features/events/checkin/QrCameraScanner.test.tsx | 8fd9b4f519d60d14186a0bcb641c2cacfd13e4eb |
| wt-admin | src/features/events/checkin/QrCameraScanner.tsx | beb0f1bbcc3d097316ffddd79c82db99d44cf97f |
| wt-admin | src/features/events/checkin/useCheckIn.review.test.tsx | 7be5339056775711f9545e2e2c2ceeb4d3903a9c |
| wt-admin | src/features/events/checkin/useCheckIn.ts | d0263f93eafbc8ddf0faad62e3cb384fbb343aef |
| wt-admin | src/features/events/communications/CommunicationsPage.tsx | b19a17e19d5165b580b4bf7737a6f421befede88 |
| wt-admin | src/features/events/components/readinessMessages.ts | db5c1280e9c9ddc5ab10bca294c4eb252f6ebe4c |
| wt-admin | src/features/events/contract-dep034.test.tsx | 0976fda5accdcfa4b6ebf2cc54101a8ea209d9ba |
| wt-admin | src/features/events/create/quickCreate.ts | 5dedae769fc9d8c0c4699d8111316d229b2e01ba |
| wt-admin | src/features/events/orders/OrderActions.review.test.tsx | 29eb54aeaaf9b5c3d7e788ac0b9f26cc2b95b6a0 |
| wt-admin | src/features/events/orders/OrderActivityParts.tsx | 932512d2a72ad712b834367334c140d4e972007c |
| wt-admin | src/features/events/orders/OrderDetailParts.tsx | 367b5bc101e2a500151c3c546200847217c14e71 |
| wt-admin | src/features/events/orders/orderUi.tsx | bb93f66e2ab1194a8a35196ea4abf138368bcc84 |
| wt-admin | src/features/events/promo/PromoCodeFormPage.review.test.tsx | 5cd3caf4221f3a2a686d80c637c8f1544dbff323 |
| wt-admin | src/features/events/promo/PromoCodeFormPage.tsx | 042b2f31a3d3f4b2c1f4118295307d1d42545f6d |
| wt-admin | src/features/events/routes/EventsListPage.review.test.tsx | bb430c3eff0df7d521ec54cdcec63c3e59f91fec |
| wt-admin | src/features/events/routes/EventsListPage.tsx | bc7238b423d5c51b28ece93fac662b3b8a4821ae |
| wt-admin | src/features/events/setup/GeneralSetup.review.test.tsx | 9eb23968ce1905c142048e1389c4471ba0da485d |
| wt-admin | src/features/events/setup/SetupSections.tsx | de11dea58357fcbbd217d4652462151631561128 |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.review.test.tsx | 29b8e7d3adbe42bec5e829ffd5d1e0634d4f660c |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.tsx | a81f87ca514dae4087cf03dde228c1701bed3ee6 |
| wt-admin | src/features/events/tickets/TicketFormPage.review.test.tsx | 0845685cfd7c99a0ee4ad69288d707f55f3e6cf4 |
| wt-admin | src/features/events/tickets/TicketFormPage.tsx | 6575928a1fe94ebb075ebdd9af305f7b4534f348 |
| wt-admin | src/features/events/waiting-room/WaitingRoomPage.tsx | baf859e7fa47dae3718d4509f5e95227d052e288 |
| wt-admin | src/features/events/waiting-room/waitingRoomModel.ts | c961f646a55c407fe6e614cf971101d62792df07 |
| wt-admin | src/features/events/zonedTimes.review.test.tsx | 343bcb2f53b18cae694e8c8ec2010df6e6cf40c2 |
| wt-admin | src/features/home/lib/period.ts | e36e5bc954ee956207fcc3171656d970ff55c9f4 |
| wt-admin | src/features/payouts/api.ts | 24c94048dd621b586fd53baf0799a4e99d3e5df7 |
| wt-admin | src/i18n/messages/en.json | 7336b9e7aa964020ffdc2932b09286b27c388a16 |
| wt-admin | src/i18n/messages/sr.json | f0d8af14308296cee3b33916bec0abdf3431a0d9 |
| wt-admin | src/i18n/messages/v2/datetime.en.json | 7154a26edad0a876e8770d95e7ef7e829f1ae7e5 |
| wt-admin | src/i18n/messages/v2/datetime.sr.json | 1133a21f9c7d1f4286203d51c97b7c58e687e192 |
| wt-admin | src/i18n/messages/v2/orders.en.json | 54786e49f5bb467592d5dfa969ead7c0de9806ae |
| wt-admin | src/i18n/messages/v2/orders.sr.json | 50c6136b33f4e772dd129e137cf09582015faf9f |
| wt-admin | src/i18n/messages/v2/readiness.en.json | 2bc4367b7db8b98267f16abafc73197c24d371c4 |
| wt-admin | src/i18n/messages/v2/readiness.sr.json | efe01357e4aba2a98dd5c2510737ce1ab67929dd |
| wt-admin | src/i18n/messages/v2/security.en.json | 0be251dd79fac92bb019cc2ea2633d148fd32427 |
| wt-admin | src/i18n/messages/v2/security.sr.json | e0dd2275800983e391817d3bd9e5e6c46ad252d9 |
| wt-admin | src/i18n/messages/v2/setup.en.json | 6b7f3b8ae1641f193ee05a74337d6894241274e4 |
| wt-admin | src/i18n/messages/v2/setup.sr.json | 3a5ee3fc0ca1bd8f0e6e558399ee0d1867bc269a |
| wt-admin | src/lib/dateTime.ts | dce133dd373eb5720c3c5d082ff588196bce2891 |
| wt-admin | src/lib/download.ts | 3b1a7e80fb10bc52b92259190f337b5bc11d96e9 |
| wt-admin | src/lib/format.ts | 69ee42192b6bf7ffb1e31f64f1932ef72d074c42 |
| wt-admin | src/lib/jwt.ts | e2490f5e5cf9c34f483718b5e5be4daa075ccc5b |
| wt-admin | src/lib/problemCopy.ts | 680ba69e4b9d5efd13aef4b84647616c6a4fe119 |
| wt-admin | src/lib/query.ts | 4dc01488aecfc4c0c6cd227ae7795f84bc382d19 |
| wt-admin | src/lib/review-baseline.test.ts | 74bade83fd00899846c12d39f27c08de306e8c5a |
| wt-admin | src/lib/sentry-scrub.ts | f13989611d86ba9883908255222b23e5c6d894ca |
| wt-admin | src/lib/sentry.ts | 057396c631e7898eecdd7b0dd55ecf8e1eee6034 |
| wt-admin | src/review-baseline.app.test.tsx | 4e69088cd68ebf331afa0404d5070e272ed81074 |
| wt-spec-admin | coordination/CROSS_PROJECT_DEPENDENCIES.md | 05c0251b271c3200b1c1a6001618232da897f148 |
| wt-spec-admin | coordination/HANDOFF_LOG.md | 32a6645abeaac5d0630196dda5fb7a5a84fb81b9 |
| wt-spec-admin | projects/passlify-admin-ui/ACTIVE_WORK.md | 7fe08fa09a9e3bab76b79162cd88c0c9e7d0de21 |
| wt-spec-admin | projects/passlify-admin-ui/CHANGELOG.md | 6968a2964797e4f740d61adba512fe09d1c93ac3 |
| wt-spec-admin | reviews/baseline-2026-12/admin-fixes.md | 64c89c4fac8e12ccf1a5185cac9e0fecaa1ad519 |
