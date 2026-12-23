package com.passlify.gate.live

import com.passlify.gate.scan.SyncState
import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanBatchRequestDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanBatchResultDto
import com.passlify.gate.api.dto.ScanDenyReasonDto
import com.passlify.gate.api.dto.ScanResultDto
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.Verdict
import com.passlify.gate.scan.BackgroundSync
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.SyncScheduler
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.session.AppScope
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.LocalUseRow
import com.passlify.gate.storage.ScanRow
import com.passlify.gate.testing.EVENT
import com.passlify.gate.testing.FakeConnectivity
import com.passlify.gate.testing.FakeStorage
import com.passlify.gate.testing.Tokens
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** TST-32: the offline queue — durable before green, synced in device order, settled by the server's say-so. */
class LiveScanStoreTest {

    private val t0 = Instant.parse("2026-12-11T19:00:00Z")
    private val fs = FakeStorage(exists = true)
    private val net = FakeConnectivity(online = false)
    private val session = MutableStateFlow<GateSession>(GateSession.Open(EVENT, "Ulaz A", scanning = true))
    private val sent = mutableListOf<ScanBatchRequestDto>()
    private var answer: (ScanBatchRequestDto) -> ApiResult<ScanBatchResponseDto> = { req -> ok(req.scans.map { accepted(it.clientScanId) }) }

    private val api = mockk<GateApiClient> {
        coEvery { batch(any()) } answers { firstArg<ScanBatchRequestDto>().also(sent::add).let(answer) }
    }
    private val manifest = mockk<LiveTicketManifest> {
        every { hashOf(any()) } answers { "H-" + firstArg<String>() }
        every { markLocal(any(), any(), any(), any()) } answers {
            fs.manifest.putLocalUse(LocalUseRow(firstArg(), secondArg<Instant>().toString(), thirdArg(), arg(3)))
        }
        every { persistLocal(any(), any(), any(), any()) } answers {
            fs.manifest.putLocalUse(LocalUseRow(firstArg(), secondArg<Instant>().toString(), thirdArg(), arg(3)))
            LiveTicketManifest.LocalUse(secondArg(), thirdArg(), arg(3))
        }
        every { commitLocal(any(), any()) } returns Unit
    }
    private val sessionStore = mockk<SessionStore> { every { state } returns session }
    private val identity = mockk<DeviceIdentity> { every { deviceId } returns "dev-1" }
    private val clock = ServerClock()
    private val scheduler = object : SyncScheduler {
        var scheduled = 0
        var cancelled = 0
        override fun schedule() { scheduled++ }
        override fun cancel() { cancelled++ }
    }

