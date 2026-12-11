package com.passlify.gate.live

import com.passlify.gate.api.ApiResult
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.api.dto.ManifestEntryDto
import com.passlify.gate.api.dto.ManifestTicketTypeDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.TicketStatusDto
import com.passlify.gate.domain.ManifestHasher
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.domain.TokenHasher
import com.passlify.gate.scan.ManifestState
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
    private val api = mockk<GateApiClient> {
        coEvery { manifest(any(), any()) } answers {
            calls += firstArg<String>() to secondArg<Long?>()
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
    ) = ApiResult.Ok(
        ScanManifestResponseDto(
            eventId = eventId, version = version, full = full, salt = salt,
            ticketTypes = listOf(ManifestTicketTypeDto(id = "tt", name = "Parter")),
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
}
