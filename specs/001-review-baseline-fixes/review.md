# Code review: wt-gate fix/review-baseline-gate, wt-spec-gate fix/review-baseline-gate

<!-- Written by wiser-code-review. Rendered by check-review.py: change it only through /wiser-code-review:waive or by running the review again. -->

Status: FAIL
Date: 2026-12-21

## Summary

- Target: wt-gate on fix/review-baseline-gate, 39 paths and 1200 changed lines since 8fc5779; wt-spec-gate on fix/review-baseline-gate, 1 path and 66 changed lines since 08c4fba
- Open: 4 Blocker, 13 Major, 7 Minor
- Gate: FAIL until CR-01, CR-02, CR-03, CR-04, CR-05, CR-06, CR-07, CR-08, CR-09, CR-10, CR-11, CR-12, CR-13, CR-14, CR-15, CR-16 and CR-17 are fixed and the review is run again, or waived
- Waived: none

## Findings

| ID | Severity | Category | Location | Rule | Title | Fix | Disposition | By | Date |
|---|---|---|---|---|---|---|---|---|---|
| CR-01 | Blocker | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt:171 | - | After a temporary failure to open the database at startup, the app shows the code screen even though the event is still on disk, and its guest list then gets deleted as an orphan. | in `restore()`, treat "could not open" differently from "no database" (keep a pending state and retry, or block). | open | - | - |
| CR-02 | Blocker | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:145 | - | If the 0.2.x files can't be read right now, they are kept and imported on a later start, on top of whatever event was opened in between. | once a new database exists or `startEvent()` was called, drop the legacy files (`legacy.destroy()`). | open | - | - |
| CR-03 | Blocker | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:18 | - | CR-13 says a database that fails to open "fails the open (the scan says 'try again') and keeps the data", but at app start that failure quietly drops the operator onto the gate-code screen. | specify what a cold start does when the event database exists but can't be opened: a blocking "storage unavailable — retry" state instead of the code screen, the stores reloading after a successful… | open | - | - |
| CR-04 | Blocker | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:18 | - | CR-13 keeps an unreadable 0.2.x legacy store "for the next start", but that start's import can overwrite an event the operator opened in the meantime. | specify that while legacy files are kept, no new event database may be created (block with a retry), or that legacy data is never imported over an existing session. | open | - | - |
| CR-05 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:312 | - | A read error while restoring the manifest now leaves half-restored state, and the record of this phone's own offline admissions can be lost. | on failure, leave the database untouched and retry `restore()` on the next access instead of clearing memory. | open | - | - |
| CR-06 | Major | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt:108 | wt-gate:CLAUDE.md:67 | Every 60-second delta poll now rewrites every row of the manifest, even when nothing changed. | only update rows that differ, e.g. | open | - | - |
| CR-07 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:107 | - | A Keystore failure that never goes away now makes the event database impossible to open, with no automatic recovery. | also treat `UnrecoverableKeyException` and `KeyPermanentlyInvalidatedException` as lost. | open | - | - |
| CR-08 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt:59 | - | An old-install file shorter than the 12-byte IV can never be decrypted, but it is now kept forever and blocks the whole legacy import on every start. | add `if (bytes.size <= IV_BYTES) throw AEADBadTagException("truncated")` before building the spec, matching `DatabaseKey`. | open | - | - |
| CR-09 | Major | Correctness | wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:53 | - | `POST /gate/redeem` is still replayed by OkHttp when its connection dies, and the replay burns the code. | pass `retry = false` for `redeem` too (and `close`), and correct the comment in AppModule.kt:62. | open | - | - |
| CR-10 | Major | Tests | wt-gate:api/build.gradle.kts:34 | - | Setting `-PskipContractCheck=false` (or `skipContractCheck=false` in a gradle.properties) still skips the drift check. | test the value, e.g. | open | - | - |
| CR-11 | Major | Performance | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:23 | - | With CR-70, every manifest poll (every 60 s online) rewrites every manifest_entry row, inside the transaction that holds SQLite's only writer. | only update rows whose values differ (`AND (ticketTypeName IS NOT :name OR validFrom IS NOT :validFrom OR validUntil IS NOT :validUntil)`) or use the ticket_type table §8 already describes, and rev… | open | - | - |
| CR-12 | Major | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:21 | - | CR-68's recovery paths make the phone forget whom it admitted offline, so the same ticket can be admitted a second time offline at the same door. | state in CR-68 that only entries and meta are dropped and that local admissions (local_use) survive; clear only entries and meta, and reload the overlay from local_use after recovering. | open | - | - |
| CR-13 | Major | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:26 | - | The CR-73 "owner decision — no change" rests on a wrong claim: the code does not match DESIGN_SYSTEM.md's Verdict surfaces. | correct the row, and give CantVerify/Failed the design's own haptic, which the spec already asks for. | open | - | - |
| CR-14 | Major | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:29 | - | CR-76 describes the offline fallback after a dead /scan connection as safe, but the server may already have admitted the ticket. | write down this remaining behaviour in the row and track the /scan idempotency key (for example clientScanId) as a DEP, or decide explicitly that it is accepted. | open | - | - |
| CR-15 | Major | Correctness | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:19 | - | A badge left in frame longer than 3.5 s after its verdict is scanned again and refused ALREADY_USED, so CR-66's "the badge still in frame is not scanned again" only holds for 3.5 s. | refresh the badge's dedup time when the overlay is dismissed (and while it is held), or wait until the token leaves the frame. | open | - | - |
| CR-16 | Major | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:1 | wt-spec-gate:CLAUDE.md:54 | The change skips CHANGE_PROCESS steps that the root CLAUDE.md makes mandatory. | add the ACTIVE_WORK claim, and record the owner decisions (CR-73/74/82/83) and the pending phone checks (CR-72/81) in DECISIONS_NEEDED/KNOWN_GAPS, or get the owner to approve reviews/ as the place … | open | - | - |
| CR-17 | Major | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:10 | wt-spec-gate:CLAUDE.md:47 | The authoritative documents are named as bare backticked file names, not linked, and two of them don't live where the bare name suggests. | link with relative paths (../../GATE_APP_SPEC.md, ../../domains/scanning/GATE_APP_INTEGRATION.md, ../../projects/passlify-gate-app/DESIGN_SYSTEM.md). | open | - | - |
| CR-18 | Minor | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:41 | - | The CR-82 and CR-83 exceptions only amend the gate repo's CLAUDE.md and constitution, so even if the owner applies them the rules stay in force in passlify-spec. | put both exceptions into the passlify-spec documents in this spec PR (spec first, per CHANGE_PROCESS), then mirror them in the gate repo. | open | - | - |
| CR-19 | Minor | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:3 | - | The Source link `[full.md](full.md)` is broken on this branch: reviews/baseline-2026-12/ holds only gate-fixes.md, and full.md is committed on fix/review-baseline-core. | state that the core spec PR (with full.md) must merge first, or bring full.md onto this branch or a permanent link to it. | open | - | - |
| CR-20 | Minor | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:8 | - | The doc contradicts itself on verification. | reword the rule, or mark CR-72/81/84 as fixed but not reproduced or verified. | open | - | - |
| CR-21 | Minor | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:49 | - | The CR-82 constitution edit points to the wrong paragraph. | say "first paragraph", right after the raw-ticket-id sentence. | open | - | - |
| CR-22 | Minor | Compatibility | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:23 | - | CR-70 depends on server behaviour the contract doesn't promise: "`ticketTypes` (always the full current list)" on a delta. | pin "ticketTypes is the full current list on every response, delta included" in §B3, or drop the claim that nothing touches the contract. | open | - | - |
| CR-23 | Minor | Performance | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:27 | - | CR-74's recommended measurement uses a 30k manifest, but the spec's design target is 50k. | measure at 50k on the low-end phone, including the per-poll retype from CR-70, and judge against the 150 ms verdict budget rather than only "a write waits > 100 ms". | open | - | - |
| CR-24 | Minor | Maintainability | wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:64 | - | The two Minor gate findings, CR-87 (serial suffix differs by verdict path) and CR-88 (device rename not used by the API client's User-Agent), are missing from both the decisions table and "Out of s… | list CR-87/CR-88 as deferred, with a tracking item, or decide them here. | open | - | - |

## Details

### CR-01 After a temporary failure to open the database at startup, the app shows the code screen even though the event is still on disk, and its guest list then gets deleted as an orphan.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt:171
- Finder candidate: F1
- Graded: Blocker — data loss or corruption

**What goes wrong.** After a temporary failure to open the database at startup, the app shows the code screen even though the event is still on disk, and its guest list then gets deleted as an orphan. CR-13 now makes a Keystore hiccup or I/O error throw instead of starting clean. `restore()` catches that and leaves the session at `None`, so `LiveTicketManifest.restore()` runs with `wanted = null`, its own retry of `existing()` succeeds, and it calls `dao.clearAll()` on the open event's manifest and local-use rows. If the operator then redeems another code, `open()` writes the new session into the old event's database, and `LiveScanStore` syncs the old event's queued admissions under the new event id.

Scenario: Cold start, the Keystore daemon is busy, so `existing()` throws KeyStoreException. The session stays None. A moment later LiveTicketManifest is built, `existing()` succeeds, `meta.eventId` (A) differs from null, and clearAll() wipes A's manifest and local_use rows. The operator redeems a code for event B. The session row is overwritten with B, and A's pending scans are batch-synced with eventId=B. The server rejects them, the tokens are cleared, and A's offline admissions never reach the server.

**Evidence.** app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt:171
```
val lastWrite = storage.lastWriteAt()
        val p = runCatching { storage.existing()?.session()?.get() }
            .onFailure { Log.e(TAG, "could not read session", it) }.getOrNull() ?: return
```

**Suggested fix.** in `restore()`, treat "could not open" differently from "no database" (keep a pending state and retry, or block). Do not let `LiveTicketManifest.restore` or `SessionStore.open` act on a database whose session could not be read.

### CR-02 If the 0.2.x files can't be read right now, they are kept and imported on a later start, on top of whatever event was opened in between.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:145
- Finder candidate: F2
- Graded: Blocker — data loss or corruption

**What goes wrong.** If the 0.2.x files can't be read right now, they are kept and imported on a later start, on top of whatever event was opened in between. The `catch` returns early after `migrated = true`, so this process carries on, and `db()` may create a fresh database for a newly redeemed event. On the next start the import runs `session().put(old)`, `manifest().apply(old, full = true)` and `scans().putAll(old)` into that database.

Scenario: Upgrade from 0.2.x with an event open. On first launch `legacy.readText` throws a transient KeyStoreException, so the files are kept, no session is restored and the code screen shows. The operator redeems a new code for event B and the database is created. On the next launch the import succeeds and overwrites B's session, manifest and meta with stale event A, and the app reopens on event A.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:145
```
)
        } catch (e: Exception) {
            // Not readable right now (a Keystore hiccup, I/O): keep the files for the next start rather
```

**Suggested fix.** once a new database exists or `startEvent()` was called, drop the legacy files (`legacy.destroy()`). Alternatively, refuse to import into a database that already holds a session.

### CR-03 CR-13 says a database that fails to open "fails the open (the scan says 'try again') and keeps the data", but at app start that failure quietly drops the operator onto the gate-code screen.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:18
- Finder candidate: F9
- Graded: Blocker — data loss or corruption

**What goes wrong.** CR-13 says a database that fails to open "fails the open (the scan says 'try again') and keeps the data", but at app start that failure quietly drops the operator onto the gate-code screen. SessionStore.restore() catches the error and leaves the state at None. LiveScanStore.load() and LiveTicketManifest.load() run only once, so the unsynced queue never reloads, never syncs and does not count as pending. The 7-day purge skips state None, and a deterministic failure (a failed Room migration, a Keystore entry that throws forever) never clears.

Scenario: The app restarts mid-shift and the Keystore is briefly busy, so DatabaseKey.unwrap throws. restore() returns None and the operator sees the code screen. They redeem a new code for the same door: open() → persist() → db() now opens the old database and overwrites the session row. LiveScanStore memory is still empty, so pending = 0 and the close guard (§9.7) doesn't block. At the end of the shift Close deletes the unsynced offline admissions CR-13 was meant to keep.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:18
```
|----|------------------------------------|-------------------|
| CR-13 | The event database (and the unsynced queue in it) is started clean **only** when nobody can ever open it: SQLCipher "not a database" (wrong key) or a corrupt file, anywhere in the cause chain; the database key counts as lost only for a failed GCM tag, a truncated key file or a missing Keystore entry. A full disk, locked file, I/O error, failed migration or Keystore hiccup fails the open (the scan says "try again") and keeps the data. An old install's encrypted file is deleted only when it can never be decrypted. | Fix. |
| CR-66 | After a verdict that arrived late (slow server, offline fallback after a timeout, can't verify, failed), that badge's 3.5 s dedup window and the 1.4 s cooldown restart from the moment it is shown — the badge still in frame is not scanned again; other badges scan normally after the cooldown. | Fix. Constants unchanged (ported, not re-derived). |
```

**Suggested fix.** specify what a cold start does when the event database exists but can't be opened: a blocking "storage unavailable — retry" state instead of the code screen, the stores reloading after a successful retry, and a defined way out for failures that never clear.

### CR-04 CR-13 keeps an unreadable 0.2.x legacy store "for the next start", but that start's import can overwrite an event the operator opened in the meantime.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:18
- Finder candidate: F15
- Graded: Blocker — data loss or corruption

**What goes wrong.** CR-13 keeps an unreadable 0.2.x legacy store "for the next start", but that start's import can overwrite an event the operator opened in the meantime. migrateLegacy() returns with migrated = true and no database file, so existing() returns null and the app shows the code screen. Redeeming a new code creates a new database, and the next start's import upserts the single session row, applies the old manifest with full = true (clearing the new one) and merges the old queue.

Scenario: A phone is updated from 0.2.x mid-event and the Keystore hiccups on first launch, so the files are kept and the code screen appears. The operator redeems the code for tonight's event. On the next start the old event's session (revoked token), guest list and queue replace tonight's session and manifest.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:18
```
|----|------------------------------------|-------------------|
| CR-13 | The event database (and the unsynced queue in it) is started clean **only** when nobody can ever open it: SQLCipher "not a database" (wrong key) or a corrupt file, anywhere in the cause chain; the database key counts as lost only for a failed GCM tag, a truncated key file or a missing Keystore entry. A full disk, locked file, I/O error, failed migration or Keystore hiccup fails the open (the scan says "try again") and keeps the data. An old install's encrypted file is deleted only when it can never be decrypted. | Fix. |
| CR-66 | After a verdict that arrived late (slow server, offline fallback after a timeout, can't verify, failed), that badge's 3.5 s dedup window and the 1.4 s cooldown restart from the moment it is shown — the badge still in frame is not scanned again; other badges scan normally after the cooldown. | Fix. Constants unchanged (ported, not re-derived). |
```

**Suggested fix.** specify that while legacy files are kept, no new event database may be created (block with a retry), or that legacy data is never imported over an existing session.

### CR-05 A read error while restoring the manifest now leaves half-restored state, and the record of this phone's own offline admissions can be lost.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:312
- Finder candidate: F3
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** A read error while restoring the manifest now leaves half-restored state, and the record of this phone's own offline admissions can be lost. If `restore()` throws before `eventId` is set (for example at `dao.meta()`), the next download sees a new event and `reset()` runs `clearAll()`, which deletes this event's `local_use` rows. If it throws after (at `count()` or `localUses()`), `clearMemory()` empties the overlay but keeps `eventId`, so the rows stay on disk but are ignored.

Scenario: A ticket was admitted offline and is not yet synced. On restart `dao.localUses()` throws SQLiteDiskIOException, which is caught and the overlay is cleared. A full download marks the ticket VALID because the server hasn't heard of the admission. The same badge is shown offline at this door and is admitted a second time.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:312
```
private fun load() {
        try {
```

**Suggested fix.** on failure, leave the database untouched and retry `restore()` on the next access instead of clearing memory. At minimum, never let `reset()` clear rows for the event that is still open.

### CR-06 Every 60-second delta poll now rewrites every row of the manifest, even when nothing changed.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt:108
- Finder candidate: F4
- Rule: wt-gate:CLAUDE.md:67
- Rule text: **Never block a scan** on the network, a manifest download, or a sync.
- Graded: Major — a real defect on a less common path (concurrent)

**What goes wrong.** Every 60-second delta poll now rewrites every row of the manifest, even when nothing changed. `applyAndRetype` runs an unconditional `UPDATE … WHERE ticketTypeId = ?` for every ticket type in each download, and the backend always sends the full list. SQLite rewrites rows even when the values are the same, so a delta that used to write one meta row now rewrites, say, 30k rows under the single writer lock with `synchronous = FULL`. Scan writes on the main thread (`journal.log` → `scans().put`, `recordAdmission`) wait for it. This breaks the CLAUDE.md rule "Never block a scan on the network, a manifest download, or a sync."

Scenario: A 30k-entry manifest is online, and each minute the poll gets an empty delta. The retype rewrites all 30k rows and fsyncs. A scan landing during that window blocks the main thread in `scans().put` until the transaction commits: visible jank, a delayed verdict, and WAL growth every minute.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt:108
```
apply(meta, full, removed, entries)
        types.forEach { retype(it.id, it.name, it.validFrom, it.validUntil) }
    }
```

**Suggested fix.** only update rows that differ, e.g. add `AND (ticketTypeName IS NOT :name OR validFrom IS NOT :validFrom OR validUntil IS NOT :validUntil)`. Or skip types whose fields didn't change.

### CR-07 A Keystore failure that never goes away now makes the event database impossible to open, with no automatic recovery.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:107
- Finder candidate: F5
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** A Keystore failure that never goes away now makes the event database impossible to open, with no automatic recovery. Previously the app started clean. `isLost` accepts only `AEADBadTagException` and `WrappingKeyMissing`, but some devices report a missing or corrupted key as `UnrecoverableKeyException` ("Key not found") from `getEntry`, or `InvalidKeyException`/`KeyStoreException` on every call. Each `db()` then throws forever, and `SessionStore.restore` falls back to the code screen, where no close (which would reset the key) is offered. `LegacyFileStore.isUndecryptable` has the same gap.

Scenario: On a vendor keystore that throws UnrecoverableKeyException for a key it lost, every `passphrase()` throws. The session can't be restored, every offline admit returns Failed, and manifest writes fail. A newly redeemed session can't be persisted either, because the old key file still makes `unwrap` throw. This lasts until the user happens to redeem and close an event.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:107
```
/** The wrapped key can never be unwrapped again — the only case in which the database is given up. */
        fun isLost(e: Throwable): Boolean = e is AEADBadTagException || e is WrappingKeyMissing
```

**Suggested fix.** also treat `UnrecoverableKeyException` and `KeyPermanentlyInvalidatedException` as lost. Or count consecutive non-transient failures and start clean after N attempts or at the next process start.

### CR-08 An old-install file shorter than the 12-byte IV can never be decrypted, but it is now kept forever and blocks the whole legacy import on every start.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt:59
- Finder candidate: F6
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** An old-install file shorter than the 12-byte IV can never be decrypted, but it is now kept forever and blocks the whole legacy import on every start. `GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES)` throws `IllegalArgumentException`, not `AEADBadTagException`, so `read()` rethrows. `migrateLegacy` then keeps all three files and imports none of them, including the readable session and queue. `DatabaseKey.unwrap` got an explicit truncation check, but this file did not.

Scenario: `scans.bin` is a 5-byte file after storage corruption. Every launch, `readText(SCANS)` throws IllegalArgumentException and the import is skipped. The open event in session.bin and manifest.bin is never restored and its queue never syncs. Before this change the bad file was dropped and the rest imported.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt:59
```
val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
```

**Suggested fix.** add `if (bytes.size <= IV_BYTES) throw AEADBadTagException("truncated")` before building the spec, matching `DatabaseKey`.

### CR-09 `POST /gate/redeem` is still replayed by OkHttp when its connection dies, and the replay burns the code.

- Location: wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:53
- Finder candidate: F7
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** `POST /gate/redeem` is still replayed by OkHttp when its connection dies, and the replay burns the code. The backend's `requireRedeemable` returns CODE_ALREADY_USED even for the same deviceId, so the operator is told the code is already in use and the token from the first response is lost. This is the same failure as CR-76. The new AppModule comment ("Safe for reads and the idempotent batch; POST /scan opts out") is wrong, because redeem and close also use the retrying shared client.

Scenario: The operator types a gate code. The request goes out over a pooled connection that dies after the server commits the redeem. OkHttp replays it, the server answers 409 CODE_ALREADY_USED, and the app shows "code already in use". The code is bound to this device but the app never received the device token, so the door can't open without a new code.

**Evidence.** api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:53
```
suspend fun redeem(body: GateRedeemRequestDto): ApiResult<GateRedeemResponseDto> =
        post("gate/redeem", body, authenticated = false, timeout = REDEEM_TIMEOUT)
```

**Suggested fix.** pass `retry = false` for `redeem` too (and `close`), and correct the comment in AppModule.kt:62.

### CR-10 Setting `-PskipContractCheck=false` (or `skipContractCheck=false` in a gradle.properties) still skips the drift check.

- Location: wt-gate:api/build.gradle.kts:34
- Finder candidate: F8
- Graded: Major — a real defect on a less common path

**What goes wrong.** Setting `-PskipContractCheck=false` (or `skipContractCheck=false` in a gradle.properties) still skips the drift check. `providers.gradleProperty("skipContractCheck").isPresent` ignores the value, so the build quietly drops `OpenApiContractTest`.

Scenario: A developer or CI config sets skipContractCheck=false to make the drift check explicit. `:api:test` passes green without ever running OpenApiContractTest.

**Evidence.** api/build.gradle.kts:34
```
// check, which fails loudly without the contract, is left out (CR-84).
    if (providers.gradleProperty("skipContractCheck").isPresent) {
        filter { excludeTestsMatching("com.passlify.gate.api.OpenApiContractTest") }
```

**Suggested fix.** test the value, e.g. `providers.gradleProperty("skipContractCheck").map { it.isEmpty() || it.toBoolean() }.getOrElse(false)`.

### CR-11 With CR-70, every manifest poll (every 60 s online) rewrites every manifest_entry row, inside the transaction that holds SQLite's only writer.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:23
- Finder candidate: F10
- Graded: Major — a real defect on a less common path (concurrent)

**What goes wrong.** With CR-70, every manifest poll (every 60 s online) rewrites every manifest_entry row, inside the transaction that holds SQLite's only writer. The verdict-path writes on the main thread wait for it (journal.log runs before show()). applyAndRetype runs `UPDATE manifest_entry SET ticketTypeName/validFrom/validUntil WHERE ticketTypeId = ?` for every type, even when nothing changed, and SQLite rewrites the rows anyway. So the CR-74 stall that line 27 defers as rare (full downloads only) now happens once a minute, against §5.6's "a delta is a few hundred bytes".

Scenario: A 50k-entry manifest with 6 tiers, online. Each minute the empty delta triggers six full-tier UPDATEs, roughly 50k encrypted row rewrites plus a FULL-sync WAL commit. Every verdict in that window blocks on the main thread in journal.log until the commit ends, so verdicts stall and the app risks an ANR at the door once a minute (§12 target: offline verdict under 150 ms).

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:23
```
| CR-69 | The in-memory "this device admitted it" mark is set only after the queue row and the local-use row committed; a failed commit leaves the ticket admissible on the retry. | Fix. |
| CR-70 | Every download's `ticketTypes` (always the full current list) re-applies name, `validFrom` and `validUntil` to every held entry of that type, so offline verdicts use the organizer's current entry window. | Fix. No schema change. |
| CR-71 | The roster has one tier per ticket type id (the name most of its tickets carry), so a renamed tier never crashes the roster. | Fix. |
```

**Suggested fix.** only update rows whose values differ (`AND (ticketTypeName IS NOT :name OR validFrom IS NOT :validFrom OR validUntil IS NOT :validUntil)`) or use the ticket_type table §8 already describes, and revisit the CR-74 recommendation with this in mind.

### CR-12 CR-68's recovery paths make the phone forget whom it admitted offline, so the same ticket can be admitted a second time offline at the same door.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:21
- Finder candidate: F11
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** CR-68's recovery paths make the phone forget whom it admitted offline, so the same ticket can be admitted a second time offline at the same door. In restore(), the unreadable-salt branch calls dao.clearAll(), which also deletes local_use. load()'s new catch calls clearMemory(), which empties the overlay without reloading local_use. A later reset() on an eventId mismatch calls clearAll() again.

Scenario: Ticket T is admitted offline (queued, local_use row, overlay marked). On the next start restore() throws after reading meta (for example dao.count()), or it finds the unreadable salt. The overlay is empty or local_use is deleted, and the following full download says T is VALID. T's screenshot at the same door gets an amber admit instead of ALREADY_USED; the double entry only appears as a conflict after sync.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:21
```
| CR-67 | Nothing of a closed event is written after the close: a manifest download or a server verdict that was in flight is dropped; the event database cannot be re-created until the next code is redeemed. | Fix. |
| CR-68 | A manifest whose salt is not base64url is refused before anything is written; a failed manifest write is a failed download (old manifest kept, status bar says so); a stored manifest with an unreadable salt is dropped at start and re-downloaded instead of crashing every launch. | Fix. |
| CR-69 | The in-memory "this device admitted it" mark is set only after the queue row and the local-use row committed; a failed commit leaves the ticket admissible on the retry. | Fix. |
```

**Suggested fix.** state in CR-68 that only entries and meta are dropped and that local admissions (local_use) survive; clear only entries and meta, and reload the overlay from local_use after recovering.

### CR-13 The CR-73 "owner decision — no change" rests on a wrong claim: the code does not match DESIGN_SYSTEM.md's Verdict surfaces.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:26
- Finder candidate: F12
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** The CR-73 "owner decision — no change" rests on a wrong claim: the code does not match DESIGN_SYSTEM.md's Verdict surfaces. The table gives DENIED a "long triple buzz" and gives can't verify and record failed a separate "triple". ScannerViewModel.failed() and cantVerify() call feedback.signal(Verdict.Denied(NOT_FOUND)), which plays exactly PATTERN_DENIED and TONE_SUP_ERROR. At hip height a failure therefore feels like a refusal, against constitution II ("a failure is not a denial") and VII.

Scenario: The durable write fails, the operator is looking at the guest and feels the same long triple buzz as a refusal. They turn away a valid holder who should simply be rescanned, the exact case the review flagged, and the doc tells the owner the spec already demands this behaviour.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:26
```
| CR-72 | The camera is switched off when the scanner (or the code-scan dialog) leaves the screen. | Fix. No JVM harness (Compose + CameraX, no Robolectric): verified by inspection; **needs the real-phone camera pass**. |
| CR-73 | Failed / can't-verify scans use the denial buzzer, and "record failed" uses the provisional amber. | **Owner decision** — no change. The code matches `DESIGN_SYSTEM.md` *Verdict surfaces* ("can't verify … low buzzer, triple"; "record failed `#E6A812` … low buzzer, triple"), and the spec wins over the review. If the owner wants the change: give both a distinct tone/haptic and give "record failed" a ground no verdict uses (e.g. the can't-verify grey `#9AA8C7` or `Info #6C9CF0`), in `DESIGN_SYSTEM.md` first. |
| CR-74 | A full manifest write holds SQLite's single writer for the whole transaction, so main-thread scan writes wait for it. | **Owner decision** — no change. Mechanism confirmed in code (one `@Transaction` for clear + all inserts; scan writes are synchronous by contract), magnitude not measurable without a device. Options: (a) staging table + short swap (schema v3 + migration); (b) apply a full download in short batches, upsert-then-delete-missing, version written last (no schema change, but a crash mid-way leaves a mixed roster until the next full download); (c) keep it and measure on a low-end phone with a 30k manifest first. Recommendation: (c), then (a) if a write waits > 100 ms. |
```

**Suggested fix.** correct the row, and give CantVerify/Failed the design's own haptic, which the spec already asks for. Or have the owner change DESIGN_SYSTEM.md to say they are identical.

### CR-14 CR-76 describes the offline fallback after a dead /scan connection as safe, but the server may already have admitted the ticket.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:29
- Finder candidate: F14
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** CR-76 describes the offline fallback after a dead /scan connection as safe, but the server may already have admitted the ticket. The person then gets a false double-entry conflict later, or "can't verify" followed by the original ALREADY_USED on the retry. The trigger is a connection reset after OkHttp sent the POST and the server committed USED. The row doesn't record what remains of the problem, and the idempotency DEP stays "optional".

Scenario: The server records ALLOWED and the RST arrives before the response, so the app gets a NetworkError and falls back. If T is in the manifest it shows amber and queues; the batch sync returns ALREADY_USED, which goes to the operator and organizer as a double entry by this same door. If T was sold after the last delta it shows "can't verify", and the operator's rescan says ALREADY_USED: the red screen CR-76 meant to remove.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:29
```
| CR-75 | The verdict is shown first; the arrived/total counters are rebuilt off the main thread afterwards. | Fix. (`GateSetupScreen` still builds the roster during composition — outside the scan path, left as is.) |
| CR-76 | `POST /scan` is never replayed by OkHttp after its connection died; that is a transport failure and falls back offline. Reproduced: on a pooled connection OkHttp 5.5.1 resent the POST and showed the second answer (`ALREADY_USED`). | Fix. Server contract unchanged (no idempotency key; a DEP for one stays optional). |
| CR-77 | Release builds also pin ISRG Root YE (`sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=`) and Root YR (`fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=`). Verified 2026-12-21: letsencrypt.org/certificates lists both (generated 2025-09-03, "not yet widely trusted"; YE1/YE2/YR1/YR2 active, cross-signed to X2/X1); SPKI hashes computed from the DER files there and matched to crt.sh. | Fix. Pin expiry (2027-12-31) unchanged. |
```

**Suggested fix.** write down this remaining behaviour in the row and track the /scan idempotency key (for example clientScanId) as a DEP, or decide explicitly that it is accepted.

### CR-15 A badge left in frame longer than 3.5 s after its verdict is scanned again and refused ALREADY_USED, so CR-66's "the badge still in frame is not scanned again" only holds for 3.5 s.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:19
- Finder candidate: F16
- Graded: Major — a real defect on a less common path

**What goes wrong.** A badge left in frame longer than 3.5 s after its verdict is scanned again and refused ALREADY_USED, so CR-66's "the badge still in frame is not scanned again" only holds for 3.5 s. This hits mainly when the operator holds the overlay during a dispute: decoding is paused, lastSeen ages out, and on dismiss offer() accepts the same token.

Scenario: A guest is admitted and argues about their tier. The operator taps to hold the overlay for 10 s, dismisses it, the badge is still in frame, and a second scan shows a red "Already scanned — just now at Main".

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:19
```
| CR-13 | The event database (and the unsynced queue in it) is started clean **only** when nobody can ever open it: SQLCipher "not a database" (wrong key) or a corrupt file, anywhere in the cause chain; the database key counts as lost only for a failed GCM tag, a truncated key file or a missing Keystore entry. A full disk, locked file, I/O error, failed migration or Keystore hiccup fails the open (the scan says "try again") and keeps the data. An old install's encrypted file is deleted only when it can never be decrypted. | Fix. |
| CR-66 | After a verdict that arrived late (slow server, offline fallback after a timeout, can't verify, failed), that badge's 3.5 s dedup window and the 1.4 s cooldown restart from the moment it is shown — the badge still in frame is not scanned again; other badges scan normally after the cooldown. | Fix. Constants unchanged (ported, not re-derived). |
| CR-67 | Nothing of a closed event is written after the close: a manifest download or a server verdict that was in flight is dropped; the event database cannot be re-created until the next code is redeemed. | Fix. |
```

**Suggested fix.** refresh the badge's dedup time when the overlay is dismissed (and while it is held), or wait until the token leaves the frame.

### CR-16 The change skips CHANGE_PROCESS steps that the root CLAUDE.md makes mandatory.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:1
- Finder candidate: F18
- Rule: wt-spec-gate:CLAUDE.md:54
- Rule text: Every change follows [`coordination/CHANGE_PROCESS.md`](coordination/CHANGE_PROCESS.md)
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** The change skips CHANGE_PROCESS steps that the root CLAUDE.md makes mandatory. projects/passlify-gate-app/ACTIVE_WORK.md has no IN_PROGRESS claim, and the bug spec sits in reviews/ rather than in a domain spec or FEATURE_SPEC_TEMPLATE under domains/scanning/.

Scenario: This breaks the CLAUDE.md rule "Every change follows coordination/CHANGE_PROCESS.md". That file's step 0 gate is "Claim the task in your projects/<repo>/ACTIVE_WORK.md … row IN_PROGRESS", and its *Where specs live* table puts the product spec in `domains/<domain>/…` or a root `*_SPEC.md`.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:1
```
\# Review baseline 2026-12 — passlify-gate-app fixes
```

**Suggested fix.** add the ACTIVE_WORK claim, and record the owner decisions (CR-73/74/82/83) and the pending phone checks (CR-72/81) in DECISIONS_NEEDED/KNOWN_GAPS, or get the owner to approve reviews/ as the place for bug specs.

### CR-17 The authoritative documents are named as bare backticked file names, not linked, and two of them don't live where the bare name suggests.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:10
- Finder candidate: F19
- Rule: wt-spec-gate:CLAUDE.md:47
- Rule text: Keep files **concise and referenced**, not duplicated. Link with relative paths; don't copy shared rules into project files.
- Graded: Major — readability with no behavioural effect

**What goes wrong.** The authoritative documents are named as bare backticked file names, not linked, and two of them don't live where the bare name suggests. GATE_APP_INTEGRATION.md is in domains/scanning/ and DESIGN_SYSTEM.md is in projects/passlify-gate-app/; `passlify-gate-app/CLAUDE.md` (line 41) and the constitution are not linked either.

Scenario: This breaks the root CLAUDE.md rule "Keep files **concise and referenced**, not duplicated. Link with relative paths".

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:10
```
changes, and a finding that cannot be reproduced is reported, not "fixed". `GATE_APP_SPEC.md`,
`GATE_APP_INTEGRATION.md` and `DESIGN_SYSTEM.md` stay authoritative; nothing here changes the server
contract or the Room schema. Status: **built and JVM-tested**, not verified on a phone or against a
```

**Suggested fix.** link with relative paths (../../GATE_APP_SPEC.md, ../../domains/scanning/GATE_APP_INTEGRATION.md, ../../projects/passlify-gate-app/DESIGN_SYSTEM.md).

### CR-18 The CR-82 and CR-83 exceptions only amend the gate repo's CLAUDE.md and constitution, so even if the owner applies them the rules stay in force in passlify-spec.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:41
- Finder candidate: F13
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** The CR-82 and CR-83 exceptions only amend the gate repo's CLAUDE.md and constitution, so even if the owner applies them the rules stay in force in passlify-spec. GATE_APP_SPEC.md §9 says "five screens and one modal … a requirement" and §11.1 says "Ticket ids are still never stored". projects/passlify-gate-app/CLAUDE.md:41 and CODING_RULES.md:23 and :52 repeat both rules, and the constitution says "where this document and the spec disagree, the spec wins". §8 already lists scan_queue.qrToken, which contradicts §11.1.

Scenario: The owner applies the proposal as written. A later session or review reads GATE_APP_SPEC §11.1 or the spec-side CLAUDE.md, finds qrToken or the 7 screens violating the authoritative rule and reopens CR-82/83. Following the constitution's precedence, it may also "fix" the code back.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:41
```
**CR-82** — `passlify-gate-app/CLAUDE.md`, *Rules that decide whether a person gets through a door*:
```

**Suggested fix.** put both exceptions into the passlify-spec documents in this spec PR (spec first, per CHANGE_PROCESS), then mirror them in the gate repo.

### CR-19 The Source link `[full.md](full.md)` is broken on this branch: reviews/baseline-2026-12/ holds only gate-fixes.md, and full.md is committed on fix/review-baseline-core.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:3
- Finder candidate: F17
- Graded: Minor — readability with no behavioural effect

**What goes wrong.** The Source link `[full.md](full.md)` is broken on this branch: reviews/baseline-2026-12/ holds only gate-fixes.md, and full.md is committed on fix/review-baseline-core. The gate repo's specs/001-review-baseline-fixes/spec.md also points at ../passlify-spec/reviews/baseline-2026-12/full.md.

Scenario: The owner merges this spec PR before the core one, or reads it on its own branch. The findings source that the shortened table depends on is a dead link.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:3
```
`Last updated: 2026-12-21` · Source: [full.md](full.md) (Wiser review of `main`, 2026-12-21; committed on
branch `fix/review-baseline-core`) · Implementing repo: `passlify-gate-app`, branch
```

**Suggested fix.** state that the core spec PR (with full.md) must merge first, or bring full.md onto this branch or a permanent link to it.

### CR-20 The doc contradicts itself on verification.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:8
- Finder candidate: F20
- Graded: Minor — readability with no behavioural effect

**What goes wrong.** The doc contradicts itself on verification. Lines 8-9 say every finding is reproduced with a failing JVM test and one that can't be reproduced is "reported, not fixed". CR-72 and CR-81 are marked "Fix." after inspection only, and CR-84 (a CI workflow) has no test.

Scenario: The owner reads the header as a guarantee that every Fix row has a red-to-green test and approves the camera fixes without the real-phone pass.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:8
```
This is the bug spec for the gate findings of the baseline review: CR-13 (Blocker) and CR-66 to CR-84
(Major). Every finding was treated as a claim: it is reproduced with a failing JVM test before the code
changes, and a finding that cannot be reproduced is reported, not "fixed". `GATE_APP_SPEC.md`,
```

**Suggested fix.** reword the rule, or mark CR-72/81/84 as fixed but not reproduced or verified.

### CR-21 The CR-82 constitution edit points to the wrong paragraph.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:49
- Finder candidate: F21
- Graded: Minor — readability with no behavioural effect

**What goes wrong.** The CR-82 constitution edit points to the wrong paragraph. "Raw ticket ids are never persisted" is in Principle V's first paragraph. The second ends with "paid in **lifetime, not scope**:" and introduces the bullet list, so appending there breaks the list's lead-in and separates the exception from its rule.

Scenario: Applied literally, the exception lands between "…lifetime, not scope:" and the SQLCipher bullets, so the constitution reads incorrectly and the exception sits away from its rule.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:49
```
Constitution, Principle V, second paragraph — append: *"The one exception is the scanned QR token of a
queued, unsynced admission, which the batch sync (DEP-027) requires; it is held only in the encrypted
```

**Suggested fix.** say "first paragraph", right after the raw-ticket-id sentence.

### CR-22 CR-70 depends on server behaviour the contract doesn't promise: "`ticketTypes` (always the full current list)" on a delta.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:23
- Finder candidate: F22
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** CR-70 depends on server behaviour the contract doesn't promise: "`ticketTypes` (always the full current list)" on a delta. API.md:642, CHANGELOG.md:738 ("Full: … + all ticketTypes; delta: entries changed after N + removed[]") and GATE_APP_INTEGRATION §B3 don't say so. Core does send them today (ScanManifestService.findForEventOrdered).

Scenario: A later backend change trims the delta to match the documented delta semantics. CR-70 silently stops working and offline verdicts use stale entry windows again, with no contract-drift test to catch it.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:23
```
| CR-69 | The in-memory "this device admitted it" mark is set only after the queue row and the local-use row committed; a failed commit leaves the ticket admissible on the retry. | Fix. |
| CR-70 | Every download's `ticketTypes` (always the full current list) re-applies name, `validFrom` and `validUntil` to every held entry of that type, so offline verdicts use the organizer's current entry window. | Fix. No schema change. |
| CR-71 | The roster has one tier per ticket type id (the name most of its tickets carry), so a renamed tier never crashes the roster. | Fix. |
```

**Suggested fix.** pin "ticketTypes is the full current list on every response, delta included" in §B3, or drop the claim that nothing touches the contract.

### CR-23 CR-74's recommended measurement uses a 30k manifest, but the spec's design target is 50k.

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:27
- Finder candidate: F23
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** CR-74's recommended measurement uses a 30k manifest, but the spec's design target is 50k. §5.5 and §12 budget a 50k-ticket manifest and an offline verdict under 150 ms.

Scenario: The 30k test passes and the decision closes, then a 50k event's full download (and, with CR-70, every poll) blocks admits beyond the budget at the door.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:27
```
| CR-73 | Failed / can't-verify scans use the denial buzzer, and "record failed" uses the provisional amber. | **Owner decision** — no change. The code matches `DESIGN_SYSTEM.md` *Verdict surfaces* ("can't verify … low buzzer, triple"; "record failed `#E6A812` … low buzzer, triple"), and the spec wins over the review. If the owner wants the change: give both a distinct tone/haptic and give "record failed" a ground no verdict uses (e.g. the can't-verify grey `#9AA8C7` or `Info #6C9CF0`), in `DESIGN_SYSTEM.md` first. |
| CR-74 | A full manifest write holds SQLite's single writer for the whole transaction, so main-thread scan writes wait for it. | **Owner decision** — no change. Mechanism confirmed in code (one `@Transaction` for clear + all inserts; scan writes are synchronous by contract), magnitude not measurable without a device. Options: (a) staging table + short swap (schema v3 + migration); (b) apply a full download in short batches, upsert-then-delete-missing, version written last (no schema change, but a crash mid-way leaves a mixed roster until the next full download); (c) keep it and measure on a low-end phone with a 30k manifest first. Recommendation: (c), then (a) if a write waits > 100 ms. |
| CR-75 | The verdict is shown first; the arrived/total counters are rebuilt off the main thread afterwards. | Fix. (`GateSetupScreen` still builds the roster during composition — outside the scan path, left as is.) |
```

**Suggested fix.** measure at 50k on the low-end phone, including the per-poll retype from CR-70, and judge against the 150 ms verdict budget rather than only "a write waits > 100 ms".

### CR-24 The two Minor gate findings, CR-87 (serial suffix differs by verdict path) and CR-88 (device rename not used by the API client's User-Agent), are missing from both the decisions table and "Out of s…

- Location: wt-spec-gate:reviews/baseline-2026-12/gate-fixes.md:64
- Finder candidate: F24
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** The two Minor gate findings, CR-87 (serial suffix differs by verdict path) and CR-88 (device rename not used by the API client's User-Agent), are missing from both the decisions table and "Out of scope". The scope line says "CR-13 … CR-66 to CR-84" and Out of scope lists only the other repos.

Scenario: The gate findings in full.md are never all accounted for, and CR-87/88 stay open with no owner or tracking.

**Evidence.** reviews/baseline-2026-12/gate-fixes.md:64
```
\## Out of scope
```

**Suggested fix.** list CR-87/CR-88 as deferred, with a tracking item, or decide them here.

## Reviewed

| Repository | Remote | Path | Branch | Base | Head | Fingerprint |
|---|---|---|---|---|---|---|
| wt-gate | https://github.com/cune7/passlify-gate-app.git | . | fix/review-baseline-gate | 8fc5779711ab21492bd44b3c40e52bbb636656e0 | 20ad5c6ca28ffee5b466f8c200f73bc5e1922ecc | sha256:9f7f23214577e96129fc54d6e6103325e3b362a952db6c0a28ca981d12e48923 |
| wt-spec-gate | https://github.com/cune7/passlify-spec.git | ../wt-spec-gate | fix/review-baseline-gate | 08c4fbaeb05a9d58044fdee36b545b6ef50b4f67 | b164c7affc5e0f521c6a89f9023805d631fda4fc | sha256:d5336059cfeda8db8426dc327b0c7f3066dc7244f3c1da2a3e402b301718d0a2 |

- Excluded: none
- Reviewer: opus requested, claude-opus-5-5 ran; effort xhigh
- Finder candidates: 24
- Dropped candidates: none

### Reviewed paths

| Repository | Path | Blob |
|---|---|---|
| wt-gate | .github/workflows/ci.yml | 33d9ac981e3a5b186ce6e413e714dcb060000cbe |
| wt-gate | README.md | 206ff121877db6d77535b7eb609d6ac610df62c3 |
| wt-gate | api/build.gradle.kts | 276a6db415471496f89bb23473f0ab65f41908cf |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/ApiPinning.kt | 34ca79449f4ca625c3817d91798125ddf7f3ab6a |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt | 5df412b744e16ed0c6c740d02e3631aa07902427 |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateMappers.kt | a00f5f6e12a73a361bf2b9943b4507526eaf606d |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/ApiPinningTest.kt | 45ab447578a09cbb3411b510fcb5bfaad37e39d7 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateApiClientTest.kt | 03123f7977c8f48713cc16aa0e34590d61b2ca79 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateMappersTest.kt | 51ff4643e9d28609e0c4b5ade6942d19ed7e357b |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/MapperEdgeCasesTest.kt | 1f000f626f6ebd5e0613bfbbf3455317b122eabd |
| wt-gate | app/src/androidTest/kotlin/com/passlify/gate/storage/DaoTest.kt | 34eac30b10539e6b3387d9707553b4d4e0d42516 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/di/AppModule.kt | e4b9d5aba9addc7dcd09d43b5ddd74ad77b1de0d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt | 5538880d323ab15ad7a78f9cd56985887e8794ce |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt | 3c52fc93c9d2278f423cfb1d9ee8a6a96877dabf |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt | fb6c9b33dec9ca83cf68aba6174968efc5848206 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt | 18df03c375059924b90bc3c1bb0ad64b503f99d7 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt | 0d2a3672152f42223b34e340605d23fe64b29ebc |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt | 258c9f063b4db9b9b4234c4bc366b45616ecfe08 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt | 41519f0ca881b787ef8308c3ac23d17d2d1bd232 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt | 05cbc9004551f8e955e26ca9d07244449d670daa |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/Rows.kt | a7b94bdb18c8720fbef6ff3bce54e2219d9026dd |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt | 240eff610f952752de1d7594ceece8ae87c7a940 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt | e1e10a68f4fb2b63763ac5752e9064155bcf5d21 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveTicketManifestTest.kt | eeb40b221e83fd8b816c9b469d8c549536eff4e4 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/session/SessionStoreTest.kt | a5089da6d1d00dcf235dec08db1c750a4e0e4f03 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/storage/GateStorageRecoveryTest.kt | 5c3238d8a2f451ffaa9caf9e2da72b04300eec70 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/testing/FakeStorage.kt | 4b8a842612b751212d3f1a55c75ba966b0aa6ec9 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/scanner/ScannerViewModelTest.kt | a0f613bba30c069c7fed1e7ad34d1f275d4ce45a |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ManifestHasher.kt | d39a4519853d524d0bf6f4febc94d8b96aa3a95f |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/Roster.kt | 7eab115c060547e9e1bf44dbff1cac7c5c7e1acf |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanGate.kt | 11c25a47e4ad052185046cb1d812c2ce39eb1878 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanPipeline.kt | f1da46a23ed31b2007446b589feeb6d3f04b6d48 |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/RosterTest.kt | bb8c6792a57d61d01fa70a2b80684998e7666fee |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/ScanGateTest.kt | 268826c297faac1bc75d3a4bbc8c8e2e70619791 |
| wt-gate | specs/001-review-baseline-fixes/analyze.md | 92a7c5cb8b3b2bb1951b63c21b2c1e018a13d848 |
| wt-gate | specs/001-review-baseline-fixes/checklists/requirements.md | cb726d107a24a364fef3f8b55faffa2bff6c783f |
| wt-gate | specs/001-review-baseline-fixes/plan.md | fe630fc939905e9f726523c3450f1f4864691256 |
| wt-gate | specs/001-review-baseline-fixes/spec.md | b68189794799d0862aa43f6fa2072cab018c99d9 |
| wt-gate | specs/001-review-baseline-fixes/tasks.md | 58112fac326917576da79eb44ec6b885d0747d0e |
| wt-spec-gate | reviews/baseline-2026-12/gate-fixes.md | e80f09c7760a6ea24f478335f7920705fdfe915a |