    private fun TestScope.store() =
        LiveScanStore(
            api, manifest, sessionStore, net, identity, clock, fs.storage, AppScope(backgroundScope.coroutineContext), scheduler,
            hintDispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler),
        )

    private fun admission(id: String, at: Instant = t0, ticket: String = "T-$id", gate: String? = "Ulaz A") =
        Admission(scanId = id, ticketId = ticket, qrToken = "QR-$id", gate = gate, at = at)

    private fun offlineAdmit(id: String, at: Instant) =
        ScanRecord.of(id, Verdict.AllowedProvisional(ScannedTicket(ticketId = "T-$id", attendeeName = "Ana")), at, "Ulaz A")

    private fun ok(results: List<ScanBatchResultDto>) = ApiResult.Ok(ScanBatchResponseDto(results = results))
    private fun accepted(id: String) = ScanBatchResultDto(clientScanId = id, result = ScanResultDto.ALLOWED)

    // --- queue before you show green --------------------------------------------------------------

    @Test
    fun `an admission is on disk, with its token and hash, before recordAdmission returns`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))

        // Nothing has been scheduled yet: whatever is on disk now was written synchronously.
        val row = fs.scans.get("s-1").shouldNotBeNull()
        row.sync shouldBe "PENDING"
        row.qrToken shouldBe "QR-s-1"
        row.entryHash shouldBe "H-T-s-1"
        fs.manifest.localUses["H-T-s-1"].shouldNotBeNull().confirmed shouldBe false
        store.records.value.single().sync shouldBe SyncStatus.PENDING
        store.state.value.pending shouldBe 1
    }

    @Test
    fun `a failed write throws, leaves nothing half-written and shows nothing`() = runTest {
        val store = store()
        fs.manifest.failLocalUse = true

        shouldThrow<IllegalStateException> { store.recordAdmission(admission("s-1")) }

        fs.scans.rows.shouldBeEmpty() // the queue row rolled back with the failed local-use row
        store.records.value.shouldBeEmpty()
        store.state.value.pending shouldBe 0
    }

    @Test
    fun `a full disk on the queue row itself throws too`() = runTest {
        val store = store()
        fs.scans.failWrites = true
        shouldThrow<IllegalStateException> { store.recordAdmission(admission("s-1")) }
        store.records.value.shouldBeEmpty()
    }

    @Test
    fun `logging the verdict fills in the queue row's display fields without un-queueing it`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        store.log(offlineAdmit("s-1", t0))

        val row = fs.scans.get("s-1").shouldNotBeNull()
        row.attendeeName shouldBe "Ana"
        row.sync shouldBe "PENDING"
        row.qrToken shouldBe "QR-s-1"
        store.records.value shouldHaveSize 1
    }

    @Test
    fun `a server-confirmed admission is marked confirmed in the manifest, nothing queued`() = runTest {
        val store = store()
        store.recordConfirmed("T-x", "VIP", t0)
        verify { manifest.markLocal("H-T-x", t0, "VIP", confirmed = true) }
        fs.scans.rows.shouldBeEmpty()
    }

    // --- sync ---------------------------------------------------------------------------------------

    @Test
    fun `the queue goes up in device order, as ALLOWED, with this device and the clock offset`() = runTest {
        val store = store()
        store.recordAdmission(admission("c", t0.plusSeconds(2)))
        store.recordAdmission(admission("a", t0))
        store.recordAdmission(admission("b", t0.plusSeconds(1), gate = "G".repeat(100)))

        net.online.value = true
        store.syncNow()
        runCurrent()

        val req = sent.single()
        req.scans.map { it.clientScanId } shouldContainExactly listOf("a", "b", "c")
        req.eventId shouldBe EVENT.id
        req.deviceId shouldBe "dev-1"
        req.clockOffsetMs shouldBe 0
        req.scans.map { it.localVerdict }.toSet() shouldBe setOf(ScanResultDto.ALLOWED)
        req.scans.first().qrToken shouldBe "QR-a"
        req.scans.first().scannedAt shouldBe t0.toString()
        req.scans[1].gate shouldBe "G".repeat(80)
    }

    @Test
    fun `accepted rows are synced and lose their raw token`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        net.online.value = true
        store.syncNow()
        runCurrent()

        store.records.value.single().sync shouldBe SyncStatus.SYNCED
        fs.scans.get("s-1").shouldNotBeNull().apply {
            sync shouldBe "SYNCED"
            qrToken.shouldBeNull()
            entryHash.shouldBeNull()
        }
        store.state.value.pending shouldBe 0
        store.state.value.syncing shouldBe false
        store.state.value.lastSyncedAt.shouldNotBeNull()
    }

    @Test
    fun `a conflict records who won - online wins, retroactively`() = runTest {
        answer = {
            ok(
                listOf(
                    ScanBatchResultDto(
                        clientScanId = "s-1", result = ScanResultDto.DENIED, reason = ScanDenyReasonDto.ALREADY_USED, conflict = true,
                        serverFirstScanAt = "2026-12-11T18:59:00Z", serverFirstGate = "VIP",
                    ),
                ),
            )
        }
        val store = store()
        store.recordAdmission(admission("s-1"))
        net.online.value = true
        store.syncNow()
        runCurrent()

        val r = store.records.value.single()
        r.sync shouldBe SyncStatus.CONFLICT
        r.reason shouldBe DenyReason.ALREADY_USED
        r.conflict shouldBe Conflict(Instant.parse("2026-12-11T18:59:00Z"), "VIP")
        fs.scans.get("s-1").shouldNotBeNull().apply {
            sync shouldBe "CONFLICT"
            conflictGate shouldBe "VIP"
            qrToken.shouldBeNull()
        }
        store.state.value.conflicts shouldBe 1
        store.state.value.pending shouldBe 0
    }

    @Test
    fun `a conflict with no reason or winner still reads ALREADY_USED at the scan's own time`() = runTest {
        answer = { ok(listOf(ScanBatchResultDto(clientScanId = "s-1", result = ScanResultDto.DENIED))) }
        val store = store()
        store.recordAdmission(admission("s-1"))
        net.online.value = true
        store.syncNow()
        runCurrent()

        val r = store.records.value.single()
        r.reason shouldBe DenyReason.ALREADY_USED
        r.conflict shouldBe Conflict(t0, null)
    }

    @Test
    fun `a duplicate replay of an accepted scan settles as synced`() = runTest {
        answer = { ok(listOf(ScanBatchResultDto(clientScanId = "s-1", result = ScanResultDto.ALLOWED, duplicate = true))) }
        val store = store()
        store.recordAdmission(admission("s-1"))
        net.online.value = true
        store.syncNow()
        runCurrent()
        store.records.value.single().sync shouldBe SyncStatus.SYNCED
    }

    @Test
    fun `a failed row stays queued with its token, and sync does not spin on it`() = runTest {
        answer = { req ->
            ok(
                listOf(
                    accepted("a"),
                    ScanBatchResultDto(clientScanId = "b", error = "INTERNAL"),
                    // "c" has no result at all — retried too.
                ),
            ).also { check(req.scans.size == 3) }
        }
        val store = store()
        store.recordAdmission(admission("a", t0))
        store.recordAdmission(admission("b", t0.plusSeconds(1)))
        store.recordAdmission(admission("c", t0.plusSeconds(2)))
        net.online.value = true
        store.syncNow()
        runCurrent()

        sent shouldHaveSize 1
        store.records.value.associate { it.id to it.sync } shouldBe
            mapOf("a" to SyncStatus.SYNCED, "b" to SyncStatus.PENDING, "c" to SyncStatus.PENDING)
        fs.scans.get("b").shouldNotBeNull().qrToken shouldBe "QR-b"
        fs.scans.get("c").shouldNotBeNull().qrToken shouldBe "QR-c"
        store.state.value.pending shouldBe 2

        // The next sync resends only what is still queued.
        answer = { req -> ok(req.scans.map { accepted(it.clientScanId) }) }
        store.syncNow()
        runCurrent()
        sent.last().scans.map { it.clientScanId } shouldContainExactly listOf("b", "c")
        store.state.value.pending shouldBe 0
    }

    @Test
    fun `a transport failure or a 5xx keeps everything queued`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        net.online.value = true

        answer = { ApiResult.NetworkError(IOException("no route")) }
        store.syncNow()
        runCurrent()
        answer = { ApiResult.HttpError(503, ProblemDto(code = "UNAVAILABLE")) }
        store.syncNow()
        runCurrent()

        sent shouldHaveSize 2
        store.records.value.single().sync shouldBe SyncStatus.PENDING
        fs.scans.get("s-1").shouldNotBeNull().qrToken shouldBe "QR-s-1"
        store.state.value.syncing shouldBe false
    }

    @Test
    fun `more than one batch's worth goes up in successive batches`() = runTest {
        val store = store()
        repeat(501) { store.recordAdmission(admission("s-%04d".format(it), t0.plusMillis(it.toLong()))) }
        net.online.value = true
        store.syncNow()
        runCurrent()

        sent.map { it.scans.size } shouldContainExactly listOf(500, 1)
        sent.last().scans.single().clientScanId shouldBe "s-0500"
        store.state.value.pending shouldBe 0
    }

    @Test
    fun `no sync while offline or once access is lost`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        store.syncNow()
        runCurrent()
        sent.shouldBeEmpty()

        session.value = GateSession.AccessLost(EVENT, "Ulaz A", com.passlify.gate.domain.AccessLoss.REVOKED)
        net.online.value = true
        store.syncNow()
        advanceTimeBy(5_000)
        sent.shouldBeEmpty()
        store.records.value.single().sync shouldBe SyncStatus.PENDING
    }

    @Test
    fun `logging an offline admit while online syncs it straight away`() = runTest {
        net.online.value = true
        val store = store()
        store.recordAdmission(admission("s-1"))
        store.log(offlineAdmit("s-1", t0))
        runCurrent()
        sent shouldHaveSize 1
    }

    @Test
    fun `coming back online syncs what is queued after a short settle`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        runCurrent()
        net.online.value = true
        advanceTimeBy(1_000)
        sent.shouldBeEmpty()
        advanceTimeBy(1_000)
        sent shouldHaveSize 1
    }

    @Test
    fun `a queue left from before a restart is reloaded and synced`() = runTest {
        fs.scans.put(
            ScanRow(
                clientScanId = "old", scannedAt = t0.toString(), scannedAtMs = t0.toEpochMilli(), kind = "ADMITTED_OFFLINE",
                sync = "PENDING", qrToken = "QR-old", entryHash = "H-old",
            ),
        )
        fs.scans.put(
            ScanRow(clientScanId = "done", scannedAt = t0.toString(), scannedAtMs = t0.toEpochMilli() - 1, kind = "ADMITTED", sync = "NOT_QUEUED"),
        )
        net.online.value = true
        val store = store()
        store.records.value.map { it.id } shouldContainExactly listOf("old", "done")
        store.state.value.pending shouldBe 1

        advanceTimeBy(2_000)
        sent.single().scans.single().qrToken shouldBe "QR-old"
        store.state.value.pending shouldBe 0
    }

    @Test
    fun `an unreadable row in the log is skipped, not fatal`() = runTest {
        fs.scans.put(ScanRow(clientScanId = "bad", scannedAt = "not-a-date", scannedAtMs = 0, kind = "ADMITTED", sync = "NOT_QUEUED"))
        fs.scans.put(ScanRow(clientScanId = "ok", scannedAt = t0.toString(), scannedAtMs = 1, kind = "REFUSED", sync = "NOT_QUEUED"))
        val store = store()
        store.records.value.map { it.id } shouldContainExactly listOf("ok")
    }

    @Test
    fun `nothing is read when there is no event database`() = runTest {
        val empty = FakeStorage(exists = false)
        val store = LiveScanStore(
            api, manifest, sessionStore, net, identity, clock, empty.storage, AppScope(backgroundScope.coroutineContext), scheduler,
            hintDispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler),
        )
        store.records.value.shouldBeEmpty()
        verify(exactly = 0) { empty.storage.db() }
    }

    // --- background sync (WorkManager, GATE-0016) ---------------------------------------------------

    @Test
    fun `an offline admit asks for a background upload, once while the queue is non-empty`() = runTest {
        val store = store()
        runCurrent()
        scheduler.scheduled shouldBe 0

        store.recordAdmission(admission("a"))
        store.recordAdmission(admission("b"))
        runCurrent()
        scheduler.scheduled shouldBe 1
    }

    @Test
    fun `a queue found at start (the OS restarted the process) is scheduled too`() = runTest {
        fs.scans.put(
            ScanRow(
                clientScanId = "old", scannedAt = t0.toString(), scannedAtMs = t0.toEpochMilli(), kind = "ADMITTED_OFFLINE",
                sync = "PENDING", qrToken = "QR-old", entryHash = "H-old",
            ),
        )
        store()
        runCurrent()
        scheduler.scheduled shouldBe 1
    }

    @Test
    fun `the background pass uploads the queue, waits for it and reports done`() = runTest {
        val store = store()
        store.recordAdmission(admission("a"))
        net.online.value = true

        store.syncInBackground() shouldBe BackgroundSync.DONE

        sent.single().scans.single().clientScanId shouldBe "a"
        store.state.value.pending shouldBe 0
        fs.scans.get("a").shouldNotBeNull().qrToken.shouldBeNull()
    }

    @Test
    fun `offline, the background pass sends nothing and asks to retry`() = runTest {
        val store = store()
        store.recordAdmission(admission("a"))

        store.syncInBackground() shouldBe BackgroundSync.RETRY
        sent.shouldBeEmpty()
    }

    @Test
    fun `a server failure keeps the rows queued and asks to retry`() = runTest {
        answer = { ApiResult.NetworkError(IOException("reset")) }
        val store = store()
        store.recordAdmission(admission("a"))
        net.online.value = true

        store.syncInBackground() shouldBe BackgroundSync.RETRY
        store.state.value.pending shouldBe 1
        fs.scans.get("a").shouldNotBeNull().qrToken shouldBe "QR-a"
    }

    @Test
    fun `without an open event the background pass does nothing and stops`() = runTest {
        val store = store()
        store.recordAdmission(admission("a"))
        net.online.value = true
        session.value = GateSession.AccessLost(EVENT, "Ulaz A", AccessLoss.REVOKED)

        store.syncInBackground() shouldBe BackgroundSync.DONE
        sent.shouldBeEmpty()
        store.state.value.pending shouldBe 1 // kept: the record of who got in
    }

    @Test
    fun `an empty queue is done at once`() = runTest {
        net.online.value = true
        store().syncInBackground() shouldBe BackgroundSync.DONE
        sent.shouldBeEmpty()
    }

    @Test
    fun `a background pass during an in-process sync joins it instead of sending the batch twice`() = runTest {
        coEvery { api.batch(any()) } coAnswers {
            delay(5_000)
            firstArg<ScanBatchRequestDto>().also(sent::add).let(answer)
        }
        val store = store()
        store.recordAdmission(admission("a"))
        net.online.value = true
        store.syncNow()
        runCurrent()

        val pass = backgroundScope.launch { store.syncInBackground() shouldBe BackgroundSync.DONE }
        advanceTimeBy(6_000)
        runCurrent()

        pass.isCompleted shouldBe true
        sent shouldHaveSize 1
    }

    // --- prune / wipe --------------------------------------------------------------------------------

    @Test
    fun `pruning the log never drops an unsynced scan`() = runTest {
        val store = store()
        (0 until 3).forEach { store.recordAdmission(admission("q-$it", t0.minusSeconds(1_000L + it))) }
        (0 until 250).forEach {
            store.log(ScanRecord("r-$it", t0.plusSeconds(it.toLong()), null, ScanRecord.Kind.REFUSED, reason = DenyReason.VOID))
        }

        (fs.scans.pruneCalls > 0) shouldBe true
        fs.scans.rows.values.count { it.sync == "PENDING" } shouldBe 3
        fs.scans.rows.values.count { it.sync != "PENDING" } shouldBe 200
        store.records.value.count { it.sync == SyncStatus.PENDING } shouldBe 3
        store.records.value shouldHaveSize 203
        store.state.value.pending shouldBe 3
    }

    @Test
    fun `wipe forgets the queue and the log in memory`() = runTest {
        val store = store()
        store.recordAdmission(admission("s-1"))
        store.wipe()
        store.records.value.shouldBeEmpty()
        store.state.value.pending shouldBe 0
        scheduler.cancelled shouldBe 1 // and the background upload request goes with it

        // Nothing left to send, even once a connection appears.
        net.online.value = true
        store.syncNow()
        advanceTimeBy(5_000)
        coVerify(exactly = 0) { api.batch(any()) }
    }

    @Test
    fun `RV2-F03 the queue loads once storage becomes available, and its size is remembered for the start-clean warning`() = runTest {
        fs.scans.put(ScanRow.from(offlineAdmit("s-1", t0), qrToken = "QR-s-1", entryHash = "H-T-s-1"))
        session.value = GateSession.StorageUnavailable(failedRetries = 0, permanent = false, unsynced = null)
        val store = store()
        runCurrent()
        store.state.value.pending shouldBe 0

        session.value = GateSession.Open(EVENT, "Ulaz A", scanning = true)
        runCurrent()

        store.state.value.pending shouldBe 1
        store.records.value.single().id shouldBe "s-1"
        fs.hint shouldBe 1
    }

    @Test
    fun `RV3-F5 until the stored queue was read the store says so, and a reload reads it`() = runTest {
        fs.scans.put(ScanRow.from(offlineAdmit("s-1", t0), qrToken = "QR-s-1", entryHash = "H-T-s-1"))
        fs.scans.failReads = true
        val store = store()
        runCurrent()
        store.state.value.loaded shouldBe false
        store.reload() shouldBe false

        fs.scans.failReads = false
        store.reload() shouldBe true
        store.state.value.loaded shouldBe true
        store.state.value.pending shouldBe 1
    }

    @Test
    fun `RV3-F7 the unsynced-count hint is written off the scan path, after the admission`() = runTest {
        val store = store()
        runCurrent()
        store.recordAdmission(admission("s-1"))
        fs.hint shouldBe 0 // nothing written on the scan path itself (0 = the count at load)

        runCurrent()
        fs.hint shouldBe 1
    }

    @Test
    fun `RVF-F38 a late first load keeps the richer in-memory record`() = runTest {
        fs.scans.failReads = true
        val store = store()
        runCurrent()
        store.recordAdmission(admission("s-1"))
        fs.scans.failWrites = true // the display fields never reach the database
        store.log(offlineAdmit("s-1", t0))
        fs.scans.failWrites = false
        fs.scans.failReads = false

        store.reload() shouldBe true

        store.records.value.single().attendeeName shouldBe "Ana"
        store.state.value.pending shouldBe 1
    }

    @Test
    fun `RVF-F30 a queue that stays unreadable offers a confirmed close, with the remembered count`() = runTest {
        fs.hint = 4
        fs.scans.failReads = true
        val store = store()
        runCurrent()
        repeat(5) { store.reload() } // automatic reloads (a screen opening, ticks) don't count
        store.state.value.canCloseUnread shouldBe false
        repeat(SyncState.MAX_LOAD_FAILURES) { store.reload(byOperator = true) }

        store.state.value.apply {
            loaded shouldBe false
            canCloseUnread shouldBe true
            unsyncedHint shouldBe 4
        }
    }

    @Test
    fun `VER-CR-21 storage unavailable in a background run is retried once, then left for WorkManager to retry`() = runTest {
        session.value = GateSession.StorageUnavailable(failedRetries = 0, permanent = false, unsynced = 12)
        every { sessionStore.retryStorage(any()) } answers { } // the open still fails
        val store = store()

        store.syncInBackground() shouldBe BackgroundSync.RETRY
        verify { sessionStore.retryStorage(false) }
    }

    @Test
    fun `VER-CR-25 after a wipe the store is loaded, so the next event's failed read is not hidden`() = runTest {
        fs.scans.failReads = true
        val store = store()
        runCurrent()
        store.wipe()

        store.state.value.loaded shouldBe true
        store.reload() shouldBe true // memory equals the deleted database: nothing to read
    }

    @Test
    fun `OFF-CR-18 a deferred queue read never runs on the calling thread`() = runTest {
        fs.scans.failReads = true
        net.online.value = true
        val store = store()
        runCurrent()
        fs.scans.failReads = false
        val before = fs.scans.reads

        store.syncNow() // e.g. log() of a pending verdict, on the main thread
        fs.scans.reads shouldBe before

        runCurrent()
        store.state.value.loaded shouldBe true
    }
}
