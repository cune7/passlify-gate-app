package com.passlify.gate.domain

import java.time.Instant

/** Read-only manifest fake, keyed by ticket id. */
fun manifestOf(vararg entries: Pair<String, ManifestEntry>): TicketManifest {
    val map = entries.toMap()
    return object : TicketManifest {
        override fun lookup(ticketId: String) = map[ticketId]
        override fun all() = map.values.toList()
    }
}

/** Manifest that also records admissions, so double-entry can be exercised end to end. */
class RecordingManifest(vararg entries: Pair<String, ManifestEntry>) : TicketManifest, ScanRecorder {
    private val map = entries.toMap().toMutableMap()
    override fun lookup(ticketId: String) = map[ticketId]
    override fun all() = map.values.toList()
    override fun recordAdmission(admission: Admission) {
        map[admission.ticketId] = map.getValue(admission.ticketId).copy(localUsedAt = admission.at, localUsedGate = admission.gate)
    }
}

/** A manifest entry with sensible defaults; override only what a test cares about. */
fun manifestEntry(
    id: String = "e-1",
    ticketTypeId: String = "tt-1",
    ticketTypeName: String = "VIP",
    status: TicketStatus = TicketStatus.VALID,
    attendeeName: String? = "Marko Petrović",
    serialSuffix: String? = "0042",
    validFrom: Instant? = null,
    validUntil: Instant? = null,
    serverUsedAt: Instant? = null,
    serverUsedGate: String? = null,
    localUsedAt: Instant? = null,
    localUsedGate: String? = null,
    tokenHash: String? = null,
) = ManifestEntry(
    id = id,
    ticketTypeId = ticketTypeId,
    ticketTypeName = ticketTypeName,
    status = status,
    attendeeName = attendeeName,
    serialSuffix = serialSuffix,
    validFrom = validFrom,
    validUntil = validUntil,
    serverUsedAt = serverUsedAt,
    serverUsedGate = serverUsedGate,
    localUsedAt = localUsedAt,
    localUsedGate = localUsedGate,
    tokenHash = tokenHash,
)
