package com.passlify.gate.demo

import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.TicketStatus
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ⚠️ **GATE-T1 ONLY — delete in P2.**
 *
 * An in-memory stand-in for the Room-backed manifest, so the whole scan pipeline
 * (decode → resolve → verdict → feedback → record) can be exercised before any backend
 * endpoint exists. It is wired through the same [TicketManifest] and [ScanRecorder]
 * interfaces the real implementation will use, so P2 replaces this class and nothing else.
 *
 * What it is **not**: it is not salted, not encrypted, and not persisted. The real manifest
 * (DEP-026) keys on `SHA-256(ticketId ‖ eventSalt)` in SQLCipher and is wiped on close.
 * Do not grow this class — replace it.
 */
@Singleton
class DemoTicketManifest @Inject constructor() : TicketManifest, ScanRecorder {

    private val entries = ConcurrentHashMap<String, ManifestEntry>()

    init {
        seed()
    }

    override fun lookup(ticketId: String): ManifestEntry? = entries[ticketId]

    override fun all(): List<ManifestEntry> = entries.values.sortedBy { it.attendeeName }

    override fun recordAdmission(ticketId: String, gate: String?, at: Instant) {
        entries.computeIfPresent(ticketId) { _, entry ->
            entry.copy(status = TicketStatus.USED, localUsedAt = at, localUsedGate = gate)
        }
    }

    /** Tickets the debug "simulate a scan" action can produce, in presentation order. */
    val demoTokens: List<String> get() = DEMO_TICKETS.map { token(it.ticketId) }

    fun entryCount(): Int = entries.size

    fun admittedCount(): Int = entries.values.count { it.isUsed }

    /** Rebuild the demo set — the debug reset action, so a demo can be run twice. */
    fun reset() {
        entries.clear()
        seed()
    }

    private fun seed() {
        DEMO_TICKETS.forEach { t ->
            entries[t.ticketId] = ManifestEntry(
                // Real manifests key on the salted hash; the demo has nothing to hide.
                id = t.ticketId,
                ticketTypeId = t.typeId,
                ticketTypeName = t.typeName,
                status = t.status,
                attendeeName = t.name,
                serialSuffix = t.ticketId.takeLast(4),
            )
        }
    }

    /** Builds a token the same shape the backend signs, with a junk signature. */
    private fun token(ticketId: String): String {
        val payload = """{"tid":"$ticketId","ev":"$DEMO_EVENT_ID","sn":"DEMO-$ticketId"}"""
        val enc = Base64.getUrlEncoder().withoutPadding()
        return enc.encodeToString(payload.toByteArray()) + "." +
            enc.encodeToString("demo-signature".toByteArray())
    }

    private data class DemoTicket(
        val ticketId: String,
        val name: String,
        val typeName: String,
        val typeId: String = "demo-type",
        val status: TicketStatus = TicketStatus.VALID,
    )

    companion object {
        const val DEMO_EVENT_ID = "00000000-0000-4000-8000-000000000001"

        private val DEMO_TICKETS = listOf(
            DemoTicket("demo-ticket-0001", "Marko Petrović", "VIP"),
            DemoTicket("demo-ticket-0002", "Ana Jovanović", "General Admission"),
            DemoTicket("demo-ticket-0003", "Stefan Ilić", "Student"),
            // Already used before download — exercises the ALREADY_USED path on first scan.
            DemoTicket("demo-ticket-0004", "Jelena Kostić", "General Admission", status = TicketStatus.USED),
            // Refunded — exercises VOID.
            DemoTicket("demo-ticket-0005", "Nikola Marković", "VIP", status = TicketStatus.VOID),
        )
    }
}
