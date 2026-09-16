package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Test

/**
 * The rules here are the ones that decide whether a person gets through a door, so they are
 * tested at the seam rather than through a ViewModel that would need an emulator.
 */
class ScanPipelineTest {

    private val now: Instant = Instant.parse("2026-09-18T19:00:00Z")
    private val clock: Clock = Clock.fixed(now, ZoneOffset.UTC)
    private val monotonic = object : MonotonicClock {
        var ms = 0L
        override fun elapsedMs(): Long = ms
    }

    /** Records what it was told, and can be made to fail on demand. */
    private class SpyRecorder(var failWith: Throwable? = null) : ScanRecorder {
        val calls = mutableListOf<Triple<String, String?, Instant>>()
        override fun recordAdmission(ticketId: String, gate: String?, at: Instant) {
            failWith?.let { throw it }
            calls += Triple(ticketId, gate, at)
        }
    }

    private fun entry(status: TicketStatus = TicketStatus.VALID) = ManifestEntry(
        ticketTypeId = "tt-1",
        ticketTypeName = "VIP",
        status = status,
        attendeeName = "Marko Petrović",
        serialSuffix = "0042",
    )

    private fun pipeline(
        recorder: ScanRecorder = SpyRecorder(),
        vararg entries: Pair<String, ManifestEntry>,
    ): Pair<ScanPipeline, ScanGate> {
        val gate = ScanGate(monotonic)
        val map = entries.toMap()
        val resolver = LocalVerdictResolver(QrTokenDecoder(), TicketManifest { map[it] })
        return ScanPipeline(gate, resolver, recorder, clock) to gate
    }

    private fun submit(p: ScanPipeline, scanned: String? = TokenFixtures.token(), gateLabel: String? = "North") =
        p.submit(scanned, TokenFixtures.EVENT_ID, gateLabel)

    // --- the ordering rule: record before you show green ---------------------------------

    @Test
    fun `an admitted scan is recorded, with the ticket, gate and scan time`() {
        val recorder = SpyRecorder()
        val (p, _) = pipeline(recorder, TokenFixtures.TICKET_ID to entry())

        submit(p).shouldBeInstanceOf<ScanOutcome.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()

        recorder.calls shouldBe listOf(Triple(TokenFixtures.TICKET_ID, "North", now))
    }

    @Test
    fun `if the record fails, the scan FAILS — the operator is never shown green`() {
        // The whole reason this class exists. A green screen for an admission that nothing
        // durably recorded is an admission that silently never happened.
        val boom = IllegalStateException("disk full")
        val (p, _) = pipeline(SpyRecorder(failWith = boom), TokenFixtures.TICKET_ID to entry())

        val outcome = submit(p)

        outcome.shouldBeInstanceOf<ScanOutcome.Failed>().cause shouldBe boom
    }

    @Test
    fun `a refusal is not recorded as an admission`() {
        val recorder = SpyRecorder()
        val (p, _) = pipeline(recorder, TokenFixtures.TICKET_ID to entry(status = TicketStatus.VOID))

        submit(p).shouldBeInstanceOf<ScanOutcome.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.VOID

        recorder.calls.size shouldBe 0
    }

    @Test
    fun `a scan we cannot decide locally is not recorded either`() {
        val recorder = SpyRecorder()
        val (p, _) = pipeline(recorder) // empty manifest

        submit(p).shouldBeInstanceOf<ScanOutcome.NeedsServer>()
            .token.ticketId shouldBe TokenFixtures.TICKET_ID

        recorder.calls.size shouldBe 0
    }

    // --- the release rule: a gate that stays busy is a door that stops --------------------

    @Test
    fun `the gate is released after a normal scan`() {
        val (p, gate) = pipeline(SpyRecorder(), TokenFixtures.TICKET_ID to entry())

        submit(p)

        // Past the cooldown, the next badge scans — proving release() ran.
        monotonic.ms += ScanGate.COOLDOWN_MS
        gate.offer("something-else") shouldBe ScanGate.Admission.Accepted
    }

    @Test
    fun `the gate is released even when the scan blows up`() {
        val (p, gate) = pipeline(
            SpyRecorder(failWith = IllegalStateException("boom")),
            TokenFixtures.TICKET_ID to entry(),
        )

        submit(p).shouldBeInstanceOf<ScanOutcome.Failed>()

        monotonic.ms += ScanGate.COOLDOWN_MS
        gate.offer("something-else") shouldBe ScanGate.Admission.Accepted
    }

    // --- admission control passes through -------------------------------------------------

    @Test
    fun `a badge still in frame is ignored, and never reaches the recorder`() {
        val recorder = SpyRecorder()
        val (p, _) = pipeline(recorder, TokenFixtures.TICKET_ID to entry())

        submit(p).shouldBeInstanceOf<ScanOutcome.Decided>()

        monotonic.ms += ScanGate.COOLDOWN_MS          // past cooldown, inside dedup window
        val second = submit(p)

        second.shouldBeInstanceOf<ScanOutcome.Ignored>()
            .admission shouldBe ScanGate.Admission.Duplicate
        recorder.calls.size shouldBe 1
    }

    @Test
    fun `a scan during the verdict cooldown is ignored`() {
        val (p, _) = pipeline(SpyRecorder(), TokenFixtures.TICKET_ID to entry())

        submit(p)
        val during = p.submit("some-other-code", TokenFixtures.EVENT_ID)

        during.shouldBeInstanceOf<ScanOutcome.Ignored>()
            .admission shouldBe ScanGate.Admission.CoolingDown
    }

    @Test
    fun `empty manual input is ignored rather than refused`() {
        val (p, _) = pipeline()

        submit(p, scanned = "   ").shouldBeInstanceOf<ScanOutcome.Ignored>()
            .admission shouldBe ScanGate.Admission.Blank
    }

    @Test
    fun `a QR that isn't a ticket is a refusal, not an ignore`() {
        // Operators scan posters and wifi codes constantly. They must be TOLD, not ignored.
        val (p, _) = pipeline()

        submit(p, scanned = "WIFI:S:GuestNet;T:WPA;P:hunter2;;")
            .shouldBeInstanceOf<ScanOutcome.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.NOT_A_TICKET
    }

    @Test
    fun `re-scanning a ticket this device just admitted is refused`() {
        // End-to-end through the pipeline: the recorder updated the manifest, so the second
        // presentation is ALREADY_USED. This is the offline double-entry guard.
        val manifest = object : TicketManifest, ScanRecorder {
            private val map = mutableMapOf(TokenFixtures.TICKET_ID to entry())
            override fun lookup(ticketId: String) = map[ticketId]
            override fun recordAdmission(ticketId: String, gate: String?, at: Instant) {
                map[ticketId] = map.getValue(ticketId).copy(localUsedAt = at, localUsedGate = gate)
            }
        }
        val gate = ScanGate(monotonic)
        val p = ScanPipeline(gate, LocalVerdictResolver(QrTokenDecoder(), manifest), manifest, clock)

        p.submit(TokenFixtures.token(), TokenFixtures.EVENT_ID, "North")
            .shouldBeInstanceOf<ScanOutcome.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()

        // Past both the cooldown and the dedup window — a genuine second presentation.
        monotonic.ms += ScanGate.DEDUP_WINDOW_MS
        val verdict = p.submit(TokenFixtures.token(), TokenFixtures.EVENT_ID, "South")
            .shouldBeInstanceOf<ScanOutcome.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()

        verdict.reason shouldBe DenyReason.ALREADY_USED
        verdict.ticket?.firstUsedAt shouldBe now
        verdict.ticket?.firstGate shouldBe "North"
    }
}
