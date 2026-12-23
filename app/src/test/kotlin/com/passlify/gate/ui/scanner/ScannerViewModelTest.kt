package com.passlify.gate.ui.scanner

import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.QrToken
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.ScannedTicket
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.domain.TokenHasher
import com.passlify.gate.domain.Verdict
import com.passlify.gate.platform.feedback.ScanFeedback
import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.ServerAnswer
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import com.passlify.gate.scan.SyncStatus
import com.passlify.gate.session.GateSession
import com.passlify.gate.session.SessionStore
import com.passlify.gate.testing.EVENT
import com.passlify.gate.testing.FakeConnectivity
import com.passlify.gate.testing.OTHER_EVENT_ID
import com.passlify.gate.testing.SALT
import com.passlify.gate.testing.TICKET_ID
import com.passlify.gate.testing.Tokens
import com.passlify.gate.ui.DemoControls
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * TST-33: the scanner, through the real [ScanPipeline] — online vs offline, the transport-failure
 * fallback (a non-200 is never a refusal), the three verdict states, SEC-G-01's NOT_CURRENT_QR, and
 * the one-badge-one-scan pacing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {

    // --- fakes ---------------------------------------------------------------------------------------

    private class Manifest : TicketManifest {
        val entries = HashMap<String, ManifestEntry>()
        /** Runs whenever the roster is rebuilt — lets a test see what the screen showed at that moment. */
        var onAll: () -> Unit = {}
        override fun lookup(ticketId: String) = entries[ticketId]
        override fun all(): List<ManifestEntry> {
            onAll()
            return entries.values.toList()
        }
        override fun tokenHash(rawQr: String) = TokenHasher.hash(SALT, rawQr)
    }

    private class Recorder : ScanRecorder {
        val admissions = mutableListOf<Admission>()
        val confirmed = mutableListOf<String>()
        var fail = false
        override fun recordAdmission(admission: Admission) {
            check(!fail) { "disk full" }
            admissions += admission
        }

        override fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {
            confirmed += ticketId
        }
    }

    private class Journal : ScanJournal {
        override val records = MutableStateFlow<List<ScanRecord>>(emptyList())
        override fun log(record: ScanRecord) {
            records.value = listOf(record) + records.value
        }
    }

    private class Server : ScanServer {
        var answer: suspend (QrToken) -> ServerAnswer = { ServerAnswer.Unreachable }
        val calls = mutableListOf<QrToken>()
        override suspend fun scan(token: QrToken, eventId: String, gate: String?): ServerAnswer {
            calls += token
            return answer(token)
        }
    }

    private val manifest = Manifest()
    private val recorder = Recorder()
    private val journal = Journal()
    private val server = Server()
    private val net = FakeConnectivity(online = true)
    private val feedback = mockk<ScanFeedback>(relaxed = true)
    private val session = MutableStateFlow<GateSession>(GateSession.Open(EVENT, "Ulaz A", scanning = true))
    private val sessionStore = mockk<SessionStore> { every { state } returns session }
    private val manifestState = MutableStateFlow<ManifestState>(ManifestState.Idle)
    private val manifestSync = object : ManifestSync {
        override val state = manifestState
        override fun refresh() = Unit
    }
    private val sync = object : SyncEngine {
        override val state = MutableStateFlow(SyncState())
        override fun syncNow() = Unit
    }
    private var nowMs = 10_000L

    private lateinit var vm: ScannerViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val pipeline = ScanPipeline(ScanGate({ nowMs }), LocalVerdictResolver(QrTokenDecoder(), manifest), recorder)
        vm = ScannerViewModel(pipeline, server, recorder, manifest, manifestSync, journal, sync, net, feedback, sessionStore, DemoControls.None)
            .also { it.background = Dispatchers.Main }
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private val qr = Tokens.token()

    private fun entry(status: TicketStatus = TicketStatus.VALID, tokenHash: String? = TokenHasher.hash(SALT, qr), usedAt: Instant? = null) =
        ManifestEntry(
            id = "H1", ticketTypeId = "tt", ticketTypeName = "Parter", status = status, attendeeName = "Ana Anić",
            serialSuffix = "0042", serverUsedAt = usedAt, tokenHash = tokenHash,
        ).also { manifest.entries[TICKET_ID] = it }

    /** Past the dedup window and the cooldown: the next decode is a new scan. */
    private fun nextPerson() {
        nowMs += 10_000
    }

    // --- online ---------------------------------------------------------------------------------------

    @Test
    fun `online - a server ALLOWED is a confirmed admit, recorded locally and not queued`() = runTest {
        server.answer = { ServerAnswer.Answered(Verdict.Allowed(ScannedTicket(ticketId = TICKET_ID, attendeeName = "Ana"))) }
        vm.onQrDecoded(qr)
        vm.state.value.checking shouldBe true
        runCurrent()

        vm.state.value.verdict.shouldBeInstanceOf<Verdict.Allowed>()
        vm.state.value.checking shouldBe false
        recorder.confirmed shouldBe listOf(TICKET_ID)
        recorder.admissions.shouldBeEmpty()
        journal.records.value.single().apply {
            kind shouldBe ScanRecord.Kind.ADMITTED
            sync shouldBe SyncStatus.NOT_QUEUED
        }
        verify { feedback.signal(ofType<Verdict.Allowed>()) }
    }

    @Test
    fun `online - a server DENIED is a refusal, even when the manifest would admit`() = runTest {
        entry()
        server.answer = { ServerAnswer.Answered(Verdict.Denied(DenyReason.VOID)) }
        vm.onQrDecoded(qr)
        runCurrent()

        vm.state.value.verdict shouldBe Verdict.Denied(DenyReason.VOID)
        recorder.admissions.shouldBeEmpty()
        recorder.confirmed.shouldBeEmpty()
        journal.records.value.single().kind shouldBe ScanRecord.Kind.REFUSED
    }

    @Test
    fun `online - unreachable falls back to the manifest, and an offline admit is queued under the log row's id`() = runTest {
        entry()
        server.answer = { ServerAnswer.Unreachable }
        vm.onQrDecoded(qr)
        runCurrent()

        val v = vm.state.value.verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
        v.verified shouldBe true
        val admission = recorder.admissions.single()
        admission.ticketId shouldBe TICKET_ID
        admission.qrToken shouldBe qr
        admission.gate shouldBe "Ulaz A"
        journal.records.value.single().apply {
            id shouldBe admission.scanId
            kind shouldBe ScanRecord.Kind.ADMITTED_OFFLINE
            sync shouldBe SyncStatus.PENDING
        }
    }

    @Test
    fun `online - unreachable and not in the manifest is 'can't verify', never a refusal`() = runTest {
        server.answer = { ServerAnswer.Unreachable }
        vm.onQrDecoded(qr)
        runCurrent()

        vm.state.value.verdict.shouldBeNull()
        vm.state.value.needsServer shouldBe true
        journal.records.value.single().kind shouldBe ScanRecord.Kind.CANT_VERIFY
    }

    @Test
    fun `online - unreachable and the queue write fails is 'scan again', never green`() = runTest {
        entry()
        recorder.fail = true
        vm.onQrDecoded(qr)
        runCurrent()

        vm.state.value.verdict.shouldBeNull()
        vm.state.value.failed shouldBe true
        journal.records.value.single().kind shouldBe ScanRecord.Kind.FAILED
    }

    @Test
    fun `online - access lost shows nothing for the scan`() = runTest {
        entry()
        server.answer = { ServerAnswer.AccessLost }
        vm.onQrDecoded(qr)
        runCurrent()

        vm.state.value.verdict.shouldBeNull()
        vm.state.value.needsServer shouldBe false
        vm.state.value.failed shouldBe false
        vm.state.value.checking shouldBe false
        journal.records.value.shouldBeEmpty()
        recorder.admissions.shouldBeEmpty()
    }

    @Test
    fun `online - a forged QR that the server can't be asked about is NOT_CURRENT_QR offline`() = runTest {
        entry()
        val forged = Tokens.token(sig = "forged")
        vm.onQrDecoded(forged)
        runCurrent()

        vm.state.value.verdict shouldBe Verdict.Denied(DenyReason.NOT_CURRENT_QR, ScannedTicket(ticketId = TICKET_ID, serialSuffix = "0042"))
        recorder.admissions.shouldBeEmpty()
    }

    @Test
    fun `online - a ticket for another event or not a ticket at all is refused without a round trip`() = runTest {
        vm.onQrDecoded(Tokens.token(eventId = OTHER_EVENT_ID))
        runCurrent()
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.WRONG_EVENT

        nextPerson()
        vm.onQrDecoded("WIFI:S:guest;;")
        runCurrent()
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.NOT_A_TICKET
        server.calls.shouldBeEmpty()
    }

    @Test
    fun `one badge, one scan - nothing else starts while the server is being asked`() = runTest {
        val reply = CompletableDeferred<ServerAnswer>()
        server.answer = { reply.await() }
        vm.onQrDecoded(qr)
        runCurrent()
        vm.state.value.scanningPaused shouldBe true

        nextPerson()
        vm.onQrDecoded(Tokens.token(ticketId = "44444444-4444-4444-4444-444444444444"))
        runCurrent()
        server.calls shouldHaveSize 1

        reply.complete(ServerAnswer.Answered(Verdict.Denied(DenyReason.ALREADY_USED)))
        runCurrent()
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.ALREADY_USED
    }

    // --- offline --------------------------------------------------------------------------------------

    @Test
    fun `offline - the manifest decides, without asking the server`() = runTest {
        net.online.value = false
        entry()
        vm.onQrDecoded(qr)
        runCurrent()

        vm.state.value.verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
        server.calls.shouldBeEmpty()
        recorder.admissions shouldHaveSize 1
        verify { feedback.signal(ofType<Verdict.AllowedProvisional>()) }
    }

    @Test
    fun `offline - no tokenHash from an older backend admits but says unverified`() = runTest {
        net.online.value = false
        entry(tokenHash = null)
        vm.onQrDecoded(qr)
        runCurrent()
        vm.state.value.verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>().verified shouldBe false
    }

    @Test
    fun `offline - the three refusals the manifest can give`() = runTest {
        net.online.value = false

        entry(status = TicketStatus.VOID)
        vm.onQrDecoded(qr)
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.VOID

        nextPerson()
        entry(status = TicketStatus.USED, usedAt = Instant.parse("2026-12-11T19:00:00Z"))
        vm.onQrDecoded(qr)
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.ALREADY_USED

        nextPerson()
        entry()
        vm.onQrDecoded(Tokens.token(sig = "old-token-after-transfer"))
        (vm.state.value.verdict as Verdict.Denied).reason shouldBe DenyReason.NOT_CURRENT_QR

        recorder.admissions.shouldBeEmpty()
        journal.records.value.map { it.kind }.toSet() shouldBe setOf(ScanRecord.Kind.REFUSED)
    }

    @Test
    fun `offline - not in the manifest is 'can't verify'`() = runTest {
        net.online.value = false
        vm.onQrDecoded(qr)
        vm.state.value.needsServer shouldBe true
        vm.state.value.verdict.shouldBeNull()
    }

    @Test
    fun `offline - a failed queue write is 'scan again'`() = runTest {
        net.online.value = false
        entry()
        recorder.fail = true
        vm.onQrDecoded(qr)
        vm.state.value.failed shouldBe true
        vm.state.value.verdict.shouldBeNull()
    }

    // --- pacing & overlay -----------------------------------------------------------------------------

    @Test
    fun `the same badge held in frame is one scan, silently`() = runTest {
        net.online.value = false
        entry()
        repeat(5) { vm.onQrDecoded(qr) }
        nowMs += 2_000 // past the cooldown, still inside the dedup window
        vm.onQrDecoded(qr)

        journal.records.value shouldHaveSize 1
        verify(exactly = 1) { feedback.signal(any()) }
    }

    @Test
    fun `the overlay clears itself after the cooldown unless held`() = runTest {
        net.online.value = false
        entry()
        vm.onQrDecoded(qr)
        advanceTimeBy(ScanGate.COOLDOWN_MS + 1)
        vm.state.value.verdict.shouldBeNull()

        nextPerson()
        vm.onQrDecoded(Tokens.token(eventId = OTHER_EVENT_ID))
        vm.holdVerdict()
        advanceTimeBy(ScanGate.COOLDOWN_MS * 3)
        vm.state.value.verdict.shouldBeInstanceOf<Verdict.Denied>()
        vm.state.value.held shouldBe true

        vm.dismissVerdict()
        vm.state.value.verdict.shouldBeNull()
        vm.state.value.held shouldBe false
    }

    @Test
    fun `no open session - decodes are ignored`() = runTest {
        session.value = GateSession.None
        vm.onQrDecoded(qr)
        runCurrent()
        journal.records.value.shouldBeEmpty()
        server.calls.shouldBeEmpty()
    }

    @Test
    fun `the arrived counter follows the manifest`() = runTest {
        net.online.value = false
        entry()
        vm.refresh()
        runCurrent()
        vm.state.value.total shouldBe 1
        vm.state.value.admitted shouldBe 0
        manifest.entries[TICKET_ID] = manifest.entries.getValue(TICKET_ID).copy(localUsedAt = Instant.now())
        vm.refresh()
        runCurrent()
        vm.state.value.admitted shouldBe 1
    }

    @Test
    fun `camera controls`() = runTest {
        vm.toggleTorch()
        vm.state.value.torchOn shouldBe true
        vm.flipCamera()
        vm.state.value.useFrontCamera shouldBe true
        vm.state.value.torchOn shouldBe false
        vm.onTorchAvailability(true)
        vm.onCameraAvailability(false)
        vm.state.value.torchAvailable shouldBe true
        vm.state.value.cameraAvailable shouldBe false
    }

    // --- review baseline 2026-12 --------------------------------------------------------------------

    @Test
    fun `CR-66 a slow online answer does not let the same badge, still in frame, scan again after the overlay`() = runTest {
        val reply = CompletableDeferred<ServerAnswer>()
        server.answer = { reply.await() }
        vm.onQrDecoded(qr)
        runCurrent()

        // The server takes 2.3 s; the overlay then shows for the cooldown.
        nowMs += 2_300
        reply.complete(ServerAnswer.Answered(Verdict.Allowed(ScannedTicket(ticketId = TICKET_ID, attendeeName = "Ana"))))
        runCurrent()
        advanceTimeBy(ScanGate.COOLDOWN_MS + 1)
        nowMs += ScanGate.COOLDOWN_MS + 1
        vm.state.value.scanningPaused shouldBe false

        // The badge just admitted is still in frame: no second scan, no red ALREADY_USED.
        vm.onQrDecoded(qr)
        runCurrent()
        server.calls shouldHaveSize 1
        journal.records.value shouldHaveSize 1

        // The next person's badge is scanned as usual.
        vm.onQrDecoded(Tokens.token(ticketId = "44444444-4444-4444-4444-444444444444"))
        runCurrent()
        server.calls shouldHaveSize 2
    }

    @Test
    fun `CR-67 a server answer that lands after the event was closed writes nothing`() = runTest {
        val reply = CompletableDeferred<ServerAnswer>()
        server.answer = { reply.await() }
        vm.onQrDecoded(qr)
        runCurrent()

        session.value = GateSession.None // the operator closed the event meanwhile
        reply.complete(ServerAnswer.Answered(Verdict.Allowed(ScannedTicket(ticketId = TICKET_ID, attendeeName = "Ana"))))
        runCurrent()

        recorder.confirmed.shouldBeEmpty()
        journal.records.value.shouldBeEmpty()
        vm.state.value.verdict.shouldBeNull()
        vm.state.value.checking shouldBe false
    }

    @Test
    fun `CR-75 the verdict is on screen before the arrived counter is rebuilt`() = runTest {
        net.online.value = false
        entry()
        runCurrent()
        var verdictWhenCounted: Verdict? = null
        manifest.onAll = { verdictWhenCounted = vm.state.value.verdict }

        vm.onQrDecoded(qr)
        runCurrent()

        verdictWhenCounted.shouldBeInstanceOf<Verdict.AllowedProvisional>()
        vm.state.value.total shouldBe 1
    }

    @Test
    fun `CR-79 the counters follow a manifest download that finishes after the scanner opened`() = runTest {
        runCurrent()
        vm.state.value.total shouldBe 0

        entry()
        manifestState.value = ManifestState.Ready(version = 1, entries = 1, at = Instant.now())
        runCurrent()

        vm.state.value.total shouldBe 1
    }

    @Test
    fun `RV2-F15 a badge still in frame after a held overlay is dismissed is not scanned again`() = runTest {
        net.online.value = false
        entry()
        vm.onQrDecoded(qr)
        vm.holdVerdict() // a dispute: the operator pins the overlay
        nowMs += 10_000
        advanceTimeBy(10_000)
        vm.dismissVerdict()

        vm.onQrDecoded(qr) // the same badge, still in frame
        runCurrent()

        journal.records.value shouldHaveSize 1
        verify(exactly = 1) { feedback.signal(any()) }

        // Once it has left the frame for the dedup window, it is a new scan again.
        nowMs += ScanGate.DEDUP_WINDOW_MS
        vm.onQrDecoded(qr)
        journal.records.value shouldHaveSize 2
    }

    @Test
    fun `RV2-F13 CR-73 a failed scan and a can't-verify scan never feel like a refusal`() = runTest {
        net.online.value = false
        vm.onQrDecoded(qr) // not in the manifest, offline: can't verify
        vm.state.value.needsServer shouldBe true

        nextPerson()
        entry()
        recorder.fail = true
        vm.onQrDecoded(qr) // the durable write fails
        vm.state.value.failed shouldBe true

        verify(exactly = 0) { feedback.signal(any()) }
        verify(exactly = 2) { feedback.signalProblem() }
    }

    @Test
    fun `RV3-F4 a scan in flight when access is lost is dropped, with no offline admission`() = runTest {
        entry()
        val reply = CompletableDeferred<ServerAnswer>()
        server.answer = { reply.await() }
        vm.onQrDecoded(qr)
        runCurrent()

        session.value = GateSession.AccessLost(EVENT, "Ulaz A", com.passlify.gate.domain.AccessLoss.GATE_CLOSED)
        reply.complete(ServerAnswer.Unreachable) // the call then times out
        runCurrent()

        recorder.admissions.shouldBeEmpty()
        journal.records.value.shouldBeEmpty()
        vm.state.value.verdict.shouldBeNull()
        verify(exactly = 0) { feedback.signal(any()) }
    }

    @Test
    fun `RVF-F31 a camera that failed to bind is tried again, never 'no camera' for good`() = runTest {
        vm.onCameraAvailability(false)
        vm.state.value.cameraAvailable shouldBe false

        vm.retryCamera() // on resume, or the operator taps the no-camera hint

        vm.state.value.cameraAvailable shouldBe true
    }

    @Test
    fun `VER-CR-22 a server verdict that lands after access was lost is still shown — online wins`() = runTest {
        val reply = CompletableDeferred<ServerAnswer>()
        server.answer = { reply.await() }
        vm.onQrDecoded(qr)
        runCurrent()

        session.value = GateSession.AccessLost(EVENT, "Ulaz A", com.passlify.gate.domain.AccessLoss.REVOKED)
        reply.complete(ServerAnswer.Answered(Verdict.Allowed(ScannedTicket(ticketId = TICKET_ID, attendeeName = "Ana"))))
        runCurrent()

        vm.state.value.verdict.shouldBeInstanceOf<Verdict.Allowed>()
        recorder.confirmed shouldBe listOf(TICKET_ID)
        journal.records.value.single().kind shouldBe ScanRecord.Kind.ADMITTED
    }
}
