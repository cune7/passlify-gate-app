package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.ManifestEntryDto
import com.passlify.gate.api.dto.ManifestTicketTypeDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.domain.TokenHasher
import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.SyncScheduler
import com.passlify.gate.session.AppScope
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.storage.LocalUseRow
import com.passlify.gate.storage.ManifestEntryRow
import com.passlify.gate.storage.ManifestMetaRow
import com.passlify.gate.testing.EVENT
import com.passlify.gate.testing.FakeConnectivity
import com.passlify.gate.testing.FakeStorage
import com.passlify.gate.testing.OTHER_EVENT_ID
import com.passlify.gate.testing.OTHER_SALT
import com.passlify.gate.testing.SALT
import com.passlify.gate.testing.TICKET_ID
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** TST-34: full download, deltas, 409 → full, removals, and a refund that lands before the next scan. */
class LiveTicketManifestTest {

    private val fs = FakeStorage(exists = true)
    private val net = FakeConnectivity(online = true)
    private val session = MutableStateFlow<GateSession>(GateSession.Open(EVENT, "Ulaz A", scanning = true))
    private val sessionStore = mockk<SessionStore> { every { state } returns session }

    /** Each call takes the next scripted answer; the `since` of every call is recorded. */
    private val script = ArrayDeque<ApiResult<ScanManifestResponseDto>>()
    private val calls = mutableListOf<Pair<String, Long?>>()
    /** When set, every download waits for it before answering — a slow network. */
    private var hold: CompletableDeferred<Unit>? = null
    private val api = mockk<GateApiClient> {
        coEvery { manifest(any(), any()) } coAnswers {
            calls += firstArg<String>() to secondArg<Long?>()
            hold?.await()
            script.removeFirstOrNull() ?: ApiResult.NetworkError(IOException("script exhausted"))
        }
    }

    private val hasher = ManifestHasher.fromWire(SALT)
    private val ticketB = "44444444-4444-4444-4444-444444444444"
    private val ticketC = "55555555-5555-5555-5555-555555555555"
    private fun h(ticket: String, salt: String = SALT) = ManifestHasher.fromWire(salt).hash(ticket)!!

    private fun TestScope.manifest(): LiveTicketManifest =
        LiveTicketManifest(api, sessionStore, fs.storage, net, AppScope(backgroundScope.coroutineContext))
            .also { it.io = StandardTestDispatcher(testScheduler) }

    private fun dto(
        version: Long,
        full: Boolean?,
        entries: List<ManifestEntryDto> = emptyList(),
        removed: List<String>? = null,
        salt: String = SALT,
        eventId: String = EVENT.id,
        types: List<ManifestTicketTypeDto> = listOf(ManifestTicketTypeDto(id = "tt", name = "Parter")),
    ) = ApiResult.Ok(
        ScanManifestResponseDto(
            eventId = eventId, version = version, full = full, salt = salt,
            ticketTypes = types,
            entries = entries, removed = removed,
        ),
    )

    private fun e(ticket: String, status: TicketStatusDto = TicketStatusDto.VALID, name: String = "Ana", salt: String = SALT) =
        ManifestEntryDto(h = h(ticket, salt), tt = "tt", s = status, n = name, sn = "0042", tokenHash = "AB" + ticket.take(4))

    // --- downloads ----------------------------------------------------------------------------------

