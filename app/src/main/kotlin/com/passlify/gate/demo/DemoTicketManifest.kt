package com.passlify.gate.demo

import com.passlify.gate.domain.Admission
import com.passlify.gate.domain.ManifestEntry
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.domain.TicketStatus
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ⚠️ **DEMO ONLY — replaced in P2 by the Room-backed, SQLCipher-encrypted manifest (DEP-026).**
 *
 * The demo night's 1,512 tickets in memory, behind the same [TicketManifest] and [ScanRecorder]
 * interfaces the real implementation uses, so P2 replaces this class and nothing above it.
 * Not salted, not encrypted, not persisted — the real manifest keys on
 * `SHA-256(ticketId ‖ eventSalt)` and is wiped on close. Do not grow this class; replace it.
 */
@Singleton
class DemoTicketManifest @Inject constructor(
    private val world: DemoWorld,
) : TicketManifest, ScanRecorder {

    private val entries = ConcurrentHashMap<String, ManifestEntry>()

    /** Debug hook: make the next record throw, to show the "scan didn't complete" state. */
    @Volatile
    var failNextRecord: Boolean = false

    init {
        seed()
        world.onReset { seed() }
    }

    override fun lookup(ticketId: String): ManifestEntry? = entries[ticketId]

    override fun all(): List<ManifestEntry> = entries.values.toList()

    override fun recordAdmission(admission: Admission) {
        if (failNextRecord) {
            failNextRecord = false
            error("demo: simulated storage failure")
        }
        entries.computeIfPresent(admission.ticketId) { _, e -> e.copy(localUsedAt = admission.at, localUsedGate = admission.gate) }
    }

    override fun recordConfirmed(ticketId: String, gate: String?, at: Instant) {
        entries.computeIfPresent(ticketId) { _, e ->
            e.copy(status = TicketStatus.USED, serverUsedAt = at, serverUsedGate = gate)
        }
    }

    private fun seed() {
        entries.clear()
        world.data.entries.forEach { entries[it.id] = it }
    }
}
