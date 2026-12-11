package com.passlify.gate.storage

import com.passlify.gate.domain.DenyReason
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.TicketStatus
import com.passlify.gate.scan.Conflict
import com.passlify.gate.scan.ScanRecord
import com.passlify.gate.scan.SyncStatus
import io.kotest.matchers.shouldBe
import java.time.Instant
import org.junit.jupiter.api.Test

class RowsTest {

    @Test
    fun `a scan record round-trips exactly, conflict included`() {
        val r = ScanRecord(
            id = "s-1", at = Instant.parse("2026-12-11T19:30:00.123456789Z"), gate = "Ulaz A",
            kind = ScanRecord.Kind.ADMITTED_OFFLINE, reason = DenyReason.ALREADY_USED, attendeeName = "Ana",
            tierName = "Parter", serialSuffix = "A1B2", firstUsedAt = Instant.parse("2026-12-11T19:00:00Z"), firstGate = "B",
            sync = SyncStatus.CONFLICT, conflict = Conflict(Instant.parse("2026-12-11T19:29:00Z"), "Ulaz B"),
        )
        val row = ScanRow.from(r, qrToken = "QR", entryHash = "H")
        row.toRecord() shouldBe r
        row.scannedAtMs shouldBe r.at.toEpochMilli()
    }

    @Test
    fun `a manifest entry round-trips - local use is not part of the row`() {
        val e = ManifestEntry(
            id = "H", ticketTypeId = "t", ticketTypeName = "VIP", status = TicketStatus.USED, attendeeName = "Ana",
            serialSuffix = "X", validFrom = Instant.parse("2026-12-11T18:00:00Z"), serverUsedAt = Instant.parse("2026-12-11T19:00:00Z"),
            serverUsedGate = "A",
        )
        ManifestEntryRow.from(e).toDomain() shouldBe e
    }

    @Test
    fun `an unknown status reads as VOID - refuse rather than admit`() {
        ManifestEntryRow("H", "t", "VIP", status = "SOMETHING_NEW").toDomain().status shouldBe TicketStatus.VOID
    }
}