    @Test
    fun `an open event downloads the full manifest and scans read it`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID), e(ticketB, name = "Bojan")))
        val m = manifest()
        runCurrent()

        calls shouldContainExactly listOf(EVENT.id to null)
        m.state.value.shouldBeInstanceOf<ManifestState.Ready>().apply {
            version shouldBe 1
            entries shouldBe 2
        }
        m.lookup(TICKET_ID).shouldNotBeNull().apply {
            attendeeName shouldBe "Ana"
            ticketTypeName shouldBe "Parter"
            status shouldBe TicketStatus.VALID
            tokenHash shouldBe "ab" + TICKET_ID.take(4) // normalised to lowercase
        }
        m.all() shouldHaveSize 2
        fs.manifest.meta.shouldNotBeNull().salt shouldBe SALT
        // Never a raw ticket id on disk.
        fs.manifest.entries.keys.none { it.contains(TICKET_ID) } shouldBe true
    }

    @Test
    fun `a minute later a delta adds, changes and removes entries`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID), e(ticketB)))
        script += dto(2, full = false, entries = listOf(e(ticketC, name = "Cica")), removed = listOf(h(ticketB)))
        val m = manifest()
        runCurrent()
        advanceTimeBy(60_001)

        calls shouldContainExactly listOf(EVENT.id to null, EVENT.id to 1L)
        m.lookup(ticketB).shouldBeNull()
        m.lookup(ticketC).shouldNotBeNull().attendeeName shouldBe "Cica"
        m.lookup(TICKET_ID).shouldNotBeNull()
        (m.state.value as ManifestState.Ready).apply {
            version shouldBe 2
            entries shouldBe 2
        }
        m.all().mapNotNull { it.attendeeName }.sorted() shouldContainExactly listOf("Ana", "Cica")
    }

    @Test
    fun `a refund delta flips VALID to VOID before the next scan`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = false, entries = listOf(e(TICKET_ID, status = TicketStatusDto.VOID)))
        val m = manifest()
        runCurrent()
        m.lookup(TICKET_ID)!!.status shouldBe TicketStatus.VALID

        m.refresh()
        runCurrent()
        m.lookup(TICKET_ID)!!.status shouldBe TicketStatus.VOID
    }

    @Test
    fun `a 409 on a delta earns exactly one full re-download`() = runTest {
        script += dto(5, full = true, entries = listOf(e(TICKET_ID)))
        script += ApiResult.HttpError(409, ProblemDto(code = "MANIFEST_VERSION_AHEAD", currentVersion = 2))
        script += dto(2, full = true, entries = listOf(e(ticketB)))
        val m = manifest()
        runCurrent()
        m.refresh()
        runCurrent()

        calls shouldContainExactly listOf(EVENT.id to null, EVENT.id to 5L, EVENT.id to null)
        m.lookup(TICKET_ID).shouldBeNull() // full replaces, it doesn't merge
        m.lookup(ticketB).shouldNotBeNull()
        (m.state.value as ManifestState.Ready).version shouldBe 2
    }

    @Test
    fun `a 409 on the full download itself is a failure, not a loop`() = runTest {
        script += ApiResult.HttpError(409, null)
        val m = manifest()
        runCurrent()
        calls shouldHaveSize 1
        m.state.value shouldBe ManifestState.Failed(0, offline = false)
    }

    @Test
    fun `a delta under a new salt is never mixed in - it triggers a full download`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = false, entries = listOf(e(ticketB, salt = OTHER_SALT)), salt = OTHER_SALT)
        script += dto(2, full = true, entries = listOf(e(TICKET_ID, salt = OTHER_SALT), e(ticketB, salt = OTHER_SALT)), salt = OTHER_SALT)
        val m = manifest()
        runCurrent()
        m.refresh()
        runCurrent()

        calls.map { it.second } shouldContainExactly listOf(null, 1L, null)
        m.lookup(TICKET_ID).shouldNotBeNull().id shouldBe h(TICKET_ID, OTHER_SALT)
        m.lookup(ticketB).shouldNotBeNull()
        m.tokenHash("qr") shouldBe TokenHasher.hash(OTHER_SALT, "qr")
        fs.manifest.entries.keys shouldBe setOf(h(TICKET_ID, OTHER_SALT), h(ticketB, OTHER_SALT))
    }

    @Test
    fun `a missing 'full' flag is read as a full set`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = null, entries = listOf(e(ticketB)))
        val m = manifest()
        runCurrent()
        m.refresh()
        runCurrent()
        m.lookup(TICKET_ID).shouldBeNull()
        m.lookup(ticketB).shouldNotBeNull()
    }

    @Test
    fun `failures keep the manifest we have and say whether we are offline`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += ApiResult.NetworkError(IOException("no route"))
        script += ApiResult.HttpError(500, null)
        script += ApiResult.DecodeError(IllegalStateException("garbage"))
        script += dto(9, full = true, eventId = OTHER_EVENT_ID, entries = listOf(e(ticketB)))
        script += ApiResult.Ok(ScanManifestResponseDto(eventId = EVENT.id, version = 3, salt = null))
        val m = manifest()
        runCurrent()

        m.refresh(); runCurrent()
        m.state.value shouldBe ManifestState.Failed(1, offline = true)
        m.refresh(); runCurrent()
        m.state.value shouldBe ManifestState.Failed(1, offline = false)
        m.refresh(); runCurrent()
        m.state.value shouldBe ManifestState.Failed(1, offline = false)
        m.refresh(); runCurrent() // another event's manifest
        m.state.value shouldBe ManifestState.Failed(1, offline = false)
        m.refresh(); runCurrent() // no salt
        m.state.value shouldBe ManifestState.Failed(1, offline = false)

        m.lookup(TICKET_ID).shouldNotBeNull()
        m.lookup(ticketB).shouldBeNull()
    }

    @Test
    fun `the connection coming back triggers a refresh, and nothing is fetched while offline`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = false, entries = listOf(e(ticketB)))
        val m = manifest()
        runCurrent()
        net.online.value = false
        runCurrent()
        advanceTimeBy(120_001)
        calls shouldHaveSize 1

        net.online.value = true
        runCurrent()
        calls shouldHaveSize 2
        m.lookup(ticketB).shouldNotBeNull()
    }

    // --- this device's admissions -----------------------------------------------------------------------

    @Test
    fun `a local admission survives a delta and shows as used`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = false, entries = listOf(e(TICKET_ID, name = "Ana Renamed")))
        val m = manifest()
        runCurrent()
        val at = Instant.parse("2026-12-11T19:30:00Z")
        m.markLocal(h(TICKET_ID), at, "Ulaz A", confirmed = false)
        m.refresh(); runCurrent()

        m.lookup(TICKET_ID)!!.apply {
            attendeeName shouldBe "Ana Renamed"
            localUsedAt shouldBe at
            localUsedGate shouldBe "Ulaz A"
            isUsed shouldBe true
        }
        fs.manifest.localUses[h(TICKET_ID)].shouldNotBeNull().confirmed shouldBe false
    }

    @Test
    fun `a server-confirmed admission is USED with the server's time and door`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()
        val at = Instant.parse("2026-12-11T19:30:00Z")
        m.markLocal(h(TICKET_ID), at, "VIP", confirmed = true)
        m.lookup(TICKET_ID)!!.apply {
            status shouldBe TicketStatus.USED
            serverUsedAt shouldBe at
            serverUsedGate shouldBe "VIP"
        }
        // A later provisional admission doesn't downgrade it, and isn't written.
        m.markLocal(h(TICKET_ID), at.plusSeconds(60), "B", confirmed = false)
        fs.manifest.localUses.getValue(h(TICKET_ID)).gate shouldBe "VIP"
    }

    @Test
    fun `a ticket id that isn't a UUID can't be in the manifest`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()
        m.lookup("not-a-uuid").shouldBeNull()
        m.hashOf("not-a-uuid").shouldBeNull()
    }

    // --- restart, event change, wipe -------------------------------------------------------------------

    @Test
    fun `a restart serves the stored manifest before any network`() = runTest {
        fs.manifest.meta = ManifestMetaRow(eventId = EVENT.id, version = 7, salt = SALT, fetchedAt = "2026-12-11T18:00:00Z")
        fs.manifest.entries[h(TICKET_ID)] = ManifestEntryRow(h(TICKET_ID), "tt", "Parter", "VALID", attendeeName = "Ana")
        fs.manifest.localUses[h(TICKET_ID)] = LocalUseRow(h(TICKET_ID), "2026-12-11T19:00:00Z", "Ulaz A", confirmed = false)
        net.online.value = false

        val m = manifest()
        (m.state.value as ManifestState.Ready).apply {
            version shouldBe 7
            entries shouldBe 1
        }
        m.lookup(TICKET_ID)!!.localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
    }

    @Test
    fun `a stored manifest for an event we hold no session for is deleted at start`() = runTest {
        session.value = GateSession.None
        fs.manifest.meta = ManifestMetaRow(eventId = OTHER_EVENT_ID, version = 7, salt = SALT, fetchedAt = "x")
        fs.manifest.entries["H"] = ManifestEntryRow("H", "tt", "Parter", "VALID", attendeeName = "Ana")
        fs.manifest.localUses["H"] = LocalUseRow("H", "x", null, confirmed = false)

        val m = manifest()
        fs.manifest.meta.shouldBeNull()
        fs.manifest.entries.shouldBeEmpty()
        fs.manifest.localUses.shouldBeEmpty()
        m.state.value shouldBe ManifestState.Idle
        m.all().shouldBeEmpty()
    }

    @Test
    fun `opening a different event starts from an empty manifest`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()
        m.markLocal(h(TICKET_ID), Instant.now(), null, confirmed = false)

        script += dto(1, full = true, eventId = OTHER_EVENT_ID, salt = OTHER_SALT, entries = listOf(e(ticketB, salt = OTHER_SALT)))
        session.value = GateSession.Open(EVENT.copy(id = OTHER_EVENT_ID), null, scanning = false)
        runCurrent()

        calls.last() shouldBe (OTHER_EVENT_ID to null)
        m.lookup(TICKET_ID).shouldBeNull()
        m.lookup(ticketB).shouldNotBeNull()
        fs.manifest.localUses.shouldBeEmpty()
    }

    @Test
    fun `wipe forgets everything in memory and stops polling`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()
        m.wipe()
        m.state.value shouldBe ManifestState.Idle
        m.lookup(TICKET_ID).shouldBeNull()
        m.all().shouldBeEmpty()
        m.tokenHash("qr").shouldBeNull()
        advanceTimeBy(180_000)
        calls shouldHaveSize 1
    }

    @Test
    fun `no session, no download`() = runTest {
        session.value = GateSession.None
        val m = manifest()
        m.refresh()
        runCurrent()
        calls.shouldBeEmpty()
        hasher.hash(TICKET_ID).shouldNotBeNull()
    }

    // --- review baseline 2026-12 --------------------------------------------------------------------

    @Test
    fun `CR-67 a download that returns after the event was closed writes nothing back`() = runTest {
        script += ApiResult.NetworkError(IOException("venue wi-fi")) // the first download fails
        val m = manifest()
        runCurrent()

        // The operator taps Retry (a slow download starts), then "Wrong event?" closes the event.
        val slow = CompletableDeferred<Unit>()
        hold = slow
        script += dto(1, full = true, entries = listOf(e(TICKET_ID), e(ticketB, name = "Bojan")))
        m.refresh()
        runCurrent()
        m.wipe()
        fs.storage.destroy()
        session.value = GateSession.None

        slow.complete(Unit)
        runCurrent()

        fs.onDisk shouldBe false
        fs.manifest.entries.shouldBeEmpty()
        fs.manifest.meta.shouldBeNull()
        m.state.value shouldBe ManifestState.Idle
        m.all().shouldBeEmpty()
    }

    @Test
    fun `CR-68 a manifest write that fails is a failed download, not a crash`() = runTest {
        fs.manifest.failApply = true
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()

        m.state.value.shouldBeInstanceOf<ManifestState.Failed>().offline shouldBe false
    }

    @Test
    fun `CR-68 a salt that isn't base64url is refused before anything is written`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)), salt = "not+base64url/salt")
        val m = manifest()
        runCurrent()

        m.state.value.shouldBeInstanceOf<ManifestState.Failed>()
        fs.manifest.meta.shouldBeNull()
    }

    @Test
    fun `CR-68 an unreadable stored salt does not stop the app from starting`() = runTest {
        fs.manifest.meta = ManifestMetaRow(eventId = EVENT.id, version = 1, salt = "not+base64url/salt", fetchedAt = "2026-12-11T18:00:00Z")
        fs.manifest.entries["x"] = ManifestEntryRow("x", "tt", "Parter", "VALID")
        script += dto(2, full = true, entries = listOf(e(TICKET_ID)))

        val m = manifest()
        runCurrent()

        calls.first() shouldBe (EVENT.id to null) // a full download replaces what could not be read
        m.lookup(TICKET_ID).shouldNotBeNull()
    }

    @Test
    fun `CR-70 a ticket type's new entry window and name reach the entries already held`() = runTest {
        script += dto(
            1, full = true, entries = listOf(e(TICKET_ID)),
            types = listOf(ManifestTicketTypeDto(id = "tt", name = "Parter", validUntil = "2026-12-21T22:00:00Z")),
        )
        // The organizer extends the tier to 23:00 and renames it; the delta carries no entry of it.
        script += dto(
            2, full = false,
            types = listOf(ManifestTicketTypeDto(id = "tt", name = "Parter (produženo)", validUntil = "2026-12-21T23:00:00Z")),
        )
        val m = manifest()
        runCurrent()
        advanceTimeBy(60_001)

        m.lookup(TICKET_ID).shouldNotBeNull().apply {
            validUntil shouldBe Instant.parse("2026-12-21T23:00:00Z")
            ticketTypeName shouldBe "Parter (produženo)"
        }
        m.all().single().ticketTypeName shouldBe "Parter (produženo)"
    }

    @Test
    fun `CR-80 a roster read racing a delta never puts the old guest list back in the cache`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        script += dto(2, full = false, entries = listOf(e(ticketC, name = "Cica")))
        val m = manifest()
        runCurrent()

        m.refresh() // the delta is queued
        fs.manifest.onEntriesRead = {
            fs.manifest.onEntriesRead = {}
            testScheduler.runCurrent() // …and commits while the roster is reading v1
        }
        m.all()

        m.all().mapNotNull { it.attendeeName }.sorted() shouldContainExactly listOf("Ana", "Cica")
    }

    @Test
    fun `CR-69 a scan whose commit failed leaves the ticket admissible on the retry`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()
        val store = LiveScanStore(
            api, m, sessionStore, net, mockk<DeviceIdentity> { every { deviceId } returns "dev-1" }, ServerClock(), fs.storage,
            AppScope(backgroundScope.coroutineContext),
            object : SyncScheduler {
                override fun schedule() = Unit
                override fun cancel() = Unit
            },
            hintDispatcher = StandardTestDispatcher(testScheduler),
        )

        fs.failCommit = true // the fsync at the end of the transaction fails; everything rolls back
        shouldThrow<IllegalStateException> {
            store.recordAdmission(Admission(scanId = "s-1", ticketId = TICKET_ID, qrToken = "QR", gate = "Ulaz A", at = Instant.now()))
        }

        fs.manifest.localUses.shouldBeEmpty()
        m.lookup(TICKET_ID).shouldNotBeNull().isUsed shouldBe false
    }

    @Test
    fun `RV2-F06 a poll whose ticket types did not change re-types nothing and writes no entry rows`() = runTest {
        script += dto(1, full = true, entries = listOf(e(TICKET_ID), e(ticketB)))
        script += dto(2, full = false) // an empty delta, the same ticket types
        val m = manifest()
        runCurrent()
        val writes = fs.manifest.entryRowWrites
        val retypes = fs.manifest.retypeCalls

        advanceTimeBy(60_001)

        (m.state.value as ManifestState.Ready).version shouldBe 2
        fs.manifest.retypeCalls shouldBe retypes
        fs.manifest.entryRowWrites shouldBe writes
    }

    // --- RV2-F05 / RV2-F12: recovery never forgets this phone's own admissions ----------------------

    private fun storedEventWithALocalAdmission() {
        fs.manifest.meta = ManifestMetaRow(eventId = EVENT.id, version = 7, salt = SALT, fetchedAt = "2026-12-11T18:00:00Z")
        fs.manifest.entries[h(TICKET_ID)] = ManifestEntryRow(h(TICKET_ID), "tt", "Parter", "VALID", attendeeName = "Ana")
        fs.manifest.localUses[h(TICKET_ID)] = LocalUseRow(h(TICKET_ID), "2026-12-11T19:00:00Z", "Ulaz A", confirmed = false)
    }

    @Test
    fun `RV2-F05 a manifest built while storage is unavailable loads the open event after the retry, local admissions kept`() = runTest {
        storedEventWithALocalAdmission()
        session.value = GateSession.StorageUnavailable(failedRetries = 0, permanent = false, unsynced = 1)
        net.online.value = false
        val m = manifest()
        runCurrent()

        session.value = GateSession.Open(EVENT, "Ulaz A", scanning = true) // the retry opened it
        runCurrent()

        fs.manifest.localUses.keys shouldContainExactly setOf(h(TICKET_ID))
        m.lookup(TICKET_ID).shouldNotBeNull().localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
    }

    @Test
    fun `RV2-F05 a restore that fails half-way is retried, never half-applied`() = runTest {
        storedEventWithALocalAdmission()
        net.online.value = false
        fs.manifest.failLocalUsesRead = true
        val m = manifest()
        runCurrent()

        // Without the overlay a scan could admit the same ticket twice: the lookup fails ("try again").
        shouldThrow<IllegalStateException> { m.lookup(TICKET_ID) }

        fs.manifest.failLocalUsesRead = false
        m.lookup(TICKET_ID).shouldNotBeNull().localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
        fs.manifest.localUses.keys shouldContainExactly setOf(h(TICKET_ID))
    }

    @Test
    fun `RV2-F12 an unreadable stored salt drops entries and meta but keeps local admissions`() = runTest {
        storedEventWithALocalAdmission()
        fs.manifest.meta = fs.manifest.meta!!.copy(salt = "not+base64url/salt")
        script += dto(8, full = true, entries = listOf(e(TICKET_ID)))
        val m = manifest()
        runCurrent()

        fs.manifest.localUses.keys shouldContainExactly setOf(h(TICKET_ID))
        m.lookup(TICKET_ID).shouldNotBeNull().localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
    }

    @Test
    fun `RV3-F1 local admissions survive an unreadable salt, a failed re-download and a restart`() = runTest {
        storedEventWithALocalAdmission()
        fs.manifest.meta = fs.manifest.meta!!.copy(salt = "not+base64url/salt")
        script += ApiResult.NetworkError(IOException("venue offline")) // the full re-download fails
        manifest()
        runCurrent()
        fs.manifest.meta.shouldBeNull() // entries and meta dropped, local_use kept

        // The OS kills the app; on restart there is no meta at all. Then a full manifest arrives.
        script += dto(8, full = true, entries = listOf(e(TICKET_ID)))
        val restarted = manifest()
        runCurrent()

        fs.manifest.localUses.keys shouldContainExactly setOf(h(TICKET_ID))
        restarted.lookup(TICKET_ID).shouldNotBeNull().localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
    }

    @Test
    fun `VER-CR-26 a reset whose read of local admissions fails is retried, never committed half-way`() = runTest {
        session.value = GateSession.None
        fs.manifest.localUses[h(TICKET_ID)] = LocalUseRow(h(TICKET_ID), "2026-12-11T19:00:00Z", "Ulaz A", confirmed = false)
        val m = manifest()
        runCurrent()
        fs.manifest.failLocalUsesRead = true
        session.value = GateSession.Open(EVENT, "Ulaz A", scanning = true) // reset() runs on the first refresh
        runCurrent()

        fs.manifest.failLocalUsesRead = false
        script += dto(1, full = true, entries = listOf(e(TICKET_ID)))
        advanceTimeBy(60_001)

        m.lookup(TICKET_ID).shouldNotBeNull().localUsedAt shouldBe Instant.parse("2026-12-11T19:00:00Z")
    }

    @Test
    fun `OFF-CR-19 a restore racing a close never brings the closed event's manifest back`() = runTest {
        storedEventWithALocalAdmission()
        net.online.value = false
        fs.manifest.failLocalUsesRead = true
        val m = manifest()
        runCurrent()
        fs.manifest.failLocalUsesRead = false
        fs.manifest.onLocalUsesRead = { fs.manifest.onLocalUsesRead = {}; m.wipe() } // the close lands mid-restore

        m.all()

        m.state.value shouldBe ManifestState.Idle
        m.tokenHash("qr").shouldBeNull()
        m.all().shouldBeEmpty()
    }
}
