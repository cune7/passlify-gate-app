package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant
import org.junit.jupiter.api.Test

class LocalVerdictResolverTest {

    private val now: Instant = Instant.parse("2026-09-18T19:00:00Z")

    private fun resolver(vararg entries: Pair<String, ManifestEntry>) =
        LocalVerdictResolver(decoder = QrTokenDecoder(), manifest = manifestOf(*entries))

    private fun entry(
        status: TicketStatus = TicketStatus.VALID,
        name: String? = "Marko Petrović",
        validFrom: Instant? = null,
        validUntil: Instant? = null,
        serverUsedAt: Instant? = null,
        serverUsedGate: String? = null,
        localUsedAt: Instant? = null,
        localUsedGate: String? = null,
    ) = manifestEntry(
        status = status,
        attendeeName = name,
        validFrom = validFrom,
        validUntil = validUntil,
        serverUsedAt = serverUsedAt,
        serverUsedGate = serverUsedGate,
        localUsedAt = localUsedAt,
        localUsedGate = localUsedGate,
    )

    private fun resolve(
        resolver: LocalVerdictResolver,
        scanned: String? = TokenFixtures.token(),
        eventId: String = TokenFixtures.EVENT_ID,
        at: Instant = now,
        eventValidFrom: Instant? = null,
        eventValidUntil: Instant? = null,
    ) = resolver.resolve(scanned, eventId, at, eventValidFrom, eventValidUntil)

    // --- decidable with no manifest and no network -------------------------------------

    @Test
    fun `a QR that isn't a Passlify token is refused instantly`() {
        val decision = resolve(resolver(), scanned = "WIFI:S:GuestNet;T:WPA;P:hunter2;;")

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict shouldBe Verdict.Denied(DenyReason.NOT_A_TICKET)
    }

    @Test
    fun `a ticket for another event is refused without touching the manifest or the network`() {
        val decision = resolve(resolver(), eventId = "99999999-9999-9999-9999-999999999999")

        val verdict = decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
        verdict.reason shouldBe DenyReason.WRONG_EVENT
        // Identity still comes back, so the operator can read the serial off the screen.
        verdict.ticket?.ticketId shouldBe TokenFixtures.TICKET_ID
    }

    @Test
    fun `event id comparison is case-insensitive — UUID casing must not refuse a real ticket`() {
        val decision = resolve(resolver(), eventId = TokenFixtures.EVENT_ID.uppercase())

        // No manifest loaded, so the event matched and it fell through to the server.
        decision.shouldBeInstanceOf<LocalDecision.NeedsServer>()
    }

    // --- needs the server ---------------------------------------------------------------

    @Test
    fun `a well-formed ticket with no manifest entry is NOT decided locally`() {
        // The honest answer in DEGRADED mode. Inventing either an admit or a refusal here
        // would be a lie — one lets strangers in, the other turns away paying attendees.
        val decision = resolve(resolver())

        decision.shouldBeInstanceOf<LocalDecision.NeedsServer>()
            .token.ticketId shouldBe TokenFixtures.TICKET_ID
    }

    // --- decided from the manifest ------------------------------------------------------

    @Test
    fun `a valid ticket in the manifest is admitted provisionally, never as confirmed`() {
        val decision = resolve(resolver(TokenFixtures.TICKET_ID to entry()))

        val verdict = decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
        verdict.ticket.attendeeName shouldBe "Marko Petrović"
        verdict.ticket.ticketTypeName shouldBe "VIP"
    }

    @Test
    fun `a voided ticket is refused`() {
        val decision = resolve(resolver(TokenFixtures.TICKET_ID to entry(status = TicketStatus.VOID)))

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.VOID
    }

    @Test
    fun `a ticket already used server-side is refused with when it got in`() {
        val usedAt = Instant.parse("2026-09-18T18:18:02Z")
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(status = TicketStatus.USED, serverUsedAt = usedAt)),
        )

        val verdict = decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
        verdict.reason shouldBe DenyReason.ALREADY_USED
        verdict.ticket?.firstUsedAt shouldBe usedAt
    }

    @Test
    fun `a ticket used server-side before download names the door it went through`() {
        val usedAt = Instant.parse("2026-09-18T18:18:02Z")
        val verdict = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(status = TicketStatus.USED, serverUsedAt = usedAt,
                serverUsedGate = "VIP ulaz", localUsedGate = "stale")),
        ).shouldBeInstanceOf<LocalDecision.Decided>().verdict.shouldBeInstanceOf<Verdict.Denied>()

        // Time and gate come from the same source — never the server's time with a local gate.
        verdict.ticket?.firstUsedAt shouldBe usedAt
        verdict.ticket?.firstGate shouldBe "VIP ulaz"
    }

    @Test
    fun `a ticket this device already admitted is refused, with the gate it came through`() {
        val usedAt = Instant.parse("2026-09-18T18:55:00Z")
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(localUsedAt = usedAt, localUsedGate = "North")),
        )

        val verdict = decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
        verdict.reason shouldBe DenyReason.ALREADY_USED
        verdict.ticket?.firstUsedAt shouldBe usedAt
        verdict.ticket?.firstGate shouldBe "North"
    }

    @Test
    fun `VOID beats ALREADY_USED — a refunded ticket reads as cancelled, not as re-entry`() {
        val decision = resolve(
            resolver(
                TokenFixtures.TICKET_ID to entry(
                    status = TicketStatus.VOID,
                    localUsedAt = Instant.parse("2026-09-18T18:00:00Z"),
                ),
            ),
        )

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.VOID
    }

    // --- entry-validity windows (mirrors backend ScanService.isOutsideValidity) ----------

    @Test
    fun `too early is refused`() {
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(validFrom = now.plusSeconds(60))),
        )

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.OUTSIDE_VALIDITY
    }

    @Test
    fun `too late is refused`() {
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(validUntil = now.minusSeconds(60))),
        )

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.OUTSIDE_VALIDITY
    }

    @Test
    fun `exactly at validFrom is admitted — the boundary is inclusive`() {
        val decision = resolve(resolver(TokenFixtures.TICKET_ID to entry(validFrom = now)))

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
    }

    @Test
    fun `exactly at validUntil is admitted — the boundary is inclusive`() {
        val decision = resolve(resolver(TokenFixtures.TICKET_ID to entry(validUntil = now)))

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
    }

    @Test
    fun `with no window on the type, the event's window applies`() {
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry()),
            eventValidFrom = now.plusSeconds(3_600),
        )

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.Denied>()
            .reason shouldBe DenyReason.OUTSIDE_VALIDITY
    }

    @Test
    fun `the type's window overrides the event's, not the other way round`() {
        // A workshop ticket valid all day inside an event whose own window has closed.
        val decision = resolve(
            resolver(TokenFixtures.TICKET_ID to entry(validUntil = now.plusSeconds(3_600))),
            eventValidUntil = now.minusSeconds(3_600),
        )

        decision.shouldBeInstanceOf<LocalDecision.Decided>()
            .verdict.shouldBeInstanceOf<Verdict.AllowedProvisional>()
    }
}
